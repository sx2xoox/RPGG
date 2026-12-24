package gg.resona.mob.runtime;

import com.destroystokyo.paper.entity.Pathfinder;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.logic.GaitMath;
import gg.resona.mob.model.AttackStyle;
import gg.resona.mob.model.Gait;
import gg.resona.mob.model.ProjectileKind;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Movement and basic attacks of every custom mob. The carrier entity keeps no vanilla goal ({@link MobFactory} strips
 * them), so nothing here depends on what the entity type would do by itself: ground gaits steer the pathfinder, leaps
 * and flight set velocities. {@link #approach}, {@link #shoot} and {@link #wander} run on the brain's thinking tick,
 * {@link #tick} every tick (flight, speed pulses, blows whose swing is under way).
 */
public final class Locomotion {

    /** Per-mob movement state. */
    public static final class State {
        /** Which way it circles: 1 or -1. */
        int side = ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
        long sideUntil;
        long dashUntil, restUntil;
        long circleUntil, circleAgain;
        long runSince = -1;
        long nextLeap;
        long nextWander;
        double pace = 1, sentPace = 1;
        /** Blow or shot under way: lands at {@code strikeAt}. */
        long strikeAt = -1;
        Player strikeTarget;
        // flight
        Phase phase = Phase.CIRCLE;
        long phaseUntil;
        double angle = ThreadLocalRandom.current().nextDouble() * Math.PI * 2;
        Location goal;
        boolean struck;
        int stuck;
    }

    enum Phase { CIRCLE, POISE, STOOP, CLIMB }

    private static final double CRUISE_HOVER = 0.24, CRUISE_SOAR = 0.40, STOOP = 0.85;

    private final MobEngine engine;
    private final MobRuntime rt;

    Locomotion(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    private static ThreadLocalRandom rng() {
        return ThreadLocalRandom.current();
    }

    // ------------------------------------------------------------------ reach and blows

    /** Horizontal reach of a basic melee blow, from the mob's centre. */
    static double reach(Mob e) {
        return e.getWidth() / 2 + 1.6;
    }

    /** Starts a basic attack if it is due; the blow lands (or the shot leaves) when the swing gets there. */
    private void attack(ActiveMob m, Player t, long now) {
        State s = m.move;
        if (now < m.nextAttackTick || s.strikeAt >= 0) return;
        m.nextAttackTick = now + m.def.attackInterval();
        int wind = GaitMath.windup(m.def.attack(), m.rank.ordinal() >= MobRank.BOSS.ordinal(), m.def.attackInterval());
        s.strikeAt = now + wind;
        s.strikeTarget = t;
        engine.bodies.attack(m, wind);
    }

    private void land(ActiveMob m, long now) {
        State s = m.move;
        Player t = s.strikeTarget;
        s.strikeAt = -1;
        s.strikeTarget = null;
        Mob e = m.entity;
        if (t == null || !engine.validTarget(t) || t.getWorld() != e.getWorld() || !rt.combat.canAct(e) || m.evading) return;
        if (m.def.attack() == AttackStyle.MELEE) {
            Location at = e.getLocation(), tl = t.getLocation();
            double dy = tl.getY() - at.getY();
            // stepping out during the swing makes it miss; half a block of grace for latency
            if (MobBrain.horizontalDistSq(at, tl) > sq(reach(e) + 0.6) || dy > e.getHeight() + 1 || dy < -2.5
                    || !e.hasLineOfSight(t)) return;
            blow(m, t);
        } else {
            release(m, t);
        }
    }

    private void blow(ActiveMob m, Player t) {
        Mob e = m.entity;
        if (m.def.attackElement() == Element.PHYSICAL) {
            // through a real entity attack: knockback, shields and the hurt animation work as on any other hit
            t.damage(1, DamageSource.builder(org.bukkit.damage.DamageType.MOB_ATTACK).withCausingEntity(e).withDirectEntity(e).build());
            return;
        }
        Combatant tc = rt.combat.resolve(t);
        if (tc != null) {
            rt.combat.deal(DamageRequest.builder(m, tc).type(DamageType.MELEE).element(m.def.attackElement())
                    .coefficient(1.0).build());
        }
    }

    private void release(ActiveMob m, Player t) {
        Mob e = m.entity;
        Location at = e.getLocation(), eye = e.getEyeLocation(), tl = t.getLocation();
        Vector aim = tl.clone().add(0, t.getHeight() * 0.55, 0).toVector().subtract(eye.toVector());
        if (aim.lengthSquared() < 1e-6) return;
        aim.normalize();
        boolean ranged = m.def.attack() == AttackStyle.RANGED;
        if (ranged) {
            double dist = Math.sqrt(MobBrain.horizontalDistSq(at, tl));
            aim.setY(aim.getY() + Math.min(0.25, dist * 0.012));
            e.getWorld().playSound(at, org.bukkit.Sound.ENTITY_SKELETON_SHOOT, 0.9f, 1.0f);
        }
        engine.projectiles.fire(m, ranged ? ProjectileKind.ARROW : ProjectileKind.ORB, aim, ranged ? 1.6 : 0.7,
                Strike.basic(m), m.def.attackModel());
    }

    // ------------------------------------------------------------------ fighting (thinking tick)

    /** A melee mob with a target: close in the way its gait does, strike when in reach. */
    void approach(ActiveMob m, Player t, long now) {
        Mob e = m.entity;
        if (m.def.move().flies()) {
            flyMelee(m, t, now);
            return;
        }
        Location at = e.getLocation(), tl = t.getLocation();
        double dist = Math.sqrt(MobBrain.horizontalDistSq(at, tl));
        double dy = tl.getY() - at.getY();
        double reach = reach(e);
        boolean close = dist <= reach && Math.abs(dy) < e.getHeight() + 1;
        State s = m.move;
        e.lookAt(t);
        if (close && e.hasLineOfSight(t)) attack(m, t, now);
        if (s.strikeAt >= 0 && m.def.move() != Gait.BARGE) {
            if (e.isOnGround()) e.getPathfinder().stopPathfinding(); // feet planted while swinging
            return;
        }
        switch (m.def.move()) {
            case LUMBER, SURGE, GLIDE -> close(e, t, dist, reach, 1.0, now);
            case SCURRY -> {
                if (now < s.restUntil && dist > reach) {
                    e.getPathfinder().stopPathfinding();
                    return;
                }
                if (now >= s.dashUntil) {
                    s.dashUntil = now + 14 + rng().nextInt(12);
                    if (dist > 4) s.restUntil = now + 4 + rng().nextInt(5);
                    s.side = -s.side;
                }
                flank(e, t, dist, reach, s.side * 1.3, 3, 1.35, now);
            }
            case SKITTER -> {
                if (now >= s.sideUntil) {
                    s.sideUntil = now + 20 + rng().nextInt(25);
                    s.side = -s.side;
                }
                flank(e, t, dist, reach, s.side * 2.6, 4, 1.1, now);
            }
            case PROWL -> prowl(m, t, dist, reach, now);
            case BARGE -> {
                if (dist <= reach) s.runSince = -1;
                else if (s.runSince < 0) s.runSince = now;
                close(e, t, dist, reach, s.runSince < 0 ? 0.9 : GaitMath.runUp(now - s.runSince), now);
            }
            case LEAP -> leap(m, t.getLocation(), dist, reach * 0.8, now);
            default -> {
                if (dist > reach * 0.8) {
                    close(e, t, dist, reach, 1.0, now);
                } else if (now % 10 == 0 && m.boss == null && now < m.nextAttackTick - 4 && rng().nextInt(3) == 0) {
                    circle(e, t, at, reach * 0.75, s.side * 35, 0.7);
                    if (rng().nextInt(4) == 0) s.side = -s.side;
                }
            }
        }
    }

    private static void close(Mob e, Player t, double dist, double reach, double speed, long now) {
        Pathfinder nav = e.getPathfinder();
        if (dist <= reach * 0.8) nav.stopPathfinding();
        else if (!nav.hasPath() || now % 10 == 0) nav.moveTo(t, speed);
    }

    /** Heads for a point beside the target instead of straight at it, until close. */
    private void flank(Mob e, Player t, double dist, double reach, double aside, double from, double speed, long now) {
        if (dist <= from) {
            close(e, t, dist, reach, speed, now);
            return;
        }
        if (e.getPathfinder().hasPath() && now % 10 != 0) return;
        Location at = e.getLocation(), tl = t.getLocation();
        double dx = tl.getX() - at.getX(), dz = tl.getZ() - at.getZ();
        double k = aside * Math.min(1, dist / 8) / Math.max(1e-3, dist);
        Location to = engine.safeSpot(tl, tl.getX() - dz * k, tl.getZ() + dx * k);
        if (to == null || !e.getPathfinder().moveTo(to, speed)) e.getPathfinder().moveTo(t, speed);
    }

    private void circle(Mob e, Player t, Location at, double radius, double degrees, double speed) {
        Location tl = t.getLocation();
        double a = Math.atan2(at.getZ() - tl.getZ(), at.getX() - tl.getX()) + Math.toRadians(degrees);
        Location to = engine.safeSpot(tl, tl.getX() + Math.cos(a) * radius, tl.getZ() + Math.sin(a) * radius);
        if (to != null) e.getPathfinder().moveTo(to, speed);
    }

    private void prowl(ActiveMob m, Player t, double dist, double reach, long now) {
        State s = m.move;
        Mob e = m.entity;
        if (now < s.circleUntil && dist < 9) {
            if (now % 10 == 0 || !e.getPathfinder().hasPath()) circle(e, t, e.getLocation(), 4.6, s.side * 50, 0.95);
            return;
        }
        if (s.circleUntil > 0) { // done circling: spring
            s.circleUntil = 0;
            if (dist > reach && dist < 8 && e.isOnGround() && e.hasLineOfSight(t)) {
                Vector v = t.getLocation().toVector().subtract(e.getLocation().toVector()).setY(0).normalize()
                        .multiply(Math.min(0.85, 0.16 * dist)).setY(0.32);
                e.getPathfinder().stopPathfinding();
                e.setVelocity(v);
                m.nextAttackTick = Math.min(m.nextAttackTick, now + 5);
                return;
            }
        }
        if (dist < 6.5 && now >= s.circleAgain) {
            s.circleAgain = now + 130 + rng().nextInt(80);
            s.circleUntil = now + 20 + rng().nextInt(20);
            if (rng().nextBoolean()) s.side = -s.side;
            return;
        }
        close(e, t, dist, reach, 1.0, now);
    }

    /** One long low leap along the path to {@code to}, then a rest. */
    private void leap(ActiveMob m, Location to, double dist, double stop, long now) {
        Mob e = m.entity;
        State s = m.move;
        if (dist <= stop || !e.isOnGround() || now < s.nextLeap) return;
        Pathfinder.PathResult path = e.getPathfinder().findPath(to);
        Location at = e.getLocation(), next = path == null ? null : GaitMath.ahead(path.getPoints(), at, 4.5);
        if (next == null) next = to;
        double dx = next.getX() - at.getX(), dz = next.getZ() - at.getZ(), d = Math.hypot(dx, dz);
        if (d < 0.3) return;
        double rise = Math.max(0, next.getY() - at.getY());
        double up = 0.40 + 0.09 * Math.min(1.5, rise);
        double run = Math.min(0.62, d / 11 + 0.08) * Math.min(1.3, speedFactor(m));
        if (run <= 0.02) return; // rooted
        e.setVelocity(new Vector(dx / d * run, up, dz / d * run));
        face(e, dx, dz, 0);
        s.nextLeap = now + 18 + rng().nextInt(12);
    }

    /** A ranged mob or caster with a target: keeps its distance and shoots. */
    void shoot(ActiveMob m, Player t, long now) {
        Mob e = m.entity;
        Location at = e.getLocation(), tl = t.getLocation();
        double dist = Math.sqrt(MobBrain.horizontalDistSq(at, tl));
        double range = m.def.attackRange();
        boolean sight = e.hasLineOfSight(t);
        State s = m.move;
        if (m.def.move().flies()) {
            if (now >= s.sideUntil) {
                s.sideUntil = now + 50 + rng().nextInt(60);
                if (rng().nextBoolean()) s.side = -s.side;
            }
            s.angle = Math.atan2(at.getZ() - tl.getZ(), at.getX() - tl.getX()) + s.side * 0.35;
            double r = sight ? Math.clamp(dist, range * 0.45, range * 0.8) : Math.max(2, dist * 0.6);
            s.goal = tl.clone().add(Math.cos(s.angle) * r, 1.4, Math.sin(s.angle) * r);
        } else if (s.strikeAt >= 0) {
            e.getPathfinder().stopPathfinding();
        } else if (dist > range || !sight) {
            if (!e.getPathfinder().hasPath() || now % 10 == 0) e.getPathfinder().moveTo(t, 1.0);
        } else if (dist < range * 0.35) {
            Vector away = at.toVector().subtract(tl.toVector()).setY(0);
            if (away.lengthSquared() < 1e-4) away = new Vector(1, 0, 0);
            e.getPathfinder().moveTo(at.clone().add(away.normalize().multiply(5)), 1.15);
        } else if (m.boss == null && now >= s.sideUntil) {
            // finds a new firing spot now and then instead of standing on one block
            s.sideUntil = now + 70 + rng().nextInt(70);
            s.side = -s.side;
            circle(e, t, at, dist, s.side * Math.toDegrees(2.5 / Math.max(3, dist)), 0.8);
        }
        e.lookAt(t);
        if (sight && dist <= range) attack(m, t, now);
    }

    // ------------------------------------------------------------------ without a target

    /** Idle life around home: strolls, pauses, looks around. Fliers get a new drift point. */
    void wander(ActiveMob m, long now) {
        State s = m.move;
        Mob e = m.entity;
        s.runSince = -1;
        if (m.leash <= 0 && m.options.tag() != null) return; // moving events steer their own mobs
        if (m.def.move() == Gait.SOAR) return; // circles home in tick()
        if (now < s.nextWander) return;
        boolean first = s.nextWander == 0;
        s.nextWander = now + 80 + rng().nextInt(160);
        if (first || !rt.combat.canAct(e)) return;
        if (m.boss != null || rng().nextInt(3) == 0) {
            float yaw = e.getLocation().getYaw() + rng().nextInt(-70, 71);
            Vector d = new Location(null, 0, 0, 0, yaw, 0).getDirection();
            e.lookAt(e.getEyeLocation().add(d.multiply(4)));
            return;
        }
        double r = Math.min(8, m.leash * 0.4), a = rng().nextDouble() * Math.PI * 2, d = 2 + rng().nextDouble() * Math.max(0, r - 2);
        Location to = engine.safeSpot(m.home, m.home.getX() + Math.cos(a) * d, m.home.getZ() + Math.sin(a) * d);
        if (to == null) return;
        if (m.def.move() == Gait.HOVER) s.goal = to.add(0, 0.8 + rng().nextDouble(), 0);
        else if (m.def.move() == Gait.LEAP) leap(m, to, Math.sqrt(MobBrain.horizontalDistSq(e.getLocation(), to)), 1.5, now);
        else e.getPathfinder().moveTo(to, 0.6);
    }

    /** Heads home (leash reset or strayed). */
    void homeward(ActiveMob m, double speed, long now) {
        Mob e = m.entity;
        switch (m.def.move()) {
            case HOVER, SOAR -> {
                m.move.phase = Phase.CIRCLE;
                m.move.goal = m.home.clone().add(0, 1.2, 0);
            }
            case LEAP -> leap(m, m.home, Math.sqrt(MobBrain.horizontalDistSq(e.getLocation(), m.home)), 1.5, now);
            default -> {
                if (!e.getPathfinder().hasPath()) e.getPathfinder().moveTo(m.home, speed);
            }
        }
    }

    void stop(ActiveMob m) {
        m.entity.getPathfinder().stopPathfinding();
        m.move.goal = null;
        m.move.strikeAt = -1;
        m.move.strikeTarget = null;
        m.move.circleUntil = 0;
    }

    // ------------------------------------------------------------------ every tick

    void tick(Collection<ActiveMob> awake, long now) {
        for (ActiveMob m : awake) {
            if (m.removed || !m.entity.isValid() || m.health() <= 0 || m.companion && m.entity.isInsideVehicle()) continue;
            if (m.move.strikeAt >= 0 && now >= m.move.strikeAt) land(m, now);
            if (m.def.move().flies()) {
                if ((now + m.uuid.hashCode()) % 2 == 0) fly(m, now);
            } else {
                pulse(m, now);
            }
        }
    }

    /** Speed within one stride: heavy steps and ooze surges are felt in the pace, not only seen in the body. */
    private void pulse(ActiveMob m, long now) {
        Gait g = m.def.move();
        if (g != Gait.LUMBER && g != Gait.SURGE || now % 3 != 0) return;
        Pathfinder nav = m.entity.getPathfinder();
        if (!nav.hasPath()) return;
        double base = m.target != null ? 1.0 : m.evading ? 1.3 : 0.6;
        Pathfinder.PathResult p = nav.getCurrentPath();
        if (p != null) nav.moveTo(p, base * GaitMath.pace(g, now + (m.uuid.hashCode() & 31)));
    }

    private static double speedFactor(ActiveMob m) {
        var a = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        return a == null || a.getBaseValue() <= 0 ? 1 : a.getValue() / MobFactory.BASE_SPEED;
    }

    // ------------------------------------------------------------------ flight

    private void flyMelee(ActiveMob m, Player t, long now) {
        State s = m.move;
        Mob e = m.entity;
        if (m.def.move() == Gait.SOAR) return; // the stoop strikes on contact
        Location at = e.getLocation(), tl = t.getLocation();
        double dist = Math.sqrt(MobBrain.horizontalDistSq(at, tl));
        double reach = reach(e);
        if (now >= s.sideUntil) {
            s.sideUntil = now + 40 + rng().nextInt(50);
            s.side = -s.side;
        }
        // drifts in on a curve, hangs just inside reach, slips aside after each blow
        double a = Math.atan2(at.getZ() - tl.getZ(), at.getX() - tl.getX()) + s.side * (dist > reach ? 0.25 : 0.12);
        double r = reach * 0.75;
        s.goal = tl.clone().add(Math.cos(a) * r, 0.3, Math.sin(a) * r);
        if (dist <= reach && Math.abs(tl.getY() - at.getY()) < e.getHeight() + 1 && e.hasLineOfSight(t)) attack(m, t, now);
    }

    private void fly(ActiveMob m, long now) {
        Mob e = m.entity;
        Vector v = e.getVelocity();
        if (!rt.combat.canAct(e) || engine.abilities.isBusy(m)) {
            e.setVelocity(v.multiply(0.6)); // held or casting: hangs in the air
            return;
        }
        double k = speedFactor(m);
        Player t = m.target;
        Location at = e.getLocation();
        State s = m.move;
        Vector want;
        if (m.def.move() == Gait.SOAR) {
            want = soar(m, t, at, k, now);
        } else {
            Location goal = s.goal != null && s.goal.getWorld() == at.getWorld() ? s.goal : m.home.clone().add(0, 1.2, 0);
            want = toward(at, goal, CRUISE_HOVER * k * (t != null || m.evading ? 1 : 0.45), 0.22);
            want.setY(want.getY() + 0.02 * Math.sin((now + (m.uuid.hashCode() & 63)) * 0.1));
        }
        steerClear(e, at, want, s);
        double blend = s.phase == Phase.STOOP ? 0.55 : 0.22;
        e.setVelocity(v.multiply(1 - blend).add(want.multiply(blend)));
        e.setFallDistance(0);
        Vector now2 = e.getVelocity();
        if (m.def.move() == Gait.HOVER && t != null) {
            Vector d = t.getLocation().toVector().subtract(at.toVector());
            face(e, d.getX(), d.getZ(), 0);
        } else if (now2.getX() * now2.getX() + now2.getZ() * now2.getZ() > 0.0009) {
            double flat = Math.hypot(now2.getX(), now2.getZ());
            face(e, now2.getX(), now2.getZ(), (float) Math.toDegrees(-Math.atan2(now2.getY(), flat)));
        }
    }

    private Vector soar(ActiveMob m, Player t, Location at, double k, long now) {
        State s = m.move;
        double cruise = CRUISE_SOAR * k;
        if (t == null || m.evading) {
            s.phase = Phase.CIRCLE;
            s.phaseUntil = 0;
            if (m.evading) return toward(at, m.home.clone().add(0, 2, 0), cruise * 1.2, 0.3);
            s.angle += s.side * 0.05 * k;
            return toward(at, m.home.clone().add(Math.cos(s.angle) * 7, 5 + Math.sin(now * 0.03), Math.sin(s.angle) * 7), cruise * 0.75, 0.2);
        }
        Location tl = t.getLocation();
        if (s.phaseUntil == 0) s.phaseUntil = now + 30 + rng().nextInt(30);
        switch (s.phase) {
            case CIRCLE -> {
                if (now >= s.phaseUntil && m.entity.hasLineOfSight(t)) {
                    s.phase = Phase.POISE;
                    s.phaseUntil = now + 10;
                    engine.bodies.attack(m, 10, 26); // wings fold: the stoop is coming
                    engine.sound(m, m.def.ambient(), false, at);
                }
                s.angle += s.side * 0.10 * k;
                return toward(at, tl.clone().add(Math.cos(s.angle) * 7, 4.8, Math.sin(s.angle) * 7), cruise, 0.25);
            }
            case POISE -> {
                if (now >= s.phaseUntil) {
                    s.phase = Phase.STOOP;
                    s.phaseUntil = now + 24;
                    s.struck = false;
                    s.goal = tl.clone().add(0, 0.7, 0);
                }
                return new Vector(0, 0.12, 0);
            }
            case STOOP -> {
                // homes for the first half only: a late sidestep makes it miss
                if (s.phaseUntil - now > 12 || s.goal == null) s.goal = tl.clone().add(0, 0.7, 0);
                Mob e = m.entity;
                if (!s.struck && e.getBoundingBox().expand(0.55).overlaps(t.getBoundingBox())) {
                    s.struck = true;
                    m.nextAttackTick = now + m.def.attackInterval();
                    blow(m, t);
                }
                Vector d = s.goal.toVector().subtract(at.toVector());
                if (s.struck || now >= s.phaseUntil || d.lengthSquared() < 0.8 || e.isOnGround()) {
                    s.phase = Phase.CLIMB;
                    s.phaseUntil = now + 16;
                }
                return d.lengthSquared() < 1e-4 ? new Vector() : d.normalize().multiply(STOOP * Math.min(1.2, k));
            }
            default -> {
                if (now >= s.phaseUntil) {
                    s.phase = Phase.CIRCLE;
                    s.phaseUntil = now + 45 + rng().nextInt(40);
                    s.angle = Math.atan2(at.getZ() - tl.getZ(), at.getX() - tl.getX());
                    if (rng().nextInt(3) == 0) s.side = -s.side;
                }
                Vector f = at.getDirection().setY(0);
                if (f.lengthSquared() < 1e-4) f = new Vector(1, 0, 0);
                return f.normalize().multiply(cruise * 0.9).setY(0.34);
            }
        }
    }

    private static Vector toward(Location at, Location goal, double max, double gain) {
        Vector d = goal.toVector().subtract(at.toVector()).multiply(gain);
        double l = d.length();
        return l > max ? d.multiply(max / l) : d;
    }

    /** Lifts over walls in the way; after a while against one, gives the goal up. */
    private void steerClear(Mob e, Location at, Vector want, State s) {
        double flat = Math.hypot(want.getX(), want.getZ());
        if (flat < 0.03) {
            s.stuck = 0;
            return;
        }
        double ahead = e.getWidth() / 2 + 0.9;
        Block b = at.clone().add(want.getX() / flat * ahead, 0.3, want.getZ() / flat * ahead).getBlock();
        boolean low = !b.isPassable(), high = !b.getRelative(0, Math.max(1, (int) Math.ceil(e.getHeight())), 0).isPassable();
        if (!low && !high) {
            s.stuck = 0;
            return;
        }
        s.stuck++;
        want.setY(low ? 0.26 : -0.12);
        want.setX(want.getX() * 0.3).setZ(want.getZ() * 0.3);
        if (s.stuck > 40) {
            s.goal = null;
            s.side = -s.side;
            s.angle += Math.PI / 2 * s.side;
            s.stuck = 0;
        }
    }

    private static void face(Mob e, double dx, double dz, float pitch) {
        if (dx * dx + dz * dz < 1e-6) return;
        Location l = e.getLocation();
        float yaw = GaitMath.turn(l.getYaw(), (float) Math.toDegrees(Math.atan2(-dx, dz)), 18);
        e.setRotation(yaw, GaitMath.turn(l.getPitch(), Math.clamp(pitch, -50, 60), 12));
        e.setBodyYaw(yaw);
    }

    private static double sq(double v) {
        return v * v;
    }
}
