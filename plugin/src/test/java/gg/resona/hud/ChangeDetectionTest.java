package gg.resona.hud;

import gg.resona.hud.layout.Sig;
import gg.resona.hud.layout.ToastStack;
import gg.resona.hud.layout.Trail;
import gg.resona.hud.render.BottomState;
import gg.resona.hud.render.CompassFrame;
import gg.resona.hud.layout.CompassRibbon;
import gg.resona.hud.layout.DayPhase;
import gg.resona.profile.DataContainer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lines are only rebuilt and resent when what they show changes. */
class ChangeDetectionTest {

    private static BottomState state() {
        BottomState s = new BottomState();
        s.visible = true;
        s.hp = 800;
        s.hpMax = 1000;
        s.hpFrac = 0.8;
        s.hpTrailFrac = 0.8;
        s.mp = 50;
        s.mpMax = 100;
        s.mpFrac = 0.5;
        s.mpTrailFrac = 0.5;
        return s;
    }

    @Test
    void identicalStateHasIdenticalSignature() {
        Sig sig = new Sig();
        assertEquals(state().signature(sig), state().signature(sig));
    }

    @Test
    void subPixelChangesDoNotResend() {
        Sig sig = new Sig();
        BottomState a = state();
        long before = a.signature(sig);
        a.hpFrac = 0.8 + 0.2 / 65 * 0.3; // well below one bar pixel
        assertEquals(before, a.signature(sig));
    }

    @Test
    void visibleChangesResend() {
        Sig sig = new Sig();
        BottomState a = state();
        long before = a.signature(sig);
        a.hp = 799;
        assertNotEquals(before, a.signature(sig));
        a.hp = 800;
        assertEquals(before, a.signature(sig));
        a.statusCount = 1;
        a.status[0].icon = "icon.status.burn";
        assertNotEquals(before, a.signature(sig));
        a.statusCount = 0;
        a.lowHp = true;
        a.pulse = true;
        long p1 = a.signature(sig);
        a.pulse = false;
        assertNotEquals(p1, a.signature(sig));
    }

    @Test
    void pulseIsIgnoredUnlessHealthIsLow() {
        Sig sig = new Sig();
        BottomState a = state();
        a.pulse = true;
        long x = a.signature(sig);
        a.pulse = false;
        assertEquals(x, a.signature(sig));
    }

    @Test
    void skillSlotsCountOnlyInStance() {
        Sig sig = new Sig();
        BottomState a = state();
        long out = a.signature(sig);
        a.slots[0].step = 5;
        assertEquals(out, a.signature(sig));
        a.stance = true;
        long in = a.signature(sig);
        a.slots[0].step = 4;
        assertNotEquals(in, a.signature(sig));
    }

    @Test
    void hiddenStateIgnoresEverythingElse() {
        Sig sig = new Sig();
        BottomState a = new BottomState();
        long x = a.signature(sig);
        a.hp = 5;
        assertEquals(x, a.signature(sig));
    }

    @Test
    void compassSignatureTracksPixelsNotDegrees() {
        CompassRibbon r = new CompassRibbon(0.75, -69, 69);
        Sig sig = new Sig();
        CompassFrame f = new CompassFrame();
        f.visible = true;
        f.phase = DayPhase.DAY;
        f.facing = 10.0;
        f.offset = r.offset(10.0);
        long a = f.signature(sig, false);
        f.facing = 10.4;
        f.offset = r.offset(10.4); // 7.5 → 7.8 px: same pixel
        assertEquals(a, f.signature(sig, false));
        f.facing = 12;
        f.offset = r.offset(12);
        assertNotEquals(a, f.signature(sig, false));
        // text mode only cares about the wind (45° sectors)
        long t = f.signature(sig, true);
        f.facing = 20;
        assertEquals(t, f.signature(sig, true));
        f.facing = 30;
        assertNotEquals(t, f.signature(sig, true));
    }

    @Test
    void sigIsOrderSensitive() {
        Sig s = new Sig();
        long ab = s.reset().add(1).add(2).value();
        long ba = s.reset().add(2).add(1).value();
        assertNotEquals(ab, ba);
        assertNotEquals(s.reset().add("ab").add("c").value(), s.reset().add("a").add("bc").value());
        assertNotEquals(s.reset().add((CharSequence) null).value(), s.reset().add("").value());
    }

    // ------------------------------------------------------------------ notifications

    @Test
    void toastsShowUpToTheLimitThenQueue() {
        ToastStack<String> t = new ToastStack<>(3, 5, 10_000);
        for (int i = 0; i < 5; i++) t.push(null, "t" + i, 1, 3000, 0);
        assertEquals(List.of("t0", "t1", "t2"), payloads(t));
        assertEquals(2, t.queued());
        assertTrue(t.tick(3000));
        assertEquals(List.of("t3", "t4"), payloads(t));
        assertFalse(t.tick(3100));
        t.tick(6000);
        assertTrue(t.isEmpty());
    }

    @Test
    void higherPriorityReplacesTheWeakest() {
        ToastStack<String> t = new ToastStack<>(3, 5, 10_000);
        t.push(null, "low", 0, 3000, 0);
        t.push(null, "n1", 1, 3000, 0);
        t.push(null, "n2", 1, 3000, 0);
        assertTrue(t.push(null, "critical", 3, 3000, 10));
        assertEquals(List.of("n1", "n2", "critical"), payloads(t));
        // equal priority waits
        assertFalse(t.push(null, "n3", 1, 3000, 20));
        assertEquals(1, t.queued());
    }

    @Test
    void sameKeyMergesAndRestartsTheTimer() {
        ToastStack<String> t = new ToastStack<>(3, 5, 10_000);
        t.push("gold", "+10", 0, 3000, 0);
        int v = t.version();
        assertTrue(t.push("gold", "+25", 0, 3000, 2000));
        assertEquals(List.of("+25"), payloads(t));
        assertNotEquals(v, t.version());
        t.tick(3500);
        assertEquals(1, t.visible().size(), "timer restarted at 2000");
        t.tick(5000);
        assertTrue(t.isEmpty());
    }

    @Test
    void staleQueuedToastsAreDropped() {
        ToastStack<String> t = new ToastStack<>(1, 5, 1000);
        t.push(null, "a", 0, 3000, 0);
        t.push(null, "b", 0, 3000, 0);
        t.tick(3000);
        assertTrue(t.isEmpty(), "b waited 3 s > 1 s");
    }

    @Test
    void shrinkingTheLimitMovesOverflowBackToTheQueue() {
        ToastStack<String> t = new ToastStack<>(3, 5, 10_000);
        for (int i = 0; i < 3; i++) t.push(null, "t" + i, 1, 3000, 0);
        t.configure(2, 5, 10_000);
        assertEquals(2, t.visible().size());
        assertEquals(1, t.queued());
    }

    private static List<String> payloads(ToastStack<String> t) {
        return t.visible().stream().map(ToastStack.Entry::payload).toList();
    }

    // ------------------------------------------------------------------ damage trail

    @Test
    void trailHoldsThenCatchesUp() {
        Trail tr = new Trail(300, 500);
        assertEquals(1.0, tr.update(1.0, 0));
        assertEquals(1.0, tr.update(0.6, 100), 1e-9);
        assertTrue(tr.active());
        assertEquals(1.0, tr.update(0.6, 350), 1e-9);
        assertEquals(0.8, tr.update(0.6, 650), 1e-9);
        assertEquals(0.6, tr.update(0.6, 1000), 1e-9);
        assertFalse(tr.active());
        assertEquals(0.9, tr.update(0.9, 1100), 1e-9); // healing: no trail
    }

    // ------------------------------------------------------------------ settings

    @Test
    void settingsRoundTripThroughTheAccountDocument() {
        HudSettings s = new HudSettings();
        s.compact = true;
        s.scale = HudSettings.Scale.COMPACT;
        String json = DataContainer.GSON.toJson(s);
        HudSettings back = DataContainer.GSON.fromJson(json, HudSettings.class);
        assertTrue(back.compact);
        assertEquals(HudSettings.Scale.COMPACT, back.scaleOrDefault());
        HudSettings old = DataContainer.GSON.fromJson("{\"compact\":true}", HudSettings.class);
        assertEquals(HudSettings.Scale.NORMAL, old.scaleOrDefault());
        assertFalse(old.hideTracker);
        HudSettings bad = DataContainer.GSON.fromJson("{\"scale\":null}", HudSettings.class);
        assertEquals(HudSettings.Scale.NORMAL, bad.scaleOrDefault());
    }
}
