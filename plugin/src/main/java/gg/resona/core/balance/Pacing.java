package gg.resona.core.balance;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntToDoubleFunction;

/**
 * Played-hours model behind the XP curves (docs/BALANCE.md "성장 속도"). Pure, used by tests to pin the pacing:
 * level 1→100 for a normal player, constellation boards 4–6 ≈ 400 / 1,150 / 3,100 h after 100.
 *
 * <p>All rates are in same-level normal mobs per minute of play ({@link Balance#mobXp}), the unit every activity
 * reward is written in. Share-based rewards (quests, bounties) are fractions of the level requirement: quests are
 * paid once at their level and take their own minutes of play ({@link #questMinutes}), bounties are paid per play
 * day of {@code sessionMinutes}.
 *
 * <p>The quest path ({@link #walk}) answers a different question: does a player who only follows the main story and
 * the region's side quests, killing what the quests send them to, meet every main-quest level gate? Bounties, events
 * and rifts are left out there on purpose; they are accelerators, not filler the story depends on.
 */
public final class Pacing {

    /** Optimal hunting: the PathPacing baseline (docs/modules/diversity_activities.md §7). */
    public static final double FOCUSED_MOBS_PER_MINUTE = 7.5;
    /**
     * A normal player: 60 % of the optimal rate averaged over all play time — travel, town, talking, deaths, world
     * events, rifts and side activities included.
     */
    public static final double NORMAL_MOBS_PER_MINUTE = 4.5;
    /** One play day (daily bounties are spread over it). */
    public static final double SESSION_MINUTES = 120;
    /** The bounty board is in Lumen; a new player starts taking bounties around this level. */
    public static final int BOUNTY_FROM_LEVEL = 5;

    /** Endgame (level 100) assumptions for resonance pacing. */
    public static final double ENDGAME_RIFT_SHARE = 0.4;
    public static final double ENDGAME_RIFT_KILLS_PER_MINUTE = 6.0;
    public static final double ENDGAME_RIFT_RUN_MINUTES = 15;
    public static final int ENDGAME_RIFT_TIER = 25;

    private Pacing() {
    }

    /**
     * Leveling inputs.
     *
     * @param mobsPerMinute      normal-mob equivalents per minute of play
     * @param bountyLevelsPerDay bounty XP per play day as a share of the current level requirement
     *                           (daily count × daily share + weekly count × weekly share / 7)
     * @param sessionMinutes     minutes in one play day
     * @param bountyFromLevel    first level bounties are taken at
     * @param questShare         quest XP share handed out at a level (sum of {@code xp_share} of quests of that level)
     * @param questMinutes       minutes of play the quests of a level take (sum of {@link #questMinutes})
     * @param freeToLevel        levels given outright (tutorial training yard)
     */
    public record Leveling(double mobsPerMinute, double bountyLevelsPerDay, double sessionMinutes, int bountyFromLevel,
                           IntToDoubleFunction questShare, IntToDoubleFunction questMinutes, int freeToLevel) {

        public static Leveling normal(double bountyLevelsPerDay, IntToDoubleFunction questShare,
                                      IntToDoubleFunction questMinutes, int freeToLevel) {
            return new Leveling(NORMAL_MOBS_PER_MINUTE, bountyLevelsPerDay, SESSION_MINUTES, BOUNTY_FROM_LEVEL,
                    questShare, questMinutes, freeToLevel);
        }

        public Leveling withRate(double perMinute) {
            return new Leveling(perMinute, bountyLevelsPerDay, sessionMinutes, bountyFromLevel, questShare, questMinutes,
                    freeToLevel);
        }
    }

    /**
     * Cumulative played hours on reaching each level; index = level (1..100), {@code [1] = 0}. The quests of a level
     * are done on reaching it: their minutes are added and their XP is banked, so a level whose quests pay more than
     * one level carries the rest into the next instead of losing it. Whatever the bank does not cover is played at the
     * hunting rate plus bounties.
     */
    public static double[] hoursAtLevel(Leveling in) {
        double[] out = new double[Balance.MAX_LEVEL + 1];
        double minutes = 0;
        double bank = 0;
        for (int l = 1; l < Balance.MAX_LEVEL; l++) {
            if (l >= in.freeToLevel()) {
                double req = Balance.xpToNext(l);
                bank += in.questShare().applyAsDouble(l) * req;
                minutes += in.questMinutes().applyAsDouble(l);
                double need = Math.max(0, req - bank);
                bank = Math.max(0, bank - req);
                double perMinute = in.mobsPerMinute() * Balance.mobXp(l, Balance.MobRank.NORMAL)
                        + (l >= in.bountyFromLevel() ? in.bountyLevelsPerDay() * req / in.sessionMinutes() : 0);
                minutes += need <= 0 ? 0 : perMinute <= 0 ? Double.POSITIVE_INFINITY : need / perMinute;
            }
            out[l + 1] = minutes / 60;
        }
        return out;
    }

    // ---------------------------------------------------------------- quests

    /** Accepting, reading, walking out to the objective area and back to hand in. */
    public static final double QUEST_BASE_MINUTES = 6;
    /** A talk objective (a scene of several lines, usually at another NPC). */
    public static final double QUEST_TALK_MINUTES = 2;
    /** A reach objective: travel to a landmark, zone or waystone. */
    public static final double QUEST_REACH_MINUTES = 5;
    /** Bringing items: buying, brewing, gathering or crafting them. */
    public static final double QUEST_ITEM_MINUTES = 5;
    /** Any other step (interact, cast a skill, enhance). */
    public static final double QUEST_OTHER_MINUTES = 2;
    /** One normal monster of a kill objective, finding it included (slower than free hunting: one kind only). */
    public static final double QUEST_NORMAL_KILL_MINUTES = 0.5;
    public static final double QUEST_ELITE_KILL_MINUTES = 4;
    public static final double QUEST_BOSS_KILL_MINUTES = 15;
    /** Monsters killed on the way that no objective asked for: this share of the objective kills... */
    public static final double INCIDENTAL_KILL_SHARE = 0.25;
    /** ...plus this many same-level normal monsters per quest. */
    public static final double INCIDENTAL_KILLS_PER_QUEST = 5;

    /** Minutes of play one quest takes, from its objectives. */
    public static double questMinutes(int talks, int reaches, int items, int others, List<KillTarget> kills) {
        double m = QUEST_BASE_MINUTES + talks * QUEST_TALK_MINUTES + reaches * QUEST_REACH_MINUTES
                + items * QUEST_ITEM_MINUTES + others * QUEST_OTHER_MINUTES;
        for (KillTarget k : kills) {
            m += switch (k.rank()) {
                case NORMAL -> k.count() * QUEST_NORMAL_KILL_MINUTES;
                case ELITE, CHAMPION -> k.count() * QUEST_ELITE_KILL_MINUTES;
                case BOSS, WORLD_BOSS -> k.count() * QUEST_BOSS_KILL_MINUTES;
            };
        }
        return m;
    }

    /** Monsters a quest needs killed: the expected kills of one objective group (drop chances included). */
    public record KillTarget(int minLevel, int maxLevel, Balance.MobRank rank, double count) {
    }

    /**
     * One quest on the quest path.
     *
     * @param gate     minimum character level to take it ({@code requires.level}, else its level)
     * @param payLevel level its {@code xp_share} is paid at (the quest level)
     * @param levelUp  a {@code level_up} objective's level (0 = none): the quest cannot be handed in below it
     */
    public record QuestStep(String id, boolean main, int gate, int payLevel, double xpShare, List<String> requires,
                            List<KillTarget> kills, int levelUp) {
    }

    /** A level check on the quest path and how many levels short the player arrived (0 = met). */
    public record GateCheck(String quest, int chapter, int gate, double level, double shortfall) {
    }

    /** XP of a quest's objective kills plus the incidental allowance, for a player of {@code level}. */
    public static double questKillXp(QuestStep q, int level) {
        double xp = 0;
        for (KillTarget k : q.kills()) {
            int mobLevel = Math.clamp(level, k.minLevel(), Math.max(k.minLevel(), k.maxLevel()));
            xp += k.count() * Balance.mobXp(mobLevel, k.rank()) * Balance.levelDiffXpFactor(mobLevel, level);
        }
        return xp * (1 + INCIDENTAL_KILL_SHARE) + INCIDENTAL_KILLS_PER_QUEST * Balance.mobXp(level, Balance.MobRank.NORMAL);
    }

    /**
     * Walks the story: per chapter the main quests in order, and before each of them every side quest whose gate and
     * prerequisites are already met (lowest gate first). Where a main quest's gate (or a {@code level_up} objective)
     * is above the player's level, the missing part is recorded as a shortfall and filled, as hunting would.
     *
     * @param startLevel level after the tutorial training yard
     * @param mains      per chapter, the main quests in story order
     * @param sides      per chapter, the side (and tutorial) quests of its region
     */
    public static List<GateCheck> walk(int startLevel, List<List<QuestStep>> mains, List<List<QuestStep>> sides) {
        List<GateCheck> out = new ArrayList<>();
        Progress p = new Progress(startLevel);
        Set<String> done = new HashSet<>();
        for (int c = 0; c < mains.size(); c++) {
            int chapter = c + 1;
            List<QuestStep> pool = new ArrayList<>(c < sides.size() ? sides.get(c) : List.of());
            for (QuestStep m : mains.get(c)) {
                doSides(pool, p, done, out, chapter);
                check(out, m, chapter, m.gate(), p);
                complete(m, p, done, out, chapter);
            }
            doSides(pool, p, done, out, chapter);
        }
        return out;
    }

    private static void doSides(List<QuestStep> pool, Progress p, Set<String> done, List<GateCheck> out, int chapter) {
        while (true) {
            QuestStep next = null;
            for (QuestStep s : pool) {
                if (s.gate() > p.level || !done.containsAll(s.requires())) continue;
                if (next == null || s.gate() < next.gate()) next = s;
            }
            if (next == null) return;
            pool.remove(next);
            complete(next, p, done, out, chapter);
        }
    }

    private static void check(List<GateCheck> out, QuestStep q, int chapter, int gate, Progress p) {
        double short_ = Math.max(0, gate - p.fractional());
        out.add(new GateCheck(q.id(), chapter, gate, p.fractional(), short_));
        if (short_ > 0) {
            p.level = gate;
            p.xp = 0;
        }
    }

    private static void complete(QuestStep q, Progress p, Set<String> done, List<GateCheck> out, int chapter) {
        p.add(questKillXp(q, p.level));
        if (q.levelUp() > 0 && p.level < q.levelUp()) check(out, q, chapter, q.levelUp(), p);
        p.add(q.xpShare() * Balance.xpToNext(q.payLevel()));
        done.add(q.id());
    }

    /** Level and XP into it while walking. */
    private static final class Progress {
        int level;
        double xp;

        Progress(int level) {
            this.level = level;
        }

        double fractional() {
            return level >= Balance.MAX_LEVEL ? Balance.MAX_LEVEL : level + xp / Balance.xpToNext(level);
        }

        void add(double amount) {
            xp += amount;
            while (level < Balance.MAX_LEVEL && xp >= Balance.xpToNext(level)) {
                xp -= Balance.xpToNext(level);
                level++;
            }
        }
    }

    /**
     * Endgame inputs.
     *
     * @param openWorldPerMinute normal-mob equivalents per minute outside rifts (the normal leveling rate)
     * @param riftShare          share of play time spent in rifts
     * @param riftKillsPerMinute normal-mob equivalents per minute from kills inside a rift
     * @param riftRunMinutes     minutes per rift run, queue included
     * @param riftTier           typical keystone tier
     * @param clearXpPerTier     modules/dungeon.yml {@code rewards.clear-xp-per-tier}
     * @param bountyLevelsPerDay as in {@link Leveling}, paid on the level-99 basis after the cap
     * @param sessionMinutes     minutes in one play day
     */
    public record Endgame(double openWorldPerMinute, double riftShare, double riftKillsPerMinute, double riftRunMinutes,
                          int riftTier, double clearXpPerTier, double bountyLevelsPerDay, double sessionMinutes) {

        public static Endgame normal(double clearXpPerTier, double bountyLevelsPerDay) {
            return new Endgame(NORMAL_MOBS_PER_MINUTE, ENDGAME_RIFT_SHARE, ENDGAME_RIFT_KILLS_PER_MINUTE,
                    ENDGAME_RIFT_RUN_MINUTES, ENDGAME_RIFT_TIER, clearXpPerTier, bountyLevelsPerDay, SESSION_MINUTES);
        }
    }

    /** Rift clear bonus in normal-mob equivalents (RiftRewards: guardian kill XP × tier factor, timed). */
    public static double riftClearMobs(int tier, double clearXpPerTier) {
        return Balance.rankXpMultiplier(Balance.MobRank.BOSS) * (1 + clearXpPerTier * (Math.max(1, tier) - 1));
    }

    /** Normal-mob equivalents per minute of endgame play, rift clear bonus included. */
    public static double endgameMobsPerMinute(Endgame in) {
        double rift = in.riftKillsPerMinute() + riftClearMobs(in.riftTier(), in.clearXpPerTier()) / in.riftRunMinutes();
        return in.riftShare() * rift + (1 - in.riftShare()) * in.openWorldPerMinute();
    }

    /** Resonance XP per played hour at level 100. */
    public static double resonanceXpPerHour(Endgame in) {
        double mobs = endgameMobsPerMinute(in) * Balance.mobXp(Balance.MAX_LEVEL, Balance.MobRank.NORMAL) * 60;
        double bounties = in.bountyLevelsPerDay() * Balance.xpToNext(Balance.MAX_LEVEL) / (in.sessionMinutes() / 60);
        return mobs + bounties;
    }

    /** Played hours after reaching 100 until resonance level {@code paragon}. */
    public static double hoursToResonance(int paragon, double xpPerHour) {
        double xp = 0;
        for (int p = 0; p < paragon; p++) xp += Balance.paragonXpToNext(p);
        return xp / xpPerHour;
    }

    /** Resonance level reached after {@code hours} of play past 100. */
    public static int resonanceAfter(double hours, double xpPerHour) {
        double budget = hours * xpPerHour;
        int p = 0;
        while (budget >= Balance.paragonXpToNext(p)) {
            budget -= Balance.paragonXpToNext(p);
            p++;
        }
        return p;
    }
}
