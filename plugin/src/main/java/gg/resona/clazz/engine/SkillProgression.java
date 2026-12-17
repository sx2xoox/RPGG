package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Scaled;
import gg.resona.core.balance.Balance;

import java.util.Map;
import java.util.Set;

/**
 * Pure skill-point rules.
 * <ul>
 *   <li>Points earned: {@code (level − 1) × SKILL_POINTS_PER_LEVEL + bonus}.</li>
 *   <li>Rank costs: {@code rankCosts[r-1]} points to go from rank r−1 to r (index 0 = learning).</li>
 *   <li>Starting skills get rank 1 for free.</li>
 *   <li>Rank r requires character level {@code skillLevel + (r − 1) × step} (capped at the level cap).</li>
 * </ul>
 */
public final class SkillProgression {

    public enum RankUp { OK, MAX_RANK, LEVEL, POINTS }

    private final int[] rankCosts;
    private final int defaultStep;

    public SkillProgression(int[] rankCosts, int defaultStep) {
        if (rankCosts.length != Scaled.MAX_RANK) throw new IllegalArgumentException("need " + Scaled.MAX_RANK + " rank costs");
        for (int c : rankCosts) if (c < 0) throw new IllegalArgumentException("negative rank cost");
        this.rankCosts = rankCosts.clone();
        this.defaultStep = Math.max(0, defaultStep);
    }

    public static int earned(int level, int bonus) {
        return Math.max(0, (Math.max(1, level) - 1) * Balance.SKILL_POINTS_PER_LEVEL + bonus);
    }

    /** Points to raise a skill from {@code rank − 1} to {@code rank}. */
    public int costOf(int rank) {
        if (rank < 1 || rank > Scaled.MAX_RANK) return 0;
        return rankCosts[rank - 1];
    }

    /** Points invested to reach {@code rank} (0 for rank 0). Free skills do not pay for rank 1. */
    public int invested(int rank, boolean free) {
        int r = Math.clamp(rank, 0, Scaled.MAX_RANK);
        int sum = 0;
        for (int i = 1; i <= r; i++) sum += costOf(i);
        if (free && r >= 1) sum -= costOf(1);
        return sum;
    }

    /** Points spent on the given ranks, counting only skills in {@code known}. */
    public int spent(Map<String, Integer> ranks, Set<String> free, Set<String> known) {
        int sum = 0;
        for (Map.Entry<String, Integer> e : ranks.entrySet()) {
            if (!known.contains(e.getKey())) continue;
            sum += invested(e.getValue() == null ? 0 : e.getValue(), free.contains(e.getKey()));
        }
        return sum;
    }

    public int requiredLevel(int skillLevel, int skillStep, int rank) {
        int step = skillStep > 0 ? skillStep : defaultStep;
        return Math.min(Balance.MAX_LEVEL, Math.max(1, skillLevel) + (Math.max(1, rank) - 1) * step);
    }

    public RankUp canRankUp(int currentRank, int skillLevel, int skillStep, int characterLevel, int available) {
        if (currentRank >= Scaled.MAX_RANK) return RankUp.MAX_RANK;
        int next = currentRank + 1;
        if (characterLevel < requiredLevel(skillLevel, skillStep, next)) return RankUp.LEVEL;
        if (available < costOf(next)) return RankUp.POINTS;
        return RankUp.OK;
    }

    /** Gold cost of the next skill reset: first free, then {@code base × level × min(maxMult, resets)}. */
    public static long resetCost(int resetsUsed, int level, long base, int maxMultiplier) {
        if (resetsUsed <= 0) return 0;
        return Math.max(0, base) * Math.max(1, level) * Math.min(Math.max(1, maxMultiplier), resetsUsed);
    }
}
