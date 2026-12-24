package gg.resona.mob.rule;

import gg.resona.combat.Element;
import gg.resona.core.text.Messages;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Serban puts sounds out. A skill lights a candle where it was used; he walks to the oldest one and covers it, and the
 * covered ground is silent for a while. In the second phase his six hands leave him, each silencing in its own way, while
 * he goes on without them; what they lose, he loses, and a hand that is cut down never strikes for him again. At the end
 * only the light of candles is safe.
 */
final class SerbanRule extends Rule {

    static final int MOST = 8, TOO_MANY = 5, HUSHED = 8 * 20, AWAY = 40 * 20;
    static final double LIGHT = 3.6, COVER = 4.2;
    /** Hands come in this order; one fighter alone meets three at a time. */
    static final List<String> HANDS = List.of("ear", "snuff", "hush", "bless", "ear", "snuff");
    private static final String BODY = "serban_";

    private record Candle(Props.Prop prop, long lit) {
    }

    private record Hush(Location at, long until) {
    }

    private static final class Hand {
        final String kind;
        final ActiveMob mob;
        long next;

        Hand(String kind, ActiveMob mob, long next) {
            this.kind = kind;
            this.mob = mob;
            this.next = next;
        }
    }

    private final List<Candle> candles = new ArrayList<>();
    private final List<Hush> hushes = new ArrayList<>();
    private final List<Props.Prop> wax = new ArrayList<>();
    private final List<Hand> hands = new ArrayList<>();
    private final Set<String> lost = new HashSet<>();
    private Strike snuff, handStrike, drip;
    private Candle going;
    private long goingSince, backAt, darkUntil;
    private int wave;
    private Location lastWax;

    SerbanRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        forget();
        lost.clear();
        wave = 0;
    }

    @Override
    public void end() {
        boolean dead = m.health() <= 0;
        Location at = at();
        back(false);
        forget();
        if (!dead) return;
        // under the vestments: an old man with his hands over his ears. He does not fight; the last pipe sounds, and he listens
        Props.Prop man = prop("mob_body/prop_old_serban", floor(at), 2, 2, 14 * 20);
        man.stays = true;
        man.pose(Math.toDegrees(Math.atan2(facing(m.target).getX(), -facing(m.target).getZ())), 0, 0, 0);
        sound(at, "minecraft:block.note_block.didgeridoo", 2.0, 0.6);
        sound(at, "minecraft:block.bell.resonate", 1.6, 0.6);
        for (Player p : engine.bosses.viewers(m)) Messages.send(p, "mob.rule.serban_fell");
    }

    private void forget() {
        candles.clear();
        hushes.clear();
        wax.clear();
        hands.clear();
        going = null;
        darkUntil = 0;
        lastWax = null;
    }

    @Override
    public void phase(int index) {
        going = null;
        if (index >= 2) back(true);
    }

    @Override
    public boolean drives() {
        return going != null;
    }

    // ------------------------------------------------------------------ candles

    @Override
    public void skill(Player p) {
        Location l = p.getLocation();
        if (flat(l, home()) > m.boss.spec.arenaRadius()) return;
        for (Candle c : candles) if (flat(c.prop.at(), l) < 1.6) return;
        if (candles.size() >= MOST) out(candles.getFirst());
        candles.add(new Candle(prop("mob_body/prop_candle", floor(l), 2, 2, 0), now));
        sound(l, "minecraft:item.flintandsteel.use", 0.8, 1.4);
    }

    private void out(Candle c) {
        candles.remove(c);
        c.prop.remove();
        if (going == c) going = null;
        Telegraphs.puff(Particle.SMOKE, c.prop.at().add(0, 1, 0), 14, 0.2, 0.03);
        sound(c.prop.at(), "minecraft:block.candle.extinguish", 1.4, 0.7);
    }

    private void hush(Location at) {
        hushes.add(new Hush(at, now + HUSHED));
        Props.Prop p = prop("mob_body/prop_hush", at, 2, 2, HUSHED);
        p.pose(rng.nextInt(360), 0, 0, 0);
    }

    @Override
    public void tick() {
        if (now % 5 == 0) {
            candles.removeIf(c -> !c.prop.alive());
            for (Candle c : candles) {
                Location f = c.prop.at().add(0, 1.35, 0);
                f.getWorld().spawnParticle(now < darkUntil ? Particle.END_ROD : Particle.SMALL_FLAME, f, 1, 0.03, 0.05, 0.03, 0);
                if (now < darkUntil && now % 10 == 0) edge(c.prop.at(), LIGHT);
            }
            hushes.removeIf(h -> now >= h.until);
            for (Hush h : hushes) {
                for (Player p : players(h.at, COVER)) engine.rt.combat.applyEffect(p, "silence", m, 12, 1, 0, null);
            }
            wax.removeIf(p -> !p.alive());
            if (now % 10 == 0 && drip != null) {
                Set<UUID> burnt = new HashSet<>();
                for (Props.Prop w : wax) for (Player p : players(w.at(), 1.2)) if (burnt.add(p.getUniqueId())) drip.apply(engine.rt, p, w.at());
            }
        }
        if (going != null) walk();
        else if (snuff != null && candles.size() >= TOO_MANY && phase() < 2 && now % 20 == 0 && !engine.blows.busy(m)) rebuke();
        if (!hands.isEmpty()) hands();
    }

    private void edge(Location c, double r) {
        for (int i = 0; i < 18; i++) {
            Location l = step(c, turn(new Vector(0, 0, 1), 20 * i), r).add(0, 0.15, 0);
            l.getWorld().spawnParticle(Particle.END_ROD, l, 1, 0, 0, 0, 0);
        }
    }

    /** On the way to the candle, hot wax drips behind him. */
    private void walk() {
        Location here = at(), c = going.prop.at();
        if (!candles.contains(going)) {
            going = null;
            return;
        }
        if (lastWax == null || flat(lastWax, here) > 2.6) {
            lastWax = here;
            Props.Prop w = prop("mob_body/prop_wax", floor(here), 2, 2, 7 * 20);
            w.pose(rng.nextInt(360), 0, 0, 0);
            wax.add(w);
        }
        if (flat(here, c) > 3.6 && now - goingSince < 100) {
            if (now % 8 == 0) m.entity.getPathfinder().moveTo(c, 1.35);
            return;
        }
        m.entity.getPathfinder().stopPathfinding();
        Candle at = going;
        going = null;
        swing(0, 30);
        disc(snuff, c, COVER, 0, 0, 30, hit -> {
            if (candles.contains(at)) out(at);
            hush(c);
            sound(c, "minecraft:block.anvil.land", 0.8, 0.5);
        });
    }

    /** Too many lights at once: he puts out all of them together. */
    private void rebuke() {
        engine.bodies.cast(m, 40);
        sound(at(), "minecraft:block.bell.use", 1.6, 0.5);
        for (Candle c : List.copyOf(candles)) disc(snuff, c.prop.at(), 2.6, 0, 0, 40, hit -> out(c));
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "snuff" -> {
                snuff = s;
                drip = new Strike(m, s.type(), Element.FIRE, 0.18, s.skill(), null, 0, true);
                if (candles.isEmpty()) yield 0;
                going = candles.getFirst();
                goingSince = now;
                lastWax = null;
                yield 0;
            }
            case "pipes" -> pipes(s);
            case "hands" -> leave(s);
            case "vesper" -> vesper(s, target);
            default -> dark(s);
        };
    }

    /** The organ on his back plays without a sound: three waves outward, one after another. */
    private int pipes(Strike s) {
        engine.bodies.cast(m, 34);
        Location c = at();
        for (int i = 0; i < 3; i++) {
            int wait = i * 16;
            disc(s, c, 4.5 * (i + 1), 4.5 * i, wait, 34, hit -> sound(c, "minecraft:entity.warden.sonic_boom", 0.6, 1.4));
        }
        return 36;
    }

    // ------------------------------------------------------------------ six hands

    private int leave(Strike s) {
        if (!hands.isEmpty()) return 0;
        handStrike = s;
        int want = fighters(null).size() <= 1 ? 3 : 6;
        List<String> kinds = new ArrayList<>(HANDS);
        Collections.rotate(kinds, -3 * wave++);
        kinds.removeIf(lost::contains);
        Location c = at();
        for (String kind : kinds) {
            if (hands.size() >= want) break;
            ActiveMob b = engine.spawnMinion(m, BODY + kind, floor(step(c, turn(facing(null), 360.0 * hands.size() / want + 30), 5)), "hands");
            if (b == null) continue;
            hands.add(new Hand(kind, b, now + 50 + 25L * hands.size()));
            Telegraphs.puff(Particle.REVERSE_PORTAL, b.entity.getLocation().add(0, 1.5, 0), 30, 0.5, 0.1);
            if (m.target != null) engine.brain.engage(b, m.target);
        }
        if (hands.isEmpty()) return 0;
        backAt = now + AWAY;
        engine.rt.mobs.find("serban_hollow").ifPresent(d -> engine.bodies.wear(m, d.body()));
        sound(c, "minecraft:entity.evoker.prepare_summon", 1.4, 0.6);
        for (Player p : engine.bosses.viewers(m)) Messages.send(p, "mob.rule.serban_hands");
        return 20;
    }

    /** What a hand loses, he loses. */
    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        share(player, amount);
    }

    private void hands() {
        for (var it = hands.iterator(); it.hasNext(); ) {
            Hand h = it.next();
            if (h.mob.isAlive() && !h.mob.removed) continue;
            it.remove();
            boolean twin = hands.stream().anyMatch(o -> o.kind.equals(h.kind));
            if (!twin) lost.add(h.kind);
        }
        if (hands.isEmpty() || now >= backAt) {
            back(true);
            return;
        }
        Player target = m.target;
        for (Hand h : List.copyOf(hands)) {
            ActiveMob b = h.mob;
            Location at = b.entity.getLocation();
            if (h.kind.equals("snuff") && !candles.isEmpty()) {
                Candle c = candles.getLast();
                if (flat(at, c.prop.at()) > 3) {
                    if (now % 10 == 0) b.entity.getPathfinder().moveTo(c.prop.at(), 1.3);
                    if (now < h.next + 60) continue;
                }
            }
            if (now < h.next || b.target == null || !engine.validTarget(b.target)) continue;
            Location to = b.target.getLocation();
            Vector dir = gg.resona.mob.ability.AbilityRunner.horizontal(to.toVector().subtract(at.toVector()));
            switch (h.kind) {
                case "ear" -> {
                    Hand twin = hands.stream().filter(o -> o != h && o.kind.equals("ear")).findFirst().orElse(null);
                    Location from = at, end = step(at, dir, 8);
                    if (twin != null && flat(at, twin.mob.entity.getLocation()) < 16) {
                        end = twin.mob.entity.getLocation();
                        twin.next = now + 120;
                        engine.bodies.attack(twin.mob, 34, 10);
                    }
                    if (flat(from, end) < 2) end = step(at, dir, 8);
                    engine.bodies.attack(b, 34, 10);
                    lane(handStrike, from, end.toVector().subtract(from.toVector()), flat(from, end), 1.8, 0, 34,
                            x -> sound(from, "minecraft:entity.player.attack.sweep", 1.4, 0.5));
                    h.next = now + 120;
                }
                case "hush" -> {
                    engine.bodies.attack(b, 32, 10);
                    lane(muted(0.6), at, dir, 7, 2.2, 0, 32, null);
                    h.next = now + 130;
                }
                case "bless" -> {
                    engine.bodies.cast(b, 40);
                    rain(to, 5, 40);
                    h.next = now + 150;
                }
                default -> {
                    Candle c = candles.isEmpty() ? null : candles.getLast();
                    Location spot = c != null && flat(c.prop.at(), at) < 5 ? c.prop.at() : step(at, dir, 3);
                    engine.bodies.attack(b, 30, 10);
                    disc(handStrike.scaled(0.9), spot, 3.2, 0, 0, 30, x -> {
                        if (c != null && flat(c.prop.at(), spot) < 0.5 && candles.contains(c)) out(c);
                    });
                    h.next = now + 90;
                }
            }
        }
    }

    private Strike muted(double k) {
        return new Strike(m, handStrike.type(), handStrike.element(), handStrike.coefficient() * k, handStrike.skill(),
                new gg.resona.mob.model.EffectSpec("silence", 40, 1, 1), 0, true);
    }

    private void rain(Location round, int n, int warn) {
        for (int i = 0; i < n; i++) {
            Location c = i == 0 ? round : step(round, turn(new Vector(0, 0, 1), rng.nextInt(360)), 2.5 + rng.nextDouble() * 5);
            disc(as(handStrike.scaled(0.7), Element.FIRE), floor(c), 2.0, i * 8, warn);
        }
    }

    /** The hands that are left take their places on him again. */
    private void back(boolean say) {
        if (backAt == 0) return;
        backAt = 0;
        for (Hand h : hands) {
            Telegraphs.puff(Particle.REVERSE_PORTAL, h.mob.entity.getLocation().add(0, 1.5, 0), 24, 0.5, 0.1);
            engine.despawn(h.mob);
        }
        hands.clear();
        if (!m.isAlive()) return;
        engine.bodies.wear(m, null);
        if (say && !lost.isEmpty()) for (Player p : engine.bosses.viewers(m)) Messages.send(p, "mob.rule.serban_lost");
    }

    // ------------------------------------------------------------------ the last evening

    /** One attack of a hand he still has. */
    private int vesper(Strike s, Player target) {
        handStrike = s;
        List<String> left = new ArrayList<>(List.of("ear", "hush", "bless", "snuff"));
        left.removeIf(lost::contains);
        if (left.isEmpty()) return pipes(s);
        Vector f = facing(target), side = turn(f, 90);
        switch (left.get(rng.nextInt(left.size()))) {
            case "ear" -> {          // the clap closes from both sides; between them, close to him, is free
                engine.bodies.attack(m, 36, 10);
                for (int k : new int[]{-1, 1}) lane(s, step(at(), side, 4.6 * k), f, 13, 2.6, 0, 36, null);
            }
            case "hush" -> {
                engine.bodies.attack(m, 32, 10);
                lane(muted(0.8), at(), f, 12, 3, 0, 32, null);
            }
            case "bless" -> {
                engine.bodies.cast(m, 44);
                for (Player p : fighters(target)) rain(p.getLocation(), 5, 44);
            }
            default -> {
                engine.bodies.attack(m, 32, 10);
                disc(s, at(), 7, 0, 0, 32, null);
            }
        }
        return 40;
    }

    /** Everything goes dark. A skill used now lights the only safe ground. */
    private int dark(Strike s) {
        int warn = 110;
        hushes.clear();
        darkUntil = now + warn;
        engine.bodies.cast(m, warn);
        sound(at(), "minecraft:block.candle.extinguish", 2.0, 0.5);
        for (Player p : engine.bosses.viewers(m)) Messages.send(p, "mob.rule.serban_dark");
        for (Player p : fighters(null)) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, warn + 20, 0, false, false, false));
        later(warn, () -> {
            for (Player p : fighters(null)) {
                boolean lit = candles.stream().anyMatch(c -> flat(c.prop.at(), p.getLocation()) <= LIGHT + 0.3);
                if (!lit) s.apply(engine.rt, p, at());
                p.removePotionEffect(PotionEffectType.DARKNESS);
            }
            for (Candle c : List.copyOf(candles)) out(c);
            sound(at(), "minecraft:block.bell.resonate", 2.0, 0.5);
        });
        return 40;
    }
}
