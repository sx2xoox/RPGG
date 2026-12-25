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
 * The six duelists. All of them do what a player does: they roll out of the way of skills, spend mana and run short of
 * it, and have the weak side of their class. What each one does with it is their own ({@link #cast}).
 */
final class DuelRule extends Rule {

    static final double MANA = 100, REGEN = 0.3;                          // six a second
    static final double HIT_WHILE_ROLLING = 0.4;
    static final double BREATH = 0.03, HEAL = 0.05;
    static final int QUIVER = 7;
    private static final String LINE = "mob.rule." + "isolde_";
    private static final Map<String, Integer> COST = Map.ofEntries(
            Map.entry("cleave", 25), Map.entry("hinge", 15), Map.entry("gate", 35), Map.entry("line", 15),
            Map.entry("shot", 8), Map.entry("back", 25), Map.entry("snare", 25), Map.entry("daggers", 20),
            Map.entry("recite", 22), Map.entry("blink", 20), Map.entry("two", 40),
            Map.entry("tolls", 40), Map.entry("swing", 15), Map.entry("ring", 25), Map.entry("slam", 35),
            Map.entry("haul", 25), Map.entry("round", 25), Map.entry("anchor", 10), Map.entry("both", 40),
            Map.entry("echo", 12), Map.entry("turn", 18), Map.entry("throw", 22), Map.entry("steps", 40));
    static final List<String> SPELLS = List.of("fire", "ice", "bolt");

    private double mana = MANA;
    private long rollUntil, rollNext, busyUntil, shortUntil;
    // Gudrun: the line and which side of it is hers
    private Location line;
    private Vector over;
    private long lineUntil;
    // Rino: arrows on the ground and in the quiver
    private final List<Props.Prop> arrows = new ArrayList<>(), snares = new ArrayList<>();
    private int quiver = QUIVER;
    private Strike snare;
    // Isolde: what she reads next
    private final List<String> lines = new ArrayList<>();
    private final List<Props.Prop> slates = new ArrayList<>();
    // Ottma: what he has taken since the first toll
    private double heard;
    private boolean tolling;
    // Ransha: where her partner last went
    private Location stood;
    private Vector step = new Vector();

    DuelRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    private boolean is(String id) {
        return m.def.id().equals(id);
    }

    @Override
    public void begin() {
        clear();
        mana = MANA;
        quiver = QUIVER;
        if (is("isolde")) for (int i = 0; i < 3; i++) lines.add(next(lines, rng.nextInt(3)));
        show();
    }

    @Override
    public void end() {
        clear();
    }

    @Override
    public void phase(int index) {
        line = null;
        busyUntil = 0;
        tolling = false;
        mana = MANA;
        show();
    }

    private void clear() {
        for (var l : List.of(arrows, snares, slates)) {
            for (Props.Prop p : l) p.remove();
            l.clear();
        }
        lines.clear();
        line = null;
        busyUntil = 0;
        tolling = false;
        stood = null;
        step = new Vector();
    }

    @Override
    public boolean drives() {
        return now < busyUntil;
    }

    // ------------------------------------------------------------------ what any player does

    /** A skill used close by: they roll aside if they have not just done so. */
    @Override
    public void skill(Player p) {
        if (now < rollNext || drives() || m.cast != null || flat(p.getLocation(), at()) > 7 || rng.nextDouble() > 0.45) return;
        roll(turn(to(p.getLocation()), rng.nextBoolean() ? 90 : -90));
    }

    private void roll(Vector d) {
        rollUntil = now + 10;
        rollNext = now + 7 * 20;
        double len = run(at(), d, 4.5);
        engine.bodies.pose(m, "roll", 11);
        for (int i = 0; i < 9; i++) later(i, () -> m.entity.setVelocity(d.clone().multiply(len / 9).setY(Math.min(0, m.entity.getVelocity().getY()))));
        later(9, () -> m.entity.setVelocity(new Vector()));
        sound(at(), "minecraft:entity.player.attack.nodamage", 0.8, 0.8);
        dust(at(), Material.COARSE_DIRT, 10, 0.4);
    }

    @Override
    public double taken(Player by) {
        return now < rollUntil ? HIT_WHILE_ROLLING : 1;
    }

    @Override
    public void struck(Player by, double amount) {
        if (tolling) heard += amount;
    }

    @Override
    public void tick() {
        if (now > shortUntil) mana = Math.min(MANA, mana + REGEN);
        if (line != null) guard();
        if (now % 2 == 0 && (!arrows.isEmpty() || !snares.isEmpty())) ground();
        if (!slates.isEmpty()) hang();
        if (is("ransha")) watch();
    }

    private boolean pay(String script) {
        int cost = COST.getOrDefault(script, 0);
        if (mana >= cost) {
            mana -= cost;
            return true;
        }
        if (now > shortUntil) {
            shortUntil = now + 30;                                         // out of breath: a moment with only the weapon
            mana = Math.min(MANA, mana + 20);
            at().getWorld().spawnParticle(Particle.SMOKE, at().add(0, 2, 0), 8, 0.2, 0.2, 0.2, 0.02);
            sound(at(), "minecraft:entity.player.breath", 0.9, 0.8);
        }
        return false;
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives() || target == null || now < rollUntil || !pay(script)) return 0;
        Strike s = strike(a);
        return switch (script) {
            case "line" -> line(target);
            case "cleave" -> cleave(a, s, target);
            case "hinge" -> round(a, s, 24, "minecraft:entity.player.attack.sweep", 0.6);
            case "gate" -> gate(a, s, target);
            case "shot" -> shot(a, s, facing(target), 18);
            case "back" -> backShot(a, s, target);
            case "snare" -> snare(a, s, target);
            case "daggers" -> daggers(a, s, target);
            case "recite" -> recite(phase() > 0 && lines.size() > 1 && rng.nextInt(3) == 0 ? 1 : 0, target);
            case "two" -> two(target);
            case "blink" -> blink(a, s, target);
            case "tolls" -> tolls(a, s);
            case "swing" -> round(a, s, 26, "minecraft:entity.player.attack.sweep", 0.5);
            case "ring" -> ring(a, s);
            case "slam" -> slam(a, s, target);
            case "haul" -> haul(a, s, target);
            case "round" -> chain(a, s);
            case "anchor" -> round(a, s, 16, "minecraft:block.anvil.land", 1.3);
            case "both" -> both(a, s);
            case "echo" -> echo(a, s, target);
            case "turn" -> round(a, s, 20, "minecraft:entity.breeze.wind_burst", 1.6);
            case "throw" -> fan(a, s, target);
            default -> steps(a, s, target);
        };
    }

    /** All round, close by. */
    private int round(AbilityDef a, Strike s, int warn, String key, double pitch) {
        swing(0, warn);
        disc(s, at(), a.radius(), 0, 0, warn, hit -> sound(at(), key, 1.2, pitch));
        return warn + 8;
    }

    // ------------------------------------------------------------------ Gudrun, the gatekeeper

    /** She draws a line and waits. Over it, one gets the bar; stepping in and out again makes her strike air. */
    private int line(Player target) {
        over = to(target.getLocation());
        double d = Math.clamp(flat(at(), target.getLocation()) * 0.55, 2.4, 3.6);
        line = floor(step(at(), over, d));
        lineUntil = now + 70;
        busyUntil = lineUntil;
        engine.bodies.cast(m, 70);
        for (int i = -1; i <= 1; i += 2) {
            Props.Prop p = prop("mob_body/prop_drawn_line", floor(step(line, turn(over, 90), 1.5 * i)), 2, 2, 76);
            p.pose(yaw(over), 0, 0, 0);
        }
        sound(line, "minecraft:item.trident.hit_ground", 1, 0.6);
        return 0;
    }

    /** Which side of a line a point is on: above 0 = over it, on her side. */
    static double crossed(Location line, Vector over, Location p) {
        return (line.getX() - p.getX()) * over.getX() + (line.getZ() - p.getZ()) * over.getZ();
    }

    private void guard() {
        still();
        for (Player p : players(at(), 6)) {
            if (crossed(line, over, p.getLocation()) < 0.1) continue;
            line = null;
            AbilityDef a = ability("line");
            Vector f = to(p.getLocation());
            Location c = at();
            int warn = 14;
            busyUntil = now + warn + 14;
            engine.bodies.attack(m, warn, 10);
            sound(c, "minecraft:item.shield.block", 1, 0.6);
            if (a != null) lane(strike(a), c, f, a.length(), a.width(), 0, warn, hit -> {
                sound(c, "minecraft:entity.player.attack.sweep", 1.4, 0.5);
                if (hit.isEmpty()) busyUntil = now + 26;                   // the weight of the bar carries her on
            });
            return;
        }
        if (now >= lineUntil) line = null;
    }

    private int cleave(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int warn = 28;
        swing(0, warn);
        double len = reach(c, f, a.length());
        lane(s, c, f, len, a.width(), 0, warn, hit -> {
            for (double d = 1; d < len; d += 1.2) dust(step(c, f, d), Material.STONE, 8, 0.4);
            sound(c, "minecraft:block.anvil.land", 0.9, 0.6);
        });
        return warn + 10;
    }

    private int gate(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        int warn = 26;
        swing(0, warn);
        return dash(s, at(), f, run(at(), f, a.length()), a.width(), 0, warn, 0.95, () -> sound(at(), "minecraft:block.iron_door.close", 1.4, 0.5)) + 8;
    }

    // ------------------------------------------------------------------ Rino, the poacher

    private int shot(AbilityDef a, Strike s, Vector f, int warn) {
        if (quiver <= 0) {
            AbilityDef d = ability("daggers");
            return d == null || m.target == null ? 0 : daggers(d, strike(d), m.target);
        }
        loose(a, s, f, 0, warn);
        engine.bodies.attack(m, warn, 6);
        return warn + 6;
    }

    /** One arrow: it stays where it ends, until he fetches it or someone steps on it. */
    private void loose(AbilityDef a, Strike s, Vector f, int delay, int warn) {
        if (quiver <= 0) return;
        quiver--;
        Location c = at();
        double len = reach(c, f, a.length());
        lane(s, c, f, len, a.width(), delay, warn, hit -> {
            sound(c, "minecraft:entity.arrow.shoot", 1.1, 1.1);
            Location o = c.clone().add(0, 1.3, 0);
            for (double d = 1; d < len; d += 0.7) o.getWorld().spawnParticle(Particle.CRIT, step(o, f, d), 1, 0, 0, 0, 0);
            Location l = floor(step(c, f, hit.isEmpty() ? len - 0.6 : Math.max(1, flat(c, hit.getFirst().getLocation()) + 1)));
            Props.Prop p = prop("mob_body/prop_spent_arrow", l, 2, 2, 0);
            p.pose(yaw(f) + 180, 0, 0, 0);
            arrows.add(p);
        });
    }

    private void ground() {
        for (Props.Prop p : List.copyOf(arrows)) {
            Location l = p.at();
            if (flat(l, at()) < 1.6) {
                quiver++;
                arrows.remove(p);
                p.remove();
                sound(l, "minecraft:entity.item.pickup", 0.7, 0.8);
            } else if (!players(l, 0.9).isEmpty()) {
                arrows.remove(p);
                p.remove();
                dust(l, Material.OAK_PLANKS, 12, 0.2);
                sound(l, "minecraft:entity.item.break", 1, 1.3);
                if (quiver <= 0 && arrows.isEmpty()) say("mob.rule.duel_no_arrows");
            }
        }
        for (Props.Prop p : List.copyOf(snares)) {
            if (now < p.state) continue;
            List<Player> in = players(p.at(), 1.3);
            if (in.isEmpty()) continue;
            snares.remove(p);
            p.remove();
            sound(p.at(), "minecraft:block.wooden_trapdoor.close", 1.4, 0.7);
            for (Player q : in) if (snare != null) snare.apply(engine.rt, q, p.at());
        }
    }

    private int backShot(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target), away = f.clone().multiply(-1);
        hop(floor(step(at(), away, run(at(), away, 5))), 1.1, 0, 9);
        engine.bodies.pose(m, "roll", 9);
        later(10, () -> {
            if (!engine.validTarget(target)) return;
            Vector g = facing(target);
            engine.bodies.attack(m, 18, 6);
            for (int i = 0; i < a.count(); i++) loose(a, s, turn(g, a.spread() * (i / (double) (a.count() - 1) - 0.5)), 0, 18);
        });
        return 36;
    }

    private int snare(AbilityDef a, Strike s, Player target) {
        snare = s;
        engine.bodies.cast(m, 14);
        while (snares.size() > 2) snares.removeFirst().remove();
        for (int i = 0; i < a.count(); i++) {
            Location l = floor(step(target.getLocation(), turn(facing(target), 70 - 140 * i), 2.6));
            Props.Prop p = prop("mob_body/prop_snare", at().add(0, 1, 0), 1.6, 1.6, 20 * 20);
            p.state = now + 24;
            later(1, () -> p.move(l, 10));
            snares.add(p);
        }
        sound(at(), "minecraft:block.wooden_trapdoor.open", 1, 1.2);
        return 16;
    }

    private int daggers(AbilityDef a, Strike s, Player target) {
        for (int i = 0; i < a.count(); i++) {
            int k = i;
            later(i * 16, () -> {
                Vector f = turn(facing(engine.validTarget(target) ? target : null), k % 2 == 0 ? 12 : -12);
                engine.bodies.attack(m, 14, 4);
                dash(s, at(), f, run(at(), f, a.length()), a.width(), 0, 15, 0.8, () -> sound(at(), "minecraft:entity.player.attack.sweep", 0.9, 1.5));
            });
        }
        return 16 * a.count() + 12;
    }

    // ------------------------------------------------------------------ Isolde, the teacher

    /** A line for the slates: never the same one three times running. */
    static String next(List<String> lines, int roll) {
        String s = SPELLS.get(roll);
        int n = lines.size();
        return n > 1 && lines.get(n - 1).equals(s) && lines.get(n - 2).equals(s) ? SPELLS.get((roll + 1) % SPELLS.size()) : s;
    }

    /** The slates behind her carry the next lines, first one to her right. */
    private void show() {
        for (Props.Prop p : slates) p.remove();
        slates.clear();
        if (!is("isolde")) return;
        for (String l : lines) slates.add(prop("mob_body/prop_slate_" + l, at(), 0.9, 0.9, 0));
        hang();
    }

    private void hang() {
        if (now % 2 != 0) return;
        Vector f = facing(null), side = turn(f, 90);
        for (int i = 0; i < slates.size(); i++) {
            Props.Prop p = slates.get(i);
            p.move(step(step(at(), side, 1.1 - 1.1 * i), f, -0.7).add(0, i == 0 ? 2.75 : 2.45, 0), 3);
            p.pose(yaw(f), 0, 0, 3);
        }
    }

    private int recite(int skip, Player target) {
        if (lines.isEmpty()) return 0;
        String spell = lines.remove(Math.min(skip, lines.size() - 1));
        lines.add(next(lines, rng.nextInt(3)));
        show();
        say(LINE + spell);
        return spell(spell, target, 0);
    }

    private int two(Player target) {
        if (lines.size() < 2) return 0;
        String a = lines.removeFirst(), b = lines.removeFirst();
        while (lines.size() < 3) lines.add(next(lines, rng.nextInt(3)));
        show();
        say("mob.rule.isolde_two");
        spell(a, target, 0);
        return spell(b, target, 14);
    }

    private int spell(String spell, Player target, int delay) {
        AbilityDef a = ability("recite");
        if (a == null) return 0;
        Strike s = strike(a);
        int warn = 30;
        engine.bodies.attack(m, warn + delay, 8);
        Location c = floor(target.getLocation());
        switch (spell) {
            case "fire" -> disc(as(s, Element.FIRE), c, a.radius(), 0, delay, warn, hit -> {
                c.getWorld().spawnParticle(Particle.FLAME, c.clone().add(0, 0.5, 0), 70, 1.3, 0.6, 1.3, 0.05);
                sound(c, "minecraft:entity.generic.explode", 0.8, 1.3);
            });
            case "ice" -> disc(as(s, Element.FROST), c, a.radius() + 2.6, 2.2, delay, warn, hit -> {
                for (int i = 0; i < 16; i++) step(c, turn(new Vector(0, 0, 1), 22.5 * i), 3.8).getWorld().spawnParticle(Particle.SNOWFLAKE, step(c, turn(new Vector(0, 0, 1), 22.5 * i), 3.8).add(0, 0.6, 0), 5, 0.4, 0.4, 0.4, 0.03);
                sound(c, "minecraft:block.glass.break", 1.2, 1.4);
            });
            default -> {
                Location o = at();
                Vector f = facing(target);
                double len = reach(o, f, a.length());
                lane(as(s, Element.LIGHTNING), o, f, len, a.width(), delay, warn, hit -> {
                    for (double d = 0.5; d < len; d += 0.4) o.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, step(o, f, d).add(0, 1 + rng.nextDouble() * 0.6, 0), 2, 0.1, 0.1, 0.1, 0.04);
                    sound(o, "minecraft:entity.lightning_bolt.impact", 0.8, 1.5);
                });
            }
        }
        return delay + warn + 8;
    }

    /** Too close: she is gone, and the chalk dust she leaves behind bursts. */
    private int blink(AbilityDef a, Strike s, Player target) {
        Location was = at();
        Vector away = to(target.getLocation()).multiply(-1);
        Location to = floor(step(was, turn(away, rng.nextInt(80) - 40), 7));
        if (flat(was, to) < 3) to = floor(step(was, turn(away, 180), 7));
        engine.teleport(m, to);
        Telegraphs.puff(Particle.WHITE_ASH, was.clone().add(0, 1, 0), 60, 0.5, 0.05);
        Telegraphs.puff(Particle.CLOUD, to.clone().add(0, 1, 0), 12, 0.3, 0.02);
        sound(to, "minecraft:entity.illusioner.mirror_move", 1, 1.2);
        disc(s, was, a.radius(), 0, 0, 20, hit -> Telegraphs.puff(Particle.CLOUD, was.clone().add(0, 0.6, 0), 24, 1, 0.06));
        return 12;
    }

    // ------------------------------------------------------------------ Ottma, the bell ringer

    /** Three tolls, each a blow round him; after the third he feels better, unless someone got through to him. */
    private int tolls(AbilityDef a, Strike s) {
        heard = 0;
        tolling = true;
        int beat = 26;
        engine.bodies.cast(m, beat * a.count());
        say("mob.rule.ottma_tolls");
        for (int i = 0; i < a.count(); i++) {
            boolean last = i == a.count() - 1;
            double pitch = 0.6 + 0.12 * i;
            disc(s, at(), a.radius(), 0, beat * i, beat, hit -> {
                sound(at(), "minecraft:block.bell.use", 2, pitch);
                Telegraphs.puff(Particle.WAX_ON, at().add(0, 1.6, 0), 18, 1.4, 0.4);
                if (heard > m.maxHealth() * BREATH) {
                    if (tolling) say("mob.rule.ottma_stopped");
                    tolling = false;
                } else if (last && tolling) {
                    m.setHealth(Math.min(m.maxHealth(), m.health() + m.maxHealth() * HEAL));
                    at().getWorld().spawnParticle(Particle.HEART, at().add(0, 2.2, 0), 6, 0.6, 0.3, 0.6, 0);
                    sound(at(), "minecraft:block.beacon.power_select", 0.8, 1.2);
                }
                if (last) tolling = false;
            });
        }
        return beat * a.count() + 8;
    }

    /** The handbell: right beside him one hears nothing. */
    private int ring(AbilityDef a, Strike s) {
        int warn = 30;
        engine.bodies.cast(m, warn);
        disc(s, at(), a.radius(), 3.4, 0, warn, hit -> {
            sound(at(), "minecraft:block.bell.use", 1.6, 1.5);
            for (int i = 0; i < 24; i++) at().getWorld().spawnParticle(Particle.WAX_ON, step(at(), turn(new Vector(0, 0, 1), 15 * i), 6).add(0, 0.8, 0), 3, 0.6, 0.3, 0.6, 0.2);
        });
        return warn + 8;
    }

    private int slam(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        for (int i = 0; i < a.count(); i++) {
            Location l = floor(step(c, f, 2.6 + 3.2 * i));
            swing(i * 14, 26);
            disc(s, l, a.radius() - 0.4 * (a.count() - 1 - i), 0, i * 14, 26, hit -> {
                dust(l, Material.STONE_BRICKS, 40, 1.4);
                sound(l, "minecraft:block.bell.use", 1.6, 0.4);
            });
        }
        return 26 + 14 * a.count();
    }

    // ------------------------------------------------------------------ Camillo, the anchor hand

    /** The hook goes out and brings them in; rolling as it pulls gets one off to the side. */
    private int haul(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location c = at();
        int warn = 24;
        engine.bodies.attack(m, warn, 14);
        double len = reach(c, f, a.length());
        lane(s, c, f, len, a.width(), 0, warn, hit -> {
            sound(c, "minecraft:block.chain.place", 1.6, 0.6);
            for (double d = 1; d < len; d += 0.6) c.getWorld().spawnParticle(Particle.CRIT, step(c, f, d).add(0, 1.1, 0), 1, 0, 0, 0, 0);
            for (Player p : hit) {
                for (int i = 0; i < 10; i++) {
                    later(2 + i, () -> {
                        if (!engine.validTarget(p) || flat(p.getLocation(), at()) < 2.4 || p.isSneaking() && p.getVelocity().length() > 0.6) return;
                        p.setVelocity(AbilityRunner.horizontal(at().toVector().subtract(p.getLocation().toVector())).multiply(0.62).setY(0.08));
                    });
                }
            }
        });
        return warn + 18;
    }

    /** The end of the chain hurts most; right beside him there is nothing. */
    private int chain(AbilityDef a, Strike s) {
        int warn = 32;
        engine.bodies.cast(m, warn);
        for (int t = 0; t < warn; t += 8) later(t, () -> sound(at(), "minecraft:block.chain.step", 1.4, 0.7));
        disc(s, at(), a.radius(), a.radius() - 3.6, 0, warn, hit -> sound(at(), "minecraft:block.chain.hit", 2, 0.5));
        return warn + 8;
    }

    private int both(AbilityDef a, Strike s) {
        int warn = 30;
        engine.bodies.cast(m, warn + 20 * a.count());
        for (int i = 0; i < a.count(); i++) {
            boolean far = i % 2 == 0;
            disc(s, at(), far ? a.radius() : a.radius() * 0.55, far ? a.radius() * 0.5 : 0, i * 20, warn, hit -> sound(at(), "minecraft:block.chain.hit", 2, far ? 0.5 : 0.8));
        }
        return warn + 20 * a.count();
    }

    // ------------------------------------------------------------------ Ransha, the dancer

    /** Remembers the last thing the other one's feet did. */
    private void watch() {
        Player p = m.target;
        if (p == null || !engine.validTarget(p) || now % 4 != 0) return;
        Location l = p.getLocation();
        if (stood != null && stood.getWorld() == l.getWorld()) {
            Vector v = l.toVector().subtract(stood.toVector()).setY(0);
            if (v.length() > 0.35) step = AbilityRunner.horizontal(v);
        }
        stood = l;
    }

    /** She makes the step her partner made a beat ago, and cuts where it would lead. Show her one step and take another. */
    private int echo(AbilityDef a, Strike s, Player target) {
        Location there = floor(step(target.getLocation(), step, step.lengthSquared() < 0.1 ? 0 : 3));
        Vector f = to(there);
        double len = run(at(), f, Math.clamp(flat(at(), there) + 1.5, 3, a.length() + 4));
        int warn = 16;
        engine.bodies.pose(m, "atk_wind", warn - 2);
        later(warn - 2, () -> engine.bodies.attack(m, 1, 6));
        return dash(s, at(), f, len, a.width(), 0, warn, 1.0, () -> sound(at(), "minecraft:entity.player.attack.sweep", 1, 1.6)) + 4;
    }

    /** One fan goes out and comes back, by another way if she has moved. */
    private int fan(AbilityDef a, Strike s, Player target) {
        Location c = at().add(0, 1, 0);
        Vector f = facing(target);
        double len = run(at(), f, a.length());
        Location end = step(c, f, len);
        int warn = 24;
        engine.bodies.attack(m, warn, 6);
        lane(s, at(), f, len, a.width(), 0, warn, null);
        later(warn - 2, () -> {
            Props.Prop p = prop("mob_body/prop_open_fan", c, 1.6, 1.6, 90);
            p.move(end, 8);
            for (int t = 0; t < 60; t += 3) {
                double w = 80 * (t / 3 + 1);
                later(t, () -> p.pose(w, 0, 0, 3));
            }
            sound(c, "minecraft:entity.breeze.shoot", 1, 1.5);
            later(12, () -> {
                Vector home = AbilityRunner.horizontal(at().toVector().subtract(end.toVector()));
                Location to = at().add(0, 1, 0);
                lane(s, end.clone().subtract(0, 1, 0), home, Math.max(2, flat(end, to)), a.width(), 0, 24, null);
                later(22, () -> p.move(to, 8));
                later(31, p::remove);
            });
        });
        return warn + 30;
    }

    private int steps(AbilityDef a, Strike s, Player target) {
        for (int i = 0; i < a.count(); i++) {
            int k = i;
            later(i * 17, () -> {
                Vector f = turn(facing(engine.validTarget(target) ? target : null), k % 2 == 0 ? 18 : -18);
                engine.bodies.attack(m, 14, 5);
                dash(s, at(), f, run(at(), f, a.length()), a.width(), 0, 15, 1.1, () -> {
                    at().getWorld().spawnParticle(Particle.CHERRY_LEAVES, at().add(0, 1, 0), 8, 0.5, 0.5, 0.5, 0);
                    sound(at(), "minecraft:block.bell.use", 0.4, 2);
                });
            });
        }
        return 17 * a.count() + 14;
    }
}
