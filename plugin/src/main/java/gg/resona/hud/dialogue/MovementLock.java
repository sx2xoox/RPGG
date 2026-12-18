package gg.resona.hud.dialogue;

import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Keeps a player in place while talking (docs/modules/hud_dialogue.md §8).
 *
 * <p>Mode {@code walk} (default): walk speed 0 plus a transient jump modifier. {@code setWalkSpeed} also rewrites the
 * {@code MOVEMENT_SPEED} base value and both are saved with the player, so the old values are written to the player's
 * PDC <em>before</em> the change and restored from there on every way out, including the next join after a crash.
 * Mode {@code attr} uses transient attribute modifiers only (zooms the camera with the default FOV effect); {@code none}
 * does not lock. Creative and spectator players are never locked.
 *
 * <p>The decisions live in {@link #lock(Body, Mode)} / {@link #unlock(Body)} against the small {@link Body} view so they
 * are testable without a server; {@link #of(Player)} adapts a real player.
 */
public final class MovementLock {

    public enum Mode { WALK, ATTR, NONE }

    /** Fallbacks when a backup is missing or unusable (vanilla defaults). */
    public static final float DEFAULT_WALK = 0.2f;
    public static final double DEFAULT_MOVE_BASE = 0.1;

    public static final NamespacedKey WALK_KEY = new NamespacedKey("resona", "dialogue_walk_speed");
    public static final NamespacedKey BASE_KEY = new NamespacedKey("resona", "dialogue_move_base");
    public static final NamespacedKey JUMP_KEY = new NamespacedKey("resona", "dialogue_lock_jump");
    public static final NamespacedKey MOVE_KEY = new NamespacedKey("resona", "dialogue_lock_move");
    public static final NamespacedKey SLOT_KEY = new NamespacedKey("resona", "dialogue_held_slot");

    private MovementLock() {
    }

    /** What the lock reads and writes on a player. */
    public interface Body {
        boolean exempt();

        float walkSpeed();

        void walkSpeed(float v);

        double moveBase();

        void moveBase(double v);

        Float savedWalk();

        Double savedBase();

        void save(float walk, double base);

        void clearSaved();

        void jumpLock(boolean on);

        void moveLock(boolean on);
    }

    /** Applies the lock. Calling it again while locked keeps the first backup (never backs up a 0). */
    public static void lock(Body b, Mode mode) {
        if (mode == Mode.NONE || b.exempt()) return;
        if (mode == Mode.ATTR) {
            b.moveLock(true);
            b.jumpLock(true);
            return;
        }
        if (b.savedWalk() == null) b.save(b.walkSpeed(), b.moveBase());
        b.walkSpeed(0f);
        b.jumpLock(true);
    }

    /** Removes every lock this class can apply and restores a saved walk speed. Safe to call when not locked. */
    public static void unlock(Body b) {
        b.jumpLock(false);
        b.moveLock(false);
        Float walk = b.savedWalk();
        if (walk == null) return;
        Double base = b.savedBase();
        b.walkSpeed(usable(walk) ? walk : DEFAULT_WALK);
        // setWalkSpeed(v) rewrote the attribute base to v/2: put back whatever it was before the lock
        b.moveBase(base != null && base > 0 && !base.isNaN() && !base.isInfinite() ? base : DEFAULT_MOVE_BASE);
        b.clearSaved();
    }

    /** Admin unlock: like {@link #unlock} but without a backup the vanilla defaults are written. */
    public static void forceUnlock(Body b) {
        if (b.savedWalk() == null && b.walkSpeed() <= 0) b.save(DEFAULT_WALK, DEFAULT_MOVE_BASE);
        unlock(b);
    }

    private static boolean usable(Float v) {
        return v != null && v > 0 && !v.isNaN() && !v.isInfinite();
    }

    // ------------------------------------------------------------------ Bukkit adapter

    public static Body of(Player p) {
        return new Body() {
            private PersistentDataContainer pdc() {
                return p.getPersistentDataContainer();
            }

            @Override
            public boolean exempt() {
                return p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR;
            }

            @Override
            public float walkSpeed() {
                return p.getWalkSpeed();
            }

            @Override
            public void walkSpeed(float v) {
                p.setWalkSpeed(Math.clamp(v, -1f, 1f));
            }

            @Override
            public double moveBase() {
                AttributeInstance a = p.getAttribute(Attribute.MOVEMENT_SPEED);
                return a == null ? DEFAULT_MOVE_BASE : a.getBaseValue();
            }

            @Override
            public void moveBase(double v) {
                AttributeInstance a = p.getAttribute(Attribute.MOVEMENT_SPEED);
                if (a != null) a.setBaseValue(v);
            }

            @Override
            public Float savedWalk() {
                return pdc().get(WALK_KEY, PersistentDataType.FLOAT);
            }

            @Override
            public Double savedBase() {
                return pdc().get(BASE_KEY, PersistentDataType.DOUBLE);
            }

            @Override
            public void save(float walk, double base) {
                pdc().set(WALK_KEY, PersistentDataType.FLOAT, walk);
                pdc().set(BASE_KEY, PersistentDataType.DOUBLE, base);
            }

            @Override
            public void clearSaved() {
                pdc().remove(WALK_KEY);
                pdc().remove(BASE_KEY);
            }

            @Override
            public void jumpLock(boolean on) {
                modifier(p, Attribute.JUMP_STRENGTH, JUMP_KEY, on);
            }

            @Override
            public void moveLock(boolean on) {
                modifier(p, Attribute.MOVEMENT_SPEED, MOVE_KEY, on);
            }
        };
    }

    private static void modifier(Player p, Attribute attr, NamespacedKey key, boolean on) {
        AttributeInstance a = p.getAttribute(attr);
        if (a == null) return;
        a.removeModifier(key);
        if (on) a.addTransientModifier(new AttributeModifier(key, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }

    /**
     * Join cleanup (registered even when the HUD dialogue is off): restores a lock left by a crash and forgets a
     * stale held-slot backup. The slot itself is set by the profile module when the character attaches.
     */
    public static void cleanup(Player p) {
        unlock(of(p));
        p.getPersistentDataContainer().remove(SLOT_KEY);
    }

    /**
     * The join cleanup as a listener. The core plugin registers it before any module, so a lock left by a crash is
     * undone even when the HUD module or {@code dialogue.enabled} is off (docs/modules/hud_dialogue.md §8).
     */
    public static org.bukkit.event.Listener joinCleanup() {
        return new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
            public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
                cleanup(e.getPlayer());
            }
        };
    }
}
