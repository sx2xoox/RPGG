package gg.resona.mob.rule;

import gg.resona.mob.ability.Strike;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.entity.Shulker;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Dune Whale goes under the sand, where only its row of glass shows, comes up under someone and lies stranded for
 * {@link #ASHORE} ticks. Its back is solid then: up over the tail one is out of reach of what runs along the ground, and
 * every glass spine broken there is one less for its lightning to leap to.
 */
final class WhaleRule extends Rule {

    static final int ASHORE = 20 * 20, SPINES = 3;
    static final double SNAP = 0.012;
    private static final String RIDGE = "dune_whale_ridge", BACK = "dune_whale_back";
    /** Blocks behind its middle, and how high the back is there; the last two are the way up. */
    private static final double[][] STEPS = {{3.8, 3}, {6.6, 3}, {9.3, 2}, {11.4, 1}};

    private final List<ActiveMob> back = new ArrayList<>();
    private final double[] hurt = new double[SPINES];
    private final Set<UUID> counted = new HashSet<>();
    private int spines = SPINES, turnOf;
    private boolean under;
    private long surface, ashoreUntil, next, countedAt;
    private float yaw;
    private Location mouth;
    private AbilityDef breach;
    private Strike blow, slap, spark;
    private AbilityDef slapDef, sparkDef;

    WhaleRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        spines = SPINES;
    }

    @Override
    public void end() {
        rise();
        leave();
    }

    @Override
    public void phase(int index) {
        rise();
        leave();
        spines = SPINES;
    }

    @Override
    public boolean drives() {
        return under || ashoreUntil > 0;
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "wave" -> {
                slap = s;
                slapDef = a;
                yield wave(a, s);
            }
            case "arcs" -> {
                spark = s;
                sparkDef = a;
                yield arcs(a, s, target);
            }
            default -> dive(a, s);
        };
    }

    // ------------------------------------------------------------------ under the sand

    private int dive(AbilityDef a, Strike s) {
        if (drives()) return 0;
        breach = a;
        blow = s;
        under = true;
        surface = now + 90;
        mouth = null;
        engine.rt.mobs.find(RIDGE).ifPresent(d -> engine.bodies.wear(m, d.body()));
        sand(at(), 60, 3);
        sound(at(), "minecraft:block.sand.break", 2, 0.5);
        sound(at(), "minecraft:entity.warden.dig", 1.6, 0.6);
        return 0;
    }

    private void sand(Location l, int n, double r) {
        l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 0.4, 0), n, r, 0.4, r, 0, Material.SAND.createBlockData());
    }

    private void swim() {
        if (now % 4 == 0) sand(at(), 14, 1.4);
        if (now % 14 == 0) sound(at(), "minecraft:block.sand.step", 1.6, 0.5);
        if (mouth == null) {
            Player p = m.target != null && engine.validTarget(m.target) ? m.target : fighters(null).stream().findFirst().orElse(null);
            if (p == null) {
                if (now > surface) rise();
                return;
            }
            if (now % 5 == 0) m.entity.getPathfinder().moveTo(p.getLocation(), 1.55);
            if (now < surface) return;
            // the ridge stops; the sand sinks where it will come up
            mouth = floor(p.getLocation());
            m.entity.getPathfinder().stopPathfinding();
            disc(blow, mouth, breach.radius(), 0, 0, 46, hit -> burst());
            for (int t = 0; t < 40; t += 5) {
                later(t, () -> {
                    sand(mouth, 20, breach.radius() * 0.5);
                    sound(mouth, "minecraft:block.sand.fall", 1.4, 0.6);
                });
            }
        } else {
            double d = flat(at(), mouth);
            if (d > 0.6) m.entity.setVelocity(to(mouth).multiply(Math.min(0.8, d * 0.12)).setY(-0.05));
        }
    }

    private void burst() {
        Location up = mouth;                    // rise() forgets it
        Vector f = facing(m.target);
        engine.teleport(m, up);
        yaw = (float) Math.toDegrees(Math.atan2(-f.getX(), f.getZ()));
        rise();
        engine.bodies.attack(m, 0, 16);
        sand(up, 200, breach.radius() * 0.6);
        Telegraphs.puff(Particle.CLOUD, up.clone().add(0, 3, 0), 50, 3, 0.1);
        sound(up, "minecraft:entity.generic.explode", 1.6, 0.6);
        ashoreUntil = now + ASHORE;
        next = now + 60;
        later(16, this::strand);
    }

    private void rise() {
        if (!under) return;
        under = false;
        mouth = null;
        if (m.isAlive()) engine.bodies.wear(m, null);
    }

    // ------------------------------------------------------------------ ashore

    private void strand() {
        engine.bodies.cast(m, (int) (ashoreUntil - now));
        say("mob.rule.whale_ashore");
        Vector f = ahead();
        for (int i = 0; i < STEPS.length; i++) {
            Location l = step(at(), f, -STEPS[i][0]);
            l.setY(at().getY());
            ActiveMob b = engine.spawnMinion(m, BACK, l, "back");
            if (b == null) continue;
            b.entity.setInvisible(true);
            b.entity.setAI(false);
            b.entity.setSilent(true);
            b.nextAttackTick = Long.MAX_VALUE / 4;
            if (b.entity instanceof Shulker k) k.setPeek(0);
            var size = b.entity.getAttribute(org.bukkit.attribute.Attribute.SCALE);
            if (size != null) size.setBaseValue(STEPS[i][1]);
            b.entity.teleport(l);
            back.add(b);
        }
        for (Player p : players(step(at(), f, -6), 9)) {          // nobody is left inside it
            if (onBody(p, 2.1) && p.getY() < at().getY() + 3) {
                double side = bearing(p.getLocation()) >= 0 ? 90 : -90;
                p.setVelocity(turn(f, side).multiply(0.8).setY(0.35));
            }
        }
    }

    private Vector ahead() {
        double r = Math.toRadians(yaw);
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }

    /** Along its spine, from behind the eye to the root of the tail. */
    private boolean onBody(Player p, double half) {
        Vector f = ahead();
        double x = p.getX() - m.entity.getX(), z = p.getZ() - m.entity.getZ();
        double along = -(x * f.getX() + z * f.getZ()), off = Math.abs(x * f.getZ() - z * f.getX());
        return along > -1 && along < 13 && off < half;
    }

    @Override
    public boolean spared(Player p) {
        return !back.isEmpty() && p.getY() > at().getY() + 0.8 && onBody(p, 2.6);
    }

    @Override
    public void tick() {
        if (under) {
            swim();
            return;
        }
        if (ashoreUntil == 0) return;
        if (now >= ashoreUntil) {
            leave();
            return;
        }
        m.entity.getPathfinder().stopPathfinding();
        m.entity.setVelocity(new Vector(0, Math.min(0, m.entity.getVelocity().getY()), 0));
        m.entity.setRotation(yaw, 0);
        if (now % 40 == 0 && ashoreUntil - now > 40) Telegraphs.puff(Particle.END_ROD, step(at(), ahead(), -6).add(0, 3.6, 0), 6, 1.6, 0.01);
        if (now < next) return;
        next = now + (phase() > 0 ? 80 : 100);
        switch (turnOf++ % (phase() > 0 ? 3 : 2)) {
            case 0 -> {
                if (slap != null) wave(slapDef, slap);
            }
            case 1 -> {
                if (spark != null) arcs(sparkDef, spark, m.target);
            }
            default -> spout();
        }
    }

    private void leave() {
        for (ActiveMob b : back) engine.despawn(b);
        back.clear();
        if (ashoreUntil == 0) return;
        ashoreUntil = 0;
        if (!m.isAlive()) return;
        engine.bodies.cast(m, 1);
        sand(at(), 80, 4);
    }

    @Override
    public void hurt(ActiveMob body, UUID player, double amount) {
        body.setHealth(body.maxHealth());
        if (now != countedAt) counted.clear();
        countedAt = now;
        if (!counted.add(player)) return;                          // one swing over two steps is one blow
        share(player, amount);
        int i = back.indexOf(body);
        if (i < 0 || i >= SPINES || hurt[i] < 0) return;
        hurt[i] += amount;
        if (hurt[i] < m.maxHealth() * SNAP) return;
        hurt[i] = -1;
        spines = Math.max(0, spines - 1);
        Location l = body.entity.getLocation().add(0, STEPS[i][1] + 0.8, 0);
        l.getWorld().spawnParticle(Particle.BLOCK, l, 70, 0.5, 0.9, 0.5, 0, Material.GLASS.createBlockData());
        sound(l, "minecraft:block.glass.break", 1.8, 0.6);
        say("mob.rule.whale_spine");
        for (double h : hurt) if (h >= 0) return;
        java.util.Arrays.fill(hurt, 0);                            // all three gone: later ones grow back whole
    }

    // ------------------------------------------------------------------ attacks

    /** The tail comes down and the sand runs outward in rings: go through behind one, or be up on its back. */
    private int wave(AbilityDef a, Strike s) {
        Location c = at();
        if (ashoreUntil == 0) swing(0, 26);
        int rings = phase() > 0 ? 4 : 3;
        for (int i = 0; i < rings; i++) {
            double r = 4 + 4.2 * i;
            int wait = 14 * i;
            disc(s, c, r + 3, r, wait, 30, hit -> {
                for (int k = 0; k < 14; k++) sand(step(c, turn(new Vector(0, 0, 1), 360.0 / 14 * k), r + 1.5), 8, 0.7);
                sound(c, "minecraft:block.sand.break", 2, 0.5);
            });
        }
        return 34;
    }

    /** Splinters of its glass stand in the sand and lightning runs from one to the next. Fewer spines, fewer splinters. */
    private int arcs(AbilityDef a, Strike s, Player target) {
        List<Player> all = fighters(target);
        if (all.isEmpty()) return 4;
        int n = 3 + spines;
        Location mid = floor(all.getFirst().getLocation());
        double start = rng.nextInt(360);
        List<Location> at = new ArrayList<>();
        for (int i = 0; i < n; i++) at.add(floor(step(mid, turn(new Vector(0, 0, 1), start + 360.0 / n * i * 2 + rng.nextInt(24)), 5.5 + rng.nextDouble() * 3)));
        for (int i = 0; i < n; i++) {
            Location l = at.get(i);
            Props.Prop p = prop("mob_body/prop_glass_spine", l.clone().add(0, 8, 0), 2, 2, 90);
            p.pose(rng.nextInt(360), 0, 0, 0);
            later(1 + i * 2, () -> p.move(l, 8));
            later(10 + i * 2, () -> sound(l, "minecraft:block.glass.place", 1.2, 0.7));
            if (i == 0) continue;
            Location o = at.get(i - 1);
            Vector d = between(o, l);
            double len = flat(o, l);
            lane(s, o, d, len, a.width(), 16 + i * 4, 34, hit -> {
                for (double k = 0; k < len; k += 0.5) o.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, step(o, d, k).add(0, 1 + rng.nextDouble() * 0.8, 0), 2, 0.1, 0.2, 0.1, 0.05);
                sound(l, "minecraft:entity.lightning_bolt.impact", 0.9, 1.4);
            });
        }
        return 24;
    }

    private static Vector between(Location a, Location b) {
        return gg.resona.mob.ability.AbilityRunner.horizontal(b.toVector().subtract(a.toVector()));
    }

    /** From the second phase the split hide throws sand up between the steps: whoever is on top has to move along. */
    private void spout() {
        if (back.isEmpty()) return;
        Strike s = slap == null ? blow.scaled(0.5) : slap.scaled(0.8);
        int skip = rng.nextInt(SPINES);
        for (int i = 0; i < SPINES; i++) {
            if (i == skip || i >= back.size()) continue;
            Location l = back.get(i).entity.getLocation().add(0, STEPS[i][1], 0);
            for (int t = 0; t < 28; t += 3) later(t, () -> l.getWorld().spawnParticle(Particle.BLOCK, l, 8, 0.8, 0.1, 0.8, 0, Material.SAND.createBlockData()));
            later(30, () -> {
                for (int k = 0; k < 26; k++) l.getWorld().spawnParticle(Particle.CLOUD, l, 0, (rng.nextDouble() - 0.5) * 0.2, 0.5 + rng.nextDouble() * 0.4, (rng.nextDouble() - 0.5) * 0.2, 1);
                sound(l, "minecraft:block.sand.break", 1.8, 0.6);
                for (Player p : players(l, 1.7)) {
                    if (p.getY() < l.getY() - 0.6) continue;
                    s.apply(engine.rt, p, l);
                    p.setVelocity(p.getVelocity().setY(0.7));
                }
            });
        }
    }
}
