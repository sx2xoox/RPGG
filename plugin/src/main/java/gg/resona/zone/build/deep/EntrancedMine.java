package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Scaffold;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 홀린 광부의 갱도 (The Entranced Miner's Adit) (docs/WORLD.md §3.7): on the east terrace of the crater floor (Y −17)
 * a mine runs into the riser of the wall. The miners who worked it walked in one night after a light and did not come
 * back; the guild boarded it, then unboarded it. A dressed deepslate headwall with a timber portal and a carved moth
 * (the miners' "safe" mark) over it, rails out onto the terrace to an abandoned ore cart and spoil heap, inside timber
 * sets every three blocks with soul lanterns that grow sparse, then teal verdant froglights set into the walls where no
 * miner put them, and at the end a half-cleared rockfall glinting violet — the candidate dungeon entrance.
 */
public final class EntrancedMine implements SitePlanner {

    public static final String SITE = "entranced_mine";

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xAD17;
        int F = ctx.y != 0 ? ctx.y : g.top(ctx.cx(), ctx.cz());   // terrace top (−17)
        int zc = ctx.cz();
        // the portal: first column east of the site where the wall rises 4 above the terrace
        int px = ctx.cx();
        while (px < ctx.cx() + 40 && g.top(px, zc) < F + 4) px++;
        px -= 1;
        int depth = 18, half = 2, h = 5;

        // the tunnel: floor at F, walls and roof of rock left as is, carved out with timber sets every 3
        for (int i = 0; i <= depth; i++) {
            int x = px + i;
            for (int dz = -half - 1; dz <= half + 1; dz++) {
                int z = zc + dz;
                boolean wall = Math.abs(dz) == half + 1;
                for (int y = F - 1; y <= F + h + 1; y++) {
                    boolean roof = y == F + h + 1, floor = y <= F;
                    if (wall || roof || floor) {
                        BlockSpec cur = plan.get(x, y, z);
                        if (cur == null) plan.set(x, y, z, BlockSpec.of(floor ? (y == F ? (dz == 0 ? "GRAVEL" : DeepKit.rubble(salt, x, y, z))
                                : "COBBLED_DEEPSLATE") : rock(salt, x, y, z, i, depth)));
                    } else {
                        plan.set(x, y, z, BlockSpec.AIR);
                    }
                }
            }
            // timber set every 3: posts, cap beam, wedge stairs at the corners
            if (i % 3 == 0 && i < depth - 2) {
                String post = i > depth - 7 ? "STRIPPED_SPRUCE_LOG" : "DARK_OAK_LOG";
                for (int s = -1; s <= 1; s += 2) Scaffold.post(plan, x, zc + s * half, F + 1, F + h - 1, post);
                for (int dz = -half; dz <= half; dz++) plan.set(x, F + h, zc + dz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
                plan.set(x, F + h - 1, zc - half + 1, BlockSpec.of("DARK_OAK_STAIRS", "facing=north,half=top,shape=straight"));
                plan.set(x, F + h - 1, zc + half - 1, BlockSpec.of("DARK_OAK_STAIRS", "facing=south,half=top,shape=straight"));
                // soul lanterns: on every set near the mouth, then gone
                if (i <= 9) plan.set(x, F + h - 1, zc, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
            }
            // rails down the middle
            if (i < depth - 3) plan.set(x, F + 1, zc, BlockSpec.of("RAIL", "shape=east_west"));
        }
        // teal light in the walls past the last lantern (verdant froglights set flush, no miner put them there)
        for (int i = 11; i < depth - 1; i += 3) {
            int s = (i / 3) % 2 == 0 ? 1 : -1;
            plan.set(px + i, F + 2 + (i % 2), zc + s * (half + 1), BlockSpec.of("VERDANT_FROGLIGHT", "axis=y"));
        }
        // the rockfall at the end, half cleared, violet glints in it (the enemy's mark)
        for (int dz = -half; dz <= half; dz++) {
            for (int y = F + 1; y <= F + h; y++) {
                int x0 = px + depth - 2 + (int) Math.round(Rand.u(salt + 3, dz, y) * 2 - (y - F) * 0.3);
                for (int x = x0; x <= px + depth; x++) {
                    double u = Rand.u(salt + 4, x * 13 + y, dz);
                    plan.set(x, y, zc + dz, BlockSpec.of(u > 0.93 ? "AMETHYST_BLOCK" : u > 0.88 ? "CRYING_OBSIDIAN" : DeepKit.rubble(salt, x, y, zc + dz)));
                }
            }
        }
        plan.set(px + depth - 3, F + 1, zc + 1, BlockSpec.of("AMETHYST_CLUSTER", "facing=up,waterlogged=false"));
        plan.set(px + depth - 4, F + 1, zc - 1, BlockSpec.of("COBBLED_DEEPSLATE_SLAB", "type=bottom,waterlogged=false"));

        headwall(plan, g, px, zc, F, half, h, salt);
        terrace(plan, g, px, zc, F, salt);

        plan.anchor(new BlockPlan.Anchor("entrance", px + depth - 4.5, F + 1, zc + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("mouth", px - 3.5, F + 1, zc + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("view", px - 22.5, F + 2, zc + 12.5, TheClapper.yaw(22, -12), -6));
        return plan;
    }

    /** Tunnel rock: rough deepslate and tuff, wetter and darker deeper in. */
    private static String rock(long salt, int x, int y, int z, int i, int depth) {
        double p = Rand.patch(salt + 1, x, y, z, 1.8) - i / (double) depth * 0.4;
        return p > 0.45 ? "TUFF" : p > 0 ? "DEEPSLATE" : p > -0.45 ? "COBBLED_DEEPSLATE" : "SMOOTH_BASALT";
    }

    /**
     * The headwall: dressed deepslate round the portal, stepped back into the slope, a heavy timber portal frame with a
     * lintel and a carved moth above it, two boards nailed across and torn half away, a soul lamp on a bracket.
     */
    private void headwall(BlockPlan plan, Ground g, int px, int zc, int F, int half, int h, long salt) {
        int x = px - 1;
        for (int dz = -half - 4; dz <= half + 4; dz++) {
            int z = zc + dz;
            int topWall = F + h + 3 - Math.max(0, Math.abs(dz) - half - 1);
            for (int y = F; y <= topWall; y++) {
                boolean opening = Math.abs(dz) <= half && y >= F + 1 && y <= F + h - 1;
                if (opening) continue;
                plan.set(x, y, z, BlockSpec.of(DeepKit.masonry(salt, x, y, z, F + 1, topWall)));
                // back-fill behind the wall up to the slope so it reads as a retaining face
                for (int bx = x + 1; bx < px + 3; bx++) {
                    if (plan.get(bx, y, z) == null && g.top(bx, z) < y) plan.set(bx, y, z, BlockSpec.of(DeepKit.rubble(salt, bx, y, z)));
                }
            }
            plan.setIfAbsent(x, topWall + 1, z, Math.abs(dz) % 2 == 0 ? DeepKit.DEEP_TILE.slab(false) : BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
        }
        // timber portal in the opening's face
        for (int s = -1; s <= 1; s += 2) Scaffold.post(plan, x - 1, zc + s * (half + 1), F + 1, F + h, "DARK_OAK_LOG");
        for (int dz = -half - 2; dz <= half + 2; dz++) plan.set(x - 1, F + h, zc + dz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
        plan.set(x - 1, F + h, zc - half - 2, BlockSpec.of("DARK_OAK_STAIRS", "facing=south,half=top,shape=straight"));
        plan.set(x - 1, F + h, zc + half + 2, BlockSpec.of("DARK_OAK_STAIRS", "facing=north,half=top,shape=straight"));
        DeepKit.mothMark(plan, x - 1, F + h + 1, zc, Dir.SOUTH, Dir.WEST);
        // the boards: one across at chest height (half its planks missing), one hanging from a nail
        for (int dz = -half; dz <= half; dz++) {
            if (Rand.u(salt + 9, dz) < 0.45) continue;
            plan.set(x - 1, F + 2, zc + dz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=west,half=bottom,open=true"));
        }
        plan.set(x - 1, F + 1, zc - half, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=west,half=top,open=true"));
        // soul lamp on a bracket beside the portal
        int lz = zc + half + 3;
        plan.set(x - 1, F + 3, lz, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x - 2, F + 3, lz, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x - 2, F + 2, lz, BlockSpec.of(DeepKit.SOUL_LANTERN, "hanging=true"));
        // a warning stake
        DeepKit.hushMark(plan, x - 4, F + 1, zc - half - 4, Dir.WEST);
    }

    /** Out on the terrace: the rails run on to an abandoned cart, a spoil heap, a winch frame and scattered props. */
    private void terrace(BlockPlan plan, Ground g, int px, int zc, int F, long salt) {
        for (int x = px - 12; x < px - 1; x++) {
            if (g.top(x, zc) != F) continue;
            plan.set(x, F, zc, BlockSpec.of("GRAVEL"));
            plan.set(x, F + 1, zc, BlockSpec.of(x == px - 12 ? "POWERED_RAIL" : "RAIL", x == px - 12 ? "shape=east_west,powered=false" : "shape=east_west"));
        }
        // the cart tipped off the end of the rails, ore spilling out
        int cx = px - 15;
        Props.cart(plan, cx, F + 1, zc + 1, Dir.WEST, false);
        plan.set(cx, F + 2, zc + 1, BlockSpec.of("DEEPSLATE_IRON_ORE"));
        plan.set(cx - 1, F + 1, zc + 2, BlockSpec.of("RAW_IRON_BLOCK"));
        plan.set(cx + 1, F + 1, zc + 3, BlockSpec.of("COBBLED_DEEPSLATE_SLAB", "type=bottom,waterlogged=false"));
        // spoil heap to the north of the mouth
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double d = Math.hypot(dx, dz) + Rand.patch(salt + 20, dx, 0, dz, 1.6);
                if (d > 4) continue;
                int x = px - 5 + dx, z = zc - 9 + dz, gy = g.top(x, z);
                int hh = (int) Math.round((4 - d) * 0.8);
                for (int y = gy + 1; y <= gy + hh; y++) plan.set(x, y, z, BlockSpec.of(DeepKit.rubble(salt + 21, x, y, z)));
            }
        }
        // a timber winch frame over a cut shaft (boarded), and the guild's notice nailed to a post
        int wx = px - 7, wz = zc + 7;
        for (int[] c : new int[][]{{0, 0}, {3, 0}, {0, 3}, {3, 3}}) Scaffold.post(plan, wx + c[0], wz + c[1], F + 1, F + 5, "DARK_OAK_LOG");
        for (int i = 0; i <= 3; i++) {
            plan.set(wx + i, F + 6, wz + 1, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
            plan.set(wx + i, F + 6, wz + 2, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
        }
        for (int dx = 1; dx <= 2; dx++) for (int dz = 1; dz <= 2; dz++) plan.set(wx + dx, F, wz + dz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=north,half=top,open=false"));
        Scaffold.chain(plan, wx + 1, wz + 1, F + 2, F + 5);
        plan.set(wx + 1, F + 1, wz + 1, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(wx + 3, F + 2, wz - 1, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(wx + 3, F + 1, wz - 1, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(wx + 3, F + 3, wz - 1, BlockSpec.of(DeepKit.SOUL_LANTERN));
        plan.set(wx - 1, F + 1, wz + 3, Mat.of("SPRUCE_PLANKS").stairs(Dir.EAST, false));
    }
}
