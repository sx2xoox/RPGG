package gg.resona.dungeon.layout;

/**
 * Shape of a rift.
 *
 * @param combatRooms arenas on the main path between start and boss (1..8)
 * @param corridors   colonnade halls inserted between arenas (capped at combatRooms - 1)
 * @param elite       add an elite branch
 * @param treasure    add a treasure vault behind the elite room (needs elite)
 * @param puzzle      add a lever room branch
 * @param gap         minimum passage length between facing walls (3..16)
 */
public record LayoutSpec(int combatRooms, int corridors, boolean elite, boolean treasure, boolean puzzle, int gap) {

    public LayoutSpec {
        combatRooms = Math.clamp(combatRooms, 1, 8);
        corridors = Math.clamp(corridors, 0, combatRooms - 1);
        treasure = treasure && elite;
        gap = Math.clamp(gap, 3, 16);
    }

    public static LayoutSpec standard() {
        return new LayoutSpec(4, 2, true, true, true, 6);
    }

    /** Number of rooms the layout will contain. */
    public int roomCount() {
        return 2 + combatRooms + corridors + (elite ? 1 : 0) + (treasure ? 1 : 0) + (puzzle ? 1 : 0);
    }
}
