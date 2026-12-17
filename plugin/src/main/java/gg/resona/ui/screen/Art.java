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

    /** Button plate styles. */
    public enum Style { NORMAL, PRIMARY, DANGER }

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

    /** Engraved divider (284x5 at x -54) inside the body line with the given top (22..118, 142..202). */
    public static String divider(int top) {
        return "screen.divider@y" + top;
    }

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
