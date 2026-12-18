package gg.resona.zone.build.belfry;

import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Fallen Belfry's sky islands as plans see them (docs/WORLD.md §3.8): the walkable top and the underside of every
 * column straight from the terrain model, the islands and the generated debris islets with their real centres, and the
 * route a link takes from island to island through its islets (bridges are laid along it). Not thread-safe (one per
 * plan); caches columns. Samples at integer column coordinates, as the chunk generator does.
 */
public final class Sky {

    public static final int NONE = Integer.MIN_VALUE;

    /** A sky island or debris islet: centre, nominal radius, top, underside depth. */
    public record Isle(int index, String id, double x, double z, double r, double top, double depth, boolean debris) {
    }

    private final TerrainModel model;
    private final TerrainModel.Column col = new TerrainModel.Column();
    private final Map<Long, int[]> cache = new HashMap<>();   // {top, bottom, isle}
    private final List<Isle> isles = new ArrayList<>();
    private final Map<String, Isle> byId = new HashMap<>();

    public Sky(TerrainModel model) {
        this.model = model;
        for (int i = 0; i < model.skyIslandCount(); i++) {
            double[] s = model.skyIslandShape(i);
            Isle is = new Isle(i, model.skyIslandId(i), s[0], s[1], s[2], s[3], s[4], model.skyIslandIsDebris(i));
            isles.add(is);
            byId.put(is.id(), is);
        }
    }

    public TerrainModel model() {
        return model;
    }

    private int[] col(int x, int z) {
        long k = ((long) x << 32) ^ (z & 0xffffffffL);
        int[] c = cache.get(k);
        if (c != null) return c;
        model.sample(x, z, col);
        c = Double.isNaN(col.skyTop) ? new int[]{NONE, NONE, -1}
                : new int[]{(int) Math.floor(col.skyTop), (int) Math.ceil(col.skyBottom), col.skyIsland};
        cache.put(k, c);
        return c;
    }

    /** Top solid block of the island over this column, or {@link #NONE}. */
    public int top(int x, int z) {
        return col(x, z)[0];
    }

    /** Lowest solid block of the island's underside, or {@link #NONE}. */
    public int bottom(int x, int z) {
        return col(x, z)[1];
    }

    /** Island id over this column, or null. */
    public String isle(int x, int z) {
        int i = col(x, z)[2];
        return i < 0 ? null : isles.get(i).id();
    }

    public boolean on(int x, int z, String id) {
        return id.equals(isle(x, z));
    }

    public Isle isle(String id) {
        return byId.get(id);
    }

    public List<Isle> isles() {
        return isles;
    }

    /** The islets of the link {@code a → b} in order from {@code a} (layout links name them debris_a_k). */
    public List<Isle> route(String a, String b) {
        List<Isle> out = new ArrayList<>();
        out.add(byId.get(a));
        for (int k = 1; ; k++) {
            Isle d = byId.get("debris_" + a + "_" + k);
            if (d == null) break;
            out.add(d);
        }
        out.add(byId.get(b));
        return out;
    }

    /**
     * A bridge foot on {@code from} toward a point: walks out from the island centre toward (tx, tz) to the last column
     * of that island, then back in by {@code inset} blocks. Returns {x, z, top} (block coordinates of that column).
     */
    public int[] edge(Isle from, double tx, double tz, double inset) {
        double dx = tx - from.x(), dz = tz - from.z(), len = Math.hypot(dx, dz);
        dx /= len;
        dz /= len;
        double last = 0;
        for (double r = 0; r < from.r() * 1.5; r += 0.5) {
            int x = (int) Math.floor(from.x() + dx * r), z = (int) Math.floor(from.z() + dz * r);
            if (!from.id().equals(isle(x, z))) break;
            last = r;
        }
        double r = Math.max(0, last - inset);
        int x = (int) Math.floor(from.x() + dx * r), z = (int) Math.floor(from.z() + dz * r);
        return new int[]{x, z, top(x, z)};
    }

    /** Distance from the island's centre to its last column along a bearing (degrees, 0 = east, 90 = south). */
    public double reach(Isle is, double bearingDeg) {
        double dx = Math.cos(Math.toRadians(bearingDeg)), dz = Math.sin(Math.toRadians(bearingDeg));
        double last = 0;
        for (double r = 0; r < is.r() * 1.5; r += 0.5) {
            if (!is.id().equals(isle((int) Math.floor(is.x() + dx * r), (int) Math.floor(is.z() + dz * r)))) break;
            last = r;
        }
        return last;
    }

    /** Layout link type between two islands ("chain", "stone", "steps") or null. */
    public static String linkType(WorldLayout layout, String a, String b) {
        for (WorldLayout.Link l : layout.links) if (l.a().equals(a) && l.b().equals(b)) return l.type();
        return null;
    }
}
