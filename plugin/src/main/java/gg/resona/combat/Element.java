package gg.resona.combat;

import gg.resona.stat.Stat;

import java.util.Locale;

/**
 * Damage elements. PHYSICAL is mitigated by {@link Stat#ARMOR}; every other element by its own
 * resistance stat and is boosted by {@link Stat#WEAPON_DAMAGE_PERCENT} plus its element bonus.
 * Display: lang {@code combat.element.<id>}, glyph {@code icon.element.<id>}, palette color {@code <id>}.
 */
public enum Element {
    PHYSICAL(null, Stat.ARMOR),
    FIRE(Stat.FIRE_DAMAGE_PERCENT, Stat.FIRE_RESISTANCE),
    FROST(Stat.FROST_DAMAGE_PERCENT, Stat.FROST_RESISTANCE),
    LIGHTNING(Stat.LIGHTNING_DAMAGE_PERCENT, Stat.LIGHTNING_RESISTANCE),
    VOID(Stat.VOID_DAMAGE_PERCENT, Stat.VOID_RESISTANCE),
    HOLY(Stat.HOLY_DAMAGE_PERCENT, Stat.HOLY_RESISTANCE);

    private final Stat damageStat;
    private final Stat defenseStat;
    private final String id;

    Element(Stat damageStat, Stat defenseStat) {
        this.damageStat = damageStat;
        this.defenseStat = defenseStat;
        this.id = name().toLowerCase(Locale.ROOT);
    }

    /** Element-specific damage bonus stat; null for physical, which grows through ARMOR_PENETRATION instead. */
    public Stat damageStat() {
        return damageStat;
    }

    /** Stat that mitigates this element (ARMOR for physical). */
    public Stat defenseStat() {
        return defenseStat;
    }

    public boolean isMagic() {
        return this != PHYSICAL;
    }

    public String id() {
        return id;
    }

    public String langKey() {
        return "combat.element." + id;
    }

    public String icon() {
        return "icon.element." + id;
    }

    /** Palette color name usable in {@code <c:...>} tags. */
    public String paletteName() {
        return id;
    }
}
