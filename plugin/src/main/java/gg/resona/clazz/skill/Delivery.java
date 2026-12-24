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
     * @param returns     at max distance or a wall, fly back to the caster's current position at the same speed,
     *                    hitting each enemy once more (pierce refilled); removed within 1 block of the caster
     * @param detonateActions run only where the projectile hits a block or expires (outbound end of a returning one)
     * @param flight      drawing of the projectile in the air, null = by class
     * @param ramp        each volley after the first is this much stronger (0.5: 100%, 150%, 200%) and drawn larger
     */
    record Projectile(double speed, double gravity, int pierce, double hitRadius, double maxDistance, int count,
                      double spread, int volleys, int volleyInterval, boolean detonate, Fx.Particle trail,
                      Fx.Display display, boolean returns, java.util.List<SkillAction> detonateActions,
                      String flight, double ramp) implements Delivery {

        public Projectile(double speed, double gravity, int pierce, double hitRadius, double maxDistance, int count,
                          double spread, int volleys, int volleyInterval, boolean detonate, Fx.Particle trail,
                          Fx.Display display, boolean returns, java.util.List<SkillAction> detonateActions, String flight) {
            this(speed, gravity, pierce, hitRadius, maxDistance, count, spread, volleys, volleyInterval, detonate, trail,
                    display, returns, detonateActions, flight, 0);
        }

        public Projectile(double speed, double gravity, int pierce, double hitRadius, double maxDistance, int count,
                          double spread, int volleys, int volleyInterval, boolean detonate, Fx.Particle trail,
                          Fx.Display display, boolean returns, java.util.List<SkillAction> detonateActions) {
            this(speed, gravity, pierce, hitRadius, maxDistance, count, spread, volleys, volleyInterval, detonate, trail,
                    display, returns, detonateActions, null);
        }

        public Projectile(double speed, double gravity, int pierce, double hitRadius, double maxDistance, int count,
                          double spread, int volleys, int volleyInterval, boolean detonate, Fx.Particle trail,
                          Fx.Display display) {
            this(speed, gravity, pierce, hitRadius, maxDistance, count, spread, volleys, volleyInterval, detonate, trail,
                    display, false, java.util.List.of());
        }

        public Projectile withDetonateActions(java.util.List<SkillAction> actions) {
            return new Projectile(speed, gravity, pierce, hitRadius, maxDistance, count, spread, volleys, volleyInterval,
                    detonate, trail, display, returns, java.util.List.copyOf(actions), flight, ramp);
        }
    }

    /**
     * Channel: actions run every {@code interval} ticks for {@code duration} seconds. Pressing the skill
     * again, stun or silence ends it. {@code moveFactor} scales movement speed while channelling.
     */
    record Channel(Scaled duration, int interval, double moveFactor) implements Delivery {
    }

    /**
     * Ground dash over {@code distance} blocks in {@code ticks}. {@code backward} dashes away from the aim.
     * {@code pathActions} run once on every enemy passed within {@code hitRadius}. {@code toTarget} (with
     * {@code aim: enemy}) dashes toward the locked target and stops {@code stopShort} blocks before it; the
     * arrival actions then have that target as primary.
     */
    record Dash(double distance, int ticks, boolean backward, double lift, double hitRadius,
                java.util.List<SkillAction> pathActions, Fx.Particle trail, boolean toTarget, double stopShort) implements Delivery {

        public Dash(double distance, int ticks, boolean backward, double lift, double hitRadius,
                    java.util.List<SkillAction> pathActions, Fx.Particle trail) {
            this(distance, ticks, backward, lift, hitRadius, pathActions, trail, false, 0);
        }
    }

    /** Ballistic leap to the aimed ground point (skill range); actions run on landing. */
    record Leap(int ticks, Fx.Particle trail) implements Delivery {
    }

    /**
     * Step behind the locked enemy ({@code aim: enemy}): the caster stands at its back, facing it, and the skill's actions
     * run with it as primary. With no enemy under the crosshair the skill still fires as {@code retreat}: {@code
     * retreatActions} run where the caster stands and a backward dash follows (the skill's actions do not run).
     */
    record Flank(Dash retreat, java.util.List<SkillAction> retreatActions) implements Delivery {
    }

    /**
     * Instant teleport up to {@code distance} along the aim, stopping before walls. With {@code recall} the same key
     * brings the caster back to where they left within that many seconds, free of charge.
     */
    record Blink(double distance, java.util.List<SkillAction> departActions, double recall) implements Delivery {
    }
}
