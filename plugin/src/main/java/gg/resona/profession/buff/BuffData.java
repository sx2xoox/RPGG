package gg.resona.profession.buff;

import java.util.HashMap;
import java.util.Map;

/** Active buffs per kind id ("food", "elixir") (DataKey {@code profession.buffs}, Gson). */
public final class BuffData {

    public Map<String, Active> active = new HashMap<>();

    public static final class Active {
        /** Item id of the buff definition. */
        public String item;
        public long remainingMs;
        public long totalMs;
        /** Whether the low-time notice was shown. */
        public boolean warned;
    }

    public Map<String, Active> active() {
        if (active == null) active = new HashMap<>();
        return active;
    }
}
