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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Chain Winch lays its chains out slack, then pulls them taut and turns with them: walk with a chain or jump over it.
 * The lever by its seat leans the way it will turn, and a blow on that side (its left) throws the lever over. Later the
 * chains part into a short and a long set that turn at different speeds.
 */
final class WinchRule extends Rule {

    static final double SEGMENT = 6, HEIGHT = 0.55, JUMP = 0.85;
    static final int SLACK = 38, TAUT = 6 * 20;

    /** One set of chains turning together. */
    private static final class Reel {
        final List<List<Props.Prop>> arms = new ArrayList<>();
        final double from, to, speed;
        double angle;

        Reel(double from, double to, double speed, double angle) {
            this.from = from;
            this.to = to;
            this.speed = speed;
            this.angle = angle;
        }
    }

    private final List<Reel> sets = new ArrayList<>();
    private final Map<UUID, Long> hit = new HashMap<>();
    private Props.Prop lever;
    private Strike blow;
    private int way = 1;
    private double pace;
    private long taut, slackAt, thrown;
    private Location hub;
    private float yaw;

    WinchRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        say("mob.rule.winch_lever");
    }

    @Override
    public void end() {
        reel();
    }

    @Override
    public void phase(int index) {
        reel();
    }

    @Override
    public boolean drives() {
        return !sets.isEmpty();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return script.equals("chains") ? chains(s, target) : hook(a, s, target);
    }

    private int chains(Strike s, Player target) {
        if (drives()) return 0;
        blow = s;
        hub = at();
        yaw = hub.getYaw();
        way = rng.nextBoolean() ? 1 : -1;
        pace = 0;
        hit.clear();
        double start = rng.nextInt(90);
        boolean two = phase() > 0;
        sets.add(new Reel(1.5, two ? SEGMENT + 1.5 : 2 * SEGMENT + 1.5, two ? 1.9 : 1.5, start));
        if (two) sets.add(new Reel(SEGMENT + 1.5, 2 * SEGMENT + 1.5, -1.05, start + 45));
        for (Reel c : sets) {
            for (int i = 0; i < 4; i++) {
                List<Props.Prop> arm = new ArrayList<>();
                for (double r = c.from; r < c.to - 0.1; r += SEGMENT) arm.add(prop("mob_body/prop_chain_line", hub, 2, 2, 0));
                c.arms.add(arm);
                lane(null, hub, spoke(c, i), c.to, 0.55, 0, SLACK, null);
            }
        }
        place(0, 0);
        lever = prop("mob_body/prop_lever", step(hub, turn(front(), -90), 2.3).add(0, 2.2, 0), 2, 2, 0);
        lean(0);
        taut = now + SLACK;
        slackAt = taut + (phase() > 1 ? TAUT + 40 : TAUT);
        engine.bodies.cast(m, SLACK + TAUT + 40);
        sound(hub, "minecraft:block.chain.place", 2, 0.5);
        return 0;
    }

    private Vector front() {
        double r = Math.toRadians(yaw);
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }

    private Vector spoke(Reel c, int i) {
        return turn(new Vector(0, 0, -1), c.angle + 90 * i);
    }

    private void place(double up, int ticks) {
        for (Reel c : sets) {
            for (int i = 0; i < c.arms.size(); i++) {
                Vector d = spoke(c, i);
                List<Props.Prop> arm = c.arms.get(i);
                for (int j = 0; j < arm.size(); j++) {
                    Props.Prop p = arm.get(j);
                    p.move(step(hub, d, c.from + SEGMENT * (j + 0.5)).add(0, 0.05 + up, 0), ticks);
                    p.pose(yaw(d), 0, 0, ticks);
                }
            }
        }
    }

    private void lean(int ticks) {
        if (lever != null) lever.pose(yaw(front()), way * 38, 0, ticks);
    }

    @Override
    public void tick() {
        if (sets.isEmpty()) return;
        m.entity.getPathfinder().stopPathfinding();
        m.entity.setVelocity(new Vector(0, Math.min(0, m.entity.getVelocity().getY()), 0));
        m.entity.setRotation(yaw, 0);
        if (now >= slackAt) {
            reel();
            return;
        }
        if (now < taut) {
            if (now % 6 == 0) arrows();
            return;
        }
        if (now == taut) {
            sound(hub, "minecraft:block.chain.break", 2, 0.5);
            sound(hub, "minecraft:entity.minecart.riding", 1.2, 0.6);
        }
        pace += Math.clamp(way - pace, -0.06, 0.06);                  // it takes a moment to turn the other way
        for (Reel c : sets) c.angle += c.speed * pace;
        if (now % 2 == 0) place(HEIGHT, 3);
        if (now % 8 == 0) arrows();
        if (now % 24 == 0) sound(hub, "minecraft:block.chain.step", 1.8, 0.5);
        for (Player p : players(hub, 2 * SEGMENT + 3)) {
            Location l = p.getLocation();
            if (l.getY() > hub.getY() + JUMP || l.getY() < hub.getY() - 2 || hit.getOrDefault(p.getUniqueId(), 0L) > now) continue;
            for (Reel c : sets) if (touches(c, l)) {
                hit.put(p.getUniqueId(), now + 24);
                blow.apply(engine.rt, p, hub);
                sound(l, "minecraft:block.chain.hit", 1.6, 0.6);
                break;
            }
        }
    }

    private boolean touches(Reel c, Location l) {
        double x = l.getX() - hub.getX(), z = l.getZ() - hub.getZ();
        for (int i = 0; i < 4; i++) {
            if (c.arms.get(i).isEmpty()) continue;
            Vector d = spoke(c, i);
            double along = x * d.getX() + z * d.getZ();
            if (along >= c.from && along <= c.to && Math.abs(x * d.getZ() - z * d.getX()) < 0.65) return true;
        }
        return false;
    }

    /** Sparks run round the way it is going to turn. */
    private void arrows() {
        for (int i = 0; i < 4; i++) {
            double a = 90 * i + (now % 40) * 2.25 * way;
            for (int k = 0; k < 3; k++) {
                Location l = step(hub, turn(new Vector(0, 0, -1), a - 6 * k * way), 4.5).add(0, 0.35, 0);
                l.getWorld().spawnParticle(k == 0 ? Particle.LAVA : Particle.FLAME, l, 1, 0, 0, 0, 0);
            }
        }
    }

    /** A blow from its left hand side finds the lever. */
    @Override
    public void struck(Player by, double amount) {
        if (sets.isEmpty() || now < thrown || now > slackAt - 15) return;
        double b = bearing(by.getLocation());
        if (b > -35 || b < -145) return;
        thrown = now + 50;
        way = -way;
        lean(5);
        Location l = step(hub, turn(front(), -90), 2.3).add(0, 3.2, 0);
        Telegraphs.puff(Particle.CRIT, l, 24, 0.3, 0.3);
        sound(l, "minecraft:block.lever.click", 2, 0.6);
        sound(l, "minecraft:block.anvil.land", 0.8, 1.2);
    }

    private void reel() {
        for (Reel c : sets) for (List<Props.Prop> arm : c.arms) for (Props.Prop p : arm) p.remove();
        if (!sets.isEmpty() && m.isAlive()) engine.bodies.cast(m, 1);
        sets.clear();
        if (lever != null) lever.remove();
        lever = null;
    }

    /** The crane hook comes down on someone, bites, and hauls whoever it caught toward the drum. */
    private int hook(AbilityDef a, Strike s, Player target) {
        List<Player> all = fighters(target);
        if (all.isEmpty()) return 4;
        swing(0, 38);
        int n = phase() > 0 ? Math.min(3, all.size() + 1) : 1;
        for (int i = 0; i < n; i++) {
            Location c = floor(all.get(i % all.size()).getLocation());
            if (i >= all.size()) c = floor(step(c, turn(new Vector(0, 0, 1), rng.nextInt(360)), 5));
            Location at = c, from = step(at(), facing(target), 1.8).add(0, 5, 0);
            int wait = i * 12;
            later(wait, () -> {
                Props.Prop h = prop("mob_body/prop_great_hook", from, 2, 2, 70);
                later(1, () -> h.move(at.clone().add(0, 7, 0), 18));
                later(30, () -> h.move(at, 7));
                later(44, () -> h.move(from, 12));
                later(57, h::remove);
            });
            disc(s, at, a.radius(), 0, wait, 38, hit -> {
                Telegraphs.puff(Particle.CRIT, at.clone().add(0, 0.6, 0), 40, 1, 0.4);
                sound(at, "minecraft:block.anvil.land", 1.4, 0.6);
                for (Player p : hit) {
                    Vector d = AbilityRunner.horizontal(at().toVector().subtract(p.getLocation().toVector()));
                    p.setVelocity(d.multiply(Math.min(1.5, flat(p.getLocation(), at()) * 0.16)).setY(0.35));
                }
            });
        }
        return 40 + (n - 1) * 12;
    }
}
