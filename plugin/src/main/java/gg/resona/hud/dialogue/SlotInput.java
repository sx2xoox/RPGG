package gg.resona.hud.dialogue;

import java.util.List;
import java.util.function.IntPredicate;

/**
 * Hotbar input without a cursor (docs/modules/hud_dialogue.md §7.2). During a conversation the held slot is parked on
 * slot 5, 6 or 7 (keys 6–8), every slot change is cancelled and read as either a number key 1–4 (slots 0–3) or a
 * wheel step (park ± 1). Pure logic.
 *
 * <p>The client can roll the wheel several slots before the server's correction arrives: from park 6 a fast roll down
 * sends 7, 8, 0. Reading that 0 as key 1 would highlight (or confirm) the first choice, so every change within
 * {@link #WHEEL_WINDOW} ticks of a wheel step is a wheel step too, one row per change, direction = sign of the
 * circular distance from the park slot.
 */
public final class SlotInput {

    /** Ticks after a wheel step during which every slot change is read as the wheel. */
    public static final int WHEEL_WINDOW = 3;

    public enum Kind { NUMBER, WHEEL, IGNORE }

    /** A decoded slot change: number row 0–3, or wheel direction ±1. */
    public record Decoded(Kind kind, int value) {
        static final Decoded IGNORE = new Decoded(Kind.IGNORE, 0);
    }

    private final int park;
    private long lastWheel = Long.MIN_VALUE / 2;

    public SlotInput(int park) {
        this.park = park;
    }

    public int park() {
        return park;
    }

    /**
     * Picks the park slot: the held slot when it is one of {@code order} and empty, else the first empty slot of
     * {@code order}, else the first of {@code order}. Only slots 5–7 keep keys 1–4 and the wheel apart.
     */
    public static int choosePark(int held, List<Integer> order, IntPredicate empty) {
        List<Integer> slots = order.stream().filter(s -> s >= 5 && s <= 7).toList();
        if (slots.isEmpty()) slots = List.of(6, 5, 7);
        if (slots.contains(held) && empty.test(held)) return held;
        for (int s : slots) if (empty.test(s)) return s;
        return slots.getFirst();
    }

    /** Circular distance from the park slot to {@code slot}, in −4 … 4. */
    public int distance(int slot) {
        int d = Math.floorMod(slot - park, 9);
        return d > 4 ? d - 9 : d;
    }

    /** Reads one cancelled slot change to {@code slot} at tick {@code now}. */
    public Decoded decode(int slot, long now) {
        int d = distance(slot);
        if (now - lastWheel <= WHEEL_WINDOW) {
            if (d == 0) return Decoded.IGNORE;
            lastWheel = now;
            return new Decoded(Kind.WHEEL, Integer.signum(d));
        }
        if (slot >= 0 && slot <= 3) return new Decoded(Kind.NUMBER, slot);
        if (d != 0 && Math.abs(d) <= 2) {
            lastWheel = now;
            return new Decoded(Kind.WHEEL, Integer.signum(d));
        }
        return Decoded.IGNORE;
    }
}
