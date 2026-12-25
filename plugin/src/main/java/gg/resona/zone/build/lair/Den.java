package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * A round room for a large animal: an uneven circle about 36 blocks across with a flat floor to fight on, a vaulted
 * roof, and one passage out. It is cut into the ground; where the ground is too low the roof makes a mound.
 */
final class Den {
    /** Material by place; {@code d} = share of the way from the middle to the wall (1 = at the wall). */
    interface Paint {
        String at(int x, int y, int z, double d);
    }

    final BlockPlan plan;
    final Ground g;
    final int cx, cz, floor, cover;
    final double r, high;
    final long salt;

    /** @param cover blocks of roof over the vault */
    Den(BlockPlan plan, Ground g, int cx, int cz, int floor, double r, double high, int cover, long salt) {
        this.plan = plan;
        this.g = g;
        this.cx = cx;
        this.cz = cz;
        this.floor = floor;
        this.r = r;
        this.high = high;
        this.cover = cover;
        this.salt = salt;
    }

    double wall(int x, int z) {
        double a = Math.atan2(z - cz, x - cx);
        return r + 1.6 * Rand.patch(salt, Math.cos(a) * 9, Math.sin(a) * 9, 4);
    }

    double share(int x, int z) {
        return Math.hypot(x - cx, z - cz) / wall(x, z);
    }

    boolean inside(int x, int z) {
        return share(x, z) < 1;
    }

    /** Last air block under the vault. */
    int ceiling(int x, int z) {
        double d = Math.min(1, share(x, z));
        return floor + (int) Math.round(4.5 + (high - 4.5) * Math.sqrt(1 - d * d) + 0.9 * Rand.patch(salt + 2, x, z, 4));
    }

    /** Top of the roof or its mound, or a value under the ground where there is none. */
    int roof(int x, int z) {
        double out = Math.hypot(x - cx, z - cz) - wall(x, z);
        double rough = 1.6 + 2.6 * Rand.patch(salt + 3, x, z, 10) + Rand.patch(salt + 4, x, z, 4);   // a hill, not a bowl turned over
        if (out < 0) return (int) Math.round(ceiling(x, z) + cover + Math.max(0, rough));
        return (int) Math.round(floor + 4.5 + cover + rough - out * 0.6 - out * out * 0.012);
    }

    void dig(Paint ground, Paint wall, Paint top) {
        int reach = (int) Math.ceil(r + 18);
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double d = share(x, z), out = Math.hypot(x - cx, z - cz) - wall(x, z);
                int t = g.top(x, z), up = roof(x, z);
                if (d < 1) {
                    int c = ceiling(x, z);
                    for (int y = floor - 2; y < floor; y++) plan.set(x, y, z, BlockSpec.of(wall.at(x, y, z, d)));
                    plan.set(x, floor, z, BlockSpec.of(ground.at(x, floor, z, d)));
                    for (int y = floor + 1; y <= c; y++) plan.set(x, y, z, BlockSpec.AIR);
                    for (int y = c + 1; y <= Math.max(up, Math.min(t, c + 2)); y++) plan.set(x, y, z, BlockSpec.of(y == up && up > t ? top.at(x, y, z, d) : wall.at(x, y, z, d)));
                } else {
                    if (out < 3) for (int y = floor - 1; y <= Math.min(floor + 7, Math.max(t, up)); y++) plan.set(x, y, z, BlockSpec.of(wall.at(x, y, z, d)));
                    for (int y = Math.max(t, floor - 2) + 1; y <= up; y++) plan.set(x, y, z, BlockSpec.of(y == up ? top.at(x, y, z, d) : wall.at(x, y, z, d)));
                }
            }
        }
    }

    /** An opening in the roof, up to the sky. */
    void hole(double x0, double z0, double w) {
        for (int x = (int) (x0 - w - 2); x <= x0 + w + 2; x++) {
            for (int z = (int) (z0 - w - 2); z <= z0 + w + 2; z++) {
                if (Math.hypot(x - x0, z - z0) > w + 0.9 * Rand.patch(salt + 5, x, z, 2.5)) continue;
                for (int y = ceiling(x, z); y <= Math.max(roof(x, z), g.top(x, z)) + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
            }
        }
    }

    /**
     * The way in: from the room outwards along (dx, dz), rising half a block every {@code run} blocks until it meets
     * the ground outside.
     *
     * @return {x, y, z} of the first floor block in the open
     */
    int[] way(double dx, double dz, double half, int tall, double run, Paint ground, Paint wall, String slab) {
        double l = Math.hypot(dx, dz);
        dx /= l;
        dz /= l;
        int[] end = {cx, floor, cz};
        for (double s = r - 3; s < r + 60; s += 0.5) {
            double h = floor + Math.max(0, s - r + 1) / run * 0.5;
            int mx = (int) Math.floor(cx + 0.5 + dx * s), mz = (int) Math.floor(cz + 0.5 + dz * s);
            int top = Math.max(g.top(mx, mz), s < r + 8 ? roof(mx, mz) : 0);
            int y = (int) Math.floor(h);
            boolean step = h - y >= 0.5;
            if (s > r + 2 && y >= g.top(mx, mz) && roof(mx, mz) <= g.top(mx, mz)) break;
            end = new int[]{mx, y, mz};
            for (double w = -half - 1.5; w <= half + 1.5; w += 0.5) {
                int x = (int) Math.floor(cx + 0.5 + dx * s - dz * w), z = (int) Math.floor(cz + 0.5 + dz * s + dx * w);
                if (s < r + 1 && inside(x, z)) continue;
                double edge = Math.abs(w) - half;
                int roofAt = Math.max(g.top(x, z), roof(x, z));
                if (edge > 0) {                                            // walls: only where nothing was cut yet
                    for (int k = y - 1; k <= Math.min(y + tall + 1, roofAt); k++) if (!cut(x, k, z)) plan.set(x, k, z, BlockSpec.of(wall.at(x, k, z, 1)));
                    continue;
                }
                int clear = y + tall - (int) Math.round(2.2 * Math.pow(Math.abs(w) / half, 2));
                plan.set(x, y - 1, z, BlockSpec.of(wall.at(x, y - 1, z, 1)));
                plan.set(x, y, z, BlockSpec.of(ground.at(x, y, z, 1)));
                for (int k = y + 1; k <= clear; k++) plan.set(x, k, z, BlockSpec.AIR);
                if (step) plan.set(x, y + 1, z, BlockSpec.of(slab, "type=bottom"));
                if (roofAt > clear + 1) for (int k = clear + 1; k <= clear + 2; k++) if (!cut(x, k, z)) plan.set(x, k, z, BlockSpec.of(wall.at(x, k, z, 1)));
                if (roofAt <= clear + 1) for (int k = clear + 1; k <= top + 1; k++) plan.set(x, k, z, BlockSpec.AIR);
            }
        }
        return end;
    }

    private boolean cut(int x, int y, int z) {
        BlockSpec b = plan.get(x, y, z);
        return b != null && b.isAir();
    }

    /** Hangs something from the vault, {@code len} blocks long: all of {@code of}, the last one {@code tip}. */
    void hang(int x, int z, int len, BlockSpec of, BlockSpec tip) {
        int c = ceiling(x, z);
        if (!inside(x, z) || !cut(x, c, z) || cut(x, c + 1, z)) return;
        for (int i = 0; i < len; i++) plan.set(x, c - i, z, i == len - 1 ? tip : of);
    }

    /** Light without a lamp to see: a boss's den must be readable, whatever the hour. */
    void glow(int every, int level) {
        for (int x = cx - (int) r; x <= cx + r; x += every) {
            for (int z = cz - (int) r; z <= cz + r; z += every) {
                if (share(x, z) < 0.92 && cut(x, floor + 4, z)) plan.set(x, floor + 4, z, BlockSpec.of("LIGHT", "level=" + level));
            }
        }
    }

    void anchors(double entryX, double entryZ, double viewBack) {
        double l = Math.hypot(entryX - cx, entryZ - cz), dx = (entryX - cx) / l, dz = (entryZ - cz) / l;
        float in = gg.resona.zone.build.kit.Props.yaw(-dx, -dz), out = gg.resona.zone.build.kit.Props.yaw(dx, dz);
        plan.anchor(new BlockPlan.Anchor("boss", cx + 0.5, floor + 1, cz + 0.5, out, 0));
        plan.anchor(new BlockPlan.Anchor("entry", cx + 0.5 + dx * (r - 3), floor + 1, cz + 0.5 + dz * (r - 3), in, 0));
        double vx = cx + dx * viewBack, vz = cz + dz * viewBack;
        plan.anchor(new BlockPlan.Anchor("door", vx, g.top((int) Math.floor(vx), (int) Math.floor(vz)) + 1, vz, in, 0));
    }

    /** One of these by a smooth patch, darkest first. */
    static String blend(long salt, double x, double y, double z, double scale, String... of) {
        double p = (Rand.patch(salt, x, y, z, scale) + 1) / 2 + (Rand.u(salt + 1, (int) x, (int) y, (int) z) - 0.5) * 0.12;
        return of[(int) Math.clamp(p * of.length, 0, of.length - 1)];
    }
}
