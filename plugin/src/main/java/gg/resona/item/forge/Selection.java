package gg.resona.item.forge;

import gg.resona.core.util.Keys;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

/**
 * A gear item chosen in a forge menu. The item never leaves the player's inventory: the selection remembers its
 * slot, instance uid and the exact data JSON seen when it was chosen (or last changed by the forge). Every action
 * re-resolves it and refuses when anything differs (moved, dropped, traded, edited elsewhere, character switched),
 * so a stale preview can never be committed and nothing can be duplicated or lost on close, quit or crash.
 */
public record Selection(int slot, String uid, String json) {

    /** Player storage + hotbar slots the forge accepts (0..35). */
    public static final int STORAGE_SLOTS = 36;

    /** Selection of the gear stack in {@code slot}, or null when it is not readable gear. */
    public static Selection of(int slot, ItemStack stack) {
        if (slot < 0 || slot >= STORAGE_SLOTS || stack == null || stack.isEmpty()) return null;
        var pdc = stack.getPersistentDataContainer();
        String uid = pdc.get(Keys.ITEM_UID, PersistentDataType.STRING);
        String json = pdc.get(Keys.ITEM_DATA, PersistentDataType.STRING);
        if (uid == null || json == null) return null;
        return new Selection(slot, uid, json);
    }

    /** A copy of the live stack when it still matches exactly, else null. */
    public ItemStack resolve(PlayerInventory inv) {
        ItemStack s = inv.getItem(slot);
        if (s == null || s.isEmpty() || s.getAmount() != 1) return null;
        var pdc = s.getPersistentDataContainer();
        if (!uid.equals(pdc.get(Keys.ITEM_UID, PersistentDataType.STRING))) return null;
        if (!json.equals(pdc.get(Keys.ITEM_DATA, PersistentDataType.STRING))) return null;
        return s.clone();
    }

    /** Same slot and uid after the forge wrote {@code updated} back. */
    public Selection after(ItemStack updated) {
        Selection s = of(slot, updated);
        return s != null && s.uid.equals(uid) ? s : null;
    }
}
