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

    private static final int PER_PAGE = 45;
    private int page;
    private boolean seen;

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
        for (TitleDef d : t.all()) if (t.owns(s, d.id()) || !d.hidden()) list.add(d);
        list.sort(Comparator.comparing((TitleDef d) -> !t.owns(s, d.id())).thenComparing(TitleDef::source)
                .thenComparingInt(TitleDef::order).thenComparing(TitleDef::id));
        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.clamp(page, 0, pages - 1);
        String equipped = t.equipped(s);
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            set(i, entry(s, list.get(idx), equipped));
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
        set(49, Button.display(Ui.icon("gui/info", Material.NAME_TAG, Messages.item("progression.title.menu.info"), curLore)));
        if (page < pages - 1) set(50, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Messages.item("progression.ui.next_page"), List.of()), ctx -> {
            page++;
            click();
            refresh();
        }));
        if (cur != null) {
            set(53, Button.of(Ui.icon("gui/cancel", Material.BARRIER, Messages.item("progression.title.menu.unequip"), List.of()), ctx -> {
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
