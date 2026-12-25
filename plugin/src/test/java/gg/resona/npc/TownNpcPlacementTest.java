package gg.resona.npc;

import gg.resona.npc.logic.GroundFinder;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Planners;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The people of the regional towns (content/npcs/town_services.yml) stand on the building plans: every
 * {@code <site>.<anchor>} exists, the final spot has a floor, room for a body and a free block to talk from, and nobody
 * stands inside anybody else (the quest NPCs around the same shrine included).
 */
class TownNpcPlacementTest {
    private static final Path NPCS = Path.of("src/main/resources/content/npcs");
    /** Town of each shrine that NPCs use as their reference. */
    private static final Map<String, String> SHRINE_TOWN = Map.of("fields_wayside", "reedpipe_village",
            "rustwood_gate", "cogvale", "dunes_oasis", "oasis_caravanserai", "tundra_bellward_camp", "bellwarden_camp",
            "mire_ember_ferry", "ember_ferry", "deep_rim", "hanging_village", "belfry_last_landing", "last_landing");

    private record Stand(String npc, String town, double x, int y, double z) {
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyTownNpcHasRoomToStandAndTalk() throws Exception {
        TerrainModel model = new TerrainModel(WorldLayout.bundled());
        Ground ground = new Ground(model);
        Map<String, BlockPlan> plans = new HashMap<>();
        List<String> bad = new ArrayList<>();
        List<Stand> stands = new ArrayList<>();
        List<Path> files;
        try (var s = Files.list(NPCS)) {
            files = s.filter(f -> f.toString().endsWith(".yml")).sorted().toList();
        }
        for (Path f : files) {
            Map<String, Map<String, Object>> npcs = new Yaml().load(Files.readString(f));
            for (var en : npcs.entrySet()) {
                Map<String, Object> loc = (Map<String, Object>) en.getValue().get("location");
                String ref = String.valueOf(loc.get("anchor")), shrine = String.valueOf(loc.get("waystone"));
                List<Number> off = (List<Number>) loc.getOrDefault("offset", List.of(0, 0));
                String town;
                double rx, rz;
                int ry;
                float yaw = Float.NaN;
                if (ref.indexOf('.') > 0) {
                    town = ref.substring(0, ref.indexOf('.'));
                    BlockPlan p = plan(plans, model, town);
                    BlockPlan.Anchor a = p.anchors().get(ref.substring(town.length() + 1));
                    if (a == null) {
                        bad.add(en.getKey() + ": no anchor " + ref + ", has " + p.anchors().keySet());
                        continue;
                    }
                    rx = a.x();
                    rz = a.z();
                    ry = (int) Math.floor(a.y());
                    yaw = a.yaw();
                } else if (SHRINE_TOWN.containsKey(shrine)) {
                    town = SHRINE_TOWN.get(shrine);
                    WorldLayout.Waystone w = model.layout.waystones.stream().filter(s -> s.id().equals(shrine)).findFirst().orElseThrow();
                    rx = w.x() + 0.5;
                    rz = w.z() + 0.5;
                    ry = shrineLevel(plan(plans, model, town), ground, w);
                } else {
                    continue;
                }
                if (loc.get("yaw") instanceof Number n) yaw = n.floatValue();
                BlockPlan p = plan(plans, model, town);
                int x, y, z;
                if (off.size() == 3) {
                    x = (int) Math.floor(rx + off.get(0).doubleValue());
                    y = ry + off.get(1).intValue();
                    z = (int) Math.floor(rz + off.get(2).doubleValue());
                } else {
                    GroundFinder.Spot spot = GroundFinder.find(columns(p, ground),
                            (int) Math.floor(rx + off.get(0).doubleValue()), (int) Math.floor(rz + off.get(1).doubleValue()), ry);
                    if (spot == null) {
                        bad.add(en.getKey() + ": nowhere to stand near " + loc);
                        continue;
                    }
                    x = spot.x();
                    y = spot.y();
                    z = spot.z();
                }
                boolean mine = f.endsWith("town_services.yml");
                double moved = Math.hypot(x + 0.5 - (rx + off.get(0).doubleValue()), z + 0.5 - (rz + off.get(off.size() - 1).doubleValue()));
                if (mine) {
                    if (!floor(at(p, ground, x, y - 1, z))) bad.add(en.getKey() + ": no floor, " + at(p, ground, x, y - 1, z));
                    if (!free(at(p, ground, x, y, z)) || !free(at(p, ground, x, y + 1, z))) bad.add(en.getKey() + ": inside "
                            + at(p, ground, x, y, z) + "/" + at(p, ground, x, y + 1, z));
                    if (moved > 2.5) bad.add(en.getKey() + ": pushed " + moved + " blocks away from " + loc);
                    if (Math.abs(y - ry) > 2) bad.add(en.getKey() + ": on another level, y " + y + " for reference " + ry);
                    if (!free(front(p, ground, x, y, z, yaw))) bad.add(en.getKey() + ": faces " + front(p, ground, x, y, z, yaw));
                }
                for (Stand o : stands) {
                    if (o.town.equals(town) && Math.abs(o.y - y) < 3 && Math.hypot(o.x - x, o.z - z) < 2.5) {
                        bad.add(en.getKey() + " and " + o.npc + " stand together at " + x + "," + y + "," + z);
                    }
                }
                stands.add(new Stand(en.getKey(), town, x, y, z));
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
        for (String town : SHRINE_TOWN.values()) {
            assertTrue(stands.stream().filter(s -> s.town.equals(town)).count() >= 4, "too few people in " + town);
        }
    }

    private static BlockPlan plan(Map<String, BlockPlan> plans, TerrainModel model, String town) {
        return plans.computeIfAbsent(town, t -> {
            BlockPlan p = Planners.get(t).plan(new SiteContext(gg.resona.zone.build.SitePlanner.site(Planners.get(t), model), model, -64, 320));
            p.connect();
            return p;
        });
    }

    /** Eye-level block in front of the NPC (a counter below it is fine). */
    private static String front(BlockPlan p, Ground g, int x, int y, int z, float yaw) {
        double r = Math.toRadians(yaw);
        return at(p, g, (int) Math.floor(x + 0.5 - Math.sin(r)), y + 1, (int) Math.floor(z + 0.5 + Math.cos(r)));
    }

    /** Feet level of the town around its shrine: the most common free level two blocks outside the 7x7 floor. */
    private static int shrineLevel(BlockPlan p, Ground g, WorldLayout.Waystone w) {
        Map<Integer, Integer> n = new HashMap<>();
        for (int d = -5; d <= 5; d++) {
            for (int[] c : new int[][]{{d, 5}, {d, -5}, {5, d}, {-5, d}}) {
                int x = (int) Math.floor(w.x()) + c[0], z = (int) Math.floor(w.z()) + c[1];
                n.merge(columns(p, g).surface(x, z) + 1, 1, Integer::sum);
            }
        }
        return n.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
    }

    private static GroundFinder.Columns columns(BlockPlan p, Ground g) {
        return new GroundFinder.Columns() {
            @Override
            public int surface(int x, int z) {
                for (int y = 319; y > -64; y--) if (!free(at(p, g, x, y, z))) return y;
                return -64;
            }

            @Override
            public boolean standable(int x, int y, int z) {
                return floor(at(p, g, x, y, z));
            }

            @Override
            public boolean passable(int x, int y, int z) {
                return free(at(p, g, x, y, z));
            }
        };
    }

    private static String at(BlockPlan p, Ground g, int x, int y, int z) {
        BlockSpec b = p.get(x, y, z);
        if (b != null) return b.material().toString().toLowerCase(Locale.ROOT);
        return y <= g.top(x, z) ? "ground" : "air";
    }

    private static boolean free(String m) {
        return m.endsWith("air") || m.endsWith("carpet") || m.equals("snow") || m.endsWith("grass") || m.endsWith("fern")
                || m.endsWith("torch") || m.endsWith("button") || m.endsWith("banner") || m.endsWith("rail") || m.endsWith("_sign");
    }

    private static boolean floor(String m) {
        return !free(m) && !m.endsWith("log") && !m.endsWith("wood") && !m.endsWith("leaves") && !m.endsWith("fence")
                && !m.endsWith("wall") && !m.endsWith("gate") && !m.endsWith("campfire") && !m.endsWith("water")
                && !m.endsWith("lava") && !m.equals("magma_block") && !m.equals("cactus");
    }
}
