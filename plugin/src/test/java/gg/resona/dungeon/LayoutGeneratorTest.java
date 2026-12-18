package gg.resona.dungeon;

import gg.resona.dungeon.layout.LayoutGenerator;
import gg.resona.dungeon.layout.LayoutSpec;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.dungeon.layout.RoomType;
import gg.resona.dungeon.layout.Side;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutGeneratorTest {

    static final List<LayoutSpec> SPECS = List.of(
            LayoutSpec.standard(),
            new LayoutSpec(1, 0, false, false, false, 3),
            new LayoutSpec(2, 1, true, false, true, 4),
            new LayoutSpec(8, 7, true, true, true, 16),
            new LayoutSpec(6, 3, true, true, false, 6));

    @Test
    void everyLayoutIsConnectedAndComplete() {
        for (LayoutSpec spec : SPECS) {
            for (long seed = 0; seed < 300; seed++) {
                RiftLayout l = LayoutGenerator.generate(seed, spec);
                String ctx = spec + " seed " + seed;
                assertEquals(spec.roomCount(), l.rooms().size(), ctx);
                assertEquals(RoomType.START, l.start().type(), ctx);
                assertEquals(0, l.start().index(), ctx);
                assertEquals(1, l.rooms().stream().filter(r -> r.type() == RoomType.BOSS).count(), ctx);
                assertEquals(spec.elite() ? 1 : 0, l.rooms().stream().filter(r -> r.type() == RoomType.ELITE).count(), ctx);
                assertEquals(spec.treasure() ? 1 : 0, l.rooms().stream().filter(r -> r.type() == RoomType.TREASURE).count(), ctx);
                assertEquals(spec.puzzle() ? 1 : 0, l.rooms().stream().filter(r -> r.type() == RoomType.PUZZLE).count(), ctx);
                assertEquals(spec.combatRooms(), l.rooms().stream().filter(r -> r.type() == RoomType.COMBAT).count(), ctx);
                assertEquals(spec.corridors(), l.rooms().stream().filter(r -> r.type() == RoomType.CORRIDOR).count(), ctx);
                assertConnected(l, ctx);
                // the boss ends the main path
                List<RiftLayout.Room> main = l.mainPath();
                assertEquals(RoomType.START, main.getFirst().type(), ctx);
                assertEquals(RoomType.BOSS, main.getLast().type(), ctx);
                assertEquals(1, l.boss().doors().size(), ctx + " boss is a dead end");
            }
        }
    }

    private static void assertConnected(RiftLayout l, String ctx) {
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<Integer> q = new ArrayDeque<>(List.of(0));
        while (!q.isEmpty()) {
            int i = q.poll();
            if (!seen.add(i)) continue;
            for (int n : l.room(i).doors().values()) q.add(n);
        }
        assertEquals(l.rooms().size(), seen.size(), ctx + " connected");
        // doors are symmetric and every door has exactly one passage
        for (RiftLayout.Room r : l.rooms()) {
            for (Map.Entry<Side, Integer> d : r.doors().entrySet()) {
                RiftLayout.Room o = l.room(d.getValue());
                assertEquals(r.index(), o.doors().get(d.getKey().opposite()), ctx + " symmetric door");
                long n = l.passages().stream().filter(p -> p.from() == r.index() && p.to() == o.index()
                        || p.from() == o.index() && p.to() == r.index()).count();
                assertEquals(1, n, ctx + " one passage per door");
            }
        }
        assertEquals(l.rooms().size() - 1, l.passages().size(), ctx + " tree");
    }

    @Test
    void roomsAndPassagesNeverOverlap() {
        for (LayoutSpec spec : SPECS) {
            for (long seed = 0; seed < 300; seed++) {
                RiftLayout l = LayoutGenerator.generate(seed, spec);
                String ctx = spec + " seed " + seed;
                List<RiftLayout.Room> rooms = l.rooms();
                for (int i = 0; i < rooms.size(); i++) {
                    RiftLayout.Room a = rooms.get(i);
                    for (int j = i + 1; j < rooms.size(); j++) {
                        RiftLayout.Room b = rooms.get(j);
                        boolean overlap = a.minX() <= b.maxX() && b.minX() <= a.maxX() && a.minZ() <= b.maxZ() && b.minZ() <= a.maxZ();
                        assertFalse(overlap, ctx + " rooms " + i + "/" + j + " overlap");
                    }
                }
                for (RiftLayout.Passage p : l.passages()) {
                    assertTrue(p.length() >= spec.gap(), ctx + " passage length " + p.length());
                    // the passage including its side walls stays clear of every room but its two ends
                    int x0 = p.x0() - (p.side().alongX() ? 0 : 1), x1 = p.x1() + (p.side().alongX() ? 0 : 1);
                    int z0 = p.z0() - (p.side().alongX() ? 1 : 0), z1 = p.z1() + (p.side().alongX() ? 1 : 0);
                    for (RiftLayout.Room r : rooms) {
                        boolean overlap = x0 <= r.maxX() && r.minX() <= x1 && z0 <= r.maxZ() && r.minZ() <= z1;
                        assertFalse(overlap, ctx + " passage " + p.from() + "->" + p.to() + " crosses room " + r.index());
                    }
                    for (RiftLayout.Passage q : l.passages()) {
                        if (q == p) continue;
                        boolean overlap = p.x0() <= q.x1() && q.x0() <= p.x1() && p.z0() <= q.z1() && q.z0() <= p.z1();
                        assertFalse(overlap, ctx + " passages cross");
                    }
                }
            }
        }
    }

    @Test
    void corridorsAreStraightAndDoorsFitTheWalls() {
        for (long seed = 0; seed < 500; seed++) {
            RiftLayout l = LayoutGenerator.generate(seed, LayoutSpec.standard());
            for (RiftLayout.Room r : l.rooms()) {
                if (r.type() == RoomType.CORRIDOR) {
                    assertEquals(2, r.doors().size(), "seed " + seed);
                    List<Side> sides = new ArrayList<>(r.doors().keySet());
                    assertEquals(sides.get(0).opposite(), sides.get(1), "seed " + seed + " corridor turns");
                }
                // a 3-wide door with a 2-block frame either side needs a wall half of at least 3
                for (Side s : r.doors().keySet()) assertTrue(r.wallHalf(s) >= 3, "seed " + seed);
            }
        }
    }

    @Test
    void deterministicBySeed() {
        for (long seed : new long[]{0, 1, 42, -7, Long.MAX_VALUE, 123456789L}) {
            RiftLayout a = LayoutGenerator.generate(seed, LayoutSpec.standard());
            RiftLayout b = LayoutGenerator.generate(seed, LayoutSpec.standard());
            assertEquals(a.rooms(), b.rooms());
            assertEquals(a.passages(), b.passages());
        }
        Set<List<RiftLayout.Room>> distinct = new HashSet<>();
        for (long seed = 0; seed < 50; seed++) distinct.add(LayoutGenerator.generate(seed, LayoutSpec.standard()).rooms());
        assertTrue(distinct.size() > 30, "seeds give varied layouts: " + distinct.size());
    }

    @Test
    void layoutsFitAnInstanceSlot() {
        for (LayoutSpec spec : SPECS) {
            for (long seed = 0; seed < 300; seed++) {
                RiftLayout l = LayoutGenerator.generate(seed, spec);
                int[] b = l.bounds();
                assertNotNull(b);
                // centred on the slot, half of each extent must stay below half the 1024 spacing
                assertTrue(b[2] - b[0] < 900 && b[3] - b[1] < 900, spec + " seed " + seed + " too large");
            }
        }
    }

    @Test
    void randomWalkRarelyFallsBack() {
        int fallbacks = 0;
        for (long seed = 0; seed < 1000; seed++) if (LayoutGenerator.generate(seed, LayoutSpec.standard()).fallback()) fallbacks++;
        assertTrue(fallbacks < 10, "fallbacks " + fallbacks);
    }
}
