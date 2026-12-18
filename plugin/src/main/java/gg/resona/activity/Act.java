package gg.resona.activity;

import gg.resona.ResonaPlugin;
import gg.resona.activity.board.Leaderboards;
import gg.resona.activity.data.ActivityAccount;
import gg.resona.activity.data.ActivityData;
import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.CommissionDef;
import gg.resona.activity.model.FishSpecies;
import gg.resona.activity.model.MilestoneDef;
import gg.resona.activity.model.RaceDef;
import gg.resona.activity.model.TournamentDef;
import gg.resona.core.balance.Balance;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profile.DataKey;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.reputation.ReputationService;
import gg.resona.progression.title.TitleService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/** Shared context of the activity subsystems: content, config, data keys and the payout path. Main thread. */
public final class Act {

    public static final DataKey<ActivityData> DATA = DataKey.character("activity.progress", ActivityData.class, ActivityData::new);
    public static final DataKey<ActivityAccount> ACCOUNT = DataKey.account("activity.account", ActivityAccount.class, ActivityAccount::new);

    public final ResonaPlugin plugin;
    public volatile ActivityConfig config;
    public final ContentRegistry<FishSpecies> fish;
    public final ContentRegistry<TournamentDef> tournaments;
    public final ContentRegistry<CommissionDef> commissions;
    public final ContentRegistry<MilestoneDef> milestones;
    public final ContentRegistry<RaceDef> races;
    public final Leaderboards boards;

    Act(ResonaPlugin plugin, ActivityConfig config, ContentRegistry<FishSpecies> fish, ContentRegistry<TournamentDef> tournaments,
        ContentRegistry<CommissionDef> commissions, ContentRegistry<MilestoneDef> milestones, ContentRegistry<RaceDef> races) {
        this.plugin = plugin;
        this.config = config;
        this.fish = fish;
        this.tournaments = tournaments;
        this.commissions = commissions;
        this.milestones = milestones;
        this.races = races;
        this.boards = new Leaderboards(plugin);
    }

    public <T> Optional<T> find(Class<T> type) {
        return plugin.services().find(type);
    }

    public @Nullable HudService hud() {
        return find(HudService.class).orElse(null);
    }

    public @Nullable ZoneService zones() {
        return find(ZoneService.class).orElse(null);
    }

    public @Nullable PlayerSession session(@Nullable Player p) {
        if (p == null) return null;
        PlayerSession s = plugin.sessions().active(p);
        return s != null && s.hasCharacter() ? s : null;
    }

    public ActivityData data(PlayerSession s) {
        return s.get(DATA);
    }

    public ActivityData peek(PlayerSession s) {
        return s.character().peek(DATA);
    }

    public ActivityAccount account(PlayerSession s) {
        return s.get(ACCOUNT);
    }

    public @Nullable String zoneId(Location at) {
        ZoneService z = zones();
        if (z == null || at == null) return null;
        ZoneDef d = z.zoneAt(at);
        return d == null ? null : d.id();
    }

    public int zoneLevel(String zoneId) {
        ZoneService z = zones();
        if (z == null) return 1;
        return z.zone(zoneId).map(d -> Math.max(1, d.levelMin())).orElse(1);
    }

    public Component zoneName(String zoneId) {
        ZoneService z = zones();
        if (z == null) return Component.text(zoneId);
        return z.zone(zoneId).map(z::displayName).orElse(Component.text(zoneId));
    }

    public long now() {
        return System.currentTimeMillis();
    }

    /** Experience of {@code mobs} same-level normal mobs at {@code level}. */
    public static long xpFor(double mobs, int level) {
        return Math.round(Balance.mobXp(Math.clamp(level, 1, Balance.MAX_LEVEL), Balance.MobRank.NORMAL) * Math.max(0, mobs));
    }

    /**
     * Pays a reward at {@code level} and returns the lines that describe it (for a toast or a chat summary).
     * {@code source} is the audit key ({@code activity.progress.xp}).
     */
    public List<Component> pay(PlayerSession s, ActReward r, int level, String reason, String source) {
        List<Component> out = new ArrayList<>();
        if (r == null || r.isEmpty()) return out;
        Player p = s.player();
        long xp = xpFor(r.xp(), level);
        if (xp > 0) {
            long got = plugin.levels().grant(s, xp, LevelService.Source.EVENT);
            data(s).xp.merge(source, got, Long::sum);
            out.add(Messages.get("activity.reward.xp", Text.ph("amount", Formats.integer(got))));
        }
        WalletService w = find(WalletService.class).orElse(null);
        long gold = r.goldMax() > r.goldMin() ? ThreadLocalRandom.current().nextLong(r.goldMin(), r.goldMax() + 1) : r.goldMin();
        if (w != null && gold > 0) {
            w.deposit(s, Currency.GOLD, gold, reason);
            out.add(Messages.get("activity.reward.gold", Text.ph("amount", Formats.integer(gold))));
        }
        if (w != null && r.seals() > 0) {
            w.deposit(s, Currency.ARTISAN_SEAL, r.seals(), reason);
            out.add(Messages.get("activity.reward.seals", Text.ph("amount", Formats.integer(r.seals()))));
        }
        ReputationService rep = find(ReputationService.class).orElse(null);
        if (rep != null) for (Map.Entry<String, Integer> e : r.reputation().entrySet()) rep.add(s, e.getKey(), e.getValue(), reason, true);
        TitleService titles = find(TitleService.class).orElse(null);
        if (titles != null) {
            for (String t : r.titles()) {
                if (!titles.owns(s, t) && titles.grant(s, t)) {
                    var def = titles.def(t);
                    if (def != null) out.add(Messages.get("activity.reward.title", Text.ph("title", titles.name(def))));
                }
            }
        }
        ItemService items = find(ItemService.class).orElse(null);
        if (items != null && !r.items().isEmpty()) {
            List<ItemStack> stacks = new ArrayList<>();
            for (Map.Entry<String, Integer> e : r.items().entrySet()) {
                ItemStack it = items.create(e.getKey(), Math.max(1, e.getValue()));
                if (it != null) stacks.add(it);
            }
            if (!stacks.isEmpty()) items.give(p, stacks.toArray(ItemStack[]::new));
            for (ItemStack it : stacks) out.add(Messages.get("activity.reward.item", Text.ph("item", itemName(it)), Text.ph("amount", it.getAmount())));
        }
        return out;
    }

    public static Component itemName(ItemStack it) {
        var meta = it.getItemMeta();
        if (meta != null && meta.hasItemName()) return meta.itemName();
        if (meta != null && meta.hasDisplayName()) return meta.displayName();
        return Component.translatable(it.getType().translationKey());
    }

    public void toast(Player p, Toast.Kind kind, Component text, String key, int millis) {
        HudService h = hud();
        if (h != null) h.notify(p, Toast.of(kind, text).withKey(key).withPriority(Toast.Priority.HIGH).withMillis(millis));
        else p.sendActionBar(text);
    }

    /** Joins reward lines with the separator used across the module. */
    public static Component join(List<Component> parts) {
        return Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Messages.get("activity.reward.sep")), parts);
    }
}
