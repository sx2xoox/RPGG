package gg.resona.profession.craft;

import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.Map;

/**
 * Ingredient counting and removal over the 36 storage slots (hotbar + main inventory). Armor, off-hand and gear
 * instances are never used as ingredients. Main thread; counting and removal happen in the same tick.
 */
public final class Inventories {

    private Inventories() {
    }

    /** Item id → amount of every stackable custom item in storage. */
    public static Map<String, Integer> counts(Player p, ItemService items) {
        Map<String, Integer> out = new HashMap<>();
        for (ItemStack st : p.getInventory().getStorageContents()) {
            String id = stackableId(st, items);
            if (id != null) out.merge(id, st.getAmount(), Integer::sum);
        }
        return out;
    }

    public static int count(Player p, ItemService items, String itemId) {
        int n = 0;
        for (ItemStack st : p.getInventory().getStorageContents()) {
            if (itemId.equals(stackableId(st, items))) n += st.getAmount();
        }
        return n;
    }

    /** Removes up to {@code amount}; returns how many were removed (smallest stacks first). */
    public static int remove(Player p, ItemService items, String itemId, int amount) {
        PlayerInventory inv = p.getInventory();
        ItemStack[] slots = inv.getStorageContents();
        int left = amount;
        while (left > 0) {
            int best = -1;
            for (int i = 0; i < slots.length; i++) {
                ItemStack st = slots[i];
                if (st == null || !itemId.equals(stackableId(st, items))) continue;
                if (best < 0 || st.getAmount() < slots[best].getAmount()) best = i;
            }
            if (best < 0) break;
            ItemStack st = slots[best];
            int take = Math.min(left, st.getAmount());
            left -= take;
            if (take >= st.getAmount()) {
                slots[best] = null;
                inv.setItem(best, null);
            } else {
                st.setAmount(st.getAmount() - take);
                inv.setItem(best, st);
            }
        }
        return amount - left;
    }

    private static String stackableId(ItemStack st, ItemService items) {
        if (st == null || st.isEmpty()) return null;
        String id = items.defId(st).orElse(null);
        if (id == null) return null;
        ItemDef def = items.def(id).orElse(null);
        return def == null || def.isGear() ? null : id;
    }
}
