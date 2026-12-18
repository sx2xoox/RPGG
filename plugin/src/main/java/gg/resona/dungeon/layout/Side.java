package gg.resona.dungeon.layout;

/** Compass side of a room on the layout grid. North is -z, as in Minecraft. */
public enum Side {
    NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

    public final int dx;
    public final int dz;

    Side(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public Side opposite() {
        return values()[(ordinal() + 2) % 4];
    }

    public Side clockwise() {
        return values()[(ordinal() + 1) % 4];
    }

    public Side counterClockwise() {
        return values()[(ordinal() + 3) % 4];
    }

    /** True for EAST/WEST: the side's wall runs along z and its passage along x. */
    public boolean alongX() {
        return dx != 0;
    }

    /** Minecraft block-state facing name ({@code north}, ...). */
    public String facing() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
