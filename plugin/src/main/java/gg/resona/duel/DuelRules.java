package gg.resona.duel;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.ToIntFunction;

/** What decides a duel, apart from the server: who may hurt whom, where the ring ends, who has been beaten. */
public final class DuelRules {
    /** The six, in the order the fire seats them. */
    public static final List<String> SIX = List.of("gudrun", "rinomaren", "isolde", "ottma", "camillo", "ransha");
    /** Ropes of sixteen stakes, each 4.4 blocks long. */
    public static final double ROPE = 11.2;
    /** Steps outside the ropes that do not count yet, and how many seconds one may stay beyond them. */
    public static final double OUT = 12.5;
    public static final int GRACE = 3;
    static final double DEPTH = 7;

    private DuelRules() {
    }

    /** Only the two of them touch each other; anyone may still hurt themselves. */
    public static boolean allowed(UUID challenger, UUID duelist, UUID attacker, UUID target) {
        boolean in = target.equals(challenger) || target.equals(duelist);
        if (attacker == null || attacker.equals(target)) return true;
        boolean by = attacker.equals(challenger) || attacker.equals(duelist);
        return in == by;
    }

    public static boolean outside(double dx, double dy, double dz) {
        return dx * dx + dz * dz > OUT * OUT || Math.abs(dy) > DEPTH;
    }

    public static String flag(String duelist) {
        return "duel." + duelist;
    }

    /** Those of the six not beaten yet, by their win counts. */
    public static List<String> left(ToIntFunction<String> flag) {
        List<String> out = new ArrayList<>();
        for (String id : SIX) if (flag.applyAsInt(flag(id)) <= 0) out.add(id);
        return out;
    }
}
