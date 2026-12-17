package gg.resona.item.forge.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.RpgItemView;
import gg.resona.item.forge.ForgeActions;
import gg.resona.item.forge.ForgeFx;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.SalvageCalculator;
import gg.resona.item.forge.SalvageRule;
import gg.resona.item.forge.Selection;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 분해 station. Gear clicked in the inventory is toggled into the 3×3 batch (12–14, 21–23, 30–32); 10/19/28 add every
 * eligible item of a rarity (right-click removes them); 25/38/42 preview the yield; 40 salvages, with a second click
 * within the confirmation window when the batch holds precious, bound, enhanced (+7) or socketed items; 49 clears.
 * Locked items, the held item and items bound to another account are never accepted.
 */
final class SalvageMenu extends ForgeMenu {

    private static final int[] GRID = {12, 13, 14, 21, 22, 23, 30, 31, 32};
    private static final int[] QUICK = {10, 19, 28};
    private static final Rarity[] QUICK_RARITY = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE};

    private final List<Selection> batch = new ArrayList<>();
    private List<Selection> armedFor;
    private long armedAt;

    SalvageMenu(Player viewer, ForgeService forge, Runnable back, Selection preselect) {
        super(ForgeTab.SALVAGE, viewer, forge, back, null);
    }

    private int capacity() {
        return Math.min(GRID.length, forge.config().salvage().maxBatch());
    }

    // ------------------------------------------------------------------ picking

    @Override
    protected void pick(ClickContext ctx, int slot, ItemStack item) {
        Selection sel = Selection.of(slot, item);
        if (sel == null || items.read(item).filter(RpgItemView::isGear).isEmpty()) {
            Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason", Messages.item("item.forge.reason.salvage_not_gear")));
            ForgeFx.deny(viewer);
            return;
        }
        int at = indexOf(sel);
        if (at >= 0) {
            batch.remove(at);
            changed();
            return;
        }
        Component why = actions.salvageRefusal(viewer, slot, item);
        if (why != null) {
            Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason", why));
            ForgeFx.deny(viewer);
            return;
        }
        if (batch.size() >= capacity()) {
            Messages.send(viewer, "item.forge.msg.salvage_full", Text.ph("count", capacity()));
            ForgeFx.deny(viewer);
            return;
        }
        batch.add(sel);
        changed();
    }

    private int indexOf(Selection sel) {
        for (int i = 0; i < batch.size(); i++) {
            Selection b = batch.get(i);
            if (b.slot() == sel.slot() && b.uid().equals(sel.uid())) return i;
        }
        return -1;
    }

    private void changed() {
        armedFor = null;
        ForgeFx.toggle(viewer);
        refresh();
    }

    private void quickAdd(Rarity rarity) {
        PlayerInventory inv = viewer.getInventory();
        int added = 0;
        for (int slot = 0; slot < Selection.STORAGE_SLOTS && batch.size() < capacity(); slot++) {
            ItemStack s = inv.getItem(slot);
            Selection sel = Selection.of(slot, s);
            if (sel == null || indexOf(sel) >= 0) continue;
            RpgItemView v = items.read(s).filter(RpgItemView::isGear).orElse(null);
            if (v == null || v.rarity() != rarity || actions.salvageRefusal(viewer, slot, s) != null) continue;
            batch.add(sel);
            added++;
        }
        if (added == 0) {
            Messages.send(viewer, batch.size() >= capacity() ? "item.forge.msg.salvage_full" : "item.forge.msg.salvage_none",
                    Text.ph("count", capacity()), Text.ph("rarity", Messages.get(rarity.langKey())));
            ForgeFx.deny(viewer);
            return;
        }
        changed();
    }

    private void quickRemove(Rarity rarity) {
        PlayerInventory inv = viewer.getInventory();
        boolean any = batch.removeIf(sel -> {
            ItemStack s = sel.resolve(inv);
            return s != null && items.read(s).map(v -> v.rarity() == rarity).orElse(false);
        });
        if (any) changed();
    }

    /** Drops entries whose item moved or changed since it was added. */
    private void syncBatch() {
        PlayerInventory inv = viewer.getInventory();
        if (batch.removeIf(sel -> sel.resolve(inv) == null)) armedFor = null;
    }

    // ------------------------------------------------------------------ render

    @Override
    protected void renderStation() {
        syncBatch();
        ForgeActions.SalvagePlan plan = actions.planSalvage(viewer, List.copyOf(batch));
        renderGrid(plan);
        renderQuick();
        renderPreview(plan);
        if (!batch.isEmpty()) {
            set(SEAT, Button.of(Ui.button("gui/cancel", Material.BARRIER, Ui.line("item.forge.salvage.clear"),
                    List.of(Ui.line("item.forge.salvage.clear_lore", Text.ph("count", batch.size())))), ctx -> {
                batch.clear();
                changed();
            }));
        }
        if (batch.isEmpty()) {
            renderIdleExecute("item.forge.salvage.idle");
            return;
        }
        boolean armed = armedFor != null && armedFor.equals(batch)
                && System.currentTimeMillis() - armedAt <= forge.config().salvage().confirmWindowMs();
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line("item.forge.salvage.execute_lore", Text.ph("count", plan.entries().size()),
                Text.ph("shards", Formats.integer(plan.preview().shards()))));
        if (plan.needsConfirm()) {
            lore.add(Component.empty());
            for (Component w : plan.warnings()) lore.add(Ui.line("item.forge.salvage.warning", Text.ph("reason", w)));
            lore.add(Ui.line(armed ? "item.forge.salvage.confirm_now" : "item.forge.salvage.confirm_needed",
                    Text.ph("seconds", Math.max(1, forge.config().salvage().confirmWindowMs() / 1000))));
        }
        Component name = Ui.line(armed ? "item.forge.salvage.execute_confirm" : "item.forge.salvage.execute");
        renderExecute(name, lore, plan.blockers(), armed, ctx -> {
            List<Selection> current = List.copyOf(batch);
            boolean stillArmed = armedFor != null && armedFor.equals(current)
                    && System.currentTimeMillis() - armedAt <= forge.config().salvage().confirmWindowMs();
            if (plan.needsConfirm() && !stillArmed) {
                armedFor = current;
                armedAt = System.currentTimeMillis();
                Messages.send(viewer, "item.forge.msg.salvage_confirm", Text.ph("count", current.size()),
                        Text.ph("seconds", Math.max(1, forge.config().salvage().confirmWindowMs() / 1000)));
                ForgeFx.toggle(viewer);
                refresh();
                return;
            }
            armedFor = null;
            SalvageCalculator.Result r = actions.commitSalvage(viewer, current);
            if (r != null) batch.clear();
            refresh();
        });
    }

    private void renderGrid(ForgeActions.SalvagePlan plan) {
        int cap = capacity();
        for (int i = 0; i < GRID.length; i++) {
            int slot = GRID[i];
            if (i >= cap) {
                set(slot, Button.display(Ui.button("gui/slot_locked", Material.GRAY_STAINED_GLASS_PANE,
                        Ui.line("item.forge.salvage.slot_closed"), List.of())));
                continue;
            }
            if (i >= batch.size()) {
                clear(slot);
                continue;
            }
            Selection sel = batch.get(i);
            ItemStack live = sel.resolve(viewer.getInventory());
            if (live == null) {
                clear(slot);
                continue;
            }
            RpgItemView v = items.read(live).orElse(null);
            List<Component> extra = new ArrayList<>();
            if (v != null) {
                SalvageRule rule = forge.catalog().salvageRule(v.rarity());
                extra.add(Ui.line("item.forge.salvage.item_yield", Text.ph("icon", gg.resona.item.render.Tooltips.icon("icon.currency.shard")),
                        Text.ph("shards", Formats.integer(SalvageCalculator.shards(rule, forge.config(), v.itemLevel(), v.enhance())))));
                if (!v.gems().isEmpty()) extra.add(Ui.line("item.forge.salvage.item_gems", Text.ph("count", v.gems().size())));
            }
            extra.add(Ui.line("item.forge.salvage.item_remove"));
            set(slot, Button.of(Ui.display(live, items, viewer, extra), ctx -> {
                int at = indexOf(sel);
                if (at >= 0) {
                    batch.remove(at);
                    changed();
                }
            }));
        }
    }

    private void renderQuick() {
        for (int i = 0; i < QUICK.length; i++) {
            Rarity r = QUICK_RARITY[i];
            Component rarityName = Messages.get(r.langKey());
            List<Component> lore = new ArrayList<>(Ui.lines("item.forge.salvage.quick_lore"));
            set(QUICK[i], Button.of(Ui.button("gui/rarity/" + r.id(), Material.PAPER,
                    Ui.line("item.forge.salvage.quick", Text.ph("rarity", rarityName)), lore), ctx -> {
                if (ctx.right()) quickRemove(r);
                else quickAdd(r);
            }));
        }
    }

    private void renderPreview(ForgeActions.SalvagePlan plan) {
        SalvageCalculator.Preview p = plan.preview();
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line("item.forge.salvage.preview_count", Text.ph("count", plan.entries().size()), Text.ph("cap", capacity())));
        lore.add(Ui.line("item.forge.salvage.preview_shards", Text.ph("icon", gg.resona.item.render.Tooltips.icon("icon.currency.shard")),
                Text.ph("shards", Formats.integer(p.shards()))));
        if (!p.gems().isEmpty()) {
            lore.add(Ui.line("item.forge.salvage.preview_gems_header"));
            for (Map.Entry<String, Integer> e : p.gems().entrySet()) {
                lore.add(Ui.line("item.forge.salvage.preview_gem", Text.ph("item", name(e.getKey())), Text.ph("count", e.getValue())));
            }
        }
        List<Component> extras = new ArrayList<>();
        for (SalvageCalculator.ExtraChance x : p.extras()) {
            String amount = x.max() > x.min() ? x.min() + "–" + x.max() : Integer.toString(x.min());
            extras.add(Ui.line("item.forge.salvage.preview_extra", Text.ph("item", name(x.item())), Text.ph("amount", amount),
                    Text.ph("chance", Formats.percent(x.chance())), Text.ph("count", x.eligible())));
        }
        if (!extras.isEmpty()) {
            lore.add(Ui.line("item.forge.salvage.preview_extras_header"));
            lore.addAll(extras);
        }
        set(RESULT, Button.display(Ui.button("gui/feature/forge_salvage", Material.GRINDSTONE,
                Ui.line("item.forge.salvage.preview_title"), lore)));
        if (batch.isEmpty()) return;
        set(COST_LEFT, Button.display(Ui.button("currency/shard_large", Material.PRISMARINE_CRYSTALS,
                Ui.line("item.forge.salvage.gain_shards", Text.ph("icon", gg.resona.item.render.Tooltips.icon("icon.currency.shard")),
                        Text.ph("shards", Formats.integer(p.shards()))), Ui.lines("item.forge.salvage.gain_shards_lore"))));
        if (extras.isEmpty() && p.gems().isEmpty()) {
            set(COST_RIGHT, Button.display(Ui.button("gui/slot_locked", Material.GRAY_DYE, Ui.line("item.forge.salvage.no_extras"), List.of())));
            return;
        }
        String shown = !p.extras().isEmpty() ? p.extras().getFirst().item() : p.gems().keySet().iterator().next();
        List<Component> detail = new ArrayList<>();
        if (!p.gems().isEmpty()) detail.add(Ui.line("item.forge.salvage.gems_returned", Text.ph("count",
                p.gems().values().stream().mapToInt(Integer::intValue).sum())));
        detail.addAll(extras);
        Component title = Ui.line("item.forge.salvage.extras_title");
        ItemStack icon = Ui.displayDef(items, viewer, shown, 1, List.of());
        if (icon == null) {
            icon = Ui.button("gui/info", Material.CHEST, title, detail);
        } else {
            // the first possible material as the well's picture, with the batch summary as its tooltip
            icon.unsetData(DataComponentTypes.ITEM_NAME);
            icon.setData(DataComponentTypes.CUSTOM_NAME, Text.noItalic(title));
            icon.setData(DataComponentTypes.LORE, ItemLore.lore(detail.stream().map(Text::noItalic).toList()));
        }
        set(COST_RIGHT, Button.display(icon));
    }

    private String name(String defId) {
        return items.def(defId).map(ItemDef::name).orElse(defId);
    }
}
