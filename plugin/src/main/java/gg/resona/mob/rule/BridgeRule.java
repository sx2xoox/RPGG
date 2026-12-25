package gg.resona.mob.rule;

import gg.resona.combat.Element;
import gg.resona.mob.ability.AbilityRunner;
import gg.resona.mob.ability.Hazards;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Spare Leg hangs between the cliffs and passes for a bridge. Its body follows its head, link by link; it lays itself
 * round its prey and draws in, and the ring closes only at the end. A link that takes enough blows gives way and leaves a
 * gap. The links are one beast: what they lose, it loses, and none of them lives on its own.
 */
final class BridgeRule extends Rule {

    static final int LINKS = 7;
    /** Blocks of trail from one link to the next, and how far the chains between them stretch in a ring. */
    static final double GAP = 1.95, TAUT = 2.7;
    static final double BREAK = 0.035;
    private static final int LIMP = 9 * 20, SHRINK = 8 * 20;

    private final List<ActiveMob> links = new ArrayList<>();
    private final List<Location> trail = new ArrayList<>();
    private final double[] hurt = new double[LINKS + 1];
    private final long[] limp = new long[LINKS + 1];
    private final Map<UUID, Long> brushed = new HashMap<>();
    private Location middle;
    private double angle;
    private long ringSince, upUntil;
    private Strike crush, brush, stab;
    private int stabs;
    private double radius, tight;

    BridgeRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        lay();
    }

    @Override
    public void end() {
        for (ActiveMob b : links) engine.despawn(b);
        links.clear();
        trail.clear();
        brushed.clear();
        middle = null;
        upUntil = 0;
        engine.bodies.hide(m, false);
    }

    @Override
    public void phase(int index) {
        middle = null;
        upUntil = 0;
        engine.bodies.hide(m, false);
        lay();
    }

    @Override
    public boolean drives() {
        return middle != null || upUntil > 0;
    }

    /** All links behind the head, whole again; from the second phase the fourth has lost its planks. */
    private void lay() {
        for (ActiveMob b : links) engine.despawn(b);
        links.clear();
        trail.clear();
        Arrays.fill(hurt, 0);
        Arrays.fill(limp, 0);
        Vector back = facing(m.target).multiply(-1);
        Location a = at();
        for (double d = GAP * (LINKS + 1); d >= 0; d -= 0.5) trail.add(step(a, back, d));
        for (int i = 0; i <= LINKS; i++) {
            Location l = step(a, back, GAP * (i + 1));
            ActiveMob b = engine.spawnMinion(m, i == LINKS ? "spareleg_tail" : i == 3 && phase() > 0 ? "spareleg_bare" : "spareleg_seg", l, "links");
            if (b == null) continue;
            b.entity.setAI(false);
            b.entity.setGravity(false);
            b.entity.setSilent(true);
            b.entity.setCollidable(false);
            b.nextAttackTick = Long.MAX_VALUE / 4;
            links.add(b);
        }
    }

    // ------------------------------------------------------------------ the body

    /** The point {@code back} blocks behind the end of a trail (its last entry is the head). */
    static Location behind(List<Location> trail, double back) {
        for (int i = trail.size() - 1; i > 0; i--) {
            Location a = trail.get(i), b = trail.get(i - 1);
            double d = a.distance(b);
            if (d >= back && d > 1e-6) {
                Location l = a.clone().add(b.toVector().subtract(a.toVector()).multiply(back / d));
                l.setDirection(a.toVector().subtract(b.toVector()));
                l.setPitch(0);
                return l;
            }
            back -= d;
        }
        return trail.getFirst().clone();
    }

    @Override
    public void tick() {
        if (upUntil > 0) {
            still();
            return;
        }
        if (middle != null) circle();
        Location here = at();
        if (trail.isEmpty() || trail.getLast().distance(here) > 0.35) trail.add(here);
        while (trail.size() > 160) trail.removeFirst();
        double gap = middle != null ? TAUT : GAP;
        for (int i = 0; i < links.size(); i++) {
            ActiveMob b = links.get(i);
            if (!b.isAlive() || b.removed) continue;
            Location l = behind(trail, gap * (i + 1) * size());
            Location was = b.entity.getLocation();
            if (was.distanceSquared(l) > 0.01) engine.teleport(b, l);
            if (limp[i] > 0) {
                if (now >= limp[i]) mend(i);
                else if (now % 20 == 0) engine.bodies.pose(b, "limp", 24);
            }
            if (middle != null && limp[i] == 0 && now % 4 == 0) brush(b);
        }
    }

    /** Its flank pushes back whoever tries to step over it. */
    private void brush(ActiveMob b) {
        Location l = b.entity.getLocation();
        for (Player p : players(l, 1.5)) {
            if (Math.abs(p.getY() - l.getY()) > 2 || now < brushed.getOrDefault(p.getUniqueId(), 0L)) continue;
            brushed.put(p.getUniqueId(), now + 16);
            if (brush != null) brush.apply(engine.rt, p, l);
            p.setVelocity(AbilityRunner.horizontal(middle.toVector().subtract(p.getLocation().toVector())).multiply(0.45).setY(0.2));
        }
    }

    private void mend(int i) {
        limp[i] = 0;
        hurt[i] = 0;
        ActiveMob b = links.get(i);
        engine.bodies.pose(b, "limp", 0);
        engine.bodies.wear(b, null);
        sound(b.entity.getLocation(), "minecraft:block.chain.place", 1.2, 0.6);
    }

    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        body.setHealth(body.maxHealth());
        share(player, amount);
        int i = links.indexOf(body);
        if (i < 0 || limp[i] > 0) return;
        hurt[i] += amount;
        if (hurt[i] < m.maxHealth() * BREAK) return;
        limp[i] = now + LIMP;
        engine.rt.mobs.find("spareleg_torn").ifPresent(d -> engine.bodies.wear(body, d.body()));
        engine.bodies.pose(body, "limp", 24);
        Location l = body.entity.getLocation();
        dust(l, Material.DARK_OAK_PLANKS, 40, 0.9);
        sound(l, "minecraft:entity.zombie.break_wooden_door", 1.0, 0.7);
        say("mob.rule.bridge_link");
    }

    // ------------------------------------------------------------------ the ring

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives() || target == null) return 0;
        Strike s = strike(a);
        return switch (script) {
            case "circle" -> {
                crush = s;
                encircle(target.getLocation(), 7.5, 0);
                yield 0;
            }
            case "drop" -> drop(a, s, target);
            case "legs" -> legs(a, s);
            default -> jaws(a, s, target);
        };
    }

    private void encircle(Location round, double from, int stabbing) {
        middle = floor(round);
        radius = from;
        tight = closed();
        ringSince = now;
        stabs = stabbing;
        brush = crush.scaled(0.2);
        Vector v = AbilityRunner.horizontal(at().toVector().subtract(middle.toVector()));
        angle = Math.atan2(v.getZ(), v.getX());
        say("mob.rule.bridge_ring");
        sound(at(), "minecraft:block.chain.break", 1.8, 0.5);
    }

    /** The ring its whole body just closes. */
    double closed() {
        return TAUT * (LINKS + 2) * size() / (2 * Math.PI);
    }

    /** Round and round; the head stays ahead of its own tail, and the ring narrows until there is no gap left. */
    private void circle() {
        double k = Math.min(1, (now - ringSince) / (double) SHRINK);
        double r = radius + (tight - radius) * k;
        angle += 0.42 / Math.max(2, r);
        Location want = middle.clone().add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
        Location g = engine.safeSpot(middle, want.getX(), want.getZ());
        if (g != null) want.setY(g.getY());
        Vector v = want.toVector().subtract(at().toVector());
        if (v.length() > 1.1) v.normalize().multiply(1.1);
        m.entity.getPathfinder().stopPathfinding();
        m.entity.setFallDistance(0);
        m.entity.setVelocity(v);
        long t = now - ringSince;
        if (stabs > 0 && stab != null && t % 48 == 30) {
            stabs--;
            List<Player> in = players(middle, r);
            Location c = floor(in.isEmpty() ? middle : in.get(rng.nextInt(in.size())).getLocation());
            engine.bodies.pose(m, "stab", 34);
            disc(stab, c, 2.3, 0, 0, 30, hit -> {
                dust(c, Material.DEEPSLATE, 40, 1);
                sound(c, "minecraft:entity.ravager.attack", 1.4, 0.6);
            });
        }
        if (t == SHRINK) {
            Location c = middle;
            disc(crush, c, tight + 0.6, 0, 0, 34, hit -> {
                sound(c, "minecraft:entity.iron_golem.damage", 2, 0.4);
                dust(c, Material.DARK_OAK_PLANKS, 80, tight * 0.6);
            });
        }
        if (t > SHRINK + 40) middle = null;
    }

    /** The front of it stands up and comes down along a line. */
    private int jaws(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int warn = 26;
        engine.bodies.pose(m, "up_wind", warn - 4);
        for (int i = 0; i < Math.min(2, links.size()); i++) if (limp[i] == 0) engine.bodies.pose(links.get(i), "lean", warn);
        later(warn - 4, () -> engine.bodies.attack(m, 4, 10));
        lane(s, c, f, a.length(), a.width(), 0, warn, hit -> sound(step(c, f, 4), "minecraft:entity.phantom.bite", 1.6, 0.4));
        return warn + 12;
    }

    /** Every link stamps to both sides, one after the other from the head back. */
    private int legs(AbilityDef a, Strike s) {
        int warn = 32;
        for (int i = 0; i < links.size(); i++) {
            if (limp[i] > 0) continue;
            ActiveMob b = links.get(i);
            Location l = b.entity.getLocation();
            Vector side = turn(AbilityRunner.horizontal(l.getDirection()), 90);
            later(i * 3, () -> engine.bodies.attack(b, warn, 8));
            Location from = step(l, side, -a.length());
            lane(s, from, side, a.length() * 2, a.width(), i * 3, warn, hit -> sound(l, "minecraft:entity.spider.step", 1.6, 0.5));
        }
        return warn + 26;
    }

    /** Up to the ceiling it goes, all of it, and comes down as a ring. */
    private int drop(AbilityDef a, Strike s, Player target) {
        crush = strike(ability("circle") == null ? a : ability("circle"));
        stab = s.scaled(0.8);
        Location mid = at();
        engine.bodies.hide(m, true);
        for (ActiveMob b : links) engine.bodies.hide(b, true);
        sound(mid, "minecraft:block.chain.break", 2, 0.5);
        Telegraphs.puff(Particle.ASH, mid.clone().add(0, 2, 0), 60, 2, 0.1);
        upUntil = now + 90;
        later(40, () -> {
            Location c = floor(engine.validTarget(target) ? target.getLocation() : mid);
            for (int t = 0; t < 40; t += 5) {
                later(t, () -> {
                    for (int i = 0; i < 12; i++) {
                        Location l = step(c, turn(new Vector(0, 0, 1), 30 * i), 6.2).add(0, 5, 0);
                        l.getWorld().spawnParticle(Particle.FALLING_OBSIDIAN_TEAR, l, 1, 0.3, 0.2, 0.3, 0);
                    }
                });
            }
            disc(s, c, a.radius(), 4.4, 0, 44, hit -> {
                sound(c, "minecraft:entity.iron_golem.damage", 2, 0.4);
                dust(c, Material.DEEPSLATE, 120, 5);
                Location head = floor(step(c, new Vector(1, 0, 0), 6.2));
                engine.teleport(m, head);
                trail.clear();
                for (int i = 120; i >= 0; i--) {                          // it lies where it fell: round them already
                    double w = -i * 0.35 / 6.2;
                    trail.add(c.clone().add(Math.cos(w) * 6.2, head.getY() - c.getY(), Math.sin(w) * 6.2));
                }
                engine.bodies.hide(m, false);
                for (ActiveMob b : links) engine.bodies.hide(b, false);
                upUntil = 0;
                encircle(c, 6.2, a.count());
            });
        });
        return 0;
    }
}
