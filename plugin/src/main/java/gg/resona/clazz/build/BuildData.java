package gg.resona.clazz.build;

import gg.resona.profile.DataKey;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Persistent build choices. {@code clazz.build} (character) and {@code clazz.build.account} (account). */
public final class BuildData {

    public static final DataKey<Chosen> CHARACTER = DataKey.character("clazz.build", Chosen.class, Chosen::new);
    public static final DataKey<Unlocks> ACCOUNT = DataKey.account("clazz.build.account", Unlocks.class, Unlocks::new);

    private BuildData() {
    }

    /** Engravings worn per skill and the borrowed (crossed) skill. */
    public static final class Chosen {
        /** skill id → engraving id. */
        public Map<String, String> engraved = new HashMap<>();
        /** Crossed skill id, or null. */
        public String cross;
        /** Wall clock of the last cross change (ms). */
        public long crossChangedAt;
        /** Resonance attribute (element id), or null. */
        public String attribute;

        public Chosen normalize() {
            if (engraved == null) engraved = new HashMap<>();
            engraved.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null || e.getValue().isEmpty());
            if (cross != null && cross.isEmpty()) cross = null;
            if (Attribute.parse(attribute) == null) attribute = null;
            return this;
        }
    }

    /** Unlocked engravings and skill mastery (kills credited to a skill) shared by every character. */
    public static final class Unlocks {
        public Set<String> unlocked = new HashSet<>();
        public Map<String, Integer> mastery = new HashMap<>();

        public Unlocks normalize() {
            if (unlocked == null) unlocked = new HashSet<>();
            if (mastery == null) mastery = new HashMap<>();
            unlocked.remove(null);
            mastery.values().removeIf(v -> v == null || v < 0);
            return this;
        }

        public int mastery(String skill) {
            Integer v = mastery.get(skill);
            return v == null ? 0 : v;
        }
    }
}
