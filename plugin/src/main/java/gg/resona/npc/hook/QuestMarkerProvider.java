package gg.resona.npc.hook;

import gg.resona.profile.PlayerSession;

/**
 * Supplies the quest marker one player sees above an NPC. Registered by the quest module through
 * {@code NpcService.setQuestMarkerProvider}. Called on the main thread, at most once per player and NPC per
 * marker sweep (default once a second for NPCs within marker range) and after {@code NpcService.refreshMarkers}.
 * Must be cheap: answer from cached quest state, never from the database.
 */
@FunctionalInterface
public interface QuestMarkerProvider {
    QuestMarker marker(PlayerSession session, String npcId);
}
