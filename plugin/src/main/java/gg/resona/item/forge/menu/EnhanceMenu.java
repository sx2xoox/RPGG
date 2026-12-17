package gg.resona.item.forge.menu;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.RpgItemView;
import gg.resona.item.forge.EnhanceRules;
import gg.resona.item.forge.ForgeActions;
import gg.resona.item.forge.ForgeFx;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.Selection;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 강화 station. 19 gear, 13 protection scroll toggle, 22 blessing toggle, 25 next-level preview, 38 gold, 42 shards,
 * 40 attempt, 49 lock. The attempt plays a four-blow build-up; payment, roll and result happen only at its end after
 * a full re-validation, and closing the station during the build-up cancels it without cost.
 */
final class EnhanceMenu extends ForgeMenu implements ForgeService.EnhanceWatcher {

    private static final int PROTECTION = 13;
    private static final int BLESSING = 22;

    private boolean protect;
    private boolean bless;
    private boolean animating;
    private int animStep;

    EnhanceMenu(Player viewer, ForgeService forge, Runnable back, Selection preselect) {
        super(ForgeTab.ENHANCE, viewer, forge, back, preselect);
    }

    @Override
    protected Component refusal(RpgItemView v) {
        if (v.baseDamageMax() <= 0 && v.baseArmor() <= 0) return Messages.item("item.forge.reason.no_base_stats");
        return null;
    }

    @Override
    protected void pick(ClickContext ctx, int slot, ItemStack item) {
        if (!pickGear(slot, item)) {
            Messages.send(viewer, "item.forge.msg.pick_gear");
            ForgeFx.deny(viewer);
        }
    }

    @Override
    protected void selected(Selection old, Selection now) {
        if (old == null || now == null || !old.uid().equals(now.uid())) {
            protect = false;
            bless = false;
        }
    }

    // ------------------------------------------------------------------ render

    @Override
    protected void renderStation() {
        renderInput("item.forge.input.enhance");
        renderLockSeat();
        RpgItemView view = selectedView();
        if (view == null) {
            renderIdleExecute("item.forge.enhance.idle");
            renderToggles(null);
            return;
        }
        ForgeActions.EnhancePlan plan = actions.planEnhance(viewer, selection, bless, protect);
        renderToggles(plan);
        renderPreview(view, plan);
        EnhanceRules.Quote q = plan.quote();
        if (q != null) {
            set(COST_LEFT, Button.display(Ui.currencyCost(Currency.GOLD, q.gold(), plan.goldHave())));
            if (q.shards() > 0) set(COST_RIGHT, Button.display(Ui.currencyCost(Currency.SHARD, q.shards(), plan.shardsHave())));
            else set(COST_RIGHT, Button.display(Ui.button("currency/shard_large", Material.PRISMARINE_CRYSTALS,
                    Ui.line("item.forge.cost.none", Text.ph("currency", Messages.get("currency.shard"))), List.of())));
        }
        if (animating) {
            set(EXECUTE, Button.display(Ui.button("gui/confirm", Material.ORANGE_STAINED_GLASS_PANE,
                    Ui.line("item.forge.enhance.working"), List.of(progress(animStep, ForgeService.ENHANCE_STEPS)), true)));
            return;
        }
        List<Component> lore = new ArrayList<>();
        if (q != null) {
            lore.add(Ui.line("item.forge.enhance.execute_lore", Text.ph("from", q.current()), Text.ph("to", q.target()),
                    Text.ph("chance", Formats.percent(q.chance()))));
            if (q.protectionApplies()) lore.add(Ui.line("item.forge.enhance.uses_protection"));
            if (q.blessingApplies()) lore.add(Ui.line("item.forge.enhance.uses_blessing"));
            if (q.dropsOnFail() && !q.protectionApplies()) lore.add(Ui.line("item.forge.enhance.risk_drop", Text.ph("level", q.failLevel())));
        }
        renderExecute(Ui.line("item.forge.enhance.execute", Text.ph("to", q == null ? view.enhance() : q.target())), lore,
                plan.blockers(), false, false, ctx -> start()); // startEnhance applies the forge gate itself
    }

    private void renderToggles(ForgeActions.EnhancePlan plan) {
        EnhanceRules.Quote q = plan == null ? null : plan.quote();
        String protId = forge.catalog().protection();
        String blessId = forge.catalog().blessing();
        renderToggle(PROTECTION, protId, protect, plan == null ? actions.count(viewer, protId) : plan.protectionHave(),
                q == null ? "item.forge.enhance.protection_idle"
                        : q.dropsOnFail() ? "item.forge.enhance.protection_useful" : "item.forge.enhance.protection_useless",
                () -> protect = !protect);
        renderToggle(BLESSING, blessId, bless, plan == null ? actions.count(viewer, blessId) : plan.blessingHave(),
                q == null ? "item.forge.enhance.blessing_idle"
                        : EnhanceRules.blessingUseful(q.current()) ? "item.forge.enhance.blessing_useful" : "item.forge.enhance.blessing_useless",
                () -> bless = !bless);
    }

    private void renderToggle(int slot, String defId, boolean on, int have, String stateKey, Runnable flip) {
        if (defId == null) {
            set(slot, Button.display(Ui.button("gui/slot_locked", Material.BARRIER, Ui.line("item.forge.reason.feature_unavailable"),
                    List.of())));
            return;
        }
        List<Component> extra = new ArrayList<>();
        extra.add(Ui.line(on ? "item.forge.toggle.on" : "item.forge.toggle.off"));
        extra.add(Ui.line("item.forge.toggle.have", Text.ph("count", have)));
        extra.addAll(Ui.lines(stateKey));
        extra.add(Component.empty());
        extra.add(Ui.line(on ? "item.forge.toggle.click_off" : "item.forge.toggle.click_on"));
        ItemStack icon = Ui.displayDef(items, viewer, defId, Math.max(1, Math.min(have, 64)), extra);
        if (icon == null) return;
        if (on) icon.setData(io.papermc.paper.datacomponent.DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        set(slot, Button.of(icon, ctx -> {
            if (animating || forge.busy(viewer)) {
                ForgeFx.deny(viewer);
                return;
            }
            if (!on && have <= 0) {
                String name = items.def(defId).map(d -> d.name()).orElse(defId);
                Messages.send(viewer, "item.forge.msg.refused", Text.ph("reason",
                        Messages.item("item.forge.reason.not_enough_item", Text.ph("item", name), Text.ph("amount", 1))));
                ForgeFx.deny(viewer);
                return;
            }
            flip.run();
            ForgeFx.toggle(viewer);
            refresh();
        }));
    }

    private void renderPreview(RpgItemView view, ForgeActions.EnhancePlan plan) {
        EnhanceRules.Quote q = plan.quote();
        ItemStack live = selectedStack();
        if (live == null) return;
        List<Component> extra = new ArrayList<>();
        extra.add(Ui.line("item.forge.enhance.preview_header"));
        if (q == null) {
            extra.add(Ui.line("item.forge.enhance.preview_level", Text.ph("dots", dots(view.enhance(), view.enhance())),
                    Text.ph("from", view.enhance()), Text.ph("to", view.enhance())));
            extra.add(Ui.line("item.forge.enhance.maxed"));
            set(RESULT, Button.display(Ui.display(live, items, viewer, extra)));
            return;
        }
        ItemStack next = live.clone();
        items.edit(next, viewer, m -> m.enhance(q.target()));
        RpgItemView nv = items.read(next).orElse(view);
        extra.add(Ui.line("item.forge.enhance.preview_level", Text.ph("dots", dots(q.current(), q.target())),
                Text.ph("from", q.current()), Text.ph("to", q.target())));
        if (view.baseDamageMax() > 0) {
            extra.add(Ui.line("item.forge.enhance.preview_damage",
                    Text.ph("from", Formats.integer(view.damageMin()) + "–" + Formats.integer(view.damageMax())),
                    Text.ph("to", Formats.integer(nv.damageMin()) + "–" + Formats.integer(nv.damageMax()))));
        }
        if (view.baseArmor() > 0) {
            extra.add(Ui.line("item.forge.enhance.preview_armor", Text.ph("from", Formats.integer(view.armor())),
                    Text.ph("to", Formats.integer(nv.armor()))));
        }
        extra.add(Component.empty());
        extra.add(Ui.line(q.blessingApplies() ? "item.forge.enhance.chance_blessed" : "item.forge.enhance.chance",
                Text.ph("chance", Formats.percent(q.chance())), Text.ph("base", Formats.percent(q.baseChance()))));
        if (!q.canFail()) {
            extra.add(Ui.line("item.forge.enhance.fail_none"));
        } else if (q.protectionApplies()) {
            extra.add(Ui.line("item.forge.enhance.fail_protected", Text.ph("level", q.current())));
        } else if (q.dropsOnFail()) {
            extra.add(Ui.line("item.forge.enhance.fail_drop", Text.ph("level", q.failLevel())));
        } else {
            extra.add(Ui.line("item.forge.enhance.fail_keep", Text.ph("level", q.current())));
        }
        if (animating) {
            extra.add(Component.empty());
            extra.add(progress(animStep, ForgeService.ENHANCE_STEPS));
        }
        ItemStack icon = Ui.display(next, items, viewer, extra);
        set(RESULT, Button.display(icon));
    }

    /** Enhancement track: filled dots up to {@code from}, the target dot highlighted, empty dots to the cap. */
    private static Component dots(int from, int to) {
        boolean glyphs = Glyphs.has("icon.ui.tier_dot") && Glyphs.has("icon.ui.tier_dot_empty");
        Component out = Component.empty();
        for (int i = 1; i <= EnhanceRules.MAX; i++) {
            Component dot;
            if (glyphs) {
                // Empty dots keep the glyph's own outline colour: a tint multiplies the texture and would sink it into the tooltip.
                dot = i <= to
                        ? Glyphs.get("icon.ui.tier_dot").component(i <= from ? Palette.PRIMARY : Palette.ACCENT)
                        : Glyphs.get("icon.ui.tier_dot_empty").component(NamedTextColor.WHITE);
            } else {
                TextColor tint = i <= from ? Palette.PRIMARY : i <= to ? Palette.ACCENT : Palette.MUTED;
                dot = Messages.item(i <= to ? "item.forge.enhance.dot_on" : "item.forge.enhance.dot_off").color(tint);
            }
            out = out.append(dot);
            if (i % 5 == 0 && i < EnhanceRules.MAX) out = out.append(Component.text(" "));
        }
        return out;
    }

    private static Component progress(int step, int steps) {
        Component bar = Component.empty();
        for (int i = 0; i < steps; i++) {
            bar = bar.append(Messages.item(i < step ? "item.forge.enhance.progress_on" : "item.forge.enhance.progress_off"));
        }
        return Ui.line("item.forge.enhance.progress", Text.ph("bar", bar));
    }

    // ------------------------------------------------------------------ sequence

    private void start() {
        if (animating) return;
        animating = true;
        animStep = 0;
        forge.startEnhance(viewer, selection, bless, protect, this);
        if (!forge.busy(viewer)) {
            // refused (no animation registered) or finished instantly (animation-ticks 0): callbacks already ran
            animating = false;
        }
        refresh();
    }

    @Override
    public boolean stillOpen() {
        return super.stillOpen();
    }

    @Override
    public void step(int step, int steps) {
        animStep = step + 1;
        refresh();
    }

    @Override
    public void finished(ForgeActions.EnhanceResult result) {
        animating = false;
        if (result.selection() != null) selection = result.selection();
        // keep the protection choice for the next attempt only while the player still has scrolls
        if (protect && actions.count(viewer, forge.catalog().protection()) <= 0) protect = false;
        if (bless && actions.count(viewer, forge.catalog().blessing()) <= 0) bless = false;
        if (stillOpen()) refresh();
    }

    @Override
    public void cancelled() {
        animating = false;
        if (stillOpen()) refresh();
    }

    @Override
    protected void onClose() {
        if (animating) forge.cancelEnhance(viewer);
    }
}
