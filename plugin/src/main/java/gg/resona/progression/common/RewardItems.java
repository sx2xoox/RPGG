package gg.resona.progression.common;

import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Item stacks paid by progression rewards (reputation rank claims, season tiers). Gear is generated at the
 * character's level, clamped to the definition's item level range, so a unique-effect accessory earned late
 * is not stuck at its minimum item level; anything else is created as a plain stack of {@code amount}.
 * Main thread only, like the services that call it.
 */
public final class RewardItems {

    private RewardItems() {
    }

    /** Item level a gear reward is generated at: the character level inside the definition's range. */
    public static int gearLevel(int itemLevelMin, int itemLevelMax, int characterLevel) {
        return Math.clamp(characterLevel, itemLevelMin, itemLevelMax);
    }

    /** The reward stack, or null when the item id is unknown. */
    public static @Nullable ItemStack create(ItemService items, String itemId, int amount, int characterLevel) {
        ItemDef def = items.def(itemId).orElse(null);
        if (def == null) return null;
        if (!def.isGear()) return items.create(itemId, Math.max(1, amount));
        int ilvl = gearLevel(def.itemLevelMin(), def.itemLevelMax(), characterLevel);
        return items.generate(itemId, ilvl, null, ThreadLocalRandom.current());
    }
}
