package gg.resona.progression.reputation;

import gg.resona.core.event.Activity;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Ctx;
import gg.resona.progression.common.RewardItems;
import gg.resona.progression.title.TitleService;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Faction reputation (평판), per character. Sources: quest and bounty rewards (through the quest module's
 * {@code ReputationHook}), kills of the faction's enemies (content {@code kills}, capped per day) and admin commands.
 * Ranks gate shop entries ({@code ShopService.ReputationHook}) and grant titles and one-time item rewards; both key off
 * the best rank ever reached, so losing reputation later never takes them back. Main thread only.
 */
public final class ReputationService {

    public static final DataKey<ReputationData> DATA = DataKey.character("progression.reputation", ReputationData.class, ReputationData::new);

    private final Ctx ctx;
    private final TitleService titles;
    private Consumer<PlayerSession> onChange = s -> {
    };

    public ReputationService(Ctx ctx, TitleService titles) {
        this.ctx = ctx;
        this.titles = titles;
    }

    public void onChange(Consumer<PlayerSession> listener) {
        this.onChange = listener;
    }

    // ------------------------------------------------------------------ queries

    public List<FactionDef> factions() {
        return ctx.content().factions();
    }

    public @Nullable FactionDef faction(String id) {
        return id == null ? null : ctx.content().factionMap().get(id);
    }

    public int value(PlayerSession s, FactionDef f) {
        return f.table().clamp(s.character().peek(DATA).values.getOrDefault(f.id(), 0));
    }

    public int rank(PlayerSession s, FactionDef f) {
        return f.table().rank(value(s, f));
    }

    /** Current rank of a faction id, -1 when the faction is unknown. */
    public int rank(PlayerSession s, String faction) {
        FactionDef f = faction(faction);
        return f == null ? -1 : rank(s, f);
    }

    /** Highest rank ever reached (never lower than the current one). */
    public int best(PlayerSession s, FactionDef f) {
        return Math.max(rank(s, f), Math.min(f.table().ranks(), s.character().peek(DATA).best.getOrDefault(f.id(), 0)));
    }

    public boolean claimed(PlayerSession s, FactionDef f, int rank) {
        return s.character().peek(DATA).claimed.contains(f.id() + "#" + rank);
    }

    /** Reward ranks reached but not yet claimed. */
    public int claimable(PlayerSession s, FactionDef f) {
        int n = 0;
        int best = best(s, f);
        for (int r : f.rankRewards().keySet()) if (r <= best && !claimed(s, f, r)) n++;
        return n;
    }

    /** Kill reputation still available today for a faction. */
    public int killRoomToday(PlayerSession s, FactionDef f) {
        ReputationData d = s.character().peek(DATA);
        int used = d.killDay == today() ? d.killToday.getOrDefault(f.id(), 0) : 0;
        return Math.max(0, f.killDailyCap() - used);
    }

    // ------------------------------------------------------------------ mutations

    /**
     * Adds (negative: removes) reputation, clamped to the faction's floor and top threshold. Notifies rank changes and
     * grants rank titles. Returns the change actually applied.
     */
    public int add(PlayerSession s, String faction, int amount, String reason, boolean notify) {
        FactionDef f = faction(faction);
        if (f == null || amount == 0) return 0;
        int before = value(s, f);
        int after = f.table().clamp((long) before + amount);
        if (after == before) return 0;
        ReputationData d = s.character().get(DATA);
        d.values.put(f.id(), after);
        int r0 = f.table().rank(before);
        int r1 = f.table().rank(after);
        Player p = s.player();
        if (notify) {
            Messages.send(p, amount > 0 ? "progression.reputation.gain" : "progression.reputation.loss",
                    Text.ph("faction", f.name()), Text.ph("amount", Math.abs(after - before)));
        }
        if (r1 != r0) {
            if (ctx.hud != null) {
                ctx.hud.notify(p, Toast.of(r1 > r0 ? Toast.Kind.LEVEL : Toast.Kind.WARN,
                        Messages.get(r1 > r0 ? "progression.reputation.rank_up" : "progression.reputation.rank_down",
                                Text.ph("faction", f.name()), Text.ph("rank", f.rankName(r1)))).withPriority(Toast.Priority.HIGH));
            }
            if (r1 > r0) p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 1.4f);
        }
        int bestBefore = d.best.getOrDefault(f.id(), 0);
        if (r1 > bestBefore) {
            d.best.put(f.id(), r1);
            grantRankTitles(s, f, r1);
            for (int r = bestBefore + 1; r <= r1; r++) {
                if (f.rankRewards().containsKey(r)) Messages.send(p, "progression.reputation.reward_ready",
                        Text.ph("faction", f.name()), Text.ph("rank", f.rankName(r)));
            }
        }
        ctx.plugin.getLogger().fine(() -> "Reputation " + f.id() + " " + before + " -> " + after + " for " + p.getName() + " (" + reason + ")");
        onChange.accept(s);
        return after - before;
    }

    /** Sets the reputation directly (admin). */
    public void set(PlayerSession s, FactionDef f, int value) {
        int now = value(s, f);
        add(s, f.id(), f.table().clamp(value) - now, "admin", false);
    }

    private void grantRankTitles(PlayerSession s, FactionDef f, int best) {
        for (Map.Entry<Integer, String> e : f.rankTitles().entrySet()) {
            if (e.getKey() <= best) titles.grant(s, e.getValue());
        }
    }

    /** Re-grants titles owed by the best ranks (character load: titles are account-wide, ranks per character). */
    public void sync(PlayerSession s) {
        for (FactionDef f : factions()) {
            int best = best(s, f);
            if (best > s.character().peek(DATA).best.getOrDefault(f.id(), 0)) s.character().get(DATA).best.put(f.id(), best);
            grantRankTitles(s, f, best);
        }
    }

    /**
     * Reputation from an activity matching a faction's {@code kills} rules: the highest matching rule per faction,
     * capped per day.
     */
    public void onActivity(PlayerSession s, Activity activity, String key, Map<String, String> context, Map<String, String> attributes) {
        for (FactionDef f : factions()) {
            int gain = 0;
            for (FactionDef.KillRule r : f.kills()) {
                if (r.filter().matches(activity, key, context, attributes)) gain = Math.max(gain, r.amount());
            }
            if (gain <= 0) continue;
            int room = killRoomToday(s, f);
            if (room <= 0) continue;
            int applied = Math.min(gain, room);
            ReputationData d = s.character().get(DATA);
            long day = today();
            if (d.killDay != day) {
                d.killDay = day;
                d.killToday.clear();
            }
            int done = add(s, f.id(), applied, "kill:" + key, false);
            if (done > 0) {
                d.killToday.merge(f.id(), done, Integer::sum);
                if (killRoomToday(s, f) <= 0) Messages.send(s.player(), "progression.reputation.kill_cap", Text.ph("faction", f.name()));
            }
        }
    }

    /** Claims the item reward of a reached rank. */
    public boolean claim(PlayerSession s, FactionDef f, int rank) {
        List<FactionDef.ItemReward> rewards = f.rankRewards().get(rank);
        if (rewards == null || rank > best(s, f) || claimed(s, f, rank) || ctx.items == null) return false;
        List<ItemStack> stacks = new ArrayList<>();
        for (FactionDef.ItemReward r : rewards) {
            ItemStack st = RewardItems.create(ctx.items, r.item(), r.amount(), s.level());
            if (st == null || st.isEmpty()) {
                ctx.plugin.getLogger().warning("Progression: reputation reward item '" + r.item() + "' of " + f.id() + " cannot be created");
                return false;
            }
            stacks.add(st);
        }
        s.character().get(DATA).claimed.add(f.id() + "#" + rank);
        ctx.items.give(s.player(), stacks.toArray(ItemStack[]::new));
        Messages.send(s.player(), "progression.reputation.claimed", Text.ph("faction", f.name()), Text.ph("rank", f.rankName(rank)));
        onChange.accept(s);
        return true;
    }

    /** Admin: clears every faction of the character. */
    public void reset(PlayerSession s) {
        s.character().data().set(DATA, new ReputationData());
        s.character().data().markDirty();
        onChange.accept(s);
    }

    private long today() {
        var c = ctx.config();
        return Instant.now().atZone(c.zone()).minusHours(c.resetHour()).toLocalDate().toEpochDay();
    }
}
