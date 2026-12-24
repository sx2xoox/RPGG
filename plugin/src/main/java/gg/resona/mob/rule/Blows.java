package gg.resona.mob.rule;

import gg.resona.combat.Element;
import gg.resona.mob.ability.AbilityRunner;
import gg.resona.mob.ability.Omens;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.logic.Geometry;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Timed blows of a boss's own attacks: every blow is drawn on the ground {@code warn} ticks before it lands, so a rule
 * can lay out sequences (stabs one after another, a roll call, a beat) without a cast of its own per blow. All blows of
 * a boss vanish when it changes phase, resets or dies. Main thread.
 */
public final class Blows {

    /** Handle of a blow that has not landed yet. */
    public static final class Blow {
        final ActiveMob owner;
        final Strike strike;
        final long shown, lands;
        final Location at;
        final Vector dir;            // null = disc or ring
        final double size, inner;    // radius and safe radius, or length and half width
        final Consumer<List<Player>> then;
        Omens.Mark mark;
        boolean drawn;

        private Blow(ActiveMob owner, Strike strike, long shown, long lands, Location at, Vector dir, double size, double inner,
             Consumer<List<Player>> then) {
            this.owner = owner;
            this.strike = strike;
            this.shown = shown;
            this.lands = lands;
            this.at = at;
            this.dir = dir;
            this.size = size;
            this.inner = inner;
            this.then = then;
        }

        Element element() {
            return strike == null ? Element.PHYSICAL : strike.element();
        }
    }

    private final MobEngine engine;
    private final List<Blow> blows = new ArrayList<>();
    private long now;

    public Blows(MobEngine engine) {
        this.engine = engine;
    }

    /** A disc ({@code inner} 0) or ring: drawn after {@code delay} ticks, landing {@code warn} ticks later. */
    public Blow disc(ActiveMob m, Strike s, Location at, double radius, double inner, int delay, int warn, Consumer<List<Player>> then) {
        Blow b = new Blow(m, s, now + delay, now + delay + warn, AbilityRunner.ground(at), null, radius, inner, then);
        blows.add(b);
        return b;
    }

    /** A strip of ground from {@code from} along {@code dir}. */
    public Blow lane(ActiveMob m, Strike s, Location from, Vector dir, double length, double half, int delay, int warn, Consumer<List<Player>> then) {
        Vector d = AbilityRunner.horizontal(dir.clone());
        Blow b = new Blow(m, s, now + delay, now + delay + warn, from.clone(), d, Math.max(1, length), half, then);
        blows.add(b);
        return b;
    }

    /** Something that happens later in the same attack; dropped with the blows. */
    public void later(ActiveMob m, int delay, Runnable what) {
        blows.add(new Blow(m, null, Long.MAX_VALUE, now + delay, null, null, 0, 0, hit -> what.run()));
    }

    public void tick(long tick) {
        now = tick;
        if (blows.isEmpty()) return;
        for (Blow b : blows.toArray(new Blow[0])) {
            if (!blows.contains(b)) continue;            // a blow before this one ended the attack
            if (!b.owner.isAlive()) {
                clear(b.owner.uuid);
                continue;
            }
            if (!b.drawn && now >= b.shown) {
                b.drawn = true;
                int left = (int) Math.max(1, b.lands - now);
                b.mark = b.dir == null ? Omens.area(b.at, b.size, b.inner, false, b.element(), left)
                        : Omens.lane(b.at, b.dir, b.size, b.inner, b.element(), left);
            } else if (b.drawn && b.mark == null && (now & 1) == 0) {
                double p = 1 - (b.lands - now) / (double) Math.max(1, b.lands - b.shown);
                if (b.dir == null) Telegraphs.circle(b.at, b.size, p, b.element());
                else Telegraphs.lane(b.at, b.dir.getX(), 0, b.dir.getZ(), b.size, b.inner, p, b.element());
            }
            if (now < b.lands) continue;
            blows.remove(b);
            land(b);
        }
    }

    private void land(Blow b) {
        if (b.mark != null) b.mark.remove();
        List<Player> hit = new ArrayList<>();
        if (b.strike != null) {
            Location c = b.dir == null ? b.at : b.at.clone().add(b.dir.clone().multiply(b.size / 2));
            double reach = b.dir == null ? b.size : b.size / 2 + b.inner;
            Rule rule = b.owner.boss == null ? null : b.owner.boss.rule;
            for (Player p : c.getWorld().getNearbyPlayers(c, reach + 1, 5)) {
                if (!engine.validTarget(p) || !inside(b.dir, b.at.getX(), b.at.getZ(), b.size, b.inner, p.getX(), p.getZ())) continue;
                if (rule != null && rule.spared(p)) continue;
                hit.add(p);
                b.strike.apply(engine.rt, p, b.at);
            }
            if (b.dir == null) Telegraphs.impact(b.at, b.inner, b.size, b.element());
        }
        if (b.then != null) b.then.accept(hit);
    }

    /** Whether a point is in a disc/ring ({@code dir} null) or a strip; players count from the edge of their body. */
    static boolean inside(Vector dir, double x, double z, double size, double inner, double px, double pz) {
        double d2 = Geometry.distSqXZ(px, pz, x, z);
        if (dir == null) return d2 <= (size + 0.3) * (size + 0.3) && (inner <= 0 || d2 >= inner * inner);
        double along = (px - x) * dir.getX() + (pz - z) * dir.getZ();
        double off = Math.abs((px - x) * dir.getZ() - (pz - z) * dir.getX());
        return along >= -0.3 && along <= size + 0.3 && off <= inner + 0.3;
    }

    /** Takes a blow back before it lands. */
    public void drop(Blow b) {
        if (blows.remove(b) && b.mark != null) b.mark.remove();
    }

    public boolean busy(ActiveMob m) {
        for (Blow b : blows) if (b.owner == m) return true;
        return false;
    }

    public void clear(UUID owner) {
        blows.removeIf(b -> {
            if (!b.owner.uuid.equals(owner)) return false;
            if (b.mark != null) b.mark.remove();
            return true;
        });
    }

    public void clear() {
        for (Blow b : blows) if (b.mark != null) b.mark.remove();
        blows.clear();
    }
}
