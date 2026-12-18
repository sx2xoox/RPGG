package gg.resona.social;

import gg.resona.social.trade.TradeState;
import gg.resona.social.trade.TradeState.Phase;
import gg.resona.social.trade.TradeState.Result;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeStateTest {

    private static TradeState<Integer> state() {
        return new TradeState<>(3, 3000, 1000, Integer::equals);
    }

    @Test
    void bothConfirmStartsCountdownThenDue() {
        TradeState<Integer> t = state();
        assertEquals(Result.OK, t.addItem(0, 5, 0));
        assertEquals(Result.OK, t.confirm(0, 1000));
        assertEquals(Phase.OPEN, t.phase());
        assertEquals(Result.OK, t.confirm(1, 1500));
        assertEquals(Phase.COUNTDOWN, t.phase());
        assertFalse(t.due(4499));
        assertEquals(1, t.countdownRemaining(4499));
        assertTrue(t.due(4500));
        t.complete();
        assertEquals(Phase.COMPLETE, t.phase());
        assertEquals(Result.CLOSED, t.addItem(0, 6, 5000));
    }

    @Test
    void anyChangeResetsBothConfirmationsAndTheCountdown() {
        TradeState<Integer> t = state();
        t.addItem(0, 1, 0);
        t.setGold(1, 500, 0);
        t.confirm(0, 2000);
        t.confirm(1, 2000);
        assertEquals(Phase.COUNTDOWN, t.phase());
        int rev = t.revision();
        assertEquals(Result.OK, t.setGold(1, 400, 2500));
        assertEquals(Phase.OPEN, t.phase());
        assertFalse(t.confirmed(0));
        assertFalse(t.confirmed(1));
        assertTrue(t.revision() > rev);
        assertFalse(t.due(10_000));
        assertEquals(-1, t.countdownRemaining(10_000));
    }

    @Test
    void removingAnItemAlsoResets() {
        TradeState<Integer> t = state();
        t.addItem(0, 1, 0);
        t.addItem(1, 2, 0);
        t.confirm(0, 5000);
        assertEquals(Result.OK, t.removeItem(1, 0, 5100));
        assertFalse(t.confirmed(0));
        assertEquals(Result.MISSING, t.removeItem(1, 0, 5200));
    }

    @Test
    void changeLockBlocksConfirmRightAfterAChange() {
        TradeState<Integer> t = state();
        t.addItem(1, 9, 10_000);
        assertEquals(Result.LOCKED, t.confirm(0, 10_400));
        assertEquals(600, t.lockRemaining(10_400));
        assertEquals(Result.OK, t.confirm(0, 11_000));
    }

    @Test
    void sameGoldIsNotAChange() {
        TradeState<Integer> t = state();
        t.setGold(0, 100, 0);
        t.confirm(0, 2000);
        assertEquals(Result.UNCHANGED, t.setGold(0, 100, 2100));
        assertTrue(t.confirmed(0));
        assertEquals(Result.INVALID, t.setGold(0, -1, 2100));
    }

    @Test
    void limitsAndDuplicates() {
        TradeState<Integer> t = state();
        assertEquals(Result.OK, t.addItem(0, 1, 0));
        assertEquals(Result.DUPLICATE, t.addItem(0, 1, 0));
        t.addItem(0, 2, 0);
        t.addItem(0, 3, 0);
        assertEquals(Result.FULL, t.addItem(0, 4, 0));
        assertEquals(3, t.items(0).size());
        assertEquals(Result.OK, t.addItem(1, 1, 0), "the other side may offer its own slot 1");
    }

    @Test
    void emptyTradeCannotBeConfirmed() {
        TradeState<Integer> t = state();
        assertEquals(Result.INVALID, t.confirm(0, 5000));
    }

    @Test
    void unconfirmStopsCountdown() {
        TradeState<Integer> t = state();
        t.addItem(0, 1, 0);
        t.confirm(0, 2000);
        t.confirm(1, 2000);
        assertEquals(Result.OK, t.unconfirm(1));
        assertEquals(Phase.OPEN, t.phase());
        assertTrue(t.confirmed(0));
        assertFalse(t.due(9000));
    }

    @Test
    void cancelEndsEverything() {
        TradeState<Integer> t = state();
        t.addItem(0, 1, 0);
        t.cancel();
        assertEquals(Phase.CANCELLED, t.phase());
        assertEquals(Result.CLOSED, t.confirm(0, 5000));
        assertEquals(Result.CLOSED, t.setGold(0, 1, 5000));
        assertFalse(t.active());
    }
}
