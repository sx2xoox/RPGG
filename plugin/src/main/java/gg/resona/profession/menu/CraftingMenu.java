package gg.resona.profession.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.model.ItemDef;
import gg.resona.profession.ContentView;
import gg.resona.profession.craft.CraftController;
import gg.resona.profession.craft.QualityRoller;
import gg.resona.profession.model.Ingredient;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profession.progress.Mastery;
import gg.resona.profession.progress.XpCurve;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Crafting menu ({@code menu.bg.crafting}, ART.md §14.2): recipe list 0–3·9–12·18–21·27–30·36–39, ingredients
 * 5–7·14–16, queue 24, quantity 32/34, result 33, craft 42, NAV6. Opened at a station it crafts; opened anywhere
 * else it is a read-only recipe book.
 */
public final class CraftingMenu extends Menu {

    static final int[] RECIPES = {0, 1, 2, 3, 9, 10, 11, 12, 18, 19, 20, 21, 27, 28, 29, 30, 36, 37, 38, 39};
    static final int[] INGREDIENTS = {5, 6, 7, 14, 15, 16};
    static final int QUEUE = 24, MINUS = 32, RESULT = 33, PLUS = 34, CRAFT = 42;
    static final int BACK = 45, PREV = 48, INFO = 49, NEXT = 50, HELP = 53;

    private final MenuContext ctx;
    private final Profession profession;
    private final Location station;
    private final Runnable back;
    private int page;
    private boolean onlyCraftable;
    private String selected;
    private int quantity = 1;

    public CraftingMenu(MenuContext ctx, Player viewer, Profession profession, Location station, Runnable back) {
        super(viewer, 6);
        this.ctx = ctx;
        this.profession = profession;
        this.station = station;
        this.back = back;
    }

    @Override
    protected Component title() {
        Component t = Messages.get(station != null ? "profession.craft.title" : "profession.craft.title_book",
                Text.ph("profession", Ui.profession(profession)));
        return Menu.title(Ui.background("menu.bg.crafting", "menu.bg.generic_6"), t);
    }

    public void show() {
        ctx.open().opened(viewer, this);
        open();
    }

    @Override
    protected void onClose(InventoryCloseEvent.Reason reason) {
        ctx.open().closed(viewer, this);
    }

    private PlayerSession session() {
        return ctx.plugin().sessions().active(viewer);
    }

    private List<RecipeDef> list(PlayerSession s, Map<String, Integer> have) {
        List<RecipeDef> all = ctx.view().get().recipes(profession);
        if (!onlyCraftable) return all;
        int level = ctx.progress().level(s, profession);
        List<RecipeDef> out = new ArrayList<>();
        for (RecipeDef r : all) if (r.level() <= level && units(r, have) > 0) out.add(r);
        return out;
    }

    private static int units(RecipeDef r, Map<String, Integer> have) {
        int max = Integer.MAX_VALUE;
        for (Ingredient i : r.ingredients()) max = Math.min(max, have.getOrDefault(i.item(), 0) / i.amount());
        return max == Integer.MAX_VALUE ? 0 : max;
    }

    @Override
    protected void render() {
        PlayerSession s = session();
        if (s == null) return;
        ContentView v = ctx.view().get();
        Map<String, Integer> have = gg.resona.profession.craft.Inventories.counts(viewer, ctx.items());
        int level = ctx.progress().level(s, profession);
        List<RecipeDef> recipes = list(s, have);
        int pages = Math.max(1, (recipes.size() + RECIPES.length - 1) / RECIPES.length);
        page = Math.max(0, Math.min(page, pages - 1));
        RecipeDef sel = selected == null ? null : v.recipe(selected);
        if (sel != null && sel.profession() != profession) sel = null;
        if (sel == null && !recipes.isEmpty()) {
            sel = recipes.get(page * RECIPES.length < recipes.size() ? page * RECIPES.length : 0);
            selected = sel.id();
        }

        for (int i = 0; i < RECIPES.length; i++) {
            int idx = page * RECIPES.length + i;
            if (idx >= recipes.size()) break;
            RecipeDef r = recipes.get(idx);
            set(RECIPES[i], Button.of(recipeIcon(s, r, level, have, r == sel), c -> {
                selected = r.id();
                quantity = 1;
                click();
                refresh();
            }));
        }
        if (recipes.isEmpty()) {
            set(RECIPES[0], Button.display(Ui.icon("gui/slot_empty", Material.BARRIER, Ui.line("profession.craft.empty"),
                    List.of(Ui.line(onlyCraftable ? "profession.craft.empty_filtered" : "profession.craft.empty_none")))));
        }

        if (sel != null) renderSelection(s, sel, level, have);
        renderQueue();

        set(BACK, Button.of(Ui.icon("gui/back", Material.ARROW, Ui.line(back != null ? "profession.ui.back" : "profession.ui.close"), List.of()), c -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        if (page > 0) {
            set(PREV, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Ui.line("profession.ui.prev"),
                    List.of(Ui.line("profession.ui.page", Text.ph("page", page + 1), Text.ph("pages", pages)))), c -> {
                page--;
                refresh();
            }));
        }
        if (page < pages - 1) {
            set(NEXT, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Ui.line("profession.ui.next"),
                    List.of(Ui.line("profession.ui.page", Text.ph("page", page + 1), Text.ph("pages", pages)))), c -> {
                page++;
                refresh();
            }));
        }
        set(INFO, Button.of(infoIcon(s, level), c -> {
            onlyCraftable = !onlyCraftable;
            page = 0;
            click();
            refresh();
        }));
        set(HELP, Button.display(Ui.icon("gui/info", Material.BOOK, Ui.line("profession.craft.help.name"), Ui.lines("profession.craft.help.lore"))));
    }

    private ItemStack recipeIcon(PlayerSession s, RecipeDef r, int level, Map<String, Integer> have, boolean selectedNow) {
        String outId = ctx.craft().outputId(r, s);
        ItemDef def = outId == null ? null : ctx.items().def(outId).orElse(null);
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line("profession.craft.lore.category", Text.ph("category", Messages.get("profession.category." + r.category()))));
        lore.add(Ui.line(level >= r.level() ? "profession.craft.lore.level_ok" : "profession.craft.lore.level_low", Text.ph("level", r.level())));
        lore.add(Component.empty());
        for (Ingredient i : r.ingredients()) {
            int n = have.getOrDefault(i.item(), 0);
            lore.add(Ui.line(n >= i.amount() ? "profession.craft.lore.ingredient_ok" : "profession.craft.lore.ingredient_low",
                    Text.ph("item", Ui.itemName(ctx.items(), i.item())), Text.ph("have", n), Text.ph("need", i.amount())));
        }
        lore.add(Component.empty());
        lore.add(Ui.line("profession.craft.lore.time", Text.ph("time", Formats.decimal(r.seconds())), Text.ph("xp", r.xp())));
        int units = level >= r.level() ? units(r, have) : 0;
        lore.add(Ui.line(selectedNow ? "profession.craft.lore.selected" : units > 0 ? "profession.craft.lore.craftable" : "profession.craft.lore.select",
                Text.ph("count", units)));
        Component name = ctx.craft().outputName(r, viewer);
        if (r.output().amount() > 1) name = Messages.get("profession.craft.lore.name_amount", Text.ph("item", name), Text.ph("count", r.output().amount()));
        Material fallback = def == null ? Material.PAPER : matchOr(def.material(), Material.PAPER);
        ItemStack icon = Ui.icon(def == null ? null : def.model(), fallback, Text.noItalic(name), lore, selectedNow);
        icon.setAmount(Math.max(1, Math.min(64, r.output().amount())));
        return icon;
    }

    private void renderSelection(PlayerSession s, RecipeDef r, int level, Map<String, Integer> have) {
        int maxQty = ctx.config().get().craft().maxQuantity();
        int units = level >= r.level() ? Math.min(maxQty, ctx.craft().craftable(viewer, r)) : 0;
        quantity = Math.max(1, Math.min(quantity, Math.max(1, units)));
        for (int i = 0; i < INGREDIENTS.length && i < r.ingredients().size(); i++) {
            Ingredient ing = r.ingredients().get(i);
            ItemDef d = ctx.items().def(ing.item()).orElse(null);
            int need = ing.amount() * quantity;
            int n = have.getOrDefault(ing.item(), 0);
            List<Component> lore = List.of(Ui.line(n >= need ? "profession.craft.lore.ingredient_have_ok" : "profession.craft.lore.ingredient_have_low",
                    Text.ph("have", n), Text.ph("need", need)));
            ItemStack icon = Ui.icon(d == null ? null : d.model(), d == null ? Material.BARRIER : matchOr(d.material(), Material.PAPER),
                    Text.noItalic(Ui.itemName(ctx.items(), ing.item())), lore);
            icon.setAmount(Math.max(1, Math.min(99, need)));
            set(INGREDIENTS[i], Button.display(icon));
        }

        Mastery m = ctx.progress().mastery(s, profession);
        double margin = level - r.level() + 100 * m.get(PerkEffect.QUALITY_BONUS, 1);
        double[] q = QualityRoller.chances(margin, m.get(PerkEffect.MASTERWORK, 1));
        String outId = ctx.craft().outputId(r, s);
        ItemDef def = outId == null ? null : ctx.items().def(outId).orElse(null);
        List<Component> lore = new ArrayList<>();
        boolean gear = def != null && def.isGear();
        lore.add(Ui.line(gear ? "profession.craft.result.gear" : "profession.craft.result.stack"));
        for (int i = 4; i >= 0; i--) {
            lore.add(Ui.line(gear ? "profession.craft.result.quality_gear_" + i : "profession.craft.result.quality_stack_" + i,
                    Text.ph("quality", Messages.get("item.quality.q" + i)), Text.ph("chance", Formats.percent(q[i]))));
        }
        if (gear) lore.add(Ui.line("profession.craft.result.item_level", Text.ph("level", Math.max(1, s.level()))));
        ItemStack result = Ui.icon(def == null ? null : def.model(), def == null ? Material.BARRIER : matchOr(def.material(), Material.PAPER),
                Text.noItalic(ctx.craft().outputName(r, viewer)), lore, false);
        result.setAmount(Math.max(1, Math.min(64, r.output().amount() * quantity)));
        set(RESULT, Button.display(result));

        set(MINUS, Button.of(Ui.icon("gui/arrow_down", Material.RED_STAINED_GLASS_PANE, Ui.line("profession.craft.qty.minus"),
                Ui.lines("profession.craft.qty.lore", Text.ph("count", quantity), Text.ph("max", Math.max(1, units)))), c -> adjust(c, -1, units)));
        set(PLUS, Button.of(Ui.icon("gui/arrow_up", Material.LIME_STAINED_GLASS_PANE, Ui.line("profession.craft.qty.plus"),
                Ui.lines("profession.craft.qty.lore", Text.ph("count", quantity), Text.ph("max", Math.max(1, units)))), c -> adjust(c, 1, units)));

        String state;
        if (station == null) state = "profession.craft.button.book";
        else if (level < r.level()) state = "profession.craft.button.level";
        else if (def == null) state = "profession.craft.button.no_output";
        else if (units <= 0 && units(r, have) > 0) state = "profession.craft.button.reserved";
        else if (units <= 0) state = "profession.craft.button.missing";
        else state = "profession.craft.button.ready";
        boolean ready = state.endsWith("ready");
        double secs = r.seconds() * (1 - m.get(PerkEffect.CRAFT_SPEED, 0.6)) * quantity;
        ItemStack craft = Ui.icon(ready ? "gui/confirm" : "gui/slot_locked", ready ? Material.LIME_DYE : Material.GRAY_DYE,
                Ui.line(ready ? "profession.craft.button.name" : "profession.craft.button.name_off"),
                List.of(Ui.line(state, Text.ph("count", quantity), Text.ph("time", Formats.duration(Math.round(Math.ceil(secs)))),
                        Text.ph("level", r.level()))), ready);
        set(CRAFT, Button.of(craft, c -> {
            if (!ready) {
                deny();
                return;
            }
            CraftController.Refusal res = ctx.craft().enqueue(viewer, new CraftController.Station(station, profession), r, quantity);
            if (res != CraftController.Refusal.OK) {
                Messages.send(viewer, "profession.craft.refuse." + res.name().toLowerCase(java.util.Locale.ROOT),
                        Text.ph("size", ctx.config().get().craft().queueSize()));
                deny();
            } else {
                viewer.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.MASTER, 0.6f, 1.2f));
                quantity = 1;
            }
            refresh();
        }));
    }

    private void renderQueue() {
        CraftController.QueueView q = ctx.craft().queue(viewer);
        List<Component> lore = new ArrayList<>();
        if (q == null) {
            lore.add(Ui.line("profession.craft.queue.empty", Text.ph("size", ctx.config().get().craft().queueSize())));
        } else {
            lore.add(Ui.line("profession.craft.queue.header", Text.ph("profession", Ui.profession(q.profession())),
                    Text.ph("count", q.jobs().size()), Text.ph("size", ctx.config().get().craft().queueSize())));
            int i = 0;
            for (CraftController.Job j : q.jobs()) {
                Component name = ctx.craft().outputName(j.recipe(), viewer);
                if (i == 0) {
                    lore.add(Ui.line("profession.craft.queue.current", Text.ph("item", name), Text.ph("done", j.total() - j.remaining()),
                            Text.ph("total", j.total()), Text.ph("bar", Ui.bar(q.unitProgress(), 8))));
                } else {
                    lore.add(Ui.line("profession.craft.queue.line", Text.ph("item", name), Text.ph("total", j.total())));
                }
                i++;
            }
            lore.add(Component.empty());
            lore.addAll(Ui.lines("profession.craft.queue.cancel_hint"));
        }
        // idle: a clock (an arrow here would read as "next page"); running: the item being made, stack = units left
        String model = null;
        Material fallback = Material.CLOCK;
        int left = 1;
        if (q != null && !q.jobs().isEmpty()) {
            CraftController.Job cur = q.jobs().getFirst();
            String outId = ctx.craft().outputId(cur.recipe(), session());
            ItemDef d = outId == null ? null : ctx.items().def(outId).orElse(null);
            if (d != null) {
                model = d.model();
                fallback = matchOr(d.material(), Material.CLOCK);
            }
            left = cur.remaining();
        }
        ItemStack icon = Ui.icon(model, fallback, Ui.line(q == null ? "profession.craft.queue.name_idle" : "profession.craft.queue.name"),
                lore, q != null);
        icon.setAmount(Math.max(1, Math.min(64, left)));
        set(QUEUE, Button.of(icon, c -> {
            if (q == null) return;
            if (c.shift()) {
                ctx.craft().cancelAll(viewer, "profession.craft.cancel.manual");
            } else if (c.right()) {
                ctx.craft().removeJob(viewer, q.jobs().size() - 1);
            } else {
                return;
            }
            click();
            refresh();
        }));
    }

    private ItemStack infoIcon(PlayerSession s, int level) {
        ProfessionDef def = ctx.view().get().profession(profession);
        long xp = ctx.progress().data(s).entry(profession).xp;
        List<Component> lore = new ArrayList<>();
        lore.add(Ui.line("profession.ui.level", Text.ph("level", level), Text.ph("max", XpCurve.MAX_LEVEL)));
        if (level < XpCurve.MAX_LEVEL) {
            lore.add(Ui.line("profession.ui.xp", Text.ph("bar", Ui.bar(XpCurve.progress(level, xp), 10)),
                    Text.ph("xp", Formats.integer(xp)), Text.ph("next", Formats.integer(XpCurve.toNext(level)))));
        }
        lore.add(Component.empty());
        lore.add(Ui.line(onlyCraftable ? "profession.craft.filter.only" : "profession.craft.filter.all"));
        lore.add(Ui.line("profession.craft.filter.hint"));
        return Ui.icon(def == null ? null : def.icon(), def == null ? Material.BOOK : def.fallback(),
                Text.noItalic(Ui.profession(profession)), lore, onlyCraftable);
    }

    private void adjust(ClickContext c, int sign, int units) {
        int max = Math.max(1, units);
        if (c.right()) quantity = sign < 0 ? 1 : max;
        else quantity = Math.max(1, Math.min(max, quantity + sign * (c.shift() ? 10 : 1)));
        click();
        refresh();
    }

    private void click() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.MASTER, 0.4f, 1.0f));
    }

    private void deny() {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.7f));
    }

    static Material matchOr(String raw, Material fallback) {
        Material m = raw == null ? null : Material.matchMaterial(raw);
        return m == null || !m.isItem() ? fallback : m;
    }
}
