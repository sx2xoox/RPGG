package gg.resona.npc.model;

import java.util.Map;

/**
 * An NPC ({@code content/npcs}).
 *
 * @param name       display name (MiniMessage)
 * @param role       role line under the name ("무기상"), MiniMessage, may be empty
 * @param roleIcon   role icon glyph name ({@code icon.ui.npc_<role>}) or null
 * @param place      short place text for the dialogue header ("루멘 항구 · 시장"), may be empty
 * @param zone       zone id the NPC belongs to (lore index, validation), may be null
 * @param dialogue   conversation opened on right click, null = not talkable
 * @param portrait   portrait id ({@code screen.portrait.<portrait>}), defaults to the NPC id
 * @param pose       fixed pose name ({@code standing}, {@code sneaking}, {@code sleeping})
 * @param lookAt     turns the head toward the nearest player
 * @param scale      size multiplier (0.5-1.5, children / giants)
 * @param body       mob whose drawn body the NPC wears instead of a skin (the duelists), or null
 */
public record NpcDef(String id, String name, String role, String roleIcon, String place, String zone,
                     Placement placement, SkinSpec skin, Map<Equipment.Slot, Equipment> equipment, String dialogue,
                     String portrait, String pose, boolean lookAt, Gestures gestures, double scale, Voice voice,
                     boolean leftHanded, String body) {

    public NpcDef {
        equipment = Map.copyOf(equipment);
    }
}
