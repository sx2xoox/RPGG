package gg.resona.dungeon.logic;

import java.util.Arrays;
import java.util.OptionalInt;

/**
 * Instance slots on the rift world grid. A slot is FREE, ACTIVE (a run owns it) or CLEANING (blocks being removed in
 * the background). Slots are reused lowest-first, so the world stays compact. Main thread.
 */
public final class SlotAllocator {

    public enum State { FREE, ACTIVE, CLEANING }

    private final State[] states;

    public SlotAllocator(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        states = new State[capacity];
        Arrays.fill(states, State.FREE);
    }

    public int capacity() {
        return states.length;
    }

    /** Claims the lowest free slot. Empty when every slot is active or still cleaning. */
    public OptionalInt acquire() {
        for (int i = 0; i < states.length; i++) {
            if (states[i] == State.FREE) {
                states[i] = State.ACTIVE;
                return OptionalInt.of(i);
            }
        }
        return OptionalInt.empty();
    }

    /** ACTIVE → CLEANING. */
    public void startCleaning(int slot) {
        check(slot, State.ACTIVE);
        states[slot] = State.CLEANING;
    }

    /** CLEANING (or ACTIVE when nothing was built) → FREE. */
    public void release(int slot) {
        if (states[slot] == State.FREE) throw new IllegalStateException("slot " + slot + " already free");
        states[slot] = State.FREE;
    }

    public State state(int slot) {
        return states[slot];
    }

    public int count(State s) {
        int n = 0;
        for (State st : states) if (st == s) n++;
        return n;
    }

    private void check(int slot, State expected) {
        if (states[slot] != expected) throw new IllegalStateException("slot " + slot + " is " + states[slot] + ", expected " + expected);
    }

    /**
     * Block origin {x, z} of a slot: slots fill rows of {@code perRow} on a {@code spacing} grid starting one spacing
     * away from the world origin.
     */
    public static int[] origin(int slot, int spacing, int perRow) {
        int row = slot / perRow, col = slot % perRow;
        return new int[]{spacing + col * spacing, spacing + row * spacing};
    }
}
