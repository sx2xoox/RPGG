package gg.resona.item.model;

/**
 * PREFIX/SUFFIX roll randomly by rarity. IMPLICIT affixes are fixed per item definition ({@code implicits}).
 * UNIQUE affixes appear on named items ({@code unique_affixes}) and as the extra mythic roll.
 */
public enum AffixKind {
    PREFIX, SUFFIX, IMPLICIT, UNIQUE;

    public boolean isRandom() {
        return this == PREFIX || this == SUFFIX;
    }
}
