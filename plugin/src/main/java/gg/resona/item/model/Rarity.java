package gg.resona.item.model;

import gg.resona.core.balance.Balance;
import gg.resona.core.text.Palette;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import java.util.Locale;

/**
 * Item rarity. Affix counts follow the GDD (0/1/2/3/4/4+unique). Name colors come from {@link Palette};
 * {@link #glowColor()} is the nearest legacy team color used for ground-drop glow outlines.
 * The tooltip frame ({@code tooltip_style}) is {@code resona:<id>}; set items use {@code resona:set}.
 */
public enum Rarity {
    COMMON(0, Palette.COMMON, NamedTextColor.WHITE),
    UNCOMMON(1, Palette.UNCOMMON, NamedTextColor.GREEN),
    RARE(2, Palette.RARE, NamedTextColor.BLUE),
    EPIC(3, Palette.EPIC, NamedTextColor.LIGHT_PURPLE),
    LEGENDARY(4, Palette.LEGENDARY, NamedTextColor.GOLD),
    MYTHIC(4, Palette.MYTHIC, NamedTextColor.RED);

    private final int affixCount;
    private final TextColor color;
    private final NamedTextColor glowColor;
    private final String id;

    Rarity(int affixCount, TextColor color, NamedTextColor glowColor) {
        this.affixCount = affixCount;
        this.color = color;
        this.glowColor = glowColor;
        this.id = name().toLowerCase(Locale.ROOT);
    }

    /** Random prefix/suffix affixes rolled at generation (excludes implicits and unique affixes). */
    public int affixCount() {
        return affixCount;
    }

    /** Mythic items roll one extra affix from the unique pool. */
    public boolean rollsUniqueBonus() {
        return this == MYTHIC;
    }

    public TextColor color() {
        return color;
    }

    public NamedTextColor glowColor() {
        return glowColor;
    }

    public String id() {
        return id;
    }

    public String langKey() {
        return "item.rarity." + id;
    }

    /** Palette tag name used in MiniMessage ({@code <c:rare>}). */
    public String paletteTag() {
        return id;
    }

    /** Base stat multiplier from {@link Balance#rarityMultiplier(int)}. */
    public double statMultiplier() {
        return Balance.rarityMultiplier(ordinal());
    }

    public boolean atLeast(Rarity other) {
        return ordinal() >= other.ordinal();
    }

    public static Rarity parse(String raw) {
        return valueOf(raw.trim().toUpperCase(Locale.ROOT));
    }

    public static Rarity parseOrNull(String raw) {
        if (raw == null) return null;
        try {
            return parse(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static final Rarity[] VALUES = values();
}
