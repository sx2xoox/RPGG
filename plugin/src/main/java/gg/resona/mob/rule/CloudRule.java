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
 * Undercloud swims under the stone. Where it passes, the floor turns wet; it is never down there for more than three
 * seconds. The spire stuck in its back comes off later and stays in the floor, and stops its wings.
 */
final class CloudRule extends Rule {

    static final int UNDER = 56, LOW = 100, STANDS = 25 * 20;
    static final double COVER = 2.3;

    private Location wake;
    private long underUntil, busyUntil, sweeping;
    private Player prey;
    private Strike rise;
    private AbilityDef riseDef;
    private Props.Prop spire;
    private Location origin;

    CloudRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void end() {
        surface();
        spire = null;
        busyUntil = 0;
        sweeping = 0;
        engine.bodies.hide(m, false);
    }

    @Override
    public void phase(int index) {
        surface();
        busyUntil = 0;
    }

    private void surface() {
        if (underUntil == 0) return;
        underUntil = 0;
        engine.bodies.hide(m, false);
        if (spire != null) engine.bodies.hide(m, true, "undercloud_spire");
    }

    @Override
    public boolean drives() {
        return underUntil > 0 || now < busyUntil;
    }

    /** Whether something standing at {@code c} is between {@code from} and {@code p}. */
    static boolean covered(Location from, Location c, Location p, double half) {
        double x = p.getX() - from.getX(), z = p.getZ() - from.getZ(), d = Math.hypot(x, z);
        if (d < 1e-6) return false;
        double cx = c.getX() - from.getX(), cz = c.getZ() - from.getZ();
        double along = (cx * x + cz * z) / d;
        return along > 0.5 && along < d && Math.abs(cx * z - cz * x) / d < half;
    }

    @Override
    public boolean spared(Player p) {
        return now <= sweeping && origin != null && spire != null && spire.alive() && covered(origin, spire.at(), p.getLocation(), COVER);
    }

    @Override
    public void tick() {
        if (spire != null && !spire.alive()) {
            spire = null;
            if (underUntil == 0) engine.bodies.hide(m, false, "undercloud_spire");
        }
        if (underUntil == 0) return;
        Location l = at();
        l.getWorld().spawnParticle(Particle.SPLASH, l.clone().add(0, 0.2, 0), 16, 1.6, 0.05, 1.6, 0.1);
        l.getWorld().spawnParticle(Particle.FALLING_WATER, l.clone().add(0, 0.5, 0), 4, 1.8, 0.1, 1.8, 0);
        if (wake == null || flat(wake, l) > 2.6) {
            wake = l;
            Props.Prop p = prop("mob_body/prop_puddle", floor(l), 1.3, 1.3, 70);
            p.pose(rng.nextInt(360), 0, 0, 0);
        }
        if (now % 12 == 0) sound(l, "minecraft:entity.dolphin.swim", 1.6, 0.5);
        if (now < underUntil - 26) {
            if (now % 4 == 0 && engine.validTarget(prey)) m.entity.getPathfinder().moveTo(prey.getLocation(), 1.7);
        } else if (now == underUntil - 26) {
            m.entity.getPathfinder().stopPathfinding();
            Location c = floor(engine.validTarget(prey) ? prey.getLocation() : l);
            Vector v = to(c);
            double d = flat(l, c);
            for (int i = 0; i < 14; i++) later(i, () -> m.entity.setVelocity(v.clone().multiply(d / 14)));
            disc(rise, c, riseDef.radius(), 0, 0, 26, hit -> burst(c));
        } else if (now > underUntil + 4) {
            surface();                                                    // the change of phase took its blow away
        }
    }

    private void burst(Location c) {
        engine.teleport(m, c);
        surface();
        engine.bodies.pose(m, "rise", 20);
        c.getWorld().spawnParticle(Particle.SPLASH, c.clone().add(0, 0.6, 0), 200, 2.4, 0.6, 2.4, 0.4);
        sound(c, "minecraft:entity.dolphin.splash", 2, 0.5);
        sound(c, "minecraft:entity.generic.splash", 2, 0.5);
        Vector f = facing(prey);
        busyUntil = now + 40;
        sweep(rise.scaled(0.85), c, turn(f, 90), riseDef, 10);
        sweep(rise.scaled(0.85), c, turn(f, -90), riseDef, 10);
        later(40, () -> engine.bodies.pose(m, "low", LOW));
    }

    private void sweep(Strike s, Location c, Vector d, AbilityDef a, int delay) {
        origin = c;
        sweeping = Math.max(sweeping, now + delay + 28);
        lane(s, c, d, reach(c, d, a.length()), a.width(), delay, 28, hit -> sound(c, "minecraft:entity.phantom.flap", 1.8, 0.5));
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives() || target == null) return 0;
        Strike s = strike(a);
        return switch (script) {
            case "wing" -> {
                Vector f = facing(target);
                Location c = at();
                int side = rng.nextBoolean() ? 1 : -1;
                engine.bodies.attack(m, 28, 14);
                for (int i = 0; i < 3; i++) sweep(s, c, turn(f, side * (45 - 45 * i)), a, i * 7);
                yield 52;
            }
            case "tail" -> flame(a, s, target);
            case "spire" -> spire(a, s, target);
            case "pass" -> pass(a, s, target);
            default -> {
                rise = s;
                riseDef = a;
                prey = target;
                wake = null;
                underUntil = now + UNDER;
                engine.bodies.hide(m, true);
                sound(at(), "minecraft:entity.dolphin.splash", 2, 0.4);
                at().getWorld().spawnParticle(Particle.SPLASH, at().add(0, 0.4, 0), 120, 2.4, 0.3, 2.4, 0.3);
                yield 0;
            }
        };
    }

    /** The flame at the tip of its tail writes a curve on the floor. */
    private int flame(AbilityDef a, Strike s, Player target) {
        Location mid = target.getLocation();
        Vector d = turn(to(mid), 90);
        engine.bodies.cast(m, 30);
        int k = rng.nextBoolean() ? 1 : -1, n = a.count();
        for (int i = 0; i < n; i++) {
            double x = i - (n - 1) / 2.0;
            Location c = floor(step(step(mid, d, k * x * 3.2), to(mid), 1.4 * Math.sin(x * 1.3)));
            int wait = i * 7;
            later(wait, () -> c.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(0, 1.2, 0), 8, 0.3, 0.6, 0.3, 0.02));
            disc(s, c, a.radius(), 0, wait, 32, hit -> {
                c.getWorld().spawnParticle(Particle.END_ROD, c.clone().add(0, 0.8, 0), 40, 0.8, 0.8, 0.8, 0.08);
                sound(c, "minecraft:block.amethyst_block.chime", 1.6, 0.8);
            });
        }
        return 30;
    }

    /** It shakes and the spire comes down beside someone. It stands there for a while. */
    private int spire(AbilityDef a, Strike s, Player target) {
        if (spire != null) return 0;
        Location c = floor(step(target.getLocation(), turn(to(target.getLocation()), rng.nextInt(60) - 30), -1.5));
        engine.bodies.cast(m, 40);
        sound(at(), "minecraft:block.bell.use", 1.6, 0.5);
        later(12, () -> {
            engine.bodies.hide(m, true, "undercloud_spire");
            spire = prop("mob_body/prop_steeple", at().add(0, 3, 0), 3, 3, STANDS);
            spire.pose(rng.nextInt(360), 0, 0, 0);
            Props.Prop p = spire;
            later(1, () -> p.move(at().toVector().midpoint(c.toVector()).toLocation(c.getWorld()).add(0, 9, 0), 14));
            later(16, () -> p.move(c, 12));
        });
        disc(s, c, a.radius(), 0, 0, 40, hit -> {
            dust(c, Material.STONE_BRICKS, 90, 1.8);
            sound(c, "minecraft:block.bell.use", 2, 0.4);
            sound(c, "minecraft:entity.generic.explode", 1, 0.7);
            say("mob.rule.cloud_spire");
        });
        return 48;
    }

    /** Low over the floor from wall to wall, with its whole width. */
    private int pass(AbilityDef a, Strike s, Player target) {
        busyUntil = now + 400;
        sound(at(), "minecraft:item.trident.thunder", 0.7, 0.6);
        pass(a, s, target, a.count());
        return 0;
    }

    private void pass(AbilityDef a, Strike s, Player target, int left) {
        if (left <= 0) {
            busyUntil = 0;
            engine.bodies.pose(m, "low", LOW);
            return;
        }
        Location from = at();
        Vector d = facing(engine.validTarget(target) ? target : null);
        double len = run(from, d, a.length());
        origin = from;
        sweeping = now + 38;
        engine.bodies.pose(m, "atk", 38 + (int) (len / 1.4));
        dash(s, from, d, len, a.width(), 0, 38, 1.3, () -> later(4, () -> pass(a, s, target, left - 1)));
    }
}
