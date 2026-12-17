package gg.resona.item.model;

import java.util.Locale;

/** When an item becomes bound to the account holding it. Legendary+ gear is at least ON_EQUIP (GDD 5). */
public enum BindRule {
    NONE, ON_EQUIP, ON_PICKUP;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Effective rule for an instance: the stricter of the definition rule and the rarity rule. */
    public static BindRule effective(BindRule defRule, Rarity rarity) {
        if (defRule == ON_PICKUP) return ON_PICKUP;
        if (defRule == ON_EQUIP || (rarity != null && rarity.atLeast(Rarity.LEGENDARY))) return ON_EQUIP;
        return NONE;
    }
}
