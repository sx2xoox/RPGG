package gg.resona.hud.dialogue;

import java.util.ArrayList;
import java.util.List;

/**
 * Pixel layout of the HUD dialogue box (docs/modules/hud_dialogue.md §3–§4). Pure constants and arithmetic, no
 * Bukkit. Every x is a GUI pixel relative to the screen centre (the action-bar line is centred on W/2); every vertical
 * position is a distance {@code b} from the bottom of the screen (row y = H − b). Bitmap glyphs carry their height in
 * the pack ({@code ascent = b − 65}); text uses the Galmuri line font whose Hangul top is at H − b ({@code top = 78 − b}).
 */
public final class DialogueLayout {

    private DialogueLayout() {
    }

    // ------------------------------------------------------------------ coordinate system (§3)

    /** Glyph ascent whose top row is at H − b. */
    public static int glyphAscent(int b) {
        return b - 65;
    }

    /** Line font top (screen_fonts.json) whose Hangul top is at H − b, both faces. */
    public static int fontTop(int b) {
        return 78 - b;
    }

    /** Leftmost and rightmost pixel any piece may use (fits the narrowest vanilla GUI, 320 px). */
    public static final int MIN_X = -158;
    public static final int MAX_X = 157;
    /** Highest row any piece may reach (4-row choice box lid). */
    public static final int MAX_B = 187;

    // ------------------------------------------------------------------ main box (§4.1)

    public static final int BOX_L_X = -158;
    public static final int BOX_R_X = 0;
    public static final int BOX_HALF_W = 158;
    public static final int BOX_TOP_B = 112;

    public static final int PORTRAIT_FRAME_X = -152;
    public static final int PORTRAIT_FRAME_B = 105;
    public static final int PORTRAIT_X = -148;
    public static final int PORTRAIT_B = 101;

    /** Name tab: left cap, mid runs, slanted right cap. */
    public static final int TAB_LEFT_X = -92;
    public static final int TAB_LEFT_X_NO_PORTRAIT = -152;
    public static final int TAB_LEFT_W = 8;
    public static final int TAB_RIGHT_W = 14;
    public static final int TAB_B = 120;
    /** The tab's right cap must end at or left of this column. */
    public static final int TAB_MAX_RIGHT = 151;
    /** Mid runs of the tab (largest first); their sum (255) is the longest mid. */
    public static final int[] TAB_RUNS = {128, 64, 32, 16, 8, 4, 2, 1};
    public static final int TAB_MAX_MID = 255;
    /** Gap between the name and the role/place, and padding after the last text in the tab. */
    public static final int TAB_ROLE_GAP = 5;
    public static final int TAB_PAD = 4;

    /** Name (heading face) and role/place (body face) baselines inside the tab. */
    public static final int NAME_B = 118;
    public static final int ROLE_B = 116;

    /**
     * Body text. The width stops 6 px short of the hint row's right edge (advance ends at x 144, the last glyph
     * paints to 142, its shadow to 143): a full third line used to run into the box frame on the right.
     */
    public static final int BODY_X = -88;
    public static final int BODY_W = 232;
    public static final int BODY_X_NO_PORTRAIT = -148;
    public static final int BODY_W_NO_PORTRAIT = 292;
    public static final int[] BODY_B = {101, 88, 75};
    public static final int LINES_PER_PAGE = 3;

    /** Continue arrow / end mark. */
    public static final int ARROW_X = 140;
    public static final int ARROW_B = 64;
    public static final int ARROW_B_UP = 63;
    /** Arrow bob period in ticks. */
    public static final int ARROW_PERIOD = 8;

    /** Hint row (key chips + labels), right aligned so the last label ends at x {@link #HINT_END}. */
    public static final int HINT_END = 149;
    public static final int HINT_B = 55;
    public static final int HINT_TEXT_B = 54;
    public static final int HINT_CHIP_GAP = 3;
    public static final int HINT_GROUP_GAP = 6;
    /** Gap between the selection description and the hint group on its right. */
    public static final int DESC_GAP = 6;

    /** Quest card markers sit in front of the body line (marker 9 px + 3 px gap). */
    public static final int CARD_MARK_W = 9;
    public static final int CARD_TEXT_DX = 12;

    // ------------------------------------------------------------------ choice box (§4.3)

    public static final int CHOICE_X = 0;
    public static final int CHOICE_W = 158;
    public static final int CHOICE_ROWS = 4;
    public static final int CHOICE_BOTTOM_B = 126;
    /** Number centre and label left edge inside a row. */
    public static final int CHOICE_NUM_CX = 11;
    public static final int CHOICE_LABEL_X = 20;
    public static final int CHOICE_LABEL_W = 128;

    /** Top row (b) of choice row k (k = 0 is the bottom row). */
    public static int choiceRowB(int k) {
        return 140 + 14 * k;
    }

    /** Text b (Hangul top) of choice row k. */
    public static int choiceTextB(int k) {
        return 138 + 14 * k;
    }

    /** Top row of the lid of an n-row box. */
    public static int choiceTopB(int n) {
        return 131 + 14 * n;
    }

    /** Row k (0 = bottom) of choice i (0 = first, drawn on top) in an n-row box. */
    public static int rowOf(int index, int n) {
        return n - 1 - index;
    }

    // ------------------------------------------------------------------ line font tops (§5.1)

    /** Body face tops the HUD needs (choice rows 3..0, role, body 1..3, hint row). */
    public static final int[] BODY_TOPS = {-102, -88, -74, -60, -38, -23, -10, 3, 24};
    /** Heading face tops (name). */
    public static final int[] HEADING_TOPS = {-40};

    // ------------------------------------------------------------------ arithmetic

    /** Mid-run widths that add up to {@code width} (largest first); empty for 0. */
    public static List<Integer> tabRuns(int width) {
        int w = Math.clamp(width, 0, TAB_MAX_MID);
        List<Integer> out = new ArrayList<>(8);
        for (int r : TAB_RUNS) {
            if ((w & r) != 0) out.add(r);
        }
        return out;
    }

    /** Left x of the name tab's left cap. */
    public static int tabLeft(boolean portrait) {
        return portrait ? TAB_LEFT_X : TAB_LEFT_X_NO_PORTRAIT;
    }

    /** Left x of the name text (and of the tab's mid runs). */
    public static int nameX(boolean portrait) {
        return tabLeft(portrait) + TAB_LEFT_W;
    }

    /** Widest tab mid that keeps the right cap inside {@link #TAB_MAX_RIGHT}. */
    public static int maxTabMid(boolean portrait) {
        int room = TAB_MAX_RIGHT + 1 - TAB_RIGHT_W - nameX(portrait);
        return Math.min(TAB_MAX_MID, room);
    }

    /** Mid width of the tab for a name of width {@code nameW} and a role of width {@code roleW} (0 = no role). */
    public static int tabMid(int nameW, int roleW) {
        return nameW + (roleW > 0 ? TAB_ROLE_GAP + roleW : 0) + TAB_PAD;
    }

    public static int bodyX(boolean portrait) {
        return portrait ? BODY_X : BODY_X_NO_PORTRAIT;
    }

    public static int bodyWidth(boolean portrait) {
        return portrait ? BODY_W : BODY_W_NO_PORTRAIT;
    }

    /** One group of the hint row: a key chip of {@code chipW} pixels and a label of {@code labelW} (0 = none). */
    public record HintGroup(String chip, int chipW, int labelW) {
        int width() {
            return chipW + (labelW > 0 ? HINT_CHIP_GAP + labelW : 0);
        }
    }

    /** Where a hint group lands: chip left x and label left x. */
    public record HintPlace(int chipX, int labelX) {
    }

    /** Total width of a hint row. */
    public static int hintWidth(List<HintGroup> groups) {
        int w = 0;
        for (int i = 0; i < groups.size(); i++) {
            if (i > 0) w += HINT_GROUP_GAP;
            w += groups.get(i).width();
        }
        return w;
    }

    /** Left x of a hint row of {@code width} ending at {@link #HINT_END}. */
    public static int hintStart(int width) {
        return HINT_END + 1 - width;
    }

    /** Places the groups right aligned. */
    public static List<HintPlace> placeHints(List<HintGroup> groups) {
        List<HintPlace> out = new ArrayList<>(groups.size());
        int x = hintStart(hintWidth(groups));
        for (HintGroup g : groups) {
            out.add(new HintPlace(x, g.labelW() > 0 ? x + g.chipW() + HINT_CHIP_GAP : x + g.chipW()));
            x += g.width() + HINT_GROUP_GAP;
        }
        return out;
    }

    /** Width left for the selection description in front of a hint row of {@code hintWidth}. */
    public static int descWidth(boolean portrait, int hintWidth) {
        return hintStart(hintWidth) - DESC_GAP - bodyX(portrait);
    }
}
