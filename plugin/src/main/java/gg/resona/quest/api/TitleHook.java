package gg.resona.quest.api;

import gg.resona.profile.PlayerSession;

/**
 * Titles, registered by the progression module through {@code QuestService.setTitleHook}. Titles earned while no
 * hook is registered are kept on the character and granted when one registers.
 */
public interface TitleHook {

    void grant(PlayerSession session, String titleId);

    /** Content check: false for a title id the hook does not know. */
    default boolean knows(String titleId) {
        return true;
    }
}
