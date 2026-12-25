package gg.resona.dungeon;

import gg.resona.dungeon.build.BuildPlan;
import gg.resona.dungeon.build.RiftBuilder;
import gg.resona.dungeon.build.RoomFeatures;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.content.ThemeStyle;
import gg.resona.dungeon.layout.LayoutGenerator;
import gg.resona.dungeon.layout.LayoutSpec;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.dungeon.layout.RoomType;
import gg.resona.dungeon.layout.Side;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiftBuilderTest {

    @Test
    void everyThemeBuildsPlayableRooms() {
        for (ThemeDef t : BundledRiftContent.get().themes.values()) {
            for (long seed = 1; seed <= 6; seed++) {
                RiftLayout layout = LayoutGenerator.generate(seed, LayoutSpec.standard());
                BuildPlan plan = new BuildPlan();
                List<RoomFeatures> features = RiftBuilder.build(layout, t.style(), plan);
                String ctx = t.id() + " seed " + seed;
                for (RiftLayout.Room r : layout.rooms()) checkRoom(ctx, r, features.get(r.index()), plan);
                plan.seal();
                assertEquals(layout.rooms().size(), features.size(), ctx);
                assertTrue(plan.size() > 10_000, ctx + " suspiciously small build " + plan.size());
                int[] b = layout.bounds();
                for (int i = 0; i < plan.size(); i++) {
                    long k = plan.key(i);
                    int x = BuildPlan.x(k), z = BuildPlan.z(k), y = BuildPlan.y(k);
                    assertTrue(x >= b[0] - 1 && x <= b[2] + 1 && z >= b[1] - 1 && z <= b[3] + 1, ctx + " block outside bounds");
                    assertTrue(y >= -1 && y <= 40, ctx + " block height " + y);
                }
                for (String block : plan.palette()) {
                    Material m = Material.matchMaterial(ThemeStyle.baseName(block));
                    assertTrue(m != null && !m.isLegacy(), ctx + " palette " + block);
                }
            }
        }
    }

    private static void checkRoom(String ctx, RiftLayout.Room r, RoomFeatures f, BuildPlan plan) {
        String c = ctx + " room " + r.index() + " " + r.type();
        assertNotNull(f.center, c);
        assertEquals(r.doors().size(), f.doorCells.size(), c + " door cells per door");
        for (Map.Entry<Side, List<int[]>> e : f.doorCells.entrySet()) {
            assertEquals(12, e.getValue().size(), c + " 3x4 opening");
            for (int[] cell : e.getValue()) assertEquals(null, plan.get(cell[0], cell[1], cell[2]), c + " door opening is air");
        }
        if (r.type().combat && r.type() != RoomType.BOSS) {
            assertTrue(f.spawns.size() >= 4, c + " spawn points");
            for (int[] s : f.spawns) {
                assertTrue(r.containsInterior(s[0] + 0.5, s[2] + 0.5), c + " spawn inside");
                assertEquals(null, plan.get(s[0], s[1], s[2]), c + " spawn cell is free");
                assertEquals(null, plan.get(s[0], s[1] + 1, s[2]), c + " spawn headroom");
            }
        }
        for (int dx = -r.halfX(); dx <= r.halfX(); dx++) {          // nobody falls out of a room
            for (int dz = -r.halfZ(); dz <= r.halfZ(); dz++) {
                assertNotNull(plan.get(r.cx() + dx, 0, r.cz() + dz), c + " floor at " + dx + "," + dz);
                double d = Math.hypot(dx, dz);
                if (r.type() != RoomType.BOSS || d < 6 || d > 13.5) continue;
                for (int y = 1; y <= 6; y++) {                       // the ring the guardian walks is free
                    assertEquals(null, plan.get(r.cx() + dx, y, r.cz() + dz), c + " guardian ring at " + dx + "," + y + "," + dz);
                }
            }
        }
        switch (r.type()) {
            case START -> {
                assertTrue(f.respawns.size() >= 4, c);
                assertNotNull(f.exit, c + " exit stone");
                assertNotNull(plan.get(f.exit[0], f.exit[1], f.exit[2]), c + " exit stone placed");
            }
            case BOSS -> {
                assertNotNull(f.guardian, c);
                assertTrue(f.spawns.size() >= 4, c + " add spawns");
            }
            case TREASURE -> {
                assertNotNull(f.chest, c);
                assertNotNull(plan.get(f.chest[0], f.chest[1], f.chest[2]), c + " treasure chest placed");
            }
            case PUZZLE -> {
                assertEquals(4, f.levers.size(), c);
                int[] order = f.leverOrder.clone();
                Arrays.sort(order);
                assertTrue(Arrays.equals(new int[]{0, 1, 2, 3}, order), c + " lever order is a permutation");
                assertNotNull(f.chest, c);
                for (int[] l : f.levers) {
                    String block = plan.get(l[0], l[1], l[2]);
                    assertNotNull(block, c);
                    assertTrue(block.startsWith("lever"), c + " lever placed: " + block);
                }
            }
            default -> {
            }
        }
    }

    @Test
    void sameSeedSameBlocks() {
        ThemeDef t = BundledRiftContent.get().themes.values().iterator().next();
        RiftLayout layout = LayoutGenerator.generate(99, LayoutSpec.standard());
        BuildPlan a = new BuildPlan(), b = new BuildPlan();
        RiftBuilder.build(layout, t.style(), a);
        RiftBuilder.build(layout, t.style(), b);
        a.seal();
        b.seal();
        assertEquals(a.size(), b.size());
        assertTrue(Arrays.equals(a.positions(), b.positions()));
        for (int i = 0; i < a.size(); i++) assertEquals(a.palette().get(a.paletteId(i)), b.palette().get(b.paletteId(i)));
    }

    @Test
    void packedKeysRoundTrip() {
        for (int[] p : new int[][]{{0, 0, 0}, {-450, 3, 451}, {8_000_000, 255, -8_000_000}, {-1, -1, -1}}) {
            long k = BuildPlan.pack(p[0], p[1], p[2]);
            assertEquals(p[0], BuildPlan.x(k));
            assertEquals(p[1], BuildPlan.y(k));
            assertEquals(p[2], BuildPlan.z(k));
        }
    }
}
