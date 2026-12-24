package gg.resona.mob.ability;

import gg.resona.combat.Element;
import gg.resona.core.util.Keys;
import gg.resona.mob.logic.AbilityConditions;
import gg.resona.mob.logic.AbilityShapes;
import gg.resona.mob.logic.Geometry;
import gg.resona.mob.logic.LeapArc;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.AbilityType;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;

/**
 * Ability scheduler. Only engaged mobs (those with a target) are visited: casts progress every tick, idle mobs
 * evaluate their ready abilities every 5 ticks (staggered by entity id). A cast has a wind-up (telegraph, the mob
 * is rooted unless the ability is mobile) and, for charges, leaps and channelled beams, an active stage.
 */
public final class AbilityRunner {

    /** Shared delay between two abilities of the same mob. */
    public static final int GLOBAL_COOLDOWN = 30;
    private static final NamespacedKey ROOT = Keys.of("mob_cast_root");
    private static final NamespacedKey ENRAGE_SPEED = Keys.of("mob_enrage_speed");

    private final MobEngine engine;
    private final MobRuntime rt;
    private final Set<ActiveMob> engaged = new LinkedHashSet<>();

    enum Stage {WINDUP, ACTIVE}

    static final class Cast {
        final AbilityDef a;
        final int index;
        final long start;
        final long windupEnd;
        Player target;
        Location point;
        Vector dir;
        Stage stage = Stage.WINDUP;
        long activeEnd;
        long nextPulse;
        final Set<UUID> hit = new HashSet<>();
        /** When a channelled beam last touched each player: only the first touch hits in full. */
        final java.util.Map<UUID, Long> burnt = new java.util.HashMap<>();
        Location origin;
        double travelled;
        /** Extra ground-zone targets and their points (zones dropped on several players), primary first. */
        final List<Player> targets = new ArrayList<>(2);
        final List<Location> points = new ArrayList<>(2);
        /** Drawn warnings, in the order {@link #telegraph} asks for them; a null entry is drawn with particles. */
        final List<Omens.Mark> omens = new ArrayList<>(2);
        /** The beam itself while it is channelled, one per spoke. */
        final List<Omens.Mark> rays = new ArrayList<>(2);

        int left(long now) {
            return (int) Math.max(1, windupEnd - now);
        }

        void clearOmens() {
            for (Omens.Mark o : omens) if (o != null) o.remove();
            for (Omens.Mark o : rays) if (o != null) o.remove();
            omens.clear();
            rays.clear();
        }

        Cast(AbilityDef a, int index, long start) {
            this.a = a;
            this.index = index;
            this.start = start;
            this.windupEnd = start + a.cast();
        }

        double progress(long now) {
            return a.cast() <= 0 ? 1 : Math.clamp((now - start) / (double) a.cast(), 0, 1);
        }
    }

    public AbilityRunner(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    // ------------------------------------------------------------------ ability lists

    /** Rebuilds the mob's ability list from scratch: base abilities plus the current boss phase's (cumulative) set. */
    public void rebuild(ActiveMob m, long now) {
        rebuild(m, now, false);
    }

    /**
     * Rebuilds the ability list. With {@code keepTimers} (phase change mid-fight) abilities that were already
     * available keep their cooldowns and only the newly added ones get their initial delay.
     */
    public void rebuild(ActiveMob m, long now, boolean keepTimers) {
        List<AbilityDef> list = new ArrayList<>(m.def.abilities());
        if (m.boss != null && !m.boss.spec.phases().isEmpty()) list.addAll(m.boss.spec.abilitiesThrough(m.boss.phase()));
        if (m.options.minion()) list.removeIf(a -> a.type() == AbilityType.SUMMON || a.type() == AbilityType.SHIELD_PHASE);
        java.util.Map<String, Long> kept = new java.util.HashMap<>();
        if (keepTimers) {
            for (int i = 0; i < m.abilities.size(); i++) kept.put(m.abilities.get(i).id(), now + m.cooldowns.remaining(i, now));
        }
        m.abilities = List.copyOf(list);
        m.cooldowns.resize(m.abilities.size());
        m.cooldowns.reset();
        for (int i = 0; i < m.abilities.size(); i++) {
            Long until = kept.get(m.abilities.get(i).id());
            m.cooldowns.delay(i, until != null ? until : now + m.abilities.get(i).initialCooldown());
        }
    }

    /** Copies of the caster (splits, echo summons) have no abilities. */
    public void strip(ActiveMob m) {
        cancel(m, false);
        m.abilities = List.of();
        m.cooldowns.resize(0);
    }

    // ------------------------------------------------------------------ engagement

    public void engage(ActiveMob m, long now) {
        if (engaged.add(m)) {
            m.cooldowns.reset();
            for (int i = 0; i < m.abilities.size(); i++) m.cooldowns.delay(i, now + m.abilities.get(i).initialCooldown());
        }
    }

    public void disengage(ActiveMob m) {
        engaged.remove(m);
        cancel(m, false);
    }

    /** Leash/boss reset: cooldowns, once-flags and enrage are cleared. */
    public void reset(ActiveMob m) {
        disengage(m);
        m.usedOnce.clear();
        m.cooldowns.reset();
        clearEnrage(m);
    }

    public void forget(ActiveMob m) {
        engaged.remove(m);
        finish(m);
    }

    /** Whether the mob is busy with an ability (the brain does not move or attack meanwhile). */
    public boolean isBusy(ActiveMob m) {
        return m.cast instanceof Cast c && (c.stage == Stage.ACTIVE || !c.a.mobile());
    }

    /** Whether the mob is in an ability's telegraph (windup), e.g. for a cast pose of its body. */
    public static boolean winding(ActiveMob m) {
        return m.cast instanceof Cast c && c.stage == Stage.WINDUP;
    }

    public int engagedCount() {
        return engaged.size();
    }

    // ------------------------------------------------------------------ tick

    public void tick(long now) {
        if (engaged.isEmpty()) return;
        RandomGenerator rng = ThreadLocalRandom.current();
        for (ActiveMob m : engaged.toArray(new ActiveMob[0])) {
            if (!m.isAlive() || m.evading) {
                if (m.removed || !m.entity.isValid()) engaged.remove(m);
                cancel(m, false);
                continue;
            }
            if (m.enrageUntil != 0 && now >= m.enrageUntil) clearEnrage(m);
            if (m.cast instanceof Cast c) {
                progress(m, c, now);
            } else if (!m.abilities.isEmpty() && !gg.resona.mob.boss.BossManager.driven(m) && ((now + m.uuid.hashCode()) & 3) == 0) {
                choose(m, now, rng);
            }
        }
    }

    private void choose(ActiveMob m, long now, RandomGenerator rng) {
        Mob e = m.entity;
        if (!rt.combat.canAct(e) || !rt.combat.canCast(e)) return;
        Player target = m.target != null && m.target.isValid() && m.target.getWorld() == e.getWorld() ? m.target : null;
        double dist = target == null ? Double.NaN : target.getLocation().distance(e.getLocation());
        double hp = m.hpFraction();
        int bestPriority = Integer.MIN_VALUE;
        List<Integer> pool = new ArrayList<>(4);
        boolean rooted = rt.combat.isRooted(e);
        for (int i = 0; i < m.abilities.size(); i++) {
            if (!m.cooldowns.ready(i, now)) continue;
            AbilityDef a = m.abilities.get(i);
            if (rooted && a.type().movesCaster()) continue;
            if (a.priority() < bestPriority) continue;
            int near = a.minPlayers() > 0 ? countPlayers(e.getLocation(), a.radius() > 0 ? a.radius() : 8) : 0;
            int wounded = a.type() == AbilityType.HEAL_ALLIES ? woundedAllies(m, a.radius()) : 0;
            AbilityConditions.Snapshot s = new AbilityConditions.Snapshot(hp, dist, near, m.summonCount(a.id()),
                    wounded, m.usedOnce.contains(a.id()), rng.nextDouble());
            if (!AbilityConditions.usable(a, s)) continue;
            if (a.type().needsTarget() && target != null && a.type() != AbilityType.TELEPORT_BEHIND
                    && a.type() != AbilityType.LEAP_SLAM && !e.hasLineOfSight(target)) continue;
            if (a.priority() > bestPriority) {
                bestPriority = a.priority();
                pool.clear();
            }
            pool.add(i);
        }
        if (pool.isEmpty()) return;
        double total = 0;
        for (int i : pool) total += m.abilities.get(i).weight();
        double r = rng.nextDouble() * total;
        int pick = pool.getLast();
        for (int i : pool) {
            r -= m.abilities.get(i).weight();
            if (r <= 0) {
                pick = i;
                break;
            }
        }
        start(m, pick, target, now);
    }

    private int countPlayers(Location at, double radius) {
        int n = 0;
        for (Player p : at.getWorld().getNearbyPlayers(at, radius)) if (engine.validTarget(p)) n++;
        return n;
    }

    private int woundedAllies(ActiveMob m, double radius) {
        int n = 0;
        for (ActiveMob o : rt.registry.near(m.entity.getLocation(), radius)) {
            if (o != m && o.isAlive() && o.hpFraction() < 0.7) n++;
        }
        return n;
    }

    /** Starts an ability immediately (admin/debug and phase scripts use it too). */
    public void start(ActiveMob m, int index, Player target, long now) {
        AbilityDef a = m.abilities.get(index);
        m.cooldowns.trigger(index, now, a.cooldown(), GLOBAL_COOLDOWN);
        if (a.once()) m.usedOnce.add(a.id());
        Cast c = new Cast(a, index, now);
        c.target = target;
        c.origin = m.entity.getLocation();
        if (target != null) {
            c.point = target.getLocation();
            c.dir = horizontal(target.getLocation().toVector().subtract(m.entity.getLocation().toVector()));
        } else {
            c.point = m.entity.getLocation();
            c.dir = m.entity.getLocation().getDirection().setY(0);
        }
        if (a.zoneTargets() > 1) pickZoneTargets(m, c);
        m.cast = c;
        if (!a.mobile()) root(m);
        cue(m, a, true);
        if (a.cast() <= 0) release(m, c, now);
    }

    private void progress(ActiveMob m, Cast c, long now) {
        Mob e = m.entity;
        // a bind (root) stops a dash, jump or teleport whether it is winding up or under way
        if (!rt.combat.canAct(e) || (c.stage == Stage.WINDUP && !rt.combat.canCast(e))
                || (c.a.type().movesCaster() && rt.combat.isRooted(e))) {
            interrupt(m);
            return;
        }
        if (c.stage == Stage.WINDUP) {
            double p = c.progress(now);
            track(m, c, p);
            if (!c.a.mobile()) e.getPathfinder().stopPathfinding();
            if (c.target != null && c.target.isValid()) e.lookAt(c.target);
            if (((now - c.start) & 1) == 0) telegraph(m, c, p, now);
            if (now >= c.windupEnd) release(m, c, now);
            return;
        }
        active(m, c, now);
    }

    /** Ground and lane targets follow the target for the first part of the cast, then lock. */
    private static void track(ActiveMob m, Cast c, double progress) {
        if (!c.targets.isEmpty() && progress <= 0.5) {
            for (int i = 0; i < c.targets.size(); i++) {
                Player t = c.targets.get(i);
                if (t.isValid() && t.getWorld() == m.entity.getWorld()) c.points.set(i, t.getLocation());
            }
        }
        if (c.target == null || !c.target.isValid() || c.target.getWorld() != m.entity.getWorld()) return;
        double lockAt = switch (c.a.type()) {
            case CHARGE -> 0.6;
            case BEAM -> 0.7;
            case LEAP_SLAM, GROUND_ZONE -> 0.5;
            default -> 1.0;
        };
        if (progress > lockAt) return;
        c.point = c.target.getLocation();
        Vector d = horizontal(c.target.getLocation().toVector().subtract(m.entity.getLocation().toVector()));
        if (d.lengthSquared() > 1e-4) c.dir = d;
    }

    private void telegraph(ActiveMob m, Cast c, double p, long now) {
        Location at = m.entity.getLocation();
        AbilityDef a = c.a;
        int left = c.left(now);
        switch (a.type()) {
            case CHARGE -> lane(c, 0, at, c.dir, floorAhead(at, c.dir, clip(at, c.dir, a.length())), chargeReach(m, a), p, a.element(), left);
            case LEAP_SLAM -> area(c, 0, ground(c.point), a, p, left + leapTicks(at, c.point));
            case AOE_PULSE -> area(c, 0, at, a, p, left);
            case GROUND_ZONE -> {
                if (c.points.isEmpty()) area(c, 0, ground(c.point), a, p, left);
                for (int i = 0; i < c.points.size(); i++) area(c, i, ground(c.points.get(i)), a, p, left);
            }
            case BEAM -> beamLanes(m, c, p, left);
            case PROJECTILE_VOLLEY -> {
                if (m.boss == null || a.count() < 2) Telegraphs.charge(at, m.entity.getHeight(), p, a.element());
                else volleyLanes(m, c, p, left);
            }
            case TELEPORT_BEHIND -> Telegraphs.puff(Particle.PORTAL, at.clone().add(0, 1, 0), 6, 0.4, 0.2);
            default -> Telegraphs.charge(at, m.entity.getHeight(), p, a.element());
        }
    }

    /** Half-width of the strip a charging body really sweeps. */
    private static double chargeReach(ActiveMob m, AbilityDef a) {
        return a.width() + m.entity.getWidth() / 2;
    }

    /** Half-width in which a beam hits (see {@link #beamLine}), measured to the edge of a player's body. */
    private static double beamReach(AbilityDef a) {
        return Math.max(0.3, a.width()) + 0.1;
    }

    private static int leapTicks(Location from, Location to) {
        return (int) Math.clamp(Math.round(8 + Math.sqrt(Geometry.distSqXZ(from.getX(), from.getZ(), to.getX(), to.getZ())) * 0.9), 10, 28);
    }

    private static void area(Cast c, int i, Location center, AbilityDef a, double p, int left) {
        double inner = a.type() == AbilityType.AOE_PULSE ? a.inner() : 0;
        if (c.omens.size() <= i) c.omens.add(Omens.area(center, a.radius(), inner, a.share(), a.element(), left));
        else if (c.omens.get(i) instanceof Omens.Area o) o.move(center);
        if (c.omens.get(i) != null) return;
        Telegraphs.circle(center, a.radius(), p, a.element());
        if (inner > 0) Telegraphs.safeRing(center, inner);
    }

    /** {@code left} 0: the lane is hurting now. */
    private static void lane(Cast c, int i, Location from, Vector dir, double length, double half, double p, Element e, int left) {
        if (c.omens.size() <= i) c.omens.add(Omens.lane(from, dir, length, half, e, left));
        else if (c.omens.get(i) instanceof Omens.Lane o) o.aim(from, dir, length);
        if (c.omens.get(i) == null) Telegraphs.lane(from, dir.getX(), 0, dir.getZ(), length, half, p, e);
    }

    /** Ground under every spoke of a beam, and the way a sweeping one will turn. */
    private static void beamLanes(ActiveMob m, Cast c, double p, int left) {
        AbilityDef a = c.a;
        Location feet = m.entity.getLocation();
        if (!a.radialBeam()) {
            Location eye = m.entity.getEyeLocation();
            Vector dir = beamDir(m, c);
            double flat = Math.hypot(dir.getX(), dir.getZ());
            lane(c, 0, feet, dir, clip(eye, dir, a.length()) * Math.max(0.2, flat), beamReach(a), p, a.element(), left);
            return;
        }
        Location base = radialOrigin(m);
        int i = 0;
        for (double[] d : AbilityShapes.spokes(c.dir.getX(), c.dir.getZ(), a.beams())) {
            Vector v = new Vector(d[0], 0, d[1]);
            lane(c, i++, feet, v, clip(base, v, a.length()), beamReach(a), p, a.element(), left);
        }
        if (a.sweep() == 0 || left <= 0) return;
        for (double[] d : AbilityShapes.spokes(c.dir.getX(), c.dir.getZ(), a.beams())) {
            Vector v = new Vector(d[0], 0, d[1]);
            if (c.omens.size() <= i) c.omens.add(Omens.turn(feet, v, Math.min(5.5, a.length() * 0.55), a.sweep() > 0, a.element(), left));
            else if (c.omens.get(i) instanceof Omens.Turn t) t.aim(feet, v);
            if (c.omens.get(i++) == null) Telegraphs.sweepArrow(base, d[0], d[1], a.sweep(), a.length() * 0.6, a.element());
        }
    }

    /** A boss fanning out projectiles shows where each will fly. */
    private static void volleyLanes(ActiveMob m, Cast c, double p, int left) {
        Location at = m.entity.getLocation();
        Vector aim = c.target != null && c.target.isValid() ? horizontal(c.target.getLocation().toVector().subtract(at.toVector())) : c.dir;
        int n = Math.min(9, c.a.count());
        for (int i = 0; i < n; i++) {
            double[] r = Geometry.rotateXZ(aim.getX(), aim.getZ(), -c.a.spread() / 2 + c.a.spread() * i / (n - 1));
            Vector v = new Vector(r[0], 0, r[1]);
            lane(c, i, at, v, clip(at, v, 9), 0.35, p, c.a.element(), left);
        }
    }

    // ------------------------------------------------------------------ release

    private void release(ActiveMob m, Cast c, long now) {
        AbilityDef a = c.a;
        Mob e = m.entity;
        Location at = e.getLocation();
        cue(m, a, false);
        switch (a.type()) {
            case CHARGE -> {
                c.stage = Stage.ACTIVE;
                c.origin = at.clone();
                int ticks = (int) Math.ceil(a.length() / Math.max(0.2, a.speed()));
                c.activeEnd = now + Math.clamp(ticks, 2, 60);
                for (Omens.Mark o : c.omens) if (o != null) o.grace = 70;
                unroot(m);
                return;
            }
            case LEAP_SLAM -> {
                Location dest = ground(c.point);
                double dx = dest.getX() - at.getX(), dz = dest.getZ() - at.getZ();
                double d = Math.sqrt(dx * dx + dz * dz);
                int ticks = leapTicks(at, dest);
                double h = LeapArc.horizontalSpeed(d, ticks);
                double vy = LeapArc.verticalSpeed(dest.getY() - at.getY(), ticks);
                Vector v = d < 1e-3 ? new Vector(0, 0.6, 0) : new Vector(dx / d * h, Math.max(0.42, vy), dz / d * h);
                unroot(m);
                e.getPathfinder().stopPathfinding();
                e.setVelocity(v);
                c.stage = Stage.ACTIVE;
                c.point = dest;
                c.activeEnd = now + ticks + 20;
                if (!c.omens.isEmpty() && c.omens.getFirst() instanceof Omens.Area o) {
                    o.move(dest);
                    o.grace = 30;
                    o.retime(ticks);
                }
                c.nextPulse = now + 4;
                return;
            }
            case PROJECTILE_VOLLEY -> volley(m, c);
            case AOE_PULSE -> {
                Strike s = Strike.of(m, a, true);
                List<Player> hit = new ArrayList<>();
                for (Player p : playersInRadius(at, a.radius(), 3)) {
                    double dsq = Geometry.distSqXZ(p.getX(), p.getZ(), at.getX(), at.getZ());
                    if (AbilityShapes.inRing(dsq, a.inner(), a.radius() + 0.4)) hit.add(p);
                }
                if (a.share()) s = s.scaled(AbilityShapes.shareFactor(hit.size()));
                for (Player p : hit) s.apply(rt, p, at);
                Telegraphs.impact(at, a.inner(), a.radius(), a.element());
            }
            case SUMMON -> summon(m, a, c.target, false);
            case HEAL_ALLIES -> heal(m, a);
            case ENRAGE -> enrage(m, a, now);
            case TELEPORT_BEHIND -> teleportBehind(m, c);
            case BEAM -> {
                c.dir = a.radialBeam() ? horizontal(c.dir.clone()) : beamDir(m, c);
                if (a.duration() <= 0) {
                    beamPulse(m, c, true);
                } else {
                    c.stage = Stage.ACTIVE;
                    c.clearOmens();
                    c.activeEnd = now + a.duration();
                    c.nextPulse = now;
                    return;
                }
            }
            case GROUND_ZONE -> {
                List<Location> centers = c.points.isEmpty() ? List.of(c.point) : c.points;
                for (Location pt : centers) {
                    Location center = ground(pt);
                    engine.hazards.place(Strike.of(m, a, true), center,
                            new Hazards.Spec(a.radius(), 2.5, a.duration(), a.interval(), zoneFlavor(a.element())), now);
                    Telegraphs.impact(center, 0, a.radius(), a.element());
                }
            }
            case SHIELD_PHASE -> shieldPhase(m, a, c.target, now);
            case SIGNATURE -> {
                int stand = engine.bosses.signature(m, a, c.target, now);
                if (stand > 0) {
                    c.stage = Stage.ACTIVE;
                    c.activeEnd = now + stand;
                    return;
                }
            }
        }
        finish(m);
    }

    private void active(ActiveMob m, Cast c, long now) {
        AbilityDef a = c.a;
        Mob e = m.entity;
        switch (a.type()) {
            case CHARGE -> {
                Vector v = c.dir.clone().normalize().multiply(a.speed());
                e.setVelocity(new Vector(v.getX(), Math.min(e.getVelocity().getY(), 0.1), v.getZ()));
                e.setFallDistance(0);
                c.travelled += a.speed();
                Location at = e.getLocation();
                Strike s = Strike.of(m, a, false);
                double reach = a.width() + e.getWidth() / 2;
                for (Player p : at.getWorld().getNearbyPlayers(at, reach + 1, 2.5)) {
                    if (c.hit.contains(p.getUniqueId()) || !engine.validTarget(p)) continue;
                    if (Geometry.distSqXZ(p.getX(), p.getZ(), at.getX(), at.getZ()) > (reach + 0.3) * (reach + 0.3)) continue;
                    c.hit.add(p.getUniqueId());
                    s.apply(rt, p, at);
                }
                Telegraphs.puff(Particle.CLOUD, at.clone().add(0, 0.2, 0), 2, 0.2, 0.02);
                boolean blocked = blockedAhead(e, c.dir);
                boolean edge = !blocked && e.isOnGround() && drop(at.clone().add(c.dir.clone().normalize().multiply(a.speed() + 0.8)));
                if (now >= c.activeEnd || c.travelled >= a.length() || blocked || edge) {
                    e.setVelocity(new Vector(0, e.getVelocity().getY(), 0));
                    if (blocked) at.getWorld().playSound(at, Sound.ENTITY_IRON_GOLEM_DAMAGE, 0.8f, 0.7f);
                    finish(m);
                }
            }
            case LEAP_SLAM -> {
                e.setFallDistance(0);
                if ((now >= c.nextPulse && e.isOnGround()) || now >= c.activeEnd) {
                    Location at = e.getLocation();
                    Strike s = Strike.of(m, a, true);
                    List<Player> hit = playersInRadius(at, a.radius(), 3);
                    if (a.share()) s = s.scaled(AbilityShapes.shareFactor(hit.size()));
                    for (Player p : hit) s.apply(rt, p, at);
                    Telegraphs.impact(at, 0, a.radius(), a.element());
                    at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.7f);
                    finish(m);
                }
            }
            case BEAM -> {
                if (!rt.combat.canAct(e)) {
                    interrupt(m);
                    return;
                }
                e.getPathfinder().stopPathfinding();
                if (a.sweep() != 0) {
                    double[] r = Geometry.rotateXZ(c.dir.getX(), c.dir.getZ(), AbilityShapes.sweepPerTick(a.sweep()));
                    c.dir = new Vector(r[0], 0, r[1]);
                }
                if (now >= c.nextPulse) {
                    c.nextPulse = now + a.interval();
                    beamPulse(m, c, false);
                }
                drawBeam(m, c);
                if (now >= c.activeEnd) finish(m);
            }
            case SIGNATURE -> {
                if (now >= c.activeEnd) finish(m);
            }
            default -> finish(m);
        }
    }

    // ------------------------------------------------------------------ effects

    private void volley(ActiveMob m, Cast c) {
        AbilityDef a = c.a;
        Mob e = m.entity;
        Player t = c.target != null && c.target.isValid() ? c.target : null;
        Location eye = e.getEyeLocation();
        Vector aim = t == null ? eye.getDirection()
                : t.getLocation().add(0, t.getHeight() * 0.55, 0).toVector().subtract(eye.toVector());
        double dist = aim.length();
        if (dist < 1e-3) return;
        aim.normalize();
        if (a.projectile() != gg.resona.mob.model.ProjectileKind.ORB) aim.setY(aim.getY() + Math.min(0.25, dist * 0.012));
        Strike s = Strike.of(m, a, false);
        int n = Math.max(1, a.count());
        for (int i = 0; i < n; i++) {
            double ang = n == 1 ? 0 : -a.spread() / 2 + a.spread() * i / (n - 1);
            double[] r = Geometry.rotateXZ(aim.getX(), aim.getZ(), ang);
            engine.projectiles.fire(m, a.projectile(), new Vector(r[0], aim.getY(), r[1]), a.speed(), s, a.model());
        }
    }

    /** Spawns summons; returns how many appeared. */
    private int summon(ActiveMob m, AbilityDef a, Player target, boolean shield) {
        int room = Math.max(0, a.maxSummons() - m.summonCount(a.id()));
        int n = Math.min(Math.max(1, a.count()), room);
        int spawned = 0;
        Location at = m.entity.getLocation();
        RandomGenerator rng = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) {
            double ang = Math.PI * 2 * (i + rng.nextDouble() * 0.5) / n;
            double r = Math.max(1.5, a.radius()) * (0.6 + rng.nextDouble() * 0.4);
            Location spot = engine.safeSpot(at, at.getX() + Math.cos(ang) * r, at.getZ() + Math.sin(ang) * r);
            if (spot == null) spot = at.clone();
            ActiveMob s = engine.spawnMinion(m, a.summon(), spot, a.id());
            if (s == null) continue;
            spawned++;
            if (shield) m.shieldAdds.add(s.uuid);
            Telegraphs.puff(Particle.PORTAL, spot.clone().add(0, 1, 0), 24, 0.4, 0.4);
            if (target != null) engine.brain.engage(s, target);
        }
        if (spawned > 0) at.getWorld().playSound(at, Sound.ENTITY_EVOKER_PREPARE_SUMMON, 0.9f, 0.9f);
        return spawned;
    }

    private void heal(ActiveMob m, AbilityDef a) {
        Location at = m.entity.getLocation();
        for (ActiveMob o : rt.registry.near(at, Math.max(1, a.radius()))) {
            if (!o.isAlive() || o.evading) continue;
            double amount = o.maxHealth() * a.heal();
            rt.combat.heal(m, o, amount, false);
            Telegraphs.puff(Particle.HAPPY_VILLAGER, o.entity.getLocation().add(0, o.entity.getHeight() + 0.3, 0), 6, 0.3, 0);
        }
        at.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.3f);
    }

    private void enrage(ActiveMob m, AbilityDef a, long now) {
        m.dealtBonus.put("enrage", a.damageBonus());
        AttributeInstance speed = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null && a.speedBonus() > 0) {
            speed.removeModifier(ENRAGE_SPEED);
            speed.addTransientModifier(new AttributeModifier(ENRAGE_SPEED, a.speedBonus(), AttributeModifier.Operation.ADD_SCALAR));
        }
        m.enraged = true;
        m.enrageUntil = a.duration() > 0 ? now + a.duration() : 0;
        m.plateDirty = true;
        Location at = m.entity.getLocation().add(0, m.entity.getHeight(), 0);
        Telegraphs.puff(Particle.ANGRY_VILLAGER, at, 6, 0.4, 0);
        at.getWorld().playSound(at, Sound.ENTITY_RAVAGER_ROAR, 1f, 1.1f);
    }

    public void clearEnrage(ActiveMob m) {
        m.dealtBonus.remove("enrage");
        AttributeInstance speed = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(ENRAGE_SPEED);
        if (m.enraged) m.plateDirty = true;
        m.enraged = false;
        m.enrageUntil = 0;
    }

    private void teleportBehind(ActiveMob m, Cast c) {
        Player t = c.target;
        if (t == null || !t.isValid() || t.getWorld() != m.entity.getWorld()) return;
        Location tl = t.getLocation();
        Vector back = tl.getDirection().setY(0);
        if (back.lengthSquared() < 1e-4) back = new Vector(0, 0, 1);
        back.normalize().multiply(-1);
        Location dest = null;
        for (double d : new double[]{2.2, 1.6, 2.8}) {
            for (double side : new double[]{0, 35, -35}) {
                double[] r = Geometry.rotateXZ(back.getX(), back.getZ(), side);
                Location cand = engine.safeSpot(tl, tl.getX() + r[0] * d, tl.getZ() + r[1] * d);
                if (cand != null && Math.abs(cand.getY() - tl.getY()) <= 2.5) {
                    dest = cand;
                    break;
                }
            }
            if (dest != null) break;
        }
        if (dest == null) return;
        Location from = m.entity.getLocation();
        dest.setDirection(tl.toVector().subtract(dest.toVector()));
        Telegraphs.puff(Particle.PORTAL, from.clone().add(0, 1, 0), 30, 0.4, 0.5);
        engine.teleport(m, dest);
        Telegraphs.puff(Particle.REVERSE_PORTAL, dest.clone().add(0, 1, 0), 30, 0.4, 0.1);
        dest.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.2f);
        if (c.a.coefficient() > 0) {
            m.entity.swingMainHand();
            Strike.of(m, c.a, false).apply(rt, t, dest);
        }
    }

    private void shieldPhase(ActiveMob m, AbilityDef a, Player target, long now) {
        int n = summon(m, a, target, true);
        if (n <= 0) return;
        m.shieldPhaseUntil = now + a.duration();
        m.plateDirty = true;
        engine.bosses.shieldChanged(m);
        Location at = m.entity.getLocation().add(0, m.entity.getHeight() / 2, 0);
        at.getWorld().playSound(at, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
    }

    private static Vector beamDir(ActiveMob m, Cast c) {
        Location eye = m.entity.getEyeLocation();
        if (c.stage == Stage.WINDUP && c.target != null && c.target.isValid() && c.progress(MobRuntime.now()) <= 0.7) {
            Vector v = c.target.getLocation().add(0, c.target.getHeight() * 0.5, 0).toVector().subtract(eye.toVector());
            if (v.lengthSquared() > 1e-4) c.dir = v.normalize();
        }
        Vector d = c.dir.clone();
        return d.lengthSquared() < 1e-6 ? eye.getDirection() : d.normalize();
    }

    private void beamPulse(ActiveMob m, Cast c, boolean single) {
        if (c.a.radialBeam()) {
            Location base = radialOrigin(m);
            Set<UUID> struck = new HashSet<>();
            for (double[] d : AbilityShapes.spokes(c.dir.getX(), c.dir.getZ(), c.a.beams())) {
                beamLine(m, c, base, new Vector(d[0], 0, d[1]), single, struck);
            }
            if (single) base.getWorld().playSound(base, Sound.ENTITY_GUARDIAN_ATTACK, 1f, 1.2f);
            return;
        }
        beamLine(m, c, m.entity.getEyeLocation(), c.dir.clone(), single, null);
        if (single) m.entity.getWorld().playSound(m.entity.getEyeLocation(), Sound.ENTITY_GUARDIAN_ATTACK, 1f, 1.4f);
    }

    /** One beam segment from {@code eye} along {@code dir}: hits each player once per pulse ({@code struck}). */
    private void beamLine(ActiveMob m, Cast c, Location eye, Vector dir, boolean single, Set<UUID> struck) {
        dir = dir.clone().normalize();
        double len = clip(eye, dir, c.a.length());
        double w = Math.max(0.3, c.a.width()) + 0.4;
        Strike s = Strike.of(m, c.a, true);
        Vector end = eye.toVector().add(dir.clone().multiply(len));
        Location mid = eye.clone().add(dir.clone().multiply(len / 2));
        for (Player p : eye.getWorld().getNearbyPlayers(mid, len / 2 + w + 1)) {
            if (!engine.validTarget(p)) continue;
            Location pl = p.getLocation().add(0, p.getHeight() / 2, 0);
            double dsq = Geometry.distSqToSegment(pl.getX(), pl.getY(), pl.getZ(), eye.getX(), eye.getY(), eye.getZ(),
                    end.getX(), end.getY(), end.getZ());
            if (dsq > w * w || struck != null && !struck.add(p.getUniqueId())) continue;
            if (single) {
                s.apply(rt, p, eye);
                continue;
            }
            Long last = c.burnt.put(p.getUniqueId(), c.nextPulse);
            boolean staying = last != null && c.nextPulse - last <= AbilityShapes.BEAM_FORGET;
            (staying ? s.scaled(AbilityShapes.BEAM_STAY) : s).apply(rt, p, null);
        }
        if (single) {
            if (Omens.ray(eye, dir, len, beamReach(c.a), c.a.element(), 7) == null) drawLine(eye, dir, len, c.a);
        }
    }

    /** The channelled beam and the ground it covers, every tick. */
    private void drawBeam(ActiveMob m, Cast c) {
        beamLanes(m, c, 1, 0);
        if (c.a.radialBeam()) {
            Location base = radialOrigin(m);
            int i = 0;
            for (double[] d : AbilityShapes.spokes(c.dir.getX(), c.dir.getZ(), c.a.beams())) {
                Vector v = new Vector(d[0], 0, d[1]);
                ray(c, i++, base, v, clip(base, v, c.a.length()));
            }
            return;
        }
        Location eye = m.entity.getEyeLocation();
        Vector dir = c.dir.clone().normalize();
        ray(c, 0, eye, dir, clip(eye, dir, c.a.length()));
    }

    private static void ray(Cast c, int i, Location from, Vector dir, double length) {
        if (c.rays.size() <= i) c.rays.add(Omens.ray(from, dir, length, beamReach(c.a), c.a.element(), c.a.duration() + 5));
        else if (c.rays.get(i) instanceof Omens.Ray r) r.aim(from, dir, length);
        if (c.rays.get(i) == null) drawLine(from, dir, length, c.a);
    }

    private static void drawLine(Location eye, Vector dir, double len, AbilityDef a) {
        World w = eye.getWorld();
        var color = Telegraphs.color(a.element());
        for (double t = 0.6; t <= len; t += 0.35) {
            Particle.DUST.builder().location(w, eye.getX() + dir.getX() * t, eye.getY() + dir.getY() * t,
                    eye.getZ() + dir.getZ() * t).count(1).color(color, 1.6f).receivers(64).spawn();
        }
    }

    // ------------------------------------------------------------------ lifecycle helpers

    private void finish(ActiveMob m) {
        if (m.cast instanceof Cast c) c.clearOmens();
        unroot(m);
        m.cast = null;
    }

    /** Interrupted by a stun/silence: the cooldown stays spent. */
    private void interrupt(ActiveMob m) {
        Location at = m.entity.getLocation().add(0, m.entity.getHeight(), 0);
        Telegraphs.puff(Particle.SMOKE, at, 8, 0.3, 0.02);
        at.getWorld().playSound(at, Sound.BLOCK_FIRE_EXTINGUISH, 0.6f, 1.4f);
        finish(m);
    }

    public void cancel(ActiveMob m, boolean visual) {
        if (m.cast == null) return;
        if (visual) interrupt(m);
        else finish(m);
    }

    private static void root(ActiveMob m) {
        AttributeInstance a = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (a == null) return;
        a.removeModifier(ROOT);
        a.addTransientModifier(new AttributeModifier(ROOT, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        m.entity.getPathfinder().stopPathfinding();
    }

    private static void unroot(ActiveMob m) {
        AttributeInstance a = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (a != null) a.removeModifier(ROOT);
    }

    private void cue(ActiveMob m, AbilityDef a, boolean windup) {
        Location at = m.entity.getLocation();
        World w = at.getWorld();
        if (windup) {
            Sound s = switch (a.type()) {
                case CHARGE -> Sound.ENTITY_RAVAGER_STEP;
                case LEAP_SLAM -> Sound.ENTITY_WARDEN_ATTACK_IMPACT;
                case PROJECTILE_VOLLEY -> Sound.ITEM_CROSSBOW_LOADING_START;
                case AOE_PULSE, GROUND_ZONE -> Sound.BLOCK_RESPAWN_ANCHOR_CHARGE;
                case SUMMON, SHIELD_PHASE -> Sound.ENTITY_EVOKER_PREPARE_SUMMON;
                case HEAL_ALLIES -> Sound.BLOCK_AMETHYST_BLOCK_CHIME;
                case ENRAGE -> Sound.ENTITY_RAVAGER_STUNNED;
                case TELEPORT_BEHIND -> Sound.ENTITY_ENDERMAN_AMBIENT;
                case BEAM -> Sound.ENTITY_GUARDIAN_ATTACK;
                case SIGNATURE -> Sound.ENTITY_RAVAGER_STEP;
            };
            if (a.cast() > 0) w.playSound(at, s, 0.9f, a.type() == AbilityType.BEAM ? 0.6f : 1f);
        } else if (a.type() == AbilityType.AOE_PULSE) {
            w.playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.7f, 1.4f);
        } else if (a.type() == AbilityType.PROJECTILE_VOLLEY && a.projectile() != gg.resona.mob.model.ProjectileKind.ORB) {
            w.playSound(at, Sound.ENTITY_SKELETON_SHOOT, 1f, 0.9f);
        } else if (a.type() == AbilityType.CHARGE) {
            w.playSound(at, Sound.ENTITY_HOGLIN_ATTACK, 1f, 0.8f);
        }
    }

    private static Particle zoneFlavor(Element e) {
        return switch (e == null ? Element.PHYSICAL : e) {
            case FIRE -> Particle.FLAME;
            case FROST -> Particle.SNOWFLAKE;
            case LIGHTNING -> Particle.ELECTRIC_SPARK;
            case VOID -> Particle.REVERSE_PORTAL;
            case HOLY -> Particle.END_ROD;
            case PHYSICAL -> Particle.CRIT;
        };
    }

    private List<Player> playersInRadius(Location at, double radius, double height) {
        List<Player> out = new ArrayList<>();
        for (Player p : at.getWorld().getNearbyPlayers(at, radius + 1, height + 1)) {
            if (!engine.validTarget(p)) continue;
            Location l = p.getLocation();
            if (Geometry.inCylinder(l.getX(), l.getY(), l.getZ(), at.getX(), at.getY() - 1, at.getZ(), radius + 0.4, height + 1)) out.add(p);
        }
        return out;
    }

    /** Radial beams run level at chest height of a player standing beside the caster. */
    private static Location radialOrigin(ActiveMob m) {
        return m.entity.getLocation().add(0, 1.0, 0);
    }

    /** Zones on several players: the target first, then other valid players within the ability's reach. */
    private void pickZoneTargets(ActiveMob m, Cast c) {
        Location at = m.entity.getLocation();
        List<Player> near = new ArrayList<>();
        for (Player p : at.getWorld().getNearbyPlayers(at, Math.max(4, c.a.maxRange()))) {
            if (engine.validTarget(p)) near.add(p);
        }
        java.util.Collections.shuffle(near, ThreadLocalRandom.current());
        int primary = -1;
        for (int i = 0; c.target != null && i < near.size(); i++) {
            if (near.get(i).getUniqueId().equals(c.target.getUniqueId())) primary = i;
        }
        for (int i : AbilityShapes.zoneTargets(near.size(), primary, c.a.zoneTargets())) {
            c.targets.add(near.get(i));
            c.points.add(near.get(i).getLocation());
        }
    }

    public static Vector horizontal(Vector v) {
        v.setY(0);
        return v.lengthSquared() < 1e-6 ? new Vector(0, 0, 1) : v.normalize();
    }

    /** Distance along {@code dir} until the first solid block, capped at {@code max}. */
    private static double clip(Location from, Vector dir, double max) {
        if (dir.lengthSquared() < 1e-6) return max;
        RayTraceResult r = from.getWorld().rayTraceBlocks(from.clone().add(0, 0.5, 0), dir.clone().normalize(), max,
                FluidCollisionMode.NEVER, true);
        return r == null ? max : Math.max(0.5, r.getHitPosition().distance(from.toVector().add(new Vector(0, 0.5, 0))));
    }

    /** A fall deeper than this stops a charge. */
    private static final int BRINK = 5;

    /** How far of {@code max} a charge can run before the ground falls away: it brakes at the brink, and so does its strip. */
    private static double floorAhead(Location from, Vector dir, double max) {
        if (dir.lengthSquared() < 1e-6) return max;
        Vector step = dir.clone().normalize();
        for (double d = 1; d < max; d++) if (drop(from.clone().add(step.clone().multiply(d)))) return Math.max(0.5, d - 0.8);
        return max;
    }

    /** Free run along {@code dir}: up to a wall, a brink or {@code max}. */
    public static double reach(Location from, Vector dir, double max) {
        return floorAhead(from, dir, clip(from, dir, max));
    }

    /** No floor within {@link #BRINK} blocks under this point. */
    private static boolean drop(Location at) {
        Block b = at.clone().add(0, 1.2, 0).getBlock();
        for (int i = 0; i <= BRINK + 1; i++) {
            if (!b.isPassable() || b.isLiquid()) return false;
            b = b.getRelative(0, -1, 0);
        }
        return true;
    }

    private static boolean blockedAhead(Mob e, Vector dir) {
        Location at = e.getLocation();
        Vector d = dir.clone().normalize().multiply(e.getWidth() / 2 + 0.6);
        Block feet = at.clone().add(d).add(0, 0.5, 0).getBlock();
        Block head = at.clone().add(d).add(0, Math.min(1.5, e.getHeight() - 0.2), 0).getBlock();
        return feet.isSolid() && head.isSolid() || feet.isSolid() && feet.getRelative(0, 1, 0).isSolid();
    }

    /** Snaps a point to the ground below it (within 6 blocks), for telegraph and zone placement. */
    public static Location ground(Location p) {
        Location l = p.clone();
        Block b = l.getBlock();
        for (int i = 0; i < 6 && !b.getRelative(0, -1, 0).isSolid() && b.getY() > l.getWorld().getMinHeight(); i++) {
            b = b.getRelative(0, -1, 0);
        }
        l.setY(b.getY());
        return l;
    }
}
