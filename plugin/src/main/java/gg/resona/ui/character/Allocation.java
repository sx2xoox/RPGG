package gg.resona.ui.character;

/**
 * Attribute allocation clicks of the character sheet: left = +1, right = +5, shift-click = every unspent point.
 * Pure; the menu passes the result to {@code AttributeService.allocate}, which validates again.
 */
public final class Allocation {

    public enum Mode { ONE, FIVE, ALL }

    private Allocation() {
    }

    public static Mode mode(boolean shift, boolean right) {
        if (shift) return Mode.ALL;
        return right ? Mode.FIVE : Mode.ONE;
    }

    /** Points to spend for a click, never more than {@code unspent}; 0 when nothing can be spent. */
    public static int amount(Mode mode, int unspent) {
        if (unspent <= 0) return 0;
        return switch (mode) {
            case ONE -> 1;
            case FIVE -> Math.min(5, unspent);
            case ALL -> unspent;
        };
    }
}
