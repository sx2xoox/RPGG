package gg.resona.npc.logic;

import gg.resona.npc.data.NpcCharacterData;
import gg.resona.npc.model.Action;

/**
 * Flag arithmetic on a character's {@link NpcCharacterData}. Values are non-negative ints; 0 removes the flag so
 * the stored map only holds flags that are set. Flag values are capped so a looping dialogue cannot overflow them.
 */
public final class Flags {

    public static final int MAX = 1_000_000;

    private Flags() {
    }

    public static int get(NpcCharacterData d, String key) {
        Integer v = d.flags.get(key);
        return v == null ? 0 : v;
    }

    public static void set(NpcCharacterData d, String key, int value) {
        int v = Math.clamp(value, 0, MAX);
        if (v == 0) d.flags.remove(key);
        else d.flags.put(key, v);
    }

    public static void add(NpcCharacterData d, String key, int by) {
        long next = (long) get(d, key) + by;
        set(d, key, (int) Math.clamp(next, 0, MAX));
    }

    /** Applies a flag action; returns false for actions that are not flag operations. */
    public static boolean apply(NpcCharacterData d, Action a) {
        switch (a) {
            case Action.SetFlag s -> set(d, s.key(), s.value());
            case Action.AddFlag s -> add(d, s.key(), s.by());
            case Action.ClearFlag s -> d.flags.remove(s.key());
            default -> {
                return false;
            }
        }
        return true;
    }

    /**
     * Claims a one-time reward: true (and the flag is set) when it was not claimed before. Used by
     * {@code give_item} so a looping dialogue can never hand out the same reward twice.
     */
    public static boolean claim(NpcCharacterData d, String onceKey) {
        if (get(d, onceKey) > 0) return false;
        set(d, onceKey, 1);
        return true;
    }
}
