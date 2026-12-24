package gg.resona.mob.rule;

import gg.resona.combat.Element;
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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What Velkar's own body does; the hush, its bells and the calling of names belong to {@code VelkarEncounter}. First his
 * two bronze hands fight apart from him, one falling while the other sweeps the way out, and a hand stuck in the floor can
 * be rung. Then shards of his bell stand in the floor, and beside one the hush does not reach. Last he is heard: he plays
 * a few tolls and then strikes them in the order he played them.
 */
final class VelkarRule extends Rule {

    static final int WARN = 40, STUCK = 90, DOWN = 26 * 20, KNOCKS = 3, BEAT = 26;
    static final double NEAR = 8, SHELTER = 3;

    private static final class Hand {
        final int side;
        Props.Prop prop;
        ActiveMob body;
        int knocks;
        long next, heard, downUntil;

        Hand(int side) {
            this.side = side;
        }
    }

    private final Hand[] hands = {new Hand(1), new Hand(-1)};
    private final List<Props.Prop> shards = new ArrayList<>();
    private boolean apart;
    private long pealUntil;
    private int peal;

    VelkarRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void end() {
        gather();
        for (Props.Prop p : shards) p.remove();
        shards.clear();
        pealUntil = 0;
        for (Hand h : hands) h.downUntil = 0;
    }

    @Override
    public void phase(int index) {
        gather();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "hands" -> phase() == 0 ? hands(s, target) : 0;
            case "shards" -> shards(s, target);
            default -> peal(s);
        };
    }

    // ------------------------------------------------------------------ the hands

    private int hands(Strike s, Player target) {
        if (apart || target == null) return 0;
        Hand first = rng.nextBoolean() ? hands[0] : hands[1], other = first == hands[0] ? hands[1] : hands[0];
        if (now < first.downUntil) {
            Hand t = first;
            first = other;
            other = t;
        }
        if (now < first.downUntil) return 0;
        apart = true;
        engine.rt.mobs.find("velkar_handless").ifPresent(d -> engine.bodies.wear(m, d.body()));
        engine.bodies.cast(m, WARN);
        for (Hand h : hands) if (now >= h.downUntil) h.prop = hang(h);
        fall(first, s, target);
        if (now >= other.downUntil) sweep(other, s.scaled(0.8), target);
        say("mob.rule.king_hands");
        return 20;
    }

    /** Beside his shoulder, where it hung. */
    private Location perch(Hand h) {
        return step(at(), turn(AbilityRunner.horizontal(at().getDirection()), 90 * h.side), 3).add(0, 5.4, 0);
    }

    private Props.Prop hang(Hand h) {
        Props.Prop p = prop(h.side > 0 ? "mob_body/prop_king_hand_r" : "mob_body/prop_king_hand_l", perch(h), 2, 2, 0);
        p.pose(yaw(facing(m.target)), 0, 0, 0);
        return p;
    }

    /** One hand goes up over someone and comes down flat, and there it sticks. */
    private void fall(Hand h, Strike s, Player target) {
        Location c = floor(target.getLocation());
        Vector d = to(c);
        double turn = yaw(d);
        Props.Prop p = h.prop;
        h.knocks = 0;
        h.next = now + WARN + STUCK;
        later(1, () -> {
            p.move(c.clone().add(0, 5.5, 0), 22);
            p.pose(turn, -80, 0, 20);
        });
        later(WARN - 6, () -> p.move(c.clone().add(0, -1.3, 0), 6));
        sound(c, "minecraft:entity.warden.tendril_clicks", 1.6, 0.5);
        disc(s, c, 3.4, 0, 0, WARN, hit -> {
            sound(c, "minecraft:block.bell.use", 1.6, 0.5);
            sound(c, "minecraft:block.anvil.land", 1.4, 0.4);
            c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.3, 0), 90, 1.8, 0.2, 1.8, 0, Material.SMOOTH_BASALT.createBlockData());
            if (!p.alive()) return;
            h.body = engine.spawnMinion(m, "velkar_hand", c, "hands");
            if (h.body == null) return;
            h.body.entity.setInvisible(true);
            h.body.entity.setAI(false);
            h.body.entity.setSilent(true);
            h.body.entity.setCollidable(false);
            h.body.nextAttackTick = Long.MAX_VALUE / 4;
        });
    }

    /** The other stands up on its edge and sweeps a strip across the way out. */
    private void sweep(Hand h, Strike s, Player target) {
        Vector d = facing(target), across = turn(d, -90 * h.side);
        Location mid = floor(step(target.getLocation(), d, 4.5)), from = step(mid, across, -8);
        from.setY(mid.getY());
        Props.Prop p = h.prop;
        later(1, () -> {
            p.move(from, 26);
            p.pose(yaw(across), 0, 0, 24);
        });
        lane(s, from, across, 16, 1.9, 0, WARN + 12, hit -> sound(mid, "minecraft:entity.breeze.wind_burst", 1.4, 0.5));
        for (int t = 0; t < 12; t += 2) {
            double k = (t + 2) / 12.0 * 16;
            later(WARN + 6 + t, () -> {
                p.move(step(from, across, k), 2);
                Telegraphs.puff(Particle.CLOUD, step(from, across, k), 6, 0.8, 0.02);
            });
        }
        h.next = now + WARN + 40;
    }

    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        body.setHealth(body.maxHealth());
        share(player, amount);
        for (Hand h : hands) {
            if (h.body != body || now < h.downUntil) continue;
            if (now < h.heard) return;
            h.heard = now + 7;
            h.knocks++;
            Location c = body.entity.getLocation();
            sound(c, "minecraft:block.bell.use", 1.4, 0.6 + 0.2 * h.knocks);
            c.getWorld().spawnParticle(Particle.WAX_ON, c.clone().add(0, 0.8, 0), 14, 1.2, 0.4, 1.2, 0.4);
            if (h.knocks < KNOCKS) return;
            sound(c, "minecraft:block.bell.resonate", 2, 0.8);
            Telegraphs.puff(Particle.END_ROD, c.clone().add(0, 1, 0), 30, 1.2, 0.08);
            h.downUntil = now + DOWN;
            h.next = now + 60;
            say("mob.rule.king_hand_rang");
        }
    }

    private void gather() {
        for (Hand h : hands) {
            if (h.body != null) engine.despawn(h.body);
            if (h.prop != null) h.prop.remove();
            h.body = null;
            h.prop = null;
        }
        if (!apart) return;
        apart = false;
        if (m.isAlive()) engine.bodies.wear(m, null);
    }

    // ------------------------------------------------------------------ the shards

    private int shards(Strike s, Player target) {
        List<Player> all = fighters(target);
        if (all.isEmpty() || shards.size() >= 4) return 0;
        engine.bodies.cast(m, WARN);
        for (int i = 0; i < 2; i++) {
            Location near = all.get(i % all.size()).getLocation();
            Location c = floor(step(near, turn(new Vector(0, 0, 1), rng.nextInt(360)), i == 0 ? 0 : 6));
            disc(s, c, 2.6, 0, i * 12, WARN, hit -> {
                sound(c, "minecraft:item.trident.thunder", 0.8, 1.4);
                sound(c, "minecraft:block.bell.use", 1.2, 0.8);
            });
            later(i * 12 + WARN - 8, () -> {
                Props.Prop p = prop("mob_body/prop_bell_shard", c.clone().add(0, 9, 0), 2, 2, 0);
                p.pose(yaw(to(c)), 0, 0, 0);
                later(1, () -> p.move(c, 7));
                shards.add(p);
            });
        }
        say("mob.rule.king_shards");
        return WARN;
    }

    /** Beside a shard the hush does not hold; every second of it costs the shard. */
    private void shelter() {
        shards.removeIf(p -> !p.alive());
        for (Props.Prop p : List.copyOf(shards)) {
            Location c = p.at();
            if (now % 20 == 0) {
                for (int k = 0; k < 16; k++) c.getWorld().spawnParticle(Particle.END_ROD, step(c, turn(new Vector(0, 0, 1), 22.5 * k), SHELTER).add(0, 0.15, 0), 1, 0, 0, 0, 0);
            }
            boolean used = false;
            for (Player q : players(c, SHELTER)) if (engine.rt.combat.removeEffect(q, "silence")) used = true;
            if (used) p.state++;
            if (p.state < 9) continue;
            c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 1.4, 0), 90, 0.8, 1, 0.8, 0, Material.WAXED_EXPOSED_COPPER.createBlockData());
            sound(c, "minecraft:block.copper.break", 1.8, 0.5);
            p.remove();
            shards.remove(p);
        }
    }

    // ------------------------------------------------------------------ the peal

    /** Low tolls are the floor round him, high ones all the rest: first he plays them, then he strikes them. */
    private int peal(Strike s) {
        int n = 4, id = ++peal;
        boolean[] low = new boolean[n];
        for (int i = 0; i < n; i++) low[i] = i > 1 && low[i - 1] == low[i - 2] ? !low[i - 1] : rng.nextBoolean();
        Location c = at();
        double far = m.boss.spec.arenaRadius() + 4;
        say("mob.rule.king_peal");
        engine.bodies.cast(m, n * 16);
        for (int i = 0; i < n; i++) {
            boolean in = low[i];
            later(16 * i + 6, () -> {
                if (id != peal || now >= pealUntil) return;
                toll(c, in);
                double r = in ? NEAR - 1.5 : NEAR + 2.5;
                for (int k = 0; k < 48; k++) c.getWorld().spawnParticle(in ? Particle.SOUL_FIRE_FLAME : Particle.END_ROD, step(c, turn(new Vector(0, 0, 1), 7.5 * k), r).add(0, 0.4, 0), 2, 0.1, 0.5, 0.1, 0);
            });
        }
        int start = 16 * n + 14;
        for (int i = 0; i < n; i++) {
            boolean in = low[i];
            int at = start + BEAT * i;
            later(at, () -> {
                if (id != peal || now >= pealUntil) return;
                engine.bodies.attack(m, BEAT - 4, 4);
                if (in) disc(as(s, Element.VOID), c, NEAR, 0, 0, BEAT - 4, hit -> toll(c, true));
                else disc(as(s, Element.VOID), c, far, NEAR, 0, BEAT - 4, hit -> toll(c, false));
            });
        }
        pealUntil = now + start + BEAT * n + 4;
        return start + BEAT * n;
    }

    private void toll(Location c, boolean low) {
        sound(c, "minecraft:block.bell.use", 2.6, low ? 0.5 : 1.3);
        sound(c, low ? "minecraft:block.note_block.basedrum" : "minecraft:block.note_block.chime", 2, low ? 0.6 : 1.4);
    }

    @Override
    public void tick() {
        shelter();
        if (now < pealUntil && engine.rt.combat.hasEffect(m.entity, "stun")) {          // the lit bell has rung into it
            pealUntil = 0;
            engine.blows.clear(m.uuid);
            say("mob.rule.king_peal_cut");
        }
        if (!apart) return;
        boolean out = false;
        for (Hand h : hands) {
            if (h.prop == null) continue;
            if (now < h.next) {
                out = true;
                continue;
            }
            if (h.body != null) engine.despawn(h.body);
            h.body = null;
            Props.Prop p = h.prop;
            h.prop = null;
            p.move(perch(h), 14);
            p.pose(yaw(facing(m.target)), 0, 0, 14);
            p.until = now + 14;
            out = true;
        }
        if (!out) gather();
    }
}
