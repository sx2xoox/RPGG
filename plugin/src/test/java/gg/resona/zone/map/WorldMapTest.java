package gg.resona.zone.map;

import gg.resona.core.text.Glyphs;
import gg.resona.hud.MarkerKind;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.terrain.WorldLayout;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldMapTest {

    private static final Path RES = Path.of("src/main/resources");
    private static MapViews views;

    @BeforeAll
    static void load() throws Exception {
        try (var in = Files.newInputStream(RES.resolve("glyphs.json"))) {
            Glyphs.load(in, Logger.getLogger("test"));
        }
        try (var y = Files.newBufferedReader(RES.resolve("world/map_views.yml"));
             var a = Files.newBufferedReader(RES.resolve("world/map_art.json"))) {
            views = MapViews.load(y, a);
        }
    }

    @Test
    void everyGlyphOfEveryPageExists() {
        List<String> want = new ArrayList<>();
        for (MapViews.View v : views.views()) {
            want.addAll(List.of("map.page." + v.id() + "_l", "map.page." + v.id() + "_r", "map.title." + v.id(),
                    "map.tab." + v.id(), "map.tab." + v.id() + "_on"));
            if (!v.id().equals(MapViews.WORLD)) {
                want.add("map.tab." + v.id() + "_locked");
                views.regionName(v.id()).parts().forEach(q -> want.add(q.glyph()));
                assertTrue(views.fog(v.id()).containsKey(v.id()), v.id() + " can be fogged on its own page");
                assertTrue(views.fog(MapViews.WORLD).containsKey(v.id()), v.id() + " can be fogged on the world page");
            }
            views.fog(v.id()).values().forEach(l -> l.forEach(f -> want.add(f.glyph())));
        }
        views.towns().values().forEach(t -> t.name().parts().forEach(q -> want.add(q.glyph())));
        views.views().forEach(v -> views.title(v.id()).forEach(q -> want.add(q.glyph())));
        for (String pin : List.of("town", "waystone", "waystone_off", "landmark", "unknown", "secret", "lair", "lair_off", "rift")) {
            want.add("map.pin." + pin);
        }
        for (int i = 0; i < 8; i++) want.add("map.self." + i);
        for (MarkerKind k : MarkerKind.values()) want.add("map.marker." + k.id());
        for (String g : want) assertTrue(Glyphs.has(g), g);
    }

    /** The client wraps a book line at 114 px of running width: nothing on the panel may reach that. */
    @Test
    void lineNeverWrapsWhereverPiecesStand() {
        MapPage page = new MapPage();
        page.fixed("map.page.world_l", 0, null, null).fixed("map.page.world_r", 152, null, null);
        for (int x = 0; x <= 300; x += 20) page.pin("map.self.0", x, 90, 15, null, null);
        page.pin("map.self.0", 5, 90, 15, null, null);
        assertTrue(page.maxRun() < MapPage.LINE_WIDTH, "run " + page.maxRun());
        String text = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(page.build());
        assertTrue(text.startsWith(MapPage.RTL));
    }

    @Test
    void everyPlaceOfARegionLiesOnItsPage() {
        for (MapViews.Town t : views.towns().values()) {
            MapViews.View v = views.view(t.view());
            assertNotNull(v, t.id());
            assertTrue(views.visible(v.px(t.x()), v.py(t.z())), t.id());
        }
        List<String> off = new ArrayList<>();
        for (String dir : List.of("points_of_interest", "waystones")) {
            for (File f : RES.resolve("content/" + dir).toFile().listFiles()) {
                YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
                for (String id : y.getKeys(false)) {
                    MapViews.View v = views.view(views.pageOf(y.getString(id + ".zone")));
                    List<Double> at = y.getDoubleList(id + ".location");
                    if (!views.visible(v.px(at.getFirst()), v.py(at.getLast()))) off.add(id + " on " + v.id());
                }
            }
        }
        assertEquals(List.of(), off);
    }

    /** The painter's export must be redone when the generated terrain changes. */
    @Test
    void chartWasPaintedFromTheCurrentTerrain() throws Exception {
        String roads = Files.readString(Path.of("../tools/pack/art/worldmap/roads.json"));
        assertTrue(roads.contains("\"terrain_version\": " + TerrainModel.VERSION + ","), "re-run WorldMapExport");
        assertTrue(roads.contains("\"x0\": " + WorldLayout.bundled().minX + ","));
    }

    @Test
    void crowdedPinsGiveWayButStayClose() {
        List<PinLayout.Spot> s = List.of(new PinLayout.Spot(50, 50, true), new PinLayout.Spot(50, 50, false),
                new PinLayout.Spot(53, 50, false));
        PinLayout.settle(s);
        assertEquals(50, s.getFirst().x);
        for (PinLayout.Spot p : s) assertTrue(Math.hypot(p.x - p.homeX, p.y - p.homeY) <= PinLayout.MAX_SHIFT + 1e-6);
        assertTrue(Math.hypot(s.get(0).x - s.get(1).x, s.get(0).y - s.get(1).y) >= 7);
    }

    @Test
    void pinsLeaveNamePlatesReadable() {
        PinLayout.Spot on = new PinLayout.Spot(50, 58, false), off = new PinLayout.Spot(10, 58, false);
        PinLayout.clear(List.of(on, off), 40, 50, 60, 11);
        assertEquals(66, on.y);
        assertEquals(58, off.y);
    }

    @Test
    void tooltipLinesWrapAtWords() {
        assertEquals(List.of("침묵의 날에 떨어진 조각 중 제일 큰 것. 항구", "사람들은 그 아래에서 약속을 한다."),
                WorldMapService.wrap("침묵의 날에 떨어진 조각 중 제일 큰 것. 항구 사람들은 그 아래에서 약속을 한다."));
    }
}
