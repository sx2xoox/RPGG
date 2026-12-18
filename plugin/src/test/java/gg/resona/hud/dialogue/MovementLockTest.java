package gg.resona.hud.dialogue;

import gg.resona.core.event.CharacterUnloadEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The movement lock never leaves a player stuck (backup kept on a second lock, bad backups replaced). */
class MovementLockTest {

    static final class Fake implements MovementLock.Body {
        boolean exempt;
        float walk = 0.2f;
        double base = 0.1;
        Float savedWalk;
        Double savedBase;
        boolean jump;
        boolean move;

        @Override public boolean exempt() { return exempt; }
        @Override public float walkSpeed() { return walk; }
        @Override public void walkSpeed(float v) { walk = v; base = v / 2.0; }
        @Override public double moveBase() { return base; }
        @Override public void moveBase(double v) { base = v; }
        @Override public Float savedWalk() { return savedWalk; }
        @Override public Double savedBase() { return savedBase; }
        @Override public void save(float w, double b) { savedWalk = w; savedBase = b; }
        @Override public void clearSaved() { savedWalk = null; savedBase = null; }
        @Override public void jumpLock(boolean on) { jump = on; }
        @Override public void moveLock(boolean on) { move = on; }
    }

    @Test
    void lockThenUnlockRestoresEverything() {
        Fake f = new Fake();
        f.walk = 0.3f;
        f.base = 0.13;
        MovementLock.lock(f, MovementLock.Mode.WALK);
        assertEquals(0f, f.walk);
        assertTrue(f.jump);
        assertEquals(0.3f, f.savedWalk);
        MovementLock.unlock(f);
        assertEquals(0.3f, f.walk);
        assertEquals(0.13, f.base, 1e-9);
        assertFalse(f.jump);
        assertNull(f.savedWalk);
    }

    @Test
    void secondLockKeepsTheFirstBackup() {
        Fake f = new Fake();
        MovementLock.lock(f, MovementLock.Mode.WALK);
        MovementLock.lock(f, MovementLock.Mode.WALK); // walk is 0 now: must not become the backup
        assertEquals(0.2f, f.savedWalk);
        MovementLock.unlock(f);
        assertEquals(0.2f, f.walk);
        assertEquals(0.1, f.base, 1e-9);
    }

    @Test
    void badBackupRestoresDefaults() {
        Fake f = new Fake();
        f.walk = 0f;
        f.base = 0;
        f.savedWalk = 0f;
        f.savedBase = Double.NaN;
        MovementLock.unlock(f);
        assertEquals(MovementLock.DEFAULT_WALK, f.walk);
        assertEquals(MovementLock.DEFAULT_MOVE_BASE, f.base, 1e-9);
        assertNull(f.savedWalk);
    }

    @Test
    void unlockWithoutBackupTouchesNoSpeed() {
        Fake f = new Fake();
        f.walk = 0.5f;
        f.base = 0.25;
        f.jump = true;
        MovementLock.unlock(f);
        assertEquals(0.5f, f.walk);
        assertEquals(0.25, f.base, 1e-9);
        assertFalse(f.jump);
    }

    @Test
    void forceUnlockFreesAPlayerLeftAtZero() {
        Fake f = new Fake();
        f.walk = 0f;
        f.base = 0;
        MovementLock.forceUnlock(f);
        assertEquals(MovementLock.DEFAULT_WALK, f.walk);
        assertEquals(MovementLock.DEFAULT_MOVE_BASE, f.base, 1e-9);
    }

    @Test
    void exemptAndAttrModes() {
        Fake f = new Fake();
        f.exempt = true;
        MovementLock.lock(f, MovementLock.Mode.WALK);
        assertEquals(0.2f, f.walk);
        assertFalse(f.jump);
        Fake g = new Fake();
        MovementLock.lock(g, MovementLock.Mode.ATTR);
        assertTrue(g.move);
        assertTrue(g.jump);
        assertEquals(0.2f, g.walk);
        MovementLock.unlock(g);
        assertFalse(g.move);
        assertFalse(g.jump);
        Fake h = new Fake();
        MovementLock.lock(h, MovementLock.Mode.NONE);
        assertFalse(h.jump);
    }

    /**
     * ProfileService.detach fires CharacterUnloadEvent and stores the held slot right after it, in the same call: the
     * box must close inside the event (synchronous, LOWEST, also for cancelled-looking events) so the parked slot is
     * back first (docs/modules/hud_dialogue.md §6.7). Quit closes at LOWEST too, before the profile listener.
     */
    @Test
    void unloadAndQuitCloseInsideTheEventBeforeTheSlotIsStored() {
        EventHandler unload = handler(DialogueInput.class, CharacterUnloadEvent.class);
        assertEquals(EventPriority.LOWEST, unload.priority());
        assertFalse(unload.ignoreCancelled());
        assertEquals(EventPriority.LOWEST, handler(DialogueInput.class, PlayerQuitEvent.class).priority());
    }

    /** The crash cleanup runs on join before anything else reads the walk speed. */
    @Test
    void joinCleanupRunsFirst() {
        EventHandler join = handler(MovementLock.joinCleanup().getClass(), PlayerJoinEvent.class);
        assertEquals(EventPriority.LOWEST, join.priority());
    }

    private static EventHandler handler(Class<?> type, Class<?> event) {
        for (Method m : type.getDeclaredMethods()) {
            EventHandler h = m.getAnnotation(EventHandler.class);
            if (h != null && m.getParameterCount() == 1 && m.getParameterTypes()[0] == event) return h;
        }
        throw new AssertionError(type.getSimpleName() + " has no handler for " + event.getSimpleName());
    }
}
