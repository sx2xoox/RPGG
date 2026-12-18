package gg.resona.item.equip;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemSetDef;
import gg.resona.item.render.Tooltips;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Paper-doll equipment window (6 rows, background {@code menu.bg.equipment}).
 * <pre>
 *   col: 0 1 2 3 4 5 6 7 8
 *   r0   . H . . . . . A .     H helmet  C chest  L legs  B boots   (read-only mirrors)
 *   r1   . C . . . . . R .     A amulet  R ring 1  r ring 2  X relic (click to unequip)
 *   r2   . L . . . . . r .     W held weapon (read-only mirror)
 *   r3   . B . . . . . X .     S equipment stat summary   ? help
 *   r4   . . . . W . . . .
 *   r5   . . . . S . . . ?
 * </pre>
 * Clicking an accessory in the player inventory equips it (right/shift-click targets ring slot 2).
 * Every shown item is a stripped display copy; real items never enter the menu inventory.
 */
final class EquipmentMenu extends Menu {

    static final int HELMET = 1, CHEST = 10, LEGS = 19, BOOTS = 28;
    static final int AMULET = 7, RING_1 = 16, RING_2 = 25, RELIC = 34;
    static final int WEAPON = 40, BACK = 45, SUMMARY = 49, HELP = 53;

    private final EquipmentManager equipment;
    private final ItemService items;
    /** Reopens the screen this window came from (the hub); null = slot 45 closes. */
    private final Runnable back;

    EquipmentMenu(Player viewer, EquipmentManager equipment, ItemService items, Runnable back) {
        super(viewer, 6);
        this.equipment = equipment;
        this.items = items;
        this.back = back;
    }

    private static final String BACKGROUND = "menu.bg.equipment";

    @Override
    protected Component title() {
        Component text = Messages.get("item.menu.equipment.title");
        // Without the pack background the vanilla container title is used (no missing-glyph warning).
        return gg.resona.core.text.Glyphs.has(BACKGROUND) ? Menu.title(BACKGROUND, text) : text.colorIfAbsent(Palette.DARK);
    }

    @Override
    protected void render() {
        PlayerSession s = equipment.session(viewer);
        if (s == null) {
            viewer.closeInventory();
            return;
        }
        PlayerInventory inv = viewer.getInventory();
        armor(HELMET, inv.getHelmet(), EquipSlot.HELMET);
        armor(CHEST, inv.getChestplate(), EquipSlot.CHEST);
        armor(LEGS, inv.getLeggings(), EquipSlot.LEGS);
        armor(BOOTS, inv.getBoots(), EquipSlot.BOOTS);
        accessory(s, AMULET, AccessorySlot.AMULET);
        accessory(s, RING_1, AccessorySlot.RING_1);
        accessory(s, RING_2, AccessorySlot.RING_2);
        accessory(s, RELIC, AccessorySlot.RELIC);
        weapon(inv.getItemInMainHand());
        set(SUMMARY, Button.display(summary(s)));
        set(BACK, Button.of(ItemBuilder.of(Material.ARROW).model(back == null ? "gui/close" : "gui/back")
                .name(Messages.item(back == null ? "item.menu.equipment.close" : "item.menu.equipment.back")).menuItem().build(), ctx -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        set(HELP, Button.display(ItemBuilder.of(Material.PAPER).model("gui/info")
                .name(Messages.item("item.menu.equipment.help_name"))
                .lore(lines("item.menu.equipment.help_lore")).menuItem().build()));
    }

    private void armor(int slot, ItemStack worn, EquipSlot kind) {
        if (items.read(worn).isPresent()) {
            set(slot, Button.of(display(worn, "item.menu.equipment.hint_armor"),
                    ctx -> Messages.send(ctx.player(), "item.msg.armor_in_inventory")));
        } else {
            set(slot, Button.display(placeholder(kind, "item.menu.equipment.empty_armor")));
        }
    }

    private void weapon(ItemStack hand) {
        Optional<RpgItemView> v = items.read(hand);
        if (v.isPresent() && v.get().def().category() == ItemCategory.WEAPON) {
            set(WEAPON, Button.display(display(hand, "item.menu.equipment.hint_weapon")));
        } else {
            set(WEAPON, Button.display(placeholder(EquipSlot.MAIN_HAND, "item.menu.equipment.empty_weapon")));
        }
    }

    private void accessory(PlayerSession s, int slot, AccessorySlot which) {
        if (equipment.isCorrupt(s, which)) {
            set(slot, Button.display(ItemBuilder.of(Material.BARRIER).model("gui/slot_locked")
                    .name(Messages.item("item.menu.equipment.locked_name"))
                    .lore(lines("item.menu.equipment.locked_lore")).menuItem().build()));
            return;
        }
        ItemStack it = equipment.accessory(s, which);
        if (it == null) {
            set(slot, Button.display(placeholder(which.slot(), "item.menu.equipment.empty_accessory")));
            return;
        }
        set(slot, Button.of(display(it, "item.menu.equipment.hint_unequip"), ctx -> {
            if (plainClick(ctx.click()) && equipment.unequip(ctx.player(), which)) refresh();
        }));
    }

    /**
     * Only deliberate mouse clicks act. Number keys, offhand swap (F), drop (Q), double-click and creative
     * middle-click are already cancelled by the menu guard and must not equip or unequip either.
     */
    static boolean plainClick(org.bukkit.event.inventory.ClickType click) {
        return switch (click) {
            case LEFT, RIGHT, SHIFT_LEFT, SHIFT_RIGHT -> true;
            default -> false;
        };
    }

    @Override
    protected void onPlayerInventoryClick(ClickContext ctx, int playerSlot, ItemStack item) {
        if (!plainClick(ctx.click()) || item == null || item.isEmpty() || !items.isCustom(item)) return;
        if (equipment.equipFromInventory(ctx.player(), playerSlot, item, ctx.right() || ctx.shift())) refresh();
    }

    // ------------------------------------------------------------------ icons

    private ItemStack display(ItemStack real, String hintKey) {
        ItemStack copy = real.clone();
        items.render(copy, viewer);
        List<Component> lore = new ArrayList<>();
        ItemLore existing = copy.getData(DataComponentTypes.LORE);
        if (existing != null) lore.addAll(existing.lines());
        lore.add(Component.empty());
        lore.addAll(lines(hintKey));
        copy.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        copy.editPersistentDataContainer(pdc -> {
            pdc.remove(Keys.ITEM_ID);
            pdc.remove(Keys.ITEM_UID);
            pdc.remove(Keys.ITEM_DATA);
            pdc.remove(ItemService.RENDER_SIG);
            pdc.set(Keys.MENU_ITEM, PersistentDataType.BYTE, (byte) 1);
        });
        copy.unsetData(DataComponentTypes.EQUIPPABLE);
        return copy;
    }

    private ItemStack placeholder(EquipSlot slot, String loreKey) {
        return ItemBuilder.of(Material.PAPER).model("gui/slot_" + slot.id())
                .name(Messages.item("item.menu.equipment.empty_name", Text.ph("slot", Messages.get(slot.langKey()))))
                .lore(lines(loreKey)).menuItem().build();
    }

    private ItemStack summary(PlayerSession s) {
        List<RpgItemView> views = equipment.equippedViews(s);
        StatAccumulator acc = new StatAccumulator();
        for (RpgItemView v : views) items.contributeStats(v, acc);
        Map<String, Integer> counts = equipment.setCounts(views);
        items.contributeSetBonuses(counts, acc);

        List<Component> lore = new ArrayList<>();
        if (acc.flat(Stat.WEAPON_DAMAGE_MAX) > 0) {
            lore.add(Messages.item("item.menu.equipment.summary_damage",
                    Text.ph("min", Formats.integer(acc.flat(Stat.WEAPON_DAMAGE_MIN))),
                    Text.ph("max", Formats.integer(acc.flat(Stat.WEAPON_DAMAGE_MAX)))));
        }
        if (acc.flat(Stat.ARMOR) > 0) {
            lore.add(Messages.item("item.menu.equipment.summary_armor", Text.ph("value", Formats.integer(acc.flat(Stat.ARMOR)))));
        }
        List<Component> stats = new ArrayList<>();
        for (Stat st : Stat.VALUES) {
            if (st == Stat.WEAPON_DAMAGE_MIN || st == Stat.WEAPON_DAMAGE_MAX || st == Stat.ARMOR) continue;
            double v = acc.flat(st);
            if (Math.abs(v) < 1e-9) continue;
            stats.add(Messages.item("item.menu.equipment.summary_stat", Text.ph("value", Tooltips.formatValue(st, v)),
                    Text.ph("stat", Messages.get(st.langKey()))));
        }
        if (!stats.isEmpty()) {
            if (!lore.isEmpty()) lore.add(Component.empty());
            lore.addAll(stats);
        }
        List<Component> setLines = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            ItemSetDef set = items.set(e.getKey()).orElse(null);
            if (set == null) continue;
            setLines.add(Messages.item("item.menu.equipment.summary_set", Text.ph("name", set.name()),
                    Text.ph("count", e.getValue()), Text.ph("total", set.pieces().size())));
        }
        if (!setLines.isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(setLines);
        }
        if (lore.isEmpty()) lore.addAll(lines("item.menu.equipment.summary_empty"));
        return ItemBuilder.of(Material.PAPER).model("gui/equipment_stats")
                .name(Messages.item("item.menu.equipment.summary_name")).lore(lore).menuItem().build();
    }

    private static List<Component> lines(String key) {
        String raw = Messages.raw(key);
        List<Component> out = new ArrayList<>();
        for (String line : raw.split("<newline>")) out.add(Text.item(line));
        return out;
    }
}
