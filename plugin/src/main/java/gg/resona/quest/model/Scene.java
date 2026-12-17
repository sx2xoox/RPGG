package gg.resona.quest.model;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A short quest conversation: the speaker's lines (one paragraph each, MiniMessage) and optional stances to pick.
 * {@code npc} null = the NPC the scene belongs to (giver, turn-in NPC or the TALK objective's NPC).
 */
public record Scene(@Nullable String npc, List<String> lines, List<SceneChoice> choices) {

    public static final Scene EMPTY = new Scene(null, List.of(), List.of());

    public Scene {
        lines = List.copyOf(lines);
        choices = List.copyOf(choices);
    }

    public boolean isEmpty() {
        return lines.isEmpty() && choices.isEmpty();
    }
}
