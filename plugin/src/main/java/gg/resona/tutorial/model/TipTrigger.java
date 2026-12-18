package gg.resona.tutorial.model;

/** Situations that show a contextual tip once per character. */
public enum TipTrigger {
    /** First click in the own inventory (shown when it closes). */
    INVENTORY,
    /** First custom item picked up from the ground. */
    LOOT,
    /** First level up. */
    LEVEL_UP,
    /** First death (shown after the respawn). */
    DEATH,
    /** First fight with an elite or stronger mob. */
    ELITE,
    /** First rare-or-better item picked up. */
    RARE_ITEM,
    /** First waystone use. */
    WAYSTONE
}
