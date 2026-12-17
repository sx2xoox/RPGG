package gg.resona.profession.model;

import java.util.Locale;

/**
 * What a mastery perk changes. {@code value} is a fraction (0.15 = 15 %) for every effect; perks of the same effect
 * chosen at different milestones add up.
 */
public enum PerkEffect {
    /** Gathering channel time −value. */
    GATHER_SPEED(Applies.GATHERING),
    /** Chance to double the common yield of a gather (or a catch). */
    YIELD_DOUBLE(Applies.GATHERING),
    /** Rare yield chance ×(1 + value); fishing: treasure chance +value×base. */
    RARE_FIND(Applies.GATHERING),
    /** Personal node respawn time −value. */
    NODE_RESPAWN(Applies.GATHERING),
    /** Fishing bite wait −value. */
    BITE_SPEED(Applies.GATHERING),
    /** Profession XP +value (any profession). */
    PROFESSION_XP(Applies.ANY),
    /** Craft time −value. */
    CRAFT_SPEED(Applies.CRAFTING),
    /** Masterwork (quality 4) chance +value. */
    MASTERWORK(Applies.CRAFTING),
    /** Chance that a craft uses only half (rounded up) of each ingredient. */
    MATERIAL_SAVE(Applies.CRAFTING),
    /** Quality roll counts as value×100 levels above the recipe. */
    QUALITY_BONUS(Applies.CRAFTING),
    /** Chance of one extra unit for stackable outputs. */
    BONUS_OUTPUT(Applies.CRAFTING);

    public enum Applies { GATHERING, CRAFTING, ANY }

    private final Applies applies;

    PerkEffect(Applies applies) {
        this.applies = applies;
    }

    public boolean appliesTo(Profession p) {
        return switch (applies) {
            case ANY -> true;
            case GATHERING -> p.gathering();
            case CRAFTING -> p.crafting();
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
