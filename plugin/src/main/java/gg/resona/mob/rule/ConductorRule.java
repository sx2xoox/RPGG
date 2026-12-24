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
 * The Cathedral Conductor beats in fours: three beats sound and the fourth is a rest. Six hoods hang over it, and one bar
 * ahead of time two of them show how the next bar will be sung: tall mouths drop notes from above, round ones send waves
 * outward, wide ones hum along the floor. A skill used in the rest throws the choir out, and the next bar is not sung.
 */
final class ConductorRule extends Rule {

    enum Voice { HIGH, MID, LOW }

    static final String[] MOUTH = {"high", "mid", "low"};
    static final int LEAD = 40;

    private final Props.Prop[] hoods = new Props.Prop[6];
    private final int[] open = {-1, -1, -1, -1, -1, -1};
    private final List<Integer> bars = new ArrayList<>();
    private Strike song;
    private double reach;
    private long next;
    private int beat, tempo, bar;
    private boolean broken, resting;
    private double phaseAngle;

    ConductorRule(MobEngine engine, ActiveMob m) {
        super(engine, m);
    }

    @Override
    public void begin() {
        for (int i = 0; i < 6; i++) hang(i, -1);
        say("mob.rule.choir_mouths");
    }

    @Override
    public void end() {
        bars.clear();
        for (Props.Prop p : hoods) if (p != null) p.remove();
    }

    @Override
    public void phase(int index) {
        bars.clear();
        for (int i = 0; i < 6; i++) hang(i, -1);
    }

    @Override
    public boolean drives() {
        return !bars.isEmpty();
    }

    @Override
    public int cast(String script, AbilityDef a, Player target) {
        if (!bars.isEmpty()) return 0;
        song = strike(a);
        reach = a.radius();
        int n = 2 + phase(), last = -1;
        for (int i = 0; i < n; i++) {
            int v = rng.nextInt(3);
            if (v == last) v = (v + 1 + rng.nextInt(2)) % 3;
            bars.add(last = v);
        }
        tempo = phase() == 0 ? 20 : 17;
        bar = 0;
        beat = 0;
        broken = false;
        next = now + LEAD;
        show(0);
        engine.bodies.cast(m, LEAD);
        sound(at(), "minecraft:block.wooden_button.click_on", 2, 0.7);
        return 0;
    }

    // ------------------------------------------------------------------ the hoods

    private Location seat(int i) {
        double a = -75 + 30 * i, r = 2.9;
        Location l = step(at(), turn(face(), a), 0);
        Vector side = turn(face(), 90);
        double x = Math.sin(Math.toRadians(a)) * r, y = Math.cos(Math.toRadians(a)) * r;
        return l.add(side.getX() * x, 3.9 + y + 0.12 * Math.sin((now + 9 * i) * 0.09), side.getZ() * x).add(face().multiply(-0.7));
    }

    private Vector face() {
        double r = Math.toRadians(m.entity.getBodyYaw());
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }

    private void hang(int i, int voice) {
        if (hoods[i] != null && hoods[i].alive() && open[i] == voice) return;
        if (hoods[i] != null) hoods[i].remove();
        open[i] = voice;
        hoods[i] = prop("mob_body/prop_hood_" + (voice < 0 ? "idle" : MOUTH[voice]), seat(i), voice < 0 ? 1.15 : 1.5, 0, 0);
        hoods[i].pose(yaw(face()), 0, 0, 0);
    }

    /** Opens the mouths of bar {@code b}: the two hoods of its voice, or all six when it is sung by everyone. */
    private void show(int b) {
        int v = b < bars.size() ? bars.get(b) : -1;
        for (int i = 0; i < 6; i++) {
            boolean sings = v >= 0 && (phase() > 1 || i % 3 == v);
            hang(i, sings ? v : -1);
        }
        if (v >= 0) sound(at(), "minecraft:block.note_block.chime", 1.6, v == 0 ? 1.6 : v == 1 ? 1.0 : 0.6);
    }

    @Override
    public void tick() {
        if (now % 3 == 0) {
            double y = yaw(face());
            for (int i = 0; i < 6; i++) {
                if (hoods[i] == null) continue;
                hoods[i].move(seat(i), 4);
                hoods[i].pose(y, 0, 0, 4);
            }
        }
        if (bars.isEmpty()) return;
        m.entity.getPathfinder().stopPathfinding();
        if (now < next) return;
        next = now + tempo;
        if (beat < 3) {
            if (!broken) sing(Voice.values()[bars.get(bar)], beat);
            sound(at(), "minecraft:block.wooden_button.click_on", 1.6, beat == 0 ? 1.0 : 0.8);
            if (beat == 0) {
                engine.bodies.cast(m, tempo * 3);
                if (!broken) show(bar + 1);                             // the mouths are already on the next bar
            }
            beat++;
            return;
        }
        beat = 0;
        broken = resting;
        resting = false;
        if (++bar < bars.size()) return;
        bars.clear();
        for (int i = 0; i < 6; i++) hang(i, -1);
    }

    /** The rest, plus the moment after it that still belongs to it. */
    private boolean silent() {
        return !bars.isEmpty() && bar + 1 < bars.size() && beat == 3 && now >= next - tempo + 2;
    }

    @Override
    public void skill(Player p) {
        if (!silent() || resting || broken) return;
        resting = true;
        int v = bars.get(bar + 1);
        for (int i = 0; i < 6; i++) if (open[i] == v) hang(i, -1);
        say("mob.rule.choir_lost");
        sound(at(), "minecraft:block.note_block.didgeridoo", 1.8, 0.5);
        Telegraphs.puff(Particle.NOTE, at().add(0, 5, 0), 16, 1.6, 1);
    }

    // ------------------------------------------------------------------ the three voices

    private void sing(Voice v, int b) {
        int warn = 26;
        switch (v) {
            case HIGH -> {
                for (Player p : fighters(m.target)) {
                    Location l = floor(p.getLocation());
                    disc(song, l, 2.5, 0, 0, warn, hit -> fall(l));
                    Location side = floor(step(l, turn(new Vector(0, 0, 1), rng.nextInt(360)), 4));
                    disc(song, side, 2.0, 0, 0, warn, hit -> fall(side));
                }
            }
            case MID -> {
                Location o = floor(at());
                double in = 1 + b * reach / 3, out = in + reach / 3;
                disc(song, o, out, in > 1.5 ? in : 0, 0, warn, hit -> {
                    for (int k = 0; k < 30; k++) {
                        Location l = step(o, turn(new Vector(0, 0, 1), 12 * k), (in + out) / 2).add(0, 0.7, 0);
                        l.getWorld().spawnParticle(k % 5 == 0 ? Particle.SONIC_BOOM : Particle.NOTE, l, 1, 0, 0, 0, 1);
                    }
                    sound(o, "minecraft:block.note_block.pling", 2, 0.8 + 0.2 * b);
                });
            }
            case LOW -> {
                Location o = floor(at());
                if (b == 0) phaseAngle = rng.nextInt(45);
                for (int k = 0; k < 6; k++) {
                    Vector d = turn(new Vector(0, 0, 1), phaseAngle + 30 * b + 60 * k);
                    double len = reach(o, d, reach + 4);
                    lane(song, o, d, len, 1.3, 0, warn, hit -> {
                        for (double x = 1.5; x < len; x += 2) o.getWorld().spawnParticle(Particle.SCULK_SOUL, step(o, d, x).add(0, 0.2, 0), 2, 0.3, 0.1, 0.3, 0.02);
                    });
                }
                later(warn, () -> sound(o, "minecraft:block.note_block.bass", 2, 0.5));
            }
        }
    }

    private void fall(Location l) {
        for (int k = 0; k < 6; k++) l.getWorld().spawnParticle(Particle.NOTE, l.clone().add(0, 0.4 + 0.6 * k, 0), 2, 0.4, 0.1, 0.4, 1);
        Telegraphs.puff(Particle.WITCH, l.clone().add(0, 0.5, 0), 20, 0.9, 0.1);
        sound(l, "minecraft:block.note_block.bell", 1.6, 1.6);
    }
}
