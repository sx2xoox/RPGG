package gg.resona.zone.model;

import java.util.List;

/**
 * Waystone (공명 신전) placement ({@code content/waystones} or the runtime override file).
 *
 * @param x       shrine center block x
 * @param y       floor block y, or {@link Integer#MIN_VALUE} to place on the ground (resolved once at build time)
 * @param facing  direction from the core to the arrival spot (north/east/south/west)
 * @param mapSlot socket on the world-map menu, or -1 (list view only)
 * @param starter activated for every character automatically
 * @param palette zone id whose shrine palette is used, or null for the waystone's own zone
 * @param build   build the shrine procedurally when missing
 */
public record WaystoneDef(String id, String name, String zone, String world, int x, int y, int z, Facing facing,
                          int mapSlot, boolean starter, String palette, boolean build, List<String> description) {

    public static final int GROUND = Integer.MIN_VALUE;

    public WaystoneDef {
        description = List.copyOf(description);
    }

    public boolean onGround() {
        return y == GROUND;
    }

    public enum Facing {
        NORTH(0, -1, 180), EAST(1, 0, -90), SOUTH(0, 1, 0), WEST(-1, 0, 90);

        public final int dx;
        public final int dz;
        /** Minecraft yaw looking along this direction. */
        public final float yaw;

        Facing(int dx, int dz, float yaw) {
            this.dx = dx;
            this.dz = dz;
            this.yaw = yaw;
        }

        public Facing opposite() {
            return values()[(ordinal() + 2) % 4];
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
