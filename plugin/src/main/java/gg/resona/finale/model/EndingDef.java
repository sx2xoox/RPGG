package gg.resona.finale.model;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An ending sequence ({@code content/endings/*.yml}): beats shown in order, each only when its flag conditions hold at
 * the moment the sequence reaches it (so a choice made in one beat steers the next ones).
 *
 * @param voices speakers that are not NPCs (id → shown name), drawn with the narration portrait
 */
public record EndingDef(String id, Map<String, String> voices, List<Beat> beats) {

    public EndingDef {
        voices = Map.copyOf(voices);
        beats = List.copyOf(beats);
    }

    /**
     * @param when   flag key → allowed values (0 = flag not set); every key must match
     * @param place  small text in the name tab while this beat shows (a place), or null
     * @param choice a question at the end of the beat's lines, or null
     */
    public record Beat(String id, Map<String, Set<Integer>> when, @Nullable String place, List<Line> lines,
                       @Nullable Choice choice) {
        public Beat {
            when = Map.copyOf(when);
            lines = List.copyOf(lines);
        }
    }

    /** One page: {@code speaker} is an NPC id, a voice id, or null for narration. */
    public record Line(@Nullable String speaker, String text) {
    }

    /**
     * A question the player answers: the picked option's value is stored in {@code flag}, then its reply lines play.
     */
    public record Choice(String flag, @Nullable String speaker, String prompt, List<Option> options) {
        public Choice {
            options = List.copyOf(options);
        }
    }

    public record Option(int value, String label, List<Line> reply) {
        public Option {
            reply = List.copyOf(reply);
        }
    }
}
