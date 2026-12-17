package gg.resona.hud;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Space;
import gg.resona.hud.layout.CompassRibbon;
import gg.resona.hud.layout.CooldownDisplay;
import gg.resona.hud.layout.DayPhase;
import gg.resona.hud.layout.FillSet;
import gg.resona.hud.layout.HudLine;
import gg.resona.hud.layout.HudText;
import gg.resona.hud.layout.NumberText;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure layout math: line builder, numerals, number formats, cooldown steps, compass ribbon, fills. */
class LayoutMathTest {

    private static final PackGlyphs PACK = PackGlyphs.INSTANCE;

    // ------------------------------------------------------------------ HudLine

    @Test
    void lineEndsWithThePenAtZero() {
        HudLine line = new HudLine();
        Glyphs.Glyph g = PACK.get("hud.hp.frame");
        line.glyph(-91, g);
        line.glyph(40, PACK.get("hud.mp.frame"));
        PackGlyphs.Walk w = PACK.walk(line.build());
        assertEquals(0, w.pen());
        assertEquals(-91, w.first("hud.hp.frame").x());
        assertEquals(40, w.first("hud.mp.frame").x());
    }

    @Test
    void lineIsReusableAndEmptyLineIsEmpty() {
        HudLine line = new HudLine();
        line.glyph(5, PACK.get("hud.skill.slot"));
        line.build();
        assertTrue(line.isEmpty());
        assertEquals(0, line.pen());
        assertEquals(0, PACK.walk(line.build()).pen());
    }

    @Test
    void consecutiveGlyphsOfOneFontShareAComponent() {
        HudLine line = new HudLine();
        Glyphs.Glyph a = PACK.get("hud.small.1");
        line.glyph(0, a);
        line.glyph(a.width(), a);
        line.glyph(2 * a.width(), a);
        Component c = line.build();
        // root + one glyph run + the closing space run
        assertEquals(2, c.children().size(), c.toString());
    }

    @Test
    void moveLeftAndRightUseSpaceFont() {
        assertEquals(String.valueOf((char) (0xF000 + 7)), Space.chars(7));
        assertEquals(String.valueOf((char) (0xF800 + 7)), Space.chars(-7));
        assertEquals(2, Space.chars(1500).length());
    }

    @Test
    void centringIsFloorLikeTheClient() {
        assertEquals(-5, HudLine.centered(0, 10));
        assertEquals(-5, HudLine.centered(0, 11));
        assertEquals(-46 - 15, HudLine.centered(-46, 31));
        assertEquals(80, HudLine.pixelWidth(new Glyphs.Glyph("x", Key.key("resona:hud"), "a", 81)));
        assertEquals(0, HudLine.pixelWidth(null));
    }

    // ------------------------------------------------------------------ HudText

    @Test
    void characterMapping() {
        assertEquals("7", HudText.baseName('7'));
        assertEquals("comma", HudText.baseName(','));
        assertEquals("slash", HudText.baseName('/'));
        assertEquals("k", HudText.baseName('K'));
        assertEquals("percent", HudText.baseName('%'));
        assertNull(HudText.baseName('a'));
        assertEquals("hud.small.7@bar", HudText.glyphName('7', HudText.Family.SMALL, "bar"));
        assertEquals("hud.font.dot", HudText.glyphName('.', HudText.Family.FONT, null));
    }

    @Test
    void widthsFollowTheArtKitKerning() {
        HudText font = new HudText(PACK, HudText.Family.FONT, "bar", -2);
        HudText small = new HudText(PACK, HudText.Family.SMALL, "bar", -2);
        assertTrue(font.complete());
        assertTrue(small.complete());
        // 4×5 body + 1 px outline = 6 px cell (advance 7); kern −2 overlaps the outlines: 6 + 5(n − 1)
        assertEquals(6, font.width("1"));
        assertEquals(11, font.width("12"));
        assertEquals(5, small.width("1"));
        assertEquals(9, small.width("12"));
        // comma/slash are narrower glyphs: width = Σadvance − 2(n−1) − 1
        String s = "1,250/1,600";
        int sum = 0;
        for (char c : s.toCharArray()) sum += PACK.get(HudText.glyphName(c, HudText.Family.FONT, "bar")).width();
        assertEquals(sum - 2 * (s.length() - 1) - 1, font.width(s));
        assertEquals(0, font.width(""));
        assertFalse(small.supports("12s"));
        assertTrue(font.supports("12s"));
    }

    @Test
    void drawnTextMatchesItsWidth() {
        HudText font = new HudText(PACK, HudText.Family.FONT, "bar", -2);
        HudLine line = new HudLine();
        int left = font.drawCentered(line, -46, "1,250/1,600");
        PackGlyphs.Walk w = PACK.walk(line.build());
        assertEquals(left, w.placed().getFirst().x());
        assertEquals(left + font.width("1,250/1,600") - 1, w.placed().getLast().right());
        HudLine l2 = new HudLine();
        int rx = 30;
        new HudText(PACK, HudText.Family.SMALL, "stack", -2).drawRight(l2, rx, "12");
        assertEquals(rx, PACK.walk(l2.build()).placed().getLast().right());
    }

    // ------------------------------------------------------------------ NumberText

    @Test
    void numberFormats() {
        assertEquals("1,250", NumberText.grouped(1250));
        assertEquals("999", NumberText.grouped(999));
        assertEquals("-1,000", NumberText.grouped(-1000));
        assertEquals("1,250/1,600", NumberText.pair(1250, 1600, false));
        assertEquals("1,250 / 1,600", NumberText.pair(1250, 1600, true));
        assertEquals("1.2M/2M", NumberText.pair(1_234_567, 2_000_000, false));
        assertEquals("150K", NumberText.compact(150_000));
        assertEquals("12.3K", NumberText.compact(12_399));
        assertEquals("9,999", NumberText.compact(9_999));
    }

    @Test
    void poolsNeverLie() {
        assertEquals(1600, NumberText.poolMax(1600.4));
        assertEquals(1, NumberText.pool(0.2, 100));
        assertEquals(0, NumberText.pool(0, 100));
        assertEquals(99, NumberText.pool(99.99, 100));
        assertEquals(100, NumberText.pool(100, 100));
        assertEquals(1599, NumberText.pool(1600.1, 1600.4));
    }

    // ------------------------------------------------------------------ cooldowns

    @Test
    void cooldownSweepHasEightSteps() {
        assertEquals(0, CooldownDisplay.step(0, 10_000));
        assertEquals(8, CooldownDisplay.step(10_000, 10_000));
        assertEquals(8, CooldownDisplay.step(9_000, 10_000));
        assertEquals(4, CooldownDisplay.step(5_000, 10_000));
        assertEquals(1, CooldownDisplay.step(1, 10_000));
        assertEquals(8, CooldownDisplay.step(500, 0));
        for (long r = 1; r <= 10_000; r += 37) {
            int s = CooldownDisplay.step(r, 10_000);
            assertTrue(s >= 1 && s <= 8);
            assertTrue(s >= CooldownDisplay.step(r - 1 == 0 ? 1 : r - 1, 10_000));
        }
    }

    @Test
    void cooldownLabels() {
        assertEquals("", CooldownDisplay.label(0));
        assertEquals("2.5", CooldownDisplay.label(2_450));
        assertEquals("0.1", CooldownDisplay.label(1));
        assertEquals("3", CooldownDisplay.label(3_000));
        assertEquals("12", CooldownDisplay.label(11_001));
        assertEquals("2m", CooldownDisplay.label(61_000));
        assertEquals(8, CooldownDisplay.castStep(0, false));
        assertEquals(0, CooldownDisplay.castStep(1, false));
        assertEquals(4, CooldownDisplay.castStep(0.5, false));
    }

    // ------------------------------------------------------------------ compass

    @Test
    void facingFromYaw() {
        assertEquals(0, CompassRibbon.facing(180f), 1e-9);   // yaw 180 = north
        assertEquals(90, CompassRibbon.facing(-90f), 1e-9);  // yaw −90 = east
        assertEquals(180, CompassRibbon.facing(0f), 1e-9);   // yaw 0 = south
        assertEquals(270, CompassRibbon.facing(90f), 1e-9);  // yaw 90 = west
    }

    @Test
    void bearingBetweenColumns() {
        assertEquals(0, CompassRibbon.bearing(0, 0, 0, -10), 1e-9);   // −z = north
        assertEquals(90, CompassRibbon.bearing(0, 0, 10, 0), 1e-9);   // +x = east
        assertEquals(180, CompassRibbon.bearing(0, 0, 0, 10), 1e-9);
        assertEquals(270, CompassRibbon.bearing(0, 0, -10, 0), 1e-9);
        assertEquals(45, CompassRibbon.bearing(0, 0, 10, -10), 1e-9);
    }

    @Test
    void ribbonPositionsWrapAround() {
        CompassRibbon r = new CompassRibbon(0.75, -69, 69);
        int off = r.offset(350);
        // offset(350°) = round(262.5) = 263 px; north (0 px) is 270 − 263 = 7 px right of the needle
        assertEquals(263, off);
        assertEquals(7, r.position(0, off));
        assertEquals(-8, r.position(340, r.offset(350)));
        assertEquals(0, r.position(350, off));
        int pNorth = r.position(0, r.offset(0));
        assertEquals(0, pNorth);
        assertEquals(135, r.position(180, r.offset(0)));
        assertTrue(r.position(181, r.offset(0)) < 0);
        // a 7 px mark at ±66 does not fit (left −69, right 69), at ±65 it fits
        assertTrue(r.fits(65, 7));
        assertFalse(r.fits(67, 7));
        assertTrue(r.fits(-66, 7));
        assertFalse(r.fits(-67, 7));
        assertEquals(CompassRibbon.Side.RIGHT_EDGE, r.side(100, 7));
        assertEquals(CompassRibbon.Side.LEFT_EDGE, r.side(-100, 7));
    }

    @Test
    void tickKinds() {
        assertEquals(CompassRibbon.TickKind.NORTH, CompassRibbon.kind(0));
        assertEquals(CompassRibbon.TickKind.NORTH, CompassRibbon.kind(360));
        assertEquals(CompassRibbon.TickKind.EAST, CompassRibbon.kind(90));
        assertEquals(CompassRibbon.TickKind.SOUTH, CompassRibbon.kind(180));
        assertEquals(CompassRibbon.TickKind.WEST, CompassRibbon.kind(270));
        assertEquals(CompassRibbon.TickKind.MAJOR, CompassRibbon.kind(45));
        assertEquals(CompassRibbon.TickKind.MINOR, CompassRibbon.kind(15));
    }

    @Test
    void dayPhases() {
        assertEquals(DayPhase.DAWN, DayPhase.of(23_500));
        assertEquals(DayPhase.DAWN, DayPhase.of(500));
        assertEquals(DayPhase.DAY, DayPhase.of(6_000));
        assertEquals(DayPhase.DUSK, DayPhase.of(12_500));
        assertEquals(DayPhase.NIGHT, DayPhase.of(18_000));
        assertEquals(DayPhase.DAY, DayPhase.of(24_000 + 6_000));
    }

    // ------------------------------------------------------------------ fills

    @Test
    void fillRunsDecomposeIntoPowersOfTwo() {
        assertEquals(List.of(64, 1), FillSet.decompose(65, new int[]{64, 32, 16, 8, 4, 2, 1}));
        assertEquals(List.of(32, 8, 2, 1), FillSet.decompose(43, new int[]{64, 32, 16, 8, 4, 2, 1}));
        assertEquals(List.of(128, 32), FillSet.decompose(160, new int[]{128, 64, 32, 16, 8, 4, 2, 1}));
        assertEquals(List.of(), FillSet.decompose(0, new int[]{1}));
    }

    @Test
    void fillDrawCoversExactlyTheWidth() {
        FillSet f = FillSet.resolve(PACK, "hud.hp.fill_", new int[]{1, 2, 4, 8, 16, 32, 64}, "hud.hp.edge");
        for (int width : List.of(1, 2, 7, 33, 64, 65)) {
            HudLine line = new HudLine();
            f.draw(line, -78, width, false);
            PackGlyphs.Walk w = PACK.walk(line.build());
            int covered = w.prefixed("hud.hp.fill_").stream().mapToInt(p -> Integer.parseInt(p.name().substring(12))).sum();
            assertEquals(width, covered, "width " + width);
            int min = w.prefixed("hud.hp.fill_").stream().mapToInt(PackGlyphs.Placed::x).min().orElseThrow();
            assertEquals(-78, min);
            if (width >= 2) assertEquals(-78 + width - 1, w.first("hud.hp.edge").x());
            else assertFalse(w.has("hud.hp.edge"));
        }
        assertNull(FillSet.resolve(PACK.without("hud.hp.fill_8"), "hud.hp.fill_", new int[]{1, 2, 4, 8, 16, 32, 64}, null));
    }
}
