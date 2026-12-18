package gg.resona.ui.menu;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import org.bukkit.inventory.ItemStack;

/**
 * Visual states of GUI icons that the resource pack resolves on the client.
 *
 * <p>{@link #dim}: icons whose model id matches a pattern in {@code resourcepack/items/ui_states.yml}
 * (skills, spec crests, feature badges) switch to a grey copy when {@code custom_model_data.strings[0]}
 * is {@code "dim"}. Use it for "exists but not yours yet" (unlearned skill, locked feature); the tooltip
 * still says why. Icons without a dim model ignore the marker and render normally.
 */
public final class IconState {

    public static final String DIM = "dim";

    private IconState() {
    }

    /** Marks the icon as unavailable (grey). Returns the same stack for chaining. */
    public static ItemStack dim(ItemStack icon) {
        if (icon == null || icon.isEmpty()) return icon;
        icon.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addString(DIM).build());
        return icon;
    }

    /** {@link #dim} when {@code when} is true. */
    public static ItemStack dimIf(ItemStack icon, boolean when) {
        return when ? dim(icon) : icon;
    }
}
