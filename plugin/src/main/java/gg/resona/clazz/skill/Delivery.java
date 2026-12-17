package gg.resona.clazz.skill;

/**
 * How a skill's actions reach the world. The skill's {@code actions} run at the delivery's impact:
 * immediately (INSTANT), where a projectile hits, on every channel pulse, at the end of a dash or
 * leap, or at a blink destination.
 */
public sealed interface Delivery {

    record Instant() implements Delivery {
    }

    /**
     * Simulated projectile (no vanilla entity).
     *
     * @param speed       blocks per tick
     * @param gravity     downward acceleration per tick
     * @param pierce      extra enemies passed through after the first (−1 = unlimited)
     * @param hitRadius   collision padding around the path
     * @param maxDistance travel limit (blocks)
     * @param count       projectiles per volley, spread evenly over {@code spread} degrees
     * @param volleys     volleys fired, {@code volleyInterval} ticks apart
     * @param detonate    also run the actions where the projectile hits a block or expires
     */
    record Projectile(double speed, double gravity, int pierce, double hitRadius, double maxDistance, int count,
                      double spread, int volleys, int volleyInterval, boolean detonate, Fx.Particle trail,
                      Fx.Display display) implements Delivery {
    }

    /**
     * Channel: actions run every {@code interval} ticks for {@code duration} seconds. Pressing the skill
     * again, stun or silence ends it. {@code moveFactor} scales movement speed while channelling.
     */
    record Channel(Scaled duration, int interval, double moveFactor) implements Delivery {
    }

    /**
     * Ground dash over {@code distance} blocks in {@code ticks}. {@code backward} dashes away from the aim.
     * {@code pathActions} run once on every enemy passed within {@code hitRadius}.
     */
    record Dash(double distance, int ticks, boolean backward, double lift, double hitRadius,
                java.util.List<SkillAction> pathActions, Fx.Particle trail) implements Delivery {
    }

    /** Ballistic leap to the aimed ground point (skill range); actions run on landing. */
    record Leap(int ticks, Fx.Particle trail) implements Delivery {
    }

    /** Instant teleport up to {@code distance} along the aim, stopping before walls. */
    record Blink(double distance, java.util.List<SkillAction> departActions) implements Delivery {
    }
}
