package gg.resona.zone.worldgen;

import java.util.Map;

/**
 * Drawing helper over a {@link BlockPlan} with a local origin: all coordinates are relative to {@code (ox, oy, oz)}.
 * Optionally rotated (quarter turns clockwise around the origin) for templates authored facing north.
 */
public final class Canvas {

    private final BlockPlan plan;
    private final int ox;
    private final int oy;
    private final int oz;
    private final int turns;

    public Canvas(BlockPlan plan, int ox, int oy, int oz) {
        this(plan, ox, oy, oz, 0);
    }

    private Canvas(BlockPlan plan, int ox, int oy, int oz, int turns) {
        this.plan = plan;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.turns = Math.floorMod(turns, 4);
    }

    public BlockPlan plan() {
        return plan;
    }

    /**
     * A canvas at local {@code (x, y, z)} whose local north maps to {@code facing}. Templates are drawn as if facing
     * north (front row at z = 0, depth toward +z, x to the east).
     */
    public Canvas facing(int x, int y, int z, Dir facing) {
        int[] w = world(x, z);
        return new Canvas(plan, w[0], oy + y, w[1], turns + facing.ordinal());
    }

    private int[] world(int x, int z) {
        int rx = x, rz = z;
        for (int i = 0; i < turns; i++) {
            int t = rx;
            rx = -rz;
            rz = t;
        }
        return new int[]{ox + rx, oz + rz};
    }

    public int worldX(int x, int z) {
        return world(x, z)[0];
    }

    public int worldZ(int x, int z) {
        return world(x, z)[1];
    }

    public int worldY(int y) {
        return oy + y;
    }

    public Dir rotate(Dir d) {
        return d.cw(turns);
    }

    public void set(int x, int y, int z, BlockSpec b) {
        int[] w = world(x, z);
        plan.set(w[0], oy + y, w[1], rotateState(b));
    }

    public void set(int x, int y, int z, String material) {
        set(x, y, z, BlockSpec.of(material));
    }

    public void set(int x, int y, int z, String material, String state) {
        set(x, y, z, BlockSpec.of(material, state));
    }

    public void setIfAbsent(int x, int y, int z, BlockSpec b) {
        if (get(x, y, z) == null) set(x, y, z, b);
    }

    public BlockSpec get(int x, int y, int z) {
        int[] w = world(x, z);
        return plan.get(w[0], oy + y, w[1]);
    }

    public void clear(int x, int y, int z) {
        int[] w = world(x, z);
        plan.remove(w[0], oy + y, w[1]);
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockSpec b) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(x, y, z, b);
            }
        }
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, String material) {
        fill(x0, y0, z0, x1, y1, z1, BlockSpec.of(material));
    }

    public void anchor(String name, double x, double y, double z, Dir facing) {
        anchor(name, x, y, z, rotate(facing).yaw(), 0);
    }

    /** Anchor at the center of local block {@code (x, y, z)} with an absolute yaw. */
    public void anchor(String name, double x, double y, double z, float yaw, float pitch) {
        double rx = x, rz = z;
        for (int i = 0; i < turns; i++) {
            double t = rx;
            rx = -rz;
            rz = t;
        }
        plan.anchor(new BlockPlan.Anchor(name, ox + rx + 0.5, oy + y, oz + rz + 0.5, yaw, pitch));
    }

    /** Rotates direction-bearing properties by this canvas' turns. */
    BlockSpec rotateState(BlockSpec b) {
        if (turns == 0 || b.state().isEmpty()) return b;
        Map<String, String> p = b.props();
        Map<String, String> out = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, String> e : p.entrySet()) {
            String k = e.getKey(), v = e.getValue();
            switch (k) {
                case "facing" -> out.put(k, rotDir(v));
                case "axis" -> out.put(k, (turns % 2 == 1) ? (v.equals("x") ? "z" : v.equals("z") ? "x" : v) : v);
                case "rotation" -> out.put(k, Integer.toString(Math.floorMod(Integer.parseInt(v) + 4 * turns, 16)));
                case "north", "east", "south", "west" -> out.put(Dir.parse(k).cw(turns).id(), v);
                default -> out.put(k, v);
            }
        }
        return b.withProps(out);
    }

    private String rotDir(String v) {
        return switch (v) {
            case "north", "east", "south", "west" -> Dir.parse(v).cw(turns).id();
            default -> v;
        };
    }
}
