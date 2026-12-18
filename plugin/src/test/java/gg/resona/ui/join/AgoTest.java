package gg.resona.ui.join;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgoTest {

    private static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;

    @Test
    void buckets() {
        assertEquals(new Ago("moments", 0), Ago.of(30_000));
        assertEquals(new Ago("moments", 0), Ago.of(-5));
        assertEquals(new Ago("minutes", 5), Ago.of(5 * MIN + 10));
        assertEquals(new Ago("hours", 23), Ago.of(DAY - 1));
        assertEquals(new Ago("days", 1), Ago.of(DAY));
        assertEquals(new Ago("days", 29), Ago.of(30 * DAY - 1));
        assertEquals(new Ago("months", 1), Ago.of(30 * DAY));
        assertEquals(new Ago("long", 2), Ago.of(800 * DAY));
    }
}
