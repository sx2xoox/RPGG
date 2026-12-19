package gg.resona.core.util;

import org.bukkit.NamespacedKey;

/** Persistent data keys. All keys live in the {@code resona} namespace. */
public final class Keys {
    private Keys() {
    }

    public static NamespacedKey of(String key) {
        return new NamespacedKey("resona", key);
    }

    // Shared keys used by more than one module.
    public static final NamespacedKey ITEM_ID = of("item_id");          // content id of a custom item
    public static final NamespacedKey ITEM_UID = of("item_uid");        // unique instance id (anti-dupe)
    public static final NamespacedKey ITEM_DATA = of("item_data");      // JSON payload of rolled data
    public static final NamespacedKey MENU_ITEM = of("menu_item");      // marks GUI-only items
    public static final NamespacedKey MOB_ID = of("mob_id");            // custom mob definition id
    public static final NamespacedKey MOB_LEVEL = of("mob_level");
    public static final NamespacedKey NPC_ID = of("npc_id");
    public static final NamespacedKey TRANSIENT = of("transient");      // entity removed on chunk load/startup
    public static final NamespacedKey NO_COMBAT = of("no_combat");      // living entity that is never a combatant (cosmetic mount)
}
