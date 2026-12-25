package gg.resona.cosmetic.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.cosmetic.data.WardrobeData;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.wardrobe.Appearance;
import gg.resona.cosmetic.wardrobe.Kinds;
import gg.resona.cosmetic.wardrobe.WardrobeLogic;
import gg.resona.item.model.ArmorType;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.WeaponType;
import gg.resona.item.render.ItemModels;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Wardrobe (옷장): pick a collected look per kind, hide the helmet, and dye each armor piece. Column 0: helmet,
 * chest, legs, boots, weapon tabs. Column 1: the dye well of each armor piece and the weapon-type switch. Grid:
 * looks (or dyes while a dye well is open). Stats never change.
 */
public final class WardrobeMenu extends CosmeticMenu {

    private static final EquipSlot[] TAB_SLOTS = {EquipSlot.HELMET, EquipSlot.CHEST, EquipSlot.LEGS, EquipSlot.BOOTS, EquipSlot.MAIN_HAND};
    private static final Material[] TAB_FALLBACK = {Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS,
            Material.IRON_BOOTS, Material.IRON_SWORD};
    private static final int[] WELLS = {1, 10, 19, 28};
    private static final int WEAPON_SWITCH = 37;

    private int tab;
    private int weapon;
    private boolean dyeMode;
    private int page;
    private boolean seen;

    public WardrobeMenu(Player viewer, CosmeticService svc, @Nullable Runnable back, boolean dyes) {
        super(viewer, svc, "menu.bg.cosmetic_wardrobe", back);
        this.dyeMode = dyes;
        this.tab = dyes ? 1 : 0;
    }

    @Override
    protected Component heading() {
        return Messages.get(dyeMode ? "cosmetic.wardrobe.title_dye" : "cosmetic.wardrobe.title");
    }

    private @Nullable String kind(PlayerSession s) {
        EquipSlot slot = TAB_SLOTS[tab];
        if (slot == EquipSlot.MAIN_HAND) {
            List<WeaponType> ws = Kinds.weaponsOf(s.classId());
            if (ws.isEmpty()) return null;
            return Kinds.weapon(ws.get(Math.floorMod(weapon, ws.size())));
        }
        ArmorType t = Kinds.armorOf(s.classId());
        return t == null ? null : Kinds.armor(slot, t);
    }

    @Override
    protected void render(PlayerSession s) {
        if (TAB_SLOTS[tab] == EquipSlot.MAIN_HAND) dyeMode = false;
        WardrobeData w = svc.wardrobe(s);
        for (int i = 0; i < TAB_SLOTS.length; i++) {
            int idx = i;
            boolean on = i == tab;
            String k = kindFor(s, i);
            int have = 0;
            int total = 0;
            if (k != null) for (Appearance a : svc.appearances().kind(k)) {
                total++;
                if (svc.ownsAppearance(s, a)) have++;
            }
            List<Component> lore = new ArrayList<>();
            lore.add(line("cosmetic.wardrobe.tab_owned", Text.ph("have", have), Text.ph("total", total)));
            String choice = k == null ? null : w.looks.get(k);
            lore.add(line("cosmetic.wardrobe.tab_current", Text.ph("look", choiceName(choice))));
            set(TABS[i], Button.silent(icon("gui/cosmetic/slot_" + TAB_SLOTS[i].id(), TAB_FALLBACK[i],
                    line(on ? "cosmetic.ui.tab_on" : "cosmetic.ui.tab_off", Text.ph("name", Messages.get(TAB_SLOTS[i].langKey()))),
                    lore, on), ctx -> {
                if (tab == idx && !dyeMode) return;
                tab = idx;
                dyeMode = false;
                page = 0;
                click();
                refresh();
            }));
        }
        for (int i = 0; i < WELLS.length; i++) set(WELLS[i], well(s, w, i));
        weaponSwitch(s);
        if (dyeMode) dyeGrid(s, w);
        else lookGrid(s, w);
        backButton();
        List<Component> help = new ArrayList<>(lines("cosmetic.wardrobe.help"));
        set(53, Button.display(icon("gui/info", Material.BOOK, line("cosmetic.wardrobe.help_title"), help)));
        if (!seen) {
            seen = true;
            svc.plugin().sync(() -> {
                PlayerSession now = svc.session(viewer);
                if (now != null) {
                    svc.markSeen(now, Kind.APPEARANCE);
                    svc.markSeen(now, Kind.DYE);
                }
            });
        }
    }

    private @Nullable String kindFor(PlayerSession s, int tabIndex) {
        int keep = tab;
        tab = tabIndex;
        String k = kind(s);
        tab = keep;
        return k;
    }

    private Component choiceName(@Nullable String choice) {
        if (choice == null) return Messages.get("cosmetic.wardrobe.own_look");
        if (WardrobeData.HIDDEN.equals(choice)) return Messages.get("cosmetic.wardrobe.hidden");
        Appearance a = svc.appearances().get(choice);
        return a == null ? Messages.get("cosmetic.wardrobe.own_look") : Component.text(a.name());
    }

    private Button well(PlayerSession s, WardrobeData w, int i) {
        EquipSlot slot = TAB_SLOTS[i];
        String key = Kinds.slotKey(slot);
        DyeDef cur = svc.dye(w.dyes.get(key));
        boolean on = dyeMode && tab == i;
        List<Component> lore = new ArrayList<>();
        lore.add(cur == null ? line("cosmetic.wardrobe.well_none") : line("cosmetic.wardrobe.well_current", Text.ph("dye", cur.name())));
        lore.add(Component.empty());
        lore.add(line("cosmetic.wardrobe.well_hint"));
        String model = cur == null ? "gui/cosmetic/well_empty" : "cosmetic/dye/" + cur.id();
        Component name = line(on ? "cosmetic.wardrobe.well_on" : "cosmetic.wardrobe.well", Text.ph("slot", Messages.get(slot.langKey())));
        return Button.silent(icon(model, cur == null ? Material.GLASS_BOTTLE : Material.CYAN_DYE, name, lore, on), ctx -> {
            if (dyeMode && tab == i) return;
            tab = i;
            dyeMode = true;
            page = 0;
            click();
            refresh();
        });
    }

    private void weaponSwitch(PlayerSession s) {
        List<WeaponType> ws = Kinds.weaponsOf(s.classId());
        if (ws.size() < 2) return;
        WeaponType cur = ws.get(Math.floorMod(weapon, ws.size()));
        WeaponType next = ws.get(Math.floorMod(weapon + 1, ws.size()));
        List<Component> lore = List.of(line("cosmetic.wardrobe.weapon_current", Text.ph("type", Messages.get(cur.langKey()))),
                line("cosmetic.wardrobe.weapon_next", Text.ph("type", Messages.get(next.langKey()))));
        set(WEAPON_SWITCH, Button.silent(icon("gui/cosmetic/weapon_switch", Material.COMPARATOR, line("cosmetic.wardrobe.weapon_switch"), lore),
                ctx -> {
                    weapon++;
                    tab = 4;
                    dyeMode = false;
                    page = 0;
                    click();
                    refresh();
                }));
    }

    private void lookGrid(PlayerSession s, WardrobeData w) {
        String kind = kind(s);
        if (kind == null) return;
        String choice = w.looks.get(kind);
        List<Button> cells = new ArrayList<>();
        cells.add(ownLook(s, kind, choice == null));
        if (TAB_SLOTS[tab] == EquipSlot.HELMET) cells.add(hiddenHelmet(s, kind, WardrobeData.HIDDEN.equals(choice)));
        List<Appearance> list = new ArrayList<>(svc.appearances().kind(kind));
        for (Appearance a : list) cells.add(look(s, kind, a, a.id().equals(choice)));
        place(cells);
    }

    private void place(List<Button> cells) {
        int pages = Math.max(1, (cells.size() + GRID.length - 1) / GRID.length);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < GRID.length; i++) {
            int idx = page * GRID.length + i;
            if (idx >= cells.size()) break;
            set(GRID[i], cells.get(idx));
        }
        pager(page, pages, () -> {
            page--;
            click();
            refresh();
        }, () -> {
            page++;
            click();
            refresh();
        });
        set(49, Button.display(icon("gui/page", Material.PAPER, line("cosmetic.ui.page", Text.ph("page", page + 1), Text.ph("pages", pages)),
                List.of())));
    }

    private Button ownLook(PlayerSession s, String kind, boolean worn) {
        List<Component> lore = new ArrayList<>(lines("cosmetic.wardrobe.own_lore"));
        lore.add(Component.empty());
        lore.add(line(worn ? "cosmetic.wardrobe.worn" : "cosmetic.wardrobe.pick_hint"));
        return Button.silent(icon("gui/cosmetic/own_look", Material.ARMOR_STAND, line("cosmetic.wardrobe.own_look_name"), lore, worn),
                ctx -> choose(kind, null, worn));
    }

    private Button hiddenHelmet(PlayerSession s, String kind, boolean worn) {
        List<Component> lore = new ArrayList<>(lines("cosmetic.wardrobe.hidden_lore"));
        lore.add(Component.empty());
        lore.add(line(worn ? "cosmetic.wardrobe.worn" : "cosmetic.wardrobe.pick_hint"));
        return Button.silent(icon(WardrobeLogic.HIDDEN_HELMET_MODEL, Material.GLASS, line("cosmetic.wardrobe.hidden_name"), lore, worn),
                ctx -> choose(kind, WardrobeData.HIDDEN, worn));
    }

    private Button look(PlayerSession s, String kind, Appearance a, boolean worn) {
        boolean owned = svc.ownsAppearance(s, a);
        List<Component> lore = new ArrayList<>();
        boolean trophy = svc.isTrophy(a);
        if (trophy) lore.addAll(svc.trophyLore(a));
        else lore.add(line("cosmetic.wardrobe.look_rarity", Text.ph("rarity", Messages.get("item.rarity." + a.rarity().id())),
                Text.ph("level", a.level())));
        if (a.items().size() > 1) lore.add(line("cosmetic.wardrobe.look_shared", Text.ph("count", a.items().size())));
        lore.add(Component.empty());
        if (owned) lore.add(line(worn ? "cosmetic.wardrobe.worn" : "cosmetic.wardrobe.pick_hint"));
        else lore.addAll(lines(trophy ? "cosmetic.wardrobe.trophy_lore" : "cosmetic.wardrobe.locked_lore"));
        String model = a.slot().isArmor() ? ItemModels.classModel(a.model(), s.classId()) : a.model();
        Component name = owned
                ? line(svc.isFresh(s, Kind.APPEARANCE, a.id()) ? "cosmetic.wardrobe.look_fresh" : "cosmetic.wardrobe.look_name",
                Text.ph("name", a.name()))
                : line("cosmetic.wardrobe.look_locked", Text.ph("name", a.name()));
        if (!owned) return Button.display(icon("gui/cosmetic/locked_look", Material.GRAY_DYE, name, lore));
        return Button.silent(icon(model, Material.LEATHER_CHESTPLATE, name, lore, worn), ctx -> choose(kind, a.id(), worn));
    }

    private void choose(String kind, @Nullable String choice, boolean worn) {
        PlayerSession now = svc.session(viewer);
        if (now == null) return;
        if (worn) {
            deny();
            return;
        }
        if (svc.setLook(now, kind, choice)) {
            viewer.playSound(viewer.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.7f, 1.1f);
        } else {
            deny();
        }
        refresh();
    }

    private void dyeGrid(PlayerSession s, WardrobeData w) {
        EquipSlot slot = TAB_SLOTS[tab];
        String key = Kinds.slotKey(slot);
        String cur = w.dyes.get(key);
        List<Button> cells = new ArrayList<>();
        List<Component> none = new ArrayList<>(lines("cosmetic.wardrobe.dye_none_lore"));
        none.add(Component.empty());
        none.add(line(cur == null ? "cosmetic.wardrobe.worn" : "cosmetic.wardrobe.pick_hint"));
        cells.add(Button.silent(icon("gui/cosmetic/well_empty", Material.GLASS_BOTTLE, line("cosmetic.wardrobe.dye_none"), none, cur == null),
                ctx -> dye(key, null, cur == null)));
        for (DyeDef d : svc.dyesOrdered().values()) {
            boolean owned = svc.owns(s, Kind.DYE, d.id());
            if (!owned && d.hidden()) continue;
            boolean worn = d.id().equals(cur);
            List<Component> lore = new ArrayList<>();
            lore.add(line("cosmetic.wardrobe.dye_family", Text.ph("family", Messages.get("cosmetic.dye_family." + d.family().id())),
                    Text.ph("hex", d.hex())));
            if (!d.description().isEmpty()) {
                lore.add(Component.empty());
                lore.addAll(text(d.description()));
            }
            lore.add(Component.empty());
            if (owned) lore.add(line(worn ? "cosmetic.wardrobe.worn" : "cosmetic.wardrobe.dye_hint", Text.ph("slot", Messages.get(slot.langKey()))));
            else lore.addAll(sources(d.sources()));
            Component name = owned ? line(svc.isFresh(s, Kind.DYE, d.id()) ? "cosmetic.wardrobe.look_fresh" : "cosmetic.wardrobe.look_name",
                    Text.ph("name", d.name())) : line("cosmetic.wardrobe.look_locked", Text.ph("name", d.name()));
            String model = owned ? "cosmetic/dye/" + d.id() : "gui/cosmetic/dye_locked";
            if (!owned) cells.add(Button.display(icon(model, Material.GRAY_DYE, name, lore)));
            else cells.add(Button.silent(icon(model, Material.CYAN_DYE, name, lore, worn), ctx -> dye(key, d.id(), worn)));
        }
        place(cells);
    }

    private void dye(String slot, @Nullable String id, boolean worn) {
        PlayerSession now = svc.session(viewer);
        if (now == null) return;
        if (worn) {
            deny();
            return;
        }
        if (svc.setDye(now, slot, id)) viewer.playSound(viewer.getLocation(), Sound.ITEM_DYE_USE, 0.7f, 1.0f);
        else deny();
        refresh();
    }
}
