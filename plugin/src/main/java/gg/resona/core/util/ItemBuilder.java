package gg.resona.core.util;

import gg.resona.core.text.Text;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * Fluent builder over Paper data components. Names/lore built from MiniMessage strings are
 * non-italic by default. {@link #model(String)} sets the {@code item_model} component to a
 * resource-pack item definition ({@code resona:<id>}).
 */
public final class ItemBuilder {

    private final ItemStack stack;
    private final List<Component> lore = new ArrayList<>();
    private boolean loreTouched;

    private ItemBuilder(ItemStack stack) {
        this.stack = stack;
    }

    public static ItemBuilder of(Material material) {
        return new ItemBuilder(ItemStack.of(material));
    }

    public static ItemBuilder of(ItemStack base) {
        return new ItemBuilder(base.clone());
    }

    public ItemBuilder amount(int amount) {
        stack.setAmount(Math.clamp(amount, 1, stack.getMaxStackSize()));
        return this;
    }

    public ItemBuilder name(Component name) {
        stack.setData(DataComponentTypes.CUSTOM_NAME, Text.noItalic(name));
        return this;
    }

    public ItemBuilder name(String miniMessage) {
        return name(Text.item(miniMessage));
    }

    public ItemBuilder lore(Component line) {
        loreTouched = true;
        lore.add(Text.noItalic(line));
        return this;
    }

    public ItemBuilder lore(String miniMessage) {
        return lore(Text.item(miniMessage));
    }

    public ItemBuilder lore(List<Component> lines) {
        loreTouched = true;
        for (Component c : lines) lore.add(Text.noItalic(c));
        return this;
    }

    public ItemBuilder blankLine() {
        return lore(Component.empty());
    }

    /** Points the item at a resource pack item model definition. Accepts "id" or "ns:id". */
    public ItemBuilder model(String id) {
        if (id == null || id.isEmpty()) return this;
        stack.setData(DataComponentTypes.ITEM_MODEL, id.contains(":") ? Key.key(id) : Key.key("resona", id));
        return this;
    }

    /** Custom tooltip frame from the pack ({@code assets/resona/textures/gui/sprites/tooltip/<id>_*}). */
    public ItemBuilder tooltipStyle(String id) {
        if (id == null || id.isEmpty()) return this;
        stack.setData(DataComponentTypes.TOOLTIP_STYLE, Key.key("resona", id));
        return this;
    }

    public ItemBuilder glint(boolean glint) {
        stack.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, glint);
        return this;
    }

    /** Hides vanilla tooltip sections (attributes, enchantments, unbreakable, etc.). */
    public ItemBuilder hideVanillaTooltip() {
        stack.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay()
                .addHiddenComponents(DataComponentTypes.ATTRIBUTE_MODIFIERS, DataComponentTypes.ENCHANTMENTS,
                        DataComponentTypes.UNBREAKABLE, DataComponentTypes.DYED_COLOR, DataComponentTypes.TRIM,
                        DataComponentTypes.STORED_ENCHANTMENTS, DataComponentTypes.POTION_CONTENTS,
                        DataComponentTypes.BANNER_PATTERNS, DataComponentTypes.BASE_COLOR,
                        // icon materials of skills (firework rocket, music disc, goat horn) carry their own lines
                        DataComponentTypes.FIREWORKS, DataComponentTypes.FIREWORK_EXPLOSION,
                        DataComponentTypes.JUKEBOX_PLAYABLE, DataComponentTypes.INSTRUMENT)
                .build());
        return this;
    }

    public ItemBuilder hideTooltip() {
        stack.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
        return this;
    }

    public ItemBuilder unbreakable() {
        stack.setData(DataComponentTypes.UNBREAKABLE);
        return this;
    }

    public ItemBuilder maxStack(int size) {
        stack.setData(DataComponentTypes.MAX_STACK_SIZE, Math.clamp(size, 1, 99));
        return this;
    }

    public <T, Z> ItemBuilder pdc(NamespacedKey key, PersistentDataType<T, Z> type, Z value) {
        stack.editPersistentDataContainer(pdc -> pdc.set(key, type, value));
        return this;
    }

    /** Marks the stack as a GUI-only item; any such item found outside a menu is deleted. */
    public ItemBuilder menuItem() {
        return pdc(Keys.MENU_ITEM, PersistentDataType.BYTE, (byte) 1);
    }

    public ItemStack build() {
        if (loreTouched) stack.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        return stack;
    }
}
