package gg.resona.ui.world;

import gg.resona.npc.model.NpcKind;
import net.kyori.adventure.text.format.TextColor;

import java.util.Locale;

/**
 * Colours, glyph names and geometry of world plates (docs/modules/npc_presentation.md §4-§5). Palette values are copied
 * from {@code resourcepack/palette.yml}; glyph names and pixel metrics must match {@code tools/pack/gen/plates.py} and
 * {@code resourcepack/glyphs/plate.yml}.
 */
public final class PlateStyle {

    private PlateStyle() {
    }

    // ------------------------------------------------------------------ palette (resourcepack/palette.yml)

    public static final TextColor UI_TEXT = TextColor.color(0xEDE6D6);      // ui.3
    public static final TextColor UI_MUTED = TextColor.color(0x9A9384);     // ui.2
    public static final TextColor GOLD_5 = TextColor.color(0xFDE9A8);       // gold.5
    public static final TextColor MP_3 = TextColor.color(0xB0E0FF);         // mp.3
    public static final TextColor HP_3 = TextColor.color(0xFF9E8F);         // hp.3
    public static final TextColor VIO_5 = TextColor.color(0xEADAFF);        // vio.5
    public static final TextColor STEEL_3 = TextColor.color(0xD0D7DD);      // material.steel.3
    public static final TextColor PARCH_4 = TextColor.color(0xE6D6B0);      // parch.4
    public static final TextColor PARCH_5 = TextColor.color(0xF6EEDB);      // parch.5
    public static final TextColor CYAN_5 = TextColor.color(0xC9F6FF);       // cyan.5

    // ------------------------------------------------------------------ geometry (tools/pack/gen/plates.py)

    /** Blocks per text pixel at display scale 1. */
    public static final float PX = 0.025f;
    /** Left/right padding between the plate rim and the widest line. */
    public static final int PAD = 4;
    /** Width of a plate cap glyph (the body runs fill between the caps). */
    public static final int CAP = 3;
    /** Smallest plate width (two gems need room). */
    public static final int MIN_WIDTH = 18;
    /** Gem canvas size and left x (right gem at {@code width - GEM_X - GEM_SIZE}). */
    public static final int GEM_SIZE = 7;
    public static final int GEM_X = 1;
    /** Kind pointer under the middle of the bottom rim (NPC and dummy plates). */
    public static final int POINTER_WIDTH = 9;
    /** Pixels the pointer hangs below the plate's bottom rim. */
    public static final int POINTER_DROP = 5;
    /** Gap between an inline role icon (9 px) and its text. */
    public static final int ICON_GAP = 2;
    public static final int ICON_WIDTH = 9;
    /** Body run widths, largest first. */
    public static final int[] RUNS = {128, 64, 32, 16, 8, 4, 2, 1};
    /** Line fonts: heading glyph tops at line top - 1 (name row), body at + 16 (second row) and + 0 (single body row). */
    public static final int HEADING_TOP = 5;
    public static final int BODY_SECOND_TOP = 22;
    public static final int BODY_SINGLE_TOP = 6;
    /** Gems rise this many pixels above the plate top. */
    public static final int GEM_RISE = 3;
    /** Front layer distance toward the camera (per unit of scale, at least this much). */
    public static final float FRONT_DEPTH = 0.015f;

    /** Plate sizes: pixel height and how far the plate's bottom edge sits below the display origin. */
    public enum Size {
        /** Two rows (name + role), 33 px. */
        TALL(33, 21),
        /** One row, 18 px. */
        SHORT(18, 6);

        public final int height;
        /**
         * Pixels from the display origin (one text line grows up from it) down to the plate's bottom edge: the plate
         * top is 5 px above the line top and the line top is 9 px above the origin, plus 2 px measured in the client
         * (screens/npc/plates/r0: the plate sat about 2 px lower than that model at every scale).
         */
        public final int belowOrigin;

        Size(int height, int belowOrigin) {
            this.height = height;
            this.belowOrigin = belowOrigin;
        }

        public String glyph(String part) {
            return "plate." + name().toLowerCase(Locale.ROOT) + "." + part;
        }
    }

    // ------------------------------------------------------------------ kinds

    /** Gem glyph of an NPC kind. */
    public static String gem(NpcKind kind) {
        return "plate.gem." + kind.id();
    }

    /** Pointer glyph of a kind ({@code merchant}, ..., {@code guard} for the dummy) under a plate of this size. */
    public static String pointer(String kind, Size size) {
        return "plate.pointer." + kind + (size == Size.TALL ? "@tall" : "");
    }

    /** Pointer of the training dummy plate (same steel as its gem). */
    public static final String POINTER_DUMMY = "guard";

    /** Role line colour of an NPC kind. */
    public static TextColor roleColor(NpcKind kind) {
        return switch (kind) {
            case MERCHANT -> GOLD_5;
            case FACILITY -> MP_3;
            case TRAINER -> HP_3;
            case RIFT -> VIO_5;
            case GUARD -> STEEL_3;
            case RESIDENT -> PARCH_5;
        };
    }

    public static final String GEM_SHRINE = "plate.gem.shrine";
    public static final String GEM_SHRINE_IDLE = "plate.gem.shrine_idle";
    public static final String GEM_STATUE = "plate.gem.statue";
    public static final String GEM_RIFT = "plate.gem.rift";
    public static final String GEM_DUMMY = "plate.gem.guard";

    /** Gem of an item rarity id ({@code rare}). */
    public static String rarityGem(String rarity) {
        return "plate.gem.rarity_" + rarity.toLowerCase(Locale.ROOT);
    }

    /** Plate copy of an NPC role icon ({@code icon.ui.npc_merchant} → {@code plate.icon.merchant}), or null. */
    public static String plateIcon(String roleIcon, boolean roleRow) {
        String id = NpcKind.iconId(roleIcon);
        if (id == null) return null;
        return "plate.icon." + id + (roleRow ? "@role" : "");
    }
}
