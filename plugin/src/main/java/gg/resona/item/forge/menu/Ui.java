package gg.resona.item.forge.menu;

import gg.resona.item.render.ItemModels;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.item.render.Tooltips;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Icon and text helpers shared by the forge menus. Every icon is a GUI-only copy ({@code resona:menu_item}). */
final class Ui {
    private Ui() {
    }

    static Component line(String key, TagResolver... r) {
        return Messages.item(key, r);
    }

    /** A multi-line lang entry (YAML list) as lore lines. */
    static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    /** A button with a pack model, or the vanilla {@code fallback} until the pack has that model. */
    static ItemStack button(String model, Material fallback, Component name, List<Component> lore, boolean glint) {
        boolean has = ItemModels.has(model);
        ItemBuilder b = ItemBuilder.of(has ? Material.PAPER : fallback).name(name).lore(lore).hideVanillaTooltip().menuItem();
        if (has) b.model(model);
        if (glint) b.glint(true);
        return b.build();
    }

    static ItemStack button(String model, Material fallback, Component name, List<Component> lore) {
        return button(model, fallback, name, lore, false);
    }

    /**
     * Display copy of a real item: rendered for the viewer, {@code extra} lore appended, every item PDC key removed
     * and marked GUI-only so it can never act as the real item.
     */
    static ItemStack display(ItemStack real, ItemService items, Player viewer, List<Component> extra) {
        ItemStack copy = real.clone();
        copy.setAmount(Math.max(1, Math.min(copy.getAmount(), copy.getMaxStackSize())));
        items.render(copy, viewer);
        if (!extra.isEmpty()) {
            List<Component> lore = new ArrayList<>();
            ItemLore existing = copy.getData(DataComponentTypes.LORE);
            if (existing != null) lore.addAll(existing.lines());
            lore.add(Component.empty());
            lore.addAll(extra);
            copy.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        }
        Key model = copy.getData(DataComponentTypes.ITEM_MODEL);
        if (model != null && "resona".equals(model.namespace()) && !ItemModels.usable(model.value())) {
            copy.resetData(DataComponentTypes.ITEM_MODEL); // back to the carrier's own model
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

    /** Display copy of a stackable definition ({@code amount} shown on the stack). */
    static ItemStack displayDef(ItemService items, Player viewer, String defId, int amount, List<Component> extra) {
        if (defId == null || items.def(defId).isEmpty()) return null;
        ItemStack s = items.create(defId, Math.max(1, amount));
        return display(s, items, viewer, extra);
    }

    /** Currency cost well: icon + amount, green when affordable, red with the shortfall otherwise. */
    static ItemStack currencyCost(Currency c, long need, long have) {
        boolean ok = have >= need;
        Component name = line(ok ? "item.forge.cost.currency_ok" : "item.forge.cost.currency_short",
                Text.ph("icon", Tooltips.icon("icon.currency." + c.id())), Text.ph("amount", Formats.integer(need)),
                Text.ph("currency", Messages.get("currency." + c.id())));
        List<Component> lore = new ArrayList<>();
        lore.add(line("item.forge.cost.have", Text.ph("icon", Tooltips.icon("icon.currency." + c.id())),
                Text.ph("amount", Formats.integer(have))));
        if (!ok) lore.add(line("item.forge.cost.short", Text.ph("amount", Formats.integer(need - have))));
        String model = "currency/" + c.id() + "_large";
        Material fallback = switch (c) {
            case GOLD -> Material.GOLD_INGOT;
            case SHARD -> Material.PRISMARINE_CRYSTALS;
            case BOUNTY_TOKEN -> Material.NAME_TAG;
            case RIFT_CRYSTAL -> Material.AMETHYST_SHARD;
            case ARTISAN_SEAL -> Material.HONEYCOMB;
        };
        return button(model, fallback, name, lore);
    }

    /** Material cost well: the item itself with need/have. */
    static ItemStack itemCost(ItemService items, Player viewer, String defId, int need, int have) {
        String name = defId == null ? "?" : items.def(defId).map(ItemDef::name).orElse(defId);
        List<Component> extra = List.of(line(have >= need ? "item.forge.cost.item_ok" : "item.forge.cost.item_short",
                Text.ph("need", need), Text.ph("have", have), Text.ph("item", name)));
        ItemStack s = displayDef(items, viewer, defId, need, extra);
        return s != null ? s : button("gui/cancel", Material.BARRIER, line("item.forge.reason.feature_unavailable"), List.of());
    }
}
