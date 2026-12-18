package gg.resona.adventure.logic;

import java.util.List;

/**
 * Ordered-input puzzle state (bell sequences, pressure plates). A wrong input resets the progress and counts a
 * mistake; repeating the last correct input (stepping on the same plate twice) is ignored. Pure.
 */
public final class SequenceLock {

    public enum Result { PROGRESS, WRONG, SOLVED, IGNORED }

    private final List<Integer> solution;
    private int pos;
    private int mistakes;
    private boolean solved;

    public SequenceLock(List<Integer> solution) {
        if (solution == null || solution.isEmpty()) throw new IllegalArgumentException("empty solution");
        this.solution = List.copyOf(solution);
    }

    public Result press(int index) {
        if (solved) return Result.IGNORED;
        if (pos > 0 && solution.get(pos - 1) == index && solution.get(pos) != index) return Result.IGNORED;
        if (solution.get(pos) == index) {
            pos++;
            if (pos == solution.size()) {
                solved = true;
                return Result.SOLVED;
            }
            return Result.PROGRESS;
        }
        mistakes++;
        pos = solution.get(0) == index ? 1 : 0;
        return Result.WRONG;
    }

    public int progress() {
        return pos;
    }

    public int length() {
        return solution.size();
    }

    public int mistakes() {
        return mistakes;
    }

    public boolean solved() {
        return solved;
    }

    public void reset() {
        pos = 0;
        mistakes = 0;
        solved = false;
    }
}
