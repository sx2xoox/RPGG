package gg.resona.clazz.engine;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LoadoutTest {

    private static final Predicate<String> LEARNED = Set.of("a", "b", "c", "d", "e", "f")::contains;

    @Test
    void sanitizePadsTrimsAndDropsInvalid() {
        assertEquals(List.of("", "", "", "", ""), Loadout.sanitize(null, LEARNED));
        assertEquals(List.of("a", "", "", "", ""), Loadout.sanitize(List.of("a"), LEARNED));
        assertEquals(List.of("a", "", "b", "", ""), Loadout.sanitize(List.of("a", "zzz", "b", "a"), LEARNED));
        assertEquals(List.of("a", "b", "c", "d", "e"), Loadout.sanitize(List.of("a", "b", "c", "d", "e", "f"), LEARNED));
        assertEquals(List.of("", "b", "", "", ""), Loadout.sanitize(Arrays.asList(null, "b"), LEARNED));
    }

    @Test
    void assignSwapsInsteadOfDuplicating() {
        List<String> bar = List.of("a", "b", "", "", "");
        assertEquals(List.of("a", "b", "c", "", ""), Loadout.assign(bar, 2, "c", LEARNED));
        assertEquals(List.of("b", "a", "", "", ""), Loadout.assign(bar, 0, "b", LEARNED));
        assertEquals(List.of("", "b", "", "", "a"), Loadout.assign(bar, 4, "a", LEARNED));
        assertEquals(bar, Loadout.assign(bar, 0, "a", LEARNED));
    }

    @Test
    void assignRejectsInvalidRequests() {
        List<String> bar = List.of("a", "", "", "", "");
        assertNull(Loadout.assign(bar, 5, "b", LEARNED));
        assertNull(Loadout.assign(bar, -1, "b", LEARNED));
        assertNull(Loadout.assign(bar, 1, "unknown", LEARNED));
        assertNull(Loadout.assign(bar, 1, "", LEARNED));
        assertNull(Loadout.assign(bar, 1, null, LEARNED));
    }

    @Test
    void clearAndFirstEmpty() {
        List<String> bar = List.of("a", "b", "c", "d", "e");
        assertEquals(-1, Loadout.firstEmpty(bar));
        List<String> cleared = Loadout.clear(bar, 1, LEARNED);
        assertEquals(List.of("a", "", "c", "d", "e"), cleared);
        assertEquals(1, Loadout.firstEmpty(cleared));
        assertEquals(bar, Loadout.clear(bar, 9, LEARNED));
        assertEquals(2, Loadout.firstEmpty(List.of("a", "b")));
    }
}
