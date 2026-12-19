package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 허수아비 언덕 (Scarecrow Hill, docs/WORLD.md §3.2): thirteen scarecrows stand on the south face of a grassy knoll, every
 * one turned to the sea. No two are dressed alike — straw hats and trapdoor brims, banner coats in faded field
 * colours, arms flung wide or one raised, a few leaning on their posts, three with lantern heads that glow at night. On
 * the crest a stilted melon-field lookout (원두막) with a thatched roof keeps watch over pumpkins and hay.
 */
public final class ScarecrowHill implements SitePlanner {

    @Override
    public String site() {
        return "scarecrow_hill";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 30;
    }

    private static final String[] COATS = {"YELLOW", "BROWN", "LIGHT_BLUE", "RED", "WHITE", "LIME", "ORANGE", "LIGHT_GRAY"};

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        int G0 = ctx.ground.top(cx, cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 30, G0 - 4, G0 + 20, 6));
        // a soft grassy mound raised over the flat meadow (no rock: this is a field knoll, not a tor)
        Hill g = new Hill(ctx.ground, cx + 0.5, cz + 0.5, 27, 7.5, salt);
        for (int x = cx - 30; x <= cx + 30; x++) {
            for (int z = cz - 30; z <= cz + 30; z++) {
                int lift = g.lift(x, z);
                if (lift <= 0) continue;
                int t = ctx.ground.top(x, z);
                for (int y = t; y < t + lift; y++) plan.set(x, y, z, BlockSpec.of("DIRT"));
                plan.set(x, t + lift, z, BlockSpec.of("GRASS_BLOCK"));
            }
        }
        int G = g.top(cx, cz);

        // the lookout on the crest, a little north of the top so the scarecrows have the south face
        int hx = cx - 2, hz = cz - 5;
        lookout(plan, g, hx, hz, salt + 1);

        // thirteen scarecrows on the south slope in loose ranks, all facing the sea (south)
        int placed = 0;
        for (int i = 0; i < 80 && placed < 13; i++) {
            double a = Math.toRadians(25 + Rand.u(salt + 2, i) * 130);   // south-east .. south-west
            double r = 4 + Rand.u(salt + 3, i) * 17;
            int x = (int) Math.floor(cx + 0.5 + Math.cos(a) * r), z = (int) Math.floor(cz + 0.5 + Math.sin(a) * r);
            if (Math.abs(x - hx - 2) < 5 && Math.abs(z - hz - 2) < 5) continue;
            if (crowded(plan, g, x, z)) continue;
            scarecrow(plan, g, x, z, placed, salt + 100 + placed * 7L);
            placed++;
        }
        // pumpkins and melons in the furrows between them, hay rolls, a crooked fence down the hill
        for (int i = 0; i < 40; i++) {
            double a = Math.toRadians(Rand.u(salt + 4, i) * 360);
            double r = 6 + Rand.u(salt + 5, i) * 20;
            int x = (int) Math.floor(cx + Math.cos(a) * r), z = (int) Math.floor(cz + Math.sin(a) * r);
            int y = g.top(x, z);
            if (plan.get(x, y + 1, z) != null || Rand.patch(salt + 6, x, z, 6) < 0) continue;
            plan.set(x, y + 1, z, BlockSpec.of(Rand.u(salt + 7, i) < 0.8 ? "PUMPKIN" : "MELON"));
            plan.set(x, y, z, BlockSpec.of("COARSE_DIRT"));
        }
        for (int i = 0; i < 4; i++) {
            int x = cx + 9 - i * 6, z = cz + 14 + (i % 2) * 3;
            Props.hayPile(plan, x, g.top(x, z) + 1, z, 1, salt + 8 + i);
        }
        int fz = cz - 3;
        for (int x = cx + 8; x <= cx + 24; x++) {
            int z = fz + (int) Math.round(2.5 * Math.sin((x - cx) * 0.35));
            if ((x * 7 + z) % 9 == 0) continue;   // gaps where rails fell
            int y = surface(plan, g, x, z);
            if (plan.get(x, y + 1, z) == null) plan.set(x, y + 1, z, BlockSpec.of("SPRUCE_FENCE"));
        }
        // meadow over the whole knoll (vanilla decoration was swept with the trees)
        for (int x = cx - 26; x <= cx + 26; x++) {
            for (int z = cz - 26; z <= cz + 26; z++) {
                if (Math.hypot(x - cx, z - cz) > 26) continue;
                int y = g.top(x, z);
                if (plan.get(x, y + 1, z) != null || plan.get(x, y + 2, z) != null) continue;
                BlockSpec at = plan.get(x, y, z);
                if (at != null && !at.material().equals("GRASS_BLOCK")) continue;
                double r = Rand.u(salt + 9, x, z), sw = Rand.patch(salt + 10, x, z, 5);
                if (r < 0.32 + 0.25 * sw) plan.set(x, y + 1, z, BlockSpec.of("SHORT_GRASS"));
                else if (r < 0.40 + 0.2 * sw) {
                    plan.set(x, y + 1, z, BlockSpec.of("TALL_GRASS", "half=lower"));
                    plan.set(x, y + 2, z, BlockSpec.of("TALL_GRASS", "half=upper"));
                } else if (r < 0.43 && sw > 0.2) plan.set(x, y + 1, z, BlockSpec.of(sw > 0.5 ? "POPPY" : "DANDELION"));
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx + 0.5, g.top(cx, cz + 36) + 2, cz + 36.5, 180, -10));
        return plan;
    }

    /** The generated ground plus the mound this plan raises (same column queries as {@link Ground}). */
    static final class Hill {
        final Ground base;
        final double cx, cz, r, h;
        final long salt;

        Hill(Ground base, double cx, double cz, double r, double h, long salt) {
            this.base = base;
            this.cx = cx;
            this.cz = cz;
            this.r = r;
            this.h = h;
            this.salt = salt;
        }

        int lift(int x, int z) {
            double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
            double ang = Math.atan2(dz, dx);
            double rr = r * (1 + 0.16 * Rand.patch(salt + 90, Math.cos(ang) * 3, 0, Math.sin(ang) * 3, 1.2));
            double k = Math.min(1, Math.hypot(dx * 0.85, dz) / rr);   // a little longer east-west
            double v = h * 0.5 * (1 + Math.cos(Math.PI * k)) + 0.6 * Rand.patch(salt + 91, x, z, 7) * (1 - k);
            return (int) Math.round(v);
        }

        int top(int x, int z) {
            return base.top(x, z) + lift(x, z);
        }

        Ground.Col col(int x, int z) {
            Ground.Col c = base.col(x, z);
            int l = lift(x, z);
            return l == 0 ? c : new Ground.Col(c.top() + l, c.water(), c.roadClass(), c.roadD(), c.roadHalf(), c.road(), c.river(),
                    c.riverD(), c.riverHalf(), c.lake(), 0);
        }
    }

    /** Highest solid ground at a column: the planned mound surface if there is one, else the hill model. */
    private static int surface(BlockPlan plan, Hill g, int x, int z) {
        int t = g.top(x, z);
        for (int y = t + 3; y >= t - 3; y--) {
            BlockSpec b = plan.get(x, y, z);
            if (b != null && (b.material().equals("GRASS_BLOCK") || b.material().equals("DIRT") || b.material().equals("COARSE_DIRT"))) return y;
        }
        return Math.min(t, g.base.top(x, z) + g.lift(x, z));
    }

    private static boolean crowded(BlockPlan plan, Hill g, int x, int z) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int y = g.top(x + dx, z + dz);
                for (int h = 1; h <= 5; h++) if (plan.get(x + dx, y + h, z + dz) != null) return true;
            }
        }
        return false;
    }

    /** One scarecrow at ground column (x, z) facing south; {@code k} picks the outfit. */
    static void scarecrow(BlockPlan plan, Hill g, int x, int z, int k, long s) {
        int y = g.top(x, z) + 1;
        Dir face = Dir.SOUTH, arms = Dir.EAST;
        int post = 1 + (Rand.u(s, 1) < 0.4 ? 1 : 0);
        String postBlock = Rand.u(s, 2) < 0.5 ? "SPRUCE_FENCE" : "STRIPPED_SPRUCE_LOG";
        for (int i = 0; i < post; i++) plan.set(x, y + i, z, BlockSpec.of(postBlock, postBlock.endsWith("LOG") ? "axis=y" : ""));
        int b = y + post;
        boolean tall = Rand.u(s, 3) < 0.35;
        plan.set(x, b, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
        if (tall) plan.set(x, b + 1, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
        int sh = b + (tall ? 1 : 0);   // shoulder row
        // coat: a banner hanging on the chest, another down the back on some
        String coat = COATS[(int) (Rand.u(s, 4) * COATS.length)];
        plan.set(x + face.dx, sh, z + face.dz, BlockSpec.of(coat + "_WALL_BANNER", "facing=" + face.id()));
        // arms: wide, one raised, or drooping; sleeves of carpet / trapdoor cuffs
        int pose = (int) (Rand.u(s, 5) * 3);
        int reach = 1 + (Rand.u(s, 6) < 0.6 ? 1 : 0);
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int r = 1; r <= reach; r++) {
                int ax = x + arms.dx * sd * r, az = z + arms.dz * sd * r;
                int ay = sh;
                if (pose == 1 && sd > 0 && r == reach) ay = sh + 1;            // one hand raised, waving at the boats
                if (pose == 2 && r == reach) ay = sh - (reach > 1 ? 1 : 0);   // tired arms
                plan.set(ax, ay, az, BlockSpec.of("SPRUCE_FENCE"));
                if (pose == 1 && sd > 0 && r == reach) plan.set(ax, sh, az, BlockSpec.of("SPRUCE_FENCE"));
                if (pose == 2 && r == reach && ay < sh) plan.set(ax, sh, az, BlockSpec.of("SPRUCE_FENCE"));   // elbow: no corner-only joint
            }
            if (Rand.u(s, 7 + sd) < 0.35) {
                int ex = x + arms.dx * sd * (reach + 1), ez = z + arms.dz * sd * (reach + 1);
                plan.set(ex, sh, ez, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + (sd > 0 ? arms.id() : arms.opposite().id()) + ",half=top,open=true"));
            }
        }
        // a lantern hung from one arm on some (only under an arm block, never in the air)
        if (Rand.u(s, 9) < 0.3) {
            int lx = x - arms.dx * reach, lz = z - arms.dz * reach;
            BlockSpec arm = plan.get(lx, sh, lz);
            if (arm != null && arm.material().equals("SPRUCE_FENCE") && plan.get(lx, sh - 1, lz) == null)
                plan.set(lx, sh - 1, lz, BlockSpec.of("LANTERN", "hanging=true"));
        }
        // head: carved pumpkin, a lantern head (glows) on three, a hay-sack head on others
        int hy = sh + 1;
        if (k % 5 == 2) plan.set(x, hy, z, BlockSpec.of("JACK_O_LANTERN", "facing=" + face.id()));
        else if (Rand.u(s, 10) < 0.25) plan.set(x, hy, z, BlockSpec.of("HAY_BLOCK", "axis=x"));
        else plan.set(x, hy, z, BlockSpec.of("CARVED_PUMPKIN", "facing=" + face.id()));
        // hats
        double h = Rand.u(s, 11);
        if (h < 0.35) {
            // wide straw hat: a slab crown and trapdoor brim all round
            plan.set(x, hy + 1, z, BlockSpec.of("BAMBOO_MOSAIC_SLAB", "type=bottom"));
            for (Dir d : Dir.values()) {
                if (Rand.u(s, 12 + d.ordinal()) < 0.7) {
                    plan.setIfAbsent(x + d.dx, hy, z + d.dz, BlockSpec.of("BAMBOO_TRAPDOOR", "facing=" + d.id() + ",half=top,open=false"));
                }
            }
        } else if (h < 0.7) {
            String[] w = {"SPRUCE", "DARK_OAK", "OAK"};
            plan.set(x, hy + 1, z, BlockSpec.of(w[(int) (Rand.u(s, 13) * 3)] + "_TRAPDOOR", "facing=" + face.id() + ",half=bottom,open=false"));
        } else if (h < 0.85) {
            plan.set(x, hy + 1, z, BlockSpec.of(COATS[(int) (Rand.u(s, 14) * COATS.length)] + "_CARPET"));
        }
    }

    /** A stilted lookout (원두막): log stilts, plank deck at +3, fence rails, ladder, thatch gable roof. */
    private static void lookout(BlockPlan plan, Hill g, int x0, int z0, long s) {
        int x1 = x0 + 4, z1 = z0 + 4;
        int G = Integer.MIN_VALUE;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) G = Math.max(G, g.top(x, z));
        int deck = G + 3;
        for (int[] c : new int[][]{{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
            for (int y = g.top(c[0], c[1]) + 1; y <= deck + 3; y++) plan.set(c[0], y, c[1], BlockSpec.of("SPRUCE_LOG", "axis=y"));
            plan.set(c[0], g.top(c[0], c[1]), c[1], BlockSpec.of("MOSSY_COBBLESTONE"));
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                if (!corner) plan.set(x, deck, z, BlockSpec.of("SPRUCE_PLANKS"));
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                if (edge && !corner && !(z == z1 && x == x0 + 2)) plan.set(x, deck + 1, z, BlockSpec.of("SPRUCE_FENCE"));
            }
        }
        // braces under the deck
        plan.set(x0 + 1, deck - 1, z0, BlockSpec.of("SPRUCE_STAIRS", "facing=east,half=top,shape=straight"));
        plan.set(x1 - 1, deck - 1, z0, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=top,shape=straight"));
        plan.set(x0 + 1, deck - 1, z1, BlockSpec.of("SPRUCE_STAIRS", "facing=east,half=top,shape=straight"));
        plan.set(x1 - 1, deck - 1, z1, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=top,shape=straight"));
        // ladder up the south side
        int lx = x0 + 2, lz = z1 + 1;
        for (int y = g.top(lx, lz) + 1; y <= deck + 1; y++) plan.set(lx, y, lz, BlockSpec.of("LADDER", "facing=south"));
        // mat, a lantern under the ridge, a water jug and a straw seat
        plan.set(x0 + 1, deck + 1, z0 + 1, BlockSpec.of("YELLOW_CARPET"));
        plan.set(x0 + 2, deck + 1, z0 + 1, BlockSpec.of("YELLOW_CARPET"));
        plan.set(x0 + 3, deck + 1, z0 + 2, BlockSpec.of("DECORATED_POT", "facing=south"));
        plan.set(x0 + 1, deck + 1, z0 + 3, BlockSpec.of("BAMBOO_MOSAIC_SLAB", "type=bottom"));
        plan.set(x0 + 2, deck + 3, z0 + 2, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(x0 + 2, deck + 4, z0 + 2, BlockSpec.of("IRON_CHAIN", "axis=y"));   // up to the ridge, not in the air
        Roofs.gable(plan, x0, z0, x1, z1, deck + 3, true, 1, Roofs.thatch(Mat.of("SPRUCE_PLANKS")), s);
        // open gables: take the infill back out under the ridge so it reads as an open pavilion
        for (int z = z0 + 1; z <= z1 - 1; z++) {
            for (int y = deck + 4; y <= deck + 5; y++) {
                for (int x : new int[]{x0, x1}) {
                    BlockSpec b = plan.get(x, y, z);
                    if (b != null && b.material().equals("SPRUCE_PLANKS")) plan.set(x, y, z, BlockSpec.AIR);
                }
            }
        }
    }
}
