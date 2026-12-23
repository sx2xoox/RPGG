package gg.resona.dungeon;

import gg.resona.dungeon.logic.DamageLog;
import gg.resona.dungeon.logic.DamageLog.Part;
import gg.resona.dungeon.logic.DamageLog.Row;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DamageLogTest {

    private final UUID a = new UUID(0, 1), b = new UUID(0, 2), idle = new UUID(0, 3);

    @Test
    void partsAreRankedOnTheirOwnAndAddUp() {
        DamageLog log = new DamageLog();
        log.join(idle);
        log.hit(a, Part.ROOMS, 300);
        log.hit(b, Part.ROOMS, 100);
        log.hit(b, Part.GUARDIAN, 500);
        log.hit(b, Part.GUARDIAN, 100);
        log.time(Part.ROOMS, 10_000);
        log.time(Part.GUARDIAN, 20_000);

        assertEquals(List.of(a, b, idle), log.rows(Part.ROOMS).stream().map(Row::id).toList());
        Row guardian = log.rows(Part.GUARDIAN).getFirst();
        assertEquals(b, guardian.id());
        assertEquals(1, guardian.share(), 1e-9);
        assertEquals(30, guardian.perSecond(), 1e-9);
        assertEquals(500, guardian.maxHit(), 1e-9);
        Row all = log.rows(null).getFirst();
        assertEquals(b, all.id());
        assertEquals(700, all.damage(), 1e-9);
        assertEquals(0.7, all.share(), 1e-9);
        assertEquals(700 / 30.0, all.perSecond(), 1e-9);
        assertEquals(300 / 700.0, log.rows(null).get(1).bar(), 1e-9);
        assertEquals(0, log.rows(null).get(2).damage(), 1e-9);
    }

    @Test
    void aViewerBelowTheCutTakesTheLastPlace() {
        DamageLog log = new DamageLog();
        for (int i = 1; i <= 8; i++) log.hit(new UUID(1, i), Part.GUARDIAN, 1000 - i);
        List<Row> rows = log.rows(null);
        List<Row> seen = DamageLog.visible(rows, 5, new UUID(1, 7));
        assertEquals(5, seen.size());
        assertEquals(7, seen.getLast().rank());
        assertEquals(5, DamageLog.visible(rows, 5, new UUID(1, 2)).getLast().rank());
    }

    @Test
    void noDamageAndBadValuesStayZero() {
        DamageLog log = new DamageLog();
        log.join(a);
        log.hit(a, Part.ROOMS, Double.NaN);
        log.hit(a, Part.ROOMS, -5);
        Row r = log.rows(null).getFirst();
        assertEquals(0, r.damage());
        assertEquals(0, r.share());
        assertEquals(0, r.bar());
    }
}
