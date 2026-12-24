package gg.resona.mob.rule;

import gg.resona.mob.ability.AbilityRunner;
import gg.resona.mob.ability.Omens;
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
 * Isera's light bends in the mirrors standing about her garden: her lance goes from mirror to mirror and the whole path
 * lies on the ground first. From the second phase a player who touches the last mirror in time turns the light on her.
 */
final class IseraRule extends Rule {

    private static final int MIRRORS = 6, DIMMED = 20 * 20;
    private final List<Props.Prop> mirrors = new ArrayList<>();
    private Props.Prop armed;
    private long dimUntil;
    private boolean turned;

    IseraRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        end();
        for (Location l : ring(MIRRORS, Math.min(12, m.boss.spec.arenaRadius() * 0.42), rng.nextInt(60))) {
            Props.Prop p = prop("mob_body/prop_mirror", l, 2, 2, 0);
            Location h = home();
            p.state = Math.toDegrees(Math.atan2(h.getX() - l.getX(), -(h.getZ() - l.getZ())));
            p.pose(p.state, 0, 0.3, 0);
            mirrors.add(p);
        }
    }

    @Override
    public void end() {
        mirrors.clear();
        armed = null;
        dimUntil = 0;
    }

    @Override
    public void phase(int index) {
        armed = null;
    }

    @Override
    public void tick() {
        if (now % 40 == 0) {
            for (Props.Prop p : mirrors) p.pose(p.state, 0, now % 80 == 0 ? 0.15 : 0.45, 40);
        }
        if (armed == null || turned) return;
        for (Player p : players(armed.at(), 2.2)) {
            turned = true;
            sound(armed.at(), "minecraft:block.amethyst_block.resonate", 1.4, 1.5);
            Telegraphs.puff(Particle.END_ROD, armed.at().add(0, 1.6, 0), 20, 0.5, 0.05);
            break;
        }
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        return script.equals("lance") ? lance(a, strike(a), target) : petals(a, strike(a), target);
    }

    private int lance(AbilityDef a, Strike s, Player target) {
        int warn = 38;
        Location here = at();
        swing(0, warn);
        boolean dim = now < dimUntil || mirrors.size() < 2 || target == null;
        if (dim) {
            Vector d = facing(target);
            ray(s, here, d, reach(here, d, a.length()), a, 0, warn);
            return warn + 6;
        }
        // first mirror anywhere, last one chosen so that its light crosses the target
        List<Props.Prop> pick = new ArrayList<>(mirrors);
        java.util.Collections.shuffle(pick, java.util.concurrent.ThreadLocalRandom.current());
        Location a1 = pick.get(0).at(), a2 = pick.get(1).at();
        Vector d3 = AbilityRunner.horizontal(target.getLocation().toVector().subtract(a2.toVector()));
        ray(s, here, to(a1), flat(here, a1), a, 0, warn);
        Vector d2 = AbilityRunner.horizontal(a2.toVector().subtract(a1.toVector()));
        ray(s, a1, d2, flat(a1, a2), a, 4, warn);
        turned = false;
        armed = phase() >= 1 ? pick.get(1) : null;
        double len = reach(a2, d3, a.length());
        Blows.Blow last = lane(s, a2, d3, len, a.width(), 8, warn, h -> {
            armed = null;
            flash(a2, d3, len, a);
        });
        later(warn + 6, () -> {
            if (!turned || armed == null) return;
            // the light goes home: a petal cracks and the lance is a single line for a while
            armed = null;
            engine.blows.drop(last);
            Omens.ray(a2.clone().add(0, 1.6, 0), to(a2).multiply(-1), flat(a2, at()), a.width(), a.element(), 10);
            dimUntil = now + DIMMED;
            sound(at(), "minecraft:block.glass.break", 1.4, 0.7);
            Telegraphs.puff(Particle.END_ROD, at().add(0, 3, 0), 50, 1.2, 0.2);
            for (Player p : engine.bosses.viewers(m)) gg.resona.core.text.Messages.send(p, "mob.rule.isera_turned");
        });
        for (int i = 0; i < 2; i++) pick.get(i).pose(pick.get(i).state, 0, 0.7, 10);
        return warn + 12;
    }

    private void ray(Strike s, Location from, Vector d, double len, AbilityDef a, int delay, int warn) {
        lane(s, from, d, len, a.width(), delay, warn, h -> flash(from, d, len, a));
    }

    private void flash(Location from, Vector d, double len, AbilityDef a) {
        Omens.ray(from.clone().add(0, 1.4, 0), d, len, a.width(), a.element(), 9);
        sound(from, "minecraft:entity.guardian.attack", 1, 1.6);
    }

    /** Eight petals fold inwards; one stays open. The second fold covers the gaps between, with its own way out. */
    private int petals(AbilityDef a, Strike s, Player target) {
        int warn = 36;
        Location c = at();
        Vector f = facing(target);
        int open = rng.nextInt(8);
        for (int i = 0; i < 8; i++) {
            if (i != open) disc(s, step(c, turn(f, 45 * i), 5.2), 2.15, 0, warn);
            if (phase() >= 1 && i != (open + 3) % 8) disc(s, step(c, turn(f, 45 * i + 22.5), 9.0), 2.9, 16, warn);
        }
        disc(s, c, 3.1, 0, warn);
        swing(0, warn);
        later(warn, () -> sound(c, "minecraft:block.glass.break", 1.2, 1.2));
        return warn + 6;
    }
}
