package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * Ground cover for the chunks the chunk generator keeps free of vanilla decoration (towns, arenas, statues, overlooks:
 * every chunk whose centre lies within site radius + 10, see ResonaChunkGenerator#shouldGenerateDecorations). Without
 * it those chunks are bare lawn with a hard square edge against the decorated meadow around them. Painting is limited
 * to exactly those chunks, so it never lands on a vanilla tree or flower outside them.
 *
 * <p>Cover is grown in patches (value noise), never as independent coin flips: dense grass swathes, tall-grass clumps
 * at their hearts, flower drifts of one or two species, and bare trodden lawn near paths and doors.
 */
public final class Cover {
    private Cover() {
    }

    /** A meadow mix: grass density, tall grass share, and flower drifts (each drift picks one species). */
    public record Style(double grass, double tall, double flowers, String[] drifts, String[] singles) {
    }

    /** Whispering Fields: green meadow, cornflower / oxeye / dandelion drifts, wildflower and petal carpets. */
    public static final Style FIELDS = new Style(0.58, 0.22, 0.10,
            new String[]{"CORNFLOWER", "OXEYE_DAISY", "DANDELION", "WILDFLOWERS", "AZURE_BLUET", "POPPY", "PINK_PETALS"},
            new String[]{"POPPY", "DANDELION", "CORNFLOWER", "AZURE_BLUET"});

    /** Statue knoll: tall grass swaying round the plinth, almost no flowers (docs/WORLD.md §3.2 ram statue). */
    public static final Style KNOLL = new Style(0.70, 0.55, 0.03,
            new String[]{"OXEYE_DAISY", "CORNFLOWER"}, new String[]{"OXEYE_DAISY"});

    /**
     * Rustwood forest floor (docs/WORLD.md §3.3): sparse olive grass under drifts of fallen poplar leaves, ferns and
     * red shrubs, a few mushrooms.
     */
    public static final Style RUST = new Style(0.36, 0.12, 0.22,
            new String[]{"LEAF_LITTER", "LEAF_LITTER", "LEAF_LITTER", "FERN", "RED_SHRUB", "BUSH"},
            new String[]{"RED_MUSHROOM", "BROWN_MUSHROOM", "FERN", "RED_SHRUB"});

    /** Whether the generator leaves this chunk without vanilla decoration (must match ResonaChunkGenerator). */
    public static boolean decorFree(WorldLayout layout, int chunkX, int chunkZ) {
        double cx = (chunkX << 4) + 8, cz = (chunkZ << 4) + 8;
        double hr = TerrainModel.HUB_RADIUS + 10;
        if (cx * cx + cz * cz < hr * hr) return true;
        for (WorldLayout.Site s : layout.sites) {
            switch (s.kind()) {
                case "town", "arena", "statue", "overlook" -> {
                    double dx = cx - s.x(), dz = cz - s.z(), r = s.radius() + 10;
                    if (dx * dx + dz * dz < r * r) return true;
                }
                default -> {
                }
            }
        }
        return false;
    }

    /** Decides whether a column may be covered (false = keep bare, e.g. a lane, a yard, a plinth). */
    @FunctionalInterface
    public interface Mask {
        boolean allow(int x, int z);
    }

    /**
     * Paints the decoration-free chunks within {@code radius} of (cx, cz). Columns with any plan cell from the top
     * block up two blocks are skipped, as are roads, water, rock and columns the mask refuses. Returns cells placed.
     */
    public static int paint(BlockPlan plan, Ground g, WorldLayout layout, double cx, double cz, double radius, Style st,
                            long salt, Mask mask) {
        int n = 0;
        int x0 = (int) Math.floor(cx - radius), x1 = (int) Math.ceil(cx + radius);
        int z0 = (int) Math.floor(cz - radius), z1 = (int) Math.ceil(cz + radius);
        for (int chX = Math.floorDiv(x0, 16); chX <= Math.floorDiv(x1, 16); chX++) {
            for (int chZ = Math.floorDiv(z0, 16); chZ <= Math.floorDiv(z1, 16); chZ++) {
                if (!decorFree(layout, chX, chZ)) continue;
                for (int x = chX * 16; x < chX * 16 + 16; x++) {
                    for (int z = chZ * 16; z < chZ * 16 + 16; z++) {
                        double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                        if (dx * dx + dz * dz > radius * radius) continue;
                        if (mask != null && !mask.allow(x, z)) continue;
                        n += column(plan, g, x, z, st, salt);
                    }
                }
            }
        }
        return n;
    }

    /** Covers one column (same rules as {@link #paint}); returns cells placed. */
    public static int column(BlockPlan plan, Ground g, int x, int z, Style st, long salt) {
        Ground.Col c = g.col(x, z);
        if (c.wet() || c.water() != TerrainModel.NONE && c.water() >= c.top() || c.roadClass() > 0 && c.roadD() < c.roadHalf() + 1.2
                || c.rock() > 0.55 || c.river() && c.riverD() < c.riverHalf() + 1) return 0;
        int y = c.top();
        if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null || plan.get(x, y + 2, z) != null) return 0;
        // swathes: broad noise sets density, fine noise breaks it up
        double sw = Rand.patch(salt, x, z, 9.0) * 0.6 + Rand.patch(salt + 1, x, z, 3.5) * 0.4;
        double dens = st.grass() + 0.45 * sw;
        double r = Rand.u(salt + 2, x, y, z);
        // flower drifts: one species per drift cell
        double fl = Rand.patch(salt + 3, x, z, 6.0);
        if (fl > 1 - 2 * st.flowers() * 1.4 && r < 0.55) {
            int cell = (int) Math.floor(x / 11.0) * 31 + (int) Math.floor(z / 11.0);
            String sp = st.drifts()[(int) (Rand.u(salt + 4, cell) * st.drifts().length)];
            plan.set(x, y + 1, z, flower(sp, salt, x, z));
            return 1;
        }
        if (r < st.flowers() * 0.08) {
            plan.set(x, y + 1, z, BlockSpec.of(st.singles()[(int) (Rand.u(salt + 5, x, z) * st.singles().length)]));
            return 1;
        }
        if (r > dens) return 0;
        boolean tall = sw > 0.25 && Rand.u(salt + 6, x, z) < st.tall() * (0.6 + sw);
        if (tall) {
            plan.set(x, y + 1, z, BlockSpec.of("TALL_GRASS", "half=lower"));
            plan.set(x, y + 2, z, BlockSpec.of("TALL_GRASS", "half=upper"));
            return 2;
        }
        plan.set(x, y + 1, z, BlockSpec.of(Rand.u(salt + 7, x, z) < 0.07 ? "FERN" : "SHORT_GRASS"));
        return 1;
    }

    private static BlockSpec flower(String sp, long salt, int x, int z) {
        if (sp.equals("LEAF_LITTER")) {
            String[] f = {"north", "east", "south", "west"};
            int amount = 1 + (int) (Rand.u(salt + 8, x, z) * 4);
            return BlockSpec.of(sp, "facing=" + f[(int) (Rand.u(salt + 9, x, z) * 4)] + ",segment_amount=" + amount);
        }
        if (sp.equals("PINK_PETALS") || sp.equals("WILDFLOWERS")) {
            String[] f = {"north", "east", "south", "west"};
            int amount = 1 + (int) (Rand.u(salt + 8, x, z) * 4);
            return BlockSpec.of(sp, "facing=" + f[(int) (Rand.u(salt + 9, x, z) * 4)] + ",flower_amount=" + amount);
        }
        return BlockSpec.of(sp);
    }
}
