package gg.resona.item.forge.menu;

import gg.resona.item.render.ItemModels;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.RpgItemView;
import gg.resona.item.forge.ForgeActions;
import gg.resona.item.forge.ForgeFx;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.GemFamily;
import gg.resona.item.forge.GemRules;
import gg.resona.item.forge.Selection;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 보석 station, two modes.
 * <ul>
 *   <li>Gear (19 holds gear): sockets 21–23 (click a gem = choose it for removal), 31 opens a socket, a gem clicked in
 *   the inventory is staged at 13 for insertion, 25 previews the result and 40 performs the staged action.</li>
 *   <li>Combine (19 empty, a gem clicked in the inventory): three of the gem at 21–23, the next rank at 25; 40 combines
 *   once, shift-click combines as many times as affordable (up to 64).</li>
 * </ul>
 */
final class GemMenu extends ForgeMenu {

    private static final int STAGE = 13;
    private static final int[] SOCKETS = {21, 22, 23};
    private static final int OPEN = 31;

    private enum Action { NONE, INSERT, REMOVE, OPEN }

    private Action action = Action.NONE;
    private String stagedGem;
    private int removeIndex = -1;
    private String removeGem;
    private String combineGem;

    GemMenu(Player viewer, ForgeService forge, Runnable back, Selection preselect) {
        super(ForgeTab.GEMS, viewer, forge, back, preselect);
    }

    // ------------------------------------------------------------------ picking

    @Override
    protected void pick(ClickContext ctx, int slot, ItemStack item) {
        if (pickGear(slot, item)) return;
        Optional<ItemDef> def = items.defId(item).flatMap(items::def);
        if (def.isEmpty() || def.get().category() != ItemCategory.GEM) {
            Messages.send(viewer, "item.forge.msg.pick_gem_or_gear");
            ForgeFx.deny(viewer);
            return;
        }
        String gemId = def.get().id();
        if (selection != null) {
            boolean same = action == Action.INSERT && gemId.equals(stagedGem);
            clearAction();
            if (!same) {
                action = Action.INSERT;
                stagedGem = gemId;
            }
        } else {
            if (forge.catalog().familyOf(gemId) == null) {
                Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason", Messages.item("item.forge.reason.not_combinable")));
                ForgeFx.deny(viewer);
                return;
            }
            combineGem = gemId.equals(combineGem) ? null : gemId;
        }
        ForgeFx.toggle(viewer);
        refresh();
    }

    @Override
    protected void selected(Selection old, Selection now) {
        clearAction();
        combineGem = null;
    }

    @Override
    protected void selectionReplaced(Selection old, Selection now) {
        if (now == null) clearAction();
    }

    private void clearAction() {
        action = Action.NONE;
        stagedGem = null;
        removeIndex = -1;
        removeGem = null;
    }

    // ------------------------------------------------------------------ render

    @Override
    protected void renderStation() {
        if (selection == null && combineGem != null) {
            renderCombine();
            return;
        }
        renderInput("item.forge.input.gems");
        renderLockSeat();
        RpgItemView view = selectedView();
        if (view == null) {
            renderIdleExecute("item.forge.gems.idle");
            return;
        }
        renderSockets(view);
        renderOpenSeat(view);
        renderStage();
        switch (action) {
            case INSERT -> renderInsert(view);
            case REMOVE -> renderRemove(view);
            case OPEN -> renderOpen(view);
            case NONE -> {
                set(RESULT, Button.display(Ui.display(selectedStack(), items, viewer,
                        List.of(Ui.line("item.forge.gems.preview_none")))));
                renderIdleExecute("item.forge.gems.choose_action");
            }
        }
    }

    private void renderSockets(RpgItemView view) {
        List<String> gems = view.gems();
        int cap = GemRules.socketCap(forge.config().gems(), view.def(), view.rarity(), view.sockets());
        for (int i = 0; i < SOCKETS.length; i++) {
            int slot = SOCKETS[i];
            if (i < gems.size()) {
                String gemId = gems.get(i);
                int index = i;
                boolean chosen = action == Action.REMOVE && removeIndex == i;
                long gold = GemRules.removeGold(forge.config().gems(), Math.max(1, forge.catalog().rankOf(gemId)));
                List<Component> extra = new ArrayList<>();
                extra.add(Ui.line("item.forge.gems.socket_filled", Text.ph("index", i + 1)));
                extra.add(Ui.line("item.forge.gems.remove_cost", Text.ph("icon", gg.resona.item.render.Tooltips.icon("icon.currency.gold")),
                        Text.ph("amount", Formats.integer(gold))));
                extra.add(Component.empty());
                extra.add(Ui.line(chosen ? "item.forge.gems.remove_chosen" : "item.forge.gems.remove_click"));
                ItemStack icon = Ui.displayDef(items, viewer, gemId, 1, extra);
                if (icon == null) {
                    icon = Ui.button("gui/slot_locked", Material.BARRIER, Ui.line("item.forge.gems.unknown_gem"), extra);
                }
                if (chosen) icon.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
                set(slot, Button.of(icon, ctx -> {
                    if (forge.busy(viewer)) return;
                    boolean again = action == Action.REMOVE && removeIndex == index;
                    clearAction();
                    if (!again) {
                        action = Action.REMOVE;
                        removeIndex = index;
                        removeGem = gemId;
                    }
                    ForgeFx.toggle(viewer);
                    refresh();
                }));
            } else if (i < view.sockets()) {
                // an open socket is the painted well of the background; the pack may add a dedicated model on top
                if (ItemModels.has("gui/socket_empty")) {
                    set(slot, Button.display(Ui.button("gui/socket_empty", Material.PAPER,
                            Ui.line("item.forge.gems.socket_empty", Text.ph("index", i + 1)), Ui.lines("item.forge.gems.socket_empty_lore"))));
                } else if (gg.resona.core.text.Glyphs.has(tab.background())) {
                    clear(slot);
                } else {
                    set(slot, Button.display(Ui.button("gui/socket_empty", Material.LIGHT_GRAY_STAINED_GLASS_PANE,
                            Ui.line("item.forge.gems.socket_empty", Text.ph("index", i + 1)), Ui.lines("item.forge.gems.socket_empty_lore"))));
                }
            } else if (i < cap) {
                set(slot, Button.display(Ui.button("gui/slot_locked", Material.GRAY_STAINED_GLASS_PANE,
                        Ui.line("item.forge.gems.socket_closed", Text.ph("index", i + 1)), Ui.lines("item.forge.gems.socket_closed_lore"))));
            } else {
                set(slot, Button.display(Ui.button("gui/slot_locked", Material.BLACK_STAINED_GLASS_PANE,
                        Ui.line("item.forge.gems.socket_unavailable"), List.of(Ui.line("item.forge.gems.socket_cap", Text.ph("cap", cap))))));
            }
        }
    }

    private void renderOpenSeat(RpgItemView view) {
        String drill = forge.catalog().drill();
        ForgeActions.SocketPlan plan = actions.planSocket(viewer, selection);
        List<Component> extra = new ArrayList<>();
        extra.add(Ui.line("item.forge.gems.open_title", Text.ph("count", view.sockets()), Text.ph("cap", plan.cap())));
        if (plan.cap() > view.sockets()) {
            extra.add(Ui.line("item.forge.gems.open_cost", Text.ph("drill", drill == null ? "?" : items.def(drill).map(ItemDef::name).orElse(drill)),
                    Text.ph("have", plan.drillHave())));
            extra.add(Component.empty());
            extra.add(Ui.line(action == Action.OPEN ? "item.forge.gems.open_chosen" : "item.forge.gems.open_click"));
        } else {
            extra.add(Ui.line("item.forge.gems.socket_cap", Text.ph("cap", plan.cap())));
        }
        ItemStack icon = drill == null ? null : Ui.displayDef(items, viewer, drill, Math.max(1, Math.min(64, plan.drillHave())), extra);
        if (icon == null) icon = Ui.button("gui/slot_locked", Material.BARRIER, Ui.line("item.forge.reason.feature_unavailable"), List.of());
        if (action == Action.OPEN) icon.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        boolean canOpen = plan.cap() > view.sockets() && drill != null;
        set(OPEN, Button.of(icon, ctx -> {
            if (forge.busy(viewer)) return;
            if (!canOpen) {
                Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason", plan.blockers().isEmpty()
                        ? Messages.item("item.forge.reason.socket_cap", Text.ph("cap", plan.cap())) : plan.blockers().getFirst()));
                ForgeFx.deny(viewer);
                return;
            }
            boolean again = action == Action.OPEN;
            clearAction();
            if (!again) action = Action.OPEN;
            ForgeFx.toggle(viewer);
            refresh();
        }));
    }

    private void renderStage() {
        if (action != Action.INSERT || stagedGem == null) return;
        int have = actions.count(viewer, stagedGem);
        ItemStack icon = Ui.displayDef(items, viewer, stagedGem, Math.max(1, Math.min(64, have)),
                List.of(Ui.line("item.forge.gems.staged"), Ui.line("item.forge.toggle.have", Text.ph("count", have)),
                        Component.empty(), Ui.line("item.forge.gems.staged_click")));
        if (icon == null) return;
        set(STAGE, Button.of(icon, ctx -> {
            clearAction();
            ForgeFx.toggle(viewer);
            refresh();
        }));
    }

    private ItemStack preview(java.util.function.Consumer<gg.resona.item.MutableRpgItem> edit, List<Component> extra) {
        ItemStack live = selectedStack();
        if (live == null) return null;
        ItemStack copy = live.clone();
        items.edit(copy, viewer, edit);
        return Ui.display(copy, items, viewer, extra);
    }

    private void renderInsert(RpgItemView view) {
        ForgeActions.InsertPlan plan = actions.planInsert(viewer, selection, stagedGem);
        String gemName = items.def(stagedGem).map(ItemDef::name).orElse(stagedGem);
        ItemStack after = preview(m -> m.addGem(stagedGem), List.of(Ui.line("item.forge.gems.preview_insert", Text.ph("gem", gemName))));
        if (after != null) set(RESULT, Button.display(after));
        set(COST_LEFT, Button.display(Ui.itemCost(items, viewer, stagedGem, 1, plan.gemHave())));
        renderExecute(Ui.line("item.forge.gems.insert"), Ui.lines("item.forge.gems.insert_lore"), plan.blockers(), false, ctx -> {
            Selection r = actions.commitInsert(viewer, selection, stagedGem);
            if (r != null) {
                selection = r;
                clearAction();
            }
            refresh();
        });
    }

    private void renderRemove(RpgItemView view) {
        ForgeActions.RemovePlan plan = actions.planRemove(viewer, selection, removeIndex);
        if (plan.gemId() == null || !plan.gemId().equals(removeGem)) {
            clearAction();
            renderIdleExecute("item.forge.gems.choose_action");
            return;
        }
        int index = removeIndex;
        String gemName = items.def(removeGem).map(ItemDef::name).orElse(removeGem);
        ItemStack after = preview(m -> m.removeGem(index), List.of(Ui.line("item.forge.gems.preview_remove", Text.ph("gem", gemName))));
        if (after != null) set(RESULT, Button.display(after));
        set(COST_LEFT, Button.display(Ui.currencyCost(Currency.GOLD, plan.gold(), actions.balance(viewer, Currency.GOLD))));
        renderExecute(Ui.line("item.forge.gems.remove"), Ui.lines("item.forge.gems.remove_lore"), plan.blockers(), false, ctx -> {
            Selection r = actions.commitRemove(viewer, selection, index, removeGem);
            if (r != null) selection = r;
            clearAction();
            refresh();
        });
    }

    private void renderOpen(RpgItemView view) {
        ForgeActions.SocketPlan plan = actions.planSocket(viewer, selection);
        int next = view.sockets() + 1;
        ItemStack after = preview(m -> m.sockets(next), List.of(Ui.line("item.forge.gems.preview_open", Text.ph("count", next))));
        if (after != null) set(RESULT, Button.display(after));
        set(COST_LEFT, Button.display(Ui.currencyCost(Currency.GOLD, plan.gold(), actions.balance(viewer, Currency.GOLD))));
        set(COST_RIGHT, Button.display(Ui.currencyCost(Currency.SHARD, plan.shards(), actions.balance(viewer, Currency.SHARD))));
        renderExecute(Ui.line("item.forge.gems.open"), Ui.lines("item.forge.gems.open_lore"), plan.blockers(), false, ctx -> {
            Selection r = actions.commitSocket(viewer, selection);
            if (r != null) selection = r;
            clearAction();
            refresh();
        });
    }

    // ------------------------------------------------------------------ combine

    private void renderCombine() {
        ForgeActions.CombinePlan plan = actions.planCombine(viewer, combineGem);
        GemFamily fam = plan.family();
        List<Component> inputLore = List.of(Ui.line("item.forge.gems.combine_input"), Ui.line("item.forge.toggle.have", Text.ph("count", plan.have())),
                Component.empty(), Ui.line("item.forge.input.deselect"));
        ItemStack input = Ui.displayDef(items, viewer, combineGem, Math.max(1, Math.min(64, plan.have())), inputLore);
        if (input != null) {
            set(INPUT, Button.of(input, ctx -> {
                combineGem = null;
                refresh();
            }));
        }
        for (int i = 0; i < SOCKETS.length; i++) {
            ItemStack icon = i < plan.have() ? Ui.displayDef(items, viewer, combineGem, 1, List.of()) : null;
            if (icon == null) {
                icon = Ui.button("gui/slot_locked", Material.GRAY_STAINED_GLASS_PANE, Ui.line("item.forge.gems.combine_missing"), List.of());
            }
            set(SOCKETS[i], Button.display(icon));
        }
        set(SEAT, Button.display(Ui.button("gui/toggle_off", Material.GRAY_DYE, Ui.line("item.forge.lock.title"),
                Ui.lines("item.forge.lock.none"))));
        GemRules.CombineQuote q = plan.quote();
        if (fam == null || q == null) {
            renderExecute(Ui.line("item.forge.gems.combine"), List.of(), plan.blockers(), false, ctx -> { });
            return;
        }
        String out = fam.item(q.toRank());
        List<Component> extra = new ArrayList<>();
        extra.add(Ui.line("item.forge.gems.combine_result", Text.ph("from", q.fromRank()), Text.ph("to", q.toRank())));
        extra.add(Ui.line(q.chance() >= 1 ? "item.forge.gems.combine_sure" : "item.forge.gems.combine_chance",
                Text.ph("chance", Formats.percent(q.chance()))));
        if (q.chance() < 1) {
            extra.add(Ui.line("item.forge.gems.combine_fail", Text.ph("lost", Math.min(forge.config().gems().failLose(), GemRules.COMBINE_INPUT))));
        }
        ItemStack result = out == null ? null : Ui.displayDef(items, viewer, out, 1, extra);
        if (result != null) set(RESULT, Button.display(result));
        set(COST_LEFT, Button.display(Ui.currencyCost(Currency.GOLD, q.gold(), plan.goldHave())));
        set(COST_RIGHT, Button.display(Ui.itemCost(items, viewer, combineGem, GemRules.COMBINE_INPUT, plan.have())));
        int batch = Math.max(1, plan.affordable());
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line("item.forge.gems.combine_once"));
        if (plan.affordable() > 1) {
            lore.add(Ui.line("item.forge.gems.combine_batch", Text.ph("count", plan.affordable()),
                    Text.ph("gold", Formats.integer(q.gold() * plan.affordable()))));
        }
        renderExecute(Ui.line("item.forge.gems.combine"), lore, plan.blockers(), false, ctx -> {
            actions.commitCombine(viewer, combineGem, ctx.shift() ? batch : 1);
            refresh();
        });
    }
}
