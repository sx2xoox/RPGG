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
import java.util.Comparator;
import java.util.List;

/**
 * The Glass Tailor measures first and cuts after. It runs its tape out to someone, and the cut goes all round it at exactly
 * that length: nearer or farther is safe. It cuts the floor out like a pattern, leaving the pieces between the lines. Later
 * the seams run from it to every reflection still standing.
 */
final class TailorRule extends Rule {

    static final double WIDTH = 1.5, PIECE = 5;

    private final List<ActiveMob> mirrors = new ArrayList<>();

    TailorRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        say("mob.rule.tailor_measure");
    }

    @Override
    public void end() {
        mirrors.clear();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "measure" -> measure(s, target);
            case "pattern" -> pattern(s, target);
            case "seam" -> seam(a, s, target);
            default -> mirrors(a);
        };
    }

    private int measure(Strike s, Player target) {
        Location c = floor(at());
        List<Player> all = fighters(target);
        if (all.isEmpty()) return 4;
        all.sort(Comparator.comparingDouble(p -> -flat(p.getLocation(), c)));
        int cuts = Math.min(3, 1 + phase());
        engine.bodies.cast(m, 34 + cuts * 26);
        double last = -9;
        for (int i = 0; i < cuts; i++) {
            Player who = all.get(i % all.size());
            double far = Math.clamp(flat(who.getLocation(), c), 3.2, 14);
            // The same person measured again: the next cut is where they would step to.
            if (Math.abs(far - last) < 2 * WIDTH) far = last > 7 ? last - 2.4 * WIDTH : last + 2.4 * WIDTH;
            last = far;
            double r = far;
            int wait = i * 26;
            tape(c, AbilityRunner.horizontal(who.getLocation().toVector().subtract(c.toVector())), r, wait);
            disc(s, c, r + WIDTH, r - WIDTH, wait + 8, 32, hit -> {
                for (int k = 0; k < 40; k++) {
                    Location l = step(c, turn(new Vector(0, 0, 1), 9 * k), r).add(0, 0.6, 0);
                    l.getWorld().spawnParticle(k % 4 == 0 ? Particle.SWEEP_ATTACK : Particle.CRIT, l, 1, 0, 0, 0, 0);
                }
                sound(c, "minecraft:entity.sheep.shear", 2, 0.5);
                sound(c, "minecraft:block.glass.break", 0.9, 1.4);
            });
        }
        swing(18, 22);
        return 34 + (cuts - 1) * 26;
    }

    /** The tape shoots out to the length, then swings all the way round: that is the line. */
    private void tape(Location c, Vector d, double r, int wait) {
        later(wait, () -> {
            sound(c, "minecraft:entity.fishing_bobber.throw", 1.6, 0.6);
            for (double x = 1.5; x < r; x += 3) {
                double len = x;
                Props.Prop t = prop("mob_body/prop_tape", step(c, d, 1).add(0, 1.4, 0), 2, 1, 42);
                t.pose(yaw(d), 0, 0, 0);
                later(1, () -> t.move(step(c, d, len).add(0, 0.5, 0), 5));
                for (int k = 1; k <= 7; k++) {
                    int n = k;
                    later(8 + 4 * k, () -> {
                        Vector v = turn(d, 51.4 * n);
                        t.move(step(c, v, len).add(0, 0.5, 0), 4);
                        t.pose(yaw(v), 0, 0, 4);
                    });
                }
            }
        });
    }

    /** Chalk lines both ways across the floor; the pieces between them are left whole. */
    private int pattern(Strike s, Player target) {
        Location c = floor(target == null ? at() : target.getLocation());
        double turn = rng.nextInt(90);
        engine.bodies.cast(m, 54);
        cut(s, c, turn, 0, 36);
        if (phase() > 0) cut(s, c, turn, PIECE / 2, 66);
        return phase() > 0 ? 70 : 42;
    }

    private void cut(Strike s, Location c, double turn, double shift, int lands) {
        Vector d = turn(new Vector(0, 0, 1), turn), side = turn(d, 90);
        double span = 2 * PIECE;
        for (int way = 0; way < 2; way++) {
            Vector along = way == 0 ? d : side, across = way == 0 ? side : d;
            for (int i = -2; i <= 2; i++) {
                Location from = floor(step(step(c, across, i * PIECE + shift - PIECE / 2), along, -span - 1));
                int delay = Math.max(0, lands - 34) + (i + 2) * 2;
                lane(s, from, along, 2 * span + 2, 0.7, delay, 34, hit -> {
                    for (int k = 0; k < 11; k++) {
                        Location l = step(from, along, 2 * k + 1).add(0, 0.25, 0);
                        l.getWorld().spawnParticle(Particle.CRIT, l, 2, 0.1, 0.1, 0.1, 0.1);
                    }
                    sound(from, "minecraft:entity.sheep.shear", 1, 0.8);
                });
            }
        }
    }

    /** One closing of the great shears along each line from it to a reflection, or straight ahead if none is left. */
    private int seam(AbilityDef a, Strike s, Player target) {
        mirrors.removeIf(b -> !b.isAlive());
        Location c = floor(at());
        int warn = 30;
        swing(0, warn);
        if (mirrors.isEmpty()) {
            Vector d = facing(target);
            lane(s, c, d, reach(c, d, a.length()), a.width(), 0, warn, null);
            return warn + 4;
        }
        for (ActiveMob b : mirrors) {
            Location to = b.entity.getLocation();
            Vector d = AbilityRunner.horizontal(to.toVector().subtract(c.toVector()));
            double len = flat(c, to);
            engine.bodies.cast(b, warn);
            for (double x = 1.5; x < len; x += 3) {
                Props.Prop t = prop("mob_body/prop_tape", step(c, d, x).add(0, 1.0, 0), 2, 0.5, warn);
                t.pose(yaw(d), 0, 0, 0);
            }
            lane(s, c, d, len, a.width(), 0, warn, hit -> sound(to, "minecraft:entity.sheep.shear", 1.6, 0.6));
        }
        return warn + 4;
    }

    private int mirrors(AbilityDef a) {
        mirrors.removeIf(b -> !b.isAlive());
        int most = 1 + phase(), made = 0;
        double start = rng.nextInt(360);
        for (int i = 0; i < a.count() && mirrors.size() < most; i++) {
            Location l = floor(step(home(), turn(new Vector(0, 0, 1), start + 360.0 / a.count() * i), 9));
            ActiveMob b = engine.spawnMinion(m, "tailor_reflection", l, "mirrors");
            if (b == null) continue;
            if (m.target != null) engine.brain.engage(b, m.target);
            l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 1.5, 0), 60, 0.5, 1, 0.5, 0, Material.LIGHT_BLUE_STAINED_GLASS.createBlockData());
            Telegraphs.puff(Particle.END_ROD, l.clone().add(0, 1.5, 0), 20, 0.6, 0.05);
            mirrors.add(b);
            made++;
        }
        if (made == 0) return 0;
        sound(at(), "minecraft:block.glass.break", 1.6, 0.5);
        say("mob.rule.tailor_mirrors");
        engine.bodies.cast(m, 24);
        return 24;
    }
}
