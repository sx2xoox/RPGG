package gg.resona.progression.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.title.TitleDef;
import gg.resona.progression.title.TitleService;
import gg.resona.ui.menu.Button;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Titles (칭호): owned ones first; click to wear one. Cosmetic only. */
public final class TitleMenu extends ProgressionMenu {

    private static final int PER_PAGE = GRID.length;
    /** Tab filters: everything, then the three big sources, then the rest. */
    private static final String[] TABS = {"all", "achievement", "reputation", "season", "other"};
    private static final Material[] TAB_FALLBACK = {Material.NAME_TAG, Material.GOLDEN_HELMET, Material.WHITE_BANNER, Material.CLOCK, Material.BOOK};
    private int page;
    private boolean seen;
    private int tab;

    public TitleMenu(Player viewer, Progression pg, @Nullable Runnable back) {
        super(viewer, pg, "menu.bg.achievements", back);
    }

    @Override
    protected Component heading() {
        return Messages.get("progression.title.menu.title");
    }

    @Override
    protected void render(PlayerSession s) {
        TitleService t = pg.titles();
        List<TitleDef> list = new ArrayList<>();
        for (int k = 0; k < TABS.length; k++) {
            int idx = k;
            boolean on = k == tab;
            int have = 0;
            int total = 0;
            for (TitleDef d : t.all()) {
                if (!matches(d, k) || (d.hidden() && !t.owns(s, d.id()))) continue;
                total++;
                if (t.owns(s, d.id())) have++;
            }
            set(TAB_SLOTS[k], Button.of(Ui.icon("gui/title/tab_" + TABS[k], TAB_FALLBACK[k],
                    Messages.item(on ? "progression.achievement.menu.tab_on" : "progression.achievement.menu.tab_off",
                            Text.ph("category", Messages.get("progression.title.menu.tab." + TABS[k]))),
                    List.of(Messages.item("progression.title.menu.owned", Text.ph("have", have), Text.ph("total", total))), on), ctx -> {
                if (tab == idx) return;
                tab = idx;
                page = 0;
                click();
                refresh();
            }));
        }
        for (TitleDef d : t.all()) if (matches(d, tab) && (t.owns(s, d.id()) || !d.hidden())) list.add(d);
        list.sort(Comparator.comparing((TitleDef d) -> !t.owns(s, d.id())).thenComparing(TitleDef::source)
                .thenComparingInt(TitleDef::order).thenComparing(TitleDef::id));
        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.clamp(page, 0, pages - 1);
        String equipped = t.equipped(s);
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            set(GRID[i], entry(s, list.get(idx), equipped));
        }
        backButton();
        if (page > 0) set(48, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Messages.item("progression.ui.prev_page"), List.of()), ctx -> {
            page--;
            click();
            refresh();
        }));
        TitleDef cur = t.def(equipped);
        List<Component> curLore = new ArrayList<>();
        curLore.add(cur == null ? Messages.item("progression.title.menu.none") : Messages.item("progression.title.menu.current", Text.ph("title", t.name(cur))));
        curLore.add(Messages.item("progression.title.menu.owned", Text.ph("have", t.ownedCount(s)), Text.ph("total", t.all().size())));
        curLore.add(Component.empty());
        curLore.addAll(Ui.lines("progression.title.menu.cosmetic"));
        set(49, Button.display(Ui.icon("gui/info", Material.BOOK, Messages.item("progression.ui.page", Text.ph("page", page + 1), Text.ph("pages", pages)), List.of())));
        set(53, Button.display(Ui.icon("gui/info", Material.NAME_TAG, Messages.item("progression.title.menu.info"), curLore)));
        if (page < pages - 1) set(50, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Messages.item("progression.ui.next_page"), List.of()), ctx -> {
            page++;
            click();
            refresh();
        }));
        if (cur != null) {
            set(47, Button.of(Ui.icon("gui/cancel", Material.BARRIER, Messages.item("progression.title.menu.unequip"), List.of()), ctx -> {
                PlayerSession now = pg.ctx().session(viewer);
                if (now != null && t.equip(now, null)) {
                    click();
                    Messages.send(viewer, "progression.title.unequipped");
                }
                refresh();
            }));
        }
        if (!seen) {
            seen = true;
            pg.ctx().plugin.sync(() -> {
                PlayerSession now = pg.ctx().session(viewer);
                if (now != null) t.markSeen(now);
            });
        }
    }

    private static boolean matches(TitleDef d, int tab) {
        return switch (tab) {
            case 1 -> d.source() == TitleDef.Source.ACHIEVEMENT;
            case 2 -> d.source() == TitleDef.Source.REPUTATION;
            case 3 -> d.source() == TitleDef.Source.SEASON;
            case 4 -> d.source() != TitleDef.Source.ACHIEVEMENT && d.source() != TitleDef.Source.REPUTATION
                    && d.source() != TitleDef.Source.SEASON;
            default -> true;
        };
    }

    private Button entry(PlayerSession s, TitleDef d, @Nullable String equipped) {
        TitleService t = pg.titles();
        boolean owned = t.owns(s, d.id());
        boolean worn = d.id().equals(equipped);
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("progression.title.menu.source", Text.ph("source", Messages.get("progression.title.source." + d.source().id()))));
        if (d.description() != null && !d.description().isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(Ui.content(List.of(d.description()), "muted"));
        }
        lore.add(Component.empty());
        lore.add(Messages.item(worn ? "progression.title.menu.worn" : owned ? "progression.title.menu.equip_hint" : "progression.title.menu.not_owned"));
        Component name = owned ? Text.noItalic(t.name(d)) : Messages.item("progression.title.menu.locked_name", Text.ph("title", Text.plain(t.name(d))));
        if (owned && t.isFresh(s, d.id())) name = Messages.item("progression.title.menu.fresh", Text.ph("title", t.name(d)));
        String model = worn ? "gui/title/worn" : owned ? "gui/title/owned" : "gui/title/locked";
        var icon = Ui.icon(model, worn ? Material.GOLDEN_HELMET : owned ? Material.NAME_TAG : Material.GRAY_DYE, name, lore, worn);
        if (!owned) return Button.display(icon);
        return Button.silent(icon, ctx -> {
            PlayerSession now = pg.ctx().session(viewer);
            if (now == null) return;
            boolean ok = worn ? t.equip(now, null) : t.equip(now, d.id());
            if (ok) {
                viewer.playSound(viewer.getLocation(), Sound.ITEM_ARMOR_EQUIP_GOLD, 0.7f, 1.2f);
                Messages.send(viewer, worn ? "progression.title.unequipped" : "progression.title.equipped", Text.ph("title", t.name(d)));
            }
            refresh();
        });
    }
}
