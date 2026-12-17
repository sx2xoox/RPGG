package gg.resona.profession;

import gg.resona.profession.gather.Depletion;
import gg.resona.profession.gather.NodeIndex;
import gg.resona.profession.gather.NodeSelector;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.progress.Mastery;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodeSelectorTest {

    private static final NodeSelector.Neighbours CLOSED = (dx, dy, dz) -> true;
    private static final long SALT = 0x1234_5678L;

    @Test
    void hashIsDeterministicAndUniform() {
        assertEquals(NodeSelector.hash(SALT, 10, 64, -3), NodeSelector.hash(SALT, 10, 64, -3));
        int[] buckets = new int[10];
        int n = 0;
        for (int x = -60; x < 60; x++) {
            for (int z = -60; z < 60; z++) {
                double h = NodeSelector.hash(SALT, x, 70, z);
                assertTrue(h >= 0 && h < 1);
                buckets[(int) (h * 10)]++;
                n++;
            }
        }
        for (int b : buckets) assertEquals(n / 10.0, b, n * 0.01, "bucket");
        assertTrue(NodeSelector.hash(SALT, 1, 2, 3) != NodeSelector.hash(SALT + 1, 1, 2, 3));
    }

    @Test
    void densitySelectsTheExpectedShare() {
        NodeDef a = Fixtures.node("a", 0.05), b = Fixtures.node("b", 0.10);
        int hitsA = 0, hitsB = 0, n = 0;
        for (int x = 0; x < 200; x++) {
            for (int z = 0; z < 200; z++) {
                NodeDef d = NodeSelector.select(List.of(a, b), SALT, x, 40, z, CLOSED);
                if (d == a) hitsA++;
                if (d == b) hitsB++;
                n++;
            }
        }
        assertEquals(0.05, hitsA / (double) n, 0.005);
        assertEquals(0.10, hitsB / (double) n, 0.006);
        assertNull(NodeSelector.select(List.of(), SALT, 0, 0, 0, CLOSED));
        assertNull(NodeSelector.select(null, SALT, 0, 0, 0, CLOSED));
    }

    @Test
    void exposedNodesNeedAnOpenNeighbour() {
        NodeDef d = Fixtures.node("full", 1.0, true, Fixtures.node("x", 1).yields());
        assertNull(NodeSelector.select(List.of(d), SALT, 5, 5, 5, CLOSED));
        NodeSelector.Neighbours airAbove = (dx, dy, dz) -> !(dx == 0 && dy == 1 && dz == 0);
        assertSame(d, NodeSelector.select(List.of(d), SALT, 5, 5, 5, airAbove));
    }

    @Test
    void horizontalNeighboursAcrossTheChunkBorderAreIgnored() {
        // open only to the west (dx = -1)
        NodeSelector.Neighbours west = (dx, dy, dz) -> !(dx == -1 && dy == 0 && dz == 0);
        assertTrue(NodeSelector.exposed(5, 5, west));
        assertFalse(NodeSelector.exposed(16, 5, west), "x = 16 is local 0: its west neighbour is in the next chunk");
        NodeSelector.Neighbours east = (dx, dy, dz) -> !(dx == 1 && dy == 0 && dz == 0);
        assertFalse(NodeSelector.exposed(15, 5, east));
        assertFalse(NodeSelector.exposed(-1, 5, east), "x = -1 is local 15");
        // unknown neighbours never count as open
        assertFalse(NodeSelector.exposed(5, 5, (dx, dy, dz) -> null));
    }

    @Test
    void heightRangeIsRespected() {
        NodeDef low = new NodeDef("low", "rustwood", Profession.MINING, 1, 1, java.util.Set.of(org.bukkit.Material.STONE),
                org.bukkit.Material.COPPER_ORE, NodeDef.Depleted.REAL, null, 1.0, false, -64, 0, 60, 3, 30,
                Fixtures.node("x", 1).yields(), true);
        assertSame(low, NodeSelector.select(List.of(low), SALT, 1, -5, 1, CLOSED));
        assertNull(NodeSelector.select(List.of(low), SALT, 1, 5, 1, CLOSED));
    }

    @Test
    void depletionKeysRoundTrip() {
        UUID w = UUID.randomUUID();
        int[][] cases = {{0, 0, 0}, {-1, -64, -1}, {29_999_999, 319, -29_999_999}, {-30_000_000, -2048, 30_000_000}, {123, 2047, -456}};
        for (int[] c : cases) {
            Depletion.Key k = Depletion.Key.of(w, c[0], c[1], c[2]);
            assertEquals(c[0], k.x());
            assertEquals(c[1], k.y());
            assertEquals(c[2], k.z());
        }
        assertFalse(Depletion.Key.of(w, 1, 2, 3).equals(Depletion.Key.of(w, 3, 2, 1)));
    }

    @Test
    void depletionExpiresLazily() {
        Depletion dep = new Depletion();
        UUID w = UUID.randomUUID();
        Depletion.Key k = Depletion.Key.of(w, 1, 2, 3);
        dep.deplete(7L, k, new Depletion.Entry("n", 1000, null));
        assertTrue(dep.get(7L, k, 999) != null);
        assertNull(dep.get(8L, k, 999), "other characters are not affected");
        assertNull(dep.get(7L, k, 1000));
        assertEquals(0, dep.size());
    }

    @Test
    void indexPacksLocalPositions() {
        for (int y : new int[]{-64, 0, 70, 319}) {
            for (int x : new int[]{0, 7, 15, 16, -1, -17}) {
                int packed = NodeIndex.pack(x, y, 9);
                assertEquals(x & 15, NodeIndex.unpackLocalX(packed));
                assertEquals(9, NodeIndex.unpackLocalZ(packed));
                assertEquals(y, NodeIndex.unpackY(packed));
            }
        }
    }

    @Test
    void masteryCountsOnlyReachedMilestones() {
        Mastery at = Fixtures.mastery(Profession.MINING, 30, PerkEffect.GATHER_SPEED, 0.15);
        assertEquals(0.15, at.get(PerkEffect.GATHER_SPEED), 1e-9);
        Mastery below = Fixtures.mastery(Profession.MINING, 20, PerkEffect.GATHER_SPEED, 0.15);
        assertEquals(0, below.get(PerkEffect.GATHER_SPEED), 1e-9);
        assertEquals(0.1, at.get(PerkEffect.GATHER_SPEED, 0.1), 1e-9);
    }
}
