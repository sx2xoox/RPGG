package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Everything a skill leaves running after the cast: simulated projectiles, zones, delayed actions and
 * taunts. Ticked every server tick; entries are dropped when their caster unloads. Main thread only.
 */
public final class SkillRuntime {

    /** Hard caps so a misbehaving client or content file cannot flood the server. */
    public static final int MAX_PROJECTILES = 600;
    public static final int MAX_PROJECTILES_PER_CASTER = 24;
    public static final int MAX_ZONES_PER_CASTER = 12;
    private static final double SUBSTEP = 0.5;

    private ActionExecutor exec;
    private long tick;

    private final List<ProjectileRun> projectiles = new ArrayList<>();
    private final List<ZoneRun> zones = new ArrayList<>();
    private final List<Pending> pending = new ArrayList<>();
    private final Map<UUID, Taunt> taunts = new HashMap<>();
    private final List<ShowRun> shows = new ArrayList<>();

    /** Hard cap on animated displays alive at once (ultimates spawn a handful each). */
    public static final int MAX_SHOWS = 240;

    public void bind(ActionExecutor exec) {
        this.exec = exec;
    }

    /**
     * How a taunt reaches a mob. The mob module installs the real one ({@code MobService.taunt}) so custom mobs are
     * re-engaged on their own brain; the default only pokes the vanilla target, which is all plain mobs need.
     */
    public interface Taunter {
        /** Makes {@code mob} turn on {@code caster}. False when it cannot be taunted (resetting boss, invalid caster). */
        boolean taunt(Mob mob, Player caster);
    }

    private static final Taunter VANILLA_TARGET = (mob, caster) -> {
        if (mob.getTarget() != caster) mob.setTarget(caster);
        return true;
    };
    private Taunter taunter = VANILLA_TARGET;

    /** Replaces how taunts reach mobs (see {@link Taunter}). Null restores the vanilla-target fallback. */
    public void taunter(Taunter taunter) {
        this.taunter = taunter == null ? VANILLA_TARGET : taunter;
    }

    public long tick() {
        return tick;
    }

    // ------------------------------------------------------------------ scheduling

    private record Pending(UUID owner, long at, Runnable task) {
    }

    /** Runs {@code task} after {@code delayTicks} unless the owner unloads first. */
    public void later(UUID owner, int delayTicks, Runnable task) {
        pending.add(new Pending(owner, tick + Math.max(1, delayTicks), task));
    }

    void delay(SkillAction.Delay d, SkillContext ctx) {
        UUID owner = ctx.caster().getUniqueId();
        Location at = ctx.origin().clone();
        if (d.telegraph() != null && d.telegraphRadius() > 0) {
            exec.fx().warn(Sketch.sigil(ctx.skill().classId(), ctx.skill().id()), Sketch.color(Sketch.name(d.telegraph()), d.telegraph().color()),
                    at, d.telegraphRadius(), d.ticks());
        }
        later(owner, d.ticks(), () -> {
            if (!ctx.valid()) return;
            if (d.passOn() > 0 && ctx.primary() != null) sentence(d, ctx, 0);
            else exec.run(d.actions(), ctx);
        });
    }

    /** How often a delay with {@code pass_on} may look for another target, and how long it takes to get there. */
    private static final int PASSES = 3, PASS_TICKS = 10;

    private void sentence(SkillAction.Delay d, SkillContext ctx, int passed) {
        LivingEntity target = ctx.primary();
        Location at = TargetFinder.center(target);
        if (target.isValid() && !target.isDead() && exec.targets().isEnemy(ctx.caster(), target)) {
            exec.run(d.actions(), ctx.withOrigin(at));
            if (target.isValid() && !target.isDead() && exec.targets().isEnemy(ctx.caster(), target)) return;
        }
        if (passed >= PASSES || !ctx.valid() || !at.getWorld().equals(ctx.caster().getWorld())) return;
        LivingEntity next = exec.nearestEnemy(ctx, at, d.passOn(), Set.of(target.getUniqueId()));
        if (next == null) return;
        String color = d.telegraph() == null ? "holy" : Sketch.color(Sketch.name(d.telegraph()), d.telegraph().color());
        exec.fx().link(Sketch.link(color), at, TargetFinder.center(next));
        SkillContext on = ctx.withPrimary(next).withOrigin(TargetFinder.center(next));
        Fx.Book bell = Fx.Book.of("toll", color, 1.2).place(next.getHeight() + 1.4, 0, 0);
        exec.fx().play(bell.with(Fx.Look.of(color).stay(PASS_TICKS)), next.getLocation(), null, null);
        later(ctx.caster().getUniqueId(), PASS_TICKS, () -> {
            if (on.valid()) sentence(d, on, passed + 1);
        });
    }

    /** Ticks between two answers of the same bell tower. */
    private static final int ANSWER_EVERY = 10;

    /** The caster healed for {@code amount}: zones with {@code answer} repeat their share of it (their own heals excepted). */
    void answer(SkillContext heal, double amount) {
        for (ZoneRun z : List.copyOf(zones)) {
            if (z.done || z.spec.answer() == null || !z.ctx.caster().equals(heal.caster()) || z.ctx.skill().id().equals(heal.skill().id())) continue;
            if (tick - z.answered < ANSWER_EVERY) continue;
            z.answered = tick;
            exec.answered(z.ctx.withOrigin(z.center), z.spec.radius(), amount * z.spec.answer().at(z.ctx.rank()));
        }
    }

    // ------------------------------------------------------------------ animated displays

    private static final class ShowRun {
        final UUID owner;
        final ItemDisplay display;
        final long shrinkAt;
        final long removeAt;
        final float endScale;
        final double rise;
        final float spin;
        final float startScale;
        boolean shrinking;
        boolean animated;
        /** Grow phase in segments (see {@link #spinSegments}): segments sent so far, tick the phase began. */
        int segmentsSent;
        int segments;
        long growFrom;
        long growTicks;

        ShowRun(UUID owner, ItemDisplay display, long shrinkAt, long removeAt, float startScale, float endScale, double rise,
                float spin) {
            this.owner = owner;
            this.display = display;
            this.shrinkAt = shrinkAt;
            this.removeAt = removeAt;
            this.startScale = startScale;
            this.endScale = endScale;
            this.rise = rise;
            this.spin = spin;
        }

        /** Sends grow segment {@code k} (0-based): interpolates to the values at the end of that segment. */
        void sendSegment(int k) {
            float f = (k + 1) / (float) segments;
            long from = growFrom + growTicks * k / segments;
            long to = growFrom + growTicks * (k + 1) / segments;
            FxPlayer.animate(display, (int) Math.max(1, to - from), startScale + (endScale - startScale) * f, rise * f,
                    spin * f);
            segmentsSent = k + 1;
        }

        long nextSegmentAt() {
            return growFrom + growTicks * segmentsSent / segments;
        }
    }

    /**
     * Number of interpolation steps for a turn of {@code spin} degrees. The client interpolates a display rotation
     * along the shortest path, so a single step of 180 degrees or more turns the wrong way or not at all (720 and
     * 1080 are the identity); steps of at most 90 degrees keep the direction and the full number of turns.
     */
    static int spinSegments(float spin) {
        return Math.max(1, (int) Math.ceil(Math.abs(spin) / 90f));
    }

    /** Spawns the displays of a {@link SkillAction.Show}; they animate and are removed by {@link #tickAll()}. */
    void show(SkillAction.Show s, SkillContext ctx) {
        if (shows.size() >= MAX_SHOWS) return;
        Location base = FxPlayer.anchor(s.at(), ctx);
        if (base.getWorld() == null) return;
        Vector facing = Geometry.flatten(ctx.direction());
        // side: to the caster's right (negative: left), so a big prop at the caster clears the first-person view
        if (s.side() != 0) base = base.clone().add(-facing.getZ() * s.side(), 0, facing.getX() * s.side());
        for (int i = 0; i < s.count() && shows.size() < MAX_SHOWS; i++) {
            Location at = base.clone();
            if (s.count() > 1 && s.radius() > 0) {
                double a = Math.PI * 2 * i / s.count();
                at.add(Math.cos(a) * s.radius(), 0, Math.sin(a) * s.radius());
            }
            if (facing.lengthSquared() > 1e-6) at.setDirection(facing);
            ItemDisplay d = exec.fx().display(s.display(), at);
            if (d == null) continue;
            d.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            long shrink = tick + Math.max(2, s.ticks() - SHOW_FADE_TICKS);
            shows.add(new ShowRun(ctx.caster().getUniqueId(), d, shrink, tick + s.ticks(), s.display().scale(), s.endScale(),
                    s.rise(), s.spin()));
        }
    }

    private static final int SHOW_FADE_TICKS = 5;

    private void tickShows() {
        for (Iterator<ShowRun> it = shows.iterator(); it.hasNext(); ) {
            ShowRun r = it.next();
            if (!r.display.isValid() || tick >= r.removeAt) {
                if (r.display.isValid()) r.display.remove();
                it.remove();
                continue;
            }
            if (!r.animated) {
                // one tick after spawning, so the client interpolates from the spawn transformation
                r.animated = true;
                r.growFrom = tick;
                r.growTicks = Math.max(1, r.shrinkAt - tick);
                r.segments = (int) Math.min(spinSegments(r.spin), r.growTicks);
                r.sendSegment(0);
            } else if (!r.shrinking && r.segmentsSent < r.segments && tick < r.shrinkAt && tick >= r.nextSegmentAt()) {
                r.sendSegment(r.segmentsSent);
            } else if (!r.shrinking && tick >= r.shrinkAt) {
                r.shrinking = true;
                FxPlayer.animate(r.display, SHOW_FADE_TICKS, 0.01f, r.rise, r.spin);
            }
        }
    }

    // ------------------------------------------------------------------ taunts

    private record Taunt(UUID caster, long until) {
    }

    void taunt(Mob mob, Player caster, int ticks) {
        taunts.put(mob.getUniqueId(), new Taunt(caster.getUniqueId(), tick + ticks));
        taunter.taunt(mob, caster);
    }

    // ------------------------------------------------------------------ projectiles

    private static final class ProjectileRun {
        final SkillContext ctx;
        final Delivery.Projectile spec;
        final Location pos;
        final Vector vel;
        final Set<UUID> hit = new HashSet<>();
        final ItemDisplay display;
        /** Drawn body and tail, beside or instead of the model. */
        ItemDisplay drawn;
        Fx.Book flight;
        final List<SkillAction> actions;
        double travelled;
        int hits;
        long age;
        boolean done;
        /** Flying back to the caster (returning projectiles). */
        boolean returning;
        long returnAge;

        ProjectileRun(SkillContext ctx, Delivery.Projectile spec, Location pos, Vector vel, ItemDisplay display,
                      List<SkillAction> actions) {
            this.ctx = ctx;
            this.actions = actions;
            this.spec = spec;
            this.pos = pos;
            this.vel = vel;
            this.display = display;
        }

        void removeDisplays() {
            if (display != null && display.isValid()) display.remove();
            if (drawn != null && drawn.isValid()) drawn.remove();
        }
    }

    public int projectileCount(UUID owner) {
        int n = 0;
        for (ProjectileRun p : projectiles) if (p.ctx.caster().getUniqueId().equals(owner)) n++;
        return n;
    }

    /**
     * Fires the projectile volleys of a skill. {@code ctx.direction()} is the aim; actions run with the
     * hit entity as primary.
     */
    public void fire(Delivery.Projectile spec, SkillContext ctx, List<SkillAction> actions) {
        volley(spec, ctx, actions, 0);
        for (int v = 1; v < spec.volleys(); v++) {
            int k = v;
            later(ctx.caster().getUniqueId(), v * spec.volleyInterval(), () -> volley(spec, ctx, actions, k));
        }
    }

    private void volley(Delivery.Projectile spec, SkillContext cast, List<SkillAction> actions, int index) {
            if (!cast.valid()) return;
            SkillContext ctx = spec.ramp() > 0 ? cast.withPower(cast.power() * (1 + spec.ramp() * index)) : cast;
            Player p = ctx.caster();
            Location eye = p.getEyeLocation();
            // free-aimed volleys follow the crosshair; locked shots keep the cast-time direction
            Vector aim;
            if (ctx.primary() != null && ctx.primary().isValid() && ctx.primary().getWorld().equals(p.getWorld())) {
                aim = TargetFinder.center(ctx.primary()).toVector().subtract(eye.toVector()).normalize();
            } else if (ctx.skill().aim() == gg.resona.clazz.skill.SkillDef.Aim.DIRECTION || volleyFollowsEye(ctx)) {
                aim = eye.getDirection();
            } else {
                aim = ctx.direction().clone();
            }
            int n = spec.count();
            for (int i = 0; i < n; i++) {
                double offset = n == 1 ? 0 : -spec.spread() / 2 + spec.spread() * i / (n - 1);
                Vector dir = Geometry.rotateY(aim, offset).normalize();
                spawn(spec, ctx.withDirection(dir), eye.clone().add(dir.clone().multiply(0.6)).subtract(0, 0.15, 0), dir, actions, 1 + spec.ramp() * index * 0.6);
            }
    }

    private static boolean volleyFollowsEye(SkillContext ctx) {
        return ctx.direction() == null || ctx.direction().lengthSquared() < 1e-6;
    }

    private void spawn(Delivery.Projectile spec, SkillContext ctx, Location start, Vector dir, List<SkillAction> actions, double size) {
        if (projectiles.size() >= MAX_PROJECTILES) return;
        if (projectileCount(ctx.caster().getUniqueId()) >= MAX_PROJECTILES_PER_CASTER) return;
        // full size at the eye it would cover the caster's screen
        ItemDisplay d = spec.display() == null ? null
                : exec.fx().display(spec.display(), start, spec.display().spin() ? spec.display().scale() : 0.02f);
        ProjectileRun run = new ProjectileRun(ctx.withOrigin(start), spec, start.clone(), dir.clone().multiply(spec.speed()), d, actions);
        if (spec.flight() != null || spec.display() == null || !spec.display().spin()) { // a spinning model (a thrown fan) is its own picture
            Fx.Book air = Sketch.flight(spec.trail(), "seeker".equals(ctx.skill().classId()), spec.hitRadius());
            run.flight = (spec.flight() == null ? air : air.named(spec.flight(), air.roll())).sized(size);
            run.drawn = exec.fx().flight(run.flight, start, dir);
        }
        projectiles.add(run);
    }

    /** Ticks in flight before the orb grows to size. */
    private static final int GROW_AT = 3;

    /** Safety limit on the way back (ticks); the projectile is dropped if it cannot reach the caster. */
    private static final int MAX_RETURN_TICKS = 80;

    /**
     * End of the outbound flight (wall or max distance): detonation actions, then either the turn back
     * toward the caster (returning projectiles) or removal.
     */
    private void endpoint(ProjectileRun p, Location at) {
        if (p.spec.detonate()) exec.run(p.actions, p.ctx.withOrigin(at).withPrimary(null));
        if (!p.spec.detonateActions().isEmpty()) exec.run(p.spec.detonateActions(), p.ctx.withOrigin(at).withPrimary(null));
        if (p.spec.returns() && !p.returning) {
            p.returning = true;
            p.pos.setX(at.getX());
            p.pos.setY(at.getY());
            p.pos.setZ(at.getZ());
            p.hit.clear();
            p.hits = 0;
            p.travelled = 0;
            return;
        }
        p.done = true;
    }

    /** Velocity of a returning projectile: straight at the caster's chest at the outbound speed. */
    static Vector homing(Vector pos, Vector target, double speed) {
        Vector d = target.clone().subtract(pos);
        double len = d.length();
        if (len < 1e-6) return new Vector();
        return d.multiply(Math.min(speed, len) / len);
    }

    private void tickProjectile(ProjectileRun p) {
        p.age++;
        World w = p.pos.getWorld();
        if (!p.ctx.valid() || w == null) {
            p.done = true;
            return;
        }
        if (p.returning) {
            Vector chest = p.ctx.caster().getLocation().toVector().add(new Vector(0, 1.1, 0));
            if (++p.returnAge > MAX_RETURN_TICKS || chest.distanceSquared(p.pos.toVector()) <= 1.0) {
                p.done = true;
                return;
            }
            Vector v = homing(p.pos.toVector(), chest, p.spec.speed());
            p.vel.setX(v.getX());
            p.vel.setY(v.getY());
            p.vel.setZ(v.getZ());
        } else {
            p.vel.setY(p.vel.getY() - p.spec.gravity());
        }
        double speed = p.vel.length();
        int steps = Math.max(1, (int) Math.ceil(speed / SUBSTEP));
        Vector step = p.vel.clone().multiply(1.0 / steps);
        double stepLen = step.length();
        Player caster = p.ctx.caster();
        List<SkillAction> actions = p.actions;
        for (int i = 0; i < steps && !p.done; i++) {
            if (!w.isChunkLoaded(p.pos.getBlockX() >> 4, p.pos.getBlockZ() >> 4)) {
                p.done = true;
                return;
            }
            // entity hits along this sub-step
            Location mid = p.pos.clone().add(step.clone().multiply(0.5));
            double r = stepLen / 2 + p.spec.hitRadius() + 1.5;
            List<LivingEntity> candidates = new ArrayList<>(w.getNearbyLivingEntities(mid, r, r, r));
            candidates.sort((a, b) -> Double.compare(a.getLocation().distanceSquared(p.pos), b.getLocation().distanceSquared(p.pos)));
            for (LivingEntity e : candidates) {
                if (p.hit.contains(e.getUniqueId()) || !exec.targets().isEnemy(caster, e)) continue;
                BoundingBox box = e.getBoundingBox().clone().expand(p.spec.hitRadius());
                if (box.rayTrace(p.pos.toVector(), step, stepLen) == null && !box.contains(p.pos.toVector())) continue;
                p.hit.add(e.getUniqueId());
                p.hits++;
                Location at = TargetFinder.center(e);
                exec.run(actions, p.ctx.withOrigin(at).withPrimary(e).withDirection(step.clone().normalize()));
                if (p.spec.pierce() >= 0 && p.hits > p.spec.pierce()) {
                    if (p.spec.returns() && !p.returning) endpoint(p, p.pos.clone());
                    else p.done = true;
                    break;
                }
            }
            if (p.done) break;
            RayTraceResult block = w.rayTraceBlocks(p.pos, step.clone().normalize(), stepLen, FluidCollisionMode.NEVER, true);
            if (block != null) {
                Location at = block.getHitPosition().toLocation(w).subtract(step.clone().normalize().multiply(0.15));
                exec.fx().trail(p.spec.trail(), at);
                if (p.returning) {
                    p.done = true;
                } else {
                    endpoint(p, at);
                }
                break;
            }
            p.pos.add(step);
            p.travelled += stepLen;
            if (p.spec.trail() != null && (i % 2 == 0 || steps == 1)) exec.fx().trail(p.spec.trail(), p.pos);
            if (!p.returning && p.travelled >= p.spec.maxDistance()) {
                endpoint(p, p.pos.clone());
                break;
            }
        }
        if (!p.done && p.drawn != null) exec.fx().fly(p.drawn, p.flight, p.pos, p.vel, p.age);
        if (!p.done && p.display != null && p.age == GROW_AT && !p.spec.display().spin()) FxPlayer.scale(p.display, p.spec.display().scale(), 2);
        if (!p.done && p.display != null) FxPlayer.moveDisplay(p.display, p.pos, p.spec.display(), p.age, p.vel);
    }

    // ------------------------------------------------------------------ zones

    private static final class ZoneRun {
        final SkillAction.Zone spec;
        final SkillContext ctx;
        final Location center;
        final LivingEntity follow;
        final long start;
        final long end;
        final long armed;
        final ItemDisplay display;
        final Set<UUID> inside = new HashSet<>();
        /** The drawn circle under the area. */
        ItemDisplay sigil;
        long nextPulse;
        long answered = -100;
        int triggers;
        boolean done;

        ZoneRun(SkillAction.Zone spec, SkillContext ctx, Location center, LivingEntity follow, long start, long end, long armed,
                ItemDisplay display, long firstPulse) {
            this.spec = spec;
            this.start = start;
            this.ctx = ctx;
            this.center = center;
            this.follow = follow;
            this.end = end;
            this.armed = armed;
            this.display = display;
            this.nextPulse = firstPulse;
        }
    }

    void zone(SkillAction.Zone z, SkillContext ctx) {
        Location center = switch (z.at()) {
            case CASTER -> ctx.caster().getLocation();
            case PRIMARY -> ctx.primary() != null && ctx.primary().isValid() ? ctx.primary().getLocation() : ctx.origin().clone();
            case ORIGIN -> ctx.origin().clone();
        };
        LivingEntity follow = null;
        if (z.follow()) follow = z.at() == Selector.Anchor.PRIMARY && ctx.primary() != null ? ctx.primary() : ctx.caster();
        UUID owner = ctx.caster().getUniqueId();
        // per-skill limit (oldest first) and a global per-caster cap
        List<ZoneRun> mine = new ArrayList<>();
        int all = 0;
        for (ZoneRun r : zones) {
            if (r.done || !r.ctx.caster().getUniqueId().equals(owner)) continue;
            all++;
            if (r.spec == z) mine.add(r);
        }
        if (z.limit() > 0) {
            for (int i = 0; i <= mine.size() - z.limit(); i++) end(mine.get(i));
        }
        if (all >= MAX_ZONES_PER_CASTER) {
            for (ZoneRun r : zones) {
                if (!r.done && r.ctx.caster().getUniqueId().equals(owner)) {
                    end(r);
                    break;
                }
            }
        }
        long duration = Math.round(z.duration().at(ctx.rank()) * 20);
        ItemDisplay d = z.display() == null ? null : exec.fx().display(z.display(), center);
        long first = z.trigger() == SkillAction.Zone.Trigger.PULSE ? tick : tick + z.armTicks();
        ZoneRun run = new ZoneRun(z, ctx.withOrigin(center), center, follow, tick, tick + duration, tick + z.armTicks(), d, first);
        if (z.ring() != null) {
            run.sigil = exec.fx().sigil(Sketch.sigil(ctx.skill().classId(), ctx.skill().id()), Sketch.color(Sketch.name(z.ring()), z.ring().color()),
                    center, z.radius(), (int) duration);
        }
        zones.add(run);
    }

    private void end(ZoneRun r) {
        r.done = true;
        if (r.display != null && r.display.isValid()) r.display.remove();
        if (r.sigil != null && r.sigil.isValid()) r.sigil.remove();
    }

    private void tickZone(ZoneRun z) {
        if (z.done) return;
        if (tick >= z.end || !z.ctx.valid()) {
            end(z);
            return;
        }
        if (z.follow != null) {
            if (!z.follow.isValid() || z.follow.isDead()) {
                end(z);
                return;
            }
            Location l = z.follow.getLocation();
            if (!l.getWorld().equals(z.center.getWorld())) {
                end(z);
                return;
            }
            z.center.setX(l.getX());
            z.center.setY(l.getY());
            z.center.setZ(l.getZ());
            if (z.sigil != null && z.sigil.isValid()) {
                Location to = z.center.clone().add(0, 0.07, 0);
                to.setYaw(z.sigil.getYaw());
                to.setPitch(0);
                if (to.distanceSquared(z.sigil.getLocation()) > 1e-4) z.sigil.teleport(to);
            }
        }
        long age = tick - z.start;
        if (z.display != null && (z.follow != null || z.spec.display().spin())) {
            FxPlayer.moveDisplay(z.display, z.center, z.spec.display(), age, null);
        }
        SkillContext here = z.ctx.withOrigin(z.center);
        if (z.spec.trigger() == SkillAction.Zone.Trigger.PULSE) {
            if (tick >= z.nextPulse) {
                z.nextPulse = tick + z.spec.interval();
                exec.run(z.spec.actions(), here);
            }
            return;
        }
        // ENTER: fire when an enemy steps in (re-arms once it leaves)
        if (tick < z.armed || tick % 2 != 0) return;
        double r = z.spec.radius();
        Set<UUID> now = new HashSet<>();
        for (LivingEntity e : z.center.getWorld().getNearbyLivingEntities(z.center, r + 1, 2.5, r + 1)) {
            if (!exec.targets().isEnemy(z.ctx.caster(), e)) continue;
            BoundingBox box = e.getBoundingBox();
            Vector p = new Vector(box.getCenterX(), Math.clamp(z.center.getY(), box.getMinY(), box.getMaxY()), box.getCenterZ());
            if (!Geometry.inCircle(z.center.toVector(), p, r, 1.5, 0)) continue;
            now.add(e.getUniqueId());
            if (z.inside.contains(e.getUniqueId())) continue;
            z.triggers++;
            exec.run(z.spec.actions(), here.withPrimary(e));
            if (z.spec.maxTriggers() > 0 && z.triggers >= z.spec.maxTriggers()) {
                end(z);
                return;
            }
        }
        z.inside.clear();
        z.inside.addAll(now);
    }

    // ------------------------------------------------------------------ tick & cleanup

    public void tickAll() {
        tick++;
        if (exec != null) exec.fx().tickFx(); // scheduled effect frames (slash sweeps, expanding waves)
        if (!pending.isEmpty()) {
            List<Pending> due = new ArrayList<>();
            for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                if (p.at <= tick) {
                    due.add(p);
                    it.remove();
                }
            }
            for (Pending p : due) {
                try {
                    p.task.run();
                } catch (RuntimeException ex) {
                    failed("delayed skill action", ex);
                }
            }
        }
        if (!projectiles.isEmpty()) {
            // index loop: actions may fire new projectiles (appended, ticked next tick)
            int n = projectiles.size();
            for (int i = 0; i < n; i++) {
                ProjectileRun p = projectiles.get(i);
                if (p.done) continue;
                try {
                    tickProjectile(p);
                } catch (RuntimeException ex) {
                    // drop the broken projectile instead of failing (and logging) on every tick
                    p.done = true;
                    failed("projectile of " + p.ctx.skill().id(), ex);
                }
            }
            for (Iterator<ProjectileRun> it = projectiles.iterator(); it.hasNext(); ) {
                ProjectileRun p = it.next();
                if (p.done) {
                    p.removeDisplays();
                    it.remove();
                }
            }
        }
        if (!zones.isEmpty()) {
            int n = zones.size();
            for (int i = 0; i < n; i++) {
                ZoneRun z = zones.get(i);
                try {
                    tickZone(z);
                } catch (RuntimeException ex) {
                    end(z);
                    failed("zone of " + z.ctx.skill().id(), ex);
                }
            }
            zones.removeIf(z -> z.done);
        }
        if (!shows.isEmpty()) tickShows();
        if (!taunts.isEmpty() && tick % 10 == 0) tickTaunts();
    }

    private void tickTaunts() {
        for (Iterator<Map.Entry<UUID, Taunt>> it = taunts.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Taunt> e = it.next();
            if (tick >= e.getValue().until) {
                it.remove();
                continue;
            }
            if (!(org.bukkit.Bukkit.getEntity(e.getKey()) instanceof Mob mob) || !mob.isValid()) {
                it.remove();
                continue;
            }
            Player caster = org.bukkit.Bukkit.getPlayer(e.getValue().caster);
            if (caster == null || caster.isDead() || !caster.getWorld().equals(mob.getWorld())) {
                it.remove();
                continue;
            }
            taunter.taunt(mob, caster);
        }
    }

    /** Drops everything a caster left running (unload, death in instance, disable). */
    public void removeOwner(UUID owner) {
        pending.removeIf(p -> p.owner.equals(owner));
        for (ProjectileRun p : projectiles) {
            if (p.ctx.caster().getUniqueId().equals(owner)) p.done = true;
        }
        for (ZoneRun z : zones) {
            if (z.ctx.caster().getUniqueId().equals(owner)) end(z);
        }
        taunts.values().removeIf(t -> t.caster.equals(owner));
        shows.removeIf(r -> {
            if (!r.owner.equals(owner)) return false;
            if (r.display.isValid()) r.display.remove();
            return true;
        });
    }

    public void clear() {
        pending.clear();
        for (ProjectileRun p : projectiles) p.removeDisplays();
        projectiles.clear();
        for (ZoneRun z : zones) end(z);
        zones.clear();
        taunts.clear();
        for (ShowRun r : shows) if (r.display.isValid()) r.display.remove();
        shows.clear();
    }

    private static void failed(String what, RuntimeException ex) {
        org.bukkit.Bukkit.getLogger().log(java.util.logging.Level.SEVERE, "[Resona] Skill runtime: " + what + " failed", ex);
    }

    public int activeProjectiles() {
        return projectiles.size();
    }

    public int activeZones() {
        return zones.size();
    }

    /** Draws a particle spec at a location (deliveries). */
    void draw(Fx.Particle spec, Location at, Vector facing) {
        exec.fx().draw(spec, at, facing);
    }
}
