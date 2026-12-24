package gg.resona.mob.rule;

import gg.resona.mob.ability.AbilityRunner;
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

import java.util.UUID;

/**
 * The Catcher strikes only with the hand that is not holding its heap of stones, and the heap changes hands every time it
 * is thrown and caught. From the second phase the hands walk off on their own fingers and go on throwing the heap to each
 * other, over whoever stands between them; break one and nobody catches: the heap comes down on the body.
 */
final class CatcherRule extends Rule {

    static final int AWAY = 40 * 20;
    static final double BREAK = 0.07, FALLS = 0.03, OVERHEAD = 3.2;

    private static final class Hand {
        final ActiveMob mob;
        final int side;
        double lost;
        long next;
        int turn;

        Hand(ActiveMob mob, int side, long next) {
            this.mob = mob;
            this.side = side;
            this.next = next;
        }
    }

    /** The hand under the heap: 1 right, -1 left, 0 while nobody holds it. */
    private int side;
    private boolean running;
    private Hand palm, fist, holder;
    private Props.Prop heap;
    private boolean flying;
    private long backAt, pass, pull;
    private Strike blow;

    CatcherRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        hold(rng.nextBoolean() ? 1 : -1);
        say("mob.rule.catcher_free");
    }

    @Override
    public void end() {
        join();
        running = false;
        if (m.isAlive()) engine.bodies.wear(m, null);
        side = 0;
    }

    @Override
    public void phase(int index) {
        running = false;
        join();
        if (index == 0) return;
        side = 0;
        engine.bodies.wear(m, null);
    }

    @Override
    public boolean drives() {
        return running || palm != null;
    }

    private void hold(int hand) {
        side = hand;
        engine.rt.mobs.find(hand > 0 ? "pit_catcher_right" : "pit_catcher_left").ifPresent(d -> engine.bodies.wear(m, d.body()));
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives()) return 0;
        Strike s = strike(a);
        return switch (script) {
            case "slam" -> slam(a, s, target);
            case "apart" -> apart(s);
            default -> side == 0 ? pebbles(s, target) : toss(a, s, target);
        };
    }

    // ------------------------------------------------------------------ whole

    /** The empty hand comes down on its half; without the heap both do, one after the other. */
    private int slam(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        int first = side == 0 ? (rng.nextBoolean() ? 1 : -1) : -side, n = side == 0 ? 2 : 1, warn = 38;
        for (int i = 0; i < n; i++) {
            Vector out = turn(f, (i == 0 ? first : -first) * 90);
            int wait = i * 32;
            Location c = at();
            swing(wait, warn);
            lane(s, c, out, a.radius(), a.radius(), wait, warn, hit -> {
                dust(step(step(c, f, 3.4), out, 1.6), 60, 2);
                for (int j = 0; j < 40; j++) dust(step(step(c, out, rng.nextDouble() * a.radius()), f, (rng.nextDouble() * 2 - 1) * a.radius()), 3, 0.3);
                sound(c, "minecraft:entity.generic.explode", 1.4, 0.5);
            });
        }
        return warn + (n - 1) * 32 + 8;
    }

    private void dust(Location l, int n, double r) {
        l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 0.4, 0), n, r, 0.3, r, 0, Material.ANDESITE.createBlockData());
    }

    /** Up goes the heap, and it runs to be under it with the other hand. */
    private int toss(AbilityDef a, Strike s, Player target) {
        if (target == null) return 4;
        int to = -side, fall = 58;
        Location from = at(), c = floor(target.getLocation());
        Vector d = to(c);
        double way = Math.max(0, flat(from, c) - 1);
        running = true;
        side = 0;
        engine.bodies.cast(m, fall + 2);
        Location up = step(from, turn(facing(target), -90 * to), 1.8).add(0, 5.8, 0);
        heap = prop("mob_body/prop_tally_heap", up, 2, 2, 100);
        Props.Prop h = heap;
        fly(h, up, c.clone().add(0, 0.2, 0), 11, fall);
        sound(from, "minecraft:entity.iron_golem.attack", 1.8, 0.5);
        disc(s, c, a.radius(), 0, 0, fall, hit -> {
            dust(c, 120, a.radius() * 0.5);
            sound(c, "minecraft:entity.generic.explode", 1.8, 0.5);
            h.remove();
            heap = null;
            running = false;
            hold(to);
        });
        if (way > 3) dash(s.scaled(0.6), from, d, reach(from, d, way), 2.2, 4, 34, 1.1, null);
        return fall + 10;
    }

    /** In an arc from one place to another. */
    private void fly(Props.Prop p, Location a, Location b, double high, int ticks) {
        for (int t = 2; t <= ticks; t += 2) {
            double k = t / (double) ticks;
            later(t - 1, () -> {
                if (!p.alive()) return;
                p.move(new Location(a.getWorld(), a.getX() + (b.getX() - a.getX()) * k,
                        a.getY() + (b.getY() - a.getY()) * k + high * 4 * k * (1 - k), a.getZ() + (b.getZ() - a.getZ()) * k), 2);
            });
        }
    }

    /** What is left in the cracks of its empty palms. */
    private int pebbles(Strike s, Player target) {
        engine.bodies.cast(m, 34);
        for (Player p : fighters(target)) {
            for (int i = 0; i < 3; i++) {
                Location c = i == 0 ? floor(p.getLocation()) : floor(step(p.getLocation(), turn(new Vector(0, 0, 1), rng.nextInt(360)), 3 + rng.nextDouble() * 4));
                int wait = i * 12;
                Location up = at().add(0, 6, 0);
                later(wait, () -> {
                    Props.Prop q = prop("mob_body/prop_tally_stone", up, 2, 2, 60);
                    q.pose(rng.nextInt(360), 0, 0, 0);
                    fly(q, up, c, 5, 36);
                });
                disc(s.scaled(0.55), c, 2.6, 0, wait, 36, hit -> {
                    dust(c, 30, 1);
                    sound(c, "minecraft:block.stone.break", 1.6, 0.6);
                });
            }
        }
        return 40;
    }

    // ------------------------------------------------------------------ apart

    private int apart(Strike s) {
        blow = s;
        Location c = at();
        Vector f = facing(m.target);
        palm = send("pit_catcher_palm", -1, step(c, turn(f, -90), 5));
        fist = send("pit_catcher_fist", 1, step(c, turn(f, 90), 5));
        if (palm == null || fist == null) {
            join();
            return 0;
        }
        holder = palm;
        heap = prop("mob_body/prop_tally_heap", palm.mob.entity.getLocation().add(0, OVERHEAD, 0), 2, 2, 0);
        backAt = now + AWAY;
        pass = now + 100;
        pull = now + 160;
        engine.rt.mobs.find("pit_catcher_stump").ifPresent(d -> engine.bodies.wear(m, d.body()));
        dust(c, 80, 2);
        sound(c, "minecraft:block.anvil.land", 1.4, 0.5);
        say("mob.rule.catcher_apart");
        return 0;
    }

    private Hand send(String id, int which, Location l) {
        ActiveMob b = engine.spawnMinion(m, id, floor(l), "hands");
        if (b == null) return null;
        if (m.target != null) engine.brain.engage(b, m.target);
        return new Hand(b, which, now + 50 + (which > 0 ? 0 : 40));
    }

    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        body.setHealth(body.maxHealth());
        share(player, amount);
        Hand h = palm != null && palm.mob == body ? palm : fist != null && fist.mob == body ? fist : null;
        if (h == null) return;
        h.lost += amount;
        if (h.lost < m.maxHealth() * BREAK) return;
        // nobody left to catch
        Location c = at();
        share(player, m.maxHealth() * FALLS);
        dust(c.clone().add(0, 2, 0), 160, 2);
        sound(c, "minecraft:entity.generic.explode", 2, 0.6);
        sound(c, "minecraft:entity.iron_golem.death", 1.6, 0.5);
        say("mob.rule.catcher_dropped");
        join();
    }

    private void join() {
        engine.blows.clear(m.uuid);
        for (Hand h : new Hand[]{palm, fist}) {
            if (h == null) continue;
            Telegraphs.puff(Particle.CLOUD, h.mob.entity.getLocation().add(0, 1.5, 0), 30, 1, 0.05);
            engine.despawn(h.mob);
        }
        if (heap != null) heap.remove();
        heap = null;
        flying = false;
        boolean was = palm != null || fist != null;
        palm = fist = holder = null;
        if (was && m.isAlive()) engine.bodies.wear(m, null);
    }

    @Override
    public void tick() {
        if (palm == null) return;
        if (now >= backAt || !palm.mob.isAlive() || !fist.mob.isAlive() || palm.mob.removed || fist.mob.removed) {
            join();
            return;
        }
        m.entity.getPathfinder().stopPathfinding();
        if (!flying && heap != null && now % 2 == 0) heap.move(holder.mob.entity.getLocation().add(0, OVERHEAD, 0), 3);
        if (!flying && now >= pass) pass();
        if (now >= pull) pull();
        act(fist);
        act(palm);
    }

    /** The heap goes over to the other hand; the ground under its way is struck. */
    private void pass() {
        Hand from = holder, to = holder == palm ? fist : palm;
        Location a = from.mob.entity.getLocation(), b = to.mob.entity.getLocation();
        double len = flat(a, b);
        pass = now + (phase() > 1 ? 90 : 120);
        if (len < 3) return;
        flying = true;
        from.next = Math.max(from.next, now + 45);
        to.next = Math.max(to.next, now + 90);                         // hands full: it does nothing else for a while
        for (Hand h : new Hand[]{from, to}) {
            h.mob.entity.getPathfinder().stopPathfinding();
            h.mob.entity.setVelocity(new Vector());
        }
        engine.bodies.attack(from.mob, 22, 8);
        engine.bodies.cast(to.mob, 44);
        Vector d = AbilityRunner.horizontal(b.toVector().subtract(a.toVector()));
        Props.Prop h = heap;
        later(20, () -> {
            fly(h, a.clone().add(0, OVERHEAD, 0), b.clone().add(0, OVERHEAD, 0), 1.5, 18);
            sound(a, "minecraft:entity.iron_golem.attack", 1.6, 0.5);
        });
        lane(blow.scaled(0.8), a, d, len, 1.9, 0, 36, hit -> {
            for (double k = 1; k < len; k += 1.2) dust(step(a, d, k), 6, 0.6);
            sound(b, "minecraft:block.anvil.land", 1.2, 0.5);
            holder = to;
            flying = false;
        });
    }

    /** The mouth in its middle breathes in, then out. */
    private void pull() {
        pull = now + 220;
        Location c = at();
        engine.bodies.cast(m, 56);
        sound(c, "minecraft:entity.warden.sniff", 2, 0.5);
        for (int t = 0; t < 44; t += 2) {
            later(t, () -> {
                for (Player p : players(c, 16)) {
                    if (flat(p.getLocation(), c) < 2.5) continue;
                    p.setVelocity(p.getVelocity().add(AbilityRunner.horizontal(c.toVector().subtract(p.getLocation().toVector())).multiply(0.055)));
                }
                Location l = step(c, turn(new Vector(0, 0, 1), rng.nextInt(360)), 7).add(0, 1.4, 0);
                Vector in = c.toVector().subtract(l.toVector()).setY(0.4);
                l.getWorld().spawnParticle(Particle.CLOUD, l, 0, in.getX(), in.getY(), in.getZ(), 0.09);
            });
        }
        disc(blow.scaled(1.2), c, 5.5, 0, 14, 42, hit -> {
            Telegraphs.puff(Particle.CLOUD, c.clone().add(0, 1.5, 0), 60, 2, 0.2);
            sound(c, "minecraft:entity.ravager.roar", 1.6, 0.6);
        });
    }

    private void act(Hand h) {
        if (now < h.next || h.mob.target == null || !engine.validTarget(h.mob.target)) return;
        if (h == holder && flying) return;
        Location a = h.mob.entity.getLocation(), t = h.mob.target.getLocation();
        if (flat(a, t) > 14) return;
        Vector d = AbilityRunner.horizontal(t.toVector().subtract(a.toVector()));
        if (h == palm) {                                              // it cups the ground over someone
            engine.bodies.attack(h.mob, 34, 10);
            Location c = floor(step(a, d, Math.min(flat(a, t), 6)));
            disc(blow.scaled(0.7), c, 3, 0, 0, 34, hit -> {
                dust(c, 40, 1.5);
                sound(c, "minecraft:entity.iron_golem.step", 2, 0.5);
            });
            h.next = now + 130;
            return;
        }
        switch (h.turn++ % 3) {
            case 0 -> {                                               // fist
                engine.bodies.attack(h.mob, 32, 10);
                Location c = floor(step(a, d, 2.5));
                disc(blow, c, 4, 0, 0, 32, hit -> {
                    dust(c, 70, 2);
                    sound(c, "minecraft:entity.generic.explode", 1.2, 0.7);
                });
            }
            case 1 -> {                                               // flick
                engine.bodies.attack(h.mob, 28, 8);
                double len = reach(a, d, 14);
                lane(blow.scaled(0.9), a, d, len, 1.1, 0, 28, hit -> {
                    for (double k = 1; k < len; k += 0.7) a.getWorld().spawnParticle(Particle.CRIT, step(a, d, k).add(0, 1, 0), 3, 0.1, 0.1, 0.1, 0.1);
                    sound(a, "minecraft:item.crossbow.shoot", 1.8, 0.5);
                });
            }
            default -> {                                              // edge of the hand, across
                engine.bodies.attack(h.mob, 34, 10);
                Vector across = turn(d, 90);
                lane(blow.scaled(0.9), step(step(a, d, 2.6), across, -6), across, 12, 2.4, 0, 34, hit -> sound(a, "minecraft:entity.player.attack.sweep", 1.8, 0.5));
            }
        }
        h.next = now + (phase() > 1 ? 65 : 85);
    }
}
