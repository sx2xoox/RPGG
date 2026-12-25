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
 * The owl is blind and goes for whoever was loudest last: skills and running are loud, walking is not. The stolen bells
 * hanging in its cave are louder than anyone; it dives at the one that rings and meets the wall behind it.
 */
final class OwlRule extends Rule {

    static final double SKILL = 7, RUN = 0.35, WALK = 0.05, FADE = 0.975;
    private static final int BELLS = 5, DEAF = 8 * 20, STUNNED = 50, QUIET = 18 * 20;

    private final Map<UUID, Double> loud = new HashMap<>();
    private final Map<UUID, Location> was = new HashMap<>();
    private final List<ActiveMob> bells = new ArrayList<>();
    private final Map<ActiveMob, Long> rung = new HashMap<>();
    private long busyUntil, deafUntil;

    OwlRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        loud.clear();
        was.clear();
        hang();
    }

    @Override
    public void end() {
        for (ActiveMob b : bells) engine.despawn(b);
        bells.clear();
        rung.clear();
        busyUntil = 0;
        deafUntil = 0;
    }

    @Override
    public void phase(int index) {
        busyUntil = 0;
    }

    @Override
    public boolean drives() {
        return now < busyUntil;
    }

    private void hang() {
        for (ActiveMob b : bells) engine.despawn(b);
        bells.clear();
        for (Location l : ring(BELLS, m.boss.spec.arenaRadius() * 0.52, 20)) {
            ActiveMob b = engine.spawnMinion(m, "soundowl_bell", l, "bells");
            if (b == null) continue;
            b.entity.setAI(false);
            b.entity.setGravity(false);
            b.entity.setSilent(true);
            b.entity.setInvisible(true);
            b.nextAttackTick = Long.MAX_VALUE / 4;
            engine.teleport(b, l.clone().add(0, 0.9, 0));
            bells.add(b);
        }
    }

    @Override
    public void skill(Player p) {
        if (flat(p.getLocation(), home()) <= m.boss.spec.arenaRadius()) loud.merge(p.getUniqueId(), SKILL, Double::sum);
    }

    /** The loudest of these, or null when nobody makes a sound worth turning for. */
    static UUID loudest(Map<UUID, Double> loud) {
        return loud.entrySet().stream().filter(e -> e.getValue() > 0.5).max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    @Override
    public void tick() {
        if (deafUntil > 0) {
            if (now % 8 == 0) {
                sound(at(), "minecraft:block.bell.use", 0.9, 1.5 + rng.nextDouble() * 0.4);
                at().getWorld().spawnParticle(Particle.NOTE, at().add(0, 1, 0), 3, 1.2, 0.5, 1.2, 1);
            }
            if (now >= deafUntil) deafUntil = 0;
        }
        if (now % 2 != 0) return;
        for (Player p : fighters(null)) {
            Location l = p.getLocation(), o = was.put(p.getUniqueId(), l);
            if (o == null || o.getWorld() != l.getWorld()) continue;
            double moved = flat(o, l);
            if (moved > 0.03) loud.merge(p.getUniqueId(), p.isSprinting() ? RUN : p.isSneaking() ? 0 : WALK, Double::sum);
        }
        loud.replaceAll((k, v) -> v * FADE);
        if (now % 20 != 0 || drives()) return;
        UUID id = loudest(loud);
        Player p = id == null ? null : m.entity.getServer().getPlayer(id);
        if (p != null && p != m.target && engine.validTarget(p)) {
            engine.brain.engage(m, p, now);
            sound(at(), "minecraft:entity.parrot.ambient", 1.2, 0.5);
        }
    }

    /** A bell was struck: the owl drops everything and comes for it. */
    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        body.setHealth(body.maxHealth());
        if (!bells.contains(body) || now < rung.getOrDefault(body, 0L)) return;
        rung.put(body, now + QUIET);
        Location l = body.entity.getLocation();
        sound(l, "minecraft:block.bell.use", 2.4, 0.8);
        sound(l, "minecraft:block.bell.resonate", 1.4, 0.8);
        l.getWorld().spawnParticle(Particle.NOTE, l.clone().add(0, 1.5, 0), 10, 0.6, 0.6, 0.6, 1);
        if (deafUntil > 0) {
            say("mob.rule.owl_deaf");
            return;
        }
        engine.blows.clear(m.uuid);
        AbilityDef a = ability("stoop");
        if (a == null) return;
        Location from = at(), to = floor(l);
        Vector out = AbilityRunner.horizontal(l.toVector().subtract(home().toVector()));
        Location wall = floor(step(to, out, run(to, out, 14)));
        busyUntil = now + 30 + STUNNED + 24;
        engine.bodies.pose(m, "flap", 14);
        later(14, () -> engine.bodies.pose(m, "dive", 26));
        hop(wall, 3, 14, 18);
        lane(strike(a), from, wall.toVector().subtract(from.toVector()), flat(from, wall), a.width(), 0, 28, null);
        later(33, () -> {
            busyUntil = now + STUNNED;
            engine.bodies.pose(m, "atk", STUNNED);
            sound(wall, "minecraft:block.glass.break", 1.6, 0.6);
            sound(wall, "minecraft:entity.parrot.hurt", 1.6, 0.4);
            wall.getWorld().spawnParticle(Particle.SNOWFLAKE, wall.clone().add(0, 2, 0), 60, 1.6, 1.2, 1.6, 0.1);
            say("mob.rule.owl_wall");
        });
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives() || target == null) return 0;
        Strike s = strike(a);
        return switch (script) {
            case "clap" -> clap(a, s);
            case "quills" -> quills(a, s, target);
            case "shake" -> shake(a, s);
            default -> stoop(a, s, target);
        };
    }

    /** Up, and down along a line on the last sound it heard. */
    private int stoop(AbilityDef a, Strike s, Player target) {
        Location from = at();
        Vector d = facing(target);
        double len = run(from, d, Math.min(a.length(), flat(from, target.getLocation()) + 5));
        Location to = floor(step(from, d, len));
        int warn = 38;
        busyUntil = now + warn + 14;
        engine.bodies.pose(m, "fly", 20);
        later(20, () -> engine.bodies.pose(m, "dive", 24));
        hop(to, 5, warn - 20, 20);
        lane(s, from, d, len, a.width(), 0, warn, null);
        disc(s.scaled(0.8), to, a.radius(), 0, 4, warn, hit -> dust(to, Material.SNOW_BLOCK, 50, 1.8));
        sound(from, "minecraft:entity.phantom.flap", 2, 0.5);
        return 0;
    }

    private int clap(AbilityDef a, Strike s) {
        int warn = 32;
        engine.bodies.pose(m, "flap", warn);
        later(warn, () -> engine.bodies.pose(m, "atk", 10));
        disc(s, at(), a.radius(), 0, 0, warn, hit -> {
            sound(at(), "minecraft:entity.phantom.flap", 2, 0.6);
            sound(at(), "minecraft:entity.breeze.wind_burst", 1.2, 0.7);
            Telegraphs.puff(Particle.CLOUD, at().add(0, 0.6, 0), 40, a.radius() * 0.5, 0.15);
        });
        return warn + 12;
    }

    private int quills(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int warn = 30;
        engine.bodies.pose(m, "flap", warn);
        for (int i = 0; i < a.count(); i++) {
            Vector d = turn(f, a.spread() * (i / (double) (a.count() - 1) - 0.5));
            double len = reach(c, d, a.length());
            lane(s, c, d, len, a.width(), i * 3, warn, hit -> {
                for (double x = 1; x < len; x += 0.8) c.getWorld().spawnParticle(Particle.WHITE_ASH, step(c, d, x).add(0, 1, 0), 3, 0.15, 0.2, 0.15, 0.02);
                sound(c, "minecraft:entity.arrow.shoot", 0.9, 0.7);
            });
        }
        return warn + 3 * a.count() + 6;
    }

    /** Its own bells drown everyone out, and it comes down wherever it thinks it heard something. */
    private int shake(AbilityDef a, Strike s) {
        deafUntil = now + DEAF;
        say("mob.rule.owl_shakes");
        busyUntil = now + 34 * a.count() + 16;
        for (int i = 0; i < a.count(); i++) {
            int wait = 34 * i;
            later(wait, () -> {
                List<Player> all = fighters(null);
                Location near = all.isEmpty() ? home() : all.get(rng.nextInt(all.size())).getLocation();
                Location c = floor(step(near, turn(new Vector(0, 0, 1), rng.nextInt(360)), rng.nextDouble() * 7));
                engine.bodies.pose(m, "fly", 14);
                later(14, () -> engine.bodies.pose(m, "dive", 16));
                hop(c, 4, 12, 18);
                disc(s, c, a.radius(), 0, 0, 30, hit -> {
                    dust(c, Material.SNOW_BLOCK, 40, 1.6);
                    sound(c, "minecraft:entity.phantom.bite", 1.6, 0.5);
                });
            });
        }
        return 0;
    }
}
