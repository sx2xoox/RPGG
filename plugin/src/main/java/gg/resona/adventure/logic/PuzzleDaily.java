package gg.resona.adventure.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The day's variation of a puzzle (diversity_world.md §4.4). Everything is derived from the puzzle id and the day
 * number, so every player sees the same puzzle on a given day and a restart changes nothing. Pure.
 * <ul>
 *   <li>bells: the first and last notes stay (hints name them), the notes between are shuffled;</li>
 *   <li>plates: the runes move to other plates (the clue still reads in runes, so the walk changes) and the clue
 *       tablet may read one of the puzzle's alternative riddles;</li>
 *   <li>beams: the mirrors start in another unsolved tilt, and when the layout has a second route a blocker lands
 *       on the first route's path.</li>
 * </ul>
 */
public final class PuzzleDaily {

    private PuzzleDaily() {
    }

    public static long seed(String puzzleId, long day) {
        long h = 1125899906842597L;
        for (int i = 0; i < puzzleId.length(); i++) h = 31 * h + puzzleId.charAt(i);
        return h ^ (day * 0x9E3779B97F4A7C15L);
    }

    /** The melody of the day: first and last notes kept, the middle shuffled. */
    public static List<Integer> melody(List<Integer> authored, long seed) {
        if (authored.size() <= 3) return List.copyOf(authored);
        List<Integer> mid = new ArrayList<>(authored.subList(1, authored.size() - 1));
        Collections.shuffle(mid, new Random(seed));
        List<Integer> out = new ArrayList<>(authored.size());
        out.add(authored.getFirst());
        out.addAll(mid);
        out.add(authored.getLast());
        return List.copyOf(out);
    }

    /** Which authored plate's rune each plate shows today: plate {@code i} shows the rune of plate {@code perm[i]}. */
    public static int[] plateRunes(int plates, long seed) {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < plates; i++) idx.add(i);
        Collections.shuffle(idx, new Random(seed ^ 0x5DEECE66DL));
        int[] perm = new int[plates];
        for (int i = 0; i < plates; i++) perm[i] = idx.get(i);
        return perm;
    }

    /** The authored rune order translated to today's plates. */
    public static List<Integer> plateSolution(List<Integer> authored, int[] perm) {
        int[] where = new int[perm.length];
        for (int i = 0; i < perm.length; i++) where[perm[i]] = i;
        List<Integer> out = new ArrayList<>(authored.size());
        for (int s : authored) out.add(s >= 0 && s < where.length ? where[s] : s);
        return List.copyOf(out);
    }

    /** Which clue the tablet reads today: 0 is the authored hint, 1..variants the alternative riddles. */
    public static int riddle(int variants, long seed) {
        if (variants <= 0) return 0;
        return (int) Math.floorMod(seed >>> 7, (long) variants + 1);
    }

    /**
     * Starting tilts of the day: a seeded mask that leaves the target dark (at most 64 tries), else the authored one.
     */
    public static Map<BeamGrid.Cell, Integer> beamStart(BeamGrid.Cell emitter, int dir, List<BeamGrid.Cell> mirrors,
                                                        Map<BeamGrid.Cell, Integer> authored, BeamGrid.Cell target,
                                                        Set<BeamGrid.Cell> blockers, long seed) {
        Random rng = new Random(seed ^ 0x2545F4914F6CDD1DL);
        for (int i = 0; i < 64; i++) {
            Map<BeamGrid.Cell, Integer> m = new HashMap<>();
            for (BeamGrid.Cell c : mirrors) m.put(c, rng.nextInt(2));
            if (m.equals(authored)) continue;
            if (!BeamGrid.trace(emitter, dir, m, target, blockers, 64).hit()) return m;
        }
        return new HashMap<>(authored);
    }

    /**
     * A blocker for the day on the path of one solution, kept only if another solution still lights the target; null
     * when the layout has a single route (a blocker anywhere on it would make the puzzle unsolvable).
     */
    public static BeamGrid.Cell beamBlocker(BeamGrid.Cell emitter, int dir, List<BeamGrid.Cell> mirrors, BeamGrid.Cell target,
                                            Set<BeamGrid.Cell> blockers, long seed) {
        int n = mirrors.size();
        if (n > 16) return null;
        Set<BeamGrid.Cell> devices = new LinkedHashSet<>(mirrors);
        devices.add(emitter);
        devices.add(target);
        devices.addAll(blockers);
        List<BeamGrid.Cell> candidates = new ArrayList<>();
        for (int mask = 0; mask < (1 << n); mask++) {
            Map<BeamGrid.Cell, Integer> m = new HashMap<>();
            for (int i = 0; i < n; i++) m.put(mirrors.get(i), (mask >> i) & 1);
            BeamGrid.Trace t = BeamGrid.trace(emitter, dir, m, target, blockers, 64);
            if (!t.hit()) continue;
            for (BeamGrid.Cell c : t.path()) if (!devices.contains(c) && !candidates.contains(c)) candidates.add(c);
        }
        Collections.shuffle(candidates, new Random(seed ^ 0x9E3779B9L));
        for (BeamGrid.Cell c : candidates) {
            Set<BeamGrid.Cell> more = new LinkedHashSet<>(blockers);
            more.add(c);
            if (BeamGrid.solvable(emitter, dir, mirrors, target, more, 64)) return c;
        }
        return null;
    }
}
