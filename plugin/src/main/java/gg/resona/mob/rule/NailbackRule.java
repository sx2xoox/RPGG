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
 * Nailback wears four bundles of scrap, and each is one of its attacks. Blows from that side loosen a bundle; once it drops,
 * its attack is gone until the iron comes flying back, straight over whoever stands in between.
 */
final class NailbackRule extends Rule {

    static final int BOARD = 0, SHIELD = 1, NAILS_R = 2, NAILS_L = 3;
    static final double HOLD = 0.05;
    static final int AWAY = 22 * 20;
    private static final String[] PART = {"nailback_board", "nailback_shield", "nailback_nailr", "nailback_naill"};
    private static final String[] SCRAP = {"scrap_board", "scrap_shield", "scrap_nails", "scrap_nails"};

    private final double[] hurt = new double[4];
    private final long[] back = new long[4];
    private final Props.Prop[] lying = new Props.Prop[4];
    private boolean bare, rolling;
    private boolean told;
    private int spin;

    NailbackRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    /** The bundle a blow from this side meets: {@code bearing} 0 ahead, 90 at its right hand. */
    static int bundle(double bearing) {
        if (bearing >= 0) return bearing < 90 ? BOARD : NAILS_R;
        return bearing > -90 ? SHIELD : NAILS_L;
    }

    private boolean has(int i) {
        return back[i] == 0;
    }

    @Override
    public void begin() {
        whole();
        told = false;
    }

    @Override
    public void end() {
        whole();
    }

    @Override
    public void phase(int index) {
        whole();
    }

    /** Everything on its back again. */
    private void whole() {
        for (int i = 0; i < 4; i++) {
            hurt[i] = 0;
            back[i] = 0;
            if (lying[i] != null) lying[i].remove();
            lying[i] = null;
        }
        rolling = false;
        bare = false;
        if (m.isAlive()) engine.bodies.wear(m, null);
    }

    /** Shows what it carries now. */
    private void dress() {
        boolean none = true;
        for (int i = 0; i < 4; i++) none &= !has(i);
        if (rolling || none != bare) {
            bare = none;
            engine.bodies.wear(m, none ? engine.rt.mobs.find("nailback_bare").map(d -> d.body()).orElse(null) : null);
        }
        rolling = false;
        if (!none) for (int i = 0; i < 4; i++) engine.bodies.hide(m, !has(i), PART[i]);
    }

    @Override
    public boolean drives() {
        return rolling;
    }

    @Override
    public void struck(Player by, double amount) {
        if (rolling) return;
        int i = bundle(bearing(by.getLocation()));
        if (!has(i)) return;
        hurt[i] += amount;
        Location side = step(at(), to(by.getLocation()), 1.6 * size()).add(0, 1.6 * size(), 0);
        if (now % 4 == 0) side.getWorld().spawnParticle(Particle.CRIT, side, 6, 0.4, 0.4, 0.4, 0.2);
        if (hurt[i] < m.maxHealth() * HOLD) return;
        hurt[i] = 0;
        back[i] = now + AWAY;
        Location l = floor(step(at(), turn(facing(null), i == BOARD ? 45 : i == SHIELD ? -45 : i == NAILS_R ? 135 : -135), 5.5));
        Props.Prop p = prop("mob_body/prop_" + SCRAP[i], at().add(0, 1.8, 0), 2.2, 2.2, 0);
        p.pose(rng.nextInt(360), 0, 0, 0);
        later(1, () -> p.move(l, 9));
        lying[i] = p;
        dress();
        sound(l, "minecraft:block.anvil.land", 1.0, 0.7);
        sound(l, "minecraft:entity.iron_golem.damage", 1.2, 0.8);
        if (!told) {
            told = true;
            say("mob.rule.nailback_off");
        }
    }

    @Override
    public void tick() {
        if (rolling && now % 2 == 0) engine.bodies.pose(m, "r" + (1 + spin++ % 5), 3);
        if (rolling) return;
        for (int i = 0; i < 4; i++) {
            if (back[i] == 0 || now != back[i] - 40 || lying[i] == null) continue;
            // the iron stirs, then comes home over whoever is in the way
            int k = i;
            Props.Prop p = lying[i];
            Location from = p.at();
            Vector d = AbilityRunner.horizontal(at().toVector().subtract(from.toVector()));
            double len = Math.max(2, flat(from, at()));
            AbilityDef a = ability("shield");
            sound(from, "minecraft:block.chain.break", 1.4, 0.5);
            p.pose(rng.nextInt(360), 0, 0.5, 10);
            lane(a == null ? null : strike(a).scaled(0.6), from, d, len, 1.2, 0, 36, hit -> {
                p.move(at().add(0, 1.6, 0), 4);
                later(5, () -> {
                    p.remove();
                    lying[k] = null;
                    back[k] = 0;
                    dress();
                    sound(at(), "minecraft:block.anvil.place", 0.8, 1.3);
                });
            });
        }
        // a blow cleared by the change of phase must not leave a bundle behind for good
        for (int i = 0; i < 4; i++) {
            if (back[i] == 0 || now < back[i] + 20) continue;
            back[i] = 0;
            if (lying[i] != null) lying[i].remove();
            lying[i] = null;
            dress();
        }
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (rolling || target == null) return 0;
        Strike s = strike(a);
        boolean near = flat(at(), target.getLocation()) < 6;
        return switch (script) {
            case "board" -> phase() == 0 && has(BOARD) ? sweep(a, s, target) : near ? butt(target) : 0;
            case "shield" -> has(SHIELD) ? ram(a, s, target) : near ? butt(target) : 0;
            case "nails" -> has(NAILS_R) || has(NAILS_L) ? nails(a, s, target) : near ? butt(target) : 0;
            case "wheel" -> has(BOARD) ? wheel(a, s, target) : near ? butt(target) : 0;
            case "ball" -> ball(a, s, target);
            default -> butt(target);
        };
    }

    /** The sign sweeps round in front of it, from its right hand to its left. */
    private int sweep(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int warn = 28;
        engine.bodies.attack(m, warn, 14);
        later(warn - 5, () -> engine.bodies.pose(m, "sweep", 18));
        for (int i = 0; i < 5; i++) {
            lane(s, c, turn(f, 60 - 30 * i), a.length(), a.width(), i * 4, warn, i % 2 == 0 ? hit -> sound(c, "minecraft:entity.player.attack.sweep", 1.4, 0.5) : null);
        }
        return warn + 24;
    }

    private int ram(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int warn = 32;
        engine.bodies.pose(m, "ram", warn + 24);
        sound(c, "minecraft:entity.ravager.step", 1.6, 0.5);
        return dash(s, c, f, run(c, f, a.length()), a.width(), 0, warn, 0.95, () -> sound(at(), "minecraft:item.shield.block", 1.4, 0.5)) + 10;
    }

    /** Its back curls and the nails fly: each sheaf covers its own half of the fan. */
    private int nails(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int warn = 30;
        engine.bodies.cast(m, warn + 6);
        for (int i = 0; i < a.count(); i++) {
            double deg = a.spread() * (i / (double) (a.count() - 1) - 0.5);
            if (deg > 1 && !has(NAILS_R) || deg < -1 && !has(NAILS_L)) continue;
            Vector d = turn(f, deg);
            double len = reach(c, d, a.length());
            lane(s, c, d, len, a.width(), 0, warn, hit -> {
                Location o = c.clone().add(0, 1.2, 0);
                for (double x = 1; x < len; x += 1) o.getWorld().spawnParticle(Particle.CRIT, step(o, d, x), 2, 0.1, 0.1, 0.1, 0.1);
            });
        }
        later(warn, () -> sound(c, "minecraft:entity.arrow.shoot", 1.6, 0.5));
        return warn + 12;
    }

    private int butt(Player target) {
        AbilityDef a = ability("butt");
        if (a == null) return 0;
        int warn = 24;
        swing(0, warn);
        disc(strike(a), step(at(), facing(target), 2.8 * size()), a.radius(), 0, warn);
        return warn + 8;
    }

    /** The wheel comes off, runs to a wall and comes back, always towards someone. */
    private int wheel(AbilityDef a, Strike s, Player target) {
        engine.bodies.hide(m, true, PART[BOARD]);
        Location from = step(at(), facing(target), 1.5);
        Props.Prop w = prop("mob_body/prop_cart_wheel", from, 2, 2, 400);
        roll(a, s, w, from, target, 3, 0);
        sound(from, "minecraft:entity.minecart.riding", 1, 0.8);
        return 24;
    }

    private void roll(AbilityDef a, Strike s, Props.Prop w, Location from, Player target, int left, double turned) {
        List<Player> all = fighters(target);
        Location aim = left == 0 || all.isEmpty() ? at() : all.get(rng.nextInt(all.size())).getLocation();
        Vector d = AbilityRunner.horizontal(aim.toVector().subtract(from.toVector()));
        double len = left == 0 ? Math.max(1, flat(from, aim)) : run(from, d, a.length());
        Location end = floor(step(from, d, len));
        int warn = 30, ticks = (int) Math.max(4, len / 0.9);
        w.pose(yaw(d), turned, 0, 4);
        lane(s, from, d, len, a.width(), 0, warn, null);
        later(warn - 4, () -> w.move(end, ticks));
        for (int t = 0; t < ticks; t += 3) {
            double at = turned - 70.0 * (t / 3 + 1);
            later(warn - 4 + t, () -> w.pose(yaw(d), at, 0, 3));
        }
        double now = turned - 70.0 * (ticks / 3 + 1);
        later(warn - 3 + ticks, () -> {
            if (left > 0) {
                sound(end, "minecraft:item.shield.block", 1.4, 0.7);
                dust(end, Material.OAK_PLANKS, 14, 0.6);
                roll(a, s, w, end, target, left - 1, now);
                return;
            }
            w.remove();
            if (!rolling && !bare) engine.bodies.hide(m, !has(BOARD), PART[BOARD]);
        });
    }

    /** Curled up on its wheel it goes from wall to wall. */
    private int ball(AbilityDef a, Strike s, Player target) {
        var body = engine.rt.mobs.find("nailback_ball").map(d -> d.body()).orElse(null);
        if (body == null) return 0;
        rolling = true;
        engine.bodies.wear(m, body);
        sound(at(), "minecraft:entity.armadillo.roll", 2, 0.5);
        bounce(a, s, target, a.count());
        return 0;
    }

    private void bounce(AbilityDef a, Strike s, Player target, int left) {
        if (left <= 0) {
            dress();
            sound(at(), "minecraft:entity.armadillo.unroll_finish", 2, 0.5);
            return;
        }
        List<Player> all = fighters(target);
        Location from = at();
        Vector d = all.isEmpty() ? facing(null) : to(all.get(rng.nextInt(all.size())).getLocation());
        dash(s, from, d, run(from, d, a.length()), a.width(), 0, 32, 1.1, () -> {
            sound(at(), "minecraft:block.anvil.land", 0.9, 0.5);
            later(6, () -> bounce(a, s, target, left - 1));
        });
    }
}
