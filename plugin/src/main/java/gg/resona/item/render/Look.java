package gg.resona.item.render;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Cosmetic override of how one equipped gear stack looks (wardrobe appearance, dye). Applied by the renderer on top of
 * the real item for the holder only: item model, equipment asset and dye colour change; name, lore, stats, rarity and
 * tooltip frame stay the real item's. Never stored on the item (see {@link TooltipContext#looks()}).
 *
 * @param model     item model ({@code resona:} path) to draw instead, or null to keep the item's own
 * @param asset     equipment asset to wear instead, or null to keep the item's own
 * @param hideAsset wear no equipment asset at all (hidden helmet: the item model's head context draws nothing)
 * @param dye       RGB dye for the asset's dyeable layer, or null for none
 * @param note      tooltip line appended under the real lore ("외형: …"), or null
 */
public record Look(@Nullable String model, @Nullable String asset, boolean hideAsset, @Nullable Integer dye,
                   @Nullable Component note) {

    /** Stable hash for render signatures (the note text is derived from the other fields). */
    public int signature() {
        return java.util.Objects.hash(model, asset, hideAsset, dye);
    }
}
