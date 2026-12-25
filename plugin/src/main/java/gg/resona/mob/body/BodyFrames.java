package gg.resona.mob.body;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The frames of one rig part in playing order (pure). The pack ships in-between frames next to the authored ones
 * (tools/pack/art/mob_finish.py): {@code <frame>_in} halfway from the rest pose to {@code <frame>} and
 * {@code <attack>_wind}, the draw before the blow. Missing ones are skipped, so a body without them plays its authored
 * frames only.
 */
public final class BodyFrames {

    static final String HALF = "_in", WIND = "_wind";

    private final String rest;
    private final List<String> walk;
    private final String wind, attackHalf, attack, cast;

    private BodyFrames(String rest, List<String> walk, String wind, String attackHalf, String attack, String cast) {
        this.rest = rest;
        this.walk = walk;
        this.wind = wind;
        this.attackHalf = attackHalf;
        this.attack = attack;
        this.cast = cast;
    }

    public static BodyFrames of(String rest, List<String> walk, String attack, String cast, Predicate<String> has) {
        return new BodyFrames(rest, cycle(rest, walk, has), some(attack, WIND, has), some(attack, HALF, has), attack, cast);
    }

    /** The frames of {@code p} with a boss phase's set on top ({@code over} may be null). */
    public static BodyFrames of(BodySpec.Part p, BodySpec.Frames over, Predicate<String> has) {
        if (over == null) return of(p.model(), p.walk(), p.attack(), null, has);
        return of(over.model() != null ? over.model() : p.model(), !over.walk().isEmpty() ? over.walk() : p.walk(),
                over.attack() != null ? over.attack() : p.attack(), over.cast(), has);
    }

    private static String some(String frame, String suffix, Predicate<String> has) {
        return frame != null && has.test(frame + suffix) ? frame + suffix : null;
    }

    /** Walk cycle with the way through the rest pose filled in: a, b becomes a, a_in, rest, b_in, b, b_in, rest, a_in. */
    static List<String> cycle(String rest, List<String> walk, Predicate<String> has) {
        if (walk.size() < 2) return List.copyOf(walk);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < walk.size(); i++) {
            String f = walk.get(i), g = walk.get((i + 1) % walk.size());
            out.add(f);
            String fi = f.equals(rest) ? null : some(f, HALF, has), gi = g.equals(rest) ? null : some(g, HALF, has);
            if (fi != null) out.add(fi);
            if (fi != null && gi != null) out.add(rest);
            if (gi != null) out.add(gi);
        }
        return List.copyOf(out);
    }

    public String rest() {
        return rest;
    }

    public List<String> walk() {
        return walk;
    }

    /**
     * @param moving  walking or flying
     * @param cycle   walk cycle position, turns
     * @param casting an ability's telegraph is running
     * @param busy    any ability is running (telegraph or effect)
     * @param since   ticks since a blow started, or -1
     * @param lands   the tick after its start the blow lands on
     * @param ends    the tick after its start the strike frame ends on
     */
    public String at(boolean moving, double cycle, boolean casting, boolean busy, int since, int lands, int ends) {
        if (casting && cast != null) return cast;
        if (attack != null) {
            if (busy) return attack;
            if (since >= 0) {
                if (since < lands - 1) return wind != null && since >= 1 ? wind : attackHalf != null && wind == null ? attackHalf : rest;
                if (since < lands && attackHalf != null) return attackHalf;
                if (since < ends) return attack;
                if (since < ends + 3 && attackHalf != null) return attackHalf;
            }
        }
        if (moving && !walk.isEmpty()) return walk.get((int) (Math.floor((cycle - Math.floor(cycle)) * walk.size())) % walk.size());
        return rest;
    }
}
