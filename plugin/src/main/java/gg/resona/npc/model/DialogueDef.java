package gg.resona.npc.model;

import java.util.List;
import java.util.Map;

/**
 * A conversation graph ({@code content/dialogues}).
 *
 * @param npc     NPC whose name/portrait the nodes use by default (may be null for shared dialogues)
 * @param entries where a conversation starts: the first entry whose condition holds (the last one should be unconditional)
 * @param nodes   by id, in file order
 */
public record DialogueDef(String id, String npc, List<Entry> entries, Map<String, DialogueNode> nodes) {

    public record Entry(Condition condition, String node) {
    }

    public DialogueDef {
        entries = List.copyOf(entries);
        nodes = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(nodes));
    }
}
