package gg.resona.activity;

import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.HubPlanner;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The activity sites inside the generated hub (Lumen Harbor) stand on open ground of the hub plan: every checkpoint of
 * a race in {@code lumen_harbor}, the straight line between consecutive checkpoints, the race start and the commission
 * board. The hub is rebuilt from {@link HubPlanner}, so a moved house or stall that lands on a course fails here
 * instead of trapping a runner in a wall (docs/modules/diversity_activities.md §3, §6).
 */
class LumenActivitySitesTest {

    private static final Path RES = Path.of("src/main/resources");
    /** Low cover a runner walks through or steps over. */
    private static final List<String> SOFT = List.of("FLOWER", "SHORT_GRASS", "TALL_GRASS", "FERN", "TULIP", "DAISY", "POPPY", "ORCHID", "ALLIUM",
            "BLUET", "DANDELION", "PEONY", "ROSE", "LILAC", "PETALS", "LEAF_LITTER", "BUSH", "CARPET", "PRESSURE_PLATE",
            "BUTTON", "TORCH", "RAIL", "SNOW", "WILDFLOWERS", "FIREFLY");
    private static final java.util.Set<String> EMPTY = java.util.Set.of("AIR", "CAVE_AIR", "VOID_AIR", "LIGHT");

    private static final Map<Long, List<String>> feet = new HashMap<>();   // (x, z) -> blocks at dy 1..3
    private static final Map<Long, Boolean> water = new HashMap<>();
    private static int cx, cz;

    @BeforeAll
    static void plan() throws Exception {
        YamlConfiguration zone = yaml(RES.resolve("modules/zone.yml"));
        List<?> center = zone.getList("hub.center", List.of(0, 0));
        cx = ((Number) center.get(0)).intValue();
        cz = ((Number) center.get(1)).intValue();
        int base = 64;
        BlockPlan p = HubPlanner.plan(cx, base, cz, -64, 320);
        for (Map.Entry<Long, BlockSpec> e : p.cells().entrySet()) {
            int dy = BlockPlan.keyY(e.getKey()) - base;
            long k = key(BlockPlan.keyX(e.getKey()), BlockPlan.keyZ(e.getKey()));
            String m = e.getValue().material();
            if (m.contains("WATER") && dy <= 1) water.put(k, true);
            if (dy >= 1 && dy <= 3) feet.computeIfAbsent(k, x -> new ArrayList<>()).add(dy + ":" + m);
        }
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static YamlConfiguration yaml(Path f) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
        return y;
    }

    /** A solid block where a runner's feet or head go (dy 1..maxDy), or water; null when open. */
    private static String blocked(int x, int z, int maxDy) {
        long k = key(x, z);
        if (water.containsKey(k)) return "water";
        for (String s : feet.getOrDefault(k, List.of())) {
            int dy = Integer.parseInt(s.substring(0, 1));
            String m = s.substring(2);
            if (dy > maxDy || EMPTY.contains(m) || SOFT.stream().anyMatch(m::contains)) continue;
            if (dy == 1 && m.contains("SLAB")) continue;
            return s;
        }
        return null;
    }

    private static double[] point(ConfigurationSection s, Map<String, double[]> pois) {
        if (s.contains("poi")) {
            double[] at = pois.get(s.getString("poi"));
            List<?> off = s.getList("offset", List.of(0, 0));
            return new double[]{at[0] + ((Number) off.get(0)).doubleValue(), at[1] + ((Number) off.get(1)).doubleValue()};
        }
        List<?> at = s.getList("at");
        return new double[]{((Number) at.get(0)).doubleValue(), ((Number) at.get(1)).doubleValue()};
    }

    @Test
    void harbourRacesRunOnOpenGround() throws Exception {
        Map<String, double[]> pois = new HashMap<>();
        YamlConfiguration lm = yaml(RES.resolve("content/points_of_interest/landmarks.yml"));
        for (String id : lm.getKeys(false)) {
            List<?> loc = lm.getList(id + ".location");
            if (loc != null && loc.size() >= 2) pois.put(id, new double[]{((Number) loc.get(0)).doubleValue(), ((Number) loc.get(1)).doubleValue()});
        }
        int courses = 0;
        try (var files = Files.list(RES.resolve("content/races"))) {
            for (Path f : files.filter(x -> x.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = yaml(f);
                for (String id : y.getKeys(false)) {
                    ConfigurationSection r = y.getConfigurationSection(id);
                    if (r == null || !"lumen_harbor".equals(r.getString("zone"))) continue;
                    courses++;
                    List<double[]> pts = new ArrayList<>();
                    pts.add(point(r.getConfigurationSection("start"), pois));
                    for (Map<?, ?> m : r.getMapList("checkpoints")) {
                        YamlConfiguration c = new YamlConfiguration();
                        m.forEach((k, v) -> c.set(String.valueOf(k), v));
                        pts.add(point(c, pois));
                    }
                    List<String> bad = new ArrayList<>();
                    for (int i = 0; i < pts.size(); i++) {
                        double[] p = pts.get(i);
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                int x = (int) Math.floor(p[0]) + dx, z = (int) Math.floor(p[1]) + dz;
                                String b = blocked(x, z, 2);
                                if (b != null) bad.add("point " + i + " (" + x + ", " + z + "): " + b);
                            }
                        }
                        if (i == 0) continue;
                        double[] a = pts.get(i - 1);
                        int n = (int) (Math.hypot(p[0] - a[0], p[1] - a[1]) * 2) + 1;
                        for (int s = 0; s <= n; s++) {
                            int x = (int) Math.floor(a[0] + (p[0] - a[0]) * s / n), z = (int) Math.floor(a[1] + (p[1] - a[1]) * s / n);
                            String b = blocked(x, z, 2);
                            if (b != null) bad.add("leg " + (i - 1) + "->" + i + " (" + x + ", " + z + "): " + b);
                        }
                    }
                    assertTrue(bad.isEmpty(), id + " crosses the hub's buildings: " + bad);
                }
            }
        }
        assertTrue(courses >= 1, "a harbour race");
    }

    @Test
    void commissionBoardStandsOnOpenGround() throws Exception {
        YamlConfiguration a = yaml(RES.resolve("modules/activity.yml"));
        assertFalse(a.getString("commissions.board.world", "").length() > 0, "board in the hub world");
        int x = (int) Math.floor(a.getDouble("commissions.board.x")), z = (int) Math.floor(a.getDouble("commissions.board.z"));
        List<String> bad = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                String b = blocked(x + dx, z + dz, 3);
                if (b != null) bad.add("(" + (x + dx) + ", " + (z + dz) + "): " + b);
            }
        }
        // the reader stands three blocks in front of the face
        double yaw = Math.toRadians(a.getDouble("commissions.board.yaw"));
        int rx = (int) Math.floor(a.getDouble("commissions.board.x") - Math.sin(yaw) * 3);
        int rz = (int) Math.floor(a.getDouble("commissions.board.z") + Math.cos(yaw) * 3);
        String b = blocked(rx, rz, 2);
        if (b != null) bad.add("reader spot (" + rx + ", " + rz + "): " + b);
        assertTrue(bad.isEmpty(), "commission board site is not open: " + bad);
    }
}
