package gg.resona.admin;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReferenceScannerTest {

    /** Literals the compiler puts into this class's constant pool. */
    static final class Sample {
        static String glyph() {
            return "menu.bg.sample_test";
        }

        static String model() {
            return "gui/feature/sample_test";
        }

        static long big() {
            return 123_456_789_012L; // a long constant takes two pool slots
        }

        static double real() {
            return 3.25e100;
        }
    }

    @Test
    void constantPoolContainsStringLiterals() throws Exception {
        try (InputStream in = Sample.class.getResourceAsStream("ReferenceScannerTest$Sample.class")) {
            assertNotNull(in);
            List<String> utf8 = ConstantPool.utf8(in);
            assertTrue(utf8.contains("menu.bg.sample_test"), utf8.toString());
            assertTrue(utf8.contains("gui/feature/sample_test"));
            assertTrue(utf8.contains("glyph"));
        }
        assertThrows(java.io.IOException.class, () -> ConstantPool.utf8(new java.io.ByteArrayInputStream(new byte[]{1, 2, 3, 4})));
    }

    @Test
    void classifyRecognisesGlyphAndModelNames() {
        Map<String, String> g = new TreeMap<>(), m = new TreeMap<>();
        for (String s : List.of("menu.bg.main", "icon.stat.armor", "icon.status.burn@hud", "icon.class.", "menu.bg",
                "gui/back", "gui/feature/codex", "screen/blank", "gui/", "item/sword", "ui.hub.title", "Icon.x",
                // concatenation prefixes of dynamically built names are not references
                "menu.bg.generic_", "icon.ui.npc_", "gui/rift/party_", "gui/codex/tab_")) {
            ReferenceScanner.classify(s, "src", g, m);
        }
        assertEquals(List.of("icon.stat.armor", "icon.status.burn@hud", "menu.bg.main"), List.copyOf(g.keySet()));
        assertEquals(List.of("gui/back", "gui/feature/codex", "screen/blank"), List.copyOf(m.keySet()));
    }

    @Test
    void langAndContentPatterns() {
        Matcher lg = ReferenceScanner.LANG_GLYPH.matcher("a <glyph:icon.currency.gold> b <glyph:hud.font.1>");
        assertTrue(lg.find());
        assertEquals("icon.currency.gold", lg.group(1));
        assertTrue(lg.find());
        assertEquals("hud.font.1", lg.group(1));
        String yaml = """
                a:
                  model: gui/feature/codex
                  icon: "gui/achievement/rift"  # comment
                  icon: trainer
                  model: weapon
                """;
        Matcher cm = ReferenceScanner.CONTENT_MODEL.matcher(yaml);
        List<String> found = new java.util.ArrayList<>();
        while (cm.find()) found.add(cm.group(1));
        assertEquals(List.of("gui/feature/codex", "gui/achievement/rift"), found);
    }

    @Test
    void resultFiltersMissing() {
        ReferenceScanner.Result r = new ReferenceScanner.Result(Map.of("icon.a", "X", "icon.b", "Y"),
                Map.of("gui/a", "Z"), 1, 1, 0, null);
        assertEquals(Map.of("icon.b", "Y"), r.missingGlyphs("icon.a"::equals));
        assertTrue(r.missingModels(s -> true).isEmpty());
        assertFalse(ReferenceScanner.scan(null).error() == null);
    }
}
