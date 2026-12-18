package gg.resona.cosmetic.wardrobe;

import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.Rarity;

import java.util.List;

/**
 * One look of the wardrobe: a group of item definitions of the same kind that share item model and equipment asset.
 * {@code id} is the first item of the group (lowest level); {@code items} every member (owning any unlocks it).
 */
public record Appearance(String id, String kind, EquipSlot slot, String model, String asset, String name, Rarity rarity,
                         int level, List<String> items) {

    public Appearance {
        items = List.copyOf(items);
    }
}
