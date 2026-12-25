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
 * The Empty Shadow is glass, and fades until only its shadow on the sand is left; it can be hurt all the same. Before it
 * lands, its shadow grows where it will. Later there are two shadows, and the real one is the one away from the light.
 */
final class ShadowRule extends Rule {

    /** Where the light in its cave comes from (its lair opens to the east, zone/build/region). */
    static final Vector LIGHT = new Vector(1, 0, 0);
    private static final int FADED = 8 * 20, SPIKES = 6 * 20;

    private final List<Props.Prop> spikes = new ArrayList<>();
    private Props.Prop under;
    private Strike prick;
    private long fadedUntil, busyUntil;

    ShadowRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    /** The real one of two shadows either side of a point. */
    static int real(Vector light, Vector side) {
        return light.dot(side) <= 0 ? 1 : -1;
    }

    @Override
    public void end() {
        show();
        spikes.clear();
        busyUntil = 0;
    }

    @Override
    public void phase(int index) {
        show();
        busyUntil = 0;
    }

    @Override
    public boolean drives() {
        return now < busyUntil;
    }

    private void show() {
        fadedUntil = 0;
        if (under != null) under.remove();
        under = null;
        engine.bodies.hide(m, false);
    }

    @Override
    public void tick() {
        if (fadedUntil > 0) {
            if (now >= fadedUntil) {
                show();
                sound(at(), "minecraft:block.glass.place", 1.4, 0.7);
            } else if (under != null) {
                under.move(at(), 2);
                if (now % 4 == 0) under.pose(yaw(at().getDirection().setY(0)), 0, 0.02, 4);
                if (now % 7 == 0) dust(at(), Material.SAND, 3, 0.4);
            }
        }
        if (now % 10 != 0) return;
        spikes.removeIf(p -> !p.alive());
        if (prick == null) return;
        List<Player> pricked = new ArrayList<>();
        for (Props.Prop p : spikes) for (Player q : players(p.at(), 1.1)) if (!pricked.contains(q)) pricked.add(q);
        for (Player q : pricked) prick.apply(engine.rt, q, q.getLocation());
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives() || target == null) return 0;
        Strike s = strike(a);
        if (prick == null) prick = s.scaled(0.15);
        return switch (script) {
            case "fade" -> fade(a, s);
            case "leap" -> leap(a, s, target);
            case "twin" -> twin(a, s, target);
            case "run" -> shatter(a, s, target);
            default -> claws(a, s, target);
        };
    }

    /** Only the shadow stays. It goes on hunting, and comes out of it with a pounce. */
    private int fade(AbilityDef a, Strike s) {
        if (fadedUntil > 0) return 0;
        fadedUntil = now + FADED;
        engine.bodies.hide(m, true);
        under = prop("mob_body/prop_lynx_shadow", at(), 2, 2, FADED + 10);
        Telegraphs.puff(Particle.END_ROD, at().add(0, 1.4, 0), 24, 1, 0.05);
        sound(at(), "minecraft:block.amethyst_block.resonate", 1.6, 0.7);
        say("mob.rule.shadow_faded");
        later(FADED - 34, () -> {
            List<Player> all = fighters(m.target);
            if (all.isEmpty()) return;
            pounce(s, floor(all.getFirst().getLocation()), a.radius(), 34, 14);
            busyUntil = now + 40;
        });
        return 0;
    }

    /** From where it is into the air, and down where the shadow grew. */
    private void pounce(Strike s, Location c, double r, int warn, int air) {
        Props.Prop p = prop("mob_body/prop_lynx_shadow", c, 0.5, 0.5, warn + 2);
        p.pose(yaw(to(c)), 0, 0.03, 0);
        later(1, () -> {
            p.size(2.6);
            p.pose(yaw(to(c)), 0, 0.03, warn - 2);
        });
        later(warn - air - 1, () -> engine.bodies.pose(m, "leap", air + 2));
        hop(c, 4, warn - air, air);
        disc(s, c, r, 0, 0, warn, hit -> land(c));
    }

    private void land(Location c) {
        sound(c, "minecraft:block.glass.break", 1.4, 0.7);
        dust(c, Material.SAND, 40, 1.6);
        if (phase() > 0) spikes(c, 4, 2.6);
    }

    /** Splinters where it came down; they go dull and fall over soon. */
    private void spikes(Location c, int n, double r) {
        int from = rng.nextInt(360);
        for (int i = 0; i < n; i++) {
            Location l = floor(step(c, turn(new Vector(0, 0, 1), from + 360.0 / n * i), r));
            Props.Prop p = prop("mob_body/prop_glass_spine", l.clone().add(0, -1.8, 0), 1.6, 1.6, SPIKES);
            p.pose(rng.nextInt(360), 0, 0, 0);
            later(1, () -> p.move(l, 5));
            later(SPIKES - 12, () -> p.move(l.clone().add(0, -1.8, 0), 10));
            spikes.add(p);
        }
    }

    /** Off the nearest wall and across. */
    private int leap(AbilityDef a, Strike s, Player target) {
        Vector away = to(target.getLocation()).multiply(-1);
        Vector side = turn(away, rng.nextBoolean() ? 50 : -50);
        Location wall = floor(step(at(), side, run(at(), side, 9)));
        busyUntil = now + 52;
        engine.bodies.pose(m, "leap", 11);
        hop(wall, 2.5, 0, 10);
        later(12, () -> {
            sound(at(), "minecraft:block.glass.hit", 1.6, 0.6);
            engine.bodies.attack(m, 14, 0);
            Location c = floor(engine.validTarget(target) ? target.getLocation() : at());
            pounce(s, c, a.radius(), 34, 12);
        });
        return 0;
    }

    /** Two shadows grow on the sand. Nothing comes down in the one on the bright side. */
    private int twin(AbilityDef a, Strike s, Player target) {
        busyUntil = now + 100;
        say("mob.rule.shadow_two");
        for (int i = 0; i < 2; i++) {
            later(i * 48, () -> {
                if (!engine.validTarget(target)) return;
                Vector side = turn(LIGHT, rng.nextInt(80) - 40);
                Location mid = target.getLocation();
                int k = real(LIGHT, side);
                Location real = floor(step(mid, side, 2.4 * k)), sham = floor(step(mid, side, -4.6 * k));
                pounce(s, real, a.radius(), 42, 14);
                Props.Prop p = prop("mob_body/prop_lynx_shadow", sham, 0.5, 0.5, 44);
                p.pose(yaw(to(sham)), 0, 0.03, 0);
                later(1, () -> {
                    p.size(2.6);
                    p.pose(yaw(to(sham)), 0, 0.03, 40);
                });
                engine.blows.disc(m, null, sham, a.radius(), 0, 0, 42, null);
            });
        }
        return 0;
    }

    private int claws(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        for (int i = 0; i < a.count(); i++) {
            swing(i * 11, 24);
            lane(s, c, turn(f, i == 2 ? 0 : 24 - 48 * i), a.length(), a.width() + (i == 2 ? 0.4 : 0), i * 11, 24,
                    hit -> sound(c, "minecraft:entity.player.attack.sweep", 1.2, 1.3));
        }
        return 24 + 11 * a.count();
    }

    /** Three runs, corner to corner, splinters at each turn. */
    private int shatter(AbilityDef a, Strike s, Player target) {
        busyUntil = now + 300;
        dart(a, s, target, a.count());
        return 0;
    }

    private void dart(AbilityDef a, Strike s, Player target, int left) {
        if (left <= 0) {
            busyUntil = 0;
            return;
        }
        Location from = at();
        Vector d = turn(facing(engine.validTarget(target) ? target : null), rng.nextInt(20) - 10);
        engine.bodies.pose(m, "leap", 40);
        dash(s, from, d, run(from, d, a.length()), a.width(), 0, 26, 1.3, () -> {
            spikes(at(), 3, 1.8);
            sound(at(), "minecraft:block.glass.break", 1, 1.2);
            later(4, () -> dart(a, s, target, left - 1));
        });
    }
}
