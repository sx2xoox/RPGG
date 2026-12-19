package gg.resona.progression.ui;

import gg.resona.combat.Element;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.mob.model.MobDef;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.codex.CodexMath;
import gg.resona.progression.codex.CodexService;
import gg.resona.progression.codex.LoreDef;
import gg.resona.progression.codex.MonsterNote;
import gg.resona.stat.Stat;
import gg.resona.ui.menu.Button;
import gg.resona.ui.screen.DialogueScreen;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Codex (도감): monsters with kill milestones, items per category, places and lore. Lore and hunter's notes open in
 * the dialogue screen (long text is paged there).
 */
public final class CodexMenu extends ProgressionMenu {

    public enum Tab { MONSTERS, ITEMS, PLACES, LORE;

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final int PER_PAGE = GRID.length;
    private static final Map<String, Material> MOB_FALLBACK = Map.of(
            "beast", Material.LEATHER, "humanoid", Material.IRON_SWORD, "spirit", Material.PHANTOM_MEMBRANE,
            "construct", Material.IRON_BLOCK, "undead", Material.BONE, "aberration", Material.ENDER_EYE,
            "elemental", Material.BLAZE_POWDER, "cultist", Material.BELL);

    private Tab tab;
    private int page;
    private int itemCategory;
    private int loreCategory = -1;

    public CodexMenu(Player viewer, Progression pg, Tab tab, @Nullable Runnable back) {
        super(viewer, pg, "menu.bg.codex", back);
        this.tab = tab == null ? Tab.MONSTERS : tab;
    }

    @Override
    protected Component heading() {
        return Messages.get("progression.codex.menu.title", Text.ph("tab", Messages.get("progression.codex.tab." + tab.id())));
    }

    @Override
    protected void render(PlayerSession s) {
        CodexService c = pg.codex();
        for (Tab t : Tab.values()) {
            boolean on = t == tab;
            set(TAB_SLOTS[t.ordinal()], Button.of(Ui.icon("gui/codex/tab_" + t.id() + (on ? "_on" : ""), tabMaterial(t),
                    Messages.item(on ? "progression.codex.tab_on" : "progression.codex.tab_off", Text.ph("tab", Messages.get("progression.codex.tab." + t.id()))),
                    tabLore(s, t), on), ctx -> {
                if (tab == t) return;
                tab = t;
                page = 0;
                click();
                open();
            }));
        }
        List<Button> entries = switch (tab) {
            case MONSTERS -> monsters(s, c);
            case ITEMS -> items(s, c);
            case PLACES -> places(s, c);
            case LORE -> lore(s, c);
        };
        int pages = Math.max(1, (entries.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= entries.size()) break;
            set(GRID[i], entries.get(idx));
        }
        backButton();
        if (page > 0) set(48, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Messages.item("progression.ui.prev_page"), List.of()), ctx -> {
            page--;
            click();
            refresh();
        }));
        set(49, Button.display(Ui.icon("gui/page", Material.BOOK, Messages.item("progression.ui.page", Text.ph("page", page + 1), Text.ph("pages", pages)),
                List.of())));
        if (page < pages - 1) set(50, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Messages.item("progression.ui.next_page"), List.of()), ctx -> {
            page++;
            click();
            refresh();
        }));
        filterButton(s, c);
        set(53, Button.display(Ui.icon("gui/feature/codex", Material.WRITABLE_BOOK, Messages.item("progression.codex.summary.name"), summary(s, c))));
    }

    private static Material tabMaterial(Tab t) {
        return switch (t) {
            case MONSTERS -> Material.ZOMBIE_HEAD;
            case ITEMS -> Material.CHEST;
            case PLACES -> Material.FILLED_MAP;
            case LORE -> Material.WRITTEN_BOOK;
        };
    }

    private List<Component> tabLore(PlayerSession s, Tab t) {
        CodexService c = pg.codex();
        return switch (t) {
            case MONSTERS -> List.of(Messages.item("progression.codex.tab_progress.monsters",
                    Text.ph("have", c.monstersSeen(s)), Text.ph("total", c.monsters().size())));
            case ITEMS -> List.of(Messages.item("progression.codex.tab_progress.items",
                    Text.ph("percent", CodexMath.percent(c.itemsFound(s, null), c.itemsTotal(null)))));
            case PLACES -> {
                int zones = pg.ctx().zones == null ? 0 : (int) pg.ctx().zones.zones().stream().filter(z -> c.zones(s).contains(z.id())).count();
                int total = pg.ctx().zones == null ? 0 : pg.ctx().zones.zones().size();
                yield List.of(Messages.item("progression.codex.tab_progress.places", Text.ph("have", zones), Text.ph("total", total),
                        Text.ph("pois", c.pois(s).size())));
            }
            case LORE -> List.of(Messages.item("progression.codex.tab_progress.lore",
                    Text.ph("have", c.loreCount(s)), Text.ph("total", pg.ctx().content().lore().size())));
        };
    }

    private List<Component> summary(PlayerSession s, CodexService c) {
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("progression.codex.summary.account"));
        lore.add(Component.empty());
        lore.add(Messages.item("progression.codex.summary.monsters", Text.ph("have", c.monstersSeen(s)), Text.ph("total", c.monsters().size()),
                Text.ph("complete", c.monstersComplete(s))));
        lore.add(Messages.item("progression.codex.summary.items", Text.ph("have", c.itemsFound(s, null)), Text.ph("total", c.itemsTotal(null))));
        lore.add(Messages.item("progression.codex.summary.lore", Text.ph("have", c.loreCount(s)), Text.ph("total", pg.ctx().content().lore().size())));
        Map<Stat, Double> bonus = c.bonuses(s);
        lore.add(Component.empty());
        if (bonus.isEmpty()) {
            lore.add(Messages.item("progression.codex.summary.no_bonus"));
        } else {
            lore.add(Messages.item("progression.codex.summary.bonus"));
            lore.addAll(Ui.stats(bonus, 1));
        }
        return lore;
    }

    private void filterButton(PlayerSession s, CodexService c) {
        if (tab == Tab.ITEMS) {
            List<ItemCategory> cats = c.itemCategories();
            if (cats.isEmpty()) return;
            itemCategory = Math.floorMod(itemCategory, cats.size());
            List<Component> lore = new ArrayList<>();
            for (int i = 0; i < cats.size(); i++) {
                ItemCategory cat = cats.get(i);
                lore.add(Messages.item(i == itemCategory ? "progression.codex.filter.selected" : "progression.codex.filter.option",
                        Text.ph("name", Messages.get("item.category." + cat.name().toLowerCase(Locale.ROOT))),
                        Text.ph("percent", CodexMath.percent(c.itemsFound(s, cat), c.itemsTotal(cat)))));
            }
            lore.add(Component.empty());
            lore.add(Messages.item("progression.codex.filter.hint"));
            set(TAB_SLOTS[4], Button.of(Ui.icon("gui/sort", Material.HOPPER, Messages.item("progression.codex.filter.items"), lore), ctx -> {
                itemCategory += ctx.right() ? -1 : 1;
                page = 0;
                click();
                refresh();
            }));
        } else if (tab == Tab.LORE) {
            LoreDef.Category[] cats = LoreDef.Category.values();
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item(loreCategory < 0 ? "progression.codex.filter.selected" : "progression.codex.filter.option",
                    Text.ph("name", Messages.get("progression.codex.lore_category.all")), Text.ph("percent", "")));
            for (int i = 0; i < cats.length; i++) {
                lore.add(Messages.item(i == loreCategory ? "progression.codex.filter.selected" : "progression.codex.filter.option",
                        Text.ph("name", Messages.get("progression.codex.lore_category." + cats[i].id())), Text.ph("percent", "")));
            }
            lore.add(Component.empty());
            lore.add(Messages.item("progression.codex.filter.hint"));
            set(TAB_SLOTS[4], Button.of(Ui.icon("gui/sort", Material.HOPPER, Messages.item("progression.codex.filter.lore"), lore), ctx -> {
                int n = cats.length + 1;
                loreCategory = Math.floorMod(loreCategory + 1 + (ctx.right() ? -1 : 1), n) - 1;
                page = 0;
                click();
                refresh();
            }));
        }
    }

    // ------------------------------------------------------------------ monsters

    private List<Button> monsters(PlayerSession s, CodexService c) {
        List<Button> out = new ArrayList<>();
        for (MobDef m : c.monsters()) out.add(monster(s, c, m));
        return out;
    }

    private Button monster(PlayerSession s, CodexService c, MobDef m) {
        long kills = c.kills(s, m.id());
        long[] ms = c.milestones(m);
        int tier = CodexMath.tier(kills, ms);
        String cat = m.codex().toLowerCase(Locale.ROOT);
        Material fb = MOB_FALLBACK.getOrDefault(cat, Material.PAPER);
        if (tier == 0) {
            List<Component> lore = List.of(Messages.item("progression.codex.monster.category", Text.ph("category", Messages.get("mob.codex." + cat))),
                    Messages.item("progression.codex.monster.unknown_hint"));
            return Button.display(Ui.icon("gui/codex/unknown", Material.GRAY_DYE, Messages.item("progression.codex.unknown"), lore));
        }
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.item("progression.codex.monster.header", Text.ph("category", Messages.get("mob.codex." + cat)),
                Text.ph("rank", Messages.get("mob.rank." + m.rank().name().toLowerCase(Locale.ROOT))),
                Text.ph("min", m.level().min()), Text.ph("max", m.level().max())));
        lore.add(Component.empty());
        long next = CodexMath.next(kills, ms);
        lore.add(Messages.item("progression.codex.monster.kills", Text.ph("kills", Formats.integer(kills)),
                Text.ph("tier", tier), Text.ph("max", ms.length)));
        lore.add(Messages.item("progression.codex.monster.bar", Text.ph("bar", Ui.bar(CodexMath.progress(kills, ms), 10)),
                Text.ph("next", next < 0 ? Messages.get("progression.codex.monster.mastered") : Messages.get("progression.codex.monster.next", Text.ph("next", Formats.integer(next))))));
        if (tier >= 2) {
            lore.add(Component.empty());
            lore.add(Messages.item("progression.codex.monster.weakness", Text.ph("element", m.weakness() == null
                    ? Messages.get("progression.codex.monster.none") : element(m.weakness()))));
            List<Component> res = new ArrayList<>();
            for (Map.Entry<Element, Double> e : m.resist().entrySet()) {
                if (Math.abs(e.getValue()) < 1e-9) continue;
                res.add(Messages.get("progression.codex.monster.resist_entry", Text.ph("element", element(e.getKey())),
                        Text.ph("value", (e.getValue() > 0 ? "+" : "") + Formats.percent(e.getValue()))));
            }
            if (!res.isEmpty()) {
                lore.add(Messages.item("progression.codex.monster.resist",
                        Text.ph("list", Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Messages.get("progression.ui.separator")), res))));
            }
        } else {
            lore.add(Messages.item("progression.codex.monster.locked_info", Text.ph("kills", Formats.integer(ms.length > 1 ? ms[1] : ms[0]))));
        }
        if (!m.lore().isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(Ui.content(m.lore(), "muted"));
        }
        MonsterNote note = c.note(m.id());
        lore.add(Component.empty());
        boolean noteOpen = note != null && tier >= CodexService.NOTE_TIER;
        if (note != null) {
            lore.add(Messages.item(noteOpen ? "progression.codex.monster.note_open" : "progression.codex.monster.note_locked",
                    Text.ph("kills", Formats.integer(ms[Math.min(CodexService.NOTE_TIER, ms.length) - 1]))));
        }
        lore.add(Messages.item("progression.codex.monster.bonus_hint", Text.ph("category", Messages.get("mob.codex." + cat))));
        Component name = Text.item("<c:text>" + Text.escape(m.name()) + "</c:text>");
        var icon = Ui.icon("gui/codex/mob/" + m.id(), fb, name, lore, tier >= ms.length);
        if (!noteOpen) return Button.display(icon);
        return Button.of(icon, ctx -> showText(Text.mm(note.author()), null, Messages.get("progression.codex.monster.note_role", Text.ph("mob", m.name())),
                List.of(note.text())));
    }

    private static Component element(Element e) {
        return Messages.get(e.langKey()).colorIfAbsent(Text.color(e.paletteName()));
    }

    // ------------------------------------------------------------------ items

    private List<Button> items(PlayerSession s, CodexService c) {
        List<ItemCategory> cats = c.itemCategories();
        if (cats.isEmpty()) return List.of();
        ItemCategory cat = cats.get(Math.floorMod(itemCategory, cats.size()));
        List<Button> out = new ArrayList<>();
        for (ItemDef d : c.items(cat)) {
            if (!c.discovered(s, d.id())) {
                out.add(Button.display(Ui.icon("gui/codex/unknown", Material.GRAY_DYE, Messages.item("progression.codex.unknown"),
                        List.of(Messages.item("progression.codex.item.unknown_hint", Text.ph("category", Messages.get("item.category." + cat.name().toLowerCase(Locale.ROOT))))))));
                continue;
            }
            String palette = d.rarity() == null ? "text" : d.rarity().paletteTag();
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("progression.codex.item.header",
                    Text.ph("rarity", d.rarity() == null ? Component.empty() : Messages.get(d.rarity().langKey())),
                    Text.ph("category", Messages.get("item.category." + cat.name().toLowerCase(Locale.ROOT)))));
            if (d.requiredLevel() > 0) lore.add(Messages.item("progression.codex.item.level", Text.ph("level", d.requiredLevel())));
            if (!d.flavor().isEmpty()) {
                lore.add(Component.empty());
                lore.addAll(Ui.content(d.flavor(), "muted"));
            } else if (!d.description().isEmpty()) {
                lore.add(Component.empty());
                lore.addAll(Ui.content(d.description(), "muted"));
            }
            Material mat = d.material() == null ? null : Material.matchMaterial(d.material());
            if (mat == null || !mat.isItem() || mat.isAir()) mat = Material.PAPER;
            out.add(Button.display(Ui.icon(d.model(), mat, Text.item("<c:" + palette + ">" + Text.escape(d.name()) + "</c:" + palette + ">"), lore)));
        }
        return out;
    }

    // ------------------------------------------------------------------ places

    private List<Button> places(PlayerSession s, CodexService c) {
        List<Button> out = new ArrayList<>();
        if (pg.ctx().zones == null) return out;
        List<ZoneDef> zones = pg.ctx().zones.zones().stream()
                .sorted(java.util.Comparator.comparingInt(ZoneDef::levelMin).thenComparing(ZoneDef::id)).toList();
        for (ZoneDef z : zones) {
            List<PoiDef> pois = pg.ctx().zones.pois().stream().filter(p -> z.id().equals(p.zone())).toList();
            long found = pois.stream().filter(p -> c.pois(s).contains(p.id())).count();
            long shown = pois.stream().filter(p -> !p.hidden() || c.pois(s).contains(p.id())).count();
            if (!c.zones(s).contains(z.id())) {
                out.add(Button.display(Ui.icon("gui/codex/unknown", Material.GRAY_DYE, Messages.item("progression.codex.unknown"),
                        List.of(Messages.item("progression.codex.place.unknown_hint")))));
                continue;
            }
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("progression.codex.place.header", Text.ph("type", Messages.get("progression.codex.zone_type." + z.type().id())),
                    Text.ph("min", z.levelMin()), Text.ph("max", z.levelMax())));
            if (!z.description().isEmpty()) {
                lore.add(Component.empty());
                lore.addAll(Ui.content(z.description(), "muted"));
            }
            if (shown > 0) {
                lore.add(Component.empty());
                lore.add(Messages.item("progression.codex.place.pois", Text.ph("have", found), Text.ph("total", shown)));
                for (PoiDef p : pois) {
                    boolean has = c.pois(s).contains(p.id());
                    if (!has && p.hidden()) continue;
                    lore.add(has ? Messages.item("progression.codex.place.poi_found", Text.ph("name", p.name()))
                            : Messages.item("progression.codex.place.poi_missing"));
                }
            }
            Component name = pg.ctx().zones.displayName(z);
            out.add(Button.display(Ui.icon("gui/zone/" + z.id(), Material.FILLED_MAP, Text.noItalic(name), lore)));
        }
        return out;
    }

    // ------------------------------------------------------------------ lore

    private List<Button> lore(PlayerSession s, CodexService c) {
        List<Button> out = new ArrayList<>();
        LoreDef.Category[] cats = LoreDef.Category.values();
        LoreDef.Category only = loreCategory >= 0 && loreCategory < cats.length ? cats[loreCategory] : null;
        for (LoreDef l : pg.ctx().content().lore()) {
            if (only != null && l.category() != only) continue;
            // a page that only one answer of a quest choice opens (unlocks with eq, docs/modules/diversity_activities.md §1)
            boolean choice = l.unlocks().stream().anyMatch(u -> u.eq() > 0);
            if (!c.loreUnlocked(s, l.id())) {
                out.add(Button.display(Ui.icon("gui/codex/unknown", Material.GRAY_DYE, Messages.item("progression.codex.unknown"),
                        List.of(Messages.item(choice ? "progression.codex.lore.locked_choice" : "progression.codex.lore.locked",
                                Text.ph("category", Messages.get("progression.codex.lore_category." + l.category().id())))))));
                continue;
            }
            boolean fresh = !c.loreRead(s, l.id());
            List<Component> lore = new ArrayList<>();
            lore.add(Messages.item("progression.codex.lore.header", Text.ph("category", Messages.get("progression.codex.lore_category." + l.category().id()))));
            if (l.source() != null && !l.source().isEmpty()) lore.add(Messages.item("progression.codex.lore.source", Text.ph("source", Text.mm(l.source()))));
            if (choice) lore.add(Messages.item("progression.codex.lore.choice"));
            lore.add(Component.empty());
            String first = l.text().isEmpty() ? "" : Text.plain(Text.mm(l.text().getFirst()));
            if (!first.isEmpty()) lore.addAll(Ui.content(List.of(first.length() > 60 ? first.substring(0, 58) + "…" : first), "muted"));
            lore.add(Component.empty());
            lore.add(Messages.item("progression.codex.lore.read_hint"));
            Component name = Messages.item(fresh ? "progression.codex.lore.name_new" : "progression.codex.lore.name", Text.ph("title", Text.mm(l.title())));
            out.add(Button.of(Ui.icon(choice ? "gui/codex/lore_choice" : "gui/codex/lore_" + l.category().id(), fresh ? Material.WRITABLE_BOOK : Material.BOOK, name, lore, fresh), ctx -> {
                PlayerSession now = pg.ctx().session(viewer);
                if (now == null) return;
                c.markRead(now, l.id());
                showText(l.source() == null || l.source().isEmpty() ? Text.mm(l.title()) : Text.mm(l.source()), l.portrait(), Text.mm(l.title()), l.text());
            }));
        }
        return out;
    }

    /** Shows long text in the dialogue screen, then comes back here. */
    private void showText(Component speaker, @Nullable String portrait, Component role, List<String> paragraphs) {
        Component body = Component.empty();
        for (int i = 0; i < paragraphs.size(); i++) {
            if (i > 0) body = body.append(Component.newline()).append(Component.newline());
            body = body.append(Text.mm(paragraphs.get(i)));
        }
        Runnable reopen = reopen();
        DialogueScreen.Builder b = DialogueScreen.builder(viewer).speaker(speaker).role(role).text(body)
                .response(DialogueScreen.Response.of(Messages.get("progression.codex.lore.back"), p -> reopen.run()))
                .onClose(p -> reopen.run());
        if (portrait != null && !portrait.isEmpty()) b.portrait(portrait);
        b.build().show();
    }
}
