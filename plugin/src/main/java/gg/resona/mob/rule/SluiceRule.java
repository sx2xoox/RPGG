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
import java.util.List;

/**
 * Water keeps rising in the Root Keeper's hall, and everything it does is as large as the water is deep: roots reach
 * farther, more of them come up, the flood runs wider and it has more to drink. A blow to the wheel on its chest, from in
 * front, lets some of the water out.
 */
final class SluiceRule extends Rule {

    static final double DEEP = 1.15, WHEEL = 42, TURN = 0.045;
    static final int FILL = 48 * 20, FILL_OPEN = 34 * 20;

    private final List<Props.Prop> sheets = new ArrayList<>();
    private double level, shown = -1;
    private long turned;
    private boolean warned;

    SluiceRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        level = 0.1;
        double r = m.boss.spec.arenaRadius() * 0.5;
        for (int i = 0; i < 4; i++) {
            Location l = home().add(i % 2 == 0 ? r : -r, -0.3, i < 2 ? r : -r);
            Props.Prop p = prop("mob_body/prop_flood", l, r / 3 * 2, r / 3 * 2, 0);
            p.pose(90 * i, 0, 0, 0);
            sheets.add(p);
        }
        say("mob.rule.sluice_wheel");
    }

    @Override
    public void end() {
        for (Props.Prop p : sheets) p.remove();
        sheets.clear();
    }

    @Override
    public void tick() {
        level = Math.min(1, level + 1.0 / (phase() > 0 ? FILL_OPEN : FILL));
        if (now % 10 == 0 && Math.abs(level - shown) > 0.004) {
            shown = level;
            double r = m.boss.spec.arenaRadius() * 0.5, y = -0.3 + DEEP * level + (now % 40 < 20 ? 0.02 : 0);
            for (int i = 0; i < sheets.size(); i++) sheets.get(i).move(home().add(i % 2 == 0 ? r : -r, y, i < 2 ? r : -r), 10);
        }
        if (level < 0.7) warned = false;
        else if (!warned) {
            warned = true;
            say("mob.rule.sluice_deep");
            sound(at(), "minecraft:ambient.underwater.enter", 2, 0.6);
        }
        if (now % 10 != 0 || level < 0.7) return;
        for (Player p : players(home(), m.boss.spec.arenaRadius())) {
            if (p.getLocation().getY() > home().getY() + DEEP * level) continue;
            engine.rt.combat.applyEffect(p, "chill", m, 20, 1, 0, null);
            Location l = p.getLocation().add(0, DEEP * level - 0.2, 0);
            l.getWorld().spawnParticle(Particle.SPLASH, l, 6, 0.3, 0, 0.3, 0);
        }
    }

    @Override
    public void struck(Player by, double amount) {
        if (now < turned || Math.abs(bearing(by.getLocation())) > WHEEL) return;
        turned = now + 8;
        level = Math.max(0, level - TURN);
        Location l = step(at(), facing(by), 1.6).add(0, phase() > 0 ? 5 : 3.6, 0);
        l.getWorld().spawnParticle(Particle.SPLASH, l, 24, 0.4, 0.3, 0.4, 0.1);
        l.getWorld().spawnParticle(Particle.FALLING_WATER, l, 10, 0.5, 0.2, 0.5, 0);
        if (turned % 3 == 0) sound(l, "minecraft:block.iron_trapdoor.open", 0.9, 0.5);
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        Strike s = strike(a);
        return switch (script) {
            case "roots" -> roots(a, s, target);
            case "flood" -> flood(a, s);
            case "gate" -> gate(a, s, target);
            default -> drink(a);
        };
    }

    /** Roots run out under the floor. In deep water they come up under everyone as well. */
    private int roots(AbilityDef a, Strike s, Player target) {
        int warn = 28, arms = phase() > 0 ? 3 : 1;
        Location c = floor(at());
        Vector d = facing(target);
        engine.bodies.cast(m, warn);
        for (int i = 0; i < arms; i++) {
            Vector v = turn(d, (i - (arms - 1) / 2.0) * 38);
            double len = reach(c, v, a.length() * (0.45 + 0.55 * level));
            lane(s, c, v, len, a.width(), 0, warn, null);
            for (double x = 2.6; x < len; x += 2.2) spike(step(c, v, x), warn + (int) (x * 0.5) - 2, yaw(v));
        }
        if (level > 0.45) {
            int each = level > 0.8 ? 2 : 1;
            for (Player p : fighters(target)) {
                for (int i = 0; i < each; i++) {
                    Location l = floor(i == 0 ? p.getLocation() : step(p.getLocation(), turn(d, rng.nextInt(360)), 3.2));
                    disc(s.scaled(0.7), l, 1.8, 0, 12 + 12 * i, warn, null);
                    spike(l, 12 + 12 * i + warn - 2, rng.nextInt(360));
                }
            }
        }
        return warn + 8;
    }

    private void spike(Location c, int delay, double yaw) {
        Location l = floor(c);
        later(delay, () -> {
            Props.Prop p = prop("mob_body/prop_root_spike", l.clone().add(0, -2.4, 0), 2, 2, 26);
            p.pose(yaw + rng.nextInt(40) - 20, 0, 0, 0);
            later(1, () -> p.move(l, 3));
            later(18, () -> p.move(l.clone().add(0, -2.6, 0), 7));
            Telegraphs.puff(Particle.SPLASH, l.clone().add(0, 0.6, 0), 12, 0.4, 0.1);
            sound(l, "minecraft:block.mangrove_roots.break", 1.2, 0.6);
        });
    }

    /** All of it goes at once, as wide as it was deep. */
    private int flood(AbilityDef a, Strike s) {
        if (level < 0.25) return 0;
        Location c = floor(at());
        double r = 3.5 + a.radius() * level;
        int warn = 36;
        engine.bodies.cast(m, warn);
        sound(c, "minecraft:block.iron_door.open", 1.6, 0.4);
        disc(s.scaled(0.6 + 0.4 * level), c, r, 0, 0, warn, hit -> {
            level = Math.max(0, level - 0.3);
            for (int k = 0; k < 36; k++) {
                Location l = step(c, turn(new Vector(0, 0, 1), 10 * k), r * (0.5 + 0.5 * rng.nextDouble())).add(0, 0.6, 0);
                l.getWorld().spawnParticle(Particle.SPLASH, l, 10, 0.5, 0.4, 0.5, 0.2);
            }
            sound(c, "minecraft:entity.player.splash.high_speed", 2, 0.5);
        });
        return warn + 6;
    }

    /** The sluice gate on its left arm comes down and pushes a wave ahead of it. */
    private int gate(AbilityDef a, Strike s, Player target) {
        int warn = 30;
        swing(0, warn);
        Location c = floor(at());
        Vector d = facing(target);
        Location to = floor(step(c, d, 3.4));
        disc(s, to, a.radius(), 0, 0, warn, hit -> sound(to, "minecraft:block.anvil.land", 1.6, 0.5));
        double len = reach(to, d, 4 + a.length() * level);
        if (len > 5) lane(s.scaled(0.6), step(to, d, a.radius()), d, len - a.radius(), 2.2, 12, warn, hit -> {
            for (double x = 0; x < len; x += 1.2) {
                Location l = step(to, d, x).add(0, 0.6, 0);
                l.getWorld().spawnParticle(Particle.SPLASH, l, 12, 1.2, 0.4, 1.2, 0.1);
            }
        });
        return warn + 14;
    }

    private int drink(AbilityDef a) {
        if (level < 0.3) return 0;
        say("mob.rule.sluice_drink");
        engine.bodies.cast(m, 50);
        for (int i = 1; i <= 5; i++) later(i * 10, () -> {
            double sip = Math.min(level, 0.08);
            level -= sip;
            engine.rt.combat.heal(m, m, m.maxHealth() * a.heal() * sip, false);
            Telegraphs.puff(Particle.SPLASH, at().add(0, 0.5, 0), 40, 1.6, 0.1);
            sound(at(), "minecraft:entity.generic.drink", 1.6, 0.5);
        });
        return 50;
    }
}
