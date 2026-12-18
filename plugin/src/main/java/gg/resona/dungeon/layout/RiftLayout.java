package gg.resona.dungeon.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A generated rift: rooms on a grid, connected by straight passages. Block coordinates are relative to the layout
 * origin; the floor of every room and passage is at local y = 0.
 */
public final class RiftLayout {

    /**
     * @param index  position in {@link #rooms()}
     * @param gx     grid column
     * @param gz     grid row
     * @param cx     block x of the centre
     * @param cz     block z of the centre
     * @param halfX  interior half extent along x (walls at {@code cx ± (halfX + 1)})
     * @param halfZ  interior half extent along z
     * @param height interior height
     * @param depth  order on the main path (0 = start), -1 for branch rooms
     * @param parent room this one was reached from, -1 for the start
     * @param doors  connected sides → neighbour room index
     */
    public record Room(int index, RoomType type, int gx, int gz, int cx, int cz, int halfX, int halfZ, int height,
                       int depth, int parent, Map<Side, Integer> doors) {

        public Room {
            EnumMap<Side, Integer> copy = new EnumMap<>(Side.class);
            copy.putAll(doors);
            doors = Collections.unmodifiableMap(copy);
        }

        public int minX() {
            return cx - halfX - 1;
        }

        public int maxX() {
            return cx + halfX + 1;
        }

        public int minZ() {
            return cz - halfZ - 1;
        }

        public int maxZ() {
            return cz + halfZ + 1;
        }

        /** Half extent of the wall this side's door is in, measured along the wall. */
        public int wallHalf(Side s) {
            return s.alongX() ? halfZ : halfX;
        }

        /** Distance from the centre to the wall line on a side. */
        public int wallOffset(Side s) {
            return (s.alongX() ? halfX : halfZ) + 1;
        }

        public boolean onMainPath() {
            return depth >= 0;
        }

        public boolean containsInterior(double x, double z) {
            return x >= cx - halfX && x < cx + halfX + 1 && z >= cz - halfZ && z < cz + halfZ + 1;
        }
    }

    /**
     * Straight 3-wide passage. {@code (x0, z0)..(x1, z1)} is the inclusive interior rectangle (the walls run one block
     * outside it on the long sides).
     */
    public record Passage(int from, int to, Side side, int x0, int z0, int x1, int z1) {

        public int length() {
            return side.alongX() ? x1 - x0 + 1 : z1 - z0 + 1;
        }
    }

    private final long seed;
    private final LayoutSpec spec;
    private final List<Room> rooms;
    private final List<Passage> passages;
    private final boolean fallback;

    RiftLayout(long seed, LayoutSpec spec, List<Room> rooms, List<Passage> passages, boolean fallback) {
        this.seed = seed;
        this.spec = spec;
        this.rooms = List.copyOf(rooms);
        this.passages = List.copyOf(passages);
        this.fallback = fallback;
    }

    public long seed() {
        return seed;
    }

    public LayoutSpec spec() {
        return spec;
    }

    public List<Room> rooms() {
        return rooms;
    }

    public Room room(int index) {
        return rooms.get(index);
    }

    public List<Passage> passages() {
        return passages;
    }

    /** True when every random attempt failed and the straight fallback was used. */
    public boolean fallback() {
        return fallback;
    }

    public Room start() {
        return rooms.getFirst();
    }

    public Room boss() {
        for (Room r : rooms) if (r.type() == RoomType.BOSS) return r;
        throw new IllegalStateException("layout without boss room");
    }

    /** Main path rooms in order from start to boss. */
    public List<Room> mainPath() {
        List<Room> out = new ArrayList<>();
        for (Room r : rooms) if (r.onMainPath()) out.add(r);
        out.sort((a, b) -> Integer.compare(a.depth(), b.depth()));
        return out;
    }

    /** Inclusive block bounds {minX, minZ, maxX, maxZ} of every wall. */
    public int[] bounds() {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Room r : rooms) {
            minX = Math.min(minX, r.minX());
            minZ = Math.min(minZ, r.minZ());
            maxX = Math.max(maxX, r.maxX());
            maxZ = Math.max(maxZ, r.maxZ());
        }
        return new int[]{minX, minZ, maxX, maxZ};
    }

    /** Index of the room whose interior contains the point, or -1. */
    public int roomAt(double x, double z) {
        for (Room r : rooms) if (r.containsInterior(x, z)) return r.index();
        return -1;
    }
}
