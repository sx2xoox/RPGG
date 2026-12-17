package gg.resona.profession;

import gg.resona.profession.buff.BuffRules;
import gg.resona.profession.buff.BuffRules.Decision;
import gg.resona.profession.model.BuffKind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BuffRulesTest {

    @Test
    void emptySlotApplies() {
        assertEquals(Decision.APPLY, BuffRules.decide(BuffKind.FOOD, null, "grilled_mackerel", null, 0, 1000));
    }

    @Test
    void sameItemRefreshes() {
        assertEquals(Decision.REFRESH, BuffRules.decide(BuffKind.FOOD, "grilled_mackerel", "grilled_mackerel", null, 0, 1000));
    }

    @Test
    void differentItemNeedsASecondUseWithinTheWindow() {
        long t = 10_000;
        assertEquals(Decision.CONFIRM_REPLACE, BuffRules.decide(BuffKind.ELIXIR, "ox_tonic_1", "owl_tonic_1", null, 0, t));
        assertEquals(Decision.REPLACE, BuffRules.decide(BuffKind.ELIXIR, "ox_tonic_1", "owl_tonic_1", "owl_tonic_1", t, t + 500));
        assertEquals(Decision.REPLACE, BuffRules.decide(BuffKind.ELIXIR, "ox_tonic_1", "owl_tonic_1", "owl_tonic_1", t,
                t + BuffRules.CONFIRM_MILLIS));
        // too late: asks again
        assertEquals(Decision.CONFIRM_REPLACE, BuffRules.decide(BuffKind.ELIXIR, "ox_tonic_1", "owl_tonic_1", "owl_tonic_1", t,
                t + BuffRules.CONFIRM_MILLIS + 1));
        // a pending confirm for another item does not count
        assertEquals(Decision.CONFIRM_REPLACE, BuffRules.decide(BuffKind.ELIXIR, "ox_tonic_1", "owl_tonic_1", "bear_tonic_1", t, t + 100));
        // clock went backwards (server time change): never auto-confirm
        assertEquals(Decision.CONFIRM_REPLACE, BuffRules.decide(BuffKind.ELIXIR, "ox_tonic_1", "owl_tonic_1", "owl_tonic_1", t, t - 1));
    }

    @Test
    void tickNeverGoesNegative() {
        assertEquals(500, BuffRules.tick(1500, 1000));
        assertEquals(0, BuffRules.tick(500, 1000));
        assertEquals(1500, BuffRules.tick(1500, -50));
    }
}
