package gg.resona.item.forge.menu;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.RpgItemView;
import gg.resona.item.forge.ForgeActions;
import gg.resona.item.forge.ForgeFx;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.Selection;
import gg.resona.item.model.AffixRoll;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 재련 station. 19 gear, affix wells 4/13/22/31 (choose one), 25 preview, 38 gold, 42 reforge stones, 40 roll.
 * A paid roll is held server-side: 40 applies the new affix, 49 keeps the original (closing the station also keeps it).
 * The first reforge fixes the slot; later reforges of the item may only target that slot.
 */
final class ReforgeMenu extends ForgeMenu {

    private static final int[] WELLS = {4, 13, 22, 31};

    private int index = -1;
    private ForgeActions.ReforgeRoll roll;

    ReforgeMenu(Player viewer, ForgeService forge, Runnable back, Selection preselect) {
        super(ForgeTab.REFORGE, viewer, forge, back, preselect);
        RpgItemView v = selectedView();
        if (v != null && v.reforgeIndex() >= 0) index = v.reforgeIndex();
    }

    @Override
    protected Component refusal(RpgItemView v) {
        return v.affixes().isEmpty() ? Messages.item("item.forge.reason.no_affixes") : null;
    }

    @Override
    protected void pick(ClickContext ctx, int slot, ItemStack item) {
        if (pending()) return;
        if (!pickGear(slot, item)) {
            Messages.send(viewer, "item.forge.msg.pick_gear");
            ForgeFx.deny(viewer);
        }
    }

    @Override
    protected void selected(Selection old, Selection now) {
        roll = null;
        RpgItemView v = selectedView();
        index = v != null && v.reforgeIndex() >= 0 ? v.reforgeIndex() : -1;
    }

    @Override
    protected void selectionReplaced(Selection old, Selection now) {
        if (now == null) {
            if (roll != null) Messages.send(viewer, "item.forge.msg.reforge_lost");
            roll = null;
            index = -1;
        } else if (roll != null) {
            roll = new ForgeActions.ReforgeRoll(now, roll.index(), roll.previous(), roll.candidate());
        }
    }

    private boolean pending() {
        if (roll == null) return false;
        Messages.send(viewer, "item.forge.msg.reforge_pending");
        ForgeFx.deny(viewer);
        return true;
    }

    @Override
    protected boolean leaveAllowed() {
        return !pending() && super.leaveAllowed();
    }

    @Override
    protected void lockToggled(Selection after) {
        if (roll != null && after != null && after.uid().equals(roll.selection().uid())) {
            roll = new ForgeActions.ReforgeRoll(after, roll.index(), roll.previous(), roll.candidate());
        }
    }

    @Override
    protected void onClose() {
        if (roll != null) Messages.send(viewer, "item.forge.msg.reforge_kept");
        roll = null;
    }

    // ------------------------------------------------------------------ render

    @Override
    protected void renderStation() {
        renderInput("item.forge.input.reforge");
        RpgItemView view = selectedView();
        if (view == null) {
            renderLockSeat();
            renderIdleExecute("item.forge.reforge.idle");
            return;
        }
        renderWells(view);
        if (roll != null) {
            renderPending(view);
            return;
        }
        renderLockSeat();
        ItemStack live = selectedStack();
        List<Component> extra = new ArrayList<>();
        if (index >= 0 && index < view.affixes().size()) {
            Component line = items.affixLine(view.affixes().get(index), index == view.reforgeIndex());
            extra.add(Ui.line("item.forge.reforge.preview_target", Text.ph("affix", line == null ? Component.empty() : line)));
            extra.addAll(Ui.lines("item.forge.reforge.preview_rule"));
        } else {
            extra.add(Ui.line("item.forge.reforge.preview_choose"));
        }
        if (view.reforgeIndex() >= 0) extra.add(Ui.line("item.forge.reforge.fixed_note", Text.ph("index", view.reforgeIndex() + 1)));
        set(RESULT, Button.display(Ui.display(live, items, viewer, extra)));

        ForgeActions.ReforgePlan plan = actions.planReforge(viewer, selection, index);
        if (index >= 0 && plan.stoneId() != null) {
            set(COST_LEFT, Button.display(Ui.currencyCost(Currency.GOLD, plan.gold(), actions.balance(viewer, Currency.GOLD))));
            set(COST_RIGHT, Button.display(Ui.itemCost(items, viewer, plan.stoneId(), plan.stonesNeed(), plan.stoneHave())));
        }
        if (index < 0) {
            renderIdleExecute("item.forge.reforge.choose");
            return;
        }
        List<Component> lore = new ArrayList<>(Ui.lines("item.forge.reforge.execute_lore"));
        if (view.reforgeIndex() < 0) lore.add(Ui.line("item.forge.reforge.first_fixes"));
        renderExecute(Ui.line("item.forge.reforge.execute"), lore, plan.blockers(), false, ctx -> {
            ForgeActions.ReforgeRoll r = actions.commitReforgeRoll(viewer, selection, index);
            if (r != null) {
                roll = r;
                selection = r.selection();
            }
            refresh();
        });
    }

    private void renderWells(RpgItemView view) {
        List<AffixRoll> affixes = view.affixes();
        for (int i = 0; i < WELLS.length; i++) {
            int slot = WELLS[i];
            if (i >= affixes.size()) {
                clear(slot);
                continue;
            }
            int at = i;
            Component line = items.affixLine(affixes.get(i), i == view.reforgeIndex());
            Component name = line == null ? Ui.line("item.forge.reforge.unknown_affix") : line;
            boolean blocked = view.reforgeIndex() >= 0 && view.reforgeIndex() != i;
            boolean chosen = index == i;
            if (blocked) {
                set(slot, Button.of(Ui.button("gui/slot_locked", Material.GRAY_DYE, name,
                        Ui.lines("item.forge.reforge.well_blocked")), ctx -> {
                    Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason", Messages.item("item.forge.reason.reforge_slot_fixed")));
                    ForgeFx.deny(viewer);
                }));
                continue;
            }
            List<Component> lore = new ArrayList<>();
            lore.add(Ui.line("item.forge.reforge.well_index", Text.ph("index", i + 1)));
            if (i == view.reforgeIndex()) lore.add(Ui.line("item.forge.reforge.well_fixed"));
            lore.add(Component.empty());
            lore.add(Ui.line(chosen ? "item.forge.reforge.well_chosen" : "item.forge.reforge.well_click"));
            ItemStack icon = Ui.button("gui/rarity/" + view.rarity().id(), Material.PAPER, name, lore, chosen);
            set(slot, Button.of(icon, ctx -> {
                if (roll != null || forge.busy(viewer)) {
                    pending();
                    return;
                }
                index = index == at ? -1 : at;
                ForgeFx.toggle(viewer);
                refresh();
            }));
        }
    }

    private void renderPending(RpgItemView view) {
        ForgeActions.ReforgeRoll r = roll;
        Component prev = items.affixLine(r.previous(), false);
        Component next = items.affixLine(r.candidate(), false);
        ItemStack live = selectedStack();
        if (live != null) {
            ItemStack copy = live.clone();
            items.edit(copy, viewer, m -> m.replaceAffix(r.index(), r.candidate()));
            List<Component> extra = new ArrayList<>();
            extra.add(Ui.line("item.forge.reforge.pending_new", Text.ph("affix", next == null ? Component.empty() : next)));
            extra.add(Ui.line("item.forge.reforge.pending_old", Text.ph("affix", prev == null ? Component.empty() : prev)));
            ItemStack icon = Ui.display(copy, items, viewer, extra);
            icon.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            set(RESULT, Button.display(icon));
        }
        List<Component> applyLore = new ArrayList<>();
        applyLore.add(Ui.line("item.forge.reforge.pending_new", Text.ph("affix", next == null ? Component.empty() : next)));
        applyLore.add(Ui.line("item.forge.reforge.pending_old", Text.ph("affix", prev == null ? Component.empty() : prev)));
        applyLore.addAll(Ui.lines("item.forge.reforge.apply_lore"));
        renderExecute(Ui.line("item.forge.reforge.apply"), applyLore, List.of(), true, ctx -> {
            Selection after = actions.commitReforgeAccept(viewer, r);
            roll = null;
            if (after != null) selection = after;
            refresh();
        });
        set(SEAT, Button.of(Ui.button("gui/cancel", Material.BARRIER, Ui.line("item.forge.reforge.keep"),
                List.of(Ui.line("item.forge.reforge.pending_old", Text.ph("affix", prev == null ? Component.empty() : prev)),
                        Ui.line("item.forge.reforge.keep_lore"))), ctx -> {
            if (!plainClick(ctx.click())) return; // never discard a paid roll on a stray key press
            roll = null;
            Messages.send(viewer, "item.forge.msg.reforge_kept");
            ForgeFx.toggle(viewer);
            refresh();
        }));
    }
}
