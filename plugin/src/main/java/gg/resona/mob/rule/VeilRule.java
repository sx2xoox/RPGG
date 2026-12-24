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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Hem of the Veil draws itself across the hall like a curtain, wall to wall, and only the tear in it lets anyone by.
 * Being flat it takes less from its sides. Later it tears in two: each half draws a curtain its own way. Together they mend
 * themselves; kept apart, both hang looser and take a little more.
 */
final class VeilRule extends Rule {

    static final int WARN = 40, APART = 40 * 20;
    static final double PANEL = 5, GAP = 3.4, SPEED = 0.26, NEAR = 7, FAR = 13, MEND = 0.0012;

    /** One curtain on its way across. */
    private static final class Curtain {
        final List<Props.Prop> panels = new ArrayList<>();
        final List<Double> places = new ArrayList<>();
        final Set<UUID> passed = new HashSet<>();
        final Location from;
        final Vector dir, side;
        final double gap, run;
        final long starts;

        Curtain(Location from, Vector dir, Vector side, double gap, double run, long starts) {
            this.from = from;
            this.dir = dir;
            this.side = side;
            this.gap = gap;
            this.run = run;
            this.starts = starts;
        }
    }

    private final List<Curtain> curtains = new ArrayList<>();
    private Strike blow;
    private ActiveMob other;
    private long mendAt, told;
    private boolean far;

    VeilRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        say("mob.rule.veil_gap");
    }

    @Override
    public void end() {
        mend();
        for (Curtain c : curtains) for (Props.Prop p : c.panels) p.remove();
        curtains.clear();
    }

    @Override
    public void phase(int index) {
        mend();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        if (script.equals("tear")) return tear();
        if (!curtains.isEmpty()) return 0;
        blow = s;
        Vector d = facing(target);
        draw(d, 0);
        if (other != null) draw(turn(d, 90), 46);
        else if (phase() > 1) draw(turn(d, 180), 70);
        engine.bodies.cast(m, WARN);
        if (other != null) engine.bodies.cast(other, WARN + 40);
        return WARN;
    }

    // ------------------------------------------------------------------ the curtain

    private void draw(Vector d, int wait) {
        double half = m.boss.spec.arenaRadius() * 0.72;
        Vector side = turn(d, 90);
        Location from = floor(step(home(), d, -half));
        double gap = (rng.nextDouble() * 1.1 - 0.55) * half, run = 2 * half;
        Curtain c = new Curtain(from, d, side, gap, run, now + wait + WARN);
        // The way through is marked by what stays unmarked beside it.
        for (int way = -1; way <= 1; way += 2) {
            double edge = gap + way * GAP / 2, len = way * (way * (half + 1) - edge);
            if (len < 1) continue;
            lane(null, step(step(from, side, edge + way * len / 2), d, -0.2), d, 7, len / 2, wait, WARN, null);
            for (double x = 0; x < len; x += PANEL) c.places.add(edge + way * (x + PANEL / 2));
        }
        later(wait + 1, () -> {
            for (double x : c.places) {
                Props.Prop p = prop("mob_body/prop_curtain", step(from, side, x).add(0, -4.4, 0), PANEL / 3, PANEL / 3, 0);
                p.pose(yaw(d), 0, 0, 0);
                later(1, () -> p.move(step(from, side, x), 24));
                c.panels.add(p);
            }
            sound(from, "minecraft:item.armor.equip_leather", 2, 0.4);
        });
        curtains.add(c);
    }

    private void pull(Curtain c) {
        double k = (now - c.starts) * SPEED;
        if (k < 0) return;
        if (now % 2 == 0) {
            for (int i = 0; i < c.panels.size(); i++) {
                Location l = step(step(c.from, c.side, c.places.get(i)), c.dir, k);
                c.panels.get(i).move(l.add(0, 0.12 * Math.sin(now * 0.2 + i), 0), 3);
            }
            for (int way = -1; way <= 1; way += 2) {
                Location l = step(step(c.from, c.side, c.gap + way * GAP / 2), c.dir, k);
                for (int y = 0; y < 3; y++) l.getWorld().spawnParticle(Particle.END_ROD, l.clone().add(0, 0.4 + y, 0), 1, 0, 0.2, 0, 0);
            }
        }
        if (now % 20 == 0) sound(step(c.from, c.dir, k), "minecraft:item.elytra.flying", 0.6, 1.4);
        for (Player p : players(home(), m.boss.spec.arenaRadius() + 4)) {
            if (c.passed.contains(p.getUniqueId())) continue;
            Vector v = p.getLocation().toVector().subtract(c.from.toVector());
            double ahead = v.getX() * c.dir.getX() + v.getZ() * c.dir.getZ() - k, across = v.getX() * c.side.getX() + v.getZ() * c.side.getZ();
            if (Math.abs(ahead) > 0.75) continue;
            c.passed.add(p.getUniqueId());
            if (Math.abs(across - c.gap) < GAP / 2 + 0.3) {
                Telegraphs.puff(Particle.END_ROD, p.getLocation().add(0, 1, 0), 10, 0.4, 0.03);
                sound(p.getLocation(), "minecraft:block.amethyst_block.chime", 1, 1.4);
                continue;
            }
            blow.apply(engine.rt, p, step(p.getLocation(), c.dir, -1));
        }
    }

    @Override
    public void tick() {
        for (Curtain c : List.copyOf(curtains)) {
            pull(c);
            if ((now - c.starts) * SPEED < c.run) continue;
            for (Props.Prop p : c.panels) p.remove();
            curtains.remove(c);
        }
        if (other == null) return;
        if (now >= mendAt || other.removed || !other.isAlive()) {
            mend();
            return;
        }
        double d = flat(at(), other.entity.getLocation());
        far = d > FAR;
        if (now % 20 != 0) return;
        Location a = at().add(0, 2.4, 0), b = other.entity.getLocation().add(0, 2.4, 0);
        if (d < NEAR) {
            engine.rt.combat.heal(m, m, m.maxHealth() * MEND, false);
            if (now >= told) {
                told = now + 200;
                say("mob.rule.veil_near");
            }
        }
        Vector v = b.toVector().subtract(a.toVector());
        for (double k = 0; k <= 1; k += 0.08) a.getWorld().spawnParticle(far ? Particle.CRIT : d < NEAR ? Particle.HAPPY_VILLAGER : Particle.END_ROD, a.clone().add(v.clone().multiply(k)), 1, 0, 0, 0, 0);
    }

    @Override
    public double taken(Player by) {
        double b = Math.abs(bearing(by.getLocation()));
        return (b > 60 && b < 120 ? 0.65 : 1) * (other != null && far ? 1.1 : 1);
    }

    // ------------------------------------------------------------------ torn

    private int tear() {
        if (other != null) return 0;
        Location c = at();
        Vector side = turn(facing(m.target), 90);
        other = engine.spawnMinion(m, "rift_veil_fold_other", floor(step(c, side, -4)), "halves");
        if (other == null) return 0;
        if (m.target != null) engine.brain.engage(other, m.target);
        engine.rt.mobs.find("rift_veil_fold_half").ifPresent(d -> engine.bodies.wear(m, d.body()));
        mendAt = now + APART;
        told = now + 100;
        c.getWorld().spawnParticle(Particle.REVERSE_PORTAL, c.clone().add(0, 2.5, 0), 120, 1, 2, 1, 0.2);
        sound(c, "minecraft:item.shears.snip", 2, 0.4);
        sound(c, "minecraft:item.trident.return", 1.6, 0.5);
        say("mob.rule.veil_torn");
        return 16;
    }

    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        body.setHealth(body.maxHealth());
        share(player, far ? amount * 1.1 : amount);
    }

    private void mend() {
        if (other == null) return;
        ActiveMob b = other;
        other = null;
        far = false;
        Telegraphs.puff(Particle.REVERSE_PORTAL, b.entity.getLocation().add(0, 2, 0), 60, 1, 0.1);
        engine.despawn(b);
        if (m.isAlive()) engine.bodies.wear(m, null);
    }
}
