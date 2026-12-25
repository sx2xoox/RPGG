package gg.resona.mob.rule;

import gg.resona.core.text.Messages;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Amur falls apart. From the second phase its four jaws tear loose for {@link #APART} ticks: the biter chases, the digger
 * comes up under people, the spitter throws the stones it swallowed, and Amur itself is the fourth, the one that carries
 * the heart and runs. Every beast killed costs Amur health; every one left makes it stronger when they join again.
 */
final class AmurRule extends Rule {

    static final int APART = 30 * 20, STRONG = 25 * 20;
    static final double LOST = 0.04, PER_BEAST = 0.08;
    private static final String[] BEASTS = {"amur_biter", "amur_digger", "amur_spitter"};
    private static final double SMALL = 0.5;

    private final List<Props.Prop> timbers = new ArrayList<>(), lamps = new ArrayList<>();
    private final Map<String, ActiveMob> beasts = new HashMap<>();
    private double full;
    private long joinAt, nextStep, nextDig, nextSpit, strongUntil;
    private Strike dig, spit;
    private Player held;
    private long heldUntil;
    private double heldHealth;

    AmurRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        timbers.clear();
        lamps.clear();
        for (Location l : ring(4, 11, rng.nextInt(90))) {
            Props.Prop p = prop("mob_body/prop_pit_prop", l, 2, 2, 0);
            p.pose(rng.nextInt(360), 0, 0, 0);
            timbers.add(p);
        }
    }

    @Override
    public void end() {
        if (apart()) whole();
        m.dealtBonus.remove("joined");
        timbers.clear();
        lamps.clear();
        beasts.clear();
        held = null;
        strongUntil = 0;
    }

    private boolean apart() {
        return joinAt > 0;
    }

    @Override
    public boolean drives() {
        return apart();
    }

    @Override
    public void tick() {
        if (strongUntil > 0 && now >= strongUntil) {
            strongUntil = 0;
            m.dealtBonus.remove("joined");
        }
        if (held != null) chew();
        if (now % 10 == 0) {
            lamps.removeIf(p -> !p.alive());
            for (Props.Prop p : lamps) circle(p.at(), LIGHT, Particle.END_ROD);
        }
        if (apart()) runApart();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "inhale" -> inhale(a, s, target);
            case "rubble" -> rubble(a, s, target);
            case "blackout" -> blackout(a, s);
            default -> split(a, s);
        };
    }

    // ------------------------------------------------------------------ one beast

    /** Everyone is drawn to the mouth, then it shuts. Beside a fallen pit prop one can hold on. */
    private int inhale(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location mouth = floor(step(at(), f, 6.5 * size()));
        int pull = 50;
        swing(0, pull + 14);
        sound(at(), "minecraft:entity.ravager.roar", 1.4, 0.5);
        for (int t = 6; t < pull; t += 3) {
            later(t, () -> {
                for (Player p : fighters(target)) {
                    Location l = p.getLocation();
                    double d = flat(l, mouth);
                    if (d < 1.2 || d > a.length() || holdsOn(l)) continue;
                    Vector v = mouth.toVector().subtract(l.toVector()).setY(0).normalize().multiply(0.17);
                    p.setVelocity(p.getVelocity().multiply(0.6).add(v).setY(Math.min(0.05, p.getVelocity().getY())));
                }
                double q = rng.nextInt(360);
                for (int i = 0; i < 4; i++) {
                    Location from = step(mouth, turn(new Vector(0, 0, 1), q + 90 * i), 7).add(0, 1.2, 0);
                    Vector in = mouth.toVector().subtract(from.toVector()).multiply(0.12);
                    from.getWorld().spawnParticle(Particle.SMOKE, from, 0, in.getX(), 0.02, in.getZ(), 1);
                }
            });
        }
        disc(s, mouth, a.radius(), 0, 14, pull, hit -> {
            sound(mouth, "minecraft:entity.evoker_fangs.attack", 1.6, 0.5);
            if (hit.isEmpty()) return;
            held = hit.getFirst();
            heldUntil = now + 80;
            heldHealth = m.health();
        });
        return pull + 20;
    }

    private boolean holdsOn(Location l) {
        for (Props.Prop p : timbers) if (p.alive() && flat(p.at(), l) < 2.4) return true;
        return false;
    }

    /** In its teeth until Amur has been hurt enough; the one inside can do that alone. */
    private void chew() {
        if (!engine.validTarget(held) || now >= heldUntil || heldHealth - m.health() > m.maxHealth() * 0.006) {
            if (held.isOnline()) held.setVelocity(facing(held).multiply(0.9).setY(0.45));
            held = null;
            return;
        }
        Location in = step(at(), facing(held), 5.2 * size()).add(0, 1.2, 0);
        held.setVelocity(in.toVector().subtract(held.getLocation().toVector()).multiply(0.25));
        held.setFallDistance(0);
        if (now % 20 == 0) sound(in, "minecraft:entity.generic.eat", 1.2, 0.5);
    }

    private int rubble(AbilityDef a, Strike s, Player target) {
        swing(0, 14);
        throwStones(s, step(at(), facing(target), 5 * size()), a.count(), a.radius(), target);
        return 26;
    }

    private void throwStones(Strike s, Location from, int n, double r, Player target) {
        List<Player> all = fighters(target);
        for (int i = 0; i < n && !all.isEmpty(); i++) {
            Location base = all.get(i % all.size()).getLocation();
            Location to = floor(i < all.size() ? base : step(base, turn(new Vector(0, 0, 1), rng.nextInt(360)), 3 + rng.nextDouble() * 4));
            int wait = 12 + i * 5;
            disc(s, to, r, wait - 8, 34);
            later(wait, () -> {
                Props.Prop p = prop("mob_body/prop_boulder", from.clone().add(0, 2.4, 0), 2, 2, 60);
                later(1, () -> {
                    p.move(from.clone().add(to).multiply(0.5).add(0, 6, 0), 13);
                    p.pose(120, 200, 0, 13);
                });
                later(14, () -> {
                    p.move(to, 12);
                    p.pose(240, 360, 0, 12);
                });
            });
        }
    }

    private static final double LIGHT = 3.6;

    /** The dark falls on the whole pit; only the miners' lamps it shook off keep it away. */
    private int blackout(AbilityDef a, Strike s) {
        int warn = 90;
        List<Location> spots = ring(3, 6 + rng.nextInt(6), rng.nextInt(360));
        for (int i = 0; i < spots.size(); i++) lamps.add(prop("mob_body/prop_lamp", spots.get(i), 2, 2, warn + 24));
        sound(at(), "minecraft:entity.warden.sonic_charge", 1.2, 0.6);
        for (Player p : fighters(null)) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, warn + 20, 0, false, false, false));
        later(warn, () -> {
            for (Player p : fighters(null)) {
                boolean lit = false;
                for (Location l : spots) lit |= flat(l, p.getLocation()) <= LIGHT + 0.3;
                if (!lit) s.apply(engine.rt, p, at());
                p.removePotionEffect(PotionEffectType.DARKNESS);
            }
            for (Location l : ring(10, 9, 0)) Telegraphs.puff(Particle.SQUID_INK, l.add(0, 1, 0), 16, 1.6, 0.05);
            sound(at(), "minecraft:entity.warden.sonic_boom", 1.2, 0.6);
        });
        return 30;
    }

    private void circle(Location c, double r, Particle p) {
        for (int i = 0; i < 20; i++) {
            Location l = step(c, turn(new Vector(0, 0, 1), 18 * i), r).add(0, 0.2, 0);
            c.getWorld().spawnParticle(p, l, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ four beasts

    private int split(AbilityDef a, Strike s) {
        if (apart()) return 0;
        Location c = at();
        List<ActiveMob> made = new ArrayList<>();
        for (int i = 0; i < BEASTS.length; i++) {
            ActiveMob b = engine.spawnMinion(m, BEASTS[i], floor(step(c, turn(facing(null), 90 * (i + 1)), 5)), "beasts");
            if (b == null) continue;
            beasts.put(BEASTS[i], b);
            made.add(b);
            if (m.target != null) engine.brain.engage(b, m.target);
        }
        if (made.isEmpty()) return 0;
        dig = s;
        spit = s.scaled(0.7);
        joinAt = now + APART;
        nextDig = now + 60;
        nextSpit = now + 90;
        nextStep = now;
        resize(SMALL);
        engine.rt.mobs.find("amur_hider").ifPresent(d -> engine.bodies.wear(m, d.body()));
        sound(c, "minecraft:entity.ravager.stunned", 1.6, 0.5);
        Telegraphs.puff(Particle.SQUID_INK, c.clone().add(0, 2, 0), 60, 3, 0.1);
        for (Player p : engine.bosses.viewers(m)) Messages.send(p, "mob.rule.amur_apart");
        return 0;
    }

    /** Who fights the beasts has fought Amur. */
    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        engine.rt.combat.tracker().record(m.uuid, player, amount, System.currentTimeMillis());
    }

    private void runApart() {
        for (var it = beasts.entrySet().iterator(); it.hasNext(); ) {
            ActiveMob b = it.next().getValue();
            if (b.isAlive() && !b.removed) continue;
            it.remove();
            m.setHealth(Math.max(m.maxHealth() * 0.01, m.health() - m.maxHealth() * LOST));
            sound(at(), "minecraft:entity.ravager.hurt", 1.4, 0.6);
            engine.bodies.hurt(m);
            engine.bosses.onDamaged(m, now);
            if (!apart()) return;
        }
        if (beasts.isEmpty() || now >= joinAt) {
            join();
            return;
        }
        flee();
        ActiveMob d = beasts.get("amur_digger");
        List<Player> all = fighters(m.target);
        if (d != null && now >= nextDig && !all.isEmpty()) {
            nextDig = now + 100;
            Location to = floor(all.get(rng.nextInt(all.size())).getLocation());
            Telegraphs.puff(Particle.CAMPFIRE_COSY_SMOKE, d.entity.getLocation(), 12, 1, 0.02);
            sound(d.entity.getLocation(), "minecraft:block.gravel.break", 1.4, 0.5);
            disc(dig, to, 3.2, 0, 0, 34, hit -> {
                if (!d.isAlive() || d.removed) return;
                engine.teleport(d, to);
                engine.bodies.attack(d, 0, 10);
                Telegraphs.puff(Particle.CAMPFIRE_COSY_SMOKE, to, 16, 1.2, 0.05);
                sound(to, "minecraft:entity.evoker_fangs.attack", 1.4, 0.6);
            });
        }
        ActiveMob t = beasts.get("amur_spitter");
        if (t != null && now >= nextSpit) {
            nextSpit = now + 110;
            engine.bodies.attack(t, 12, 10);
            throwStones(spit, t.entity.getLocation(), 3, 2.0, m.target);
        }
    }

    /** The heart runs to wherever the people are not, but never faster than they can follow. */
    private void flee() {
        if (now < nextStep) return;
        nextStep = now + 12;
        List<Player> all = fighters(null);
        Location here = at(), best = null;
        double score = -1;
        for (Location l : ring(10, 13, 0)) {
            double near = 60;
            for (Player p : all) near = Math.min(near, flat(l, p.getLocation()));
            double v = near - flat(l, here) * 0.25;
            if (v > score) {
                score = v;
                best = l;
            }
        }
        if (best != null) m.entity.getPathfinder().moveTo(best, 1.15);
        if (now % 24 < 12) Telegraphs.puff(Particle.END_ROD, here.add(0, 2, 0), 4, 0.6, 0.02);
    }

    private void join() {
        int left = beasts.size();
        for (ActiveMob b : beasts.values()) {
            Telegraphs.puff(Particle.SQUID_INK, b.entity.getLocation().add(0, 1.5, 0), 24, 1, 0.05);
            engine.despawn(b);
        }
        beasts.clear();
        engine.blows.clear(m.uuid);
        whole();
        if (left > 0) {
            m.dealtBonus.put("joined", left * PER_BEAST);
            strongUntil = now + STRONG;
        }
        for (Player p : engine.bosses.viewers(m)) {
            Messages.send(p, left > 0 ? "mob.rule.amur_joined" : "mob.rule.amur_alone",
                    net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("percent", String.valueOf(Math.round(left * PER_BEAST * 100))));
        }
        swing(0, 30);
        disc(dig, at(), 6, 0, 30);
    }

    private void whole() {
        joinAt = 0;
        if (!m.isAlive()) return;
        resize(1);
        engine.bodies.wear(m, null);
        m.entity.getPathfinder().stopPathfinding();
    }

    private void resize(double k) {
        AttributeInstance a = m.entity.getAttribute(Attribute.SCALE);
        if (a == null) return;
        if (full == 0) full = a.getBaseValue();
        a.setBaseValue(full * k);
    }
}
