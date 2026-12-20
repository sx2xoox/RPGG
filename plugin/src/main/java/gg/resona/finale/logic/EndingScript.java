package gg.resona.finale.logic;

import gg.resona.finale.model.EndingDef;

import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/** Which beat of an ending plays next for a character's flags. Pure. */
public final class EndingScript {

    private EndingScript() {
    }

    public static boolean matches(EndingDef.Beat b, ToIntFunction<String> flags) {
        for (Map.Entry<String, Set<Integer>> e : b.when().entrySet()) {
            if (!e.getValue().contains(flags.applyAsInt(e.getKey()))) return false;
        }
        return true;
    }

    /** Index of the first matching beat at or after {@code from}, or -1 when the ending is over. */
    public static int next(EndingDef d, int from, ToIntFunction<String> flags) {
        for (int i = Math.max(0, from); i < d.beats().size(); i++) {
            if (matches(d.beats().get(i), flags)) return i;
        }
        return -1;
    }

    /** Number of pages a character with these flags (and no choice made yet) would see, choice replies excluded. */
    public static int pages(EndingDef d, ToIntFunction<String> flags) {
        int n = 0;
        for (EndingDef.Beat b : d.beats()) {
            if (!matches(b, flags)) continue;
            n += b.lines().size() + (b.choice() != null ? 1 : 0);
        }
        return n;
    }
}
