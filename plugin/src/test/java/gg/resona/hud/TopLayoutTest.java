package gg.resona.hud;

import gg.resona.hud.art.HudArt;
import gg.resona.hud.layout.CompassRibbon;
import gg.resona.hud.layout.DayPhase;
import gg.resona.hud.layout.Drain;
import gg.resona.hud.layout.HudLine;
import gg.resona.hud.render.BossView;
import gg.resona.hud.render.CompassFrame;
import gg.resona.hud.render.TextFont;
import gg.resona.hud.render.TopRenderer;
import gg.resona.ui.screen.text.FontMetrics;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Top HUD lines (boss-bar titles) laid out with the real pack and Galmuri metrics. */
class TopLayoutTest {

    private static final PackGlyphs PACK = PackGlyphs.INSTANCE;
    private static final HudConfig CFG = HudConfig.defaults();
    private static final FontMetrics.Face FACE = FontMetrics.bundled().face("body");
    private static final TextFont FONT = TextFont.of(FACE, FACE.font(6));

    private static TopRenderer renderer() {
        return new TopRenderer(new HudArt(PACK, CFG), CFG, FONT);
    }

    private static PackGlyphs.Walk walk(Component c) {
        return PACK.walk(c, FACE::advance);
    }

    private static CompassFrame facing(TopRenderer r, double bearing) {
        CompassFrame f = new CompassFrame();
        f.visible = true;
        f.facing = bearing;
        f.offset = r.ribbon().offset(bearing);
        f.phase = DayPhase.DAY;
        return f;
    }

    @Test
    void compassIsCentredAndZeroWidth() {
        TopRenderer r = renderer();
        PackGlyphs.Walk w = walk(r.compass(facing(r, 0)));
        assertEquals(0, w.pen());
        PackGlyphs.Placed frame = w.first("hud.compass.frame");
        assertEquals(-80, frame.x());
        assertEquals(80, frame.right());
        PackGlyphs.Placed needle = w.first("hud.compass.needle");
        int needlePx = HudLine.pixelWidth(PACK.get("hud.compass.needle"));
        assertEquals(CompassRibbon.leftOf(0, needlePx), needle.x());
    }

    @Test
    void facingNorthPutsNUnderTheNeedleAndEastToTheRight() {
        TopRenderer r = renderer();
        PackGlyphs.Walk w = walk(r.compass(facing(r, 0)));
        int nPx = HudLine.pixelWidth(PACK.get("hud.compass.n"));
        assertEquals(CompassRibbon.leftOf(0, nPx), w.first("hud.compass.n").x());
        // E is 90° = 67.5 px to the right: outside the 139 px ribbon (±69) only partly → must not be drawn clipped
        for (PackGlyphs.Placed p : w.placed()) {
            if (!p.name().startsWith("hud.compass.") || p.name().equals("hud.compass.frame") || p.name().equals("hud.compass.needle")) continue;
            assertTrue(p.x() >= r.ribbon().lo() && p.right() <= r.ribbon().hi(), p + " outside ribbon");
        }
        PackGlyphs.Walk east = walk(r.compass(facing(r, 90)));
        assertEquals(CompassRibbon.leftOf(0, HudLine.pixelWidth(PACK.get("hud.compass.e"))), east.first("hud.compass.e").x());
    }

    @Test
    void ticksMoveWithYaw() {
        TopRenderer r = renderer();
        PackGlyphs.Walk a = walk(r.compass(facing(r, 0)));
        PackGlyphs.Walk b = walk(r.compass(facing(r, 4)));
        int na = a.first("hud.compass.n").x();
        int nb = b.first("hud.compass.n").x();
        assertEquals(-3, nb - na); // 4° × 0.75 px = 3 px to the left
    }

    @Test
    void markersOnRibbonAndAtEdges() {
        TopRenderer r = renderer();
        CompassFrame f = facing(r, 0);
        CompassRibbon rib = r.ribbon();
        int qPx = HudLine.pixelWidth(PACK.get("hud.compass.quest"));
        f.markers = 2;
        f.kind[0] = MarkerKind.QUEST;
        f.x[0] = rib.position(30, f.offset);
        f.side[0] = rib.side(f.x[0], qPx);
        f.vertical[0] = 1;
        f.kind[1] = MarkerKind.WAYPOINT;
        f.x[1] = rib.position(200, f.offset);
        f.side[1] = rib.side(f.x[1], HudLine.pixelWidth(PACK.get("hud.compass.waypoint")));
        PackGlyphs.Walk w = walk(r.compass(f));
        assertEquals(CompassRibbon.leftOf(23, qPx), w.first("hud.compass.quest").x()); // 30° × 0.75 = 22.5 → 23
        assertTrue(w.has("hud.compass.above"));
        assertEquals(CompassRibbon.Side.LEFT_EDGE, f.side[1]);
        assertEquals(rib.lo(), w.first("hud.compass.edge_left").x());
    }

    @Test
    void timeOfDayFallsBackToTextNextToTheFrame() {
        TopRenderer r = renderer();
        PackGlyphs.Walk w = walk(r.compass(facing(r, 0)));
        // no hud.time.* art in the pack: a Galmuri label right of the frame
        assertTrue(w.textChars() > 0);
        assertEquals(0, w.pen());
    }

    @Test
    void zonePlateIsCentredOnTheText() {
        TopRenderer r = renderer();
        Component label = Component.text("속삭이는 들판  Lv.1–12");
        PackGlyphs.Walk w = walk(r.zonePlate(label));
        assertEquals(0, w.pen());
        PackGlyphs.Placed left = w.first("hud.plate.left");
        PackGlyphs.Placed right = w.first("hud.plate.right");
        int textW = FONT.fit(label, TopRenderer.PLATE_TEXT_MAX).width();
        int cap = HudLine.pixelWidth(PACK.get("hud.plate.left"));
        assertEquals(cap, 13);
        int inner = textW + 2 * CFG.plateMargin;
        assertEquals(-Math.floorDiv(inner + 2 * cap, 2), left.x());
        assertEquals(left.x() + cap + inner, right.x());
        // the mid runs exactly fill the inner width
        int mid = w.prefixed("hud.plate.mid_").stream().mapToInt(p -> Integer.parseInt(p.name().substring("hud.plate.mid_".length()))).sum();
        assertEquals(inner, mid);
        // left and right edges balanced around the centre (±1 px for odd widths)
        assertEquals(-left.x(), right.right() + 1, 1);
    }

    @Test
    void longPlateTextIsCut() {
        TopRenderer r = renderer();
        Component label = Component.text("아주 ".repeat(60));
        PackGlyphs.Walk w = walk(r.zonePlate(label));
        int mid = w.prefixed("hud.plate.mid_").stream().mapToInt(p -> Integer.parseInt(p.name().substring("hud.plate.mid_".length()))).sum();
        assertTrue(mid <= TopRenderer.PLATE_TEXT_MAX + 2 * CFG.plateMargin, "mid " + mid);
    }

    @Test
    void bossBarUnderAHostilePlate() {
        TopRenderer r = renderer();
        BossView b = new BossView(UUID.randomUUID(), null, Component.text("메아리 군주"), 30, 0.62, 0, 1,
                new double[]{0.7, 0.35}, false, false, 0);
        PackGlyphs.Walk w = walk(r.boss(b, Component.text("메아리 군주  Lv.30"), Drain.still(0.7), HudSettings.Scale.NORMAL, 3));
        assertEquals(0, w.pen());
        assertTrue(w.has("hud.plate_hostile.left"));
        PackGlyphs.Placed frame = w.first("hud.boss.frame");
        assertEquals(-95, frame.x());
        int x0 = frame.x() + CFG.bossInset;
        int interior = r.bossInterior(b);
        assertEquals(160, interior);
        int fill = w.prefixed("hud.boss.fill_").stream().mapToInt(p -> Integer.parseInt(p.name().substring("hud.boss.fill_".length()))).sum();
        assertEquals(Math.round(0.62 * 160), fill);
        assertEquals(x0, w.prefixed("hud.boss.fill_").stream().mapToInt(PackGlyphs.Placed::x).min().orElseThrow());
        // phase 2 reached: first pip spent, second still ahead
        List<PackGlyphs.Placed> spent = w.all("hud.boss.pip_spent");
        List<PackGlyphs.Placed> lit = w.all("hud.boss.pip");
        assertEquals(1, spent.size());
        assertEquals(1, lit.size());
        assertEquals(x0 + 112 - 3, spent.getFirst().x());
        assertEquals(x0 + 56 - 3, lit.getFirst().x());
        assertTrue(w.has("hud.font.6@boss"));
        assertTrue(w.has("hud.font.percent@boss"));
    }

    /** Every boss of the content has its own bar, its name fits the board, and all parts sit on one canvas. */
    @Test
    void everyBossHasItsOwnBar() throws Exception {
        TopRenderer r = renderer();
        java.util.Set<String> bosses = new java.util.TreeSet<>();
        try (var files = java.nio.file.Files.list(java.nio.file.Path.of("src/main/resources/content/mobs"))) {
            for (java.nio.file.Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f.toFile());
                for (String id : y.getKeys(false)) {
                    if (!y.isConfigurationSection(id + ".boss")) continue;
                    bosses.add(id);
                    BossView b = new BossView(UUID.randomUUID(), id, Component.text("x"), 100, 0.62, 0, 1,
                            new double[]{0.7, 0.35}, false, false, 0);
                    String label = y.getString(id + ".name") + "  Lv.100";
                    PackGlyphs.Walk w = walk(r.boss(b, Component.text(label), Drain.still(0.7), HudSettings.Scale.NORMAL, 3));
                    assertEquals(0, w.pen(), id);
                    String p = "hud.bossbar." + id + ".";
                    assertTrue(w.has(p + "frame_l"), id + " has no bar of its own");
                    assertEquals(-101, w.first(p + "frame_l").x(), id);
                    assertEquals(-100, w.first(p + "f3l").x(), id);
                    assertEquals(0, w.first(p + "f3r").x(), id);
                    // the uncovered fluid is exactly the health left: the rest is covered up to the right end
                    assertEquals(24, w.prefixed("hud.bossbar.veil").stream().mapToInt(PackGlyphs.Placed::x).min().orElseThrow(), id);
                    assertEquals(40, w.prefixed("hud.bossbar.empty_").stream().mapToInt(PackGlyphs.Placed::x).min().orElseThrow(), id);
                    assertEquals(39, w.prefixed("hud.bossbar.veil").stream().mapToInt(PackGlyphs.Placed::right).max().orElseThrow(), id);
                    assertEquals(99, w.first("hud.bossbar.end_3").right(), id);
                    assertEquals(200, r.bossInterior(b));
                    // name and level never run into the percent
                    int end = w.first("hud.bossbar.num.1").right();
                    int percent = w.first("hud.bossbar.num.6").x();
                    assertTrue(w.has(p + "name_0") && end < percent + 2, id + " name too long: " + end + " / " + percent);
                    assertFalse(w.has("hud.plate_hostile.left"), id);
                }
            }
        }
        assertTrue(bosses.size() >= 21, "bosses " + bosses);
    }

    /** Every level of health and loss covers the bar without a gap. */
    @Test
    void drainedPartIsCoveredToTheEnd() {
        TopRenderer r = renderer();
        for (int hp = 1; hp <= 200; hp++) {
            for (int from : new int[]{hp, Math.min(200, hp + 1), Math.min(200, hp + 23), 200}) {
                BossView b = new BossView(UUID.randomUUID(), "velkar", Component.text("x"), 1, hp / 200.0, 0, 0, null, false, false, 0);
                PackGlyphs.Walk w = walk(r.boss(b, Component.text("x"), Drain.still(from / 200.0), HudSettings.Scale.NORMAL, hp));
                boolean[] covered = new boolean[200];
                for (String p : new String[]{"hud.bossbar.veil", "hud.bossbar.empty_", "hud.bossbar.end_"}) {
                    for (PackGlyphs.Placed g : w.prefixed(p)) for (int x = g.x(); x <= g.right(); x++) covered[x + 100] = true;
                }
                for (int x = 0; x < 200; x++) assertEquals(x >= hp, covered[x], "hp " + hp + " from " + from + " px " + x);
            }
        }
    }

    @Test
    void drainEbbsSwingsAndRests() {
        Drain d = new Drain().update(1, 0);
        d.update(.8, 100);
        assertEquals(1, d.heat());
        assertEquals(0, d.sprayFrame());
        double before = d.value();
        assertTrue(before > .9);
        d.update(.8, 400);
        assertTrue(d.value() < before && d.value() > .8 && d.heat() < 1);
        assertEquals(3, d.sprayFrame());
        d.update(.8, 5000);
        assertEquals(.8, d.value(), 1e-9);
        assertEquals(0, d.heat());
        assertEquals(.9, d.update(.9, 5100).value(), 1e-9);
    }

    @Test
    void enragedAndInvulnerableStyles() {
        TopRenderer r = renderer();
        BossView enraged = new BossView(UUID.randomUUID(), null, Component.text("x"), 1, 0.3, 0, 0, null, true, false, 0);
        PackGlyphs.Walk w = walk(r.boss(enraged, Component.text("x"), Drain.still(0.3), HudSettings.Scale.NORMAL, 3));
        assertTrue(w.has("hud.boss.frame_enrage"));
        assertFalse(w.prefixed("hud.boss.enrage_").isEmpty());
        BossView inv = new BossView(UUID.randomUUID(), null, Component.text("x"), 1, 0.5, 0, 0, null, false, true, 0);
        PackGlyphs.Walk w2 = walk(r.boss(inv, Component.text("x"), Drain.still(0.5), HudSettings.Scale.NORMAL, 3));
        assertFalse(w2.prefixed("hud.boss.shield_").isEmpty());
    }

    @Test
    void toastFramesTheTextAndIcon() {
        TopRenderer r = renderer();
        Toast t = Toast.of(Toast.Kind.LOOT, Component.text("+ 희귀 롱소드")).withIcon("icon.currency.gold");
        PackGlyphs.Walk w = walk(r.toast(t));
        assertEquals(0, w.pen());
        PackGlyphs.Placed left = w.first("hud.toast.left_loot");
        PackGlyphs.Placed right = w.first("hud.toast.right");
        PackGlyphs.Placed icon = w.first("icon.currency.gold");
        int capPx = HudLine.pixelWidth(PACK.get("hud.toast.left_loot"));
        assertEquals(14, capPx);
        assertEquals(left.x() + capPx + CFG.toastMargin, icon.x());
        int total = right.right() - left.x() + 1;
        assertEquals(-Math.floorDiv(total, 2), left.x());
    }

    @Test
    void everyToastKindHasItsCap() {
        TopRenderer r = renderer();
        for (Toast.Kind k : Toast.Kind.values()) {
            PackGlyphs.Walk w = walk(r.toast(Toast.of(k, Component.text("알림"))));
            assertTrue(w.has("hud.toast.left_" + k.id()), k.name());
        }
    }

    @Test
    void glyphReadyNeedsTheTextFont() {
        assertTrue(renderer().glyphReady());
        assertFalse(new TopRenderer(new HudArt(PACK, CFG), CFG, null).glyphReady());
    }
}
