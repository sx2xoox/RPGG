package gg.resona.dungeon.content;

import java.util.Locale;

/**
 * Block roles of a rift palette ({@code style:} section of a rift theme). Roles marked oriented get their facing,
 * half or axis added by the builder, so the palette names the plain block ({@code stone_brick_stairs}).
 */
public enum StyleRole {
    FLOOR(true, false),
    FLOOR_ALT(true, false),
    FLOOR_ACCENT(true, false),
    FLOOR_INLAY(true, false),
    WALL(true, false),
    WALL_BASE(true, false),
    WALL_TRIM(true, false),
    /** Window or relief set into the wall between pilasters. Optional. */
    WALL_PANEL(false, false),
    /** Light source placed behind {@link #WALL_PANEL} (lit glass). Optional. */
    PANEL_LIGHT(false, false),
    PILLAR(true, false),
    PILLAR_BASE(true, false),
    PILLAR_CAP(true, false),
    /** Stairs block; facing and half are added. */
    STAIRS(true, true),
    /** Slab block; type is added. */
    SLAB(true, true),
    CEILING(true, false),
    /** Ceiling beam; {@code axis} is added when the theme sets {@code beam_axis: true}. */
    BEAM(true, false),
    /** Hanging light with its state ({@code lantern[hanging=true]}). */
    LIGHT_HANGING(true, false),
    /** Chain the hanging light hangs from. */
    LIGHT_CHAIN(true, false),
    /** Wall torch block; facing is added. */
    LIGHT_WALL(true, true),
    /** Full light block (pedestal tops, inlays). */
    LIGHT_BLOCK(true, false),
    /** Fire bowl on pedestals in arenas. */
    BRAZIER(true, false),
    /** Door seal during waves; bars or panes, connections are added. */
    SEAL(true, true),
    /** Seal of the guardian door until the rift meter is full. */
    BOSS_SEAL(true, true),
    DOOR_FRAME(true, false),
    DECO_CORNER(false, false),
    DECO_FLOOR(false, false),
    DECO_CEILING(false, false),
    /** Carpet under the treasure dais. Optional. */
    RUG(false, false),
    /** Four distinct blocks for the lever room, in order. */
    PUZZLE(false, false),
    /** Exit stone of the start room. */
    EXIT(false, false),
    /** Reward chest; facing is added. */
    CHEST(false, true);

    public final boolean required;
    public final boolean oriented;

    StyleRole(boolean required, boolean oriented) {
        this.required = required;
        this.oriented = oriented;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
