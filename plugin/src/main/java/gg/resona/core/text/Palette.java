package gg.resona.core.text;

import net.kyori.adventure.text.format.TextColor;

/**
 * Design tokens. Every colored text in the plugin uses these constants (or the matching
 * MiniMessage tags registered in {@link Text}) so the whole UI stays consistent.
 * MiniMessage tags: {@code <c:primary>}, {@code <c:muted>} ... resolve to these values.
 */
public final class Palette {
    private Palette() {
    }

    // Brand
    public static final TextColor PRIMARY = TextColor.color(0xF2C46D);   // resonant gold
    public static final TextColor SECONDARY = TextColor.color(0x7FD6E8); // echo cyan
    public static final TextColor ACCENT = TextColor.color(0xC89BFF);    // dissonant violet

    // Neutral
    public static final TextColor TEXT = TextColor.color(0xEDE6D6);
    public static final TextColor MUTED = TextColor.color(0x9A9384);
    public static final TextColor DIM = TextColor.color(0x5E594F);
    public static final TextColor DARK = TextColor.color(0x2B2722);

    // Feedback
    public static final TextColor SUCCESS = TextColor.color(0x8BE07A);
    public static final TextColor WARNING = TextColor.color(0xF5A84B);
    public static final TextColor ERROR = TextColor.color(0xF0605A);
    public static final TextColor INFO = TextColor.color(0x7FB8F0);

    // Resources
    public static final TextColor HP = TextColor.color(0xE5484D);
    public static final TextColor MP = TextColor.color(0x4AA3F0);
    public static final TextColor XP = TextColor.color(0x9BE15D);
    public static final TextColor GOLD = TextColor.color(0xFFD15C);
    public static final TextColor SHARD = TextColor.color(0x9EE7F5);

    // Rarity
    public static final TextColor COMMON = TextColor.color(0xD9D4C7);
    public static final TextColor UNCOMMON = TextColor.color(0x6ED36A);
    public static final TextColor RARE = TextColor.color(0x4FA3FF);
    public static final TextColor EPIC = TextColor.color(0xB46CFF);
    public static final TextColor LEGENDARY = TextColor.color(0xFF9A2E);
    public static final TextColor MYTHIC = TextColor.color(0xFF4F7A);
    public static final TextColor SET = TextColor.color(0x3EE0B0);

    // Elements
    public static final TextColor PHYSICAL = TextColor.color(0xE8E1D3);
    public static final TextColor FIRE = TextColor.color(0xFF7A3D);
    public static final TextColor FROST = TextColor.color(0x8FDCFF);
    public static final TextColor LIGHTNING = TextColor.color(0xFFE45C);
    public static final TextColor VOID = TextColor.color(0xA978FF);
    public static final TextColor HOLY = TextColor.color(0xFFF2B0);
}
