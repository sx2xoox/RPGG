package gg.resona.mob.rule;

import gg.resona.combat.Element;
import gg.resona.mob.ability.AbilityRunner;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.logic.Geometry;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;

/**
 * What makes one boss that boss: its own attacks ({@code type: signature} abilities name one by {@code script}) and the
 * state that ties them together. One instance per living boss, made by {@link RuleBook}. Rules never make a boss
 * untouchable: solving one weakens or cuts an attack (docs/concepts/BOSS_FIGHTS.md).
 */
public abstract class Rule {

    protected final MobEngine engine;
    protected final ActiveMob m;
    protected final RandomGenerator rng = ThreadLocalRandom.current();
    protected long now;

    protected Rule(MobEngine engine, ActiveMob m) {
        this.engine = engine;
        this.m = m;
    }

    /** The fight begins (first blood, or again after a reset). */
    public void begin() {
    }

    /** Every tick of the fight. */
    public void tick() {
    }

    /** A new phase begins; blows under way are already gone. */
    public void phase(int index) {
    }

    /** The fight is over (death, reset, removal); blows and props are cleared by the caller. */
    public void end() {
    }

    /** While true the rule moves the boss itself: it neither chases, strikes nor picks abilities. */
    public boolean drives() {
        return false;
    }

    /** A player used a skill in reach of the fight. */
    public void skill(Player p) {
    }

    /** A player hurt a body this boss sent out. */
    public void hurt(ActiveMob body, UUID player, double amount) {
    }

    /** What is left of a blow by this player, by where they stand (1 = all of it). Never 0: every boss can always be hurt. */
    public double taken(Player by) {
        return 1;
    }

    /** Whether blows along the ground miss this player (someone up on the boss's back). */
    public boolean spared(Player p) {
        return false;
    }

    /** A player has hurt the boss itself. */
    public void struck(Player by, double amount) {
    }

    /** Damage to a body away from the boss counts as damage to the boss; the last blow has to land on the boss itself. */
    protected void share(UUID player, double amount) {
        if (!m.isAlive() || m.isInvulnerable(now)) return;
        m.setHealth(Math.max(m.maxHealth() * 0.01, m.health() - amount));
        engine.rt.combat.tracker().record(m.uuid, player, amount, System.currentTimeMillis());
        engine.bosses.onDamaged(m, now);
    }

    /** Runs the named attack. Returns the ticks the boss stands still for it. */
    public abstract int cast(String script, AbilityDef a, Player target);

    public final void start(long tick) {
        now = tick;
        begin();
    }

    public final void run(long tick) {
        now = tick;
        tick();
    }

    // ------------------------------------------------------------------ helpers

    protected Location at() {
        return m.entity.getLocation();
    }

    /** Size next to the one it was made for: below 1 for a field boss inside a rift. Distances to body parts go by this. */
    protected double size() {
        var a = m.entity.getAttribute(org.bukkit.attribute.Attribute.SCALE);
        return a == null || m.def.carrierScale() <= 0 ? 1 : a.getBaseValue() / m.def.carrierScale();
    }

    protected Location home() {
        return m.home.clone();
    }

    protected int phase() {
        return m.boss == null ? 0 : m.boss.phase();
    }

    protected Strike strike(AbilityDef a) {
        return Strike.of(m, a, true);
    }

    protected List<Player> players(Location c, double radius) {
        List<Player> out = new ArrayList<>();
        for (Player p : c.getWorld().getNearbyPlayers(c, radius, 8)) if (engine.validTarget(p)) out.add(p);
        return out;
    }

    /** Everyone in the fight, the target first. */
    protected List<Player> fighters(Player target) {
        List<Player> out = players(home(), m.boss == null ? 28 : m.boss.spec.arenaRadius());
        if (target != null && engine.validTarget(target)) {
            out.remove(target);
            out.addFirst(target);
        }
        return out;
    }

    protected Vector to(Location to) {
        return AbilityRunner.horizontal(to.toVector().subtract(at().toVector()));
    }

    /** Where a point lies round the boss, in degrees from its face: 0 ahead, 90 to its right hand, 180 behind, -90 left. */
    protected double bearing(Location p) {
        Vector f = AbilityRunner.horizontal(at().getDirection()), v = to(p);
        return Math.toDegrees(Math.atan2(v.getZ() * f.getX() - v.getX() * f.getZ(), v.getX() * f.getX() + v.getZ() * f.getZ()));
    }

    protected Vector facing(Player target) {
        return target == null ? AbilityRunner.horizontal(at().getDirection()) : to(target.getLocation());
    }

    protected static Vector turn(Vector v, double degrees) {
        double[] r = Geometry.rotateXZ(v.getX(), v.getZ(), degrees);
        return new Vector(r[0], 0, r[1]);
    }

    protected static Location step(Location from, Vector dir, double d) {
        return from.clone().add(dir.clone().multiply(d));
    }

    protected static double flat(Location a, Location b) {
        return Math.sqrt(Geometry.distSqXZ(a.getX(), a.getZ(), b.getX(), b.getZ()));
    }

    /** Standing ground near a point, kept inside the arena. */
    protected Location floor(Location p) {
        Location h = home();
        double max = m.boss == null ? 28 : m.boss.spec.arenaRadius();
        if (m.leash > 0) max = Math.min(max, m.leash); // a rift room is smaller than the boss's own arena
        max -= 3;
        double d = flat(h, p);
        if (d > max) {
            p = h.clone().add((p.getX() - h.getX()) * max / d, p.getY() - h.getY(), (p.getZ() - h.getZ()) * max / d);
        }
        Location s = engine.safeSpot(p, p.getX(), p.getZ());
        return s == null ? AbilityRunner.ground(p) : new Location(p.getWorld(), p.getX(), s.getY(), p.getZ());
    }

    /** {@code n} spots evenly round the arena's middle. */
    protected List<Location> ring(int n, double radius, double startDeg) {
        List<Location> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(floor(step(home(), turn(new Vector(0, 0, -1), startDeg + 360.0 * i / n), radius)));
        return out;
    }

    protected void disc(Strike s, Location c, double r, int delay, int warn) {
        engine.blows.disc(m, s, c, r, 0, delay, warn, null);
    }

    protected void disc(Strike s, Location c, double r, double inner, int delay, int warn, Consumer<List<Player>> then) {
        engine.blows.disc(m, s, c, r, inner, delay, warn, then);
    }

    protected Blows.Blow lane(Strike s, Location from, Vector dir, double len, double half, int delay, int warn, Consumer<List<Player>> then) {
        return engine.blows.lane(m, s, from, dir, len, half, delay, warn, then);
    }

    /** The boss runs a marked strip: it leaves as the strip lands. Returns the ticks until it stands again, warning included. */
    protected int dash(Strike s, Location from, Vector d, double len, double half, int delay, int warn, double speed, Runnable arrive) {
        int ticks = (int) Math.max(3, len / (speed * 1.1));
        lane(s, from, d, len, half, delay, warn, null);
        for (int i = 0; i < ticks; i++) {
            later(delay + warn - 2 + i, () -> {
                m.entity.setFallDistance(0);
                m.entity.setVelocity(new Vector(d.getX() * speed, Math.min(0.05, m.entity.getVelocity().getY()), d.getZ() * speed));
            });
        }
        later(delay + warn - 2 + ticks, () -> {
            m.entity.setVelocity(new Vector());
            if (arrive != null) arrive.run();
        });
        return delay + warn - 2 + ticks;
    }

    /** Jumps to {@code to} in an arc {@code high} blocks tall, leaving after {@code delay} ticks and down {@code ticks} later. */
    protected void hop(Location to, double high, int delay, int ticks) {
        Location[] from = new Location[1];
        for (int i = 0; i < ticks; i++) {
            double k = (i + 1) / (double) ticks;
            later(delay + i, () -> {
                if (from[0] == null) from[0] = at();
                Vector v = from[0].toVector().multiply(1 - k).add(to.toVector().multiply(k));
                v.setY(from[0].getY() + (to.getY() - from[0].getY()) * k + high * 4 * k * (1 - k)).subtract(at().toVector());
                if (v.length() > 3.5) v.normalize().multiply(3.5);
                m.entity.setFallDistance(0);
                m.entity.setVelocity(v);
            });
        }
        later(delay + ticks, () -> {
            m.entity.setVelocity(new Vector());
            m.entity.setFallDistance(0);
        });
    }

    /** Stands still this tick. */
    protected void still() {
        m.entity.getPathfinder().stopPathfinding();
        m.entity.setVelocity(new Vector(0, Math.min(0, m.entity.getVelocity().getY()), 0));
    }

    /** Free run of the body along the ground: up to a wall, a brink or the edge of the arena. */
    protected double run(Location from, Vector dir, double max) {
        double len = reach(from, dir, max);
        return Math.max(1, Math.min(len, flat(from, floor(step(from, dir, len)))));
    }

    /** The attack of this name, from whichever phase has it, or null. */
    protected AbilityDef ability(String script) {
        for (var p : m.boss.spec.phases()) for (AbilityDef a : p.abilities()) if (script.equals(a.script())) return a;
        return null;
    }

    protected void dust(Location l, org.bukkit.Material of, int n, double r) {
        l.getWorld().spawnParticle(org.bukkit.Particle.BLOCK, l.clone().add(0, 0.3, 0), n, r, 0.3, r, 0, of.createBlockData());
    }

    /** The first of these on a strip, as the distance to it; {@code len} when none is in the way. */
    protected static double meets(List<Props.Prop> things, Location from, Vector d, double len, double half) {
        for (Props.Prop p : things) {
            if (!p.alive()) continue;
            Vector v = p.at().toVector().subtract(from.toVector());
            double along = v.getX() * d.getX() + v.getZ() * d.getZ();
            if (along > 1.5 && along < len && Math.abs(v.getX() * d.getZ() - v.getZ() * d.getX()) < half) len = along;
        }
        return len;
    }

    protected void say(String key) {
        for (Player p : engine.bosses.viewers(m)) gg.resona.core.text.Messages.send(p, key);
    }

    protected static double yaw(Vector d) {
        return Math.toDegrees(Math.atan2(d.getX(), -d.getZ()));
    }

    protected void later(int delay, Runnable r) {
        engine.blows.later(m, delay, r);
    }

    /** The body winds up and strikes after {@code warn} ticks. */
    protected void swing(int delay, int warn) {
        if (delay <= 0) engine.bodies.attack(m, warn, 8);
        else later(delay, () -> engine.bodies.attack(m, warn, 8));
    }

    protected Props.Prop prop(String model, Location at, double scale, double height, int life) {
        return engine.props.put(m, model, at, scale, height, life);
    }

    /** Free run ahead: up to a wall or a brink. */
    protected double reach(Location from, Vector dir, double max) {
        return AbilityRunner.reach(from, dir, max);
    }

    protected void sound(Location at, String key, double volume, double pitch) {
        at.getWorld().playSound(net.kyori.adventure.sound.Sound.sound(Key.key(key), net.kyori.adventure.sound.Sound.Source.HOSTILE,
                (float) volume, (float) pitch), at.getX(), at.getY(), at.getZ());
    }

    protected static Strike as(Strike s, Element e) {
        return new Strike(s.source(), s.type(), e, s.coefficient(), s.skill(), s.effect(), s.knockback(), s.aoe());
    }
}
