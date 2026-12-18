package gg.resona.progression.paragon;

import java.util.List;
import java.util.Locale;

/**
 * Build-defining keystone effects. Parameters come from content ({@code keystone: {effect: ..., bonus: 0.4}}); every
 * effect lists the parameters it needs with their allowed range. Behaviour lives in {@link KeystoneMath} (pure) and
 * {@code KeystoneListener} (combat hooks).
 */
public enum Keystone {
    /** Damage to targets at or above {@code threshold} health fraction +bonus, otherwise -penalty. */
    FIRST_STRIKE(List.of(new Param("threshold", 0.5, 1.0), new Param("bonus", 0.05, 1.0), new Param("penalty", 0, 0.5))),
    /** Damage +1% per {@code armor_per_percent} armor (capped at {@code cap}); movement speed -slow. */
    BULWARK(List.of(new Param("armor_per_percent", 10, 10000), new Param("cap", 0.05, 1.0), new Param("slow", 0, 0.5))),
    /** Damage over time +bonus, direct hits -penalty. */
    LINGERING(List.of(new Param("bonus", 0.05, 2.0), new Param("penalty", 0, 0.5))),
    /** Hits of the element with the highest damage bonus +bonus, every other element -penalty. */
    SINGLE_NOTE(List.of(new Param("bonus", 0.05, 1.0), new Param("penalty", 0, 0.8))),
    /** Each kill: +per damage for {@code seconds} (max {@code stacks}); one hit of {@code break_fraction} max health clears it. */
    HUNT_FLOW(List.of(new Param("per", 0.005, 0.2), new Param("stacks", 1, 30), new Param("seconds", 1, 60),
            new Param("break_fraction", 0.01, 1.0))),
    /** Skill damage +bonus while mana is at or below {@code threshold}, -penalty above it. */
    EMPTY_VESSEL(List.of(new Param("threshold", 0.05, 0.95), new Param("bonus", 0.05, 1.0), new Param("penalty", 0, 0.5)));

    /** A numeric parameter with its inclusive range. */
    public record Param(String name, double min, double max) {
    }

    private final List<Param> params;
    private final String id = name().toLowerCase(Locale.ROOT);

    Keystone(List<Param> params) {
        this.params = params;
    }

    public List<Param> params() {
        return params;
    }

    public String id() {
        return id;
    }

    public static Keystone parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
