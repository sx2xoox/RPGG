package gg.resona.tutorial;

import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.logic.RewardSchedule;
import gg.resona.tutorial.logic.TutorialMachine;
import gg.resona.tutorial.model.RewardKey;
import gg.resona.tutorial.model.StepId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rewards are due by step, a skip grants the on-skip set, and nothing is ever paid twice. */
class RewardScheduleTest {

    private static final Set<RewardKey> ON_SKIP = EnumSet.of(RewardKey.STARTER, RewardKey.TRAINING, RewardKey.EQUIP);
    private final TutorialMachine m = new TutorialMachine(Plans.full());

    /** What the runtime does: claim each pending reward once, and count the grants. */
    private static List<RewardKey> claimAll(TutorialData d) {
        List<RewardKey> granted = new ArrayList<>();
        for (RewardKey k : RewardSchedule.pending(d, ON_SKIP)) {
            if (RewardSchedule.claim(d, k)) granted.add(k);
        }
        return granted;
    }

    @Test
    void dueFollowsTheCanonicalStepOrder() {
        TutorialData d = new TutorialData().normalize();
        assertTrue(RewardSchedule.due(d, ON_SKIP).isEmpty());
        m.start(d, 0);
        assertTrue(RewardSchedule.due(d, ON_SKIP).isEmpty(), "nothing during the intro");
        m.complete(d, "intro", 0);
        assertEquals(EnumSet.of(RewardKey.STARTER), RewardSchedule.due(d, ON_SKIP));
        m.jump(d, StepId.GROWTH, 0);
        assertEquals(EnumSet.of(RewardKey.STARTER, RewardKey.TRAINING, RewardKey.EQUIP), RewardSchedule.due(d, ON_SKIP));
        m.forceComplete(d, 0);
        assertEquals(EnumSet.allOf(RewardKey.class), RewardSchedule.due(d, ON_SKIP));
    }

    @Test
    void skipGrantsTheOnSkipSetOnce() {
        TutorialData d = new TutorialData().normalize();
        m.skip(d, 0);
        assertEquals(List.of(RewardKey.STARTER, RewardKey.TRAINING, RewardKey.EQUIP), claimAll(d));
        assertTrue(claimAll(d).isEmpty(), "second pass (relog, reload) grants nothing");
        assertFalse(RewardSchedule.claimed(d, RewardKey.COMPLETE));
    }

    @Test
    void skipAfterPartialProgressGrantsOnlyTheRest() {
        TutorialData d = new TutorialData().normalize();
        m.start(d, 0);
        m.complete(d, "intro", 0);
        assertEquals(List.of(RewardKey.STARTER), claimAll(d));
        m.skip(d, 0);
        assertEquals(List.of(RewardKey.TRAINING, RewardKey.EQUIP), claimAll(d));
    }

    @Test
    void resetAndReplayNeverPaysTwice() {
        TutorialData d = new TutorialData().normalize();
        m.skip(d, 0);
        claimAll(d);
        TutorialMachine.reset(d);
        m.start(d, 0);
        m.forceComplete(d, 0);
        assertEquals(List.of(RewardKey.COMPLETE), claimAll(d), "only the reward that was never claimed");
        TutorialMachine.reset(d);
        m.skip(d, 0);
        assertTrue(claimAll(d).isEmpty());
    }

    @Test
    void claimIsIdempotentAndReleaseAllowsARetry() {
        TutorialData d = new TutorialData().normalize();
        assertTrue(RewardSchedule.claim(d, RewardKey.EQUIP));
        assertFalse(RewardSchedule.claim(d, RewardKey.EQUIP));
        RewardSchedule.release(d, RewardKey.EQUIP);
        assertFalse(RewardSchedule.claimed(d, RewardKey.EQUIP));
        assertTrue(RewardSchedule.claim(d, RewardKey.EQUIP));
    }

    @Test
    void emptyOnSkipGrantsNothing() {
        TutorialData d = new TutorialData().normalize();
        d.status = Status.SKIPPED;
        assertTrue(RewardSchedule.pending(d, EnumSet.noneOf(RewardKey.class)).isEmpty());
    }

    @Test
    void accountCapStopsTheCreateSkipDeleteFaucet() {
        Set<Long> paid = new java.util.HashSet<>();
        // three characters fit under a cap of 3, each one any number of times (several rewards, relogs)
        for (long c = 1; c <= 3; c++) {
            assertTrue(RewardSchedule.accountAllows(paid, c, 3));
            assertTrue(RewardSchedule.accountAllows(paid, c, 3));
        }
        // a fourth (a fresh character made after deleting one) gets nothing, again and again
        assertFalse(RewardSchedule.accountAllows(paid, 4, 3));
        assertFalse(RewardSchedule.accountAllows(paid, 5, 3));
        assertEquals(Set.of(1L, 2L, 3L), paid);
        // characters paid before stay paid
        assertTrue(RewardSchedule.accountAllows(paid, 2, 3));
        // 0 = no cap
        assertTrue(RewardSchedule.accountAllows(paid, 99, 0));
    }
}
