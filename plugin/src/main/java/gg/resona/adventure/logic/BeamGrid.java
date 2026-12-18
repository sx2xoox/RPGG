package gg.resona.adventure.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Light-beam puzzle on the XZ block grid. The beam leaves the emitter cell in one of four directions
 * (0 east +x, 1 south +z, 2 west -x, 3 north -z) and moves one cell per step. A mirror in state 0 is '/' (seen from
 * above with north up: east-going light turns north), state 1 is '\' (east-going light turns south). Blockers stop
 * the beam. Pure.
 */
public final class BeamGrid {

    public record Cell(int x, int z) {
        Cell step(int dir) {
            return switch (dir) {
                case 0 -> new Cell(x + 1, z);
                case 1 -> new Cell(x, z + 1);
                case 2 -> new Cell(x - 1, z);
                default -> new Cell(x, z - 1);
            };
        }
    }

    /** @param path cells the beam crosses (emitter excluded, end cell included); segments: turn points incl. start/end */
    public record Trace(List<Cell> path, List<Cell> corners, boolean hit) {
    }

    private BeamGrid() {
    }

    /** Direction after hitting a mirror. */
    public static int reflect(int dir, int state) {
        if (state == 0) { // '/'
            return switch (dir) {
                case 0 -> 3;
                case 3 -> 0;
                case 1 -> 2;
                default -> 1;
            };
        }
        return switch (dir) { // '\'
            case 0 -> 1;
            case 1 -> 0;
            case 2 -> 3;
            default -> 2;
        };
    }

    public static Trace trace(Cell emitter, int dir, Map<Cell, Integer> mirrors, Cell target, Set<Cell> blockers,
                              int maxSteps) {
        List<Cell> path = new ArrayList<>();
        List<Cell> corners = new ArrayList<>();
        corners.add(emitter);
        Cell c = emitter;
        int d = dir;
        for (int i = 0; i < maxSteps; i++) {
            c = c.step(d);
            path.add(c);
            if (c.equals(target)) {
                corners.add(c);
                return new Trace(path, corners, true);
            }
            if (blockers.contains(c) || c.equals(emitter)) break;
            Integer m = mirrors.get(c);
            if (m != null) {
                d = reflect(d, m);
                corners.add(c);
            }
        }
        corners.add(c);
        return new Trace(path, corners, false);
    }

    /** Whether some combination of mirror states lights the target (brute force, at most 16 mirrors). */
    public static boolean solvable(Cell emitter, int dir, List<Cell> mirrorCells, Cell target, Set<Cell> blockers,
                                   int maxSteps) {
        int n = mirrorCells.size();
        if (n > 16) throw new IllegalArgumentException("too many mirrors");
        for (int mask = 0; mask < (1 << n); mask++) {
            Map<Cell, Integer> m = new java.util.HashMap<>();
            for (int i = 0; i < n; i++) m.put(mirrorCells.get(i), (mask >> i) & 1);
            if (trace(emitter, dir, m, target, blockers, maxSteps).hit()) return true;
        }
        return false;
    }
}
