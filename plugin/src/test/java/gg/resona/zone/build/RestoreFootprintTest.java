package gg.resona.zone.build;

import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.BuiltState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A rebuild puts back only the columns the previous build wrote, never the rest of its (possibly huge) box. */
class RestoreFootprintTest {

    @Test
    void restoreCoversOnlyTheWrittenColumns() {
        // a sparse ring-shaped site round a town: two far-apart groups of cells, a terrain op, nothing in the middle
        BlockPlan plan = new BlockPlan();
        plan.set(-90, 70, 5, BlockSpec.of("STONE"));
        plan.set(-90, 71, 5, BlockSpec.of("STONE"));
        plan.set(88, 66, -40, BlockSpec.of("OAK_PLANKS"));
        plan.terrain(BlockPlan.TerrainOp.rect(30, 70, 32, 71, 64, 4, BlockSpec.of("GRASS_BLOCK"), BlockSpec.of("DIRT"), 3,
                BlockSpec.of("DIRT"), 6));
        int[] b = plan.bounds();
        BuiltState.Structure rec = new BuiltState.Structure();
        rec.bbox = b;
        rec.footprint = StructureService.footprint(plan, b, null);
        BlockPlan.ColumnFilter f = StructureService.restoreColumns(rec);
        assertTrue(f.has(-90, 5));
        assertTrue(f.has(88, -40));
        assertTrue(f.has(31, 70) && f.has(32, 71));
        assertFalse(f.has(0, 0), "the town in the middle of the box is not restored");
        assertFalse(f.has(-89, 5));

        // the next version moves a cell: its footprint keeps the old column too (an interrupted restore can resume)
        BlockPlan next = new BlockPlan();
        next.set(-80, 70, 5, BlockSpec.of("STONE"));
        next.restore(new BlockPlan.RestoreOp(b[0], b[1], b[2], b[3], 60, 80, (x, y, z) -> BlockSpec.AIR, f));
        int[] nb = next.bounds();
        BuiltState.Structure rec2 = new BuiltState.Structure();
        rec2.bbox = nb;
        rec2.footprint = StructureService.footprint(next, nb, rec);
        BlockPlan.ColumnFilter f2 = StructureService.restoreColumns(rec2);
        assertTrue(f2.has(-80, 5) && f2.has(-90, 5) && f2.has(88, -40));
        assertFalse(f2.has(0, 0));
    }

    @Test
    void legacyRecordsNeverRestoreTheHubTown() {
        BuiltState.Structure rec = new BuiltState.Structure();
        rec.bbox = new int[]{-180, -180, 180, 100};
        BlockPlan.ColumnFilter f = StructureService.restoreColumns(rec);
        assertFalse(f.has(0, 0));
        assertFalse(f.has(40, 40));
        assertTrue(f.has(-120, 90));
    }
}
