package gg.resona.zone.terrain;

import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Immutable, validated view of {@code world/layout.yml} — the single source of truth of the generated continent
 * (docs/WORLD.md). Parsed once at start; every terrain, biome and zone function is a pure function of this object
 * and {@link TerrainModel#VERSION}.
 */
public final class WorldLayout {

    public record Island(String id, double x, double z, double rx, double rz, double baseY, String style) {
    }

    public record Coast(double warpAmp, double warpScale, double detailAmp, double detailScale, double[] points,
                        List<Island> islands) {
    }

    public record Crater(double cx, double cz, double warpAmp, double warpScale, double floorR, double wallR,
                         double crestR, double claimR, double outerR, double floorY, double crestY, int[] ledges,
                         double lowAngle, double lowWidth, double lowCrestY) {
    }

    public record Carve(double floor0, double floor1, double halfWidth, double wall) {
    }

    public record Spine(double[] points, double weight, double claim, Carve carve) {
    }

    public record Seed(double x, double z, double w) {
    }

    public record Region(String id, int index, List<Seed> seeds, List<Spine> spines, double maxRadius, double belt,
                         boolean crater, boolean sky) {
    }

    public record SkyIsland(String id, double x, double z, double radius, double topY, double depth, String role) {
    }

    public record Link(String a, String b, String type) {
    }

    public record River(String id, double[] points, double width0, double width1, int[] gorge, int[] falls) {
    }

    public record Lake(String id, double x, double z, double rx, double rz, int waterY, boolean frozen) {
    }

    public record Road(String id, String cls, double[] points) {
        public double width() {
            return switch (cls) {
                case "highway" -> 5;
                case "road" -> 3;
                default -> 2;
            };
        }
    }

    public record Site(String id, String kind, String region, double x, double z, double radius, String plateau,
                       Double y, double facing, boolean waterOk, String poi) {
    }

    public record Waystone(String id, String region, double x, double z) {
    }

    public final int version;
    public final long seed;
    public final int seaLevel;
    public final int minX, minZ, maxX, maxZ;
    public final Coast coast;
    public final Crater crater;
    public final List<Region> regions;
    public final double skyMinY;
    public final List<SkyIsland> skyIslands;
    public final List<Link> links;
    public final List<River> rivers;
    public final List<Lake> lakes;
    public final List<Road> roads;
    public final List<Site> sites;
    public final List<Waystone> waystones;
    /** SHA-256 of the raw layout text: stored with built state so a changed layout is detected. */
    public final String hash;

    private WorldLayout(Map<String, Object> m, String hash) {
        this.hash = hash;
        version = num(m, "version").intValue();
        seed = num(m, "seed").longValue();
        seaLevel = num(m, "sea_level").intValue();
        Map<String, Object> b = map(m, "bounds");
        double[] mn = pair(b.get("min")), mx = pair(b.get("max"));
        minX = (int) mn[0];
        minZ = (int) mn[1];
        maxX = (int) mx[0];
        maxZ = (int) mx[1];

        Map<String, Object> c = map(m, "coast");
        Map<String, Object> w = map(c, "warp");
        List<Island> isl = new ArrayList<>();
        for (Map<String, Object> i : maps(c.get("islands"))) {
            double[] at = pair(i.get("at")), r = pair(i.get("radius"));
            isl.add(new Island(str(i, "id"), at[0], at[1], r[0], r[1], num(i, "base_y").doubleValue(), str(i, "style")));
        }
        coast = new Coast(num(w, "amplitude").doubleValue(), num(w, "scale").doubleValue(),
                num(w, "detail_amplitude").doubleValue(), num(w, "detail_scale").doubleValue(), flat(c.get("points")),
                List.copyOf(isl));

        Map<String, Object> k = map(m, "crater");
        double[] cc = pair(k.get("center"));
        Map<String, Object> kw = map(k, "warp");
        Map<String, Object> low = map(k, "low_side");
        List<?> led = (List<?>) k.get("ledges");
        int[] ledges = new int[led.size()];
        for (int i = 0; i < ledges.length; i++) ledges[i] = ((Number) led.get(i)).intValue();
        crater = new Crater(cc[0], cc[1], num(kw, "amplitude").doubleValue(), num(kw, "scale").doubleValue(),
                d(k, "floor_radius"), d(k, "wall_radius"), d(k, "crest_radius"),
                k.containsKey("claim_radius") ? d(k, "claim_radius") : d(k, "crest_radius"), d(k, "outer_radius"),
                d(k, "floor_y"), d(k, "crest_y"), ledges, d(low, "angle"), d(low, "width"), d(low, "crest_y"));

        List<Region> regs = new ArrayList<>();
        Map<String, Object> rm = map(m, "regions");
        int idx = 0;
        for (Map.Entry<String, Object> e : rm.entrySet()) {
            @SuppressWarnings("unchecked") Map<String, Object> r = (Map<String, Object>) e.getValue();
            List<Seed> seeds = new ArrayList<>();
            if (r.get("seeds") instanceof List<?> sl) {
                for (Object o : sl) {
                    List<?> t = (List<?>) o;
                    seeds.add(new Seed(((Number) t.get(0)).doubleValue(), ((Number) t.get(1)).doubleValue(),
                            ((Number) t.get(2)).doubleValue()));
                }
            }
            List<Spine> spines = new ArrayList<>();
            for (Map<String, Object> s : maps(r.get("spines"))) {
                Carve carve = null;
                if (s.get("carve") instanceof Map<?, ?> cv) {
                    @SuppressWarnings("unchecked") Map<String, Object> cvm = (Map<String, Object>) cv;
                    double[] fl = pair(cvm.get("floor"));
                    carve = new Carve(fl[0], fl[1], d(cvm, "half_width"), d(cvm, "wall"));
                }
                spines.add(new Spine(flat(s.get("points")), d(s, "weight"),
                        s.containsKey("claim") ? d(s, "claim") : 0, carve));
            }
            regs.add(new Region(e.getKey(), idx++, List.copyOf(seeds), List.copyOf(spines),
                    r.containsKey("max_radius") ? d(r, "max_radius") : 0, r.containsKey("belt") ? d(r, "belt") : 70,
                    Boolean.TRUE.equals(r.get("crater")), Boolean.TRUE.equals(r.get("sky"))));
        }
        regions = List.copyOf(regs);

        Map<String, Object> sk = map(m, "sky_islands");
        skyMinY = d(sk, "min_y");
        List<SkyIsland> si = new ArrayList<>();
        for (Map<String, Object> i : maps(sk.get("islands"))) {
            double[] at = pair(i.get("at"));
            si.add(new SkyIsland(str(i, "id"), at[0], at[1], d(i, "radius"), d(i, "top_y"), d(i, "depth"),
                    i.containsKey("role") ? str(i, "role") : ""));
        }
        skyIslands = List.copyOf(si);
        List<Link> ln = new ArrayList<>();
        if (sk.get("links") instanceof List<?> ll) {
            for (Object o : ll) {
                List<?> t = (List<?>) o;
                ln.add(new Link(String.valueOf(t.get(0)), String.valueOf(t.get(1)), String.valueOf(t.get(2))));
            }
        }
        links = List.copyOf(ln);

        List<River> rv = new ArrayList<>();
        for (Map<String, Object> r : maps(m.get("rivers"))) {
            double[] wd = pair(r.get("width"));
            rv.add(new River(str(r, "id"), flat(r.get("points")), wd[0], wd[1], ints(r.get("gorge")), ints(r.get("falls"))));
        }
        rivers = List.copyOf(rv);
        List<Lake> lk = new ArrayList<>();
        for (Map<String, Object> r : maps(m.get("lakes"))) {
            double[] at = pair(r.get("at")), rad = pair(r.get("radius"));
            lk.add(new Lake(str(r, "id"), at[0], at[1], rad[0], rad[1], num(r, "water_y").intValue(),
                    Boolean.TRUE.equals(r.get("frozen"))));
        }
        lakes = List.copyOf(lk);
        List<Road> rd = new ArrayList<>();
        for (Map<String, Object> r : maps(m.get("roads"))) rd.add(new Road(str(r, "id"), str(r, "class"), flat(r.get("points"))));
        roads = List.copyOf(rd);
        List<Site> st = new ArrayList<>();
        for (Map<String, Object> r : maps(m.get("sites"))) {
            double[] at = pair(r.get("at"));
            st.add(new Site(str(r, "id"), str(r, "kind"), str(r, "region"), at[0], at[1], d(r, "radius"),
                    r.containsKey("plateau") ? str(r, "plateau") : "auto",
                    r.get("y") instanceof Number n ? n.doubleValue() : null,
                    r.get("facing") instanceof Number f ? f.doubleValue() : 0,
                    Boolean.TRUE.equals(r.get("water_ok")), r.containsKey("poi") ? str(r, "poi") : null));
        }
        sites = List.copyOf(st);
        List<Waystone> ws = new ArrayList<>();
        for (Map<String, Object> r : maps(m.get("waystones"))) {
            double[] at = pair(r.get("at"));
            ws.add(new Waystone(str(r, "id"), str(r, "region"), at[0], at[1]));
        }
        waystones = List.copyOf(ws);
        validate();
    }

    private void validate() {
        if (coast.points.length < 6) throw new IllegalArgumentException("layout: coast needs at least 3 points");
        if (maxX <= minX || maxZ <= minZ) throw new IllegalArgumentException("layout: empty bounds");
        for (Site s : sites) {
            if (region(s.region) == null) throw new IllegalArgumentException("layout: site " + s.id + " has unknown region " + s.region);
        }
        for (Link l : links) {
            if (island(l.a) == null || island(l.b) == null) throw new IllegalArgumentException("layout: link " + l + " names an unknown island");
        }
    }

    public Region region(String id) {
        for (Region r : regions) if (r.id.equals(id)) return r;
        return null;
    }

    public SkyIsland island(String id) {
        for (SkyIsland i : skyIslands) if (i.id.equals(id)) return i;
        return null;
    }

    public Site site(String id) {
        for (Site s : sites) if (s.id.equals(id)) return s;
        return null;
    }

    // ------------------------------------------------------------------ loading

    /** Loads the bundled layout ({@code /world/layout.yml} on the classpath). */
    public static WorldLayout bundled() {
        try (InputStream in = WorldLayout.class.getResourceAsStream("/world/layout.yml")) {
            if (in == null) throw new IllegalStateException("world/layout.yml missing from the plugin jar");
            return parse(in);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read world/layout.yml", e);
        }
    }

    public static WorldLayout parse(InputStream in) throws IOException {
        byte[] raw = in.readAllBytes();
        String hash;
        try {
            hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw)).substring(0, 16);
        } catch (Exception e) {
            hash = Integer.toHexString(java.util.Arrays.hashCode(raw));
        }
        Map<String, Object> m = new Yaml().load(new InputStreamReader(new java.io.ByteArrayInputStream(raw), StandardCharsets.UTF_8));
        return new WorldLayout(m, hash);
    }

    // ------------------------------------------------------------------ yaml helpers

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Map<String, Object> m, String k) {
        Object o = m.get(k);
        if (!(o instanceof Map<?, ?>)) throw new IllegalArgumentException("layout: '" + k + "' must be a map");
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> maps(Object o) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (o instanceof List<?> l) for (Object e : l) if (e instanceof Map<?, ?> mm) out.add((Map<String, Object>) mm);
        return out;
    }

    private static Number num(Map<String, Object> m, String k) {
        if (!(m.get(k) instanceof Number n)) throw new IllegalArgumentException("layout: '" + k + "' must be a number (" + m + ")");
        return n;
    }

    private static double d(Map<String, Object> m, String k) {
        return num(m, k).doubleValue();
    }

    private static String str(Map<String, Object> m, String k) {
        Object o = m.get(k);
        if (o == null) throw new IllegalArgumentException("layout: '" + k + "' missing in " + m);
        return String.valueOf(o);
    }

    private static double[] pair(Object o) {
        List<?> l = (List<?>) o;
        return new double[]{((Number) l.get(0)).doubleValue(), ((Number) l.get(1)).doubleValue()};
    }

    private static double[] flat(Object o) {
        List<?> l = (List<?>) o;
        double[] r = new double[l.size() * 2];
        for (int i = 0; i < l.size(); i++) {
            double[] p = pair(l.get(i));
            r[i * 2] = p[0];
            r[i * 2 + 1] = p[1];
        }
        return r;
    }

    private static int[] ints(Object o) {
        if (!(o instanceof List<?> l)) return new int[0];
        int[] r = new int[l.size()];
        for (int i = 0; i < r.length; i++) r[i] = ((Number) l.get(i)).intValue();
        return r;
    }
}
