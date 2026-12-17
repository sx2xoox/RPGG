package gg.resona.quest.api;

import gg.resona.profile.PlayerSession;

/**
 * Faction reputation, registered by the progression module through {@code QuestService.setReputationHook}.
 * Reputation earned while no hook is registered is kept on the character and paid when one registers.
 */
public interface ReputationHook {

    /** Adds (or with a negative amount removes) reputation. {@code reason} is e.g. {@code quest:ch1_04_mill}. */
    void add(PlayerSession session, String faction, int amount, String reason);

    /** Content check: false for a faction id the hook does not know. */
    default boolean knows(String faction) {
        return true;
    }
}
