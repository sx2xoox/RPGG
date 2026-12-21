package gg.resona.dungeon.run;

import gg.resona.core.balance.Balance;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.dungeon.RiftConfig;
import gg.resona.dungeon.data.LeaderboardRepo;
import gg.resona.dungeon.data.RiftProgress;
import gg.resona.dungeon.logic.KeystoneRules;
import gg.resona.dungeon.logic.RiftScaling;
import gg.resona.dungeon.logic.RiftSeason;
import gg.resona.item.ItemService;
import gg.resona.item.loot.LootDrop;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Pays out a completed run: currencies, gear, XP, keystones, progress, leaderboard and the activity event. */
final class RiftRewards {

    private final RiftManager mgr;

    RiftRewards(RiftManager mgr) {
        this.mgr = mgr;
    }

    /** AFK rule: in a party, a member who dealt under the threshold share, took no damage and cast (almost) nothing earns nothing. */
    static boolean afk(RunMember m, double totalDamage, int partySize, double minShare, int minCasts) {
        if (partySize <= 1) return false;
        double share = totalDamage <= 0 ? 0 : m.damageDealt / totalDamage;
        return share < minShare && m.damageTaken <= 0 && m.skillCasts < minCasts;
    }

    void complete(RiftRun run) {
        RiftConfig c = mgr.config();
        long elapsed = run.elapsed(run.finishedAt);
        boolean timed = elapsed <= run.limitMillis;
        int upgrade = timed ? KeystoneRules.upgrade(RiftScaling.remaining(elapsed, run.limitMillis)) : 0;
        RiftSeason season = mgr.season();

        List<RunMember> present = run.activeMembers();
        double total = 0;
        for (RunMember m : present) total += m.damageDealt;

        long crystals = RiftScaling.crystals(run.tier, c.crystalsBase(), c.crystalsPerTier(), timed);
        long shards = RiftScaling.shards(run.tier, c.shardsBase(), c.shardsPerTier(), timed);
        long xp = Math.round(Balance.mobXp(run.mobLevel, MobRank.BOSS) * (1 + c.clearXpPerTier() * (run.tier - 1))
                * Balance.riftClearScale(run.mobLevel) * (timed ? 1 : 0.5));
        String table = timed ? c.guardianTable() : c.overtimeTable();

        WalletService wallet = mgr.wallet();
        ItemService items = mgr.items();
        LevelService levels = mgr.plugin().levels();
        List<LeaderboardRepo.Member> board = new ArrayList<>();
        boolean openerSettled = false;

        for (RunMember m : present) {
            Player p = Bukkit.getPlayer(m.uuid);
            PlayerSession s = p == null ? null : mgr.plugin().sessions().active(p);
            if (s == null || !s.hasCharacter() || s.character().id() != m.characterId || !m.online) continue;
            if (afk(m, total, present.size(), c.afkDamageShare(), c.afkSkillCasts())) {
                Messages.send(p, "dungeon.reward.afk");
                continue;
            }
            int ilvl = run.rewardItemLevel(m);
            if (wallet != null) {
                wallet.deposit(s, Currency.RIFT_CRYSTAL, crystals, "rift_clear");
                wallet.deposit(s, Currency.SHARD, shards, "rift_clear");
            }
            int gear = 0;
            if (items != null && items.hasLootTable(table)) {
                List<ItemStack> stacks = new ArrayList<>();
                for (LootDrop d : items.roll(table, RiftManager.lootContext(items, p, ilvl, run.tier))) {
                    switch (d) {
                        case LootDrop.ItemDrop i -> stacks.add(i.stack());
                        case LootDrop.CurrencyDrop cd -> {
                            if (wallet != null) wallet.deposit(s, cd.currency(), cd.amount(), "rift_clear");
                        }
                    }
                }
                gear = stacks.size();
                if (!stacks.isEmpty()) items.give(p, stacks.toArray(ItemStack[]::new));
            }
            long gained = xp > 0 ? levels.grant(s, xp, LevelService.Source.DUNGEON) : 0;

            RiftProgress pr = mgr.progress(s);
            int before = pr.keystone;
            if (timed) pr.keystone = KeystoneRules.afterTimed(pr.keystone, run.tier, upgrade, c.keystoneCap());
            else if (m.opener) pr.keystone = KeystoneRules.afterOvertime(pr.keystone, run.tier, true);
            pr.keystone = Math.clamp(pr.keystone, KeystoneRules.MIN, c.keystoneCap());
            pr.clears++;
            if (pr.season != season.index()) {
                pr.season = season.index();
                pr.seasonBestTier = 0;
                pr.seasonBestTimeMillis = 0;
            }
            if (timed) {
                pr.timedClears++;
                if (better(run.tier, elapsed, pr.bestTier, pr.bestTimeMillis)) {
                    pr.bestTier = run.tier;
                    pr.bestTimeMillis = elapsed;
                }
                if (better(run.tier, elapsed, pr.seasonBestTier, pr.seasonBestTimeMillis)) {
                    pr.seasonBestTier = run.tier;
                    pr.seasonBestTimeMillis = elapsed;
                }
                board.add(new LeaderboardRepo.Member(m.characterId, s.account().name(), m.name, m.classId));
            }

            p.showTitle(Title.title(Messages.get(timed ? "dungeon.reward.title_timed" : "dungeon.reward.title_overtime"),
                    Messages.get(timed ? "dungeon.reward.subtitle_timed" : "dungeon.reward.subtitle_overtime",
                            Text.ph("time", RiftRun.clock(elapsed)), Text.ph("upgrade", upgrade)),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(3000), Duration.ofMillis(800))));
            p.playSound(p.getLocation(), timed ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.BLOCK_BEACON_DEACTIVATE, 0.9f, 1f);
            Messages.send(p, "dungeon.reward.summary",
                    Text.ph("theme", run.themeName()), Text.ph("tier", run.tier),
                    Text.ph("time", RiftRun.clock(elapsed)), Text.ph("limit", RiftRun.clock(run.limitMillis)),
                    Text.ph("crystals", Formats.integer(crystals)), Text.ph("shards", Formats.integer(shards)),
                    Text.ph("xp", Formats.integer(gained)), Text.ph("items", gear), Text.ph("ilvl", ilvl));
            if (pr.keystone != before) {
                Messages.send(p, pr.keystone > before ? "dungeon.keystone.raised" : "dungeon.keystone.lowered",
                        Text.ph("from", before), Text.ph("to", pr.keystone));
            }

            Map<String, String> ctx = new LinkedHashMap<>();
            ctx.put("time_seconds", String.valueOf(elapsed / 1000));
            ctx.put("party_size", String.valueOf(present.size()));
            ctx.put("timed", String.valueOf(timed));
            ctx.put("tier", String.valueOf(run.tier));
            ctx.put("rift", run.runId);
            RpgActivityEvent.fire(p, Activity.DUNGEON_CLEAR, run.theme.id(), run.tier, ctx);
            if (m.opener) openerSettled = true;
        }
        // an opener who was offline or idle at the end still loses the key on overtime (forfeits already paid it)
        RunMember op = run.members.get(run.opener);
        if (!timed && !openerSettled && op != null && op.present) {
            mgr.adjustKeystone(op, k -> KeystoneRules.afterOvertime(k, run.tier, true));
        }

        if (!board.isEmpty()) record(run, season, elapsed, board);
    }

    static boolean better(int tier, long time, int bestTier, long bestTime) {
        return tier > bestTier || tier == bestTier && (bestTime <= 0 || time < bestTime);
    }

    private void record(RiftRun run, RiftSeason season, long elapsed, List<LeaderboardRepo.Member> board) {
        RiftConfig c = mgr.config();
        StringBuilder mods = new StringBuilder();
        for (var m : run.modifiers) {
            if (!mods.isEmpty()) mods.append(',');
            mods.append(m.id());
        }
        int party = board.size();
        LeaderboardRepo repo = mgr.repo();
        repo.record(season.index(), run.runId, run.tier, elapsed, run.theme.id(), mods.toString(), board, System.currentTimeMillis())
                .thenCompose(ranks -> repo.partyRank(season.index(), run.runId, party, run.tier, elapsed, board)
                        .thenApply(pr -> Map.entry(ranks, pr.rank())))
                .whenComplete((res, err) -> mgr.plugin().sync(() -> {
                    if (err != null) {
                        mgr.plugin().getLogger().log(Level.WARNING, "Could not record rift clear " + run.runId, err);
                        return;
                    }
                    announce(run, board, res.getKey(), res.getValue(), elapsed, c.broadcastTop());
                }));
    }

    /** Personal rank lines always; server broadcasts only for a new top-{@code top} best (no repeats for lesser clears). */
    private void announce(RiftRun run, List<LeaderboardRepo.Member> board, Map<Long, LeaderboardRepo.Rank> classRanks,
                          int partyRank, long elapsed, int top) {
        Map<Long, java.util.UUID> players = new java.util.HashMap<>();
        for (RunMember rm : run.members.values()) players.put(rm.characterId, rm.uuid);
        for (LeaderboardRepo.Member m : board) {
            java.util.UUID id = players.get(m.characterId());
            Player p = id == null ? null : Bukkit.getPlayer(id);
            LeaderboardRepo.Rank rank = classRanks.get(m.characterId());
            if (p != null && rank != null && rank.rank() > 0) {
                Messages.send(p, "dungeon.board.personal", Text.ph("rank", rank.rank()), Text.ph("class", mgr.className(m.classId())));
            }
        }
        if (board.size() >= 2) {
            if (partyRank < 1 || partyRank > top) return;
            StringBuilder names = new StringBuilder();
            for (LeaderboardRepo.Member m : board) {
                if (!names.isEmpty()) names.append(", ");
                names.append(m.name());
            }
            for (Player p : Bukkit.getOnlinePlayers()) {
                Messages.send(p, "dungeon.board.broadcast_party", Text.ph("names", names.toString()), Text.ph("rank", partyRank),
                        Text.ph("party", board.size()), Text.ph("tier", run.tier), Text.ph("time", RiftRun.clock(elapsed)),
                        Text.ph("theme", run.themeName()));
            }
            return;
        }
        LeaderboardRepo.Member m = board.getFirst();
        LeaderboardRepo.Rank rank = classRanks.get(m.characterId());
        if (rank == null || !rank.improved() || rank.rank() < 1 || rank.rank() > top) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            Messages.send(p, "dungeon.board.broadcast_class", Text.ph("name", m.name()), Text.ph("rank", rank.rank()),
                    Text.ph("class", mgr.className(m.classId())), Text.ph("tier", run.tier), Text.ph("time", RiftRun.clock(elapsed)),
                    Text.ph("theme", run.themeName()));
        }
    }
}
