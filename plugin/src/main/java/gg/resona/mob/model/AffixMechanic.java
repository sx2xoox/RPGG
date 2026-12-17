package gg.resona.mob.model;

import java.util.Map;

/**
 * Elite/champion affix behaviours with their parameters and defaults. Every parameter is a number;
 * durations are seconds.
 */
public enum AffixMechanic {
    /** {@code damage}: dealt damage bonus, {@code speed}: movement bonus. */
    BERSERK(Map.of("damage", 0.30, "speed", 0.20)),
    /** {@code leech}: fraction of damage dealt healed. */
    VAMPIRIC(Map.of("leech", 0.25)),
    /** On death splits into {@code count} lesser copies with {@code hp} health and {@code scale} size. */
    SPLITTING(Map.of("count", 2.0, "hp", 0.30, "scale", 0.65)),
    /** Every {@code interval} s: frost damage ({@code coefficient}) and chill to players within {@code radius}. */
    FROST_AURA(Map.of("radius", 5.0, "interval", 1.0, "coefficient", 0.12)),
    /** Reflects {@code percent} of damage taken (direct hits only) to the attacker. */
    REFLECT(Map.of("percent", 0.20)),
    /** Every {@code cooldown} s while fighting: summons {@code count} echoes (cap {@code max}). */
    SUMMONER(Map.of("cooldown", 12.0, "count", 2.0, "max", 4.0)),
    /** Every {@code cooldown} s: blinks next to a target farther than 4 blocks (up to {@code range}). */
    TELEPORTING(Map.of("cooldown", 7.0, "range", 16.0)),
    /** Takes {@code reduction} less damage. */
    IRON_SKIN(Map.of("reduction", 0.35)),
    /** Leaves burning ground ({@code radius}, {@code duration} s, {@code coefficient} per half second) while moving. */
    FIRE_TRAIL(Map.of("radius", 1.3, "duration", 4.0, "coefficient", 0.10)),
    /** Gains a shield of {@code percent} max health every {@code cooldown} s while it has none. */
    SHIELDING(Map.of("percent", 0.25, "cooldown", 14.0));

    private final Map<String, Double> defaults;

    AffixMechanic(Map<String, Double> defaults) {
        this.defaults = defaults;
    }

    public Map<String, Double> defaults() {
        return defaults;
    }
}
