package gg.resona.npc.model;

import java.util.Locale;

/**
 * What an NPC is to the player, decided by its role icon alone (docs/modules/npc_presentation.md §4.2). Name plates
 * colour the role line and gems by kind; dialogue portraits pick their generic fallback by kind. An NPC without a role
 * icon is a resident.
 */
public enum NpcKind {
    /** Shops and trade: merchant, market, blacksmith. */
    MERCHANT,
    /** Services: bank, guild, guide (boards, lighthouse). */
    FACILITY,
    /** Class trainers. */
    TRAINER,
    /** Rift wardens. */
    RIFT,
    /** Guards and knights. */
    GUARD,
    /** Everyone else. */
    RESIDENT;

    /** Kind of an NPC. */
    public static NpcKind of(NpcDef d) {
        return ofIcon(d.roleIcon());
    }

    /**
     * Kind of a role icon: a glyph name ({@code icon.ui.npc_merchant}) or a bare content id ({@code merchant}).
     * Null, blank or unknown icons are residents.
     */
    public static NpcKind ofIcon(String icon) {
        String id = iconId(icon);
        if (id == null) return RESIDENT;
        return switch (id) {
            case "merchant", "market", "blacksmith" -> MERCHANT;
            case "banker", "guild", "guide" -> FACILITY;
            case "trainer" -> TRAINER;
            case "rift" -> RIFT;
            case "guard" -> GUARD;
            default -> RESIDENT;
        };
    }

    /** The bare icon id ({@code merchant}) of a role icon glyph name, or null. */
    public static String iconId(String icon) {
        if (icon == null || icon.isBlank()) return null;
        String s = icon.toLowerCase(Locale.ROOT);
        int i = s.lastIndexOf("npc_");
        if (i >= 0) return s.substring(i + 4);
        return s.contains(".") ? null : s;
    }

    /** Lower-case id ({@code merchant}). */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
