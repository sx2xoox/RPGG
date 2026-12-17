package gg.resona.quest.model;

import gg.resona.item.model.Rarity;
import org.jetbrains.annotations.Nullable;

/**
 * An item reward. Gear is generated at {@code itemLevel} (0 = the quest level, clamped to the item's range) with
 * {@code rarity} (null = rolled); stackables come {@code amount} at a time.
 */
public record RewardItem(String item, int amount, @Nullable Rarity rarity, int itemLevel) {

    public RewardItem {
        amount = Math.max(1, amount);
        itemLevel = Math.max(0, itemLevel);
    }
}
