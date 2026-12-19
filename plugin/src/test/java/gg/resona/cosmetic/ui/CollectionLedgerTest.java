package gg.resona.cosmetic.ui;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Collection ledger layout: progress fill maths, glyph pieces and the numbers shared with the background generator. */
class CollectionLedgerTest {

    @Test
    void fillIsEmptyOnlyAtZeroAndFullOnlyWhenComplete() {
        assertEquals(0, CollectionMenu.fillWidth(0, 230, 56));
        assertEquals(1, CollectionMenu.fillWidth(1, 230, 56), "one look already shows");
        assertEquals(55, CollectionMenu.fillWidth(229, 230, 56), "not full until the last one");
        assertEquals(56, CollectionMenu.fillWidth(230, 230, 56));
        assertEquals(56, CollectionMenu.fillWidth(300, 230, 56), "content removed: still full");
        assertEquals(28, CollectionMenu.fillWidth(3, 6, 56));
        assertEquals(0, CollectionMenu.fillWidth(5, 0, 56), "nothing to collect");
    }

    @Test
    void piecesAddUpWithFewGlyphs() {
        for (int w = 0; w <= 63; w++) {
            List<Integer> pieces = CollectionMenu.fillPieces(w);
            assertEquals(w, pieces.stream().mapToInt(Integer::intValue).sum());
            assertTrue(pieces.size() <= 6, w + " -> " + pieces);
            for (int p : pieces) assertTrue(Integer.bitCount(p) == 1 && p <= 32, "piece " + p);
        }
        assertEquals(List.of(32, 16, 8), CollectionMenu.fillPieces(56));
        assertEquals("menu.cosmetic.fill_8", CollectionMenu.fillGlyph(8, 0));
        assertEquals("menu.cosmetic.fill_8@r3", CollectionMenu.fillGlyph(8, 3));
    }

    @Test
    void trackMatchesTheBackgroundGenerator() throws Exception {
        String py = Files.readString(Path.of("../tools/pack/gen/cosmetic_menus.py"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("BAR_X, BAR_W, BAR_DY = (\\d+), (\\d+), (\\d+)").matcher(py);
        assertTrue(m.find(), "BAR_X line in cosmetic_menus.py");
        assertEquals(CollectionMenu.BAR_X, Integer.parseInt(m.group(1)));
        assertEquals(CollectionMenu.BAR_W, Integer.parseInt(m.group(2)));
        // fill glyph top = well top 17 + BAR_DY; base ascent in the glyph file = 13 - top
        String yml = Files.readString(Path.of("../resourcepack/glyphs/menu_cosmetic_rows.yml"), StandardCharsets.UTF_8);
        int top = 17 + Integer.parseInt(m.group(3));
        assertTrue(yml.contains("defaults: {ascent: " + (13 - top) + "}"), "fill ascent for top " + top);
        // name, bar and count do not overlap
        assertTrue(CollectionMenu.NAME_X + 20 < CollectionMenu.BAR_X);
        assertTrue(CollectionMenu.BAR_X + CollectionMenu.BAR_W + 48 <= CollectionMenu.COUNT_RIGHT, "room for '230 / 230'");
    }
}
