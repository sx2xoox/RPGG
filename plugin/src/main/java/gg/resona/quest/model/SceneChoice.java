package gg.resona.quest.model;

import java.util.List;
import java.util.Map;

/**
 * A stance the player takes in a quest scene. Picking it shows {@code reply}, sets {@code flags} (dialogue flags,
 * always {@code quest.*}) and grants {@code reputation}.
 */
public record SceneChoice(String label, String tooltip, List<String> reply, Map<String, Integer> flags,
                          Map<String, Integer> reputation) {

    public SceneChoice {
        reply = List.copyOf(reply);
        flags = Map.copyOf(flags);
        reputation = Map.copyOf(reputation);
    }
}
