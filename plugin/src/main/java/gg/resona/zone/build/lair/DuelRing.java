package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Where a duelist waits (docs/modules/region_bosses.md): level ground trodden into a ring, and behind it the few things
 * they live with. The stakes of a duel are put up by the duel itself. The seventh is the fire all six meet at.
 */
final class DuelRing extends Lair {
    /** Level ground, and how far out it meets the lie of the land again. */
    static final double FLAT = 13, OUT = 19;

    private final String who, edge;
    private final String[] floor, verge;

    DuelRing(String who, String region, double x, double z, String edge, String[] floor, String[] verge) {
        super("duel_" + who, region, x, z);
        this.who = who;
        this.edge = edge;
        this.floor = floor;
        this.verge = verge;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, (int) OUT, G - 3, G + 26, 5));
        for (int x = cx - 20; x <= cx + 20; x++) {
            for (int z = cz - 20; z <= cz + 20; z++) {
                double r = Math.hypot(x - cx, z - cz), e = r + 1.4 * Rand.patch(salt, x, z, 5);
                if (e > OUT || g.wet(x, z)) continue;
                int t = g.top(x, z), y = r <= 14 ? G : e < 14 ? G : (int) Math.round(G + (t - G) * (e - 14) / (OUT - 14));
                if (r > 14 && Math.abs(t - y) == 0 && e > 16) continue;                  // leave the land as it is
                for (int k = Math.min(t, y) - 1; k < y; k++) plan.set(x, k, z, BlockSpec.of(under()));
                for (int k = y + 1; k <= Math.max(t, y) + 3; k++) plan.set(x, k, z, BlockSpec.AIR);
                boolean line = Math.abs(r - 11.5) < 0.55 && Rand.u(salt + 1, x, z) < 0.86;
                plan.set(x, y, z, BlockSpec.of(line ? edge
                        : Den.blend(salt + 2, x, 0, z, 4, r < 13 + Rand.patch(salt + 3, x, z, 3) ? floor : verge)));
            }
        }
        int y = G + 1, bz = cz - 16;
        switch (who) {
            case "gudrun" -> gate(plan, cx, y, bz, salt);
            case "rinomaren" -> butts(plan, cx, y, bz);
            case "isolde" -> school(plan, cx, y, bz);
            case "ottma" -> bell(plan, cx, y, bz);
            case "camillo" -> quay(plan, cx, y, bz, salt);
            case "ransha" -> stage(plan, cx, y, bz);
            default -> {
                Camp.firePit(plan, cx, G, cz, Dir.SOUTH, "OAK", salt);
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(-150 + 60 * i);
                    plan.anchor(new BlockPlan.Anchor("seat" + (i + 1), cx + 0.5 + Math.cos(a) * 5.5, y, cz + 0.5 + Math.sin(a) * 5.5,
                            Props.yaw(-Math.cos(a), -Math.sin(a)), 0));
                }
                Camp.bannerPole(plan, cx - 9, G, cz - 9, 6, "ORANGE", 6, "SPRUCE");
                Camp.bannerPole(plan, cx + 9, G, cz - 9, 6, "BLUE", 10, "SPRUCE");
            }
        }
        plan.anchor(new BlockPlan.Anchor("center", cx + 0.5, y, cz + 0.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("duelist", cx + 0.5, y, cz - 6.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("challenger", cx + 0.5, y, cz + 7.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("outside", cx + 0.5, g.top(cx, cz + 16) + 1, cz + 16.5, 180, 0));
        return plan;
    }

    private String under() {
        return who.equals("isolde") || who.equals("ransha") ? "SANDSTONE" : "DIRT";
    }

    /** The harbour's north gate without its doors: she took the bolt, the posts followed. */
    private static void gate(BlockPlan p, int cx, int y, int z, long salt) {
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 6; k++) {
                p.set(cx + 3 * s, y + k, z, BlockSpec.of(k == 5 ? "CHISELED_DEEPSLATE" : Rand.u(salt + k, s) < 0.3 ? "CRACKED_DEEPSLATE_BRICKS" : "DEEPSLATE_BRICKS"));
                if (k < 4 - Math.abs(s - 1)) p.set(cx + 4 * s, y + k, z, BlockSpec.of(k == 3 ? "COBBLED_DEEPSLATE" : "DEEPSLATE_BRICKS"));
            }
            p.set(cx + 2 * s, y + 4, z, BlockSpec.of("DEEPSLATE_BRICK_STAIRS", "facing=" + (s > 0 ? "east" : "west") + ",half=top,shape=straight"));
        }
        for (int x = -2; x <= 2; x++) p.set(cx + x, y + 5, z, BlockSpec.of("DEEPSLATE_BRICKS"));
        p.set(cx - 2, y + 6, z, BlockSpec.of("DEEPSLATE_BRICK_SLAB", "type=bottom"));
        p.set(cx, y + 6, z, BlockSpec.of("DEEPSLATE_BRICK_SLAB", "type=bottom"));
        p.set(cx, y + 4, z, BlockSpec.of("LANTERN", "hanging=true"));
        Camp.firePit(p, cx + 7, y - 1, z + 3, Dir.SOUTH, "SPRUCE", salt + 9);
    }

    /** Straw targets, arrows' last stop before they are pulled out again. */
    private static void butts(BlockPlan p, int cx, int y, int z) {
        for (int i = -1; i <= 1; i++) {
            int x = cx + i * 4, h = i == 0 ? 2 : 1;
            for (int k = 0; k < h; k++) p.set(x, y + k, z, BlockSpec.of("HAY_BLOCK", "axis=z"));
            p.set(x, y + h, z, BlockSpec.of("TARGET", "power=0"));
            p.set(x, y + h + 1, z, BlockSpec.of("HAY_BLOCK", "axis=x"));
        }
        for (int k = 0; k < 4; k++) p.set(cx - 8 + k, y, z + 3, BlockSpec.of("OAK_FENCE"));
        p.set(cx - 7, y + 1, z + 3, BlockSpec.of("BROWN_CARPET"));
        p.set(cx - 6, y + 1, z + 3, BlockSpec.of("WHITE_CARPET"));
        p.set(cx + 8, y, z + 2, BlockSpec.of("BARREL", "facing=up,open=false"));
    }

    /** A blackboard, a lectern and benches for a class that never came. */
    private static void school(BlockPlan p, int cx, int y, int z) {
        for (int x = -3; x <= 3; x++) {
            for (int k = 1; k <= 4; k++) {
                boolean frame = Math.abs(x) == 3 || k == 1 || k == 4;
                p.set(cx + x, y + k, z, frame ? BlockSpec.of("STRIPPED_DARK_OAK_LOG", Math.abs(x) == 3 ? "axis=y" : "axis=x") : BlockSpec.of("BLACK_CONCRETE"));
            }
        }
        for (int s = -3; s <= 3; s += 6) p.set(cx + s, y, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
        p.set(cx + 5, y, z + 2, BlockSpec.of("LECTERN", "facing=south,has_book=false"));
        for (int i = 0; i < 2; i++) Props.bench(p, cx - 9 - i * 2, y, z + 4 + i * 2, Dir.EAST, Dir.SOUTH, 3, "DARK_OAK");
    }

    /** The bell he can no longer hear. */
    private static void bell(BlockPlan p, int cx, int y, int z) {
        for (int s = -2; s <= 2; s += 4) {
            for (int k = 0; k < 5; k++) p.set(cx + s, y + k, z, BlockSpec.of("STRIPPED_MANGROVE_LOG", "axis=y"));
            p.set(cx + s, y, z + 1, BlockSpec.of("MANGROVE_STAIRS", "facing=north,half=bottom,shape=straight"));
            p.set(cx + s, y, z - 1, BlockSpec.of("MANGROVE_STAIRS", "facing=south,half=bottom,shape=straight"));
        }
        for (int x = -3; x <= 3; x++) p.set(cx + x, y + 5, z, BlockSpec.of("STRIPPED_MANGROVE_LOG", "axis=x"));
        p.set(cx, y + 4, z, BlockSpec.of("BELL", "attachment=ceiling,facing=north"));
        Props.bench(p, cx + 6, y, z + 2, Dir.SOUTH, Dir.EAST, 3, "MANGROVE");
        p.set(cx - 6, y, z + 2, BlockSpec.of("CANDLE", "candles=3,lit=true"));
    }

    /** Bollards, cargo and a boathook's worth of chain. */
    private static void quay(BlockPlan p, int cx, int y, int z, long salt) {
        for (int s = -5; s <= 5; s += 5) {
            p.set(cx + s, y, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
            p.set(cx + s, y + 1, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
            p.set(cx + s, y + 2, z, BlockSpec.of("POLISHED_BLACKSTONE_SLAB", "type=bottom"));
            if (s < 5) for (int k = 1; k < 5; k++) p.set(cx + s + k, y + (k == 2 || k == 3 ? 0 : 1), z, BlockSpec.of("IRON_CHAIN", "axis=x"));
        }
        Props.stack(p, cx + 8, y, z + 3, Dir.SOUTH, salt + 3);
        p.set(cx - 8, y, z + 3, BlockSpec.of("BARREL", "facing=up,open=false"));
        p.set(cx - 9, y, z + 4, BlockSpec.of("BARREL", "facing=south,open=false"));
        p.set(cx - 8, y + 1, z + 3, BlockSpec.of("LANTERN", "hanging=false"));
    }

    /** Two poles, a string of lights and a mat to turn on. */
    private static void stage(BlockPlan p, int cx, int y, int z) {
        for (int s = -5; s <= 5; s += 10) Camp.bannerPole(p, cx + s, y - 1, z, 5, "ORANGE", 0, "ACACIA");
        for (int x = -4; x <= 4; x++) {
            p.set(cx + x, y + 3, z, BlockSpec.of("IRON_CHAIN", "axis=x"));
            if (x % 2 == 0) p.set(cx + x, y + 2, z, BlockSpec.of("LANTERN", "hanging=true"));
            for (int k = -1; k <= 1; k++) p.set(cx + x, y, z + k, BlockSpec.of(Math.abs(x) == 4 || k != 0 ? "BLUE_CARPET" : "ORANGE_CARPET"));
        }
        p.set(cx + 7, y, z + 2, BlockSpec.of("BARREL", "facing=up,open=false"));
        p.set(cx + 7, y + 1, z + 2, BlockSpec.of("WHITE_CARPET"));
    }
}
