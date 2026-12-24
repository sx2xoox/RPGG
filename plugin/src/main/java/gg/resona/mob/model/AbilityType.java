package gg.resona.mob.model;

/** Data-driven mob skills. Parameters per type are documented in {@code docs/modules/mob.md}. */
public enum AbilityType {
    /** Dash along a telegraphed line, hitting every player on the path once. */
    CHARGE(true),
    /** Jump to the target's position; ring telegraph on the ground, AoE on impact. */
    LEAP_SLAM(true),
    /** Fires several projectiles (arrow, snowball or display orb) in a fan at the target. */
    PROJECTILE_VOLLEY(true),
    /** Expanding ring around the caster, damages everyone inside at the end of the cast. */
    AOE_PULSE(false),
    /** Summons minions up to a cap. */
    SUMMON(false),
    /** Heals itself and nearby allied mobs. */
    HEAL_ALLIES(false),
    /** One-shot buff (damage + speed) below a health threshold. */
    ENRAGE(false),
    /** Vanishes and reappears behind the target, optionally striking. */
    TELEPORT_BEHIND(true),
    /** Telegraphed line that deals damage along its length (optionally channelled). */
    BEAM(true),
    /** Persistent hazard on the ground at the target's position. */
    GROUND_ZONE(true),
    /** Invulnerable until its summoned adds die (or a timeout). */
    SHIELD_PHASE(false),
    /** An attack only this boss has: {@code script} names it in the boss's {@link gg.resona.mob.rule.Rule}. */
    SIGNATURE(false);

    private final boolean needsTarget;

    AbilityType(boolean needsTarget) {
        this.needsTarget = needsTarget;
    }

    /** Whether the ability aims at the current target by default. */
    public boolean needsTarget() {
        return needsTarget;
    }

    /** Moves the mob itself (dash, jump, teleport): not usable while rooted. */
    public boolean movesCaster() {
        return this == CHARGE || this == LEAP_SLAM || this == TELEPORT_BEHIND;
    }
}
