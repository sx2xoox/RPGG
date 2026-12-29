package gg.resona.combat.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LifeStealBudgetTest {

    @Test
    void hugeHitsGiveBackNoMoreThanTheStatEachSecond() {
        LifeStealBudget b = new LifeStealBudget();
        Object who = new Object();
        double perSecond = LifeStealBudget.perSecond(0.05, 7000), got = 0;
        for (int t = 0; t < 10_000; t += 100) got += b.take(who, 50_000, perSecond, t);
        assertEquals(350 * 10.9, got, 1, "one second in hand and the refill of the fight");
    }

    @Test
    void smallHitsPassWhole() {
        LifeStealBudget b = new LifeStealBudget();
        Object who = new Object();
        double got = 0;
        for (int t = 0; t < 5_000; t += 500) got += b.take(who, 2, 40, t);
        assertEquals(20, got, 1e-9);
    }

    @Test
    void theCeilingHoldsHoweverMuchIsStacked() {
        assertEquals(560, LifeStealBudget.perSecond(0.4, 7000), 1e-9);
    }
}
