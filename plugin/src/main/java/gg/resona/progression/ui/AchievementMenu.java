package gg.resona.progression.ui;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.achievement.AchievementCategory;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.achievement.AchievementLogic;
import gg.resona.progression.achievement.AchievementService;
import gg.resona.progression.achievement.Medal;
import gg.resona.progression.title.TitleDef;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.IconState;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Achievements (업적): one tab per category, tiers with medals, points and character-slot milestones. */
public final class AchievementMenu extends ProgressionMenu {

    private enum Filter { ALL, OPEN, DONE }

    private static final int PER_PAGE = GRID.length;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");

    private AchievementCategory category;
    private Filter filter = Filter.ALL;
    private int page;

    public AchievementMenu(Player viewer, Progression pg, @Nullable AchievementCategory category, @Nullable Runnable back) {
        super(viewer, pg, "menu.bg.achievements", back);
        this.category = category == null ? AchievementCategory.COMBAT : category;
    }

    @Override
    protected Component heading() {
        return Messages.get("progression.achievement.menu.title", Text.ph("category", Messages.get("progression.achievement.category." + category.id())));
    }

    @Override
    protected void render(PlayerSession s) {
        AchievementService a = pg.achievements();
        AchievementCategory[] cats = AchievementCategory.values();
        int group = category.ordinal() / TAB_SLOTS.length;
        int groups = (cats.length + TAB_SLOTS.length - 1) / TAB_SLOTS.length;
        for (int k = 0; k < TAB_SLOTS.length; k++) {
            int idx = group * TAB_SLOTS.length + k;
            if (idx >= cats.length) break;
            AchievementCategory c = cats[idx];
            boolean on = c == category;
            set(TAB_SLOTS[k], Button.of(Ui.icon("gui/achievement/category_" + c.id(), categoryMaterial(c),
                    Messages.item(on ? "progression.achievement.menu.tab_on" : "progression.achievement.menu.tab_off",
                            Text.ph("category", Messages.get("progression.achievement.category." + c.id()))),
                    tabLore(s, c), on), ctx -> {
                if (category == c) return;
                category = c;
                page = 0;
                click();
                open();
            }));
        }
        if (groups > 1) {
            int nextGroup = (group + 1) % groups;
            List<Component> gl = new ArrayList<>();
            for (int idx = nextGroup * TAB_SLOTS.length; idx < Math.min(cats.length, (nextGroup + 1) * TAB_SLOTS.length); idx++) {
                gl.add(Messages.item("progression.achievement.menu.group_entry",
                        Text.ph("category", Messages.get("progression.achievement.category." + cats[idx].id())),
                        Text.ph("have", a.unlockedTiers(s, cats[idx])), Text.ph("total", a.totalTiers(cats[idx]))));
            }
            gl.add(Component.empty());
            gl.add(Messages.item("progression.achievement.menu.group_hint"));
            set(46, Button.of(Ui.icon(nextGroup > group ? "gui/arrow_down" : "gui/arrow_up", Material.SPECTRAL_ARROW,
                    Messages.item("progression.achievement.menu.group_name", Text.ph("page", nextGroup + 1), Text.ph("pages", groups)), gl), ctx -> {
                category = cats[nextGroup * TAB_SLOTS.length];
                page = 0;
                click();
                open();
            }));
        }
        List<AchievementDef> list = new ArrayList<>();
        for (AchievementDef d : a.all()) {
            if (d.category() != category) continue;
            boolean done = a.complete(s, d);
            if (filter == Filter.OPEN && done) continue;
            if (filter == Filter.DONE && a.tier(s, d) == 0) continue;
            list.add(d);
        }
        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.clamp(page, 0, pages - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            set(GRID[i], Button.display(entry(s, list.get(idx))));
        }
        backButton();
        set(53, Button.display(Ui.icon("gui/feature/achievements", Material.GOLDEN_HELMET, Messages.item("progression.achievement.menu.summary"),
                summary(s), false)));
        if (page > 0) set(48, Button.of(Ui.icon("gui/arrow_prev", Material.ARROW, Messages.item("progression.ui.prev_page"), List.of()), ctx -> {
            page--;
            click();
            refresh();
        }));
        set(49, Button.display(Ui.icon("gui/info", Material.BOOK, Messages.item("progression.ui.page", Text.ph("page", page + 1), Text.ph("pages", pages)), List.of())));
        if (page < pages - 1) set(50, Button.of(Ui.icon("gui/arrow_next", Material.ARROW, Messages.item("progression.ui.next_page"), List.of()), ctx -> {
            page++;
            click();
            refresh();
        }));
        set(47, Button.of(Ui.icon("gui/feature/character", Material.NAME_TAG, Messages.item("progression.achievement.menu.titles"),
                List.of(Messages.item("progression.achievement.menu.titles_lore", Text.ph("count", pg.titles().ownedCount(s))))), ctx -> {
            click();
            new TitleMenu(viewer, pg, () -> new AchievementMenu(viewer, pg, category, back).open()).open();
        }));
        List<Component> fl = new ArrayList<>();
        for (Filter f : Filter.values()) {
            fl.add(Messages.item(f == filter ? "progression.codex.filter.selected" : "progression.codex.filter.option",
                    Text.ph("name", Messages.get("progression.achievement.menu.filter." + f.name().toLowerCase(java.util.Locale.ROOT))), Text.ph("percent", "")));
        }
        set(51, Button.of(Ui.icon("gui/sort", Material.HOPPER, Messages.item("progression.achievement.menu.filter_name"), fl), ctx -> {
            filter = Filter.values()[(filter.ordinal() + 1) % Filter.values().length];
            page = 0;
            click();
            refresh();
        }));
    }

    private List<Component> tabLore(PlayerSession s, AchievementCategory c) {
        int have = pg.achievements().unlockedTiers(s, c);
        int total = pg.achievements().totalTiers(c);
        return List.of(Messages.item("progression.achievement.menu.tab_progress", Text.ph("have", have), Text.ph("total", total)),
                Ui.bar(total == 0 ? 0 : (double) have / total, 10).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
    }

    private static Material categoryMaterial(AchievementCategory c) {
        return switch (c) {
            case COMBAT -> Material.IRON_SWORD;
            case EXPLORATION -> Material.COMPASS;
            case PROGRESSION -> Material.EXPERIENCE_BOTTLE;
            case PROFESSIONS -> Material.IRON_PICKAXE;
            case ECONOMY -> Material.GOLD_INGOT;
            case SOCIAL -> Material.CAKE;
            case RIFTS -> Material.END_PORTAL_FRAME;
            case COLLECTIONS -> Material.CHEST;
            case SECRET -> Material.ENDER_EYE;
        };
    }

    private List<Component> summary(PlayerSession s) {
        AchievementService a = pg.achievements();
        List<Component> lore = new ArrayList<>();
        int points = a.points(s);
        lore.add(Messages.item("progression.achievement.menu.points", Text.ph("points", Formats.integer(points))));
        lore.add(Messages.item("progression.achievement.menu.tiers", Text.ph("have", a.unlockedTiers(s, null)), Text.ph("total", a.totalTiers(null))));
        lore.add(Messages.item("progression.achievement.menu.tokens", Text.ph("tokens", a.tokens(s))));
        int[] th = pg.ctx().config().slotThresholds();
        if (th.length > 0) {
            lore.add(Component.empty());
            lore.add(Messages.item("progression.achievement.menu.slots"));
            for (int t : th) {
                lore.add(Messages.item(points >= t ? "progression.achievement.menu.slot_done" : "progression.achievement.menu.slot_todo",
                        Text.ph("points", Formats.integer(t))));
            }
        }
        List<AchievementLogic.Unlock> recent = a.recent(s);
        if (!recent.isEmpty()) {
            lore.add(Component.empty());
            lore.add(Messages.item("progression.achievement.menu.recent"));
            for (int i = 0; i < Math.min(6, recent.size()); i++) {
                AchievementLogic.Unlock u = recent.get(i);
                lore.add(Messages.item("progression.achievement.menu.recent_line", Text.ph("name", a.name(u.def())),
                        Text.ph("medal", Messages.get("progression.medal." + u.tierDef().medal().id()))));
            }
        }
        return lore;
    }

    private org.bukkit.inventory.ItemStack entry(PlayerSession s, AchievementDef d) {
        AchievementService a = pg.achievements();
        int tier = a.tier(s, d);
        boolean done = tier >= d.tiers().size();
        if (d.secret() && tier == 0) {
            return Ui.icon("gui/achievement/secret", Material.GRAY_DYE, Messages.item("progression.achievement.secret_name"),
                    List.of(Messages.item("progression.achievement.secret_lore")));
        }
        long value = a.value(s, d);
        AchievementDef.Tier next = done ? d.tiers().getLast() : d.tiers().get(tier);
        List<Component> lore = new ArrayList<>();
        lore.addAll(Ui.content(List.of(Text.plain(Text.mm(d.description(), Text.ph("goal", Formats.integer(next.goal()))))), "text"));
        lore.add(Component.empty());
        for (int i = 0; i < d.tiers().size(); i++) {
            AchievementDef.Tier t = d.tiers().get(i);
            String title = t.title() == null ? null : t.title();
            TitleDef td = title == null ? null : pg.titles().def(title);
            lore.add(Messages.item(i < tier ? "progression.achievement.tier_done" : "progression.achievement.tier_todo",
                    Text.ph("medal", Messages.get("progression.medal." + t.medal().id())),
                    Text.ph("goal", Formats.integer(t.goal())), Text.ph("points", t.points()),
                    Text.ph("tokens", t.tokens() > 0 ? Messages.get("progression.achievement.tier_tokens", Text.ph("tokens", t.tokens())) : Component.empty())));
            if (td != null) lore.add(Messages.item("progression.achievement.tier_title", Text.ph("title", pg.titles().name(td))));
        }
        lore.add(Component.empty());
        if (!done) {
            lore.add(Messages.item("progression.achievement.progress", Text.ph("bar", Ui.bar((double) Math.min(value, next.goal()) / next.goal(), 10)),
                    Text.ph("value", Formats.integer(Math.min(value, next.goal()))), Text.ph("goal", Formats.integer(next.goal()))));
        }
        long at = a.unlockedAt(s, d);
        if (at > 0) {
            lore.add(Messages.item("progression.achievement.unlocked_at",
                    Text.ph("date", DATE.format(Instant.ofEpochMilli(at).atZone(pg.ctx().config().zone())))));
        }
        Medal shown = tier > 0 ? d.tiers().get(tier - 1).medal() : null;
        Material mat = shown == null ? Material.PAPER : switch (shown) {
            case BRONZE -> Material.COPPER_INGOT;
            case SILVER -> Material.IRON_INGOT;
            case GOLD -> Material.GOLD_INGOT;
        };
        String model = tier == 0 ? "gui/achievement/locked" : "gui/achievement/" + shown.id();
        if (d.icon() != null && !d.icon().isEmpty() && Ui.hasModel(d.icon())) model = d.icon();
        String palette = shown == null ? "muted" : shown.palette();
        Component name = Text.item("<c:" + palette + ">" + Text.escape(Text.plain(a.name(d))) + "</c:" + palette + ">");
        // not earned yet: the theme icon in grey (shape stays readable, colour says "not yours yet", ART §17.3)
        return IconState.dimIf(Ui.icon(model, mat, name, lore, done), tier == 0);
    }
}
