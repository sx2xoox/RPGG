package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Small set dressing shared by every region (docs/WORLD.md §2.5 detail scale 3): benches, lamp posts and stone
 * lanterns, barrels and crates, hay and firewood, carts, wells, signposts, scarecrows, fences with airing blankets,
 * crops. Every prop is a few lines of plan cells at an absolute position; variation comes from the salt.
 */
public final class Props {
    private Props() {
    }

    /** Standing banner rotation (0..15) whose front looks along (dx, dz). */
    public static int bannerRotation(double dx, double dz) {
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));   // Minecraft yaw: 0 south, 90 west
        return Math.floorMod((int) Math.round(yaw / 22.5), 16);
    }

    /** Wall/standing sign or player yaw toward (dx, dz). */
    public static float yaw(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /**
     * A bench of {@code len} stairs starting at (x, y, z) running along {@code along}; sitters face {@code faceDir}.
     * Trapdoor arms at both ends.
     */
    public static void bench(BlockPlan plan, int x, int y, int z, Dir faceDir, Dir along, int len, String wood) {
        Dir stairFacing = faceDir.opposite();
        for (int i = 0; i < len; i++) {
            plan.set(x + along.dx * i, y, z + along.dz * i,
                    BlockSpec.of(wood + "_STAIRS", "facing=" + stairFacing.id() + ",half=bottom,shape=straight"));
        }
        int ex = x + along.dx * len, ez = z + along.dz * len;
        plan.set(x - along.dx, y, z - along.dz, BlockSpec.of(wood + "_TRAPDOOR",
                "facing=" + along.opposite().id() + ",half=bottom,open=true"));
        plan.set(ex, y, ez, BlockSpec.of(wood + "_TRAPDOOR", "facing=" + along.id() + ",half=bottom,open=true"));
    }

    /** Knee-high stone lantern: a wall post with a lantern, sometimes a slab plinth (light 15 at y + 1). */
    public static void stoneLantern(BlockPlan plan, int x, int y, int z, long salt) {
        String[] posts = {"MOSSY_COBBLESTONE_WALL", "MOSSY_STONE_BRICK_WALL", "COBBLESTONE_WALL"};
        plan.set(x, y, z, BlockSpec.of(posts[(int) (Rand.u(salt, x, z) * posts.length)]));
        plan.set(x, y + 1, z, BlockSpec.of("LANTERN", "hanging=false"));
    }

    /** Timber lamp post: log foot, fence shaft, a bracket arm toward {@code arm} with a hanging lantern (top y + 4). */
    public static void lampPost(BlockPlan plan, int x, int y, int z, Dir arm, String wood) {
        plan.set(x, y, z, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=y"));
        plan.set(x, y + 1, z, BlockSpec.of(wood + "_FENCE"));
        plan.set(x, y + 2, z, BlockSpec.of(wood + "_FENCE"));
        plan.set(x, y + 3, z, BlockSpec.of(wood + "_FENCE"));
        plan.set(x, y + 4, z, BlockSpec.of(wood + "_SLAB", "type=bottom"));
        plan.set(x + arm.dx, y + 3, z + arm.dz, BlockSpec.of(wood + "_FENCE"));
        plan.set(x + arm.dx, y + 2, z + arm.dz, BlockSpec.of("LANTERN", "hanging=true"));
    }

    /** Wall lantern: a fence bracket out of a wall at (x, y, z) toward {@code out}, lantern hanging below it. */
    public static void wallLantern(BlockPlan plan, int x, int y, int z, Dir out, String wood) {
        wallLantern(plan, x, y, z, out, wood, "LANTERN");
    }

    /** {@link #wallLantern} with another hanging light ({@code COPPER_LANTERN} variants, {@code SOUL_LANTERN}). */
    public static void wallLantern(BlockPlan plan, int x, int y, int z, Dir out, String wood, String lantern) {
        plan.set(x + out.dx, y, z + out.dz, BlockSpec.of(wood + "_FENCE"));
        plan.set(x + out.dx, y - 1, z + out.dz, BlockSpec.of(lantern, "hanging=true"));
    }

    public static void barrel(BlockPlan plan, int x, int y, int z, boolean upright, Dir side) {
        plan.set(x, y, z, BlockSpec.of("BARREL", "facing=" + (upright ? "up" : side.id()) + ",open=false"));
    }

    /** A small stack of barrels and crates (2–4 blocks), one maybe on top. */
    public static void stack(BlockPlan plan, int x, int y, int z, Dir along, long salt) {
        int n = 2 + (int) (Rand.u(salt, x, z) * 2.5);
        for (int i = 0; i < n; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            double r = Rand.u(salt + 1, bx, bz);
            if (r < 0.5) barrel(plan, bx, y, bz, r < 0.3, along.cw(1));
            else if (r < 0.8) plan.set(bx, y, bz, BlockSpec.of("SPRUCE_PLANKS"));   // crate body
            else plan.set(bx, y, bz, BlockSpec.of("COMPOSTER", "level=" + (int) (Rand.u(salt + 2, bx) * 8)));
            if (i == 0 && Rand.u(salt + 3, bx, bz) < 0.6) {
                plan.set(bx, y + 1, bz, Rand.u(salt + 4, bx, bz) < 0.5 ? BlockSpec.of("BARREL", "facing=up,open=false")
                        : BlockSpec.of("SPRUCE_TRAPDOOR", "facing=north,half=bottom,open=false"));
            }
        }
    }

    /** A hay pile: a mound of hay blocks with slab shoulders (bamboo mosaic matches the hay tone). */
    public static void hayPile(BlockPlan plan, int x, int y, int z, int size, long salt) {
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                double d = Math.hypot(dx, dz) / (size + 0.5) + 0.25 * Rand.u(salt, x + dx, z + dz);
                if (d > 1.05) continue;
                int h = d < 0.45 ? 2 : 1;
                for (int i = 0; i < h; i++) plan.set(x + dx, y + i, z + dz, BlockSpec.of("HAY_BLOCK", "axis=" + (((dx + dz) & 1) == 0 ? "x" : "z")));
                if (d > 0.75) {
                    plan.set(x + dx, y, z + dz, BlockSpec.of("BAMBOO_MOSAIC_SLAB", "type=bottom"));
                } else if (h == 1 || Rand.u(salt + 1, x + dx, z + dz) < 0.5) {
                    plan.set(x + dx, y + h, z + dz, BlockSpec.of("BAMBOO_MOSAIC_SLAB", "type=bottom"));
                }
            }
        }
    }

    /** Firewood stack along {@code along}: stripped and bark logs on their sides under a slab lid. */
    public static void firewood(BlockPlan plan, int x, int y, int z, Dir along, int len, long salt) {
        String axis = along.dx != 0 ? "z" : "x";
        for (int i = 0; i < len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            for (int h = 0; h < 2; h++) {
                plan.set(bx, y + h, bz, BlockSpec.of(Rand.u(salt, bx, y + h, bz) < 0.4 ? "STRIPPED_OAK_LOG" : "OAK_LOG", "axis=" + axis));
            }
            plan.set(bx, y + 2, bz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        }
    }

    /** A hand cart: two wheel trapdoors, a bed of slabs, shafts of fence. */
    public static void cart(BlockPlan plan, int x, int y, int z, Dir along, boolean hay) {
        Dir side = along.cw(1);
        for (int i = 0; i < 2; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            plan.set(bx, y, bz, BlockSpec.of("SPRUCE_SLAB", "type=top"));
            plan.set(bx + side.dx, y, bz + side.dz, BlockSpec.of("SPRUCE_SLAB", "type=top"));
            if (hay) plan.set(bx, y + 1, bz, BlockSpec.of("HAY_BLOCK", "axis=y"));
        }
        plan.set(x - side.dx, y, z - side.dz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + side.opposite().id() + ",half=bottom,open=true"));
        plan.set(x + side.dx * 2, y, z + side.dz * 2, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + side.id() + ",half=bottom,open=true"));
        plan.set(x + along.dx * 2, y, z + along.dz * 2, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x + along.dx * 2 + side.dx, y, z + along.dz * 2 + side.dz, BlockSpec.of("SPRUCE_FENCE"));
    }

    /**
     * A scarecrow at (x, y, z): post, hay body, outstretched fence arms along {@code arms}, carved pumpkin head facing
     * {@code face}, a trapdoor hat brim with a carpet crown. Height 4.
     */
    public static void scarecrow(BlockPlan plan, int x, int y, int z, Dir face, Dir arms, long salt) {
        plan.set(x, y, z, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x, y + 1, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
        plan.set(x, y + 2, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
        plan.set(x + arms.dx, y + 2, z + arms.dz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x - arms.dx, y + 2, z - arms.dz, BlockSpec.of("SPRUCE_FENCE"));
        if (Rand.u(salt, x, z) < 0.6) plan.set(x + arms.dx * 2, y + 2, z + arms.dz * 2, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x, y + 3, z, BlockSpec.of("CARVED_PUMPKIN", "facing=" + face.id()));
        String[] hats = {"SPRUCE_TRAPDOOR", "DARK_OAK_TRAPDOOR", "OAK_TRAPDOOR"};
        plan.set(x, y + 4, z, BlockSpec.of(hats[(int) (Rand.u(salt + 1, x, z) * hats.length)], "facing=" + face.id() + ",half=bottom,open=false"));
        String[] cloth = {"RED", "YELLOW", "LIGHT_BLUE", "BROWN", "WHITE"};
        // a scarf ribbon on one arm
        plan.set(x - arms.dx, y + 1, z - arms.dz, BlockSpec.of(cloth[(int) (Rand.u(salt + 2, x, z) * cloth.length)] + "_WALL_BANNER",
                "facing=" + face.id()));
    }

    /** A fence run from (x, z) along {@code along}, {@code len} long, optionally draped with airing blankets. */
    public static void fence(BlockPlan plan, int x, int y, int z, Dir along, int len, String wood, String[] blankets, long salt) {
        for (int i = 0; i < len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            plan.set(bx, y, bz, BlockSpec.of(wood + "_FENCE"));
            if (blankets != null && i > 0 && i < len - 1 && Rand.u(salt, bx, bz) < 0.6) {
                plan.set(bx, y + 1, bz, BlockSpec.of(blankets[(int) (Rand.u(salt + 1, bx, bz) * blankets.length)] + "_CARPET"));
            }
        }
    }

    /** A crop row cell: moist farmland with a ripe crop (random ticks are off, so it stays as built). */
    public static void crop(BlockPlan plan, int x, int y, int z, String crop) {
        plan.set(x, y, z, BlockSpec.of("FARMLAND", "moisture=7"));
        int age = crop.equals("BEETROOTS") ? 3 : 7;
        plan.set(x, y + 1, z, BlockSpec.of(crop, "age=" + age));
    }

    /** A flower box under a window: a trapdoor front with potted flowers... simplified to flowering azalea / bush. */
    public static void flowerBox(BlockPlan plan, int x, int y, int z, Dir out, long salt) {
        String[] fl = {"FLOWERING_AZALEA", "AZALEA", "POTTED_RED_TULIP", "POTTED_CORNFLOWER"};
        plan.set(x + out.dx, y, z + out.dz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + out.id() + ",half=top,open=false"));
        plan.set(x + out.dx, y + 1, z + out.dz, BlockSpec.of(fl[(int) (Rand.u(salt, x, y, z) * 2)]));
    }
}
