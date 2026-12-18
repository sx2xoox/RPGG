package gg.resona.zone;

import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Canvas;
import gg.resona.zone.worldgen.Dir;
import gg.resona.zone.worldgen.HubPlanner;
import gg.resona.zone.worldgen.ShrinePlanner;
import gg.resona.zone.worldgen.States;
import gg.resona.zone.model.ShrinePalette;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuildPlanTest {

    private static final Set<String> DIRS = Set.of("north", "east", "south", "west", "up", "down");

    @Test
    void blockKeysRoundTripIncludingNegatives() {
        int[][] pts = {{0, 0, 0}, {-1, -64, -1}, {29_999_999, 319, -29_999_999}, {-33_554_432, -2048, 33_554_431}, {16, 2047, -17}};
        for (int[] p : pts) {
            long k = BlockPlan.key(p[0], p[1], p[2]);
            assertEquals(p[0], BlockPlan.keyX(k));
            assertEquals(p[1], BlockPlan.keyY(k));
            assertEquals(p[2], BlockPlan.keyZ(k));
        }
    }

    @Test
    void canvasRotatesPositionsAndStates() {
        BlockPlan plan = new BlockPlan();
        Canvas root = new Canvas(plan, 100, 64, 200);
        Canvas east = root.facing(0, 0, 0, Dir.EAST);
        // Local "north" (front, -z) of an east-facing template points to +x.
        east.set(0, 0, -1, States.stairs("STONE_BRICK_STAIRS", Dir.NORTH));
        east.set(1, 0, 0, BlockSpec.of("OAK_LOG", "axis=x"));
        east.set(0, 1, 0, BlockSpec.of("OAK_FENCE", "north=true,east=false,south=false,west=false"));
        assertEquals("east", plan.get(101, 64, 200).prop("facing"));
        assertEquals("z", plan.get(100, 64, 201).prop("axis"));
        assertEquals("true", plan.get(100, 65, 200).prop("east"));
        assertEquals("false", plan.get(100, 65, 200).prop("north"));
        Canvas south = root.facing(0, 0, 0, Dir.SOUTH);
        south.set(0, 0, -3, BlockSpec.of("WHITE_BANNER", "rotation=0"));
        assertEquals("8", plan.get(100, 64, 203).prop("rotation"));
    }

    @Test
    void connectJoinsFencesWallsAndPanes() {
        BlockPlan plan = new BlockPlan();
        for (int x = 0; x < 3; x++) plan.set(x, 0, 0, BlockSpec.of("OAK_FENCE"));
        plan.set(3, 0, 0, BlockSpec.of("OAK_FENCE_GATE", "facing=north"));
        plan.set(0, 0, 1, BlockSpec.of("STONE_BRICKS"));
        for (int x = 0; x < 3; x++) plan.set(x, 0, 5, BlockSpec.of("COBBLESTONE_WALL"));
        plan.set(1, 0, 8, BlockSpec.of("GLASS_PANE"));
        plan.set(1, 0, 9, BlockSpec.of("GLASS_PANE"));
        plan.connect();
        BlockSpec end = plan.get(0, 0, 0);
        assertEquals("true", end.prop("east"));
        assertEquals("false", end.prop("west"));
        assertEquals("true", end.prop("south"), "fences attach to full solid blocks");
        assertEquals("true", plan.get(2, 0, 0).prop("east"), "a north-facing gate spans east-west");
        BlockSpec mid = plan.get(1, 0, 5);
        assertEquals("low", mid.prop("east"));
        assertEquals("low", mid.prop("west"));
        assertEquals("false", mid.prop("up"), "straight wall runs have no post");
        assertEquals("true", plan.get(0, 0, 5).prop("up"), "wall ends keep their post");
        assertEquals("true", plan.get(1, 0, 8).prop("south"));
        assertEquals("false", plan.get(1, 0, 8).prop("east"));
    }

    @Test
    void axisOnlyOnAxialMaterials() {
        assertEquals("axis=x", States.along("SPRUCE_LOG", 'x').state());
        assertEquals("", States.along("STONE_BRICKS", 'x').state());
        assertEquals("", States.along("SMOOTH_BASALT", 'z').state());
        assertEquals("", States.along("MUSHROOM_STEM", 'z').state());
        assertEquals("axis=y", States.upright("IRON_CHAIN").state());
        assertEquals("hanging=false", States.upright("SOUL_LANTERN").state());
        assertEquals("", States.upright("SEA_LANTERN").state());
    }

    @Test
    void shrinePlanUsesThePaletteAndIsSelfContained() {
        BlockPlan plan = ShrinePlanner.plan(16, 64, 16, ShrinePalette.DEFAULT);
        assertValid(plan, "shrine");
        assertEquals(BlockSpec.of("AMETHYST_BLOCK"), plan.get(16, 64 + ShrinePlanner.INTERACTIVE_DY[1], 16));
        int[] b = plan.bounds();
        assertTrue(b[0] >= 16 - 3 && b[2] <= 16 + 3 && b[1] >= 16 - 3 && b[3] <= 16 + 3, "7×7 footprint");
        for (int dy : ShrinePlanner.INTERACTIVE_DY) assertNotNull(plan.get(16, 64 + dy, 16), "interactive block at dy " + dy);
        // The name label floats in open air above the roof, not inside the keystone.
        int labelBlock = 64 + (int) Math.floor(ShrinePlanner.LABEL_DY);
        for (int y = labelBlock; y <= labelBlock + 1; y++) {
            BlockSpec above = plan.get(16, y, 16);
            assertTrue(above == null || above.isAir(), "label space clear at y " + y + ": " + above);
        }
        // the plate's bottom edge is 1.0 above the top face of the keystone (docs/modules/npc_presentation.md §5)
        BlockSpec gap = plan.get(16, labelBlock - 1, 16);
        assertTrue(gap == null || gap.isAir(), "one clear block between keystone and plate");
        BlockSpec under = plan.get(16, labelBlock - 2, 16);
        assertTrue(under != null && !under.isAir(), "label sits one block above the keystone");
    }

    @Test
    void shrinePalettesFromEveryBundledZoneAreValid() {
        for (var z : BundledZoneContent.get().zones.values()) {
            assertValid(ShrinePlanner.plan(0, 70, 0, z.palette()), "shrine of " + z.id());
        }
    }

    @Test
    void hubPlanIsValidAndPublishesEveryAnchor() {
        BlockPlan plan = HubPlanner.plan(0, -60, 0, -64, 320);
        assertValid(plan, "hub");
        Map<String, BlockPlan.Anchor> a = plan.anchors();
        for (String name : List.of("spawn", "limbo", "plaza", "tutorial_start", "guide", "bank", "blacksmith", "market",
                "vendor_weapons", "vendor_armor", "vendor_potions", "vendor_general", "vendor_provisions",
                "guild_hall", "guild_hall_door", "quest_board", "training_dummy_1", "training_dummy_2", "training_dummy_3",
                "training_dummy_4", "trainer", "rift_gate", "fishing", "harbor", "lighthouse", "gate_north", "gate_east",
                "gate_west")) {
            assertTrue(a.containsKey(name), "anchor " + name + " in " + a.keySet());
        }
        int limbo = HubPlanner.limboY(-60, -64, 320);
        assertEquals(limbo + 1, a.get("limbo").y(), 1e-9);
        assertTrue(limbo + 12 < 320, "limbo room fits under the build limit");
        int[] b = plan.bounds();
        int r = HubPlanner.RADIUS;
        assertTrue(b[0] >= -r - 1 && b[2] <= r + 1 && b[1] >= -r - 1 && b[3] <= r + 1, "hub stays inside its circle");
        for (BlockPlan.Anchor an : a.values()) {
            if (an.name().equals("limbo")) continue;
            assertTrue(Math.hypot(an.x(), an.z()) < r, an.name() + " inside the hub");
            BlockSpec feet = plan.get((int) Math.floor(an.x()), (int) Math.floor(an.y()), (int) Math.floor(an.z()));
            assertTrue(feet == null || feet.isAir() || !feet.isFullSolid(), an.name() + " is not inside a solid block: " + feet);
        }
        // The hub waystone site is left clear for the shrine.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockSpec s = plan.get(HubPlanner.WAYSTONE_X + dx, -60 + 2, HubPlanner.WAYSTONE_Z + dz);
                assertTrue(s == null || s.isAir(), "shrine site clear at " + dx + "," + dz + ": " + s);
            }
        }
    }

    @Test
    void hubPlanIsDeterministic() {
        assertEquals(HubPlanner.plan(0, 70, 0, -64, 320).cells(), HubPlanner.plan(0, 70, 0, -64, 320).cells());
        BlockPlan moved = HubPlanner.plan(1000, 70, -500, -64, 320);
        assertEquals(HubPlanner.plan(0, 70, 0, -64, 320).cells().size(), moved.cells().size());
    }

    /** Every material is a real block and the hand-written states use plausible properties for their family. */
    static void assertValid(BlockPlan plan, String what) {
        List<String> bad = new ArrayList<>();
        List<BlockSpec> specs = new ArrayList<>(plan.cells().values());
        for (BlockPlan.TerrainOp t : plan.terrain()) {
            specs.add(t.surface());
            specs.add(t.subsurface());
            specs.add(t.filler());
        }
        for (BlockSpec s : specs) {
            if (s == null) continue;
            Material m = Material.matchMaterial(s.material());
            if (m == null || m.isLegacy()) {
                bad.add("unknown block " + s.material());
                continue;
            }
            Map<String, String> p = s.props();
            String n = s.material();
            if (p.containsKey("axis") && !States.axial(n)) bad.add("axis on " + n);
            if (p.containsKey("facing") && !DIRS.contains(p.get("facing"))) bad.add("facing " + p.get("facing") + " on " + n);
            if (p.containsKey("hanging") && !n.endsWith("LANTERN") && !n.contains("PROPAGULE")) bad.add("hanging on " + n);
            if (p.containsKey("type") && !n.endsWith("_SLAB") && !n.endsWith("CHEST")) bad.add("type on " + n);
            if (p.containsKey("half") && !n.endsWith("_STAIRS") && !n.endsWith("_TRAPDOOR") && !n.endsWith("_DOOR")
                    && !n.endsWith("PLANT") && !n.equals("TALL_GRASS") && !n.equals("LARGE_FERN") && !n.equals("ROSE_BUSH")
                    && !n.equals("LILAC") && !n.equals("PEONY") && !n.equals("SUNFLOWER") && !n.equals("TALL_SEAGRASS")
                    && !n.equals("PITCHER_PLANT")) {
                bad.add("half on " + n);
            }
            if (n.endsWith("_STAIRS") && !(p.containsKey("facing") && p.containsKey("half"))) bad.add("stairs without facing/half");
            if (p.containsKey("waterlogged") && !Set.of("true", "false").contains(p.get("waterlogged"))) bad.add("waterlogged " + n);
        }
        assertEquals(List.of(), bad.stream().distinct().toList(), what);
    }
}
