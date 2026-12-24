package gg.resona.mob.rule;

import gg.resona.mob.ability.AbilityRunner;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Orvin is deaf and feels the ground instead. His charge goes for whoever moves most, to where he last felt them; the
 * hooves punish standing still; the oath freezes the steps just taken. Ice pillars break his lance short.
 */
final class OrvinRule extends Rule {

    private static final int PILLARS = 5, MEMORY = 60, SHORT = 25 * 20;

    private final Map<UUID, Deque<Location>> steps = new HashMap<>();
    private final List<Props.Prop> pillars = new ArrayList<>();
    private long shortUntil;

    OrvinRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        end();
        for (Location l : ring(PILLARS, Math.min(13, m.boss.spec.arenaRadius() * 0.42), rng.nextInt(72))) {
            Props.Prop p = prop("mob_body/prop_ice_pillar", l, 2, 2, 0);
            p.pose(rng.nextInt(360), 0, 0, 0);
            pillars.add(p);
        }
    }

    @Override
    public void end() {
        steps.clear();
        pillars.clear();
        shortUntil = 0;
    }

    @Override
    public void tick() {
        if (now % 3 != 0) return;
        for (Player p : fighters(null)) {
            Deque<Location> d = steps.computeIfAbsent(p.getUniqueId(), k -> new ArrayDeque<>());
            d.addLast(p.getLocation());
            while (d.size() > MEMORY / 3) d.removeFirst();
        }
    }

    /** Blocks walked in the last {@code ticks} ticks. */
    private double felt(Player p, int ticks) {
        Deque<Location> d = steps.get(p.getUniqueId());
        return d == null ? 0 : walked(new ArrayList<>(d), ticks / 3);
    }

    static double walked(List<Location> path, int last) {
        double sum = 0;
        for (int i = Math.max(1, path.size() - last); i < path.size(); i++) sum += flat(path.get(i - 1), path.get(i));
        return sum;
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "charge" -> charge(a, s, target);
            case "hooves" -> hooves(a, s, target);
            case "oath" -> oath(a, s, target);
            default -> dead(a, s);
        };
    }

    private int charge(AbilityDef a, Strike s, Player target) {
        Player prey = target;
        double most = -1;
        for (Player p : fighters(target)) {
            double f = felt(p, 30);
            if (f > most) {
                most = f;
                prey = p;
            }
        }
        if (prey == null) return 4;
        Location from = at();
        // he keeps listening for a moment: only steps move his aim
        Location[] aim = {prey.getLocation()};
        Player who = prey;
        for (int t = 4; t <= 16; t += 4) {
            later(t, () -> {
                if (engine.validTarget(who) && felt(who, 9) > 0.35) aim[0] = who.getLocation();
                m.entity.lookAt(aim[0]);
            });
        }
        sound(from, "minecraft:entity.horse.angry", 1.2, 0.6);
        swing(0, 46);
        later(17, () -> run(a, s, aim[0]));
        return 72;
    }

    private void run(AbilityDef a, Strike s, Location aim) {
        Location from = at();
        Vector d = to(aim);
        double len = reach(from, d, now < shortUntil ? a.length() * 0.5 : a.length());
        Props.Prop hit = null;
        for (Props.Prop p : pillars) {
            Vector v = p.at().toVector().subtract(from.toVector());
            double along = v.getX() * d.getX() + v.getZ() * d.getZ();
            if (along > 1.5 && along < len && Math.abs(v.getX() * d.getZ() - v.getZ() * d.getX()) < a.width() + 0.9) {
                len = along;
                hit = p;
            }
        }
        double run = len;
        Props.Prop ice = hit;
        int warn = 30, ticks = (int) Math.max(3, run / 1.4);
        lane(s, from, d, run, a.width(), 0, warn, null);
        for (int i = 0; i < ticks; i++) {
            later(warn - 2 + i, () -> {
                m.entity.setFallDistance(0);
                m.entity.setVelocity(new Vector(d.getX() * 1.25, Math.min(0.05, m.entity.getVelocity().getY()), d.getZ() * 1.25));
                Telegraphs.puff(Particle.SNOWFLAKE, at().add(0, 0.3, 0), 3, 0.5, 0.05);
            });
        }
        later(warn - 2 + ticks, () -> {
            m.entity.setVelocity(new Vector());
            if (ice == null || !ice.alive()) return;
            pillars.remove(ice);
            Telegraphs.puff(Particle.SNOWFLAKE, ice.at().add(0, 1.5, 0), 60, 0.8, 0.2);
            sound(ice.at(), "minecraft:block.glass.break", 1.4, 0.6);
            ice.remove();
            shortUntil = now + SHORT;
            for (Player p : engine.bosses.viewers(m)) gg.resona.core.text.Messages.send(p, "mob.rule.orvin_lance");
        });
    }

    /** Three stamps. Each cracks the ground under whoever is standing still. */
    private int hooves(AbilityDef a, Strike s, Player target) {
        for (int i = 0; i < 3; i++) {
            later(i * 18, () -> {
                sound(at(), "minecraft:entity.ravager.step", 1.4, 0.6);
                for (Player p : fighters(target)) {
                    if (felt(p, 18) > 1.6) continue;
                    disc(s, p.getLocation(), a.radius(), 0, 26);
                }
            });
            swing(i * 18, 8);
        }
        return 44;
    }

    /** The ice rises along the path of the last three seconds, oldest step first. */
    private int oath(AbilityDef a, Strike s, Player target) {
        int warn = 28;
        for (Player p : fighters(target)) {
            Deque<Location> d = steps.get(p.getUniqueId());
            if (d == null) continue;
            List<Location> path = new ArrayList<>();
            for (Location l : d) if (path.isEmpty() || flat(path.getLast(), l) >= 2.2) path.add(l);
            for (int i = 0; i < path.size() && i < 8; i++) disc(s, AbilityRunner.ground(path.get(i)), a.radius(), i * 4, warn);
        }
        sound(at(), "minecraft:block.amethyst_block.resonate", 1, 0.6);
        return warn;
    }

    /** The knights in his flanks strike each their own way, twice. */
    private int dead(AbilityDef a, Strike s) {
        int n = Math.max(4, a.count()), warn = 30;
        double start = rng.nextInt(360);
        Location c = at();
        for (int w = 0; w < 2; w++) {
            for (int i = 0; i < n; i++) {
                Vector d = turn(new Vector(0, 0, 1), start + 360.0 * (i + w * 0.5) / n);
                lane(s, c, d, reach(c, d, a.length()), a.width(), w * 22, warn, null);
            }
            swing(w * 22 + warn - 10, 10);
        }
        return warn + 28;
    }
}
