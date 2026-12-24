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
 * Hessa's cradles. One at a time grows restless; a player beside it rocks it back to sleep. Left alone, the ember child
 * climbs out and crawls to her, and warms her a little when it arrives. It can still be hushed on the way.
 */
final class HessaRule extends Rule {

    private static final int CRADLES = 4, RESTLESS = 11 * 20;
    private static final double HUSH = 2.6, CRAWL = 0.085, WARMTH = 0.03;

    private final List<Props.Prop> cradles = new ArrayList<>();
    private Props.Prop waking, child;
    private long wokeAt, nextWake;

    HessaRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        end();
        for (Location l : ring(CRADLES, Math.min(11, m.boss.spec.arenaRadius() * 0.36), 45)) cradles.add(prop("mob_body/prop_cradle", l, 2, 2, 0));
        nextWake = now + 10 * 20;
    }

    @Override
    public void end() {
        cradles.clear();
        waking = child = null;
    }

    @Override
    public void tick() {
        if (child != null) {
            crawl();
            return;
        }
        if (waking == null) {
            if (now < nextWake || cradles.isEmpty()) return;
            waking = cradles.get(rng.nextInt(cradles.size()));
            waking.state = 0;
            wokeAt = now;
            sound(waking.at(), "minecraft:block.chain.step", 1.2, 0.7);
            return;
        }
        double k = Math.clamp((now - wokeAt) / (double) RESTLESS, 0, 1);
        if (now % 8 == 0) {
            waking.pose(0, (now % 16 == 0 ? 1 : -1) * (6 + 24 * k), 0, 8);
            Telegraphs.puff(Particle.FLAME, waking.at().add(0, 1.2, 0), 1 + (int) (5 * k), 0.3, 0.01);
            if (now % 24 == 0) sound(waking.at(), "minecraft:block.chain.step", 0.8 + k, 0.7 + 0.6 * k);
        }
        if (!players(waking.at(), HUSH).isEmpty() && ++waking.state >= 24) {
            waking.pose(0, 0, 0, 10);
            hushed(waking.at());
            waking = null;
        } else if (k >= 1) {
            waking.pose(0, 0, 0, 6);
            child = prop("mob_body/prop_ember_child", waking.at(), 2, 2, 0);
            waking = null;
        }
    }

    private void crawl() {
        if (!child.alive()) {
            child = null;
            return;
        }
        Location at = child.at();
        if (!players(at, HUSH - 0.6).isEmpty()) {
            hushed(at);
            child.remove();
            child = null;
            return;
        }
        double left = flat(at, at());
        if (left < 2.4) {
            engine.rt.combat.heal(m, m, m.maxHealth() * WARMTH, false);
            Telegraphs.puff(Particle.FLAME, at.add(0, 1, 0), 30, 0.6, 0.05);
            child.remove();
            child = null;
            nextWake = now + 14 * 20;
            return;
        }
        if (now % 5 == 0) {
            Vector d = to(at).multiply(-1);
            child.move(floor(step(at, d, CRAWL * 5)), 5);
            child.pose(Math.toDegrees(Math.atan2(d.getX(), -d.getZ())), now % 10 == 0 ? 6 : -6, 0, 5);
            Telegraphs.puff(Particle.FLAME, at.add(0, 0.6, 0), 2, 0.2, 0.01);
        }
    }

    /** A child that sleeps again takes some of her fire along: the next cradle stays quiet for longer. */
    private void hushed(Location at) {
        nextWake = now + 18 * 20;
        sound(at, "minecraft:block.amethyst_block.chime", 1.2, 0.8);
        Telegraphs.puff(Particle.SMOKE, at.clone().add(0, 0.8, 0), 14, 0.3, 0.02);
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "ladle" -> ladle(a, s, target);
            case "embers" -> embers(a, s, target);
            default -> swaddle(a, s, target);
        };
    }

    /** Lye thrown in a fan: three rows, the near one first. It stays on the ground for a while. */
    private int ladle(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        swing(0, 30);
        for (int row = 0; row < 3; row++) {
            for (int i = 0; i <= row; i++) {
                double ang = row == 0 ? 0 : -24 * row / 2.0 + 24.0 * i;
                Location l = floor(step(c, turn(f, ang), 4 + 3.6 * row));
                disc(s, l, a.radius(), 0.0, row * 6, 30, h -> engine.hazards.place(s.scaled(0.22), l,
                        new gg.resona.mob.ability.Hazards.Spec(a.radius() * 0.85, 2.5, a.duration(), 10, Particle.SMOKE), now));
            }
        }
        return 40;
    }

    /** Sparks shaken from the brazier drift down; two that fall close together flare up as one. */
    private int embers(AbilityDef a, Strike s, Player target) {
        List<Location> fall = new ArrayList<>();
        List<Player> all = fighters(target);
        int n = Math.max(4, a.count());
        for (int i = 0; i < n; i++) {
            Location base = i < all.size() * 2 && !all.isEmpty() ? all.get(i % all.size()).getLocation() : at();
            fall.add(floor(step(base, turn(new Vector(0, 0, 1), rng.nextInt(360)), i < all.size() ? 0.5 : 2.5 + rng.nextDouble() * 7)));
        }
        swing(0, 20);
        for (int i = 0; i < n; i++) {
            Location l = fall.get(i);
            boolean pair = false;
            for (int j = 0; j < n; j++) pair |= j != i && flat(l, fall.get(j)) < 2.8;
            disc(s, l, pair ? a.radius() * 1.6 : a.radius(), 8 + i * 5, 46);
            later(8 + i * 5, () -> {
                Props.Prop e = prop("mob/orb_fire", l.clone().add(0, 9, 0), 0.9, 0, 50);
                later(1, () -> e.move(l.clone().add(0, 0.3, 0), 44));
            });
        }
        return 30;
    }

    /** The great arms close on one spot. Whoever is still there is held; friends nearby cut it short. */
    private int swaddle(AbilityDef a, Strike s, Player target) {
        if (target == null) return 4;
        Location l = floor(target.getLocation());
        swing(0, 34);
        disc(s, l, a.radius(), 0, 0, 34, hit -> {
            int alone = fighters(null).size() <= 1 ? 24 : 50;
            for (Player p : hit) hold(p, l, alone);
        });
        return 40;
    }

    private void hold(Player p, Location l, int ticks) {
        for (int t = 0; t < ticks; t += 2) {
            later(t, () -> {
                if (!engine.validTarget(p)) return;
                for (Player o : players(l, 3)) if (o != p) return;      // a friend beside them has pulled the cloth away
                p.setVelocity(new Vector(0, Math.min(0, p.getVelocity().getY()), 0));
            });
        }
    }
}
