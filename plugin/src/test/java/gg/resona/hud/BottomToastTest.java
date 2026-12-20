package gg.resona.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.resona.hud.art.HudArt;
import gg.resona.hud.render.BottomRenderer;
import gg.resona.hud.render.BottomState;
import gg.resona.hud.render.TextFont;
import gg.resona.hud.render.TopRenderer;
import gg.resona.ui.screen.text.FontMetrics;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Notifications stacked in the action bar above the skill bar (docs/modules/hud.md §2): the toast strip variants
 * {@code @toast0..2} and the Galmuri line fonts at {@code toasts.bottom-text-tops} ship in the pack; they are also
 * synthesised here the way the pack build produces them, so the layout and the fallback rules stay checked even
 * if a variant goes missing.
 */
class BottomToastTest {

    private static final HudConfig CFG = HudConfig.defaults();
    private static final List<String> ROWS = List.of("toast0", "toast1", "toast2");
    private static final PackGlyphs PACK = PackGlyphs.INSTANCE.withVariants(ROWS, "hud.toast.", "icon.currency.");
    private static final FontMetrics.Face FACE = withTops(CFG.bottomToastTops).face("body");
    private static final TextFont FONT = TextFont.of(FACE, FACE.font(6));

    /** The bundled metrics plus line fonts at extra tops (as fonts.yml would declare them). */
    private static FontMetrics withTops(int[] tops) {
        try {
            JsonObject root = JsonParser.parseString(Files.readString(Path.of("src/main/resources/screen_fonts.json"))).getAsJsonObject();
            JsonObject fonts = root.getAsJsonObject("faces").getAsJsonObject("body").getAsJsonObject("fonts");
            for (int t : tops) fonts.addProperty(Integer.toString(t), "resona:screen/body_" + t);
            return FontMetrics.read(new ByteArrayInputStream(root.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static BottomState state(Toast... newestFirst) {
        BottomState s = new BottomState();
        s.visible = true;
        s.hp = 1250;
        s.hpMax = 1600;
        s.hpFrac = 1250 / 1600.0;
        s.hpTrailFrac = s.hpFrac;
        s.mp = 300;
        s.mpMax = 400;
        s.mpFrac = 0.75;
        s.mpTrailFrac = 0.75;
        for (int i = 0; i < newestFirst.length; i++) {
            s.toasts[i] = newestFirst[i];
            s.toastIds[i] = i + 1;
        }
        s.toastCount = newestFirst.length;
        return s;
    }

    private static PackGlyphs.Walk walk(Component c) {
        return PACK.walk(c, FACE::advance);
    }

    @Test
    void rowsNeedBothTheArtVariantAndTheLineFont() {
        HudArt art = new HudArt(PACK, CFG);
        assertEquals(3, art.bottomToastRows);
        assertEquals(3, new BottomRenderer(art, CFG, FONT).toastRows());
        // the shipped screen fonts carry the action-bar tops, and the shipped pack the @toast variants:
        // notifications stack in the action bar out of the box, leaving the top lines to compass/plate/boss
        FontMetrics.Face plain = FontMetrics.bundled().face("body");
        assertEquals(3, new BottomRenderer(art, CFG, TextFont.of(plain, plain.font(6))).toastRows());
        assertEquals(0, new BottomRenderer(art, CFG, null).toastRows());
        assertEquals(3, new HudArt(PackGlyphs.INSTANCE, CFG).bottomToastRows);
        // only consecutive rows from the bottom count
        HudArt gap = new HudArt(PACK.without("hud.toast.right@toast1"), CFG);
        assertEquals(1, gap.bottomToastRows);
        assertNull(gap.bottomToasts[1]);
        assertNotNull(gap.bottomToasts[2]);
    }

    @Test
    void topPositionKeepsNotificationsOnTheTitleLines() {
        org.bukkit.configuration.file.YamlConfiguration y = new org.bukkit.configuration.file.YamlConfiguration();
        y.set("toasts.position", "top");
        HudConfig top = HudConfig.load(y, s -> {
            throw new AssertionError(s);
        });
        assertEquals(0, new BottomRenderer(new HudArt(PACK, top), top, FONT).toastRows());
    }

    @Test
    void stripsStackUpwardsCentredAndInTheirRowFonts() {
        BottomRenderer r = new BottomRenderer(new HudArt(PACK, CFG), CFG, FONT);
        Toast newest = Toast.of(Toast.Kind.LOOT, Component.text("+ 희귀 롱소드"));
        Toast older = Toast.of(Toast.Kind.QUEST, Component.text("퀘스트 갱신"));
        Toast oldest = Toast.of(Toast.Kind.INFO, Component.text("알림"));
        PackGlyphs.Walk w = walk(r.glyph(state(newest, older, oldest), HudSettings.Scale.NORMAL));
        assertEquals(0, w.pen(), "line keeps zero advance");
        // row 0 (lowest) is the newest
        PackGlyphs.Placed cap0 = w.first("hud.toast.left_loot@toast0");
        PackGlyphs.Placed cap1 = w.first("hud.toast.left_quest@toast1");
        PackGlyphs.Placed cap2 = w.first("hud.toast.left_info@toast2");
        for (PackGlyphs.Placed cap : List.of(cap0, cap1, cap2)) {
            String row = cap.name().substring(cap.name().indexOf('@'));
            PackGlyphs.Placed right = w.first("hud.toast.right" + row);
            int left = cap.x();
            int last = right.x() + right.width() - 2;   // last pixel column of the right cap
            assertTrue(Math.abs(left + last) <= 1, "strip " + row + " centred: " + left + ".." + last);
            // the middle run sums to the inner width
            int mid = w.prefixed("hud.toast.mid_").stream().filter(p -> p.name().endsWith(row))
                    .mapToInt(p -> Integer.parseInt(p.name().substring("hud.toast.mid_".length(), p.name().indexOf('@')))).sum();
            assertEquals(right.x() - (cap.x() + cap.width() - 1), mid, "middle runs fill the strip " + row);
        }
        assertFalse(w.has("hud.toast.left_loot"), "no base (title line) glyphs in the action bar");
        // the bars are still drawn
        assertTrue(w.has("hud.hp.frame") && w.has("hud.mp.frame"));
    }

    @Test
    void textUsesTheRowLineFont() {
        BottomRenderer r = new BottomRenderer(new HudArt(PACK, CFG), CFG, FONT);
        Component c = r.glyph(state(Toast.of(Toast.Kind.INFO, Component.text("가")), Toast.of(Toast.Kind.INFO, Component.text("나"))),
                HudSettings.Scale.NORMAL);
        String json = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(c);
        assertTrue(json.contains("resona:screen/body_" + CFG.bottomToastTops[0]), json);
        assertTrue(json.contains("resona:screen/body_" + CFG.bottomToastTops[1]), json);
        assertFalse(json.contains("resona:screen/body_6\""), "title-line font must not be used in the action bar");
    }

    @Test
    void sameStripLayoutAsTheTitleLine() {
        Toast t = Toast.of(Toast.Kind.WARN, Component.text("공명력이 부족합니다"));
        BottomRenderer r = new BottomRenderer(new HudArt(PACK, CFG), CFG, FONT);
        PackGlyphs.Walk bottom = walk(r.glyph(state(t), HudSettings.Scale.NORMAL));
        PackGlyphs.Walk top = walk(new TopRenderer(new HudArt(PACK, CFG), CFG, FONT).toast(t));
        assertEquals(top.first("hud.toast.left_warn").x(), bottom.first("hud.toast.left_warn@toast0").x());
        assertEquals(top.first("hud.toast.right").x(), bottom.first("hud.toast.right@toast0").x());
    }

    @Test
    void currencyIconUsesTheRowVariantOrIsLeftOut() {
        Toast t = Toast.of(Toast.Kind.LOOT, Component.text("+120 골드")).withIcon("icon.currency.gold");
        BottomRenderer r = new BottomRenderer(new HudArt(PACK, CFG), CFG, FONT);
        PackGlyphs.Walk w = walk(r.glyph(state(t), HudSettings.Scale.NORMAL));
        assertTrue(w.has("icon.currency.gold@toast0"));
        assertFalse(w.has("icon.currency.gold"));
        PackGlyphs noIcon = PACK.without("icon.currency.gold@toast0");
        BottomRenderer r2 = new BottomRenderer(new HudArt(noIcon, CFG), CFG, FONT);
        PackGlyphs.Walk w2 = noIcon.walk(r2.glyph(state(t), HudSettings.Scale.NORMAL), FACE::advance);
        assertFalse(w2.has("icon.currency.gold"), "an icon at the wrong height is worse than none");
        assertFalse(w2.has("icon.currency.gold@toast0"));
    }

    @Test
    void signatureFollowsTheShownNotifications() {
        gg.resona.hud.layout.Sig sig = new gg.resona.hud.layout.Sig();
        BottomState a = state(Toast.of(Toast.Kind.INFO, Component.text("a")));
        long s1 = a.signature(sig);
        a.toastIds[0] = 99;
        assertTrue(s1 != a.signature(sig), "a merged/replaced notification resends the line");
        a.toastCount = 0;
        assertTrue(s1 != a.signature(sig));
    }
}
