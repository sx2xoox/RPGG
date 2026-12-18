package gg.resona.clazz.skill;

/** Visual and audio building blocks shared by skill actions and deliveries. */
public final class Fx {
    private Fx() {
    }

    /** Particle shapes drawn by {@link Particles}. */
    /** {@code LINK}: a line from the caster's right hand (feet plus {@code y}, 0.35 to the right) to the primary target's centre. */
    public enum Shape { POINT, BURST, RING, ARC, LINE, SPIRAL, SPHERE, LINK }

    /** Where an effect is drawn relative to the action context. */
    public enum At { ORIGIN, CASTER, PRIMARY }

    /**
     * A particle spec. {@code particle} is the Bukkit {@code Particle} constant name (upper case);
     * {@code color} is a palette name for DUST-like particles (null otherwise).
     *
     * @param count  particles per point (BURST: total)
     * @param points sample points for shaped effects
     * @param spread random offset per axis
     * @param speed  particle extra/speed
     * @param y      vertical offset from the anchor
     */
    public record Particle(String particle, String color, float size, Shape shape, At at, double radius, double angle,
                           double length, double height, double turns, int points, int count, double spread,
                           double speed, double y) {
    }

    /** A sound at the anchor. {@code key} is a namespaced sound event id. */
    public record Sound(String key, float volume, float pitch, At at) {
    }

    /**
     * An item display rendered for a projectile or zone (art: {@code resona:<model>}).
     * {@code material} is the carrier item shown if the resource pack is missing.
     */
    public record Display(String model, String material, float scale, double height, boolean spin) {
    }

    /** Burst drawn on every entity an action affects. */
    public record Hit(String particle, String color, int count) {
    }
}
