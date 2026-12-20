package gg.resona.quest.menu;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.CompletedQuest;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.Stage;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestText;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;

/**
 * A quest read in full: the story so far (wrapped lore), then where it stands (step, objectives, who gives and
 * takes it, time left). Pages of nine lines; back returns to the journal.
 */
public final class QuestDetailScreen extends Screen {

    private static final int PER_PAGE = Grid.linesBetween(Grid.BODY_FIRST, Grid.BODY_LAST_UPPER);
    private static final int NAV_ROW = 5;
    private static final int PREV_COL = 6;
    private static final int NEXT_COL = 8;
    private static final int X = Grid.TEXT_LEFT + 4;
    private static final int WIDTH = Grid.TEXT_RIGHT - X - 4;

    private final QuestEngine engine;
    private final QuestText text;
    private final QuestDef quest;
    private final Consumer<Player> back;
    private List<List<TextLayout.Line>> pages;
    private int page;

    public QuestDetailScreen(Player viewer, QuestEngine engine, QuestText text, QuestDef quest, Consumer<Player> back) {
        super(viewer, Frame.INVENTORY);
        this.engine = engine;
        this.text = text;
        this.quest = quest;
        this.back = back;
    }

    private List<Component> content() {
        List<Component> out = new ArrayList<>();
        PlayerSession s = engine.session(viewer);
        for (String p : quest.description()) {
            out.add(Text.mm(p));
        }
        if (quest.description().isEmpty() && !quest.summary().isBlank()) out.add(Text.mm(quest.summary()));
        if (s == null) return out;
        out.add(Component.empty());
        ActiveQuest a = engine.active(s, quest.id());
        if (a != null) {
            Stage st = Progression.stage(quest, a);
            Progression.Step step = Progression.visibleStep(quest, a, i -> engine.skipped(s, quest.stages().get(i)));
            out.add(Messages.get("quest.detail.step", Text.ph("step", step.current()), Text.ph("steps", step.total()),
                    Text.ph("text", st.journal().isBlank() ? text.plainTitle(quest) : Text.mm(st.journal()))));
            if (Progression.ready(quest, a)) {
                out.add(quest.turnIn() == null ? Messages.get("quest.detail.claim")
                        : Messages.get("quest.detail.turnin", Text.ph("npc", text.npcWhere(quest.turnIn()))));
            } else {
                out.addAll(text.objectives(quest, a));
            }
            if (a.deadline > 0) out.add(text.timeLeft(a.deadline - System.currentTimeMillis()));
        } else {
            CompletedQuest c = engine.peek(s).completed.get(quest.id());
            if (c != null) {
                String when = new SimpleDateFormat("yyyy.MM.dd").format(new Date(c.last));
                out.add(Messages.get("quest.detail.completed", Text.ph("count", c.count), Text.ph("date", when)));
            }
            List<QuestRules.Block> blocks = quest.type().bounty() ? List.of() : engine.blocks(s, quest);
            for (QuestRules.Block b : blocks) out.add(text.block(b, quest));
            if (quest.giver() != null && !quest.autoAccept()) out.add(Messages.get("quest.detail.giver", Text.ph("npc", text.npcWhere(quest.giver()))));
        }
        if (quest.turnIn() != null && a == null) out.add(Messages.get("quest.detail.turnin_npc", Text.ph("npc", text.npcWhere(quest.turnIn()))));
        return out;
    }

    private List<List<TextLayout.Line>> paginate() {
        List<TextLayout.Line> lines = new ArrayList<>();
        for (Component c : content()) {
            if (Text.plain(c).isEmpty()) {
                lines.add(TextLayout.Line.EMPTY);
                continue;
            }
            lines.addAll(wrap(c, WIDTH));
        }
        List<List<TextLayout.Line>> out = new ArrayList<>();
        int i = 0;
        while (i < lines.size()) {
            while (i < lines.size() && lines.get(i).isEmpty() && !out.isEmpty()) i++;
            int end = Math.min(lines.size(), i + PER_PAGE);
            if (i < end) out.add(List.copyOf(lines.subList(i, end)));
            i = end;
        }
        if (out.isEmpty()) out.add(List.of());
        return out;
    }

    @Override
    protected void compose(Canvas c) {
        if (pages == null) pages = paginate();
        page = Math.clamp(page, 0, pages.size() - 1);
        header(c, text.plainTitle(quest), text.kind(quest));
        c.lines(fonts.body(), Grid.BODY_FIRST, Grid.BODY_PITCH, X, pages.get(page), Canvas.Align.LEFT);
        c.glyph(Art.navbar(NAV_ROW), Art.OPTION_X);
        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(0));
        c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(1) + 4, Messages.get("ui.screen.back"), Canvas.Align.LEFT,
                Grid.slotX(PREV_COL) - Grid.slotX(1) - 8);
        if (pages.size() > 1) {
            if (page > 0) c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(PREV_COL));
            if (page + 1 < pages.size()) c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(NEXT_COL));
            c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(PREV_COL + 1) + 9,
                    Messages.get("ui.screen.page_short", Text.ph("page", page + 1), Text.ph("pages", pages.size())), Canvas.Align.CENTER, 18);
        }
    }

    @Override
    protected void render() {
        Component backName = Messages.get("ui.screen.back");
        set(Grid.slot(NAV_ROW, 0), action(Art.icon("gui/back", backName, List.of()), ctx -> back.accept(viewer)));
        spanRow(action(Art.blank(backName, List.of()), ctx -> back.accept(viewer)), NAV_ROW, 1, PREV_COL - 1);
        if (pages != null && pages.size() > 1) {
            if (page > 0) set(Grid.slot(NAV_ROW, PREV_COL), toggle(Art.icon("gui/arrow_prev", Messages.get("ui.screen.prev"), List.of()), ctx -> {
                page--;
                reopen();
            }));
            if (page + 1 < pages.size()) set(Grid.slot(NAV_ROW, NEXT_COL), toggle(Art.icon("gui/arrow_next", Messages.get("ui.screen.next"), List.of()), ctx -> {
                page++;
                reopen();
            }));
        }
    }

    @Override
    protected void onEscape() {
        back.accept(viewer);
    }
}
