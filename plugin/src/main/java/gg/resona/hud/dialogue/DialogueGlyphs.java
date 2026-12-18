package gg.resona.hud.dialogue;

import gg.resona.core.text.Glyphs;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.text.FontMetrics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Glyph names of the HUD dialogue (the contract with the ART track, docs/modules/hud_dialogue.md §16) and the check
 * that decides whether the HUD box can be drawn at all (§12.2). Widths always come from {@code glyphs.json}.
 */
public final class DialogueGlyphs {

    public static final String PREFIX = "hud.dialogue.";
    public static final String BOX_L = PREFIX + "box.l";
    public static final String BOX_R = PREFIX + "box.r";
    public static final String PORTRAIT_FRAME = PREFIX + "portrait_frame";
    public static final String TAB_LEFT = PREFIX + "tab.left";
    public static final String TAB_RIGHT = PREFIX + "tab.right";
    public static final String NEXT_0 = PREFIX + "next_0";
    public static final String NEXT_1 = PREFIX + "next_1";
    public static final String END = PREFIX + "end";
    public static final String KEY_F = PREFIX + "key.f";
    public static final String KEY_SHIFT = PREFIX + "key.shift";
    public static final String KEY_WHEEL = PREFIX + "key.wheel";
    public static final String KEY_LMB = PREFIX + "key.lmb";
    public static final String KEY_RMB = PREFIX + "key.rmb";
    public static final String KEY_1_4 = PREFIX + "key.1_4";
    public static final String CHOICES_BOTTOM = PREFIX + "choices.bottom";
    public static final String CARD_OBJECTIVE = PREFIX + "card.objective";
    public static final String CARD_REWARD = PREFIX + "card.reward";
    /** Portrait variant suffix (font {@code resona:screen_dlg}, ascent 36). */
    public static final String PORTRAIT_VARIANT = "@dlg";

    /** Widths of the key chips in the contract (used when the pack is not there, e.g. tests). */
    public static final int W_F = 11, W_SHIFT = 26, W_WHEEL = 9, W_LMB = 9, W_RMB = 9, W_1_4 = 18;

    private DialogueGlyphs() {
    }

    public static String tabMid(int run) {
        return PREFIX + "tab.mid_" + run;
    }

    public static String choiceTop(int n) {
        return PREFIX + "choices.top_" + n;
    }

    /** Row k (0 = bottom): plain, {@code .selected} or {@code .locked}. */
    public static String choiceRow(int k, boolean selected, boolean locked) {
        return PREFIX + "choices.row_" + k + (locked ? ".locked" : selected ? ".selected" : "");
    }

    public static String card(String kind) {
        return PREFIX + "card." + kind;
    }

    /** The dialogue portrait glyph of a portrait id. */
    public static String portrait(String id) {
        return Art.portrait(id) + PORTRAIT_VARIANT;
    }

    /** Every glyph the box needs (a missing one disables the HUD dialogue). Card markers and mouse chips are optional. */
    public static List<String> required() {
        List<String> out = new ArrayList<>(List.of(BOX_L, BOX_R, PORTRAIT_FRAME, TAB_LEFT, TAB_RIGHT, NEXT_0, NEXT_1, END,
                KEY_F, KEY_SHIFT, KEY_WHEEL, KEY_1_4, CHOICES_BOTTOM));
        for (int r : DialogueLayout.TAB_RUNS) out.add(tabMid(r));
        for (int n = 1; n <= DialogueLayout.CHOICE_ROWS; n++) out.add(choiceTop(n));
        for (int k = 0; k < DialogueLayout.CHOICE_ROWS; k++) {
            out.add(choiceRow(k, false, false));
            out.add(choiceRow(k, true, false));
            out.add(choiceRow(k, false, true));
        }
        return out;
    }

    /**
     * Why the HUD box cannot be drawn with this pack, or null when it can: a missing line font (§5.1) or a missing
     * glyph of the contract (§16).
     */
    public static String unavailable(Predicate<String> hasGlyph, FontMetrics metrics) {
        List<String> missing = new ArrayList<>();
        for (String g : required()) if (!hasGlyph.test(g)) missing.add(g);
        List<String> fonts = new ArrayList<>();
        try {
            FontMetrics.Face body = metrics.body();
            for (int t : DialogueLayout.BODY_TOPS) if (!body.hasLine(t)) fonts.add("body_" + t);
            FontMetrics.Face heading = metrics.heading();
            for (int t : DialogueLayout.HEADING_TOPS) if (!heading.hasLine(t)) fonts.add("heading_" + t);
        } catch (RuntimeException ex) {
            fonts.add("screen_fonts.json (" + ex.getMessage() + ")");
        }
        if (missing.isEmpty() && fonts.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        if (!fonts.isEmpty()) sb.append("line fonts ").append(fonts);
        if (!missing.isEmpty()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(missing.size()).append(" glyph(s) ").append(missing.size() > 6 ? missing.subList(0, 6) + "…" : missing);
        }
        return sb.toString();
    }

    public static String unavailable() {
        return unavailable(Glyphs::has, FontMetrics.bundled());
    }
}
