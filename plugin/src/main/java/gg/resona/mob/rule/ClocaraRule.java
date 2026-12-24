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
 * Clocara runs on a mainspring: {@link #tempo} falls from 1 (slow) to {@link #FAST} as it unwinds, which shortens the gaps
 * inside her attacks, then she is slow again. One can hear it: the ticking quickens.
 */
final class ClocaraRule extends Rule {

    private static final int WINDING = 24 * 20;
    private static final double FAST = 0.62;

    private record Egg(Props.Prop prop, long hatches) {
    }

    private final List<Egg> eggs = new ArrayList<>();
    private long wound, nextTick;

    ClocaraRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        wound = now;
    }

    @Override
    public void end() {
        eggs.clear();
    }

    static double tempoAt(long sinceWound) {
        double t = Math.clamp(sinceWound / (double) WINDING, 0, 1);
        return 1 - (1 - FAST) * t;
    }

    private double tempo() {
        return tempoAt(now - wound);
    }

    private int gap(double ticks) {
        return (int) Math.round(ticks * tempo());
    }

    @Override
    public void tick() {
        if (now - wound >= WINDING) {
            wound = now;
            sound(at(), "minecraft:block.iron_trapdoor.close", 1.2, 0.5);
            Telegraphs.puff(Particle.CRIT, at().add(0, 3, 0), 24, 1.2, 0.2);
        }
        if (now >= nextTick) {
            nextTick = now + Math.max(4, gap(20));
            sound(at(), "minecraft:block.dispenser.dispense", 0.35, 2 - tempo());
        }
        for (Egg e : List.copyOf(eggs)) hatch(e);
    }

    private void hatch(Egg e) {
        Props.Prop p = e.prop;
        if (!p.alive()) {
            eggs.remove(e);
            return;
        }
        Location at = p.at();
        if (!players(at, 1.9).isEmpty()) p.state++;
        if (p.state >= 12) {                     // stamped flat: the spring loses a turn
            eggs.remove(e);
            p.remove();
            wound = now;
            sound(at, "minecraft:entity.item.break", 1, 0.8);
            Telegraphs.puff(Particle.CRIT, at.add(0, 0.5, 0), 16, 0.4, 0.2);
        } else if (now >= e.hatches) {
            eggs.remove(e);
            p.remove();
            ActiveMob s = engine.spawnMinion(m, "cog_spider", at, "eggs");
            if (s != null && m.target != null) engine.brain.engage(s, m.target);
        } else if (now % 10 == 0) {
            p.pose(now * 9, 0, 0, 10);
        }
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "stabs" -> stabs(a, s, target);
            case "threads" -> threads(a, s, target);
            default -> eggs(a);
        };
    }

    /** Eight legs come down one after another where the players were: the hole just made is the safe place to go. */
    private int stabs(AbilityDef a, Strike s, Player target) {
        int warn = 30, gap = Math.max(7, gap(13)), n = Math.max(4, a.count());
        List<Player> all = fighters(target);
        for (int i = 0; i < n; i++) {
            Player p = all.isEmpty() ? null : all.get(i % all.size());
            if (p == null) break;
            boolean ahead = i % 2 == 1;
            later(i * gap, () -> {
                if (!engine.validTarget(p)) return;
                Location l = p.getLocation();
                if (ahead) l = step(l, turn(facing(p), rng.nextInt(360)), 2.6);
                disc(s, floor(l), a.radius(), 0.0, 0, warn, h -> sound(at(), "minecraft:block.anvil.land", 0.5, 1.5));
            });
            swing(i * gap + warn - 10, 10);
        }
        return (n - 1) * gap + warn;
    }

    /** Steel threads across the stage, then a cog down each. */
    private int threads(AbilityDef a, Strike s, Player target) {
        int warn = 40, gap = Math.max(12, gap(20)), n = Math.max(2, a.count());
        Location mid = target == null ? home() : target.getLocation();
        double start = rng.nextInt(180);
        for (int i = 0; i < n; i++) {
            Vector d = turn(new Vector(0, 0, 1), start + 180.0 * i / n);
            Location from = floor(step(mid, d, -a.length() / 2));
            double len = reach(from, d, a.length());
            int k = i;
            lane(s, from, d, len, a.width(), i * gap, warn, null);
            later(i * gap + warn - 4, () -> {
                Props.Prop c = prop("mob_body/prop_cog", from, 2, 2, 24);
                double yaw = Math.toDegrees(Math.atan2(d.getX(), -d.getZ()));
                c.pose(yaw, 0, 0, 0);
                sound(from, "minecraft:entity.iron_golem.attack", 0.8, 1.3 + k * 0.1);
                later(1, () -> {
                    c.move(step(from, d, len), 14);
                    c.pose(yaw, -170, 0, 14);
                });
            });
        }
        return 20;
    }

    private int eggs(AbilityDef a) {
        int free = Math.max(0, a.maxSummons() - m.summonCount("eggs") - eggs.size());
        List<Location> spots = ring(Math.max(1, a.count()), 8, rng.nextInt(360));
        for (int i = 0; i < Math.min(free, spots.size()); i++) {
            eggs.add(new Egg(prop("mob_body/prop_cog_egg", spots.get(i), 2, 2, 0), now + a.duration()));
            Telegraphs.puff(Particle.CRIT, spots.get(i).clone().add(0, 0.6, 0), 10, 0.3, 0.1);
        }
        sound(at(), "minecraft:block.piston.extend", 1, 0.6);
        return 16;
    }
}
