package gg.resona.npc;

import gg.resona.npc.data.NpcCharacterData;
import gg.resona.npc.logic.Flags;
import gg.resona.npc.model.Action;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagsTest {

    @Test
    void setAddClear() {
        NpcCharacterData d = new NpcCharacterData();
        assertEquals(0, Flags.get(d, "a"));
        Flags.set(d, "a", 2);
        assertEquals(2, Flags.get(d, "a"));
        Flags.add(d, "a", 3);
        assertEquals(5, Flags.get(d, "a"));
        Flags.add(d, "a", -10);
        assertEquals(0, Flags.get(d, "a"));
        assertFalse(d.flags.containsKey("a"), "zero removes the entry so saved data stays small");
    }

    @Test
    void valuesAreClamped() {
        NpcCharacterData d = new NpcCharacterData();
        Flags.set(d, "a", -4);
        assertEquals(0, Flags.get(d, "a"));
        Flags.set(d, "a", Flags.MAX);
        Flags.add(d, "a", Integer.MAX_VALUE);
        assertEquals(Flags.MAX, Flags.get(d, "a"), "no overflow");
    }

    @Test
    void applyHandlesOnlyFlagActions() {
        NpcCharacterData d = new NpcCharacterData();
        assertTrue(Flags.apply(d, new Action.SetFlag("door", 1)));
        assertTrue(Flags.apply(d, new Action.AddFlag("door", 2)));
        assertEquals(3, Flags.get(d, "door"));
        assertTrue(Flags.apply(d, new Action.ClearFlag("door")));
        assertEquals(0, Flags.get(d, "door"));
        assertFalse(Flags.apply(d, new Action.Sound("minecraft:block.bell.use", 1f)));
    }

    @Test
    void claimIsOneTime() {
        NpcCharacterData d = new NpcCharacterData();
        assertTrue(Flags.claim(d, "gift"));
        assertFalse(Flags.claim(d, "gift"));
        assertFalse(Flags.claim(d, "gift"));
        assertEquals(1, Flags.get(d, "gift"));
    }
}
