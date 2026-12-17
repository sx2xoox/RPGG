package gg.resona.economy.common;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;

/** Room checks against a player's main storage (slots 0–35) without changing it. */
public final class InventorySpace {

    private InventorySpace() {
    }

    /** Whether every stack would fit (merging into similar stacks first, then empty slots). */
    public static boolean fits(PlayerInventory inv, List<ItemStack> stacks) {
        ItemStack[] sim = inv.getStorageContents().clone();
        for (int i = 0; i < sim.length; i++) if (sim[i] != null) sim[i] = sim[i].clone();
        for (ItemStack s : stacks) {
            if (s == null || s.isEmpty()) continue;
            int left = s.getAmount();
            int max = s.getMaxStackSize();
            for (int i = 0; i < sim.length && left > 0; i++) {
                ItemStack t = sim[i];
                if (t == null || t.isEmpty() || !t.isSimilar(s)) continue;
                int room = Math.max(0, t.getMaxStackSize() - t.getAmount());
                int add = Math.min(room, left);
                t.setAmount(t.getAmount() + add);
                left -= add;
            }
            for (int i = 0; i < sim.length && left > 0; i++) {
                if (sim[i] == null || sim[i].isEmpty()) {
                    ItemStack put = s.clone();
                    int n = Math.min(max, left);
                    put.setAmount(n);
                    sim[i] = put;
                    left -= n;
                }
            }
            if (left > 0) return false;
        }
        return true;
    }

    /** Empty main-storage slots. */
    public static int emptySlots(PlayerInventory inv) {
        int n = 0;
        for (ItemStack s : inv.getStorageContents()) if (s == null || s.isEmpty()) n++;
        return n;
    }
}
