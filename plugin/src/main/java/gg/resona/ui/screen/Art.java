package gg.resona.ui.screen;

import gg.resona.core.util.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Names of the screen art (glyphs in {@code resourcepack/glyphs/screen.yml}, drawn by
 * {@code tools/pack/gen/screens.py}) and the button items. Row pieces exist for slot rows 0..5
 * ({@code name} = row 0, {@code name@rN} = row N). All listed in docs/modules/screen.md.
 */
public final class Art {

    private Art() {
    }

    /** Invisible item model (tooltip-only slots on wide plates and option bars). */
    public static final String BLANK_MODEL = "screen/blank";
    /** Option bullet (dialogue responses, list entries without an icon). */
    public static final String OPTION_MODEL = "screen/option";

    /** Button plate styles. {@code DISABLED}: dim iron plate for an unavailable action (draw the label in DIM/MUTED). */
    public enum Style { NORMAL, PRIMARY, DANGER, DISABLED }

    /** Row variant of a slot-row piece: {@code base} for row 0, {@code base@rN} below. */
    public static String row(String base, int row) {
        return row <= 0 ? base : base + "@r" + row;
    }

    /** Recessed 18x18 well at a slot (draw at x = {@link Grid#slotX}). */
    public static String well(int row) {
        return row("screen.well", row);
    }

    /** Raised button seat (18x18) at a slot. */
    public static String seat(int row, boolean active) {
        return row(active ? "screen.seat.active" : "screen.seat", row);
    }

    /** Pixels the ornament extends left of / above its slot well. */
    public static final int ORNATE_PAD = 5;

    /** Ornamental frame (28x28) around a focus slot (draw at x = slotX - {@link #ORNATE_PAD}). */
    public static String ornate(int row) {
        return row("screen.ornate", row);
    }

    /** Wide button plate covering {@code cells} slots (3 or 5), draw at x = slotX(first col). */
    public static String button(int cells, Style style, int row) {
        String s = switch (style) {
            case NORMAL -> "";
            case PRIMARY -> ".primary";
            case DANGER -> ".danger";
            case DISABLED -> ".disabled";
        };
        return row("screen.button." + cells + s, row);
    }

    /** Option bar across the chest width (x 6..169), draw at x = 6. */
    public static String option(int row) {
        return row("screen.option", row);
    }

    /** Option bar in the selected state. */
    public static String optionSelected(int row) {
        return row("screen.option.selected", row);
    }

    public static final int OPTION_X = 6;

    /** Engraved side panel (52x105, y 19..123) for the empty wings of list screens; same image both sides. */
    public static final String WING = "screen.wing";
    public static final int WING_LEFT_X = -57;
    public static final int WING_RIGHT_X = 182;

    /** Portrait frame (56x56) in the left wing, draw at x = {@link #PORTRAIT_X}; portrait art 48x48 inside. */
    public static final String PORTRAIT_FRAME = "screen.portrait.frame";
    public static final int PORTRAIT_X = -60;
    public static final int PORTRAIT_INNER_X = -56;
    /** Portrait glyph for an id ({@code screen.portrait.<id>}, 48x48, top at y 23). */
    public static String portrait(String id) {
        return "screen.portrait." + id;
    }
    public static final String PORTRAIT_UNKNOWN = "screen.portrait.unknown";

    /** Hanging banner (56 x 100) in the left or right wing, colored by a palette ramp. */
    public static String banner(String ramp) {
        return "screen.banner." + ramp;
    }

    public static final int BANNER_LEFT_X = -58;
    public static final int BANNER_RIGHT_X = 178;

    /** Emblem offset from the banner's left edge (the emblem's top is at y 40). */
    public static final int BANNER_EMBLEM_DX = 20;

    /** 16x16 class emblem placed on a banner (x = banner x + {@link #BANNER_EMBLEM_DX}, y 40). */
    public static String bannerEmblem(String classId) {
        return "screen.emblem." + classId;
    }

    /** Class card (138x36, two slot rows) with its wells in column 3 ({@code l}) or 5 ({@code r}). */
    public static String card(boolean left, int row) {
        return row(left ? "screen.card.l" : "screen.card.r", row);
    }

    /** 2x24 bar on a card's outer edge, tinted with the class color. */
    public static String cardAccent(int row) {
        return row("screen.card.accent", row);
    }

    /** Left edge of {@link #divider(int)}. */
    public static final int DIVIDER_X = -38;

    /** Engraved divider (252x5 at {@link #DIVIDER_X}) inside the body line with the given top (22..118, 142..202). */
    public static String divider(int top) {
        return "screen.divider@y" + top;
    }

    // ------------------------------------------------------------------ title, plates, crests

    /** Title ornaments either side of the heading (header floor y 4..15). Long: 46 px, short: 16 px. */
    public static final String FLOURISH_L = "screen.title.flourish.l";
    public static final String FLOURISH_R = "screen.title.flourish.r";
    public static final String FLOURISH_SHORT_L = "screen.title.flourish_short.l";
    public static final String FLOURISH_SHORT_R = "screen.title.flourish_short.r";
    /** Gap between the heading text and its ornaments. */
    public static final int FLOURISH_GAP = 4;

    /** Speaker name plate (130 x 16) in the dialogue header, draw at x {@link #SPEAKER_X} (y 2..17). */
    public static final String SPEAKER = "screen.speaker";
    public static final int SPEAKER_X = -60;
    /** Name text on the speaker plate: left edge and room. */
    public static final int SPEAKER_TEXT_X = -49;
    public static final int SPEAKER_TEXT_WIDTH = 104;

    /** Pick plate over 4 slot cells (icon well + label), draw at x = slotX(first col); label at slotX + {@link #CHOICE_LABEL_DX}. */
    public static String choice(boolean selected, int row) {
        return row(selected ? "screen.choice.selected" : "screen.choice", row);
    }

    public static final int CHOICE_LABEL_DX = 21;
    public static final int CHOICE_LABEL_WIDTH = 57;

    /** Footer rail behind a button row (164 x 18), draw at x {@link #OPTION_X}. */
    public static String navbar(int row) {
        return row("screen.navbar", row);
    }

    /** Where a 32x32 class crest is drawn ({@code screen.crest.<id>[@variant]}). */
    public enum CrestAt {
        /** Class card in rows 0-1 (y 19). */
        CARD_TOP(""),
        /** Class card in rows 2-3 (y 55). */
        CARD_BOTTOM("@card2"),
        /** On the class banner (x {@link #BANNER_CREST_X}, y 32). */
        BANNER("@banner"),
        /** Inside the medallion (x {@link #MEDAL_CREST_X}, y 25). */
        MEDAL("@medal");

        final String suffix;

        CrestAt(String suffix) {
            this.suffix = suffix;
        }
    }

    /** 32x32 heraldic class crest (drawn by tools/pack/gen/screen_crests.py). */
    public static String crest(String classId, CrestAt at) {
        return "screen.crest." + classId + at.suffix;
    }

    public static final int CREST_SIZE = 32;
    public static final int BANNER_CREST_X = BANNER_LEFT_X + 12;

    /** Round medallion (46x46) behind a crest, x {@link #MEDAL_X}, y 18..63; danger = violet studs, red ring. */
    public static String medallion(boolean danger) {
        return danger ? "screen.medallion.danger" : "screen.medallion";
    }

    public static final int MEDAL_X = 65;
    public static final int MEDAL_CREST_X = MEDAL_X + 7;
    /** Medallion occupies rows 0..2 down to y 63; text below starts at body top 70. */
    public static final int MEDAL_TEXT_TOP = 70;

    /** Recessed fact panel (228x37) at x 2, y 32: three body lines with tops 34, 46, 58. */
    public static final String FACTS = "screen.facts";
    public static final int FACTS_X = 2;

    /**
     * Lower-panel table (284x61 at x -54, y 140: header line 142, four striped rows 154..190), in two
     * 142 px halves because a glyph must fit the client's 256 px atlas page.
     */
    public static final String TABLE_L = "screen.table.l";
    public static final String TABLE_R = "screen.table.r";
    public static final int TABLE_X = -54;
    public static final int TABLE_R_X = TABLE_X + 142;

    /** Text input (anvil) frames. */
    public static final String INPUT_FULL = "screen.frame.input";
    public static final String INPUT_INVENTORY = "screen.frame.input_inventory";

    // ------------------------------------------------------------------ items

    /** GUI-only icon item with a tooltip. */
    public static ItemStack icon(String model, Component name, List<Component> lore) {
        ItemBuilder b = ItemBuilder.of(Material.PAPER).model(model).name(name);
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        return b.hideVanillaTooltip().menuItem().build();
    }

    /** Invisible slot item carrying only a tooltip. */
    public static ItemStack blank(Component name, List<Component> lore) {
        return icon(BLANK_MODEL, name, lore);
    }

    /** A copy of an icon flagged as GUI-only (for item stacks built elsewhere). */
    public static ItemStack display(ItemStack stack) {
        return ItemBuilder.of(stack.clone()).hideVanillaTooltip().menuItem().build();
    }
}
