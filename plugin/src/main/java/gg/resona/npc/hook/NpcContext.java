package gg.resona.npc.hook;

/** Which conversation a hook was called from. */
public record NpcContext(String npcId, String dialogueId, String nodeId) {
}
