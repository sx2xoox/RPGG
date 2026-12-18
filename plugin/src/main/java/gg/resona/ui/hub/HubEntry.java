package gg.resona.ui.hub;

import org.bukkit.Material;

/**
 * One tile of the main menu ({@code content/main_menu/*.yml}).
 *
 * @param slot     container slot (0..53, not the reserved bottom-bar slots 45/49/53)
 * @param model    item model under {@code resona:} (vanilla {@code fallback} until the pack has it)
 * @param name     MiniMessage name, or null to use lang {@code ui.hub.entry.<id>.name}
 * @param lore     MiniMessage description, or null to use lang {@code ui.hub.entry.<id>.lore}
 * @param badge    attention counter shown on the tile, or null
 * @param order    sort key for operators listing entries (lower first); display position is {@code slot}
 * @param requires module id the tile needs (hidden while that module is disabled), or null
 */
public record HubEntry(String id, int slot, String model, Material fallback, String name, String lore,
                       HubTarget target, Badge badge, int order, String requires) {

    /** Counters that light a tile (glint + "N new" line). */
    public enum Badge {
        ATTRIBUTE_POINTS, SKILL_POINTS, TALENT_POINTS, CONSTELLATION_POINTS, REPUTATION_REWARDS, MAIL_UNREAD;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public static Badge parse(String raw) {
            try {
                return valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    public String nameKey() {
        return "ui.hub.entry." + id + ".name";
    }

    public String loreKey() {
        return "ui.hub.entry." + id + ".lore";
    }
}
