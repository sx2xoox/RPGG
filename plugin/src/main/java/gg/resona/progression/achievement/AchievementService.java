package gg.resona.progression.achievement;

import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Ctx;
import gg.resona.progression.title.TitleService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Achievements (업적), shared by every character of an account. Event achievements count {@link RpgActivityEvent}s;
 * state achievements read live values ({@link StateMetric}) on character load, after progression changes (batched to
 * the next tick) and on a slow sweep. Tiers pay points, titles and, at point milestones, extra character slots.
 * Main thread only.
 */
public final class AchievementService {

    public static final DataKey<AchievementData> DATA = DataKey.account("progression.achievements", AchievementData.class, AchievementData::new);

    private final Ctx ctx;
    private final TitleService titles;
    private final Function<PlayerSession, AchievementLogic.StateSource> states;
    private final Set<UUID> pendingStates = new HashSet<>();
    private boolean flushScheduled;
    private int depth;
    private Consumer<PlayerSession> onChange = s -> {
    };

    public AchievementService(Ctx ctx, TitleService titles, Function<PlayerSession, AchievementLogic.StateSource> states) {
        this.ctx = ctx;
        this.titles = titles;
        this.states = states;
    }

    public void onChange(Consumer<PlayerSession> listener) {
        this.onChange = listener;
    }

    private AchievementLogic logic() {
        return ctx.content().logic();
    }

    private AchievementData read(PlayerSession s) {
        return s.account().data().get(DATA);
    }

    // ------------------------------------------------------------------ queries

    public List<AchievementDef> all() {
        return ctx.content().achievements();
    }

    public @Nullable AchievementDef def(String id) {
        return id == null ? null : ctx.content().achievementMap().get(id);
    }

    /** Unlocked tiers of an achievement (0..tiers). */
    public int tier(PlayerSession s, AchievementDef d) {
        return Math.min(read(s).tiers.getOrDefault(d.id(), 0), d.tiers().size());
    }

    public boolean complete(PlayerSession s, AchievementDef d) {
        return tier(s, d) >= d.tiers().size();
    }

    /** Current progress value toward the next tier. */
    public long value(PlayerSession s, AchievementDef d) {
        return AchievementLogic.value(read(s), d, states.apply(s));
    }

    public int points(PlayerSession s) {
        return logic().points(read(s));
    }

    public int unlockedTiers(PlayerSession s, @Nullable AchievementCategory c) {
        return logic().unlockedTiers(read(s), c);
    }

    public int totalTiers(@Nullable AchievementCategory c) {
        return logic().totalTiers(c);
    }

    public long unlockedAt(PlayerSession s, AchievementDef d) {
        return read(s).unlockedAt.getOrDefault(d.id(), 0L);
    }

    /** Latest unlocks (newest first) that still exist. */
    public List<AchievementLogic.Unlock> recent(PlayerSession s) {
        List<AchievementLogic.Unlock> out = new ArrayList<>();
        for (String r : read(s).recent) {
            int i = r.lastIndexOf('#');
            if (i <= 0) continue;
            AchievementDef d = def(r.substring(0, i));
            int t;
            try {
                t = Integer.parseInt(r.substring(i + 1));
            } catch (NumberFormatException e) {
                continue;
            }
            if (d != null && t >= 0 && t < d.tiers().size()) out.add(new AchievementLogic.Unlock(d, t));
        }
        return out;
    }

    /** Unspent cosmetic tokens (꾸밈 증표) of the account. */
    public int tokens(PlayerSession s) {
        return logic().tokens(read(s));
    }

    /** Cosmetic tokens earned by every unlocked tier of the account (spent or not). */
    public int tokensEarned(PlayerSession s) {
        return logic().tokensEarned(read(s));
    }

    /**
     * Spends cosmetic tokens for a cosmetic purchase (token titles here; a wardrobe module may use the same API).
     * False, with nothing spent, when the balance is short.
     */
    public boolean spendTokens(PlayerSession s, int amount, String reason) {
        if (!logic().spendTokens(s.account().get(DATA), amount)) return false;
        ctx.plugin.getLogger().fine(() -> "Achievement tokens -" + amount + " for " + s.player().getName() + " (" + reason + ")");
        onChange.accept(s);
        return true;
    }

    /** Outcome of a token title exchange. Lang {@code progression.title.exchange.<id>}. */
    public enum Exchange {
        OK, UNKNOWN, NOT_FOR_SALE, OWNED, NO_TOKENS;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Exchanges cosmetic tokens for a title with a {@code cost}. The title is granted only after the tokens are spent. */
    public Exchange exchangeTitle(PlayerSession s, String titleId) {
        gg.resona.progression.title.TitleDef t = titles.def(titleId);
        if (t == null) return Exchange.UNKNOWN;
        if (!t.exchangeable()) return Exchange.NOT_FOR_SALE;
        if (titles.owns(s, titleId)) return Exchange.OWNED;
        if (!spendTokens(s, t.cost(), "title:" + titleId)) return Exchange.NO_TOKENS;
        titles.grant(s, titleId);
        return Exchange.OK;
    }

    /** Character slots of the account earned through achievement points (paid or not). */
    public int earnedSlots(PlayerSession s) {
        return AchievementLogic.earnedSlots(points(s), ctx.config().slotThresholds());
    }

    // ------------------------------------------------------------------ engine

    public void onActivity(PlayerSession s, Activity activity, String key, long amount, Map<String, String> context,
                           Map<String, String> attributes) {
        if (!logic().listens(activity)) return;
        AchievementData d = s.account().get(DATA);
        List<AchievementLogic.Unlock> unlocks = logic().onActivity(d, activity, key, amount, context, attributes);
        if (!unlocks.isEmpty()) handle(s, unlocks, true);
    }

    /** Re-reads state achievements now. */
    public void evaluateStates(PlayerSession s, boolean notify) {
        if (!s.hasCharacter()) return;
        AchievementData d = s.account().data().get(DATA);
        List<AchievementLogic.Unlock> unlocks = logic().evaluateStates(d, states.apply(s));
        if (!unlocks.isEmpty()) {
            s.account().data().markDirty();
            handle(s, unlocks, notify);
        }
    }

    /** Asks for a state evaluation at the end of the tick (several changes in one tick evaluate once). */
    public void requestStates(PlayerSession s) {
        pendingStates.add(s.uuid());
        if (flushScheduled) return;
        flushScheduled = true;
        Bukkit.getScheduler().runTask(ctx.plugin, this::flush);
    }

    private void flush() {
        flushScheduled = false;
        List<UUID> ids = List.copyOf(pendingStates);
        pendingStates.clear();
        for (UUID id : ids) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            PlayerSession s = ctx.session(p);
            if (s != null) evaluateStates(s, true);
        }
    }

    /** Character load: tiers already reached by stored counters, state metrics, rewards owed. */
    public void sync(PlayerSession s) {
        AchievementData d = s.account().data().get(DATA);
        List<AchievementLogic.Unlock> unlocks = logic().reconcile(d);
        if (!unlocks.isEmpty()) {
            s.account().data().markDirty();
            handle(s, unlocks, false);
        }
        evaluateStates(s, true);
        for (AchievementDef def : all()) {
            int t = tier(s, def);
            for (int i = 0; i < t; i++) {
                String title = def.tiers().get(i).title();
                if (title != null) titles.grant(s, title);
            }
        }
        paySlots(s);
    }

    private void handle(PlayerSession s, List<AchievementLogic.Unlock> unlocks, boolean notify) {
        AchievementData d = s.account().get(DATA);
        long now = System.currentTimeMillis();
        Player p = s.player();
        for (AchievementLogic.Unlock u : unlocks) {
            AchievementLogic.remember(d, u, now, ctx.config().recent());
            AchievementDef.Tier t = u.tierDef();
            if (notify) announce(p, u);
            if (t.title() != null) titles.grant(s, t.title());
        }
        paySlots(s);
        onChange.accept(s);
        // nested ACHIEVEMENT events may unlock "meta" achievements; bounded because every tier unlocks once
        if (depth < 4) {
            depth++;
            try {
                for (AchievementLogic.Unlock u : unlocks) {
                    RpgActivityEvent.fire(p, Activity.ACHIEVEMENT, u.def().id(), u.tier() + 1,
                            Map.of("medal", u.tierDef().medal().id(), "category", u.def().category().id()));
                }
            } finally {
                depth--;
            }
        }
        requestStates(s);
    }

    private void announce(Player p, AchievementLogic.Unlock u) {
        AchievementDef.Tier t = u.tierDef();
        Component name = name(u.def());
        Component medal = Messages.get("progression.medal." + t.medal().id());
        if (ctx.hud != null) {
            ctx.hud.notify(p, Toast.of(Toast.Kind.ACHIEVE, Messages.get("progression.achievement.toast",
                            Text.ph("name", name), Text.ph("medal", medal), Text.ph("points", t.points())))
                    .withPriority(t.broadcast() ? Toast.Priority.HIGH : Toast.Priority.NORMAL).withMillis(5000));
        }
        Messages.send(p, "progression.achievement.chat", Text.ph("name", name), Text.ph("medal", medal), Text.ph("points", t.points()));
        if (t.tokens() > 0) Messages.send(p, "progression.achievement.tokens_gained", Text.ph("tokens", t.tokens()));
        p.playSound(p.getLocation(), t.broadcast() ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_PLAYER_LEVELUP,
                0.7f, t.broadcast() ? 1.0f : 1.5f);
        if (t.broadcast() && ctx.config().broadcast()) {
            Component line = Messages.get("progression.achievement.broadcast", Text.ph("player", p.getName()),
                    Text.ph("name", name), Text.ph("medal", medal));
            for (Player o : Bukkit.getOnlinePlayers()) if (o != p) o.sendMessage(line);
            Bukkit.getConsoleSender().sendMessage(line);
        }
    }

    public Component name(AchievementDef d) {
        return Text.mm(d.name());
    }

    private void paySlots(PlayerSession s) {
        int[] th = ctx.config().slotThresholds();
        int points = points(s);
        int max = ctx.plugin.profiles().maxSlots();
        for (int value : th) {
            if (points < value) break;
            AchievementData d = s.account().data().get(DATA);
            if (d.slotRewards.contains(value)) continue;
            if (s.account().unlockedSlots() >= max) {
                // nothing to give now; paid once the server allows more slots
                continue;
            }
            s.account().get(DATA).slotRewards.add(value);
            s.account().unlockedSlots(s.account().unlockedSlots() + 1);
            Messages.send(s.player(), "progression.achievement.slot", Text.ph("points", value),
                    Text.ph("slots", s.account().unlockedSlots()));
            if (ctx.hud != null) {
                ctx.hud.notify(s.player(), Toast.of(Toast.Kind.ACHIEVE, Messages.get("progression.achievement.slot_toast"))
                        .withPriority(Toast.Priority.HIGH));
            }
        }
    }

    // ------------------------------------------------------------------ admin

    /** Unlocks tiers up to {@code tiers} (1-based count) without the event. */
    public boolean grant(PlayerSession s, AchievementDef d, int tiers) {
        int have = tier(s, d);
        int want = Math.clamp(tiers, 0, d.tiers().size());
        if (want <= have) return false;
        AchievementData data = s.account().get(DATA);
        data.tiers.put(d.id(), want);
        List<AchievementLogic.Unlock> unlocks = new ArrayList<>();
        for (int t = have; t < want; t++) unlocks.add(new AchievementLogic.Unlock(d, t));
        handle(s, unlocks, true);
        return true;
    }

    /** Clears progress of one achievement (titles and slots already granted stay). */
    public void reset(PlayerSession s, AchievementDef d) {
        AchievementData data = s.account().get(DATA);
        data.tiers.remove(d.id());
        data.counters.remove(d.id());
        data.distinct.remove(d.id());
        data.unlockedAt.remove(d.id());
        data.recent.removeIf(r -> r.startsWith(d.id() + "#"));
        onChange.accept(s);
    }

    /** Clears every achievement of the account (titles and slots already granted stay). */
    public void resetAll(PlayerSession s) {
        AchievementData data = s.account().get(DATA);
        AchievementData fresh = new AchievementData();
        fresh.slotRewards.addAll(data.slotRewards);
        fresh.tokensSpent = data.tokensSpent; // titles bought with them stay, like slots
        s.account().data().set(DATA, fresh);
        s.account().data().markDirty();
        onChange.accept(s);
    }
}
