package gg.resona.zone.worldgen;

import java.util.Locale;

/** Horizontal direction used by planners and state rotation. */
public enum Dir {
    NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

    public final int dx;
    public final int dz;

    Dir(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Dir cw(int steps) {
        return values()[Math.floorMod(ordinal() + steps, 4)];
    }

    public Dir opposite() {
        return cw(2);
    }

    /** Minecraft yaw looking along this direction. */
    public float yaw() {
        return switch (this) {
            case SOUTH -> 0;
            case WEST -> 90;
            case NORTH -> 180;
            case EAST -> -90;
        };
    }

    public static Dir parse(String s) {
        return valueOf(s.toUpperCase(Locale.ROOT));
    }

    /** Dominant horizontal direction of a vector (ties resolve to the z axis). */
    public static Dir of(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) return dx > 0 ? EAST : WEST;
        return dz > 0 ? SOUTH : NORTH;
    }
}
