package gg.resona.progression.season;

import gg.resona.core.economy.Currency;
import gg.resona.core.event.Activity;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Ctx;
import gg.resona.progression.common.Progressing;
import gg.resona.progression.common.RewardItems;
import gg.resona.progression.title.TitleService;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Season journey (시즌 기록). Per character: points from weekly and season-long objectives fill a reward
 * track of mostly cosmetic and convenience rewards; the only power on it is the engraving rubbings and one
 * unique-effect accessory at a high tier (content/seasons, docs/modules/diversity_builds.md §3.1). Weekly objectives rotate every seven days from the season start
 * ({@link SeasonClock#rotation}). When a season ends the character's result is archived. Main thread only.
 */
public final class SeasonService {

    /** Audit reason prefix of currency paid by the reward track. */
    static final String REWARD_REASON = "progression:season_tier_";

    public static final DataKey<SeasonData> DATA = DataKey.character("progression.season", SeasonData.class, SeasonData::new);

    /** One objective with the character's progress. */
    public record ObjectiveView(SeasonDef.Objective objective, boolean weekly, long progress, boolean done) {
    }

    private final Ctx ctx;
    private final TitleService titles;
    /** Characters whose tier rewards are being paid right now: deposits fire activity events that re-enter sync(). */
    private final Set<UUID> paying = new HashSet<>();
    private Consumer<PlayerSession> onChange = s -> {
    };

    public SeasonService(Ctx ctx, TitleService titles) {
        this.ctx = ctx;
        this.titles = titles;
    }

    public void onChange(Consumer<PlayerSession> listener) {
        this.onChange = listener;
    }

    // ------------------------------------------------------------------ queries

    public @Nullable SeasonDef active() {
        return ctx.content().activeSeason(System.currentTimeMillis());
    }

    public @Nullable SeasonDef next() {
        return ctx.content().nextSeason(System.currentTimeMillis());
    }

    public @Nullable SeasonDef season(String id) {
        return id == null ? null : ctx.content().seasonMap().get(id);
    }

    /** Current week index of a season (0-based), -1 before it starts. */
    public int week(SeasonDef d) {
        return SeasonClock.week(System.currentTimeMillis(), d.start());
    }

    public long weekEnds(SeasonDef d) {
        return SeasonClock.weekEnd(d.start(), d.end(), Math.max(0, week(d)));
    }

    public long points(PlayerSession s) {
        SeasonDef d = active();
        SeasonData data = s.character().peek(DATA);
        return d != null && d.id().equals(data.season) ? data.points : 0;
    }

    public int tier(PlayerSession s) {
        SeasonDef d = active();
        return d == null ? 0 : SeasonClock.tier(points(s), d.pointsPerTier(), d.maxTier());
    }

    public List<SeasonData.Archived> archive(PlayerSession s) {
        return List.copyOf(s.character().peek(DATA).archive);
    }

    public List<ObjectiveView> objectives(PlayerSession s) {
        SeasonDef d = active();
        if (d == null) return List.of();
        sync(s);
        SeasonData data = s.character().peek(DATA);
        List<ObjectiveView> out = new java.util.ArrayList<>();
        for (SeasonDef.Objective o : d.weekObjectives(week(d))) {
            out.add(new ObjectiveView(o, true, progress(data, o, true), data.weeklyDone.contains(o.id())));
        }
        for (SeasonDef.Objective o : d.seasonal()) {
            out.add(new ObjectiveView(o, false, progress(data, o, false), data.seasonalDone.contains(o.id())));
        }
        return out;
    }

    private static long progress(SeasonData data, SeasonDef.Objective o, boolean weekly) {
        if (o.distinct()) {
            var keys = data.keys.get((weekly ? "w:" : "s:") + o.id());
            return keys == null ? 0 : keys.size();
        }
        return (weekly ? data.weekly : data.seasonal).getOrDefault(o.id(), 0L);
    }

    // ------------------------------------------------------------------ lifecycle

    /**
     * Brings the character's data to the running season and week: archives a finished season, starts the new one and
     * clears weekly progress after a rollover. Returns true when anything changed.
     */
    public boolean sync(PlayerSession s) {
        SeasonDef d = active();
        SeasonData peek = s.character().peek(DATA);
        String want = d == null ? null : d.id();
        boolean changed = false;
        if (peek.season != null && !peek.season.equals(want)) {
            SeasonData w = s.character().get(DATA);
            SeasonDef old = season(w.season);
            int tier = old == null ? w.rewarded : SeasonClock.tier(w.points, old.pointsPerTier(), old.maxTier());
            if (w.points > 0 || tier > 0) {
                long ended = old == null ? System.currentTimeMillis() : Math.min(old.end(), System.currentTimeMillis());
                w.archive.addFirst(new SeasonData.Archived(w.season, w.points, tier, ended));
                int keep = ctx.config().archiveKeep();
                while (w.archive.size() > keep) w.archive.removeLast();
            }
            clear(w);
            w.season = null;
            changed = true;
        }
        if (d != null) {
            if (!d.id().equals(s.character().peek(DATA).season)) {
                SeasonData w = s.character().get(DATA);
                clear(w);
                w.season = d.id();
                changed = true;
            }
            int week = week(d);
            if (s.character().peek(DATA).week != week) {
                SeasonData w = s.character().get(DATA);
                w.week = week;
                w.weekly.clear();
                w.weeklyDone.clear();
                w.keys.keySet().removeIf(k -> k.startsWith("w:"));
                changed = true;
            }
            payRewards(s, d);
        }
        if (changed) onChange.accept(s);
        return changed;
    }

    private static void clear(SeasonData w) {
        w.points = 0;
        w.rewarded = 0;
        w.week = -1;
        w.weekly.clear();
        w.weeklyDone.clear();
        w.seasonal.clear();
        w.seasonalDone.clear();
        w.keys.clear();
    }

    /** Applies an activity to the objectives of the running season. */
    public void onActivity(PlayerSession s, Activity activity, String key, long amount, Map<String, String> context,
                           Map<String, String> attributes) {
        SeasonDef d = active();
        if (d == null) return;
        // Currency paid by the journey itself must not count towards its own objectives.
        String reason = context == null ? null : context.get("reason");
        if (reason != null && reason.startsWith(REWARD_REASON)) return;
        sync(s);
        boolean any = false;
        for (SeasonDef.Objective o : d.weekObjectives(week(d))) any |= apply(s, d, o, true, activity, key, amount, context, attributes);
        for (SeasonDef.Objective o : d.seasonal()) any |= apply(s, d, o, false, activity, key, amount, context, attributes);
        if (any) onChange.accept(s);
    }

    private boolean apply(PlayerSession s, SeasonDef d, SeasonDef.Objective o, boolean weekly, Activity activity, String key,
                          long amount, Map<String, String> context, Map<String, String> attributes) {
        SeasonData peek = s.character().peek(DATA);
        if ((weekly ? peek.weeklyDone : peek.seasonalDone).contains(o.id())) return false;
        if (!o.filter().matches(activity, key, context, attributes)) return false;
        SeasonData w = s.character().get(DATA);
        long now;
        if (o.distinct()) {
            if (key == null) return false;
            var set = w.keys.computeIfAbsent((weekly ? "w:" : "s:") + o.id(), k -> new HashSet<>());
            if (!set.add(key)) return false;
            now = set.size();
        } else {
            Map<String, Long> m = weekly ? w.weekly : w.seasonal;
            now = m.merge(o.id(), o.sum() ? Math.max(0, amount) : 1, Progressing::add);
        }
        if (now >= o.goal()) {
            (weekly ? w.weeklyDone : w.seasonalDone).add(o.id());
            if (!o.distinct()) (weekly ? w.weekly : w.seasonal).put(o.id(), o.goal());
            Player p = s.player();
            if (ctx.hud != null) {
                ctx.hud.notify(p, Toast.of(Toast.Kind.QUEST, Messages.get("progression.season.toast.objective",
                        Text.ph("objective", Text.mm(o.text(), Text.ph("goal", o.goal()))), Text.ph("points", o.points()))));
            }
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 0.9f);
            addPoints(s, d, o.points());
        }
        return true;
    }

    /** Adds journey points and pays every newly reached tier. */
    public void addPoints(PlayerSession s, SeasonDef d, long points) {
        if (points <= 0) return;
        SeasonData w = s.character().get(DATA);
        if (!d.id().equals(w.season)) return;
        w.points = Progressing.add(w.points, points);
        payRewards(s, d);
        onChange.accept(s);
    }

    private void payRewards(PlayerSession s, SeasonDef d) {
        SeasonData peek = s.character().peek(DATA);
        int tier = SeasonClock.tier(peek.points, d.pointsPerTier(), d.maxTier());
        if (tier <= peek.rewarded) return;
        UUID id = s.player().getUniqueId();
        // Paying deposits currency, which fires an activity event that comes back through onActivity -> sync ->
        // payRewards. Without the guard the nested call pays the same tiers again (duplicated gold, then a stack overflow).
        if (!paying.add(id)) return;
        try {
            SeasonData w = s.character().get(DATA);
            Player p = s.player();
            boolean paid = false;
            // Re-read the bound each round: an objective completed by a reward may have raised the tier meanwhile.
            while (w.rewarded < SeasonClock.tier(w.points, d.pointsPerTier(), d.maxTier())) {
                int t = w.rewarded + 1;
                w.rewarded = t; // mark first, so a failure while paying never pays the tier twice
                for (SeasonDef.Reward r : d.rewardsAt(t)) pay(s, r);
                paid = true;
                if (ctx.hud != null) {
                    ctx.hud.notify(p, Toast.of(Toast.Kind.LEVEL, Messages.get("progression.season.toast.tier", Text.ph("tier", t)))
                            .withPriority(Toast.Priority.HIGH).withKey("season:tier"));
                }
            }
            if (!paid) return;
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 1.6f);
            if (w.rewarded >= d.maxTier() && d.finishTitle() != null) titles.grant(s, d.finishTitle());
        } finally {
            paying.remove(id);
        }
    }

    private void pay(PlayerSession s, SeasonDef.Reward r) {
        String reason = REWARD_REASON + r.tier();
        switch (r.kind()) {
            case GOLD -> {
                if (ctx.wallet != null) ctx.wallet.deposit(s, Currency.GOLD, r.amount(), reason);
            }
            case BOUNTY_TOKEN -> {
                if (ctx.wallet != null) ctx.wallet.deposit(s, Currency.BOUNTY_TOKEN, r.amount(), reason);
            }
            case ITEM -> {
                if (ctx.items == null) return;
                ItemStack st = RewardItems.create(ctx.items, r.id(), (int) Math.max(1, r.amount()), s.level());
                if (st == null || st.isEmpty()) {
                    ctx.plugin.getLogger().warning("Progression: season reward item '" + r.id() + "' cannot be created");
                    return;
                }
                ctx.items.give(s.player(), st);
            }
            case TITLE -> titles.grant(s, r.id());
        }
    }

    /** Admin: sets the points of the running season (rewards up to the new tier are paid). */
    public boolean setPoints(PlayerSession s, long points) {
        SeasonDef d = active();
        if (d == null) return false;
        sync(s);
        SeasonData w = s.character().get(DATA);
        w.points = Math.max(0, points);
        payRewards(s, d);
        onChange.accept(s);
        return true;
    }

    /** Admin: clears this season's progress; tier rewards are paid again when reached again. */
    public void resetCurrent(PlayerSession s) {
        SeasonData w = s.character().get(DATA);
        clear(w);
        w.season = null;
        sync(s);
        onChange.accept(s);
    }
}
