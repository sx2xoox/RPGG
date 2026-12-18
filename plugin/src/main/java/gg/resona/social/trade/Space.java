package gg.resona.social.trade;

import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Inventory space simulation on a copy of storage contents (merge into similar stacks, then empty slots). */
public final class Space {

    private Space() {
    }

    /** Whether every stack fits into {@code sim} (modified). */
    public static boolean fits(ItemStack[] sim, List<ItemStack> stacks) {
        for (ItemStack s : stacks) {
            if (s == null || s.isEmpty()) continue;
            int left = s.getAmount();
            for (int i = 0; i < sim.length && left > 0; i++) {
                ItemStack t = sim[i];
                if (t == null || t.isEmpty() || !t.isSimilar(s)) continue;
                int add = Math.min(Math.max(0, t.getMaxStackSize() - t.getAmount()), left);
                t.setAmount(t.getAmount() + add);
                left -= add;
            }
            for (int i = 0; i < sim.length && left > 0; i++) {
                if (sim[i] == null || sim[i].isEmpty()) {
                    ItemStack put = s.clone();
                    int n = Math.min(s.getMaxStackSize(), left);
                    put.setAmount(n);
                    sim[i] = put;
                    left -= n;
                }
            }
            if (left > 0) return false;
        }
        return true;
    }
}
