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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Herald of Silence is a place that walks. Its arms are town wall: folded over the bell they halve what comes from
 * the front, laid on the ground they part the arena. The bell that makes no sound leans to one side, and that half of the
 * ground is where it falls. Once the tower has split, its stones circle it: inside the circle one reaches the bell.
 */
final class HeraldRule extends Rule {

    static final double FRONT = 0.5, INSIDE = 1.1;
    static final double ORBIT = 8;
    private static final int STONES = 6;

    private record Wall(Location from, Vector dir, double length, long until) {
    }

    private final List<Props.Prop> stones = new ArrayList<>();
    private final Map<UUID, Long> bruised = new HashMap<>();
    private Strike graze;
    private Wall wall;
    private long foldedUntil, stonesBack;
    private double angle;

    HeraldRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void end() {
        stones.clear();
        bruised.clear();
        wall = null;
        foldedUntil = 0;
    }

    @Override
    public double taken(Player by) {
        double b = Math.abs(bearing(by.getLocation()));
        if (now < foldedUntil) return b < 70 ? FRONT : 1;
        return phase() > 0 && flat(at(), by.getLocation()) < ORBIT - 1 && b < 70 ? INSIDE : 1;
    }

    @Override
    public void struck(Player by, double amount) {
        if (now >= foldedUntil || now % 4 != 0 || Math.abs(bearing(by.getLocation())) >= 70) return;
        Location l = step(at(), facing(by), 3).add(0, 3.4, 0);
        l.getWorld().spawnParticle(Particle.BLOCK, l, 14, 0.6, 0.6, 0.6, 0, org.bukkit.Material.STONE_BRICKS.createBlockData());
        sound(l, "minecraft:block.stone.hit", 1, 0.7);
    }

    @Override
    public void tick() {
        if (wall != null) guard();
        if (phase() > 0) circle();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "fold" -> fold(a);
            case "rampart" -> rampart(a, s, target);
            case "toll" -> toll(a, s, target);
            case "stones" -> rise(a, s, target);
            default -> scatter(a, s);
        };
    }

    /** Both arms over the bell. It keeps walking; from the side or behind nothing is in the way. */
    private int fold(AbilityDef a) {
        int t = a.duration();
        foldedUntil = now + t;
        engine.bodies.cast(m, t);
        sound(at(), "minecraft:block.grindstone.use", 1.2, 0.5);
        return 0;
    }

    /** One arm comes down flat and stays as a wall: it pushes back whoever tries to step over it. */
    private int rampart(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        Location from = step(at(), f, 2.5);
        double len = reach(from, f, a.length());
        int warn = 36;
        swing(0, warn);
        lane(s, from, f, len, a.width(), 0, warn, hit -> {
            Location base = from.clone();
            wall = new Wall(base, f, len, now + a.duration());
            double yaw = Math.toDegrees(Math.atan2(f.getX(), -f.getZ()));
            for (double d = 1; d < len; d += 1.9) {
                Location l = floor(step(base, f, d));
                Props.Prop p = prop("mob_body/prop_rampart", l.clone().add(0, -1.6, 0), 2, 2, a.duration() + 8);
                p.pose(yaw, 0, 0, 0);
                later(1, () -> p.move(l, 5));
                later(a.duration(), () -> p.move(l.clone().add(0, -2, 0), 7));
                l.getWorld().spawnParticle(Particle.BLOCK, l, 16, 0.7, 0.3, 0.7, 0, org.bukkit.Material.STONE_BRICKS.createBlockData());
            }
            sound(step(base, f, len / 2), "minecraft:entity.iron_golem.damage", 1.6, 0.5);
        });
        return warn + 10;
    }

    private void guard() {
        if (now >= wall.until()) {
            wall = null;
            return;
        }
        Location o = wall.from();
        Vector d = wall.dir();
        for (Player p : players(step(o, d, wall.length() / 2), wall.length() / 2 + 2)) {
            double x = p.getX() - o.getX(), z = p.getZ() - o.getZ();
            double along = x * d.getX() + z * d.getZ(), off = x * -d.getZ() + z * d.getX();
            if (along < 0 || along > wall.length() || Math.abs(off) > 1.25 || p.getY() > o.getY() + 2.2) continue;
            double q = off >= 0 ? 0.32 : -0.32;
            p.setVelocity(new Vector(-d.getZ() * q, Math.min(0.05, p.getVelocity().getY()), d.getX() * q));
        }
    }

    /** The bell leans to one side; that half of the ground is hit. The lean comes first, the mark right after. */
    private int toll(AbilityDef a, Strike s, Player target) {
        Vector f = facing(target);
        boolean right = target == null || rng.nextInt(3) == 0 ? rng.nextBoolean() : bearing(target.getLocation()) >= 0;
        int n = phase() > 0 ? 2 : 1, warn = 44;
        for (int i = 0; i < n; i++) {
            Vector side = turn(f, (i % 2 == 0) == right ? 90 : -90);
            int wait = i * 34;
            Location c = at();
            later(wait, () -> {
                engine.bodies.cast(m, warn);
                sound(c, "minecraft:item.trident.return", 1.4, 0.5);
            });
            for (int t = 0; t < warn; t += 4) {
                double k = t / (double) warn;
                later(wait + t, () -> {
                    for (int j = -2; j <= 2; j++) {
                        Location l = step(step(c, f, j * a.radius() * 0.4), side, 1 + k * a.radius()).add(0, 0.4, 0);
                        l.getWorld().spawnParticle(Particle.SCULK_SOUL, l, 1, 0.2, 0.1, 0.2, 0);
                    }
                });
            }
            lane(s, c, side, a.radius(), a.radius(), wait, warn, hit -> {
                for (int j = 0; j < 10; j++) {
                    Location l = step(step(c, side, 2 + rng.nextDouble() * (a.radius() - 2)), f, (rng.nextDouble() * 2 - 1) * a.radius()).add(0, 1, 0);
                    l.getWorld().spawnParticle(Particle.SONIC_BOOM, l, 1);
                }
                sound(c, "minecraft:entity.warden.sonic_boom", 1.2, 0.5);
            });
        }
        return warn + (n - 1) * 34 + 6;
    }

    /** Stones lift out of the ground one after another and come down in the same order. */
    private int rise(AbilityDef a, Strike s, Player target) {
        List<Player> all = fighters(target);
        if (all.isEmpty()) return 4;
        swing(0, 16);
        for (int i = 0; i < a.count(); i++) {
            Location c = all.get(i % all.size()).getLocation();
            Location l = floor(i < all.size() ? c : step(c, turn(new Vector(0, 0, 1), rng.nextInt(360)), 2.5 + rng.nextDouble() * 4.5));
            int up = i * 7;
            later(up, () -> {
                Props.Prop p = prop("mob_body/prop_masonry", l.clone().add(0, -1, 0), 2, 2, 100);
                Telegraphs.puff(Particle.CAMPFIRE_COSY_SMOKE, l, 6, 0.5, 0.02);
                sound(l, "minecraft:block.stone.break", 1, 0.6);
                later(1, () -> {
                    p.move(l.clone().add(0, 6, 0), 26);
                    p.pose(150, 40, 0, 26);
                });
                later(46, () -> p.move(l, 5));
                later(54, p::remove);
            });
            disc(s, l, a.radius(), up + 12, 38);
        }
        return 24;
    }

    // ------------------------------------------------------------------ second phase: the stones round it

    @Override
    public void phase(int index) {
        if (index == 1) stonesBack = now + 50;
    }

    private void circle() {
        if (stones.isEmpty()) {
            if (now < stonesBack) return;
            graze = new Strike(m, gg.resona.combat.DamageType.SKILL, gg.resona.combat.Element.PHYSICAL, 0.45, null, null, 0.5, true);
            for (int i = 0; i < STONES; i++) stones.add(prop("mob_body/prop_masonry", at().add(0, 1, 0), 2, 2, 0));
        }
        if (now % 3 != 0) return;
        angle += 5.2;                                       // a stone passes one spot every 1.7 s and walks 0.7 blocks a step
        Location c = at();
        for (int i = 0; i < stones.size(); i++) {
            Location l = step(c, turn(new Vector(0, 0, 1), angle + 360.0 * i / stones.size()), ORBIT);
            Props.Prop p = stones.get(i);
            if (!p.alive()) {
                stones.clear();
                stonesBack = now + 20;
                return;
            }
            p.move(l.clone().add(0, 0.5 + 0.3 * Math.sin(angle / 20 + i), 0), 3);
            p.pose(angle * 2 + 60 * i, 20 * Math.sin(angle / 30 + i), 0, 3);
            for (Player q : players(l, 1.3)) {
                if (bruised.getOrDefault(q.getUniqueId(), 0L) > now) continue;
                bruised.put(q.getUniqueId(), now + 24);
                graze.apply(engine.rt, q, c);
            }
        }
    }

    /** It lets go of the circle: every stone flies straight out along its own strip, then new ones rise. */
    private int scatter(AbilityDef a, Strike s) {
        if (stones.isEmpty()) return 0;
        List<Props.Prop> out = new ArrayList<>(stones);
        stones.clear();
        int warn = 34;
        stonesBack = now + warn + 90;
        Location c = at();
        engine.bodies.cast(m, warn);
        for (int i = 0; i < out.size(); i++) {
            Vector d = turn(new Vector(0, 0, 1), angle + 360.0 * i / out.size());
            Location from = step(c, d, 2);
            double len = reach(from, d, a.length());
            Props.Prop p = out.get(i);
            p.move(step(c, d, 3).add(0, 1.4, 0), warn - 6);
            lane(s, from, d, len, a.width(), 0, warn, null);
            later(warn - 5, () -> p.move(step(from, d, len).add(0, 0.6, 0), 9));
            later(warn + 8, () -> {
                Location l = p.at();
                l.getWorld().spawnParticle(Particle.BLOCK, l, 30, 0.8, 0.8, 0.8, 0, org.bukkit.Material.STONE_BRICKS.createBlockData());
                p.remove();
            });
        }
        later(warn, () -> sound(c, "minecraft:entity.generic.explode", 1.2, 0.6));
        return warn + 10;
    }
}
