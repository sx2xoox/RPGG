package gg.resona.mob.reward;

import gg.resona.combat.Contributions;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.mob.boss.RegionBosses;
import gg.resona.mob.hook.RewardPolicy;
import gg.resona.mob.logic.RewardMath;
import gg.resona.mob.model.LootSpec;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobRuntime;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import gg.resona.stat.Stat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Kill rewards for custom mobs. Credit goes to the killing blow plus every player with at least
 * {@code rewards.credit-share} of the damage; each credited player gets full XP (minions reduced), gold from the
 * definition's bounty and a personal loot roll. Bosses roll loot only for contributors at or above the boss's
 * {@code loot_share}. World boss kills broadcast the top contributors.
 */
public final class KillRewards implements Listener {

    private final MobRuntime rt;
    private final SessionRegistry sessions;
    private final LevelService levels;
    private final RegionBosses dens;

    public KillRewards(MobRuntime rt, RegionBosses dens) {
        this.rt = rt;
        this.dens = dens;
        this.sessions = rt.plugin.sessions();
        this.levels = rt.plugin.levels();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(CombatKillEvent e) {
        if (!(e.victim() instanceof ActiveMob m) || m.rewarded) return;
        m.rewarded = true;
        try {
            reward(m, e.killer(), e.contributions(), e.location());
        } catch (Exception ex) {
            rt.plugin.getLogger().log(Level.SEVERE, "Rewarding kill of " + m.def.id() + " failed", ex);
        }
    }

    private void reward(ActiveMob m, Player killer, Contributions c, Location at) {
        MobDef def = m.def;
        List<Player> credited = new ArrayList<>();
        // Bosses credit everyone at or above their loot share (5%) so each of them gets a personal roll.
        double minShare = m.boss != null ? Math.min(rt.config.creditShare(), m.boss.spec.lootShare()) : rt.config.creditShare();
        for (UUID id : RewardMath.credited(c, killer == null ? null : killer.getUniqueId(), minShare)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline() && sessions.active(p) != null) credited.add(p);
        }
        if (credited.isEmpty()) return;
        List<RewardPolicy.Share> shares = shares(killer, credited);
        Map<String, String> ctx = new HashMap<>();
        ctx.put("rank", m.rank.name().toLowerCase(Locale.ROOT));
        if (m.zone != null) ctx.put("zone", m.zone);
        if (m.options.tag() != null) ctx.put("tag", m.options.tag());
        WalletService wallet = rt.plugin.services().find(WalletService.class).orElse(null);
        boolean loot = !m.options.noLoot() && !m.options.minion() && !m.options.noRewards();
        LootSpec.Roll roll = loot ? def.loot().forRank(m.rank) : null;
        var rng = ThreadLocalRandom.current();
        boolean region = RegionBosses.of(m);
        if (region) dens.killed(m);
        for (RewardPolicy.Share share : shares) {
            Player p = share.player();
            PlayerSession s = sessions.active(p);
            if (s == null) continue;
            if (region && share.loot() && !RegionBosses.claim(s, def.id(), RegionBosses.today(rt))) {
                // the second time in a day: only what can be cut off it
                if (eligibleForLoot(m, p, killer, c)) rt.items.rollAndDrop(def.loot().forRank(m.rank).table() + RegionBosses.AGAIN, p, at, m.level);
                Messages.send(p, "mob.region.again", Text.ph("name", m.displayName()));
            } else if (!m.options.noRewards()) {
                double factor = share.xpFactor() * (m.options.minion() ? rt.config.minionXp() : 1);
                // Rift mobs keep the share of a level bar they paid before the curve change (below 100).
                if ("rift".equals(m.options.zone())) factor *= gg.resona.core.balance.Balance.riftXpScale(m.level);
                long xp = RewardMath.xp(m.level, m.rank, s.level(), def.xp(), factor);
                if (xp > 0) levels.grant(s, xp, LevelService.Source.MOB);
                // gold is part of the loot: XP-only shares (party members nearby who did not fight) get none
                if (loot && share.loot() && wallet != null && def.gold() != null) {
                    long gold = RewardMath.gold(def.gold().roll(rng), s.stat(Stat.GOLD_BONUS));
                    if (gold > 0) wallet.deposit(s, Currency.GOLD, gold, "mob:" + def.id());
                }
                if (roll != null && share.loot() && eligibleForLoot(m, p, killer, c)) {
                    for (int i = 0; i < roll.rolls(); i++) rt.items.rollAndDrop(roll.table(), p, at, m.level);
                }
            }
            RpgActivityEvent.fire(p, Activity.KILL, def.id(), 1, ctx);
        }
        if (m.rank == MobRank.WORLD_BOSS) worldBossKill(m, c);
    }

    private List<RewardPolicy.Share> shares(Player killer, List<Player> credited) {
        RewardPolicy policy = rt.rewardPolicy();
        if (policy != null) {
            try {
                List<RewardPolicy.Share> out = policy.recipients(killer, List.copyOf(credited));
                if (out != null) return out;
            } catch (Exception ex) {
                rt.plugin.getLogger().log(Level.SEVERE, "Reward policy failed; using default credit", ex);
            }
        }
        List<RewardPolicy.Share> out = new ArrayList<>(credited.size());
        for (Player p : credited) out.add(new RewardPolicy.Share(p, 1.0, true));
        return out;
    }

    private static boolean eligibleForLoot(ActiveMob m, Player p, Player killer, Contributions c) {
        if (m.boss == null) return true;
        if (killer != null && killer.getUniqueId().equals(p.getUniqueId()) && c.isEmpty()) return true;
        return c.share(p.getUniqueId()) >= m.boss.spec.lootShare();
    }

    private void worldBossKill(ActiveMob m, Contributions c) {
        List<RewardMath.Rank> board = RewardMath.leaderboard(c, rt.config.worldBoss().leaderboardSize());
        Component name = m.displayName();
        List<Component> lines = new ArrayList<>();
        for (RewardMath.Rank r : board) {
            var off = Bukkit.getOfflinePlayer(r.player());
            String who = off.getName() == null ? "?" : off.getName();
            lines.add(Messages.get("mob.worldboss.rank_line", Text.ph("place", r.place()), Text.ph("player", who),
                    Text.ph("damage", Formats.compact(r.damage())), Text.ph("share", Formats.percent(r.share()))));
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            Messages.send(p, "mob.worldboss.defeated", Text.ph("name", name));
            for (Component line : lines) p.sendMessage(line);
        }
        Map<UUID, Integer> place = new HashMap<>();
        List<RewardMath.Rank> all = RewardMath.leaderboard(c, Integer.MAX_VALUE);
        for (RewardMath.Rank r : all) place.put(r.player(), r.place());
        for (Map.Entry<UUID, Integer> en : place.entrySet()) {
            Player p = Bukkit.getPlayer(en.getKey());
            if (p != null && sessions.active(p) != null) {
                RpgActivityEvent.fire(p, Activity.WORLD_BOSS, m.def.id(), en.getValue());
            }
        }
    }
}
