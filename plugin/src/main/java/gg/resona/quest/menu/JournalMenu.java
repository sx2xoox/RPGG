package gg.resona.quest.menu;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.npc.hook.QuestState;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.CompletedQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.RewardItem;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestText;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.IconState;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * The quest journal ({@code menu.bg.journal}, ART §14.2): quest list 1–3·10–12·19–21·28–30·37–39, spine tabs
 * 4 main · 13 side · 22 bounty · 31 completed · 40 available, 15 selected quest (click: read in full), rewards
 * 32–35, 42 track, 44 abandon, NAV6 (45 back/close, 48/50 pages, 49 summary, 53 help).
 *
 * <p>List clicks: left = select, right = track / untrack, shift = read in full. The selected quest's icon hands in
 * a finished quest that has no turn-in NPC (otherwise it opens the full text).
 */
public final class JournalMenu extends Menu {

    static final int[] LIST = {1, 2, 3, 10, 11, 12, 19, 20, 21, 28, 29, 30, 37, 38, 39};
    static final int[] TABS = {4, 13, 22, 31, 40};
    static final int SELECTED = 15;
    static final int[] REWARDS = {32, 33, 34, 35};
    static final int TRACK = 42;
    static final int ABANDON = 44;
    static final int BACK = 45;
    static final int PREV = 48;
    static final int CENTER = 49;
    static final int NEXT = 50;
    static final int HELP = 53;
    static final int LORE_WIDTH = 170;
    private static final QuestType.Tab[] TAB_ORDER = {QuestType.Tab.MAIN, QuestType.Tab.SIDE, QuestType.Tab.BOUNTY,
            QuestType.Tab.COMPLETED, QuestType.Tab.AVAILABLE};

    private final QuestEngine engine;
    private final QuestText text;
    private final QuestScenes scenes;
    private final @Nullable Consumer<Player> back;
    private QuestType.Tab tab;
    private int page;
    private @Nullable String selected;
    private List<QuestDef> entries = List.of();

    public JournalMenu(Player viewer, QuestEngine engine, QuestText text, QuestScenes scenes, QuestType.Tab tab,
                       @Nullable String selected, @Nullable Consumer<Player> back) {
        super(viewer, 6);
        this.engine = engine;
        this.text = text;
        this.scenes = scenes;
        this.tab = tab;
        this.selected = selected;
        this.back = back;
    }

    @Override
    protected Component title() {
        Component t = Messages.get("quest.journal.title." + tab.id());
        return Glyphs.has("menu.bg.journal") ? Menu.title("menu.bg.journal", t) : t.colorIfAbsent(Palette.DARK);
    }

    // ------------------------------------------------------------------ entries

    private List<QuestDef> entries(PlayerSession s) {
        QuestData data = engine.peek(s);
        List<QuestDef> out = new ArrayList<>();
        switch (tab) {
            case MAIN, SIDE, BOUNTY -> {
                for (ActiveQuest a : data.active.values()) {
                    QuestDef d = engine.def(a.quest).orElse(null);
                    if (d != null && d.type().tab() == tab) out.add(d);
                }
                out.sort(QuestEngine::compare);
            }
            case COMPLETED -> {
                for (String id : data.completed.keySet()) engine.def(id).ifPresent(out::add);
                out.sort(Comparator.comparingLong((QuestDef d) -> -data.completed.get(d.id()).last).thenComparing(QuestDef::id));
            }
            case AVAILABLE -> {
                List<QuestDef> soon = new ArrayList<>();
                QuestRules.View v = engine.view(s);
                for (QuestDef d : engine.quests()) {
                    if (d.giver() == null || d.autoAccept() || data.active.containsKey(d.id())) continue;
                    QuestState st = engine.state(s, d);
                    if (st == QuestState.AVAILABLE) out.add(d);
                    else if (st == QuestState.LOCKED && QuestRules.nearlyAvailable(d, v, engine.config().upcomingLevels())) soon.add(d);
                }
                out.sort(QuestEngine::compare);
                soon.sort(QuestEngine::compare);
                out.addAll(soon);
            }
        }
        return out;
    }

    private int pages() {
        return Math.max(1, (entries.size() + LIST.length - 1) / LIST.length);
    }

    // ------------------------------------------------------------------ render

    @Override
    protected void render() {
        PlayerSession s = engine.session(viewer);
        if (s == null) return;
        entries = entries(s);
        page = Math.clamp(page, 0, pages() - 1);
        QuestDef sel = selected == null ? null : engine.def(selected).filter(entries::contains).orElse(null);
        if (sel == null && !entries.isEmpty()) sel = entries.get(Math.min(entries.size() - 1, page * LIST.length));
        selected = sel == null ? null : sel.id();

        for (int slot : LIST) clear(slot);
        int from = page * LIST.length;
        for (int k = 0; k < LIST.length && from + k < entries.size(); k++) {
            QuestDef d = entries.get(from + k);
            set(LIST[k], Button.of(listIcon(s, d, d.id().equals(selected)), ctx -> listClick(ctx, d)));
        }
        for (int i = 0; i < TABS.length; i++) set(TABS[i], tabButton(s, TAB_ORDER[i]));
        renderSelected(s, sel);
        renderNav(s);
    }

    private ItemStack listIcon(PlayerSession s, QuestDef d, boolean isSelected) {
        List<Component> lore = new ArrayList<>(summaryLore(s, d));
        lore.add(Component.empty());
        ActiveQuest a = engine.active(s, d.id());
        if (a != null) lore.add(Messages.get("quest.journal.hint.active"));
        else lore.add(Messages.get("quest.journal.hint.other"));
        boolean ready = a != null && Progression.ready(d, a);
        if (ready) return QuestUi.icon(QuestUi.READY, Material.WRITABLE_BOOK, text.name(d), lore, true);
        if (tab == QuestType.Tab.COMPLETED) return QuestUi.icon(QuestUi.COMPLETED, Material.KNOWLEDGE_BOOK, text.name(d), lore, isSelected);
        if (tab == QuestType.Tab.AVAILABLE && engine.state(s, d) != QuestState.AVAILABLE) {
            return QuestUi.icon(QuestUi.LOCKED, Material.GRAY_DYE, text.name(d), lore, false);
        }
        return QuestUi.questIcon(d, text.name(d), lore, isSelected);
    }

    /** Kind, level, summary, where it stands. */
    private List<Component> summaryLore(PlayerSession s, QuestDef d) {
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.get("quest.lore.kind", Text.ph("kind", text.kind(d)), Text.ph("level", d.level())));
        if (!d.summary().isBlank()) lore.addAll(QuestText.wrapLore(List.of(d.summary()), "quest.lore.text", LORE_WIDTH));
        ActiveQuest a = engine.active(s, d.id());
        if (a != null) {
            lore.add(Component.empty());
            if (Progression.ready(d, a)) {
                lore.add(d.turnIn() == null ? Messages.get("quest.lore.claim")
                        : Messages.get("quest.lore.turnin", Text.ph("npc", text.npc(d.turnIn()))));
            } else {
                for (Component c : text.objectives(d, a)) lore.add(Messages.get("quest.lore.objective", Text.ph("line", c)));
            }
            if (a.deadline > 0) lore.add(text.timeLeft(a.deadline - System.currentTimeMillis()));
            if (engine.tracked(s, d.id())) lore.add(Messages.get("quest.lore.tracked"));
        } else if (tab == QuestType.Tab.COMPLETED) {
            CompletedQuest c = engine.peek(s).completed.get(d.id());
            if (c != null) lore.add(Messages.get("quest.lore.completed", Text.ph("count", c.count)));
        } else if (tab == QuestType.Tab.AVAILABLE) {
            lore.add(Component.empty());
            if (d.giver() != null) lore.add(Messages.get("quest.lore.giver", Text.ph("npc", text.npcWhere(d.giver()))));
            if (engine.state(s, d) != QuestState.AVAILABLE) {
                for (QuestRules.Block b : engine.blocks(s, d)) lore.add(text.block(b, d));
            }
        }
        return lore;
    }

    private void listClick(ClickContext ctx, QuestDef d) {
        PlayerSession s = engine.session(viewer);
        if (s == null) return;
        if (ctx.shift()) {
            openDetail(d);
            return;
        }
        if (ctx.right() && engine.active(s, d.id()) != null) {
            boolean now = engine.toggleTrack(s, d.id());
            viewer.sendMessage(Messages.get(now ? "quest.msg.tracked" : "quest.msg.untracked", Text.ph("title", text.plainTitle(d))));
        }
        selected = d.id();
        refresh();
    }

    private void openDetail(QuestDef d) {
        QuestType.Tab t = tab;
        int pg = page;
        new QuestDetailScreen(viewer, engine, text, d, pl -> {
            JournalMenu m = new JournalMenu(pl, engine, text, scenes, t, d.id(), back);
            m.page = pg;
            m.open();
        }).show();
    }

    private static String tabModel(QuestType.Tab t) {
        return switch (t) {
            case MAIN -> QuestUi.TAB_MAIN;
            case SIDE -> QuestUi.TAB_SIDE;
            case BOUNTY -> QuestUi.TAB_BOUNTY;
            case COMPLETED -> QuestUi.TAB_COMPLETED;
            case AVAILABLE -> QuestUi.TAB_AVAILABLE;
        };
    }

    private Button tabButton(PlayerSession s, QuestType.Tab t) {
        String model = tabModel(t);
        Material carrier = switch (t) {
            case MAIN -> Material.WRITTEN_BOOK;
            case SIDE -> Material.BOOK;
            case BOUNTY -> Material.NAME_TAG;
            case COMPLETED -> Material.KNOWLEDGE_BOOK;
            case AVAILABLE -> Material.WRITABLE_BOOK;
        };
        int count = count(s, t);
        List<Component> lore = List.of(Messages.get("quest.journal.tab_count", Text.ph("count", count)));
        ItemStack icon = QuestUi.icon(model, carrier, Messages.get("quest.journal.tab." + t.id()), lore, t == tab);
        if (t == tab) return Button.display(icon);
        return Button.of(icon, ctx -> {
            tab = t;
            page = 0;
            selected = null;
            open();
        });
    }

    private int count(PlayerSession s, QuestType.Tab t) {
        QuestData data = engine.peek(s);
        return switch (t) {
            case MAIN, SIDE, BOUNTY -> (int) data.active.keySet().stream().map(id -> engine.def(id).orElse(null))
                    .filter(d -> d != null && d.type().tab() == t).count();
            case COMPLETED -> (int) data.completed.keySet().stream().filter(engine::known).count();
            case AVAILABLE -> (int) engine.quests().stream().filter(d -> d.giver() != null && !d.autoAccept()
                    && !data.active.containsKey(d.id()) && engine.state(s, d) == QuestState.AVAILABLE).count();
        };
    }

    // ------------------------------------------------------------------ selected quest

    private void renderSelected(PlayerSession s, @Nullable QuestDef d) {
        clear(SELECTED);
        for (int r : REWARDS) clear(r);
        clear(TRACK);
        clear(ABANDON);
        if (d == null) {
            // Empty tab: the ornate frame says so (a lock in the list read as "a locked quest").
            if (entries.isEmpty()) {
                String hint = tab == QuestType.Tab.AVAILABLE ? "quest.journal.empty_hint.available" : "quest.journal.empty_hint.default";
                set(SELECTED, Button.display(IconState.dim(QuestUi.icon(tabModel(tab), Material.GRAY_DYE,
                        Messages.get("quest.journal.empty." + tab.id()), List.of(Messages.get(hint))))));
            }
            return;
        }
        List<Component> lore = new ArrayList<>(summaryLore(s, d));
        if (!d.description().isEmpty()) {
            lore.add(Component.empty());
            lore.addAll(QuestText.wrapLore(d.description(), "quest.lore.story", LORE_WIDTH));
        }
        ActiveQuest a = engine.active(s, d.id());
        // quests without a turn-in NPC are handed in here (the tracker and toasts point the player to the journal)
        boolean claim = a != null && d.turnIn() == null && Progression.ready(d, a);
        lore.add(Component.empty());
        lore.add(Messages.get(claim ? "quest.journal.hint.claim" : "quest.journal.hint.read"));
        set(SELECTED, Button.of(QuestUi.questIcon(d, text.name(d), lore, claim), ctx -> {
            if (claim) claim(d);
            else openDetail(d);
        }));
        renderRewards(s, d);
        if (a == null) return;
        boolean tracked = engine.tracked(s, d.id());
        Component trackName = Messages.get(tracked ? "quest.journal.untrack" : "quest.journal.track");
        List<Component> trackLore = QuestUi.lines("quest.journal.track_lore", Text.ph("max", engine.config().maxTracked()));
        set(TRACK, Button.of(QuestUi.icon(tracked ? "gui/toggle_on" : "gui/toggle_off", tracked ? Material.LIME_DYE : Material.GRAY_DYE,
                trackName, trackLore), ctx -> {
            PlayerSession ps = engine.session(viewer);
            if (ps == null) return;
            engine.toggleTrack(ps, d.id());
            refresh();
        }));
        if (d.abandonable()) {
            Component name = Messages.get("quest.journal.abandon");
            set(ABANDON, Button.of(QuestUi.icon("gui/cancel", Material.BARRIER, name, QuestUi.lines("quest.journal.abandon_lore")),
                    ctx -> confirmAbandon(d)));
        }
    }

    private void renderRewards(PlayerSession s, QuestDef d) {
        ActiveQuest a = engine.active(s, d.id());
        List<Component> plain = text.rewards(s, d, a, false);
        int slot = 0;
        if (!plain.isEmpty()) {
            set(REWARDS[slot++], Button.display(QuestUi.icon(QuestUi.REWARDS, Material.GOLD_INGOT,
                    Messages.get("quest.journal.rewards"), plain)));
        }
        ItemService items = engine.deps().items();
        if (items == null) return;
        int level = engine.payoutLevel(d, a);
        List<ItemStack> shown = new ArrayList<>();
        List<Component> names = new ArrayList<>();
        for (RewardItem r : d.rewards().items()) {
            ItemStack it = engine.reward(s, d, r, level);
            if (it == null) continue;
            it.setAmount(Math.max(1, Math.min(r.amount(), it.getMaxStackSize())));
            shown.add(QuestUi.display(it, items, viewer, List.of(Messages.get("quest.journal.reward_fixed"))));
            names.add(text.item(r));
        }
        List<RewardItem> choice = engine.choices(s, d);
        for (RewardItem r : choice) {
            ItemStack it = engine.reward(s, d, r, level);
            if (it == null) continue;
            shown.add(QuestUi.display(it, items, viewer, List.of(Messages.get("quest.journal.reward_choice", Text.ph("count", choice.size())))));
            names.add(Messages.get("quest.journal.reward_choice_name", Text.ph("item", text.item(r))));
        }
        int room = REWARDS.length - slot;
        if (shown.size() <= room) {
            for (ItemStack it : shown) set(REWARDS[slot++], Button.display(it));
            return;
        }
        for (int i = 0; i < room - 1; i++) set(REWARDS[slot++], Button.display(shown.get(i)));
        List<Component> rest = names.subList(room - 1, names.size());
        set(REWARDS[slot], Button.display(QuestUi.icon(QuestUi.REWARDS, Material.CHEST,
                Messages.get("quest.journal.reward_more", Text.ph("count", rest.size())), rest)));
    }

    private void claim(QuestDef d) {
        PlayerSession s = engine.session(viewer);
        if (s == null) return;
        if (!engine.ready(s, d.id())) {
            refresh();
            return;
        }
        if (!d.rewards().choice().isEmpty()) {
            scenes.chooseReward(viewer, d, null);
            return;
        }
        scenes.claim(viewer, d, null);
        refresh();
    }

    private void confirmAbandon(QuestDef d) {
        QuestType.Tab t = tab;
        Runnable reopen = () -> new JournalMenu(viewer, engine, text, scenes, t, null, back).open();
        ConfirmScreen.builder(viewer).frame(Screen.Frame.INVENTORY)
                .title(Messages.get("quest.abandon.title"))
                .icon(QuestUi.questIcon(d, text.name(d), List.of(), false))
                .heading(text.name(d))
                .body(Messages.get(d.type().bounty() ? "quest.abandon.body_bounty" : "quest.abandon.body"))
                .confirm(Messages.get("quest.abandon.confirm"), Art.Style.DANGER, pl -> {
                    PlayerSession ps = engine.session(pl);
                    if (ps != null && !engine.abandon(ps, d.id(), false)) pl.sendMessage(Messages.get("quest.msg.cannot_abandon"));
                    reopen.run();
                })
                .cancel(Messages.get("quest.abandon.cancel"), pl -> reopen.run())
                .build().show();
    }

    // ------------------------------------------------------------------ nav

    private void renderNav(PlayerSession s) {
        Component backName = Messages.get(back != null ? "ui.screen.back" : "ui.screen.close");
        set(BACK, Button.of(QuestUi.icon(back != null ? "gui/back" : "gui/close", Material.ARROW, backName, List.of()), ctx -> {
            if (back != null) back.accept(viewer);
            else viewer.closeInventory();
        }));
        clear(PREV);
        clear(NEXT);
        if (page > 0) set(PREV, Button.of(QuestUi.icon("gui/arrow_prev", Material.ARROW, Messages.get("ui.screen.prev"), List.of()), ctx -> {
            page--;
            refresh();
        }));
        if (page + 1 < pages()) set(NEXT, Button.of(QuestUi.icon("gui/arrow_next", Material.ARROW, Messages.get("ui.screen.next"), List.of()), ctx -> {
            page++;
            refresh();
        }));
        QuestData data = engine.peek(s);
        List<Component> lore = new ArrayList<>();
        lore.add(Messages.get("quest.journal.summary.active", Text.ph("count", data.active.size()), Text.ph("max", engine.config().maxActive())));
        lore.add(Messages.get("quest.journal.summary.completed", Text.ph("count", count(s, QuestType.Tab.COMPLETED))));
        lore.add(Messages.get("quest.journal.summary.tracked", Text.ph("count", data.tracked.size()), Text.ph("max", engine.config().maxTracked())));
        if (pages() > 1) lore.add(Messages.get("quest.journal.summary.page", Text.ph("page", page + 1), Text.ph("pages", pages())));
        set(CENTER, Button.display(QuestUi.icon("gui/feature/journal", Material.WRITTEN_BOOK, Messages.get("quest.journal.summary.name"), lore)));
        set(HELP, Button.display(QuestUi.icon("gui/info", Material.BOOK, Messages.get("quest.journal.help.name"),
                QuestUi.lines("quest.journal.help.lore"))));
    }
}
