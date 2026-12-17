package gg.resona.zone;

import gg.resona.zone.logic.PointIndex;
import gg.resona.zone.logic.ZoneIndex;
import gg.resona.zone.model.CuboidShape;
import gg.resona.zone.model.CylinderShape;
import gg.resona.zone.model.RingShape;
import gg.resona.zone.model.Shape;
import gg.resona.zone.model.ShrinePalette;
import gg.resona.zone.model.TitleStyle;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneRules;
import gg.resona.zone.model.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoneIndexTest {

    static ZoneDef zone(String id, int priority, Shape shape) {
        return zone(id, priority, shape, null, ZoneRules.DEFAULT);
    }

    static ZoneDef zone(String id, int priority, Shape shape, String world, ZoneRules rules) {
        return new ZoneDef(id, id, "", ZoneType.FIELD, 1, 10, world, priority, shape, rules, TitleStyle.DEFAULT, 0, "primary",
                List.of(), ShrinePalette.DEFAULT, List.of());
    }

    private static final ZoneDef HUB = zone("hub", 10, new RingShape(0, 0, 0, 80, -64, 320));
    private static final ZoneDef FIELDS = zone("fields", 0, new RingShape(0, 0, 80, 400, -64, 320));
    private static final ZoneDef YARD = zone("yard", 20, CuboidShape.ofBlocks(-46, -64, 8, -24, 319, 24));
    private static final ZoneDef CAMP = zone("camp", 0, new CylinderShape(200, 0, 20, -64, 320));
    private static final ZoneDef CAVE = zone("cave", 30, new CylinderShape(200, 0, 10, -64, 40));

    private final ZoneIndex index = new ZoneIndex(List.of(HUB, FIELDS, YARD, CAMP, CAVE), "world", 1024);

    @Test
    void higherPriorityWins() {
        assertSame(YARD, index.resolve("world", -30, 70, 10));
        assertSame(HUB, index.resolve("world", 30, 70, 10));
        assertSame(FIELDS, index.resolve("world", 100, 70, 0));
    }

    @Test
    void equalPrioritySmallerAreaWins() {
        // camp and fields both have priority 0; the camp is far smaller.
        assertSame(CAMP, index.resolve("world", 215, 70, 0));
        assertSame(FIELDS, index.resolve("world", 225, 70, 0));
    }

    @Test
    void heightLimitedZonesOnlyApplyInsideTheirBand() {
        assertSame(CAVE, index.resolve("world", 200, 20, 0));
        assertSame(CAMP, index.resolve("world", 200, 60, 0));
        assertSame(CAVE, index.resolveColumn("world", 200, 0), "column lookups ignore height");
        assertEquals(List.of(CAVE, CAMP, FIELDS), index.stack("world", 200, 20, 0));
    }

    @Test
    void negativeCoordinatesUseFloorChunks() {
        assertSame(YARD, index.resolve("world", -24.5, 70, 8.0));
        assertSame(HUB, index.resolve("world", -0.5, 70, -0.5));
        assertSame(FIELDS, index.resolve("world", -390.2, 70, -0.7));
    }

    @Test
    void outsideEveryZoneResolvesNullAndWorldsAreSeparate() {
        assertNull(index.resolve("world", 5000, 70, 0));
        assertNull(index.resolve("other", 0, 70, 0));
        ZoneDef inst = zone("inst", 0, new CylinderShape(0, 0, 50, -64, 320), "instance", ZoneRules.DEFAULT);
        ZoneIndex two = new ZoneIndex(List.of(HUB, inst), "world", 64);
        assertSame(HUB, two.resolve("world", 1, 70, 1));
        assertSame(inst, two.resolve("instance", 1, 70, 1));
    }

    @Test
    void ringHoleChunksHaveNoCandidate() {
        // Chunk (0, 0) lies wholly inside the fields' 80-block hole.
        assertFalse(List.of(index.candidates("world", 0, 0)).contains(FIELDS));
        assertTrue(List.of(index.candidates("world", 6, 0)).contains(FIELDS));
    }

    @Test
    void candidatesAreCachedAndOrdered() {
        ZoneDef[] a = index.candidates("world", -2, 0);
        assertSame(a, index.candidates("world", -2, 0));
        assertEquals(List.of(YARD, HUB), List.of(a));
    }

    @Test
    void cacheIsBoundedAndStaysCorrect() {
        ZoneIndex small = new ZoneIndex(List.of(HUB, FIELDS), "world", 64);
        for (int cx = -40; cx < 40; cx++) {
            for (int cz = -40; cz < 40; cz++) small.candidates("world", cx, cz);
        }
        assertTrue(small.cachedChunks() <= 64);
        assertSame(FIELDS, small.resolve("world", 150, 70, -150));
    }

    @Test
    void nearBorderFlagsChunksTouchingNonEnterableZones() {
        ZoneRules closed = new ZoneRules(false, false, false, 1, false, false, ZoneRules.Weather.NONE, -1, null);
        ZoneDef wall = zone("uncharted", 0, new RingShape(0, 0, 400, Double.POSITIVE_INFINITY, -64, 320), null, closed);
        ZoneIndex idx = new ZoneIndex(List.of(FIELDS, wall), "world", 64);
        assertTrue(idx.nearBorder("world", 25, 0));
        assertFalse(idx.nearBorder("world", 10, 0));
        assertSame(wall, idx.resolve("world", 401, 70, 0));
    }

    @Test
    void chunkKeyIsUniqueForNegativeCoordinates() {
        assertFalse(ZoneIndex.chunkKey(-1, 0) == ZoneIndex.chunkKey(0, -1));
        assertFalse(ZoneIndex.chunkKey(-1, -1) == ZoneIndex.chunkKey(0, 0));
        assertEquals(ZoneIndex.chunkKey(3, -7), ZoneIndex.chunkKey(3, -7));
    }

    record P(String id, double x, double z, double r) {
    }

    @Test
    void pointIndexStoresPointsInEveryTouchedChunk() {
        P a = new P("a", 0, 0, 20), b = new P("b", 100, -100, 5), c = new P("c", -8, -8, 0);
        PointIndex<P> idx = PointIndex.of(List.of(a, b, c), p -> "world", P::x, P::z, P::r);
        assertEquals(3, idx.size());
        assertEquals(List.of(a, c), idx.bucket("world", -1, -1));
        assertEquals(List.of(a), idx.bucket("world", 19, 19));
        assertEquals(List.of(a), idx.bucket("world", -20, 15));
        assertEquals(List.of(), idx.bucket("world", 40, 0));
        assertEquals(List.of(b), idx.bucket("world", 100, -100));
        assertEquals(List.of(b), idx.chunk("world", 6, -7));
        assertEquals(List.of(), idx.bucket("nether", 0, 0));
    }
}
