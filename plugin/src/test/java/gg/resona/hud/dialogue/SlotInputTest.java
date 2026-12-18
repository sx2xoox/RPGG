package gg.resona.hud.dialogue;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Keys 1–4 and the wheel arrive as held-slot changes; the park slot 5–7 keeps them apart. */
class SlotInputTest {

    @Test
    void parkPrefersAnEmptySlot() {
        Set<Integer> full = Set.of(5, 6);
        assertEquals(7, SlotInput.choosePark(0, List.of(6, 5, 7), s -> !full.contains(s)));
        assertEquals(5, SlotInput.choosePark(5, List.of(6, 5, 7), s -> true));
        assertEquals(6, SlotInput.choosePark(2, List.of(6, 5, 7), s -> false));
        assertEquals(6, SlotInput.choosePark(2, List.of(0, 8), s -> true), "slots outside 5–7 are ignored");
    }

    @Test
    void numbersAndWheel() {
        SlotInput in = new SlotInput(6);
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.NUMBER, 2), in.decode(2, 100));
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.WHEEL, 1), in.decode(7, 120));
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.WHEEL, -1), in.decode(5, 140));
        assertEquals(SlotInput.Kind.IGNORE, in.decode(6, 160).kind());
        // a hotbar key two slots from the park slot cannot be told from a fast wheel step
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.WHEEL, 1), in.decode(8, 180));
    }

    @Test
    void fastWheelThroughSlotZeroIsNotKeyOne() {
        SlotInput in = new SlotInput(6);
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.WHEEL, 1), in.decode(7, 100));
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.WHEEL, 1), in.decode(8, 101));
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.WHEEL, 1), in.decode(0, 102));
        // the window ends: slot 0 is key 1 again
        assertEquals(new SlotInput.Decoded(SlotInput.Kind.NUMBER, 0), in.decode(0, 102 + SlotInput.WHEEL_WINDOW + 1));
    }

    @Test
    void distanceWrapsAroundTheHotbar() {
        SlotInput in = new SlotInput(7);
        assertEquals(1, in.distance(8));
        assertEquals(2, in.distance(0));
        assertEquals(-2, in.distance(5));
        assertEquals(0, in.distance(7));
    }
}
