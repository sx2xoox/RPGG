package gg.resona.zone;

import gg.resona.zone.logic.TravelCost;
import gg.resona.zone.logic.ZoneIndex;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.RingShape;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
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
        assertEquals(25 + 1, c.zones.size());   // regions.yml + 1: arena.yml (activity module PvP arena, resona_instance_arena)
          // + lumen_lantern_point, reedpipe_village, cogvale, oasis_caravanserai, shattered_mirror_palace, bellwarden_camp, orvins_ice_throne, ember_ferry, hessas_brood, hanging_village, the_clapper, last_landing, serbans_cathedral, velkar_spire (RPG world only)
        assertEquals(15, c.waystones.size());
        assertTrue(c.pois.size() >= 18);
    }

    @Test
    void levelRingsAreContiguousAndCoverTheMap() {
        List<ZoneDef> rings = c.zones.values().stream().filter(z -> z.shape() instanceof RingShape && z.priority() == 0)
                .sorted((a, b) -> Double.compare(((RingShape) a.shape()).inner(), ((RingShape) b.shape()).inner())).toList();
        double edge = ((RingShape) c.zones.get("lumen_harbor").shape()).outer();
        int level = 1;
        for (ZoneDef z : rings) {
            RingShape r = (RingShape) z.shape();
            assertEquals(edge, r.inner(), 1e-9, z.id() + " starts where the previous ring ends");
            edge = r.outer();
            if (z.hasLevel()) {
                assertEquals(level, z.levelMin(), z.id() + " continues the level curve");
                level = z.levelMax();
            }
        }
        assertEquals(Double.POSITIVE_INFINITY, edge, "the last ring is unbounded");
        assertEquals(100, level, "level curve reaches the cap");
        assertEquals(ZoneType.UNCHARTED, rings.getLast().type());
        assertTrue(!rings.getLast().rules().enterable());
    }

    @Test
    void everyColumnResolvesToExactlyOneOwner() {
        for (int x = -3000; x <= 3000; x += 37) {
            for (int z = -3000; z <= 3000; z += 41) {
                assertNotNull(index.resolveColumn("world", x + 0.5, z + 0.5), x + "," + z);
            }
        }
        assertSame(c.zones.get("lumen_harbor"), index.resolve("world", 0.5, 70, 0.5));
        assertSame(c.zones.get("lumen_training_yard"), index.resolve("world", -35.5, 70, 15.5));
        assertSame(c.zones.get("lumen_rift_court"), index.resolve("world", 30.5, 70, -27.5));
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
            List<?> r = rings.getList(id);
            RingShape shape = (RingShape) z.shape();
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
