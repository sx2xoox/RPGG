package gg.resona.mob.model;

/** Projectile visuals for {@link AbilityType#PROJECTILE_VOLLEY} and caster basic attacks. */
public enum ProjectileKind {
    /** Vanilla arrow (no pickup). */
    ARROW,
    /** Vanilla snowball. */
    SNOWBALL,
    /** Item display moved by the server (custom item model, particle trail, no gravity unless configured). */
    ORB
}
