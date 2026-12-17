package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Scaled;
import gg.resona.core.balance.Balance;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SkillProgressionTest {

    private final SkillProgression p = new SkillProgression(new int[]{1, 1, 2, 2, 3}, 8);

    @Test
    void pointsEarnedPerLevel() {
        assertEquals(0, SkillProgression.earned(1, 0));
        assertEquals(9 * Balance.SKILL_POINTS_PER_LEVEL, SkillProgression.earned(10, 0));
        assertEquals(99 * Balance.SKILL_POINTS_PER_LEVEL + 5, SkillProgression.earned(100, 5));
        assertEquals(0, SkillProgression.earned(1, -10));
    }

    @Test
    void rankCostsAndInvestment() {
        assertEquals(1, p.costOf(1));
        assertEquals(3, p.costOf(5));
        assertEquals(0, p.costOf(0));
        assertEquals(0, p.costOf(6));
        assertEquals(0, p.invested(0, false));
        assertEquals(9, p.invested(5, false));
        // starting skills get rank 1 for free
        assertEquals(8, p.invested(5, true));
        assertEquals(0, p.invested(1, true));
        assertEquals(9, p.invested(7, false));
    }

    @Test
    void spentCountsOnlyKnownSkills() {
        Map<String, Integer> ranks = Map.of("a", 3, "b", 1, "gone", 5);
        assertEquals(4 + 1, p.spent(ranks, Set.of(), Set.of("a", "b")));
        assertEquals(4, p.spent(ranks, Set.of("b"), Set.of("a", "b")));
    }

    @Test
    void rankLevelRequirements() {
        assertEquals(10, p.requiredLevel(10, 0, 1));
        assertEquals(18, p.requiredLevel(10, 0, 2));
        assertEquals(42, p.requiredLevel(10, 0, 5));
        assertEquals(22, p.requiredLevel(10, 3, 5));
        assertEquals(Balance.MAX_LEVEL, p.requiredLevel(90, 0, 5));
    }

    @Test
    void rankUpChecksInOrder() {
        assertEquals(SkillProgression.RankUp.OK, p.canRankUp(0, 1, 0, 1, 1));
        assertEquals(SkillProgression.RankUp.POINTS, p.canRankUp(0, 1, 0, 1, 0));
        assertEquals(SkillProgression.RankUp.LEVEL, p.canRankUp(0, 10, 0, 9, 50));
        assertEquals(SkillProgression.RankUp.LEVEL, p.canRankUp(1, 1, 0, 8, 50));
        assertEquals(SkillProgression.RankUp.OK, p.canRankUp(1, 1, 0, 9, 1));
        assertEquals(SkillProgression.RankUp.POINTS, p.canRankUp(2, 1, 0, 50, 1));
        assertEquals(SkillProgression.RankUp.MAX_RANK, p.canRankUp(Scaled.MAX_RANK, 1, 0, 100, 50));
    }

    @Test
    void resetPricing() {
        assertEquals(0, SkillProgression.resetCost(0, 40, 200, 10));
        assertEquals(200 * 40, SkillProgression.resetCost(1, 40, 200, 10));
        assertEquals(200 * 40 * 3, SkillProgression.resetCost(3, 40, 200, 10));
        assertEquals(200 * 40 * 10, SkillProgression.resetCost(50, 40, 200, 10));
    }

    @Test
    void rejectsBadConfig() {
        assertThrows(IllegalArgumentException.class, () -> new SkillProgression(new int[]{1, 1}, 8));
        assertThrows(IllegalArgumentException.class, () -> new SkillProgression(new int[]{1, 1, -1, 2, 3}, 8));
    }
}
