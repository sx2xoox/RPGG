package gg.resona.profession.menu;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.progress.ProfessionKeys;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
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
 * Text and icon helpers of the profession menus and messages. Icons use a {@code resona:} model only when the bundled
 * pack has it (otherwise the vanilla fallback), and every icon is GUI-only.
 */
public final class Ui {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();
    private static volatile boolean indexed;

    private Ui() {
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
                log.warning("Profession: cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        indexed = !out.isEmpty();
    }

    public static boolean hasModel(String model) {
        return model != null && !model.isEmpty() && indexed && models.contains(model);
    }

    /** Menu background glyph, or the plain six-row frame while the pack lacks the dedicated one. */
    public static String background(String glyph, String fallback) {
        return Glyphs.has(glyph) ? glyph : fallback;
    }

    // ------------------------------------------------------------------ text

    public static Component line(String key, TagResolver... r) {
        return Messages.item(key, r);
    }

    /** A multi-line lang entry as lore lines. */
    public static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    public static Component profession(Profession p) {
        return Messages.get(ProfessionKeys.langName(p));
    }

    /** Item name in its rarity colour; the id in error colour when unknown. */
    public static Component itemName(ItemService items, String id) {
        ItemDef d = id == null ? null : items.def(id).orElse(null);
        if (d == null) return Text.mm("<c:error>" + Text.escape(String.valueOf(id)) + "</c:error>");
        String tag = d.rarity() != null ? d.rarity().paletteTag() : "text";
        return Text.mm("<c:" + tag + ">" + Text.escape(d.name()) + "</c:" + tag + ">");
    }

    /** "▰▰▰▱▱" progress bar of {@code cells} cells. */
    public static Component bar(double fraction, int cells) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, fraction)) * cells);
        return Messages.get("profession.ui.bar", Text.ph("full", "▰".repeat(filled)), Text.ph("empty", "▱".repeat(cells - filled)));
    }

    // ------------------------------------------------------------------ icons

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
     * GUI-only copy of a real item: rendered for the viewer, {@code extra} lore appended, every item key removed so it
     * can never act as the real item.
     */
    public static ItemStack display(ItemStack real, ItemService items, Player viewer, int amount, List<Component> extra) {
        ItemStack copy = real.clone();
        copy.setAmount(Math.max(1, Math.min(amount, copy.getMaxStackSize())));
        if (items.isCustom(copy)) items.render(copy, viewer);
        if (extra != null && !extra.isEmpty()) {
            List<Component> lore = new ArrayList<>();
            ItemLore existing = copy.getData(DataComponentTypes.LORE);
            if (existing != null) lore.addAll(existing.lines());
            lore.add(Component.empty());
            for (Component c : extra) lore.add(Text.noItalic(c));
            copy.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        }
        Key model = copy.getData(DataComponentTypes.ITEM_MODEL);
        if (model != null && "resona".equals(model.namespace()) && indexed && !models.contains(model.value())) {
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
}
