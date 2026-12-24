package gg.resona.mob.rule;

import gg.resona.mob.ability.Strike;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * The Sawmill Ox runs on steam. Its pressure climbs all fight long; at the top the boiler lets go over the whole yard.
 * Blows to its flanks turn the valves there and let steam out, even at the last moment. From the second phase it cannot
 * brake: it runs until an oak stump stops it, and the furnace in its left flank stands open.
 */
final class OxRule extends Rule {

    static final double FILL = 1.0 / (48 * 20), VENT = 0.4, TURN = 0.009;
    private static final int STUMPS = 5, BURST = 70;

    private final List<Props.Prop> stumps = new ArrayList<>(), logs = new ArrayList<>();
    private double pressure, turned;
    private int told;
    private Blows.Blow burst;
    private long stumpsBack;

    OxRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        pressure = 0.2;
        turned = 0;
        told = 0;
        plant();
    }

    @Override
    public void end() {
        stumps.clear();
        logs.clear();
        burst = null;
    }

    @Override
    public void phase(int index) {
        burst = null;
        plant();
    }

    private void plant() {
        for (Props.Prop p : stumps) p.remove();
        stumps.clear();
        for (Location l : ring(STUMPS, 14, rng.nextInt(72))) {
            Props.Prop p = prop("mob_body/prop_stump", l, 2.6, 2.6, 0);
            p.pose(rng.nextInt(360), 0, 0, 0);
            stumps.add(p);
        }
        stumpsBack = 0;
    }

    // ------------------------------------------------------------------ steam

    @Override
    public void tick() {
        if (stumpsBack > 0 && now >= stumpsBack) plant();
        logs.removeIf(l -> !l.alive());
        if (burst != null) {
            if (now % 3 == 0) steam(at().add(0, 4.5, 0), 6, 1.2, 0.12);
            return;
        }
        pressure += FILL * (phase() > 1 ? 1.35 : 1);
        int every = pressure > 0.8 ? 5 : pressure > 0.5 ? 11 : 24;
        if (now % every == 0) {
            Vector side = turn(facing(null), 90);
            for (int i = -1; i <= 1; i += 2) steam(step(step(at(), side, 1.9 * i), facing(null), 3).add(0, 6.6, 0), 2 + (int) (pressure * 5), 0.15, 0.03 + 0.05 * pressure);
            if (pressure > 0.5) sound(at(), "minecraft:block.fire.extinguish", 0.5 + pressure * 0.6, 0.6 + pressure);
        }
        if (told == 0 && pressure > 0.6) {
            told = 1;
            say("mob.rule.ox_pressure");
        }
        if (pressure >= 1 && !engine.blows.busy(m)) blow();
    }

    private void steam(Location l, int n, double spread, double speed) {
        l.getWorld().spawnParticle(Particle.CLOUD, l, n, spread, 0.2, spread, speed);
    }

    /** The boiler lets go: long warning, the whole yard, and a valve turned in time still stops it. */
    private void blow() {
        Strike s = new Strike(m, gg.resona.combat.DamageType.SKILL, gg.resona.combat.Element.FIRE, 2.4, null, null, 1.2, true);
        engine.bodies.cast(m, BURST);
        say("mob.rule.ox_burst");
        sound(at(), "minecraft:entity.creeper.primed", 2, 0.5);
        burst = engine.blows.disc(m, s, at(), 24, 0, 0, BURST, hit -> {
            burst = null;
            pressure = 0;
            told = 0;
            turned = 0;
            for (Location l : ring(12, 9, 0)) l.getWorld().spawnParticle(Particle.EXPLOSION, l.add(0, 1, 0), 2, 1, 0.5, 1, 0);
            steam(at().add(0, 2, 0), 160, 6, 0.3);
            sound(at(), "minecraft:entity.generic.explode", 2, 0.5);
            for (Props.Prop l : List.copyOf(logs)) ignite(s, l);
        });
    }

    @Override
    public void struck(Player by, double amount) {
        double b = Math.abs(bearing(by.getLocation()));
        if (b < 45 || b > 140) return;
        turned += amount;
        if (now % 3 == 0) steam(step(at(), to(by.getLocation()), 2.4).add(0, 2, 0), 2, 0.2, 0.05);
        if (turned < m.maxHealth() * TURN || pressure < 0.15 && burst == null) return;
        turned = 0;
        Vector out = turn(facing(null), bearing(by.getLocation()) > 0 ? 90 : -90);
        Location v = step(at(), out, 2.4).add(0, 2.2, 0);
        for (int i = 0; i < 24; i++) {
            Vector d = turn(out, rng.nextInt(50) - 25).multiply(0.35 + rng.nextDouble() * 0.3);
            v.getWorld().spawnParticle(Particle.CLOUD, v, 0, d.getX(), 0.05, d.getZ(), 1);
        }
        sound(v, "minecraft:block.lava.extinguish", 1.6, 0.7);
        if (burst != null) {
            engine.blows.drop(burst);
            burst = null;
            engine.bodies.cast(m, 1);
            pressure = 0.1;
            told = 0;
            say("mob.rule.ox_vented");
            return;
        }
        pressure = Math.max(0, pressure - VENT);
        if (pressure < 0.5) told = 0;
    }

    @Override
    public double taken(Player by) {
        double b = bearing(by.getLocation());
        return phase() > 0 && b < -45 && b > -140 && flat(at(), by.getLocation()) < 7 ? 1.1 : 1;     // the open furnace
    }

    // ------------------------------------------------------------------ attacks

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (burst != null) return 4;
        Strike s = strike(a);
        return switch (script) {
            case "run" -> run(a, s, target, a.count());
            case "sled" -> sled(a, s, target);
            case "logs" -> roll(a, s, target);
            default -> furnace(a, s);
        };
    }

    /** Head down along a strip. Without a brake it turns and goes again, unless a stump is in the way. */
    private int run(AbilityDef a, Strike s, Player target, int left) {
        if (left <= 0 || target == null) return 4;
        Location from = at();
        Vector d = facing(target);
        m.entity.lookAt(step(from, d, 8));
        double free = reach(from, d, a.length()), len = meets(stumps, from, d, free, a.width() + 1.1);
        boolean stopped = len < free;
        int warn = left == a.count() ? 34 : 28;
        swing(0, warn);
        sound(from, "minecraft:entity.ravager.roar", 1.2, 0.5);
        for (Props.Prop l : List.copyOf(logs)) {
            if (meets(List.of(l), from, d, len, a.width() + 0.6) < len) later(warn + 4, () -> cut(l));
        }
        int t = dash(s, from, d, len, a.width(), 0, warn, 1.3, () -> {
            if (stopped) {
                crash();
                return;
            }
            if (left > 1) {
                List<Player> all = fighters(null);
                if (!all.isEmpty()) later(8, () -> run(a, s, all.get(rng.nextInt(all.size())), left - 1));
            }
        });
        // the whole string of runs, so that it does not walk off in between
        return t + (left - 1) * 62 + (left > 1 ? 6 : 12);
    }

    private void crash() {
        Props.Prop hit = null;
        for (Props.Prop p : stumps) if (p.alive() && (hit == null || flat(p.at(), at()) < flat(hit.at(), at()))) hit = p;
        if (hit == null) return;
        Location l = hit.at();
        hit.remove();
        stumps.remove(hit);
        if (stumps.size() <= 2 && stumpsBack == 0) stumpsBack = now + 25 * 20;
        l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 1.5, 0), 80, 1, 1, 1, 0, org.bukkit.Material.DARK_OAK_WOOD.createBlockData());
        sound(l, "minecraft:entity.zombie.break_wooden_door", 1.6, 0.6);
        pressure = Math.max(0, pressure - VENT);
        steam(at().add(0, 2.5, 0), 40, 1.5, 0.2);
        engine.bodies.hurt(m);
    }

    private void cut(Props.Prop l) {
        if (!l.alive()) return;
        Location at = l.at().add(0, 0.6, 0);
        at.getWorld().spawnParticle(Particle.BLOCK, at, 40, 0.8, 0.4, 0.8, 0, org.bukkit.Material.OAK_WOOD.createBlockData());
        sound(at, "minecraft:ui.stonecutter.take_result", 1.4, 0.7);
        l.remove();
        logs.remove(l);
    }

    /** The sledge comes round behind it, strip after strip. */
    private int sled(AbilityDef a, Strike s, Player target) {
        Vector back = facing(target).multiply(-1);
        Location from = at();
        double way = rng.nextBoolean() ? 1 : -1;
        swing(0, 30);
        for (int i = 0; i < 5; i++) {
            Vector d = turn(back, way * (-64 + 32 * i));
            lane(s, step(from, d, 2), d, a.length(), a.width(), i * 4, 30, hit -> Telegraphs.puff(Particle.CAMPFIRE_COSY_SMOKE, step(from, d, 8), 6, 1, 0.02));
        }
        later(28, () -> sound(from, "minecraft:entity.player.attack.sweep", 1.6, 0.5));
        return 44;
    }

    /** Logs slip their bands and roll side by side. They come to rest and burn if fire finds them. */
    private int roll(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target), side = turn(f, 90);
        Location c = at();
        swing(0, 24);
        int skip = rng.nextInt(a.count() + 1);
        for (int i = 0, k = 0; i <= a.count(); i++) {
            if (i == skip) continue;                         // one gap, and the outside
            double off = (i - a.count() / 2.0) * (a.width() * 2 + 0.9);
            int wait = 4 * k++, warn = 34;
            Location from = floor(step(step(c, side, off), f, 1.5));
            double len = reach(from, f, a.length());
            lane(s, from, f, len, a.width(), wait, warn, null);
            later(wait + warn - 8, () -> {
                Props.Prop p = prop("mob_body/prop_log", from, 2, 2, 360);
                double y = yaw(side);
                p.pose(y, 0, 0, 0);
                later(1, () -> {
                    p.move(floor(step(from, f, len - 1)), 16);
                    p.pose(y, 0, 0, 16);
                });
                later(18, () -> {
                    logs.add(p);
                    while (logs.size() > 8) logs.removeFirst().remove();
                });
                sound(from, "minecraft:block.wood.fall", 1.4, 0.6);
            });
        }
        return 34;
    }

    /** Fire out of the open flank: always its left, never ahead. Logs that lie there catch. */
    private int furnace(AbilityDef a, Strike s) {
        Vector left = turn(facing(null), -90);
        Location c = at();
        int warn = 32;
        engine.bodies.cast(m, warn + 6);
        for (int i = -1; i <= 1; i++) {
            Vector d = turn(left, 26 * i);
            lane(s, step(c, d, 1.5), d, a.length(), a.width(), 0, warn, null);
            later(warn - 2, () -> {
                for (int k = 0; k < 16; k++) {
                    Vector v = turn(d, rng.nextInt(20) - 10).multiply(0.5 + rng.nextDouble() * 0.5);
                    c.getWorld().spawnParticle(Particle.FLAME, step(c, d, 2).add(0, 1.2, 0), 0, v.getX(), 0.02, v.getZ(), 1);
                }
            });
        }
        later(warn, () -> {
            sound(c, "minecraft:entity.blaze.shoot", 1.6, 0.5);
            for (Props.Prop l : List.copyOf(logs)) {
                Vector v = l.at().toVector().subtract(c.toVector()).setY(0);
                if (v.length() < a.length() + 1 && v.length() > 0.1 && v.normalize().dot(left) > 0.6) ignite(s, l);
            }
        });
        return warn + 8;
    }

    private void ignite(Strike s, Props.Prop l) {
        if (!l.alive()) return;
        engine.hazards.place(s.scaled(0.25), l.at(), new gg.resona.mob.ability.Hazards.Spec(2.2, 2, 160, 10, Particle.FLAME), now);
        l.until = now + 170;
        logs.remove(l);
    }
}
