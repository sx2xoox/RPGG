package gg.resona.ui.settings;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.ui.MainMenuService;
import gg.resona.ui.common.UiKit;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.menu.Paginator;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings (5 rows, {@code menu.bg.settings}): two columns of four settings per page, each an icon at column 1/5
 * and a value button at column 3/7 (clicking either changes it). Bottom bar: back (36), previous (39), reset all
 * (40), next (41), help (44). Every change is saved on the account immediately.
 */
public final class SettingsMenu extends Menu {

    public static final int ROWS = 5;
    public static final String BACKGROUND = "menu.bg.settings";
    public static final int PER_PAGE = 8;
    static final int SLOT_BACK = 36, SLOT_PREV = 39, SLOT_RESET = 40, SLOT_NEXT = 41, SLOT_HELP = 44;

    private final MainMenuService service;
    private final Runnable back;
    private final SettingsCatalog catalog;
    private int page;

    public SettingsMenu(Player viewer, MainMenuService service, Runnable back) {
        super(viewer, ROWS);
        this.service = service;
        this.back = back;
        this.catalog = new SettingsCatalog(service);
    }

    /** Icon slot of the n-th entry on a page (0..7): rows 0-3, left column then right column. */
    public static int iconSlot(int index) {
        int row = index % 4;
        int col = index < 4 ? 1 : 5;
        return row * 9 + col;
    }

    public static int valueSlot(int index) {
        return iconSlot(index) + 2;
    }

    @Override
    protected Component title() {
        return Menu.title(UiKit.background(BACKGROUND, ROWS), Messages.get("ui.settings.title"));
    }

    @Override
    protected void render() {
        List<SettingEntry> visible = new ArrayList<>();
        for (SettingEntry e : catalog.entries()) if (e.available().test(viewer)) visible.add(e);
        Paginator<SettingEntry> pages = new Paginator<>(visible, PER_PAGE);
        pages.setPage(Math.clamp(page, 0, Math.max(0, pages.pages() - 1)));
        page = pages.page();
        List<SettingEntry> current = pages.current();
        for (int i = 0; i < current.size(); i++) {
            SettingEntry e = current.get(i);
            java.util.function.Consumer<gg.resona.ui.menu.ClickContext> click = ctx -> {
                // A double click sends LEFT, LEFT, DOUBLE_CLICK: without the filter a toggle would flip three times.
                if (!UiKit.plainClick(ctx.click())) return;
                e.click().accept(viewer, ctx.right());
                UiKit.cue(viewer, UiKit.Cue.TOGGLE);
                if (viewer.getOpenInventory().getTopInventory().getHolder(false) == this) refresh();
            };
            set(iconSlot(i), Button.silent(icon(e), click));
            set(valueSlot(i), Button.silent(valueIcon(e), click));
        }
        set(SLOT_BACK, Button.of(UiKit.icon("gui/back", Material.ARROW,
                Messages.item(back == null ? "ui.common.close" : "ui.common.back"), List.of()), ctx -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        if (pages.hasPrev()) {
            set(SLOT_PREV, Button.of(UiKit.icon("gui/arrow_prev", Material.ARROW, Messages.item("ui.common.prev"),
                    List.of(UiKit.line("ui.common.page", Text.ph("page", page + 1), Text.ph("pages", pages.pages())))), ctx -> {
                page--;
                refresh();
            }));
        }
        if (pages.hasNext()) {
            set(SLOT_NEXT, Button.of(UiKit.icon("gui/arrow_next", Material.ARROW, Messages.item("ui.common.next"),
                    List.of(UiKit.line("ui.common.page", Text.ph("page", page + 1), Text.ph("pages", pages.pages())))), ctx -> {
                page++;
                refresh();
            }));
        }
        set(SLOT_RESET, Button.of(UiKit.icon("gui/cancel", Material.BARRIER, Messages.item("ui.settings.reset.name"),
                UiKit.lines("ui.settings.reset.lore")), ctx -> confirmReset()));
        set(SLOT_HELP, Button.display(UiKit.icon("gui/info", Material.BOOK, Messages.item("ui.settings.help.name"),
                UiKit.lines("ui.settings.help.lore", Text.ph("page", page + 1), Text.ph("pages", pages.pages())))));
    }

    private ItemStack icon(SettingEntry e) {
        List<Component> lore = new ArrayList<>(Messages.has(e.loreKey()) ? UiKit.lines(e.loreKey()) : List.of());
        lore.add(Component.empty());
        lore.add(UiKit.line("ui.settings.current", Text.ph("value", e.value().apply(viewer))));
        return UiKit.icon(e.model(), e.fallback(), Messages.item(e.nameKey()), lore);
    }

    private ItemStack valueIcon(SettingEntry e) {
        Boolean on = e.on() == null ? null : e.on().apply(viewer);
        String model = on == null ? "gui/arrow_next" : on ? "gui/toggle_on" : "gui/toggle_off";
        Material fallback = on == null ? Material.CLOCK : on ? Material.LIME_DYE : Material.GRAY_DYE;
        String hint = on == null ? "ui.settings.hint." + (e.id().equals("ui_volume") || e.id().equals("chat_channel")
                || e.id().startsWith("dialogue_") ? "cycle" : "open")
                : "ui.settings.hint.toggle";
        List<Component> lore = UiKit.lines(hint);
        Component name = Messages.item("ui.settings.value_name", Text.ph("name", Messages.get(e.nameKey())),
                Text.ph("value", e.value().apply(viewer)));
        return UiKit.icon(model, fallback, name, lore);
    }

    private void confirmReset() {
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("ui.settings.reset.title"))
                .heading(Messages.get("ui.settings.reset.heading"))
                .body(Messages.get("ui.settings.reset.body"))
                .confirm(Messages.get("ui.settings.reset.ok"), Art.Style.DANGER, p -> {
                    catalog.resetAll(p);
                    Messages.send(p, "ui.settings.reset.done");
                    UiKit.cue(p, UiKit.Cue.CONFIRM);
                    reopen();
                })
                .cancel(Messages.get("ui.common.cancel"), p -> reopen())
                .build().show();
    }

    private void reopen() {
        if (!viewer.isOnline()) return;
        SettingsMenu m = new SettingsMenu(viewer, service, back);
        m.page = page;
        m.open();
    }
}
