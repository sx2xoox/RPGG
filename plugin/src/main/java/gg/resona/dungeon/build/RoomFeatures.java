package gg.resona.dungeon.build;

import gg.resona.dungeon.layout.Side;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Gameplay points of a built room, in layout coordinates ({@code {x, y, z}} with y the standing height above the
 * floor). Filled by {@link RiftBuilder}.
 */
public final class RoomFeatures {

    public final int room;
    /** Enemy spawn points. */
    public final List<int[]> spawns = new ArrayList<>();
    /** Player respawn points (start room). */
    public final List<int[]> respawns = new ArrayList<>();
    /** Door opening cells by side (3 wide, 4 high) and the cell one step inside the room for each. */
    public final Map<Side, List<int[]>> doorCells = new EnumMap<>(Side.class);
    /** Lever block positions; index = colour index in the palette's PUZZLE list. */
    public final List<int[]> levers = new ArrayList<>();
    /** Pull order of the levers (indices into {@link #levers}). */
    public int[] leverOrder = new int[0];
    public int[] center;
    /** Exit stone block (start room). */
    public int[] exit;
    /** Reward chest block (treasure room) or where the puzzle chest appears. */
    public int[] chest;
    /** Facing of the chest. */
    public Side chestFacing = Side.SOUTH;
    /** Guardian spawn (boss room). */
    public int[] guardian;

    public RoomFeatures(int room) {
        this.room = room;
    }
}
