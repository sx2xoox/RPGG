package gg.resona.quest.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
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
 * Icons and text helpers of the quest menus. An icon uses its {@code resona:} item model only when the bundled pack
 * ships it; until then a vanilla carrier with the same meaning is shown (never the missing-model cube). Every icon
 * is GUI-only.
 */
public final class QuestUi {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();
    private static volatile boolean indexed;

    // models (docs/modules/quest.md "Art requirements")
    public static final String MAIN = "gui/quest/main";
    public static final String SIDE = "gui/quest/side";
    public static final String TUTORIAL = "gui/quest/tutorial";
    public static final String DAILY = "gui/quest/daily";
    public static final String WEEKLY = "gui/quest/weekly";
    public static final String READY = "gui/quest/ready";
    public static final String COMPLETED = "gui/quest/completed";
    public static final String AVAILABLE = "gui/quest/available";
    public static final String TURN_IN = "gui/quest/turnin";
    public static final String PROGRESS = "gui/quest/progress";
    public static final String REROLL = "gui/quest/reroll";
    public static final String LOCKED = "gui/slot_locked";
    public static final String TAB_MAIN = "gui/journal/tab_main";
    public static final String TAB_SIDE = "gui/journal/tab_side";
    public static final String TAB_BOUNTY = "gui/journal/tab_bounty";
    public static final String TAB_COMPLETED = "gui/journal/tab_completed";
    public static final String TAB_AVAILABLE = "gui/journal/tab_available";
    public static final String REWARDS = "gui/quest/rewards";

    private QuestUi() {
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
                log.warning("[quest] cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        indexed = !out.isEmpty();
    }

    public static boolean hasModel(String model) {
        return model != null && !model.isEmpty() && (!indexed || models.contains(model));
    }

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

    /** Icon model and carrier of a quest kind. */
    public static String model(QuestDef d) {
        return switch (d.type()) {
            case MAIN -> MAIN;
            case TUTORIAL -> TUTORIAL;
            case SIDE -> SIDE;
            case DAILY_BOUNTY -> DAILY;
            case WEEKLY_BOUNTY -> WEEKLY;
        };
    }

    public static Material carrier(QuestType t) {
        return switch (t) {
            case MAIN -> Material.WRITTEN_BOOK;
            case TUTORIAL, SIDE -> Material.BOOK;
            case DAILY_BOUNTY -> Material.PAPER;
            case WEEKLY_BOUNTY -> Material.MAP;
        };
    }

    public static ItemStack questIcon(QuestDef d, Component name, List<Component> lore, boolean glint) {
        return icon(model(d), carrier(d.type()), name, lore, glint);
    }

    /** A multi-line lang entry (YAML list) as lore lines. */
    public static List<Component> lines(String key, TagResolver... r) {
        List<Component> out = new ArrayList<>();
        for (String l : Messages.raw(key).split("<newline>")) out.add(Text.item(l, r));
        return out;
    }

    /**
     * Display copy of a real item: rendered for the viewer, {@code extra} lore appended, every item key removed and
     * marked GUI-only so it can never act as the real item.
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
}
