package gg.resona.social.common;

import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * GUI icons of the social menus. A {@code resona:} item model is used only when the bundled pack has it; otherwise a
 * vanilla carrier is shown (never the missing-model cube). Every icon is GUI-only ({@code resona:menu_item}).
 */
public final class Icons {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();
    private static volatile boolean indexed;

    private Icons() {
    }

    public static void loadModels(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream zin = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith(PREFIX) && n.endsWith(".json")) out.add(n.substring(PREFIX.length(), n.length() - 5));
                }
            } catch (Exception ex) {
                log.warning("[social] cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        indexed = !out.isEmpty();
    }

    /** Item models of the bundled pack (empty when the pack could not be read: then every model is assumed present). */
    public static Set<String> models() {
        return models;
    }

    public static boolean hasModel(String model) {
        return model != null && !model.isEmpty() && (!indexed || models.contains(model));
    }

    /** Pack model icon, or the vanilla fallback until the pack has the model. */
    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore) {
        boolean has = hasModel(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        if (has) b.model(model);
        return b.build();
    }

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore, boolean glint) {
        ItemStack s = icon(model, fallback, name, lore);
        if (glint) s.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    /** Player head of an online player (skin from the live profile, no web lookup), otherwise a plain head. */
    public static ItemStack head(Player online, Component name, List<Component> lore) {
        ItemBuilder b = ItemBuilder.of(Material.PLAYER_HEAD).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        ItemStack s = b.build();
        if (online != null) s.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(online.getPlayerProfile()));
        return s;
    }

    /**
     * Display copy of a real item: rendered for the viewer, extra lore appended, every item PDC key removed and marked
     * GUI-only so the copy can never act as the real item.
     */
    public static ItemStack display(ItemStack real, ItemService items, Player viewer, List<Component> extra) {
        ItemStack copy = real.clone();
        copy.setAmount(Math.max(1, Math.min(copy.getAmount(), copy.getMaxStackSize())));
        if (items != null && items.isCustom(copy)) items.render(copy, viewer);
        if (extra != null && !extra.isEmpty()) {
            List<Component> lore = new ArrayList<>();
            ItemLore existing = copy.getData(DataComponentTypes.LORE);
            if (existing != null) lore.addAll(existing.lines());
            lore.add(Component.empty());
            for (Component c : extra) lore.add(gg.resona.core.text.Text.noItalic(c));
            copy.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        }
        Key model = copy.getData(DataComponentTypes.ITEM_MODEL);
        if (model != null && "resona".equals(model.namespace()) && !hasModel(model.value())) copy.resetData(DataComponentTypes.ITEM_MODEL);
        copy.editPersistentDataContainer(pdc -> {
            pdc.remove(Keys.ITEM_ID);
            pdc.remove(Keys.ITEM_UID);
            pdc.remove(Keys.ITEM_DATA);
            pdc.remove(ItemService.RENDER_SIG);
            pdc.set(Keys.MENU_ITEM, PersistentDataType.BYTE, (byte) 1);
        });
        copy.unsetData(DataComponentTypes.EQUIPPABLE);
        copy.unsetData(DataComponentTypes.CONSUMABLE);
        copy.unsetData(DataComponentTypes.USE_COOLDOWN);
        return copy;
    }

    /** A GUI-only copy (never a real item). */
    public static boolean isMenuItem(ItemStack s) {
        return s != null && !s.isEmpty() && s.getPersistentDataContainer().has(Keys.MENU_ITEM, PersistentDataType.BYTE);
    }

    /** Display name of a stack (custom name, item name or the vanilla translation). */
    public static Component name(ItemStack s) {
        Component n = s.getData(DataComponentTypes.CUSTOM_NAME);
        if (n == null) n = s.getData(DataComponentTypes.ITEM_NAME);
        return n != null ? n : Component.translatable(s.translationKey());
    }

    /** Menu background glyph: the preferred one when the pack has it, else the fallback. */
    public static String background(String preferred, String fallback) {
        return gg.resona.core.text.Glyphs.has(preferred) ? preferred : fallback;
    }
}
