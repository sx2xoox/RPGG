package gg.resona.quest;

import gg.resona.quest.logic.RewardPlan;
import gg.resona.quest.logic.RewardPlan.Step;
import gg.resona.quest.model.RewardItem;
import gg.resona.quest.model.Rewards;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RewardPlanTest {

    private static final RewardItem ITEM = new RewardItem("wind_feather", 2, null, 0);

    @Test
    void fullTurnInRunsInTheFixedOrder() {
        Rewards r = new Rewards(100, 0.1, 50, 5, 3, List.of(ITEM), List.of(ITEM), Map.of("wildbloom", 40),
                Map.of("quest.ch1.done", 1), List.of("fields_roadsweeper"));
        assertEquals(List.of(Step.CONSUME, Step.COMMIT, Step.GOLD, Step.TOKENS, Step.ITEMS, Step.CHOICE, Step.XP,
                Step.REPUTATION, Step.TITLES, Step.FLAGS, Step.EVENT), RewardPlan.steps(r, true));
    }

    @Test
    void emptyRewardsStillCommitAndFireTheEvent() {
        assertEquals(List.of(Step.COMMIT, Step.EVENT), RewardPlan.steps(Rewards.NONE, false));
        assertEquals(List.of(Step.CONSUME, Step.COMMIT, Step.EVENT), RewardPlan.steps(Rewards.NONE, true));
    }

    @Test
    void stepsAreSkippedWhenEmpty() {
        Rewards r = new Rewards(0, 0.2, 0, 0, 0, List.of(), List.of(ITEM), Map.of(), Map.of(), List.of());
        assertEquals(List.of(Step.COMMIT, Step.CHOICE, Step.XP, Step.EVENT), RewardPlan.steps(r, false));
    }

    @Test
    void commitComesBeforeAnyPayoutAndFlagsBeforeTheEvent() {
        Rewards r = new Rewards(1, 0, 1, 0, 1, List.of(ITEM), List.of(), Map.of("x", 1), Map.of("quest.a", 1), List.of("t"));
        List<Step> s = RewardPlan.steps(r, true);
        assertEquals(1, s.indexOf(Step.COMMIT));
        assertEquals(s.size() - 2, s.indexOf(Step.FLAGS));
        assertEquals(Step.EVENT, s.getLast());
    }

    @Test
    void payoutScalesWithLevel() {
        Rewards r = new Rewards(10, 0.08, 40, 12, 2, List.of(), List.of(), Map.of(), Map.of(), List.of());
        RewardPlan.Payout p = RewardPlan.payout(r, 10, lv -> 1000L * lv);
        assertEquals(10 + 800, p.xp());
        assertEquals(40 + 120, p.gold());
        assertEquals(2, p.tokens());
    }

    @Test
    void payoutTreatsLevelBelowOneAsOne() {
        Rewards r = new Rewards(0, 0.5, 0, 10, 0, List.of(), List.of(), Map.of(), Map.of(), List.of());
        RewardPlan.Payout p = RewardPlan.payout(r, 0, lv -> lv == 1 ? 230 : 0);
        assertEquals(115, p.xp());
        assertEquals(10, p.gold());
        assertEquals(0, p.tokens());
    }
}
