package gg.resona.clazz.stance;

import gg.resona.clazz.StanceKeys;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Stance number keys: the weapon never moves, keys 1–5 cast skills 1–5. When the weapon sits on a
 * skill key the selection parks on an empty slot among 6–9 so its own number still reaches the
 * server; only when parking is impossible (bow, no empty slot) does that skill move to key 6.
 */
class StanceKeysTest {

    @Test
    void weaponOutsideSkillKeysNeedsNoParkAndKeepsPlainMapping() {
        for (int weapon = 5; weapon <= 8; weapon++) {
            assertEquals(-1, StanceKeys.parkSlot(weapon, slot -> true), "weapon " + weapon);
            for (int skill = 0; skill < 5; skill++) {
                assertEquals(skill + 1, StanceKeys.keyForSkill(weapon, -1, skill), "weapon " + weapon);
                assertEquals(skill, StanceKeys.skillForSlot(weapon, -1, skill), "weapon " + weapon);
            }
            assertEquals(-1, StanceKeys.skillForSlot(weapon, -1, StanceKeys.OVERFLOW_SLOT));
        }
    }

    @Test
    void parkedSelectionMakesEverySkillKeyWorkIncludingTheWeaponsOwn() {
        for (int weapon = 0; weapon < 5; weapon++) {
            int park = StanceKeys.parkSlot(weapon, slot -> true);
            assertEquals(5, park, "weapon " + weapon);
            for (int skill = 0; skill < 5; skill++) {
                // weapon in slot 1: key 1 casts skill 1, and so on for every weapon slot
                assertEquals(skill + 1, StanceKeys.keyForSkill(weapon, park, skill),
                        "weapon " + weapon + " skill " + skill);
                assertEquals(skill, StanceKeys.skillForSlot(weapon, park, skill),
                        "weapon " + weapon + " skill " + skill);
            }
            // keys 6–9 cast nothing while parked (6 is the parked slot itself: no event arrives)
            for (int slot = 5; slot <= 8; slot++) {
                assertEquals(-1, StanceKeys.skillForSlot(weapon, park, slot), "slot " + slot);
            }
        }
    }

    @Test
    void parkSlotSkipsOccupiedSlotsAndGivesUpWhenNoneIsEmpty() {
        assertEquals(7, StanceKeys.parkSlot(0, slot -> slot == 7));
        assertEquals(8, StanceKeys.parkSlot(4, slot -> slot >= 8));
        assertEquals(-1, StanceKeys.parkSlot(0, slot -> false));
        assertEquals(-1, StanceKeys.parkSlot(-1, slot -> true));
    }

    @Test
    void unparkedWeaponOnSkillKeyDisplacesOnlyThatSkillToKey6() {
        // bow in slots 1–5, or no empty park slot: the old fallback mapping
        for (int weapon = 0; weapon < 5; weapon++) {
            for (int skill = 0; skill < 5; skill++) {
                int expectedKey = skill == weapon ? 6 : skill + 1;
                assertEquals(expectedKey, StanceKeys.keyForSkill(weapon, -1, skill),
                        "weapon " + weapon + " skill " + skill);
            }
            // the weapon's own number never arrives as an event; if it did, it must not cast
            assertEquals(-1, StanceKeys.skillForSlot(weapon, -1, weapon));
            assertEquals(weapon, StanceKeys.skillForSlot(weapon, -1, StanceKeys.OVERFLOW_SLOT));
        }
    }

    @Test
    void nonSkillKeysCastNothing() {
        for (int weapon = 0; weapon <= 8; weapon++) {
            for (int park : new int[]{-1, 5, 8}) {
                assertEquals(-1, StanceKeys.skillForSlot(weapon, park, 6));
                assertEquals(-1, StanceKeys.skillForSlot(weapon, park, 7));
                assertEquals(-1, StanceKeys.skillForSlot(weapon, park, 8));
                assertEquals(-1, StanceKeys.skillForSlot(weapon, park, -1));
            }
        }
    }
}
