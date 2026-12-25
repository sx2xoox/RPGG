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
 * The Plough Badger runs under the field and leaves a furrow wherever it went. A furrow that is there already is loose
 * earth: it comes along it faster. Later it comes up where furrows cross, and the broken share draws two at once.
 */
final class BadgerRule extends Rule {

    static final int MOST = 5, WARN = 34, LOOSE = 22;
    private static final double STEP = 3;

    /** A line in the ground: from, along, how long. */
    record Furrow(Location from, Vector dir, double length, List<Props.Prop> props) {

        /** Blocks from the line to a point beside it (its ends count as ends). */
        double off(Location p) {
            double x = p.getX() - from.getX(), z = p.getZ() - from.getZ();
            double along = Math.clamp(x * dir.getX() + z * dir.getZ(), 0, length);
            return Math.hypot(x - dir.getX() * along, z - dir.getZ() * along);
        }

        /** Where two furrows cross, or null. */
        static Location cross(Furrow a, Furrow b) {
            double det = a.dir.getX() * b.dir.getZ() - a.dir.getZ() * b.dir.getX();
            if (Math.abs(det) < 0.17) return null;                       // under ten degrees apart: side by side
            double x = b.from.getX() - a.from.getX(), z = b.from.getZ() - a.from.getZ();
            double s = (x * b.dir.getZ() - z * b.dir.getX()) / det, t = (x * a.dir.getZ() - z * a.dir.getX()) / det;
            if (s < 0 || s > a.length || t < 0 || t > b.length) return null;
            return a.from.clone().add(a.dir.getX() * s, 0, a.dir.getZ() * s);
        }
    }

    private final List<Furrow> furrows = new ArrayList<>();
    private long underUntil;
    private boolean told;

    BadgerRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        told = false;
    }

    @Override
    public void end() {
        furrows.clear();
        up();
    }

    @Override
    public void phase(int index) {
        up();
    }

    @Override
    public boolean drives() {
        return underUntil > 0;
    }

    private void up() {
        underUntil = 0;
        engine.bodies.hide(m, false);
    }

    @Override
    public void tick() {
        if (underUntil == 0) return;
        if (now % 3 == 0) dust(at(), Material.ROOTED_DIRT, 14, 0.9);
        if (now % 9 == 0) sound(at(), "minecraft:block.rooted_dirt.break", 1.4, 0.6);
        if (now >= underUntil) up();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (drives() || target == null) return 0;
        Strike s = strike(a);
        return switch (script) {
            case "paws" -> paws(a, s, target);
            case "clods" -> clods(a, s, target);
            case "crossing" -> crossing(a, s, target);
            case "twin" -> burrow(a, s, target, true);
            default -> burrow(a, s, target, false);
        };
    }

    /** Down, along a marked line and up again at its far end. */
    private int burrow(AbilityDef a, Strike s, Player target, boolean two) {
        Location from = at(), to = target.getLocation();
        Vector d = facing(target);
        int warn = WARN;
        if (!two) {
            for (Furrow f : furrows) {
                if (f.off(from) > 3.5 || f.off(to) > 3) continue;
                d = f.dir.dot(d) >= 0 ? f.dir.clone() : f.dir.clone().multiply(-1);
                warn = LOOSE;
                break;
            }
        }
        double len = run(from, d, a.length());
        if (len < 4) return paws(a, s, target);
        dive(warn + (int) (len / 1.1) + 8);
        if (warn == LOOSE) sound(from, "minecraft:entity.ravager.roar", 0.7, 1.5);
        int end = dash(s, from, d, len, a.width(), 0, warn, 1.0, this::emerge);
        underUntil = now + end + 1;
        if (warn == WARN) plough(from, d, len, warn);
        if (two) {
            Location beside = floor(step(from, turn(d, rng.nextBoolean() ? 90 : -90), 4.2));
            double other = run(beside, d, a.length());
            lane(s, beside, d, other, a.width(), 6, warn, null);
            plough(beside, d, other, warn + 6);
        }
        if (!told) {
            told = true;
            say("mob.rule.badger_furrow");
        }
        return 0;
    }

    private void dive(int ticks) {
        underUntil = now + ticks;
        engine.bodies.hide(m, true);
        dust(at(), Material.ROOTED_DIRT, 70, 1.4);
        sound(at(), "minecraft:entity.warden.dig", 1.2, 1.1);
    }

    private void emerge() {
        up();
        engine.bodies.attack(m, 0, 12);
        dust(at(), Material.ROOTED_DIRT, 90, 1.5);
        sound(at(), "minecraft:entity.warden.emerge", 0.8, 1.6);
    }

    /** The earth opens behind it, piece by piece, and stays open. */
    private void plough(Location from, Vector d, double len, int delay) {
        Furrow f = new Furrow(from, d, len, new ArrayList<>());
        double yaw = yaw(d);
        int i = 0;
        for (double x = STEP / 2; x < len; x += STEP, i++) {
            Location l = floor(step(from, d, x));
            later(delay + (int) (x / 1.1), () -> {
                Props.Prop p = prop("mob_body/prop_soil", l.clone().add(0, -0.7, 0), STEP, STEP, 0);
                p.pose(yaw, 0, 0, 0);
                later(1, () -> p.move(l, 4));
                f.props.add(p);
                dust(l, Material.ROOTED_DIRT, 16, 0.8);
            });
        }
        furrows.add(f);
        while (furrows.size() > MOST) for (Props.Prop p : furrows.removeFirst().props) p.remove();
    }

    /** Both forepaws at once, right in front of it. */
    private int paws(AbilityDef a, Strike s, Player target) {
        AbilityDef own = ability("paws");
        double r = own == null ? 3.4 : own.radius();
        int warn = 28;
        swing(0, warn);
        Location c = step(at(), facing(target), 2.4 * size());
        disc(s, c, r, 0, 0, warn, hit -> {
            dust(c, Material.ROOTED_DIRT, 50, r * 0.5);
            sound(c, "minecraft:entity.ravager.attack", 1.2, 0.7);
        });
        return warn + 10;
    }

    /** Lumps of earth thrown back over its shoulder. */
    private int clods(AbilityDef a, Strike s, Player target) {
        List<Player> all = fighters(target);
        engine.bodies.cast(m, 26);
        for (int i = 0; i < a.count(); i++) {
            Player p = all.isEmpty() ? target : all.get(i % all.size());
            Location c = floor(i == 0 ? p.getLocation() : step(p.getLocation(), turn(new Vector(0, 0, 1), rng.nextInt(360)), 2 + rng.nextDouble() * 2.5));
            int wait = 8 * i;
            later(wait, () -> {
                Props.Prop clod = prop("mob_body/prop_boulder", at().add(0, 1.5, 0), 1.2, 1.2, 36);
                Location mid = at().toVector().midpoint(c.toVector()).toLocation(c.getWorld()).add(0, 6, 0);
                later(1, () -> clod.move(mid, 14));
                later(15, () -> clod.move(c, 15));
                later(31, clod::remove);
            });
            disc(s, c, a.radius(), 0, wait, 32, hit -> {
                dust(c, Material.ROOTED_DIRT, 40, a.radius() * 0.5);
                sound(c, "minecraft:block.rooted_dirt.break", 1.6, 0.5);
            });
        }
        return 30;
    }

    /** It goes down and comes up where two furrows meet, nearest to its prey last. */
    private int crossing(AbilityDef a, Strike s, Player target) {
        List<Location> at = new ArrayList<>();
        for (int i = 0; i < furrows.size(); i++) {
            for (int j = i + 1; j < furrows.size(); j++) {
                Location c = Furrow.cross(furrows.get(i), furrows.get(j));
                if (c != null && at.stream().noneMatch(o -> flat(o, c) < 3)) at.add(c);
            }
        }
        if (at.isEmpty()) return ability("twin") == null ? 0 : burrow(ability("twin"), strike(ability("twin")), target, true);
        at.sort(Comparator.comparingDouble(l -> -flat(l, target.getLocation())));
        if (at.size() > 3) at.subList(0, at.size() - 3).clear();
        dive(34 + 24 * at.size());
        for (int i = 0; i < at.size(); i++) {
            Location c = floor(at.get(i));
            int wait = 24 * i;
            boolean last = i == at.size() - 1;
            for (int t = 0; t < 34; t += 6) later(wait + t, () -> dust(c, Material.ROOTED_DIRT, 18, 1.2));
            disc(s, c, a.radius(), 0, wait, 34, hit -> {
                engine.teleport(m, c);
                emerge();
                if (!last) later(10, () -> dive(40));
            });
        }
        return 0;
    }
}
