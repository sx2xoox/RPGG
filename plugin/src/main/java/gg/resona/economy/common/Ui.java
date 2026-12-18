package gg.resona.economy.common;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.economy.shop.Price;
import gg.resona.item.ItemService;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Menu icon and text helpers of the economy menus. Icons point at a {@code resona:} item model only when the bundled
 * pack has it (otherwise a vanilla carrier is shown, never the missing-model cube). Every icon is GUI-only
 * ({@code resona:menu_item}).
 */
public final class Ui {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();
    private static volatile boolean indexed;

    private Ui() {
    }

    /** Reads the item model index of the bundled resource pack. */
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
                log.warning("Cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        indexed = !out.isEmpty();
    }

    public static boolean hasModel(String model) {
        return model != null && !model.isEmpty() && (!indexed || models.contains(model));
    }

    // ------------------------------------------------------------------ text

    public static Component line(String key, TagResolver... r) {
        return Messages.item(key, r);
    }

    /** A multi-line lang entry (YAML list) as lore lines. */
    public static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    public static Component currencyIcon(Currency c) {
        return Glyphs.of("icon.currency." + c.id());
    }

    public static Component currencyName(Currency c) {
        return Messages.get("currency." + c.id());
    }

    /** "◎ 1,200 골드" */
    public static Component amount(Currency c, long amount) {
        return Messages.get("economy.price.part", Text.ph("icon", currencyIcon(c)), Text.ph("amount", Formats.integer(amount)),
                Text.ph("currency", currencyName(c)));
    }

    /** "◎ 1,200 골드 · ◇ 3 의뢰 증표"; "무료" for an empty price. */
    public static Component price(Price p) {
        if (p.isFree()) return Messages.get("economy.price.free");
        List<Component> parts = new ArrayList<>();
        for (Map.Entry<Currency, Long> e : p.amounts().entrySet()) parts.add(amount(e.getKey(), e.getValue()));
        return Component.join(JoinConfiguration.separator(Messages.get("economy.price.separator")), parts);
    }

    public static Material currencyMaterial(Currency c) {
        return switch (c) {
            case GOLD -> Material.GOLD_INGOT;
            case SHARD -> Material.PRISMARINE_CRYSTALS;
            case BOUNTY_TOKEN -> Material.NAME_TAG;
            case RIFT_CRYSTAL -> Material.AMETHYST_SHARD;
            case ARTISAN_SEAL -> Material.HONEYCOMB;
        };
    }

    // ------------------------------------------------------------------ icons

    /** Button with a pack model, or {@code fallback} until the pack has the model. */
    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore, boolean glint) {
        boolean has = hasModel(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(name).hideVanillaTooltip().menuItem();
        if (lore != null && !lore.isEmpty()) b.lore(lore);
        if (has) b.model(model);
        if (glint) b.glint(true);
        return b.build();
    }

    public static ItemStack icon(String model, Material fallback, Component name, List<Component> lore) {
        return icon(model, fallback, name, lore, false);
    }

    /**
     * Slot-45 button of the economy windows: "back" (runs {@code back}, e.g. reopens the hub the window came from) or
     * "close" when there is nowhere to return to.
     */
    public static gg.resona.ui.menu.Button closeOrBack(Player viewer, Runnable back) {
        if (back == null) {
            return gg.resona.ui.menu.Button.of(icon("gui/close", Material.BARRIER, line("economy.ui.close"), List.of()),
                    ctx -> viewer.closeInventory());
        }
        return gg.resona.ui.menu.Button.of(icon("gui/back", Material.ARROW, line("economy.ui.back"), List.of()), ctx -> back.run());
    }

    /** First model of {@code models} present in the pack, or the vanilla fallback. */
    public static ItemStack icon(List<String> models, Material fallback, Component name, List<Component> lore, boolean glint) {
        for (String m : models) if (indexed && Ui.models.contains(m)) return icon(m, fallback, name, lore, glint);
        return icon("", fallback, name, lore, glint);
    }

    public static ItemStack currencyPile(Currency c, Component name, List<Component> lore) {
        return icon("currency/" + c.id() + "_large", currencyMaterial(c), name, lore);
    }

    /**
     * Display copy of a real item: rendered for the viewer, {@code extra} lore appended, every item PDC key removed and
     * marked GUI-only so it can never act as the real item. The amount shown is clamped to the stack size.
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
            for (Component c : extra) lore.add(Text.noItalic(c));
            copy.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        }
        Key model = copy.getData(DataComponentTypes.ITEM_MODEL);
        if (model != null && "resona".equals(model.namespace()) && !hasModel(model.value())) {
            copy.resetData(DataComponentTypes.ITEM_MODEL);
        }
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

    /** Plain display name of a stack (custom name or item type) for chat messages. */
    public static Component name(ItemStack s) {
        Component n = s.getData(DataComponentTypes.CUSTOM_NAME);
        if (n == null) n = s.getData(DataComponentTypes.ITEM_NAME);
        return n != null ? n : Component.translatable(s.translationKey());
    }

    /** Rarity name in its palette colour. */
    public static Component rarityName(gg.resona.item.model.Rarity r) {
        return Text.mm("<c:" + r.paletteTag() + ">" + Messages.raw(r.langKey()) + "</c:" + r.paletteTag() + ">");
    }
}
