package gg.resona.ui.screen;

/**
 * Screen geometry in GUI pixels, origin = top-left of the vanilla 6-row chest GUI (176 x 222). The
 * screen panel is wider than the chest ({@link #LEFT}..{@link #RIGHT}); only the 9 x 6 chest slots are
 * interactive. Must match {@code tools/pack/gen/screens.py}.
 *
 * <pre>
 *  y   0..16   header band (heading line {@link #HEAD_TOP}, small line {@link #HEAD_SMALL_TOP})
 *  y  17..124  slot rows 0..5 (row r: y 17 + 18r), body text lines {@link #bodyTop(int)}
 *  y 125..138  rail (FULL frame: hides the vanilla "Inventory" label at (8, 128))
 *  y 139..217  lower text panel (FULL frame) or the player inventory (INVENTORY frame)
 * </pre>
 */
public final class Grid {

    private Grid() {
    }

    /** Panel left / right edge (exclusive right) relative to the chest's left edge. */
    public static final int LEFT = -64;
    public static final int RIGHT = 240;
    public static final int WIDTH = RIGHT - LEFT;
    /** The panel is drawn as two glyphs (client font atlas pages are 256 px). */
    public static final int HALF = WIDTH / 2;

    /** Text area of the panel (inside the frame), inclusive left / exclusive right. */
    public static final int TEXT_LEFT = -54;
    public static final int TEXT_RIGHT = 230;
    public static final int TEXT_WIDTH = TEXT_RIGHT - TEXT_LEFT;
    /** Horizontal centre of the panel. */
    public static final int CENTER = (LEFT + RIGHT) / 2;

    /** Chest area (176 wide) used by option bars, inclusive left / exclusive right. */
    public static final int CHEST_LEFT = 0;
    public static final int CHEST_RIGHT = 176;

    public static final int HEAD_TOP = 5;          // heading face
    public static final int HEAD_SMALL_TOP = 6;    // body face, header right side
    public static final int CONTENT_HEADING_TOP = 21;

    public static final int BODY_FIRST = 22;
    public static final int BODY_PITCH = 12;
    /** Last body line inside the slot area (rows 0..5). */
    public static final int BODY_LAST_UPPER = 118;
    /** Lower panel lines (FULL frame). */
    public static final int LOWER_FIRST = 142;
    public static final int LOWER_LAST = 202;

    public static final int ROWS = 6;

    public static int slotX(int col) {
        return 7 + 18 * col;
    }

    public static int slotY(int row) {
        return 17 + 18 * row;
    }

    public static int slot(int row, int col) {
        return row * 9 + col;
    }

    /** Body text top that centres a line on slot row r (22, 40, 58, 76, 94, 112). */
    public static int rowTop(int row) {
        return 22 + 18 * row;
    }

    /** Body grid line k (top = 22 + 12k). */
    public static int bodyTop(int k) {
        return BODY_FIRST + BODY_PITCH * k;
    }

    /** Body lines available between two tops (inclusive), on the 12 px grid. */
    public static int linesBetween(int firstTop, int lastTop) {
        return lastTop < firstTop ? 0 : (lastTop - firstTop) / BODY_PITCH + 1;
    }
}
