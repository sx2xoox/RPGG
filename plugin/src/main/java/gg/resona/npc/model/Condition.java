package gg.resona.npc.model;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dialogue condition tree (parsed from {@code if:} in dialogue YAML). Pure data; evaluated by
 * {@link gg.resona.npc.logic.Conditions} against {@link gg.resona.npc.logic.Facts}.
 */
public sealed interface Condition {

    /** Always true (no {@code if:}). */
    Condition TRUE = new All(List.of());

    record All(List<Condition> terms) implements Condition {
        public All {
            terms = List.copyOf(terms);
        }
    }

    record Any(List<Condition> terms) implements Condition {
        public Any {
            terms = List.copyOf(terms);
        }
    }

    record Not(Condition term) implements Condition {
    }

    /** Character level in [min, max]. */
    record Level(int min, int max) implements Condition {
    }

    /** Character class is one of {@code classes}. */
    record ClassIs(Set<String> classes) implements Condition {
        public ClassIs {
            classes = Set.copyOf(classes);
        }
    }

    /** Specialization is one of {@code specs}; the id {@code none} matches characters without one. */
    record SpecIs(Set<String> specs) implements Condition {
        public SpecIs {
            specs = Set.copyOf(specs);
        }
    }

    /** Character flag value in [min, max] (unset flags are 0). */
    record Flag(String key, int min, int max) implements Condition {
    }

    /** The character has talked to this NPC before (before the current conversation started). */
    record Met(String npc) implements Condition {
    }

    /** At least {@code amount} of a custom item in the inventory. */
    record Item(String item, int amount) implements Condition {
    }

    /** At least {@code amount} of a currency. */
    record Currency(gg.resona.core.economy.Currency currency, long amount) implements Condition {
    }

    /** The character has discovered a zone. */
    record Discovered(String zone) implements Condition {
    }

    /** A quest is in one of the states (quest hook). */
    record Quest(String quest, Set<gg.resona.npc.hook.QuestState> states) implements Condition {
        public Quest {
            states = Set.copyOf(states);
        }
    }

    /** Condition type owned by another module ({@link gg.resona.npc.hook.ConditionProvider}). */
    record Custom(String type, Map<String, String> args) implements Condition {
        public Custom {
            args = Map.copyOf(args);
        }
    }

    static boolean isTrue(Condition c) {
        return c instanceof All a && a.terms().isEmpty();
    }
}
