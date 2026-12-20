package gg.resona.core.balance;

import java.util.function.IntToDoubleFunction;

/**
 * Played-hours model behind the XP curves (docs/BALANCE.md "성장 속도"). Pure, used by tests to pin the pacing:
 * level 1→100 ≈ 200 h for a normal player, constellation boards 4–6 ≈ 400 / 1,150 / 3,100 h after 100.
 *
 * <p>All rates are in same-level normal mobs per minute of play ({@link Balance#mobXp}), the unit every activity
 * reward is written in. Share-based rewards (quests, bounties) are fractions of the level requirement and are added
 * on top: quests once at their level, bounties per play day of {@code sessionMinutes}.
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
     * @param freeToLevel        levels given outright (tutorial training yard)
     */
    public record Leveling(double mobsPerMinute, double bountyLevelsPerDay, double sessionMinutes, int bountyFromLevel,
                           IntToDoubleFunction questShare, int freeToLevel) {

        public static Leveling normal(double bountyLevelsPerDay, IntToDoubleFunction questShare, int freeToLevel) {
            return new Leveling(NORMAL_MOBS_PER_MINUTE, bountyLevelsPerDay, SESSION_MINUTES, BOUNTY_FROM_LEVEL,
                    questShare, freeToLevel);
        }

        public Leveling withRate(double perMinute) {
            return new Leveling(perMinute, bountyLevelsPerDay, sessionMinutes, bountyFromLevel, questShare, freeToLevel);
        }
    }

    /** Cumulative played hours on reaching each level; index = level (1..100), {@code [1] = 0}. */
    public static double[] hoursAtLevel(Leveling in) {
        double[] out = new double[Balance.MAX_LEVEL + 1];
        double minutes = 0;
        for (int l = 1; l < Balance.MAX_LEVEL; l++) {
            if (l >= in.freeToLevel()) {
                double req = Balance.xpToNext(l);
                double need = req * Math.max(0, 1 - in.questShare().applyAsDouble(l));
                double perMinute = in.mobsPerMinute() * Balance.mobXp(l, Balance.MobRank.NORMAL)
                        + (l >= in.bountyFromLevel() ? in.bountyLevelsPerDay() * req / in.sessionMinutes() : 0);
                minutes += perMinute <= 0 ? Double.POSITIVE_INFINITY : need / perMinute;
            }
            out[l + 1] = minutes / 60;
        }
        return out;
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
