package gg.resona.item.forge;

import gg.resona.item.ItemService;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;

/** Counting, removing and space checks on a player's storage slots (0..35). Main thread only. */
final class InventoryOps {
    private InventoryOps() {
    }

    static int count(PlayerInventory inv, ItemService items, String defId) {
        if (defId == null) return 0;
        int n = 0;
        for (int i = 0; i < Selection.STORAGE_SLOTS; i++) {
            ItemStack s = inv.getItem(i);
            if (s != null && defId.equals(items.defId(s).orElse(null)) && !items.uid(s).isPresent()) n += s.getAmount();
        }
        return n;
    }

    /** Removes {@code amount} stackables of {@code defId}; all-or-nothing. */
    static boolean remove(PlayerInventory inv, ItemService items, String defId, int amount) {
        if (amount <= 0) return true;
        if (count(inv, items, defId) < amount) return false;
        int left = amount;
        for (int i = Selection.STORAGE_SLOTS - 1; i >= 0 && left > 0; i--) {
            ItemStack s = inv.getItem(i);
            if (s == null || !defId.equals(items.defId(s).orElse(null)) || items.uid(s).isPresent()) continue;
            int take = Math.min(left, s.getAmount());
            left -= take;
            if (take == s.getAmount()) inv.setItem(i, null);
            else {
                ItemStack copy = s.clone();
                copy.setAmount(s.getAmount() - take);
                inv.setItem(i, copy);
            }
        }
        return true;
    }

    /** Whether every stack fits into storage (merging into similar stacks first). Does not change anything. */
    static boolean fits(PlayerInventory inv, List<ItemStack> stacks) {
        ItemStack[] sim = new ItemStack[Selection.STORAGE_SLOTS];
        for (int i = 0; i < sim.length; i++) {
            ItemStack s = inv.getItem(i);
            sim[i] = s == null || s.isEmpty() ? null : s.clone();
        }
        for (ItemStack add : stacks) {
            if (add == null || add.isEmpty()) continue;
            int left = add.getAmount();
            for (int i = 0; i < sim.length && left > 0; i++) {
                ItemStack s = sim[i];
                if (s == null || !s.isSimilar(add)) continue;
                int room = s.getMaxStackSize() - s.getAmount();
                int put = Math.min(room, left);
                if (put > 0) {
                    s.setAmount(s.getAmount() + put);
                    left -= put;
                }
            }
            for (int i = 0; i < sim.length && left > 0; i++) {
                if (sim[i] != null) continue;
                ItemStack c = add.clone();
                int put = Math.min(left, c.getMaxStackSize());
                c.setAmount(put);
                sim[i] = c;
                left -= put;
            }
            if (left > 0) return false;
        }
        return true;
    }
}
