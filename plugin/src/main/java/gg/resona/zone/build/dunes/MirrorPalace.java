package gg.resona.zone.build.dunes;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Arches;
import gg.resona.zone.build.kit.Desert;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 깨진 거울의 궁 (Shattered Mirror Palace), Queen Isera's arena (docs/WORLD.md §3.4): the inner court of a collapsed
 * palace of glass and sandstone. A round court of radius 24 paved in a calcite and quartz star with gold rings stands
 * a step above the flats; twelve quartz columns round it, broken at every height, their drums fallen on the paving; a
 * ring of broken walls beyond, each bay a tall pointed window still holding shards of mirror (white, grey and pale
 * blue panes) with its top torn away; the queen's dais on the north with a throne and a great gilded mirror cracked
 * across; mirror shards hang in the air over the court. A processional way of column stumps leads in from the
 * caravan road to the west gap.
 */
public final class MirrorPalace implements SitePlanner {

    @Override
    public String site() {
        return "shattered_mirror_palace";
    }

    @Override
    public int version() {
        return 3;
    }

    @Override
    public int priority() {
        return 40;
    }

    static final Mat QUARTZ = Mat.of("QUARTZ_BLOCK"), SMOOTHQ = Mat.of("SMOOTH_QUARTZ"), CALCITE = Mat.of("CALCITE", null, null, null),
            SMOOTH = Mat.of("SMOOTH_SANDSTONE"), CUT = Mat.of("CUT_SANDSTONE"), GOLD = Mat.of("GOLD_BLOCK", null, null, null),
            PILLAR = Mat.of("QUARTZ_PILLAR", null, null, null);
    static final String[] MIRROR = {"WHITE_STAINED_GLASS_PANE", "LIGHT_GRAY_STAINED_GLASS_PANE", "LIGHT_BLUE_STAINED_GLASS_PANE", "GLASS_PANE"};
    static final double COURT = 24, WALL = 29;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        int F = (ctx.y > 0 ? ctx.y : g.top(cx, cz)) + 1;   // court floor one step above the flats
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 40, F - 6, F + 30, 4));
        // ---- the court and the ground out to the walls
        for (int x = cx - 34; x <= cx + 34; x++) {
            for (int z = cz - 34; z <= cz + 34; z++) {
                double dx = x + 0.5 - (cx + 0.5), dz = z + 0.5 - (cz + 0.5), d = Math.hypot(dx, dz);
                if (d > 33) continue;
                int top = g.top(x, z);
                if (d <= COURT + 1.5) {
                    for (int y = Math.min(top + 1, F - 3); y < F; y++) plan.set(x, y, z, SMOOTH.block());
                    for (int y = F + 1; y <= Math.max(top, F) + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, F, z, d > COURT ? CUT.block() : floor(dx, dz, d, salt));
                } else {
                    // rubble field between the court and the walls: sand, broken flags, glass grit
                    for (int y = top + 1; y <= F + 2 && y <= top + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                    double p = Rand.patch(salt + 1, x, z, 2.5);
                    plan.set(x, top, z, BlockSpec.of(p > 0.35 ? "SMOOTH_SANDSTONE" : p > 0.05 ? "SAND" : p > -0.3 ? "CALCITE" : "SANDSTONE"));
                    if (Rand.u(salt + 2, x, z) < 0.025) plan.set(x, top + 1, z, BlockSpec.of(Rand.pick(salt + 3, x * 7 + z, MIRROR)));
                }
            }
        }
        // a step round the court's edge
        for (int x = cx - 28; x <= cx + 28; x++) {
            for (int z = cz - 28; z <= cz + 28; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d > COURT + 1.5 && d <= COURT + 2.5) {
                    Dir in = Dir.of(cx - x, cz - z);
                    plan.set(x, F, z, SMOOTH.stairs(in, false));
                    plan.set(x, F - 1, z, SMOOTH.block());
                }
            }
        }
        // ---- twelve columns at r 20, broken at every height; their drums fallen outward
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30 + 15);
            int x = (int) Math.floor(cx + 0.5 + Math.cos(a) * 20), z = (int) Math.floor(cz + 0.5 + Math.sin(a) * 20);
            int h = 3 + (int) (Rand.u(salt + 4, i) * 12);
            if (i == 3 || i == 9) h = 16;
            column(plan, x, F, z, h, i, salt);
            if (h < 10) {
                // fallen drums: a lying pillar of 3 pointing outward
                Dir out = Dir.of(Math.cos(a + 0.4), Math.sin(a + 0.4));
                for (int k = 2; k <= 4; k++) {
                    int fx = x + out.dx * k + (k == 4 ? out.cw(1).dx : 0), fz = z + out.dz * k + (k == 4 ? out.cw(1).dz : 0);
                    plan.set(fx, F + 1, fz, BlockSpec.of("QUARTZ_PILLAR", "axis=" + (out.dx != 0 ? "x" : "z")));
                }
            }
        }
        // ---- the broken wall ring: 20 bays, a tall mirror window in each, tops torn; gaps at the west entrance
        int bays = 20;
        for (int b = 0; b < bays; b++) {
            double a0 = Math.PI * 2 * b / bays, a1 = Math.PI * 2 * (b + 1) / bays, am = (a0 + a1) / 2;
            double deg = Math.toDegrees(am);
            boolean entry = Math.abs(((deg - 180) + 540) % 360 - 180) < 12;
            if (entry) continue;
            double broken = Rand.u(salt + 5, b);
            int h = 6 + (int) (broken * 13);
            if (broken < 0.12) h = 2;   // collapsed bay: a stub and rubble
            wallBay(plan, g, cx, cz, F, a0, a1, h, b, salt);
        }
        // ---- the dais and the queen's mirror on the north
        dais(plan, cx, cz - 21, F, salt + 60);
        // ---- the broken dome: six ribs spring from buttress piers on the wall ring and arch toward the centre, each
        // snapped off at a different height (v2 had no skyline — a low ring read as a fence from the flats)
        double[] ribA = {35, 90, 145, 215, 250, 325};
        for (int i = 0; i < ribA.length; i++) rib(plan, cx, cz, F, Math.toRadians(ribA[i]), 0.42 + 0.45 * Rand.u(salt + 90, i), i, salt + 91);
        // ---- the gate pylons either side of the west gap, so the way in reads from the caravan road
        for (double deg : new double[]{156, 204}) pylon(plan, g, cx, cz, F, Math.toRadians(deg), deg < 180, salt + 95);
        // ---- mirror shards hanging over the court (they turn slowly in the fight: here they hang still): jagged
        // plates of panes with a scrap of gilt frame on one edge (v2's single glass blocks read as floating cubes)
        for (int i = 0; i < 14; i++) {
            double a = Rand.u(salt + 70, i) * Math.PI * 2, r = 5 + Rand.u(salt + 71, i) * 15;
            int x = (int) Math.floor(cx + Math.cos(a) * r), z = (int) Math.floor(cz + Math.sin(a) * r);
            int y = F + 11 + (int) (Rand.u(salt + 72, i) * 12);
            shard(plan, x, y, z, 2 + (int) (Rand.u(salt + 73, i) * 3), 3 + (int) (Rand.u(salt + 74, i) * 4), Rand.u(salt + 75, i) < 0.5, i, salt + 76);
        }
        // ---- hidden light so the court is fightable at night, warm under the columns
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(i * 45);
            int x = (int) Math.floor(cx + Math.cos(a) * 12), z = (int) Math.floor(cz + Math.sin(a) * 12);
            plan.set(x, F + 1, z, BlockSpec.of("LIGHT", "level=11"));
        }
        plan.set(cx, F + 1, cz, BlockSpec.of("LIGHT", "level=12"));
        // ---- processional way from the caravan road: flags and column stumps every ten blocks
        int ex = cx - (int) WALL - 2;
        double[] way = {cx - 118, cz + 2, cx - 80, cz + 4, cx - 50, cz, ex, cz};
        Paths.lay(plan, g, way, 4.0, Desert.STREET, salt + 80);
        for (int i = 0; i < 8; i++) {
            int x = ex - 6 - i * 10;
            for (int side : new int[]{-3, 3}) {
                int z = cz + side + (x < cx - 80 ? 2 : 0);
                int y = g.top(x, z);
                if (plan.get(x, y + 1, z) != null) continue;
                int h = 1 + (int) (Rand.u(salt + 81, x, side) * 4);
                plan.set(x, y + 1, z, CUT.block());
                for (int k = 2; k <= h; k++) plan.set(x, y + k, z, BlockSpec.of("QUARTZ_PILLAR", "axis=y"));
                plan.set(x, y + h + 1, z, SMOOTHQ.slab(false));
            }
        }
        // threshold through the west gap
        for (int x = ex; x <= cx - (int) COURT - 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                int y = Math.max(g.top(x, z), F - 1);
                plan.set(x, y, z, x >= cx - COURT - 3 ? SMOOTH.block() : CUT.block());
                for (int k = 1; k <= 4; k++) plan.set(x, y + k, z, BlockSpec.AIR);
            }
        }
        plan.anchor(new BlockPlan.Anchor("boss", cx + 0.5, F + 1, cz - 10.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("entry", cx - COURT + 2.5, F + 1, cz + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("view", cx - 58.5, g.top(cx - 58, cz + 22) + 3, cz + 22.5, -115, -10));
        return plan;
    }

    /** Court paving: a sixteen-point star of calcite and smooth quartz, gold rings at r 8 and 18, a mirror centre. */
    private static BlockSpec floor(double dx, double dz, double d, long salt) {
        if (d < 2.6) return BlockSpec.of("LIGHT_BLUE_STAINED_GLASS");
        if (Math.abs(d - 8) < 0.5 || Math.abs(d - 18) < 0.5) return BlockSpec.of("GOLD_BLOCK");
        double a = Math.atan2(dz, dx);
        double star = Math.abs(Math.cos(a * 8)) * (d < 8 ? 1 : 0.7);
        if (d < 8) return star > 0.6 ? BlockSpec.of("SMOOTH_QUARTZ") : BlockSpec.of("CALCITE");
        if (d < 18) {
            if (star > 0.62) return BlockSpec.of("SMOOTH_QUARTZ");
            return Rand.patch(salt + 9, dx, dz, 3) > 0.45 ? BlockSpec.of("CHISELED_QUARTZ_BLOCK") : BlockSpec.of("CALCITE");
        }
        // outer band worn: smooth sandstone breaking through
        return Rand.patch(salt + 10, dx, dz, 2.2) > 0.25 ? BlockSpec.of("SMOOTH_SANDSTONE") : BlockSpec.of("SMOOTH_QUARTZ");
    }

    private static void column(BlockPlan plan, int x, int F, int z, int h, int i, long salt) {
        // base: 3×3 plinth of chiseled quartz and stairs
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (dx != 0 && dz != 0) plan.set(x + dx, F + 1, z + dz, SMOOTHQ.slab(false));
                else plan.set(x + dx, F + 1, z + dz, QUARTZ.stairs(Dir.of(-dx, -dz), false));
            }
        }
        for (int y = F + 1; y <= F + h; y++) plan.set(x, y, z, y == F + 1 ? BlockSpec.of("CHISELED_QUARTZ_BLOCK") : BlockSpec.of("QUARTZ_PILLAR", "axis=y"));
        if (h >= 14) {
            // an intact capital: a gold band, a flared slab top and a lantern hung from it
            plan.set(x, F + h, z, BlockSpec.of("CHISELED_QUARTZ_BLOCK"));
            plan.set(x, F + h + 1, z, GOLD.block());
            for (Dir d : Dir.values()) plan.set(x + d.dx, F + h + 1, z + d.dz, QUARTZ.stairs(d.opposite(), true));
            for (Dir d : Dir.values()) Desert.hangLantern(plan, x + d.dx, F + h + 1, z + d.dz, 1);
        } else {
            // broken: a jagged stump (a stair at the top) and a shard of glass caught on it
            plan.set(x, F + h + 1, z, QUARTZ.stairs(Dir.values()[i % 4], false));
        }
    }

    private void wallBay(BlockPlan plan, Ground g, int cx, int cz, int F, double a0, double a1, int h, int b, long salt) {
        // a straight chord between the two angles at r WALL, 2 thick, piers at the ends, a pointed mirror window between
        double x0 = cx + 0.5 + Math.cos(a0) * WALL, z0 = cz + 0.5 + Math.sin(a0) * WALL;
        double x1 = cx + 0.5 + Math.cos(a1) * WALL, z1 = cz + 0.5 + Math.sin(a1) * WALL;
        double len = Math.hypot(x1 - x0, z1 - z0);
        double ux = (x1 - x0) / len, uz = (z1 - z0) / len;
        double nx = Math.cos((a0 + a1) / 2), nz = Math.sin((a0 + a1) / 2);
        int n = (int) Math.ceil(len * 2);
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n;
            for (double o = 0; o <= 1.5; o += 0.5) {
                int x = (int) Math.floor(x0 + ux * len * t + nx * o), z = (int) Math.floor(z0 + uz * len * t + nz * o);
                double s = t * len;
                boolean pier = s < 1.6 || s > len - 1.6;
                double tear = Rand.patch(salt + 20 + b, x, z, 1.8);
                int top = F + h + (int) Math.round(tear * 3) + (pier ? 2 : 0);
                if (h <= 2) top = F + 1 + (int) Math.round(Math.max(0, tear) * 2);
                int ground = g.top(x, z);
                for (int y = Math.min(ground, F - 1); y <= top; y++) {
                    BlockSpec m;
                    if (y < F + 1) m = CUT.block();
                    else if (pier) m = (y - F) % 6 == 0 ? GOLD.block() : y == F + 1 ? CUT.block() : BlockSpec.of("QUARTZ_BRICKS");
                    else m = Desert.wall(Desert.SANDSTONE, x, y, z, Math.min(1, (y - F) / 14.0), 0, salt + 21).block();
                    if (y >= F + 1 && !pier && Rand.patch(salt + 22, x, y, z, 2.5) > 0.35) m = CALCITE.block();
                    plan.set(x, y, z, m);
                }
                plan.set(x, top + 1, z, Rand.u(salt + 23, x, z) < 0.5 ? QUARTZ.slab(false) : SMOOTH.stairs(Dir.of(ux, uz), false));
            }
        }
        if (h < 9) return;
        // the mirror window: a pointed opening along the chord's inner face, filled with panes, a third of them gone
        int wh = Math.min(h - 2, 11);
        int w = Math.max(3, (int) Math.floor(len) - 4);
        double sx = x0 + ux * ((len - w) / 2) + nx * 0.25, sz = z0 + uz * ((len - w) / 2) + nz * 0.25;
        int[] t = Arches.heights(w, wh, Arches.Profile.POINTED);
        for (int i = 0; i < w; i++) {
            int x = (int) Math.floor(sx + ux * (i + 0.5)), z = (int) Math.floor(sz + uz * (i + 0.5));
            for (int y = F + 2; y < F + 2 + t[i]; y++) {
                boolean gone = Rand.patch(salt + 24 + b, i * 1.0, y, 0, 2.2) > 0.25;
                plan.set(x, y, z, gone ? BlockSpec.AIR : BlockSpec.of(Rand.pick(salt + 25, i * 31 + y, MIRROR)));
                // the second course of the wall behind the mirror is open too (light comes through)
                int bx = (int) Math.floor(x + 0.5 + nx), bz = (int) Math.floor(z + 0.5 + nz);
                if (bx != x || bz != z) plan.set(bx, y, bz, BlockSpec.AIR);
            }
            plan.set(x, F + 1, z, GOLD.block());
        }
    }

    private void dais(BlockPlan plan, int x, int z, int F, long salt) {
        // three steps up to a platform 11 wide, 5 deep
        for (int step = 0; step < 3; step++) {
            for (int dx = -7 + step; dx <= 7 - step; dx++) {
                for (int dz = -3; dz <= 3 - step; dz++) {
                    int bx = x + dx, bz = z + dz - step;
                    plan.set(bx, F + 1 + step, bz, dz == 3 - step ? SMOOTHQ.stairs(Dir.NORTH, false) : (Math.abs(dx) == 7 - step ? QUARTZ.block() : SMOOTHQ.block()));
                    for (int y = F + 1; y < F + 1 + step; y++) plan.set(bx, y, bz, SMOOTHQ.block());
                }
            }
        }
        int top = F + 3;
        // the throne
        plan.set(x, top + 1, z - 1, QUARTZ.stairs(Dir.NORTH, false));
        plan.set(x - 1, top + 1, z - 1, QUARTZ.stairs(Dir.EAST, false));
        plan.set(x + 1, top + 1, z - 1, QUARTZ.stairs(Dir.WEST, false));
        for (int y = top + 1; y <= top + 4; y++) plan.set(x, y, z - 2, y == top + 4 ? GOLD.block() : QUARTZ.block());
        plan.set(x, top + 5, z - 2, BlockSpec.of("END_ROD", "facing=up"));
        // the great mirror behind: a gilded frame 11 wide, 15 high, cracked across (panes missing along a jagged line)
        int mz = z - 4, w = 11, h = 15;
        for (int dx = -w / 2; dx <= w / 2; dx++) {
            for (int dy = 0; dy < h; dy++) {
                int bx = x + dx, y = top + 1 + dy;
                boolean frame = Math.abs(dx) == w / 2 || dy == 0 || dy == h - 1;
                if (frame) {
                    plan.set(bx, y, mz, (dy + dx) % 3 == 0 ? BlockSpec.of("CHISELED_QUARTZ_BLOCK") : GOLD.block());
                    continue;
                }
                double crack = Math.abs(dy - h * 0.55 - dx * 0.7 - 1.5 * Math.sin(dx * 1.3));
                boolean gone = crack < 1.1 || Rand.u(salt + 1, bx, y) < 0.06;
                plan.set(bx, y, mz, gone ? BlockSpec.AIR : BlockSpec.of(crack < 2.2 ? "LIGHT_GRAY_STAINED_GLASS_PANE" : "WHITE_STAINED_GLASS_PANE"));
                plan.set(bx, y, mz - 1, gone ? BlockSpec.of("TINTED_GLASS") : SMOOTHQ.block());
            }
        }
        // the frame's crest: a pointed gold gable
        for (int dx = -w / 2 - 1; dx <= w / 2 + 1; dx++) {
            int rise = (w / 2 + 1) - Math.abs(dx);
            for (int k = 0; k <= rise / 2; k++) plan.set(x + dx, top + h + 1 + k, mz, k == rise / 2 ? QUARTZ.slab(false) : QUARTZ.block());
        }
        plan.set(x, top + h + 1 + (w / 2 + 1) / 2 + 1, mz, GOLD.block());
        // shards fallen from the crack lie on the steps
        for (int i = 0; i < 8; i++) {
            int bx = x - 5 + (int) (Rand.u(salt + 2, i) * 11), bz = z - 1 + (int) (Rand.u(salt + 3, i) * 5);
            BlockSpec at = plan.get(bx, top + 1, bz);
            if (at == null || at.isAir()) plan.set(bx, top + 1, bz, BlockSpec.of(Rand.pick(salt + 4, i, MIRROR)));
        }
        plan.set(x - 6, top + 1, z - 2, BlockSpec.of("LANTERN", "hanging=false"));
        plan.set(x + 6, top + 1, z - 2, BlockSpec.of("LANTERN", "hanging=false"));
    }

    /** One dome rib: a quarter-ellipse from a buttress pier at r WALL + 1 (foot F + 16) toward the centre (crown F + 36),
     * snapped at {@code frac} of its sweep; quartz bricks with gold rings, a lantern hung on a chain at the break. */
    private static void rib(BlockPlan plan, int cx, int cz, int F, double ang, double frac, int i, long salt) {
        double ca = Math.cos(ang), sa = Math.sin(ang);
        double R0 = WALL + 1, foot = F + 16, rise = 20;
        // the pier under the foot: 3×3, quartz bricks, gold every sixth course, chiseled cap
        int px = (int) Math.floor(cx + 0.5 + ca * R0), pz = (int) Math.floor(cz + 0.5 + sa * R0);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = F - 2; y <= foot; y++) {
                    boolean corner = dx != 0 && dz != 0;
                    BlockSpec m = (y - F) % 6 == 5 ? GOLD.block() : corner ? BlockSpec.of("QUARTZ_PILLAR", "axis=y") : BlockSpec.of("QUARTZ_BRICKS");
                    if (y <= F) m = CUT.block();
                    plan.set(px + dx, y, pz + dz, m);
                }
            }
        }
        int steps = 160;
        int last = (int) (steps * frac);
        double ex = 0, ey = 0, ez = 0;
        for (int k = 0; k <= last; k++) {
            double t = Math.PI / 2 * k / steps;
            double r = R0 * Math.cos(t), y = foot + rise * Math.sin(t);
            double x = cx + 0.5 + ca * r, z = cz + 0.5 + sa * r;
            double th = k > last - 6 ? 0.8 : 1.15;   // tapering at the break
            for (int bx = (int) Math.floor(x - 2); bx <= (int) Math.floor(x + 2); bx++) {
                for (int by = (int) Math.floor(y - 2); by <= (int) Math.floor(y + 2); by++) {
                    for (int bz = (int) Math.floor(z - 2); bz <= (int) Math.floor(z + 2); bz++) {
                        double d = Math.sqrt(Math.pow(bx + 0.5 - x, 2) + Math.pow(by + 0.5 - y, 2) + Math.pow(bz + 0.5 - z, 2));
                        if (d > th) continue;
                        int ring = (int) (k * (R0 * Math.PI / 2) / steps);
                        plan.set(bx, by, bz, ring % 7 == 3 ? GOLD.block() : by < y - 0.4 ? SMOOTHQ.block() : BlockSpec.of("QUARTZ_BRICKS"));
                    }
                }
            }
            ex = x; ey = y; ez = z;
        }
        // the break: a jagged stair and a lantern on a chain swinging free under it
        int bx = (int) Math.floor(ex), by = (int) Math.floor(ey), bz = (int) Math.floor(ez);
        plan.set(bx, by + 1, bz, QUARTZ.stairs(Dir.of(-ca, -sa), false));
        int chain = 2 + (int) (Rand.u(salt, i) * 4);
        for (int c = 1; c <= chain; c++) plan.set(bx, by - 1 - c, bz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(bx, by - 2 - chain, bz, BlockSpec.of("LANTERN", "hanging=true"));
    }

    /** A gate pylon: a 5×5 quartz-brick tower on a sandstone base with gold bands, a lantern loggia and a stepped
     * pointed cap — the left one's cap broken off. */
    private static void pylon(BlockPlan plan, Ground g, int cx, int cz, int F, double ang, boolean broken, long salt) {
        int x0 = (int) Math.floor(cx + 0.5 + Math.cos(ang) * (WALL + 1.5)), z0 = (int) Math.floor(cz + 0.5 + Math.sin(ang) * (WALL + 1.5));
        int top = F + 22;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                int x = x0 + dx, z = z0 + dz;
                for (int y = Math.min(g.top(x, z), F - 1); y <= top; y++) {
                    BlockSpec m;
                    if (y <= F + 1) m = corner ? CUT.block() : SMOOTH.block();
                    else if (!edge) m = y >= top - 4 ? BlockSpec.AIR : QUARTZ.block();
                    else if (y == F + 8 || y == F + 15 || y == top - 5) m = GOLD.block();
                    else if (y >= top - 4 && y <= top - 1 && !corner) m = (y == top - 1) ? QUARTZ.stairs(Dir.of(-dx, -dz), true) : BlockSpec.AIR;
                    else m = corner ? BlockSpec.of("QUARTZ_PILLAR", "axis=y") : BlockSpec.of("QUARTZ_BRICKS");
                    // a tall slit window on the outer faces
                    if (edge && !corner && (dx == 0 || dz == 0) && y >= F + 10 && y <= F + 13) m = BlockSpec.of("WHITE_STAINED_GLASS_PANE");
                    plan.set(x, y, z, m);
                }
            }
        }
        plan.set(x0, top - 4, z0, BlockSpec.of("LANTERN", "hanging=false"));
        if (broken) {
            // the cap snapped: a ragged rim of slabs and stairs
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                if ((Math.abs(dx) == 2 || Math.abs(dz) == 2) && Rand.u(salt, x0 + dx, z0 + dz) < 0.55) plan.set(x0 + dx, top + 1, z0 + dz, QUARTZ.slab(false));
            return;
        }
        // stepped pointed cap: 5 → 3 → 1, gold finial
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
            plan.set(x0 + dx, top + 1, z0 + dz, edge ? QUARTZ.stairs(Dir.of(-dx, -dz), false) : QUARTZ.block());
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            boolean edge = Math.abs(dx) == 1 || Math.abs(dz) == 1;
            plan.set(x0 + dx, top + 2, z0 + dz, edge ? QUARTZ.stairs(Dir.of(-dx, -dz), false) : QUARTZ.block());
        }
        plan.set(x0, top + 3, z0, BlockSpec.of("QUARTZ_PILLAR", "axis=y"));
        plan.set(x0, top + 4, z0, GOLD.block());
        plan.set(x0, top + 5, z0, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
    }

    /** A hanging mirror shard: a jagged plate of panes w × h in the x or z plane, its top edge torn, a scrap of gilt frame
     * (gold block, chiseled quartz) left on one side. */
    private static void shard(BlockPlan plan, int x, int y, int z, int w, int h, boolean alongX, int i, long salt) {
        int fx = alongX ? 1 : 0, fz = alongX ? 0 : 1;
        for (int a = 0; a < w; a++) {
            // jagged: each column's height drops toward one end and loses a random block or two at the top
            int hh = h - (int) Math.round(a * (h - 1.5) / Math.max(1, w)) - (Rand.u(salt, i, a) < 0.35 ? 1 : 0);
            int lift = Rand.u(salt + 1, i, a) < 0.3 ? 1 : 0;
            for (int b = lift; b < Math.max(2, hh); b++) {
                String m = Rand.pick(salt + 2, i * 13 + a * 5 + b, MIRROR);
                plan.set(x + fx * a, y + b, z + fz * a, BlockSpec.of(m));
            }
        }
        // the frame scrap on the tall edge
        int fh = Math.max(2, h / 2);
        for (int b = 0; b < fh; b++) plan.set(x - fx, y + b, z - fz, b % 2 == 0 ? GOLD.block() : BlockSpec.of("CHISELED_QUARTZ_BLOCK"));
    }
}
