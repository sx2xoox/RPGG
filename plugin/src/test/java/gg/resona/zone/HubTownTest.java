package gg.resona.zone;

import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.HubPlanner;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lumen Harbor town layout (HubPlanner + HubHouses): the townhouse rows must not wall off NPC spots, doors or the
 * streets (docs/WORLD.md §3.1, hub critique).
 */
class HubTownTest {

    private static final int BASE = 66;
    private static final BlockPlan PLAN = HubPlanner.plan(0, BASE, 0, -64, 320);

    private static boolean solid(int x, int y, int z) {
        BlockSpec b = PLAN.get(x, y, z);
        return b != null && !b.isAir() && b.isFullSolid();
    }

    private static boolean open(double x, double y, double z) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        return !solid(bx, by, bz) && !solid(bx, by + 1, bz);
    }

    @Test
    void npcStandSpotsStayOpen() {
        Map<String, BlockPlan.Anchor> a = PLAN.anchors();
        // anchors plus the offsets content/npcs/lumen_harbor.yml uses (offset is applied in x, z)
        Object[][] spots = {{"plaza", 5, 2}, {"gate_north", 4, 3}, {"gate_west", 5, 4}, {"harbor", 9, 0}, {"lighthouse", -4, 2}};
        List<String> bad = new ArrayList<>();
        for (BlockPlan.Anchor an : a.values()) {
            if (an.name().equals("limbo")) continue;
            if (!open(an.x(), an.y(), an.z())) bad.add(an.name());
        }
        for (Object[] s : spots) {
            BlockPlan.Anchor an = a.get((String) s[0]);
            double x = an.x() + (int) s[1], z = an.z() + (int) s[2];
            if (!open(x, an.y(), z)) bad.add(s[0] + "+" + s[1] + "," + s[2]);
        }
        assertTrue(bad.isEmpty(), "blocked NPC spots: " + bad);
    }

    @Test
    void everyDoorOpensOntoFreeGround() {
        List<String> bad = new ArrayList<>();
        int doors = 0;
        for (Map.Entry<Long, BlockSpec> e : PLAN.cells().entrySet()) {
            BlockSpec b = e.getValue();
            if (!b.material().endsWith("_DOOR") || !"lower".equals(b.prop("half"))) continue;
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (y > BASE + 40) continue; // limbo room
            doors++;
            // a door's facing points into the building; the street side is the opposite cell
            int dx = 0, dz = 0;
            switch (b.prop("facing")) {
                case "north" -> dz = 1;
                case "south" -> dz = -1;
                case "east" -> dx = -1;
                case "west" -> dx = 1;
                default -> { }
            }
            if (solid(x + dx, y, z + dz) || solid(x + dx, y + 1, z + dz)) bad.add(x + "," + y + "," + z);
        }
        assertTrue(doors >= 18, "townhouse doors present: " + doors);
        assertTrue(bad.isEmpty(), "doors facing a wall: " + bad);
    }

    @Test
    void streetsStayClear() {
        List<String> bad = new ArrayList<>();
        // north street between the plaza ring and the gate, west road to the gate, the quay walk round the basin
        for (int z = -54; z <= -16; z++) {
            for (int x = -2; x <= 2; x++) for (int y = 1; y <= 3; y++) if (solid(x, BASE + y, z)) bad.add(x + "," + y + "," + z);
        }
        for (int x = -54; x <= -16; x++) {
            for (int z = -1; z <= 1; z++) for (int y = 1; y <= 3; y++) if (solid(x, BASE + y, z)) bad.add(x + "," + y + "," + z);
        }
        for (int z = 31; z <= 48; z++) {
            for (int x : new int[]{-26, -25, 25, 26}) {
                for (int y = 1; y <= 2; y++) if (solid(x, BASE + y, z)) bad.add(x + "," + y + "," + z);
            }
        }
        assertTrue(bad.isEmpty(), "solid blocks in the streets: " + bad);
    }

    @Test
    void townhousesLineTheNorthStreetAndTheHarbour() {
        // plastered walls stand on both sides of the north street and on both harbour fronts
        int[][] probes = {{-6, -50}, {6, -30}, {-27, 33}, {27, 46}};
        for (int[] p : probes) {
            boolean wall = false;
            for (int d = 0; d <= 1 && !wall; d++) {
                for (int y = 2; y <= 6; y++) {
                    int x = p[0] + (p[0] < 0 ? -d : d);
                    if (solid(x, BASE + y, p[1])) wall = true;
                }
            }
            assertTrue(wall, "house front at " + p[0] + "," + p[1]);
        }
    }
}
