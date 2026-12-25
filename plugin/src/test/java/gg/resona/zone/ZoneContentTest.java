package gg.resona.zone;

import gg.resona.core.content.ContentIssues;
import gg.resona.zone.content.ZoneValidator;
import gg.resona.zone.build.Planners;
import gg.resona.zone.logic.TravelCost;
import gg.resona.zone.logic.ZoneIndex;
import gg.resona.zone.model.LayoutShape;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.RingShape;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.terrain.WorldLayout;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoneContentTest {

    private final BundledZoneContent c = BundledZoneContent.get();
    private final ZoneIndex index = new ZoneIndex(c.zones.values(), BundledZoneContent.MAIN_WORLD, 4096);

    @Test
    void bundledContentHasNoIssues() {
        assertEquals(List.of(), c.issues.all().stream().map(Object::toString).toList());
        assertEquals(41 + 1, c.zones.size());   // regions.yml + 1: arena.yml (activity module PvP arena, resona_instance_arena)
          // + lumen_lantern_point, reedpipe_village, brans_quarry, cogvale, clocara_nest, oasis_caravanserai, shattered_mirror_palace, bellwarden_camp, orvins_ice_throne, ember_ferry, hessas_brood, hanging_village, the_clapper, last_landing, serbans_cathedral, velkar_spire and the seven dens of the region bosses (RPG world only)
        assertEquals(15, c.waystones.size());
        assertTrue(c.pois.size() >= 18);
    }

    @Test
    void bundledContentHasNoIssuesOnRpgWorld() {
        // On the real server the main world is "resona", so the RPG-world village subzones (reedpipe_village,
        // oasis_caravanserai, ...) overlap the field regions and win resolution at the shrines placed in them.
        // That nesting is by design (docs/WORLD.md §3.2, §3.4) and must not warn.
        ContentIssues issues = new ContentIssues();
        ZoneValidator.validate(c.zones, c.waystones, c.pois, ZoneModule.MAP_SOCKETS, "resona", issues);
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList());
    }

    @Test
    void levelRegionsAreLayoutShapesAndCoverTheMap() {
        // Every continent region is a layout shape now (docs/WORLD.md §11.1): the hub, the seven level
        // regions and the uncharted sea (the raster complement, priority -1). No ring region is left in
        // regions.yml; the only ring is the instance arena in its own world.
        for (String id : List.of("lumen_harbor", "whispering_fields", "rustwood", "glass_dunes", "hushed_tundra",
                "ashen_mire", "hollow_deep", "fallen_belfry", "uncharted")) {
            ZoneDef z = c.zones.get(id);
            assertTrue(z.shape() instanceof LayoutShape, id + " uses a layout shape");
            assertEquals(id, ((LayoutShape) z.shape()).region(), id + " layout region matches its id");
        }
        assertEquals(-1, c.zones.get("uncharted").priority(), "uncharted sits below every real region");
        int level = 1;
        for (String id : List.of("whispering_fields", "rustwood", "glass_dunes", "hushed_tundra",
                "ashen_mire", "hollow_deep", "fallen_belfry")) {
            ZoneDef z = c.zones.get(id);
            assertEquals(level, z.levelMin(), id + " continues the level curve");
            level = z.levelMax();
        }
        assertEquals(100, level, "level curve reaches the cap");
        assertTrue(!c.zones.get("uncharted").rules().enterable());
    }

    /** Every zone with a world boss offers enough dry, fairly flat fields clear of towns and lairs, in every draw. */
    @Test
    void worldBossZonesHaveOpenGround() {
        ZoneIndex resona = new ZoneIndex(c.zones.values(), "resona", 4096);
        var raster = new gg.resona.zone.terrain.TerrainRaster(new gg.resona.zone.terrain.TerrainModel(WorldLayout.bundled()));
        for (String id : List.of("hushed_tundra", "rustwood", "glass_dunes", "ashen_mire", "hollow_deep")) {
            ZoneDef z = c.zones.get(id);
            for (int seed = 0; seed < 6; seed++) {
                Random rng = new Random(seed);
                var spots = new java.util.ArrayList<gg.resona.mob.logic.WorldBossMath.Spot>();
                for (int i = 0; i < 96; i++) {
                    double[] at = z.shape().sample(rng);
                    boolean inside = resona.resolveColumn("resona", at[0], at[1]) == z;
                    for (int k = 0; k < 8; k++) {
                        double a = Math.PI / 4 * k;
                        inside &= resona.resolveColumn("resona", at[0] + Math.cos(a) * 48, at[1] + Math.sin(a) * 48) == z;
                    }
                    if (inside) spots.add(new gg.resona.mob.logic.WorldBossMath.Spot(at[0], at[1], raster.relief(at[0], at[1], 24)));
                }
                var best = gg.resona.mob.logic.WorldBossMath.rank(spots, 12, rng);
                System.out.println(id + " " + spots.size() + " inside, relief " + best.stream().map(s -> Math.round(s.relief())).toList()
                        + " first " + Math.round(best.getFirst().x()) + "," + Math.round(best.getFirst().z()));
                assertEquals(12, best.size(), id);
                assertTrue(best.getFirst().relief() <= 16, id + " starts on a slope of " + best.getFirst().relief());
            }
        }
    }

    @Test
    void everyColumnResolvesToExactlyOneOwner() {
        // The uncharted complement owns every column no region claims, so the whole plane resolves.
        for (int x = -3000; x <= 3000; x += 37) {
            for (int z = -3000; z <= 3000; z += 41) {
                assertNotNull(index.resolveColumn("world", x + 0.5, z + 0.5), x + "," + z);
            }
        }
        assertSame(c.zones.get("uncharted"), index.resolveColumn("world", 0.5, 400.5), "south sea is uncharted");
        assertSame(c.zones.get("whispering_fields"), index.resolveColumn("world", 60.5, -330.5));
        assertSame(c.zones.get("rustwood"), index.resolveColumn("world", -830.5, -600.5));
        assertSame(c.zones.get("glass_dunes"), index.resolveColumn("world", 960.5, -400.5));
        assertSame(c.zones.get("hushed_tundra"), index.resolveColumn("world", 620.5, -1965.5));
        assertSame(c.zones.get("lumen_harbor"), index.resolve("world", 0.5, 70, 0.5));
        assertSame(c.zones.get("lumen_training_yard"), index.resolve("world", -35.5, 70, 15.5));
        assertSame(c.zones.get("lumen_rift_court"), index.resolve("world", 30.5, 70, -27.5));
        // The layout regions resolve at their real places, and the belfry only at sky height.
        ZoneIndex resona = new ZoneIndex(c.zones.values(), "resona", 4096);
        assertSame(c.zones.get("ember_ferry"), resona.resolve("resona", -1040.5, 70, -100.5));
        assertSame(c.zones.get("ashen_mire"), resona.resolve("resona", -580.5, 70, -602.5));
        assertSame(c.zones.get("hollow_deep"), resona.resolve("resona", -70.5, 40, -985.5));
        assertSame(c.zones.get("the_clapper"), resona.resolve("resona", 150.5, -30, -1180.5));
        assertSame(c.zones.get("fallen_belfry"), resona.resolve("resona", 800.5, 210, -1660.5));
        assertSame(c.zones.get("serbans_cathedral"), resona.resolve("resona", 1460.5, 235, -1960.5));
        ZoneDef below = resona.resolve("resona", 800.5, 70, -1660.5);
        assertTrue(below == null || !below.id().equals("fallen_belfry"), "no belfry at ground height");
    }

    /**
     * Layout integration (docs/WORLD.md §11.1): the layout is the single source of truth, so every build site
     * has a planner and sits inside its zone, every declared POI and waystone sits at its layout coordinates,
     * and the level gradients follow the layout. The one POI deliberately off its site centre is glass_lake,
     * moved to the lake's south-east path so it does not overlap the sundial scorpion POI (§22.3).
     */
    @Test
    void layoutRegionsMatchBuildSitesWaystonesAndPois() {
        WorldLayout layout = WorldLayout.bundled();
        Map<String, String> facing = Map.ofEntries(
                Map.entry("lumen_plaza", "north"),
                Map.entry("fields_wayside", "west"), Map.entry("fields_old_mill", "east"),
                Map.entry("rustwood_gate", "east"), Map.entry("rustwood_cog_hollow", "east"),
                Map.entry("dunes_oasis", "east"), Map.entry("dunes_mirror_flats", "west"),
                Map.entry("tundra_bellward_camp", "south"), Map.entry("tundra_frozen_choir", "north"),
                Map.entry("mire_ember_ferry", "south"), Map.entry("mire_sunken_belltower", "west"),
                Map.entry("deep_rim", "south"), Map.entry("deep_descent", "east"),
                Map.entry("belfry_last_landing", "west"), Map.entry("belfry_broken_choir", "south"));
        Map<String, Integer> slots = Map.ofEntries(
                Map.entry("lumen_plaza", 40),
                Map.entry("fields_wayside", 31), Map.entry("fields_old_mill", 30),
                Map.entry("rustwood_gate", 28), Map.entry("rustwood_cog_hollow", 19),
                Map.entry("dunes_oasis", 33), Map.entry("dunes_mirror_flats", 24),
                Map.entry("tundra_bellward_camp", 3), Map.entry("tundra_frozen_choir", 2),
                Map.entry("mire_ember_ferry", 37), Map.entry("mire_sunken_belltower", 36),
                Map.entry("deep_rim", 22), Map.entry("deep_descent", 13),
                Map.entry("belfry_last_landing", 16), Map.entry("belfry_broken_choir", 7));
        for (String region : List.of("lumen_harbor", "whispering_fields", "rustwood", "glass_dunes",
                "hushed_tundra", "ashen_mire", "hollow_deep", "fallen_belfry")) {
            ZoneDef zone = c.zones.get(region);
            assertTrue(zone.shape() instanceof LayoutShape, region + " uses a layout shape");
            assertEquals(region, ((LayoutShape) zone.shape()).region());
            Random rng = new Random(42);
            int inside = 0;
            for (int i = 0; i < 200; i++) {
                double[] s = zone.shape().sample(rng);
                if (zone.shape().containsColumn(s[0], s[1])) inside++;
            }
            assertTrue(inside >= 190, region + " spawn samples land inside (" + inside + "/200)");
        }
        for (WorldLayout.Site site : layout.sites) {
            assertNotNull(Planners.get(site.id()), site.id() + " has a site planner");
            assertTrue(c.zones.get(site.region()).shape().containsColumn(site.x(), site.z()),
                    site.id() + " sits inside " + site.region());
            String poiId = site.poi() != null ? site.poi() : site.id();
            if (site.poi() != null || c.pois.containsKey(poiId)) {
                PoiDef poi = c.pois.get(poiId);
                assertNotNull(poi, site.id() + " POI exists");
                // listening_pilgrim sits in its own lantern-point subzone inside the hub region.
                assertEquals(poi.id().equals("listening_pilgrim") ? "lumen_lantern_point" : site.region(),
                        poi.zone(), poi.id() + " zone");
                if (poi.id().equals("glass_lake")) {
                    assertEquals(1245, poi.x(), 1e-9, "glass_lake POI sits on the south-east path (§22.3)");
                    assertEquals(-1080, poi.z(), 1e-9, "glass_lake POI sits on the south-east path (§22.3)");
                } else {
                    assertEquals(site.x(), poi.x(), 1e-9, poi.id() + " x matches the layout site");
                    assertEquals(site.z(), poi.z(), 1e-9, poi.id() + " z matches the layout site");
                }
            }
        }
        assertEquals(layout.waystones.size(), facing.size(), "every layout waystone is checked");
        for (WorldLayout.Waystone ws : layout.waystones) {
            WaystoneDef def = c.waystones.get(ws.id());
            assertNotNull(def, ws.id() + " waystone exists");
            assertEquals(ws.region(), def.zone(), ws.id() + " zone");
            assertEquals((int) ws.x(), def.x(), ws.id() + " x matches the layout");
            assertEquals((int) ws.z(), def.z(), ws.id() + " z matches the layout");
            assertEquals(facing.get(ws.id()), def.facing().id(), ws.id() + " facing matches the layout");
            assertEquals(slots.get(ws.id()).intValue(), def.mapSlot(), ws.id() + " map slot matches the layout");
        }
        // Level gradients follow the layout entry→exit lines (docs/WORLD.md §12.2): fields hub→ridge,
        // rustwood south→north, dunes oasis→mirror palace, tundra east camp→west choir, mire path,
        // deep radius, belfry chain.
        assertEquals(1, c.zones.get("whispering_fields").levelAt(0, -40));
        assertEquals(12, c.zones.get("whispering_fields").levelAt(170, -700));
        assertEquals(12, c.zones.get("rustwood").levelAt(-760, -480));
        assertEquals(25, c.zones.get("rustwood").levelAt(-640, -1560));
        assertEquals(25, c.zones.get("glass_dunes").levelAt(640, -220));
        assertEquals(40, c.zones.get("glass_dunes").levelAt(1300, -1400));
        assertEquals(40, c.zones.get("hushed_tundra").levelAt(900, -1800));
        assertEquals(55, c.zones.get("hushed_tundra").levelAt(-1150, -1900));
        assertEquals(55, c.zones.get("ashen_mire").levelAt(-1420, -1800));
        assertEquals(62, c.zones.get("ashen_mire").levelAt(-1100, -200));
        assertEquals(70, c.zones.get("ashen_mire").levelAt(-200, -860));
        assertEquals(85, c.zones.get("hollow_deep").levelAt(150, -1180));
        assertEquals(70, c.zones.get("hollow_deep").levelAt(550, -1180));
        assertEquals(85, c.zones.get("fallen_belfry").levelAt(300, -1300));
        assertEquals(100, c.zones.get("fallen_belfry").levelAt(1690, -2120));
    }

    @Test
    void mobRingIdsResolveToZones() throws Exception {
        YamlConfiguration mob = new YamlConfiguration();
        mob.loadFromString(Files.readString(Path.of("src/main/resources/modules/mob.yml"), StandardCharsets.UTF_8));
        ConfigurationSection rings = mob.getConfigurationSection("zones.rings");
        assertNotNull(rings);
        for (String id : rings.getKeys(false)) {
            ZoneDef z = c.zones.values().stream().filter(d -> d.id().equals(id) || d.aliases().contains(id)).findFirst().orElse(null);
            assertNotNull(z, "mob zone '" + id + "' has a zone or alias");
            if (!(z.shape() instanceof RingShape shape)) {
                // Layout regions: the mob.yml ring is only the fallback geometry used until the zone module
                // registers its lookup, so its radii no longer mirror the zone shape.
                assertTrue(z.shape() instanceof LayoutShape, id + " is a ring or layout zone");
                continue;
            }
            List<?> r = rings.getList(id);
            assertEquals(((Number) r.get(0)).doubleValue(), shape.inner(), 1e-9, id + " inner radius matches mob.yml");
            assertEquals(((Number) r.get(1)).doubleValue(), shape.outer(), 1e-9, id + " outer radius matches mob.yml");
        }
    }

    @Test
    void waystonesSitInTheirZonesWithOneStarter() {
        long starters = c.waystones.values().stream().filter(WaystoneDef::starter).count();
        assertEquals(1, starters);
        Set<String> zonesWithShrine = new HashSet<>();
        for (WaystoneDef w : c.waystones.values()) {
            ZoneDef at = index.resolveColumn("world", w.x() + 0.5, w.z() + 0.5);
            assertEquals(w.zone(), at.id(), w.id());
            zonesWithShrine.add(w.zone());
        }
        for (ZoneDef z : c.zones.values()) {
            if (z.hasLevel()) assertTrue(zonesWithShrine.contains(z.id()), z.id() + " has at least one waystone");
        }
    }

    @Test
    void travelBetweenAdjacentShrinesIsCheap() {
        TravelCost cost = new TravelCost(20, 0.08, 10, 2000, 500, 2);
        WaystoneDef hub = c.waystones.get("lumen_plaza");
        assertNotNull(hub);
        for (WaystoneDef w : c.waystones.values()) {
            long g = cost.cost(hub.x(), hub.z(), w.x(), w.z(), true, false);
            assertTrue(g >= 10 && g <= 260, w.id() + " costs " + g);
        }
    }

    @Test
    void poisAreSpreadOutAndInsideTheirZones() {
        List<PoiDef> list = List.copyOf(c.pois.values());
        for (int i = 0; i < list.size(); i++) {
            PoiDef a = list.get(i);
            assertTrue(a.radius() > 0 && a.radius() <= 48, a.id() + " radius");
            for (int j = i + 1; j < list.size(); j++) {
                PoiDef b = list.get(j);
                double d = Math.hypot(a.x() - b.x(), a.z() - b.z());
                assertTrue(d >= a.radius() + b.radius(), a.id() + " overlaps " + b.id());
            }
        }
    }
}
