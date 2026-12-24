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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Comparator;
import java.util.List;

/**
 * The Bell without a Clapper leaps and comes down over someone. Nothing can be heard in there, but whoever is inside can be
 * the clapper: three blows, from inside or out, and it rings for the first time in years, lets go and forgets the leaps it
 * had left. If it catches nobody, only the shock runs out along the floor.
 */
final class BellRule extends Rule {

    static final int WARN = 36, FLY = 20, HOLD = 5 * 20, BLOWS = 3;
    static final double MOUTH = 2.5;

    private AbilityDef def;
    private Strike blow;
    private Location from, to;
    private long flies, lands, frees, heard;
    private int left, struck;
    private Player inside;

    BellRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        say("mob.rule.bell_clapper");
    }

    @Override
    public void end() {
        free();
        to = null;
        left = 0;
    }

    @Override
    public void phase(int index) {
        free();
        to = null;
        left = 0;
    }

    @Override
    public boolean drives() {
        return to != null || inside != null;
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives() || target == null) return 0;
        def = a;
        blow = strike(a);
        left = 1 + phase();
        leap(target);
        return 0;
    }

    private void leap(Player target) {
        left--;
        from = at();
        Location c = floor(target.getLocation());
        Vector d = to(c);
        to = floor(step(from, d, reach(from, d, Math.min(flat(from, c), def.length()))));
        flies = now + WARN - FLY;
        lands = now + WARN;
        engine.bodies.attack(m, WARN, 6);
        sound(from, "minecraft:entity.iron_golem.step", 2, 0.5);
        Location mark = to;
        // The mouth of the bell itself only catches; what hurts is the lip coming down round it.
        disc(blow, mark, MOUTH + 1.6, 0, WARN);
        disc(blow.scaled(0.7), mark, MOUTH + 5, MOUTH + 1.6, 16, WARN - 2, hit -> wave(mark, MOUTH + 3.4));
        disc(blow.scaled(0.6), mark, MOUTH + 8.6, MOUTH + 5, 32, WARN - 4, hit -> wave(mark, MOUTH + 7));
    }

    private void wave(Location c, double r) {
        for (int k = 0; k < 30; k++) {
            Location l = step(c, turn(new Vector(0, 0, 1), 12 * k), r).add(0, 0.3, 0);
            l.getWorld().spawnParticle(Particle.WAX_OFF, l, 2, 0.3, 0.1, 0.3, 0.5);
        }
        sound(c, "minecraft:entity.warden.heartbeat", 1.6, 0.6);
    }

    @Override
    public void tick() {
        if (to != null) {
            fly();
            return;
        }
        if (inside == null) return;
        m.entity.setVelocity(new Vector(0, Math.min(0, m.entity.getVelocity().getY()), 0));
        m.entity.getPathfinder().stopPathfinding();
        Location c = at();
        double out = flat(inside.getLocation(), c);
        if (!engine.validTarget(inside) || out > 4 || inside.getWorld() != c.getWorld()) {
            free();                                                   // slipped out on their own
            return;
        }
        if (out > 1.2) inside.setVelocity(AbilityRunner.horizontal(c.toVector().subtract(inside.getLocation().toVector())).multiply(0.22).setY(Math.min(0, inside.getVelocity().getY())));
        if (now % 20 == 0) blow.scaled(0.18).apply(engine.rt, inside, c);
        if (now < frees) return;
        blow.scaled(0.6).apply(engine.rt, inside, c);
        free();
        again();
    }

    private void fly() {
        m.entity.getPathfinder().stopPathfinding();
        if (now < flies) {
            m.entity.setVelocity(new Vector(0, Math.min(0, m.entity.getVelocity().getY()), 0));
            return;
        }
        if (now < lands) {
            double k = (now + 1 - flies) / (double) FLY;
            Vector want = from.toVector().multiply(1 - k).add(to.toVector().multiply(k)).setY(from.getY() + (to.getY() - from.getY()) * k + 5.2 * 4 * k * (1 - k));
            Vector v = want.subtract(m.entity.getLocation().toVector());
            if (v.length() > 3.5) v.normalize().multiply(3.5);
            m.entity.setFallDistance(0);
            m.entity.setVelocity(v);
            return;
        }
        m.entity.setVelocity(new Vector());
        m.entity.setFallDistance(0);
        Location c = to;
        to = null;
        sound(c, "minecraft:block.anvil.land", 1.6, 0.4);
        Telegraphs.puff(Particle.CLOUD, c.clone().add(0, 0.3, 0), 40, 2, 0.1);
        inside = players(c, MOUTH).stream().filter(engine::validTarget).min(Comparator.comparingDouble(p -> flat(p.getLocation(), c))).orElse(null);
        if (inside == null) {
            engine.bodies.cast(m, 14);
            later(24, this::again);
            return;
        }
        struck = 0;
        frees = now + HOLD;
        engine.rt.mobs.find("rift_tongueless_bell_shut").ifPresent(d -> engine.bodies.wear(m, d.body()));
        inside.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, HOLD, 0, false, false, false));
        say("mob.rule.bell_caught");
    }

    private void again() {
        if (left <= 0 || drives() || !m.isAlive()) return;
        List<Player> all = fighters(m.target);
        if (!all.isEmpty()) leap(all.get(rng.nextInt(all.size())));
    }

    @Override
    public void struck(Player by, double amount) {
        if (inside == null || now < heard) return;
        heard = now + 7;
        struck++;
        Location c = at().add(0, 2.4, 0);
        engine.bodies.attack(m, 1, 5);
        sound(c, "minecraft:block.bell.use", 1.2, 0.5 + 0.15 * struck);
        c.getWorld().spawnParticle(Particle.WAX_ON, c, 12, 1.6, 1.2, 1.6, 0.4);
        if (struck < BLOWS) return;
        left = 0;
        free();
        engine.blows.clear(m.uuid);
        say("mob.rule.bell_rang");
        sound(c, "minecraft:block.bell.resonate", 2, 0.6);
        sound(c, "minecraft:block.bell.use", 2, 0.5);
        for (int i = 0; i < 3; i++) {
            double r = 3 + 3 * i;
            later(1 + 4 * i, () -> wave(at(), r));
        }
        engine.bodies.cast(m, 36);
    }

    private void free() {
        if (inside == null) return;
        inside.removePotionEffect(PotionEffectType.DARKNESS);
        inside = null;
        if (m.isAlive()) engine.bodies.wear(m, null);
    }
}
