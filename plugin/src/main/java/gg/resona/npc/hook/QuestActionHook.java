package gg.resona.npc.hook;

import gg.resona.profile.PlayerSession;
import org.jetbrains.annotations.Nullable;

/**
 * Quest integration used by dialogue conditions ({@code quest}) and actions ({@code quest_accept},
 * {@code quest_turnin}). Registered by the quest module through {@code DialogueService.setQuestHook}.
 * All methods run on the main thread with an active character session.
 */
public interface QuestActionHook {

    /** Current state of a quest for the character. */
    QuestState state(PlayerSession session, String questId);

    /**
     * Accepts a quest. Returns true when it was accepted; on refusal the hook tells the player why
     * (it owns those messages).
     */
    boolean accept(PlayerSession session, String questId, String npcId);

    /** Turns a finished quest in (rewards are the hook's job). Returns true on success. */
    boolean turnIn(PlayerSession session, String questId, String npcId);

    /** Content check for a quest id named in a dialogue: null when it exists, otherwise the problem. */
    default @Nullable String validate(String questId) {
        return null;
    }
}
