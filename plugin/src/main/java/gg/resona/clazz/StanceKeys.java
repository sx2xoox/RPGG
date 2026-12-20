package gg.resona.clazz;

import java.util.function.IntPredicate;

/**
 * Number-key mapping of Resonance Stance. The weapon never moves: it stays in the hotbar slot the
 * player put it in. Keys 1–5 always cast the equipped skills 1–5, whatever slot the weapon is in.
 *
 * <p>That needs one trick when the weapon sits on a skill key (slots 1–5): the client sends no
 * slot-change packet for re-selecting the already-selected slot
 * ({@code MultiPlayerGameMode.ensureHasSentCarriedItem} only sends when the selection differs from
 * the last sent index), so with the selection on the weapon slot, pressing its own number would
 * never reach the server. On stance entry the <em>selection</em> therefore parks on an empty slot
 * outside the skill keys (6–9) for the whole stance and returns to the weapon slot on exit; every
 * press of 1–5 is then a real slot change the server reads as skill input and cancels. The weapon
 * stays put and is shown in the hand by an equipment packet (see {@code HeldWeapon}).
 *
 * <p>Parking is impossible or unwanted in two cases, which keep the old mapping where the displaced
 * skill moves to key 6 (the HUD labels it 6): bows, whose right-click draw needs the bow really in
 * the main hand server-side, and a hotbar with no empty slot among 6–9. A weapon already in slots
 * 6–9 needs no parking and keeps the plain 1–5 mapping with the selection on the weapon.
 *
 * <p>All slots here are 0-based hotbar indices; skill indices are 0–4. {@code parkSlot} is the
 * parked selection index, or -1 when not parked.
 */
public final class StanceKeys {

    /** Hotbar index of the key that takes over the displaced skill when not parked (key 6). */
    public static final int OVERFLOW_SLOT = 5;

    /** First hotbar index outside the skill keys; park candidates are this through 8. */
    private static final int FIRST_PARK_SLOT = 5;

    private StanceKeys() {
    }

    /**
     * Park slot for a weapon in {@code weaponSlot}: the first empty slot among 6–9, or -1 when the
     * weapon is already outside the skill keys (no parking needed) or none of 6–9 is empty.
     */
    public static int parkSlot(int weaponSlot, IntPredicate empty) {
        if (weaponSlot < 0 || weaponSlot >= FIRST_PARK_SLOT) return -1;
        for (int slot = FIRST_PARK_SLOT; slot <= 8; slot++) {
            if (empty.test(slot)) return slot;
        }
        return -1;
    }

    /** Whether keys 1–5 map plainly onto skills 1–5 (parked, or weapon outside the skill keys). */
    public static boolean plainMapping(int weaponSlot, int parkSlot) {
        return parkSlot >= 0 || weaponSlot < 0 || weaponSlot >= FIRST_PARK_SLOT;
    }

    /** 1-based number key that casts skill {@code skill} (for HUD / action-bar labels). */
    public static int keyForSkill(int weaponSlot, int parkSlot, int skill) {
        if (plainMapping(weaponSlot, parkSlot)) return skill + 1;
        return skill == weaponSlot ? OVERFLOW_SLOT + 1 : skill + 1;
    }

    /** Skill cast by selecting hotbar index {@code slot}, or -1 when that key casts nothing. */
    public static int skillForSlot(int weaponSlot, int parkSlot, int slot) {
        if (plainMapping(weaponSlot, parkSlot)) {
            return slot >= 0 && slot < FIRST_PARK_SLOT ? slot : -1;
        }
        if (slot == OVERFLOW_SLOT) return weaponSlot;
        if (slot < 0 || slot >= FIRST_PARK_SLOT || slot == weaponSlot) return -1;
        return slot;
    }
}
