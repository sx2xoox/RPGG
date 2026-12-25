package gg.resona.dungeon.layout;

/**
 * Room archetypes of a rift. Sizes are interior half extents (a room spans {@code centre ± half} inside its walls)
 * and the interior height (air from floor+1 to floor+height; the ceiling sits one higher).
 */
public enum RoomType {
    /** Entry chamber: exit stone, respawn points. No enemies. */
    START(7, 7, 6, false),
    /** Arena: sealed doors, two or three waves. */
    COMBAT(9, 9, 8, true),
    /** Long colonnade hall on the main path, one ambush wave. Long axis follows the path. */
    CORRIDOR(4, 12, 6, true),
    /** Dead-end vault behind the elite room: one reward chest. */
    TREASURE(6, 6, 6, false),
    /** Lever room: pull four levers in the order shown above the entry. */
    PUZZLE(7, 7, 7, false),
    /** Champion pack in a heavy hall. Branch room. */
    ELITE(9, 9, 9, true),
    /** Guardian arena. Locked until the rift meter is full. */
    BOSS(19, 19, 16, true);

    public final int halfX;
    public final int halfZ;
    public final int height;
    public final boolean combat;

    RoomType(int halfX, int halfZ, int height, boolean combat) {
        this.halfX = halfX;
        this.halfZ = halfZ;
        this.height = height;
        this.combat = combat;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
