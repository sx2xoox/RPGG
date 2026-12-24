package gg.resona.mob.rule;

import gg.resona.mob.ability.Strike;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** Bran throws what he stole. Crates stay where they fall and stop his knives; the cart wheel comes back off a wall. */
final class BranRule extends Rule {

    private final List<Props.Prop> crates = new ArrayList<>();

    BranRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void end() {
        crates.clear();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "crate" -> crate(a, s, target);
            case "knives" -> knives(a, s, target);
            case "wheel" -> wheel(a, s, target);
            case "hook" -> hook(a, s, target);
            default -> flurry(a, s, target);
        };
    }

    private int crate(AbilityDef a, Strike s, Player target) {
        int warn = 32;
        List<Player> all = fighters(target);
        int n = Math.min(Math.max(1, a.count()), all.size());
        swing(0, 12);
        for (int i = 0; i < n; i++) {
            Location to = floor(all.get(i).getLocation()), from = at().add(0, 3.2, 0);
            later(12 + i * 4, () -> {
                Props.Prop p = prop("mob_body/prop_crate", from, 2, 2, 0);
                p.until = now + 260;
                Location mid = from.clone().add(to).multiply(0.5).add(0, 4, 0);
                later(1, () -> {
                    p.move(mid, 10);
                    p.pose(140, 160, 0, 10);
                });
                later(11, () -> {
                    p.move(to, 9);
                    p.pose(360, 360, 0, 9);
                });
                later(20, () -> {
                    crates.removeIf(c -> !c.alive());
                    crates.add(p);
                    while (crates.size() > 4) crates.removeFirst().remove();
                    sound(to, "minecraft:entity.zombie.attack_wooden_door", 1, 0.7);
                });
            });
            disc(s, to, a.radius(), 0, warn + i * 4);
        }
        return 24;
    }

    /** Five knives in a fan; a crate in the way swallows them, and so its shadow is safe. */
    private int knives(AbilityDef a, Strike s, Player target) {
        int warn = 30;
        Location from = at();
        Vector aim = facing(target);
        int n = Math.max(3, a.count());
        swing(0, warn);
        for (int i = 0; i < n; i++) {
            Vector d = turn(aim, -a.spread() / 2 + a.spread() * i / (n - 1));
            double len = reach(from, d, a.length());
            for (Props.Prop c : crates) {
                if (!c.alive()) continue;
                Vector v = c.at().toVector().subtract(from.toVector());
                double along = v.getX() * d.getX() + v.getZ() * d.getZ();
                if (along > 1 && Math.abs(v.getX() * d.getZ() - v.getZ() * d.getX()) < 1.1) len = Math.min(len, along);
            }
            double l = len;
            lane(s, from, d, l, a.width(), 0, warn, null);
            later(warn - 5, () -> {
                Props.Prop k = prop("mob/thrown_knife", step(from, d, 1).add(0, 1.2, 0), 1.1, 0, 14);
                k.pose(Math.toDegrees(Math.atan2(-d.getX(), -d.getZ())) * -1, 0, 0, 0);
                later(1, () -> k.move(step(from, d, l).add(0, 1.0, 0), 6));
            });
        }
        later(warn - 5, () -> sound(from, "minecraft:item.trident.throw", 1, 1.4));
        return warn + 6;
    }

    /** Out, off the wall (or the end of its run), and back past him another way. */
    private int wheel(AbilityDef a, Strike s, Player target) {
        int warn = 30;
        Location from = at();
        Vector d = facing(target);
        double out = reach(from, d, a.length());
        Location hit = floor(step(from, d, out));
        Vector back = turn(d, 180 + (rng.nextBoolean() ? 24 : -24));
        double home = reach(hit, back, a.length() * 1.3);
        swing(0, warn);
        lane(s, from, d, out, a.width(), 0, warn, null);
        lane(s, hit, back, home, a.width(), 14, warn + 6, null);
        later(warn - 2, () -> {
            Props.Prop w = prop("mob_body/prop_cart_wheel", from, 2, 2, 60);
            double yaw = Math.toDegrees(Math.atan2(d.getX(), -d.getZ()));
            w.pose(yaw, 0, 0, 0);
            sound(from, "minecraft:entity.minecart.riding", 1, 0.7);
            later(1, () -> {
                w.move(hit, 16);
                w.pose(yaw, -170, 0, 16);
            });
            later(17, () -> {
                sound(hit, "minecraft:entity.zombie.attack_wooden_door", 1, 0.8);
                double y2 = Math.toDegrees(Math.atan2(back.getX(), -back.getZ()));
                w.pose(y2, 0, 0, 0);
                later(1, () -> {
                    w.move(step(hit, back, home), 20);
                    w.pose(y2, -170, 0, 20);
                });
            });
        });
        return warn + 4;
    }

    /** A thin line. Whoever it catches is dragged in front of him, and the axe follows. */
    private int hook(AbilityDef a, Strike s, Player target) {
        int warn = 30;
        Location from = at();
        Vector d = facing(target);
        double len = reach(from, d, a.length());
        swing(0, warn);
        lane(s.scaled(0.4), from, d, len, a.width(), 0, warn, hit -> {
            sound(from, "minecraft:block.chain.break", 1, 0.8);
            if (hit.isEmpty()) return;
            Location front = floor(step(at(), d, 2.8));
            for (Player p : hit) {
                Vector pull = front.toVector().subtract(p.getLocation().toVector());
                p.setVelocity(pull.multiply(0.24).setY(0.34));
            }
            swing(0, 30);
            disc(s, front, a.radius(), 0, 30);
        });
        for (int i = 1; i <= 6; i++) {
            Location link = step(from, d, len * i / 6).add(0, 1.1, 0);
            later(warn - 3 + i / 2, () -> link.getWorld().spawnParticle(Particle.CRIT, link, 4, 0.1, 0.1, 0.1, 0));
        }
        return warn + 34;
    }

    /** Freed of the pack: left, right, and down the middle. */
    private int flurry(AbilityDef a, Strike s, Player target) {
        Location from = at();
        Vector d = facing(target);
        int[] when = {28, 42, 60};
        double[] side = {-38, 38, 0};
        for (int i = 0; i < 3; i++) {
            if (i == 2) lane(s.scaled(1.25), from, d, reach(from, d, 9), 1.6, 24, when[i] - 24, h -> sound(from, "minecraft:block.anvil.land", 0.7, 0.6));
            else disc(s, step(from, turn(d, side[i]), 3.2), a.radius(), i * 12, when[i] - i * 12);
            swing(when[i] - 13, 13);
        }
        return 74;
    }
}
