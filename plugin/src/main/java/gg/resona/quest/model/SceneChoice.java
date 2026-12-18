package gg.resona.quest.model;

import java.util.List;
import java.util.Map;

/**
 * A stance the player takes in a quest scene. Picking it shows {@code reply}, sets {@code flags} (dialogue flags,
 * always {@code quest.*}), grants {@code reputation} and pays {@code rewards} (only xp, gold, items and titles; paid
 * once, when the stance is applied — a TALK scene when its objective completes, a hand-in scene when the turn-in
 * succeeds). docs/modules/diversity_activities.md §1.
 */
public record SceneChoice(String label, String tooltip, List<String> reply, Map<String, Integer> flags,
                          Map<String, Integer> reputation, Rewards rewards) {

    public SceneChoice {
        reply = List.copyOf(reply);
        flags = Map.copyOf(flags);
        reputation = Map.copyOf(reputation);
        rewards = rewards == null ? Rewards.NONE : rewards;
    }

    public SceneChoice(String label, String tooltip, List<String> reply, Map<String, Integer> flags,
                       Map<String, Integer> reputation) {
        this(label, tooltip, reply, flags, reputation, Rewards.NONE);
    }
}
