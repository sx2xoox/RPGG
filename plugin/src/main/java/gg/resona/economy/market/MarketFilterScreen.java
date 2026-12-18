package gg.resona.economy.market;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.economy.MarketService;
import gg.resona.economy.common.EconomyText;
import gg.resona.economy.common.Ui;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.Rarity;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.ChoiceScreen;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.TextInputScreen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Market search: class, slot, minimum rarity, item level range and name (text input), each a plate that opens a
 * choice list or a text input; apply / reset at the bottom. Changes apply only when "apply" is pressed.
 */
final class MarketFilterScreen extends Screen {

    private static final int ROW_CLASS = 0;
    private static final int ROW_SLOT = 1;
    private static final int ROW_RARITY = 2;
    private static final int ROW_LEVEL = 3;
    private static final int ROW_NAME = 4;
    private static final int ROW_BUTTONS = 5;
    private static final int PLATE_COL = 2;
    private static final int LABEL_X = Grid.TEXT_LEFT;
    private static final int LABEL_WIDTH = Grid.slotX(PLATE_COL) - Grid.TEXT_LEFT - 4;
    private static final int PLATE_TEXT_X = Grid.slotX(PLATE_COL) + 45;
    private static final int PLATE_TEXT_WIDTH = 84;
    private static final int APPLY_COL = 1;
    private static final int RESET_COL = 5;

    private final MarketService market;
    private final MarketMenu.State state;
    /** The market window's way back (the hub), handed back to it when the filter closes. */
    private final Runnable exit;

    MarketFilterScreen(Player viewer, MarketService market, MarketMenu.State state, Runnable exit) {
        super(viewer, Frame.INVENTORY);
        this.market = market;
        this.state = state;
        this.exit = exit;
    }

    private MarketFilter f() {
        return state.filter();
    }

    // ------------------------------------------------------------------ values

    static Component classValue(MarketFilter f) {
        return f.classId() == null ? Messages.get("economy.market.filter.any") : Component.text(EconomyText.className(f.classId()));
    }

    static Component slotValue(MarketFilter f) {
        return f.slot() == null ? Messages.get("economy.market.filter.any") : Messages.get(f.slot().langKey());
    }

    static Component rarityValue(MarketFilter f) {
        return f.rarity() == null ? Messages.get("economy.market.filter.any")
                : Messages.get("economy.market.filter.rarity_value", Text.ph("rarity", Ui.rarityName(f.rarity())));
    }

    static Component levelValue(MarketFilter f) {
        if (f.minLevel() == 0 && f.maxLevel() == 0) return Messages.get("economy.market.filter.any");
        if (f.maxLevel() == 0) return Messages.get("economy.market.filter.level_min", Text.ph("min", f.minLevel()));
        if (f.minLevel() == 0) return Messages.get("economy.market.filter.level_max", Text.ph("max", f.maxLevel()));
        if (f.minLevel() == f.maxLevel()) return Messages.get("economy.market.filter.level_exact", Text.ph("level", f.minLevel()));
        return Messages.get("economy.market.filter.level_range", Text.ph("min", f.minLevel()), Text.ph("max", f.maxLevel()));
    }

    static Component nameValue(MarketFilter f) {
        return f.query() == null ? Messages.get("economy.market.filter.any")
                : Messages.get("economy.market.filter.name_value", Text.ph("text", EconomyText.safe(f.query())));
    }

    /** Lore lines describing a filter (market window filter button). */
    static List<Component> summary(MarketFilter f, MarketService market) {
        List<Component> out = new ArrayList<>();
        out.add(Ui.line("economy.market.filter.line", Text.ph("label", Messages.get("economy.market.filter.class")), Text.ph("value", classValue(f))));
        out.add(Ui.line("economy.market.filter.line", Text.ph("label", Messages.get("economy.market.filter.slot")), Text.ph("value", slotValue(f))));
        out.add(Ui.line("economy.market.filter.line", Text.ph("label", Messages.get("economy.market.filter.rarity")), Text.ph("value", rarityValue(f))));
        out.add(Ui.line("economy.market.filter.line", Text.ph("label", Messages.get("economy.market.filter.level")), Text.ph("value", levelValue(f))));
        out.add(Ui.line("economy.market.filter.line", Text.ph("label", Messages.get("economy.market.filter.search")), Text.ph("value", nameValue(f))));
        return out;
    }

    // ------------------------------------------------------------------ art

    @Override
    protected void compose(Canvas c) {
        int hits = market.browse(f()).size();
        header(c, Messages.get("economy.market.filter.title"), Messages.get("economy.market.filter.hits", Text.ph("count", hits)));
        plate(c, ROW_CLASS, Messages.get("economy.market.filter.class"), classValue(f()));
        plate(c, ROW_SLOT, Messages.get("economy.market.filter.slot"), slotValue(f()));
        plate(c, ROW_RARITY, Messages.get("economy.market.filter.rarity"), rarityValue(f()));
        plate(c, ROW_LEVEL, Messages.get("economy.market.filter.level"), levelValue(f()));
        plate(c, ROW_NAME, Messages.get("economy.market.filter.search"), nameValue(f()));
        c.glyph(Art.button(3, Art.Style.PRIMARY, ROW_BUTTONS), Grid.slotX(APPLY_COL));
        c.glyph(Art.button(3, f().narrowed() ? Art.Style.NORMAL : Art.Style.DISABLED, ROW_BUTTONS), Grid.slotX(RESET_COL));
        c.text(fonts.body(), Grid.rowTop(ROW_BUTTONS), Grid.slotX(APPLY_COL) + 27, fit(Messages.get("economy.market.filter.apply"), 48),
                Canvas.Align.CENTER);
        c.text(fonts.body(), Grid.rowTop(ROW_BUTTONS), Grid.slotX(RESET_COL) + 27, fit(Messages.get("economy.market.filter.reset"), 48),
                Canvas.Align.CENTER);
    }

    private void plate(Canvas c, int row, Component label, Component value) {
        c.text(fonts.body(), Grid.rowTop(row), LABEL_X, fit(label, LABEL_WIDTH), Canvas.Align.LEFT);
        c.glyph(Art.button(5, Art.Style.NORMAL, row), Grid.slotX(PLATE_COL));
        c.text(fonts.body(), Grid.rowTop(row), PLATE_TEXT_X, fit(value, PLATE_TEXT_WIDTH), Canvas.Align.CENTER);
    }

    // ------------------------------------------------------------------ buttons

    private MarketFilterScreen with(MarketFilter nf) {
        return new MarketFilterScreen(viewer, market, new MarketMenu.State(nf, 0, MarketMenu.Mode.BROWSE), exit);
    }

    private void plateButton(int row, String labelKey, Runnable open) {
        Button b = action(Art.blank(Messages.get(labelKey), List.of(Ui.line("economy.market.filter.click_edit"))), ctx -> open.run());
        spanRow(b, row, PLATE_COL, PLATE_COL + 4);
    }

    @Override
    protected void render() {
        plateButton(ROW_CLASS, "economy.market.filter.class", this::pickClass);
        plateButton(ROW_SLOT, "economy.market.filter.slot", this::pickSlot);
        plateButton(ROW_RARITY, "economy.market.filter.rarity", this::pickRarity);
        plateButton(ROW_LEVEL, "economy.market.filter.level", this::askLevels);
        plateButton(ROW_NAME, "economy.market.filter.search", this::askName);
        Button apply = action(Art.blank(Messages.get("economy.market.filter.apply"), List.of()), ctx -> back(f()));
        spanRow(apply, ROW_BUTTONS, APPLY_COL, APPLY_COL + 2);
        Button reset = action(Art.blank(Messages.get("economy.market.filter.reset"), List.of()), ctx -> with(f().cleared()).show());
        spanRow(reset, ROW_BUTTONS, RESET_COL, RESET_COL + 2);
    }

    @Override
    protected void onEscape() {
        back(f());
    }

    private void back(MarketFilter nf) {
        MarketMenu.State st = new MarketMenu.State(nf, 0, MarketMenu.Mode.BROWSE);
        market.remember(viewer, st);
        new MarketMenu(viewer, market, st, exit).open();
    }

    private <T> void choose(String titleKey, List<T> values, Function<T, Component> label, Function<T, ItemStack> icon,
                            Function<T, MarketFilter> apply) {
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        opts.add(new ChoiceScreen.Option(null, Messages.get("economy.market.filter.any"), null, List.of(),
                p -> with(apply.apply(null)).show()));
        for (T v : values) {
            opts.add(new ChoiceScreen.Option(icon.apply(v), label.apply(v), null, List.of(), p -> with(apply.apply(v)).show()));
        }
        new ChoiceScreen(viewer, Frame.INVENTORY, Messages.get(titleKey), Messages.get("economy.market.filter.choose"), opts,
                p -> with(f()).show()).show();
    }

    private void pickClass() {
        List<ClassDef> classes = market.plugin().services().find(ClassService.class).map(ClassService::playable).orElse(List.of());
        choose("economy.market.filter.class_title", classes, d -> Component.text(d.name()),
                d -> Ui.icon(List.of("gui/class/" + d.id(), "class/" + d.id()), Material.PLAYER_HEAD, Component.text(d.name()),
                        List.of(), false),
                d -> f().withClass(d == null ? null : d.id()));
    }

    private void pickSlot() {
        List<EquipSlot> slots = List.of(EquipSlot.values());
        choose("economy.market.filter.slot_title", slots, s -> Messages.get(s.langKey()),
                s -> Ui.icon("gui/slot_" + s.id(), Material.ITEM_FRAME, Messages.get(s.langKey()), List.of()),
                s -> f().withSlot(s));
    }

    private void pickRarity() {
        List<Rarity> rs = List.of(Rarity.values());
        choose("economy.market.filter.rarity_title", rs,
                r -> Messages.get("economy.market.filter.rarity_value", Text.ph("rarity", Ui.rarityName(r))),
                r -> Ui.icon("gui/rarity/" + r.id(), Material.PAPER, Ui.rarityName(r), List.of()),
                r -> f().withRarity(r));
    }

    private void askLevels() {
        TextInputScreen.builder(viewer)
                .title(Messages.get("economy.market.filter.level_title"))
                .label(Messages.get("economy.market.filter.level"))
                .prompt(Messages.get("economy.market.filter.level_prompt"))
                .initial(f().minLevel() == 0 && f().maxLevel() == 0 ? ""
                        : (f().minLevel() == 0 ? "" : f().minLevel()) + "-" + (f().maxLevel() == 0 ? "" : f().maxLevel()))
                .coverInventory(false)
                .validator(t -> MarketFilter.parseLevels(t) == null ? Messages.get("economy.market.filter.level_invalid") : null)
                .onSubmit((p, t) -> {
                    int[] lv = MarketFilter.parseLevels(t);
                    if (lv == null) return;
                    with(f().withLevels(lv[0], lv[1])).show();
                })
                .onCancel(p -> with(f()).show())
                .build().show();
    }

    private void askName() {
        TextInputScreen.builder(viewer)
                .title(Messages.get("economy.market.filter.search_title"))
                .label(Messages.get("economy.market.filter.search"))
                .prompt(Messages.get("economy.market.filter.search_prompt"))
                .initial(f().query() == null ? "" : f().query())
                .coverInventory(false)
                .onSubmit((p, t) -> with(f().withQuery(t)).show())
                .onCancel(p -> with(f()).show())
                .build().show();
    }
}
