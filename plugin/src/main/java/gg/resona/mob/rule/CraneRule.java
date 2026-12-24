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
 * The Ferry Crane stands in water that shows what it is about to do: its image moves {@link #AHEAD} ticks before the
 * bird itself does, and only then is the ground marked, late. Once its eyes are open the image is turned round, left for
 * right, and the split runs before the thrust. Its lamp picks out a passenger, who owes a fare until they stand on a coin.
 */
final class CraneRule extends Rule {

    static final int AHEAD = 32, SHORT = 20, OWED = 9 * 20;

    private Player debtor;
    private long due;
    private Strike debt;
    private final List<Props.Prop> coins = new ArrayList<>();
    private boolean told, toldBack;

    CraneRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void end() {
        settle();
    }

    @Override
    public void phase(int index) {
        settle();
        if (index > 0 && !toldBack) {
            toldBack = true;
            say("mob.rule.crane_turned");
        }
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (!told) {
            told = true;
            say("mob.rule.crane_mirror");
        }
        Strike s = strike(a);
        return switch (script) {
            case "wing" -> wing(a, s, target);
            case "fare" -> fare(s, target);
            default -> lance(a, s, target);
        };
    }

    /** The image on the water, feet to feet with the bird. */
    private void image(String what, Vector f, int delay, int life) {
        Location c = at();
        later(delay, () -> {
            Props.Prop p = prop("mob_body/prop_shade_" + what, c.clone().add(0, 0.06, 0), 0.6, 0.6, life);
            p.pose(yaw(f), 0, 0, 0);
            later(1, () -> grow(p, f));
            sound(c, "minecraft:block.water.ambient", 1.6, 0.6);
            sound(c, "minecraft:entity.fishing_bobber.splash", 0.8, 0.5);
        });
        for (int t = 0; t < 24; t += 8) {
            later(delay + t, () -> {
                for (int i = 0; i < 20; i++) c.getWorld().spawnParticle(Particle.SPLASH, step(c, turn(f, 18 * i), 4.6), 2, 0.2, 0, 0.2, 0);
            });
        }
    }

    private void grow(Props.Prop p, Vector f) {
        p.size(4.4);
        p.pose(yaw(f), 0, 0, 6);
    }

    /** Along the beak, then along both sides of it: whoever stood out of the first has to step into where it was. */
    private int lance(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        boolean back = phase() > 0;
        double len = Math.max(8, reach(c, f, a.length()));
        image("lance", f, 0, AHEAD + SHORT + 4);
        int first = AHEAD, second = AHEAD + 16;
        swing(AHEAD - 8, SHORT + 8);
        thrust(s, c, f, len, a.width(), back ? second : first);
        for (int k = -1; k <= 1; k += 2) {
            Location from = step(c, turn(f, 90 * k), a.width() * 2 + 1.5);
            split(s.scaled(0.75), from, f, len, a.width() + 0.9, back ? first : second);
        }
        return second + SHORT + 4;
    }

    private void thrust(Strike s, Location c, Vector f, double len, double half, int delay) {
        lane(s, c, f, len, half, delay, SHORT, hit -> {
            for (double k = 1; k < len; k += 0.8) c.getWorld().spawnParticle(Particle.CLOUD, step(c, f, k).add(0, 1, 0), 1, 0.1, 0.1, 0.1, 0.01);
            sound(c, "minecraft:item.trident.throw", 1.8, 0.5);
        });
    }

    private void split(Strike s, Location c, Vector f, double len, double half, int delay) {
        lane(s, c, f, len, half, delay, SHORT, hit -> {
            for (double k = 1; k < len; k += 0.6) c.getWorld().spawnParticle(Particle.SPLASH, step(c, f, k).add(0, 0.6, 0), 8, 0.4, 0.5, 0.4, 0.1);
            sound(step(c, f, len / 2), "minecraft:entity.generic.splash", 1.6, 0.6);
        });
    }

    /** One wing comes down over its half of the water. */
    private int wing(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        int n = phase() > 1 ? 2 : 1;
        boolean right = rng.nextBoolean();
        for (int i = 0; i < n; i++) {
            boolean r = right ^ i > 0;
            int wait = i * 30;
            Location c = at();
            image(r == phase() > 0 ? "left" : "right", f, wait, AHEAD + SHORT + 2);
            Vector side = turn(f, r ? 90 : -90);
            later(wait + AHEAD - 4, () -> engine.bodies.cast(m, SHORT + 8));
            lane(s, c, side, a.radius(), a.radius(), wait + AHEAD, SHORT + 2, hit -> {
                for (int j = 0; j < 90; j++) {
                    Location l = step(step(c, side, rng.nextDouble() * a.radius()), f, (rng.nextDouble() * 2 - 1) * a.radius());
                    l.getWorld().spawnParticle(j % 3 == 0 && phase() > 0 ? Particle.FLAME : Particle.SPLASH, l.add(0, 0.4, 0), 3, 0.4, 0.3, 0.4, 0.02);
                }
                sound(c, "minecraft:entity.ender_dragon.flap", 1.8, 0.6);
            });
        }
        return AHEAD + SHORT + (n - 1) * 30 + 6;
    }

    private int fare(Strike s, Player target) {
        List<Player> all = fighters(target);
        if (all.isEmpty() || debtor != null) return 4;
        debtor = all.get(rng.nextInt(all.size()));
        debt = s;
        due = now + OWED;
        double start = rng.nextInt(360);
        for (int i = 0; i < 3; i++) {
            Location l = floor(step(debtor.getLocation(), turn(new Vector(0, 0, 1), start + 120 * i), 6 + rng.nextInt(4)));
            coins.add(prop("mob_body/prop_fare", l, 2, 2, 0));
        }
        gg.resona.core.text.Messages.send(debtor, "mob.rule.crane_fare");
        sound(debtor.getLocation(), "minecraft:block.bell.use", 1.2, 0.7);
        engine.bodies.cast(m, 20);
        return 20;
    }

    @Override
    public void tick() {
        if (debtor == null) return;
        if (!engine.validTarget(debtor) || !debtor.getWorld().equals(m.entity.getWorld())) {
            settle();
            return;
        }
        Location l = debtor.getLocation();
        if (now % 3 == 0) {
            l.getWorld().spawnParticle(Particle.SMALL_FLAME, l.clone().add(0, 2.5, 0), 2, 0.1, 0.1, 0.1, 0);
            double t = now * 0.2;
            l.getWorld().spawnParticle(Particle.END_ROD, l.clone().add(Math.cos(t) * 0.8, 0.3, Math.sin(t) * 0.8), 1, 0, 0, 0, 0);
        }
        if (now % 10 == 0) for (Props.Prop c : coins) c.pose(now * 6, 0, 0.15 + 0.1 * Math.sin(now * 0.3), 10);
        long left = due - now;
        if (left > 0 && left < 60 && left % 20 == 0) sound(l, "minecraft:block.bell.use", 0.9, 1.2);
        for (Props.Prop c : coins) {
            if (flat(c.at(), l) > 1.3 || Math.abs(c.at().getY() - l.getY()) > 2) continue;
            Telegraphs.puff(Particle.WAX_ON, c.at().add(0, 0.8, 0), 20, 0.6, 0.1);
            sound(l, "minecraft:entity.experience_orb.pickup", 1.2, 0.7);
            settle();
            return;
        }
        if (left > 0) return;
        debt.apply(engine.rt, debtor, l);
        Telegraphs.puff(Particle.LAVA, l.clone().add(0, 1, 0), 16, 0.4, 0.1);
        sound(l, "minecraft:entity.blaze.shoot", 1.2, 0.6);
        settle();
    }

    private void settle() {
        debtor = null;
        for (Props.Prop c : coins) c.remove();
        coins.clear();
    }
}
