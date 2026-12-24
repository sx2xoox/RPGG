package gg.resona.mob.rule;

import gg.resona.mob.ability.AbilityRunner;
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
import java.util.List;

/**
 * The Millkeeper lies on its edge and rolls round the hall in a spiral. The ground it has gone over is rough for a while and
 * slows whoever crosses it. Straw bales lie about: run into one and it slides ahead; a bale in the furrow jams the stones.
 */
final class MillRule extends Rule {

    static final int BALES = 3, ROUGH = 11 * 20;
    static final double SPEED = 0.62, HALF = 1.9;

    private final List<Props.Prop> bales = new ArrayList<>(), rough = new ArrayList<>();
    private Props.Prop wheel;
    private final List<Location> way = new ArrayList<>();
    private int leg;
    private double turned;
    private long nextBale;

    MillRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        nextBale = now;
        say("mob.rule.mill_bales");
    }

    @Override
    public void end() {
        stand();
        for (Props.Prop p : bales) p.remove();
        for (Props.Prop p : rough) p.remove();
        bales.clear();
        rough.clear();
    }

    @Override
    public void phase(int index) {
        stand();
    }

    @Override
    public boolean drives() {
        return wheel != null || now < stuckUntil;
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return script.equals("roll") ? roll(s) : burst(a, s, target);
    }

    // ------------------------------------------------------------------ rolling

    private int roll(Strike s) {
        if (wheel != null) return 0;
        Location h = home(), c = at();
        double most = m.boss.spec.arenaRadius() * 0.62, r = Math.clamp(flat(h, c), 4, most);
        double start = Math.toDegrees(Math.atan2(c.getX() - h.getX(), -(c.getZ() - h.getZ())));
        boolean out = r < most / 2;
        int sign = rng.nextBoolean() ? 1 : -1, n = phase() > 0 ? 17 : 13;
        way.clear();
        way.add(c);
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n, d = out ? r + (most - r) * k : r + (3.5 - r) * k;
            Location p = floor(step(h, turn(new Vector(0, 0, -1), start + sign * 34.0 * i), d));
            Vector v = AbilityRunner.horizontal(p.toVector().subtract(way.getLast().toVector()));
            if (reach(way.getLast(), v, flat(way.getLast(), p)) < flat(way.getLast(), p) - 0.6) break;   // a pillar in the way
            way.add(p);
        }
        if (way.size() < 3) return 0;
        leg = 1;
        turned = 0;
        engine.bodies.cast(m, 20);
        engine.rt.mobs.find("rift_millstone_dust").ifPresent(d -> engine.bodies.wear(m, d.body()));
        wheel = prop("mob_body/prop_mill_wheel", c, 3, 3, 0);
        wheel.pose(yaw(dir(1)), 0, 0, 0);
        sound(c, "minecraft:block.grindstone.use", 2, 0.5);
        double t = 30;
        for (int i = 1; i < way.size(); i++) {
            Location a = way.get(i - 1), b = way.get(i);
            Vector d = AbilityRunner.horizontal(b.toVector().subtract(a.toVector()));
            double len = flat(a, b);
            int lands = (int) (t + len / SPEED * 0.55), warn = Math.min(30, lands);
            lane(s, a, d, len, HALF, lands - warn, warn, hit -> scar(step(a, d, len / 2), d));
            t += len / SPEED;
        }
        leaves = now + 30;
        return 0;
    }

    private long leaves, stuckUntil;

    private Vector dir(int i) {
        return AbilityRunner.horizontal(way.get(i).toVector().subtract(way.get(i - 1).toVector()));
    }

    private void scar(Location c, Vector d) {
        rough.removeIf(p -> !p.alive());
        while (rough.size() >= 18) rough.removeFirst().remove();
        Props.Prop p = prop("mob_body/prop_furrow", c, 3.4, 3.4, ROUGH);
        p.pose(yaw(d), 0, 0, 0);
        rough.add(p);
    }

    @Override
    public void tick() {
        bales();
        if (now % 10 == 0) {
            rough.removeIf(p -> !p.alive());
            for (Props.Prop p : rough) for (Player who : players(p.at(), 2.3)) engine.rt.combat.applyEffect(who, "chill", m, 20, 1, 0, null);
        }
        if (wheel == null) return;
        Location c = at();
        m.entity.getPathfinder().stopPathfinding();
        if (now < leaves) {
            m.entity.setVelocity(new Vector(0, Math.min(0, m.entity.getVelocity().getY()), 0));
            return;
        }
        Location goal = way.get(leg);
        Vector d = to(goal);
        for (Props.Prop b : bales) {
            if (flat(b.at(), c) > 2.4) continue;
            jam(b);
            return;
        }
        if (flat(c, goal) < 0.9) {
            if (++leg >= way.size()) {
                stand();
                return;
            }
            d = to(way.get(leg));
        }
        m.entity.setFallDistance(0);
        m.entity.setVelocity(new Vector(d.getX() * SPEED, Math.min(0.05, m.entity.getVelocity().getY()), d.getZ() * SPEED));
        turned += Math.toDegrees(SPEED / 1.5);
        if (now % 2 == 0) {
            wheel.move(c, 3);
            wheel.pose(yaw(d), -turned, 0, 3);
        }
        c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.3, 0), 6, 0.8, 0.2, 0.8, 0, Material.HAY_BLOCK.createBlockData());
        if (now % 8 == 0) sound(c, "minecraft:block.grindstone.use", 1.4, 0.5);
    }

    private void jam(Props.Prop b) {
        engine.blows.clear(m.uuid);
        bales.remove(b);
        b.remove();
        Location c = b.at().add(0, 1, 0);
        c.getWorld().spawnParticle(Particle.BLOCK, c, 120, 1, 0.8, 1, 0, Material.HAY_BLOCK.createBlockData());
        sound(c, "minecraft:block.anvil.land", 1.4, 0.5);
        sound(c, "minecraft:block.grass.break", 2, 0.5);
        say("mob.rule.mill_jammed");
        stand();
        m.entity.setVelocity(new Vector());
        engine.bodies.cast(m, 60);
        stuckUntil = now + 60;
    }

    private void stand() {
        if (wheel == null) return;
        wheel.remove();
        wheel = null;
        way.clear();
        if (m.isAlive()) engine.bodies.wear(m, null);
    }

    // ------------------------------------------------------------------ bales

    private void bales() {
        bales.removeIf(p -> !p.alive());
        if (now >= nextBale && bales.size() < BALES) {
            nextBale = now + (bales.size() < BALES - 1 ? 5 : 240);
            Location l = floor(step(home(), turn(new Vector(0, 0, 1), rng.nextInt(360)), 5 + rng.nextDouble() * (m.boss.spec.arenaRadius() * 0.5)));
            if (flat(l, at()) < 4) {
                nextBale = now + 5;
                return;
            }
            Props.Prop b = prop("mob_body/prop_bale", l.clone().add(0, 5, 0), 2, 2, 0);
            b.pose(rng.nextInt(360), 0, 0, 0);
            later(1, () -> b.move(l, 8));
            bales.add(b);
        }
        if (now % 2 != 0) return;
        for (Props.Prop b : bales) {
            if (now < b.state) continue;                               // still sliding
            for (Player p : players(b.at(), 1.5)) {
                Vector d = AbilityRunner.horizontal(b.at().toVector().subtract(p.getLocation().toVector()));
                double len = reach(b.at(), d, 5.5);
                if (len < 1) continue;
                Location to = floor(step(b.at(), d, len));
                b.move(to, 9);
                b.state = now + 10;
                Telegraphs.puff(Particle.CLOUD, b.at().add(0, 0.4, 0), 6, 0.5, 0.02);
                sound(to, "minecraft:block.grass.step", 1.6, 0.6);
                break;
            }
        }
    }

    // ------------------------------------------------------------------ the runner stone

    /** Up goes the runner stone with a fountain of grain; it comes down on someone, the grain all round. */
    private int burst(AbilityDef a, Strike s, Player target) {
        List<Player> all = fighters(target);
        if (all.isEmpty()) return 4;
        engine.bodies.cast(m, 50);
        Location c = floor(all.getFirst().getLocation());
        sound(at(), "minecraft:block.piston.extend", 1.8, 0.5);
        disc(s, c, a.radius(), 0, 6, 44, hit -> {
            c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.5, 0), 100, a.radius() / 2, 0.3, a.radius() / 2, 0, Material.STONE.createBlockData());
            sound(c, "minecraft:block.anvil.land", 1.6, 0.5);
        });
        Location up = at().add(0, 5.5, 0);
        later(6, () -> {
            Props.Prop w = prop("mob_body/prop_runner_stone", up, 3, 3, 60);
            later(1, () -> w.move(up.clone().add(c).multiply(0.5).add(0, 7, 0), 24));
            later(26, () -> w.move(c, 17));
        });
        for (int i = 0; i < 7; i++) {
            Location g = floor(step(c, turn(new Vector(0, 0, 1), 51 * i + rng.nextInt(20)), a.radius() + 2.4 + rng.nextDouble() * 3));
            disc(s.scaled(0.45), g, 1.8, 0, 16 + i * 4, 34, hit -> g.getWorld().spawnParticle(Particle.BLOCK, g.clone().add(0, 0.5, 0), 24, 0.7, 0.3, 0.7, 0, Material.HAY_BLOCK.createBlockData()));
        }
        return 54;
    }
}
