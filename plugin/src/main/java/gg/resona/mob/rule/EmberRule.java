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
 * Cold Ember is quick and bites while it is wet, and slow but wide when it dries and the fire inside comes up. Half its den
 * is water, so where one fights decides which of the two it is.
 */
final class EmberRule extends Rule {

    /** Pools of its den, from the middle of it (zone/build/region draws the banks round the same spots). */
    static final double[][] POOLS = {{-9, -6}, {-10, 6}, {-1, 11}};
    static final double POOL = 4.4;
    static final int WET = 8 * 20, DRY = 40 * 20;
    private static final int PATCHES = 8;

    private final List<Props.Prop> pools = new ArrayList<>();
    private final List<Location> patches = new ArrayList<>();
    private long wetUntil, driedAt, spreadAt;
    private int gone = -1, spreads;
    private boolean told;
    private Strike glow;

    EmberRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    /** The pool a point lies in, or -1. */
    static int pool(double x, double z, double k, int gone) {
        for (int i = 0; i < POOLS.length; i++) {
            if (i != gone && Math.hypot(x - POOLS[i][0] * k, z - POOLS[i][1] * k) < POOL) return i;
        }
        return -1;
    }

    /** A rift room is smaller than its den: the pools move in with the walls. */
    private double spread() {
        return m.leash > 0 ? Math.clamp(m.leash / 18.0, 0.6, 1) : 1;
    }

    private Location spot(int i) {
        return floor(home().add(POOLS[i][0] * spread(), 0, POOLS[i][1] * spread()));
    }

    private int inPool(Location l) {
        Location h = home();
        return pool(l.getX() - h.getX(), l.getZ() - h.getZ(), spread(), gone);
    }

    @Override
    public void begin() {
        fill();
        wetUntil = now + WET;
        told = false;
    }

    private void fill() {
        for (Props.Prop p : pools) p.remove();
        pools.clear();
        gone = -1;
        for (int i = 0; i < POOLS.length; i++) {
            Props.Prop p = prop("mob_body/prop_puddle", spot(i), 3.4, 3.4, 0);
            p.pose(70 * i, 0, -0.02, 0);
            pools.add(p);
        }
    }

    @Override
    public void end() {
        pools.clear();
        patches.clear();
        spreads = 0;
        gone = -1;
    }

    private boolean wet() {
        return now < wetUntil;
    }

    @Override
    public void tick() {
        if (now % 5 == 0) {
            boolean was = wet();
            if (inPool(at()) >= 0) {
                if (!was) {
                    sound(at(), "minecraft:block.fire.extinguish", 1.2, 0.6);
                    Telegraphs.puff(Particle.CLOUD, at().add(0, 1.2, 0), 40, 1.6, 0.06);
                }
                wetUntil = now + WET;
            }
            Location l = at().add(0, 1.2, 0);
            if (wet()) l.getWorld().spawnParticle(Particle.FALLING_WATER, l, 5, 1.2, 0.5, 1.2, 0);
            else {
                l.getWorld().spawnParticle(Particle.FLAME, l, 4, 1.1, 0.4, 1.1, 0.01);
                l.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l, 1, 0.8, 0.3, 0.8, 0.02);
            }
        }
        if (wetUntil == now) {
            sound(at(), "minecraft:item.firecharge.use", 1.2, 0.6);
            if (!told) say("mob.rule.ember_dry");
            told = true;
        }
        if (gone >= 0 && now >= driedAt + DRY) {
            Location c = spot(gone);
            fill();
            sound(c, "minecraft:ambient.underwater.enter", 1.2, 0.7);
        }
        if (spreads > 0 && now >= spreadAt) spread(glow);
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (target == null) return 0;
        return switch (script) {
            case "tail" -> tail(a, strike(a), target);
            case "boil" -> boil(a, strike(a));
            case "embers" -> embers(a, strike(a), target);
            default -> wet() ? bite(target) : blast();
        };
    }

    /** Wet: three quick snaps, each aimed anew. */
    private int bite(Player target) {
        AbilityDef a = ability("bite");
        if (a == null) return 0;
        Strike s = strike(a);
        for (int i = 0; i < a.count(); i++) {
            later(i * 19, () -> {
                Vector f = facing(engine.validTarget(target) ? target : null);
                swing(0, 20);
                Location c = at();
                lane(s, c, f, a.length(), a.width(), 0, 20, hit -> sound(step(c, f, 4), "minecraft:entity.phantom.bite", 1.4, 0.6));
            });
        }
        return 20 + 19 * a.count();
    }

    /** Dry: it swells, the cracks light up, and everything round it burns. */
    private int blast() {
        AbilityDef a = ability("blast");
        if (a == null) return 0;
        int warn = 46;
        engine.bodies.cast(m, warn);
        sound(at(), "minecraft:block.fire.ambient", 2, 0.5);
        for (int t = 0; t < warn; t += 6) later(t, () -> at().getWorld().spawnParticle(Particle.LAVA, at().add(0, 1, 0), 5, 1.4, 0.3, 1.4, 0));
        disc(strike(a), at(), a.radius(), 0, 0, warn, hit -> {
            Location c = at();
            c.getWorld().spawnParticle(Particle.FLAME, c.clone().add(0, 0.6, 0), 160, a.radius() * 0.45, 0.4, a.radius() * 0.45, 0.06);
            sound(c, "minecraft:entity.generic.explode", 1.6, 0.7);
        });
        return warn + 14;
    }

    /** The tail drags round behind it, one side and then the other. */
    private int tail(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int k = rng.nextBoolean() ? 1 : -1, warn = 30;
        swing(0, warn);
        for (int i = 0; i < 6; i++) {
            lane(s, c, turn(f, k * (-75 + 30 * i)), a.length(), a.width(), i * 3, warn, i % 2 == 0 ? hit -> dust(step(c, f, 4), Material.TUFF, 30, 2) : null);
        }
        later(warn, () -> sound(c, "minecraft:entity.player.attack.sweep", 1.6, 0.4));
        return warn + 22;
    }

    /** One pool less: the nearest one boils away, and the banks go on glowing. */
    private int boil(AbilityDef a, Strike s) {
        if (gone >= 0) return 0;
        int k = 0;
        for (int i = 1; i < POOLS.length; i++) if (flat(at(), spot(i)) < flat(at(), spot(k))) k = i;
        int dry = k;
        Location c = spot(dry);
        int warn = 50;
        engine.bodies.cast(m, warn);
        say("mob.rule.ember_boils");
        for (int t = 0; t < warn; t += 4) {
            later(t, () -> {
                c.getWorld().spawnParticle(Particle.BUBBLE_POP, c.clone().add(0, 0.4, 0), 14, 2.2, 0.1, 2.2, 0.05);
                c.getWorld().spawnParticle(Particle.CLOUD, c.clone().add(0, 0.6, 0), 5, 2.2, 0.2, 2.2, 0.03);
            });
        }
        disc(s, c, a.radius(), 0, 0, warn, hit -> {
            gone = dry;
            driedAt = now;
            pools.get(dry).remove();
            c.getWorld().spawnParticle(Particle.CLOUD, c.clone().add(0, 1, 0), 140, 2.4, 1, 2.4, 0.12);
            sound(c, "minecraft:block.lava.extinguish", 2, 0.5);
        });
        return warn + 10;
    }

    /** Sparks that catch in the ash and creep on. They do not take in water. */
    private int embers(AbilityDef a, Strike s, Player target) {
        engine.bodies.cast(m, 24);
        glow = s;
        patches.clear();
        for (int i = 0; i < a.count(); i++) {
            Location c = floor(step(target.getLocation(), turn(new Vector(0, 0, 1), 360.0 / a.count() * i + rng.nextInt(40)), 2.4 + rng.nextDouble() * 4));
            if (inPool(c) < 0) patches.add(c);
        }
        for (Location c : patches) engine.blows.disc(m, null, c, a.radius(), 0, 0, 24, hit -> burn(s, c, a.radius()));
        spreads = 3;
        spreadAt = now + 80;
        return 26;
    }

    private void burn(Strike s, Location c, double r) {
        engine.hazards.place(s, c, new Hazards.Spec(r, 1.6, 9 * 20, 20, Particle.SMALL_FLAME), now);
    }

    private void spread(Strike s) {
        spreads--;
        spreadAt = now + 60;
        AbilityDef a = ability("embers");
        if (a == null) return;
        for (Location c : List.copyOf(patches)) {
            if (patches.size() >= PATCHES) return;
            Location n = floor(step(c, turn(new Vector(0, 0, 1), rng.nextInt(360)), a.radius() * 1.7));
            if (inPool(n) >= 0 || patches.stream().anyMatch(o -> flat(o, n) < a.radius())) continue;
            patches.add(n);
            engine.blows.disc(m, null, n, a.radius(), 0, 0, 24, hit -> burn(s, n, a.radius()));
        }
    }
}
