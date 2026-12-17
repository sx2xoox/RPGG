package gg.resona.npc.data;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Character data {@code npc.flags}: dialogue flags (story choices, one-time rewards) and the NPCs the character has
 * talked to. Gson POJO; add fields, never change types.
 */
public final class NpcCharacterData {
    /** Flag key → positive value. */
    public Map<String, Integer> flags = new HashMap<>();
    /** NPC ids the character has finished at least one conversation start with. */
    public Set<String> met = new HashSet<>();
}
