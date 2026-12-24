package gg.resona.mob.rule;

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
 * The Crypt Veteran calls the roll. Numbered stones come up and go off in their order; a skill used beside one breaks it,
 * and then he loses count and starts again without it. The lids he slams down stay lying, and whoever stands on one is
 * spared by the stones and the cold. His own lid halves what comes from the front.
 */
final class WardenRule extends Rule {

    static final int FIRST = 56, NEXT = 24, WARN = 32;
    static final double BLAST = 4.6, FRONT = 65;

    private static final class Stone {
        final Props.Prop prop;
        final Location at;
        long due;
        boolean told;

        Stone(Props.Prop prop, Location at, long due) {
            this.prop = prop;
            this.at = at;
            this.due = due;
        }
    }

    private final List<Stone> stones = new ArrayList<>();
    private final List<Props.Prop> lids = new ArrayList<>();
    private Strike blast;
    private long clang;

    WardenRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        say("mob.rule.warden_lid");
    }

    @Override
    public void end() {
        for (Stone s : stones) s.prop.remove();
        for (Props.Prop p : lids) p.remove();
        stones.clear();
        lids.clear();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "roll" -> roll(s);
            case "lids" -> lids(a, s, target);
            default -> dig(a, s, target);
        };
    }

    @Override
    public double taken(Player by) {
        return Math.abs(bearing(by.getLocation())) < FRONT ? phase() > 0 ? 0.75 : 0.55 : 1;
    }

    @Override
    public void struck(Player by, double amount) {
        if (now < clang || Math.abs(bearing(by.getLocation())) >= FRONT) return;
        clang = now + 6;
        Location l = step(at(), facing(by), 1.6).add(0, 2, 0);
        Telegraphs.puff(Particle.CRIT, l, 6, 0.3, 0.1);
        sound(l, "minecraft:item.shield.block", 0.8, 0.7);
    }

    // ------------------------------------------------------------------ the roll

    private int roll(Strike s) {
        if (!stones.isEmpty()) return 0;
        blast = s;
        int n = 4 + phase();
        double start = rng.nextInt(360);
        for (int i = 0; i < n; i++) {
            // Scattered: stones next to each other in number are not next to each other in place.
            double a = start + 360.0 / n * ((i * 2) % n + (n % 2 == 0 && i >= n / 2 ? 1 : 0));
            Location l = floor(step(home(), turn(new Vector(0, 0, 1), a), 5.5 + rng.nextDouble() * 5));
            Props.Prop p = prop("mob_body/prop_grave_" + (i + 1), l.clone().add(0, -2, 0), 2.4, 2.4, 0);
            Vector in = facing(null);
            p.pose(yaw(in), 0, 0, 0);
            later(1 + i * 4, () -> {
                p.move(l, 5);
                l.getWorld().spawnParticle(Particle.BLOCK, l, 20, 0.5, 0.2, 0.5, 0, Material.SNOW_BLOCK.createBlockData());
                sound(l, "minecraft:block.stone.place", 1, 0.6);
            });
            stones.add(new Stone(p, l, now + FIRST + i * NEXT));
        }
        say("mob.rule.warden_roll");
        engine.bodies.cast(m, 34);
        return 34;
    }

    @Override
    public void tick() {
        lids.removeIf(p -> !p.alive());
        if (stones.isEmpty()) return;
        for (Stone s : List.copyOf(stones)) {
            if (now < s.due - WARN) continue;
            if (!s.told) {
                s.told = true;
                disc(blast, s.at, BLAST, 0, WARN);
                sound(s.at, "minecraft:block.bell.use", 1, 0.7 + 0.08 * stones.size());
            }
            if (now % 3 == 0) Telegraphs.puff(Particle.SNOWFLAKE, s.at.clone().add(0, 1.4, 0), 4, 0.3, 0.02);
            if (now < s.due) continue;
            burst(s, 1.4);
            stones.remove(s);
        }
    }

    private void burst(Stone s, double wide) {
        s.prop.remove();
        Location l = s.at.clone().add(0, 0.8, 0);
        l.getWorld().spawnParticle(Particle.BLOCK, l, 60, wide, 0.6, wide, 0, Material.STONE.createBlockData());
        l.getWorld().spawnParticle(Particle.SNOWFLAKE, l, 40, wide, 0.6, wide, 0.12);
        sound(l, "minecraft:block.glass.break", 1.2, 0.6);
        sound(l, "minecraft:block.stone.break", 1.4, 0.5);
    }

    @Override
    public void skill(Player p) {
        Stone hit = null;
        for (Stone s : stones) if (flat(s.at, p.getLocation()) < 3.4 && (hit == null || flat(s.at, p.getLocation()) < flat(hit.at, p.getLocation()))) hit = s;
        if (hit == null) return;
        stones.remove(hit);
        burst(hit, 0.6);
        engine.blows.clear(m.uuid);
        int i = 0;
        for (Stone s : stones) {
            s.told = false;
            s.due = now + FIRST + NEXT * i++;
        }
        say(stones.isEmpty() ? "mob.rule.warden_none" : "mob.rule.warden_lost");
        engine.bodies.cast(m, 30);
        sound(at(), "minecraft:entity.villager.no", 1.4, 0.5);
    }

    // ------------------------------------------------------------------ lids

    private int lids(AbilityDef a, Strike s, Player target) {
        List<Player> all = fighters(target);
        if (all.isEmpty()) return 4;
        for (int i = 0; i < a.count(); i++) {
            Location c = floor(all.get(i % all.size()).getLocation());
            if (i >= all.size()) c = floor(step(c, turn(new Vector(0, 0, 1), rng.nextInt(360)), 4 + rng.nextDouble() * 3));
            Location l = c;
            int wait = i * 10;
            double yaw = rng.nextInt(360);
            later(wait + 14, () -> {
                Props.Prop p = prop("mob_body/prop_coffin_lid", l.clone().add(0, 9, 0), 2, 2, 0);
                p.pose(yaw, 0, 0, 0);
                p.until = now + 15 * 20;
                later(8, () -> p.move(l, 9));
                lids.add(p);
            });
            disc(s, l, a.radius(), 0, wait, 32, hit -> {
                l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 0.3, 0), 50, 1, 0.2, 1, 0, Material.SPRUCE_PLANKS.createBlockData());
                sound(l, "minecraft:block.wooden_trapdoor.close", 2, 0.5);
            });
        }
        engine.bodies.cast(m, 30);
        return 34 + a.count() * 10;
    }

    @Override
    public boolean spared(Player p) {
        for (Props.Prop l : lids) if (l.alive() && flat(l.at(), p.getLocation()) < 1.5) return true;
        return false;
    }

    // ------------------------------------------------------------------ the spade

    /** Drives the spade in and throws up a long line of frozen earth. */
    private int dig(AbilityDef a, Strike s, Player target) {
        int warn = 26;
        Location c = floor(at());
        Vector d = facing(target);
        swing(0, warn);
        int n = phase() > 0 ? 3 : 1;
        for (int i = 0; i < n; i++) {
            Vector v = turn(d, n == 1 ? 0 : (i - 1) * 28);
            double len = reach(c, v, a.length());
            lane(s, c, v, len, a.width(), i == 1 || n == 1 ? 0 : 10, warn, hit -> {
                for (double x = 1.5; x < len; x += 1.5) {
                    Location l = step(c, v, x).add(0, 0.4, 0);
                    int late = (int) (x / 2);
                    later(1 + late, () -> {
                        l.getWorld().spawnParticle(Particle.BLOCK, l, 14, 0.5, 0.5, 0.5, 0, Material.PACKED_ICE.createBlockData());
                        l.getWorld().spawnParticle(Particle.BLOCK, l, 8, 0.5, 0.5, 0.5, 0, Material.COARSE_DIRT.createBlockData());
                    });
                }
                sound(c, "minecraft:item.shovel.flatten", 2, 0.5);
            });
        }
        return warn + (n > 1 ? 14 : 4);
    }
}
