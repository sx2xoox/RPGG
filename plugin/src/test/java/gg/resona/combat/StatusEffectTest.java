package gg.resona.combat;

import gg.resona.combat.status.ActiveEffect;
import gg.resona.combat.status.DiminishingReturns;
import gg.resona.combat.status.RefreshRule;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusEffectTest {

    private static StatusEffectDef def(StatusMechanic m, int maxStacks, int interval, int duration, int maxDuration, RefreshRule rule) {
        return new StatusEffectDef("test", m, m.harmfulByDefault(), "icon.status.test", maxStacks, interval, duration, maxDuration,
                rule, 0.1, Element.FIRE, true, false, null, 0, null, 0);
    }

    @Test
    void stacksCapAtMax() {
        ActiveEffect a = new ActiveEffect(def(StatusMechanic.BURN, 3, 10, 80, 160, RefreshRule.REFRESH), 80, 1, 0, null, null);
        a.reapply(80, 1, 0, null, null);
        a.reapply(80, 5, 0, null, null);
        assertEquals(3, a.stacks());
        assertEquals(0.3, a.strength(), 1e-9);
    }

    @Test
    void refreshTakesLongerOfRemainingAndNew() {
        ActiveEffect a = new ActiveEffect(def(StatusMechanic.BURN, 3, 10, 80, 160, RefreshRule.REFRESH), 80, 1, 0, null, null);
        for (int i = 0; i < 60; i++) a.tick();
        assertEquals(20, a.remaining());
        a.reapply(80, 1, 0, null, null);
        assertEquals(80, a.remaining());
        assertEquals(80, a.duration());
        a.reapply(10, 1, 0, null, null); // shorter: keeps 80
        assertEquals(80, a.remaining());
    }

    @Test
    void extendAddsUpToCap() {
        ActiveEffect a = new ActiveEffect(def(StatusMechanic.SHOCK, 1, 10, 60, 100, RefreshRule.EXTEND), 60, 1, 0, null, null);
        a.reapply(60, 1, 0, null, null);
        assertEquals(100, a.remaining());
    }

    @Test
    void keepDoesNotRefresh() {
        ActiveEffect a = new ActiveEffect(def(StatusMechanic.STUN, 1, 5, 20, 60, RefreshRule.KEEP), 20, 1, 0, null, null);
        for (int i = 0; i < 10; i++) a.tick();
        a.reapply(20, 1, 0, null, null);
        assertEquals(10, a.remaining());
    }

    @Test
    void initialDurationClampedToMax() {
        ActiveEffect a = new ActiveEffect(def(StatusMechanic.BURN, 1, 10, 80, 100, RefreshRule.REFRESH), 10_000, 1, 0, null, null);
        assertEquals(100, a.remaining());
    }

    @Test
    void pulsesEveryIntervalAndExpires() {
        ActiveEffect a = new ActiveEffect(def(StatusMechanic.BURN, 1, 10, 40, 40, RefreshRule.REFRESH), 40, 1, 0, null, null);
        int pulses = 0;
        int ticks = 0;
        while (!a.expired()) {
            if (a.tick()) pulses++;
            ticks++;
        }
        assertEquals(40, ticks);
        assertEquals(4, pulses);
    }

    @Test
    void potencyKeepsStrongest() {
        ActiveEffect a = new ActiveEffect(def(StatusMechanic.SHIELD, 1, 20, 200, 400, RefreshRule.REFRESH), 200, 1, 500, null, null);
        a.reapply(200, 1, 300, null, null);
        assertEquals(500, a.potency(), 1e-9);
        a.reapply(200, 1, 800, null, null);
        assertEquals(800, a.potency(), 1e-9);
    }

    @Test
    void diminishingReturnsHalvesThenImmune() {
        DiminishingReturns dr = new DiminishingReturns();
        long t = 1000;
        int window = 300;
        assertEquals(1.0, dr.factor(t), 1e-9);
        dr.record(t, window);
        assertEquals(0.5, dr.factor(t + 40), 1e-9);
        dr.record(t + 40, window);
        assertEquals(0.25, dr.factor(t + 80), 1e-9);
        dr.record(t + 80, window);
        assertEquals(0.0, dr.factor(t + 120), 1e-9);
        // Window restarts on each application; after it elapses, full duration again.
        assertFalse(dr.expired(t + 80 + window - 1));
        assertEquals(1.0, dr.factor(t + 80 + window), 1e-9);
        assertTrue(dr.expired(t + 80 + window));
    }

    @Test
    void parserReadsDefinitionAndValidates() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("chill.mechanic", "chill");
        y.set("chill.element", "frost");
        y.set("chill.max-stacks", 3);
        y.set("chill.duration", 4);
        y.set("chill.magnitude", 0.15);
        y.set("chill.convert.at", 3);
        y.set("chill.convert.into", "freeze");
        y.set("chill.convert.duration", 1.5);
        y.set("bad.mechanic", "nope");
        y.set("weak.mechanic", "weaken");
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        StatusEffectDef chill = StatusEffectDef.parse("chill", y.getConfigurationSection("chill"), ctx);
        assertNotNull(chill);
        assertEquals(StatusMechanic.CHILL, chill.mechanic());
        assertEquals(80, chill.durationTicks());
        assertEquals(3, chill.convertAt());
        assertEquals("freeze", chill.convertInto());
        assertEquals(30, chill.convertDurationTicks());
        assertTrue(chill.harmful());
        assertEquals("icon.status.chill", chill.icon());
        long errorsBefore = issues.errorCount();
        assertEquals(0, errorsBefore);

        assertNull(StatusEffectDef.parse("bad", y.getConfigurationSection("bad"), ctx));
        assertEquals(1, issues.errorCount());
        // weaken without magnitude is an error
        assertNotNull(StatusEffectDef.parse("weak", y.getConfigurationSection("weak"), ctx));
        assertEquals(2, issues.errorCount());
    }
}
