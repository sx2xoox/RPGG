package gg.resona.clazz.select;

import gg.resona.clazz.model.ClassDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.CharacterSummary;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Character selection (limbo, FULL frame), drawn like the class list: four slot cards per page in the
 * butterfly layout (crest at the inner end: the class crest, a plus for an empty slot, a padlock for a slot
 * that is not unlocked), a hint line, the footer (leave · play · delete) and the selected character's
 * details as a table in the lower panel.
 *
 * <pre>
 * rows 0-1   [slot I : class / Lv · time  (crest)] [(crest)  slot II ]
 * rows 2-3   [slot III                           ] [          slot IV ]
 * row  4     [prev]            hint            [next]     (arrows only with more than four slots)
 * row  5     [leave]      [===== play =====]      [delete]
 * lower      table: name + epithet / level · paragon / playtime · last played / role / stats · armor
 * </pre>
 * Clicking a character selects it; clicking the selected one starts the game. Escape keeps the screen
 * (there is nowhere to go back to): it re-opens.
 */
final class CharacterSelectScreen extends Screen {

    static final int PER_PAGE = 4;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd").withZone(ZoneId.systemDefault());

    private static final int CARD_LEFT_X = -58;
    private static final int CARD_RIGHT_X = 90;
    private static final int CREST_LEFT_X = 52;
    private static final int CREST_RIGHT_X = 93;
    private static final int LEFT_TEXT_RIGHT = 47;
    private static final int RIGHT_TEXT_LEFT = 129;
    private static final int CARD_TEXT_WIDTH = 100;
    private static final int[] NAME_TOP = {21, 57};
    private static final int[] INFO_TOP = {40, 76};
    private static final int HINT_ROW = 4;
    private static final int NAV_ROW = 5;
    private static final int LEAVE_COL = 0;
    private static final int PLAY_COL = 2;            // 5 cells: columns 2..6
    private static final int DELETE_COL = 8;
    /** Lower table: label / value columns. */
    private static final int L1 = -44;
    private static final int V1 = 14;
    private static final int L2 = 96;
    private static final int V2 = 160;
    private static final int TABLE_HEAD = 142;
    private static final int[] TABLE_ROWS = {154, 166, 178, 190};
    private static final int FOOTNOTE = 202;

    private final SelectController ctl;
    private final SelectController.Flow flow;
    private int page;

    CharacterSelectScreen(Player viewer, SelectController ctl, SelectController.Flow flow) {
        super(viewer, Frame.FULL);
        this.ctl = ctl;
        this.flow = flow;
        this.page = flow.selected >= 0 ? flow.selected / PER_PAGE : 0;
    }

    // ------------------------------------------------------------------ data

    /** Slots shown (unlocked first, then locked up to the configured maximum). */
    private int shownSlots() {
        return Math.max(1, ctl.plugin().profiles().maxSlots());
    }

    private int unlocked() {
        PlayerSession s = ctl.plugin().sessions().get(viewer);
        return s == null ? 0 : Math.min(shownSlots(), s.account().unlockedSlots());
    }

    /** Pages: only as many as needed to reach the last unlocked slot (locked slots fill the last page). */
    private int pages() {
        return Math.max(1, (Math.max(1, unlocked()) + PER_PAGE - 1) / PER_PAGE);
    }

    private Optional<CharacterSummary> at(int slot) {
        return flow.characters.stream().filter(c -> c.slot() == slot).findFirst();
    }

    private Optional<CharacterSummary> selected() {
        return flow.selected < 0 ? Optional.empty() : at(flow.selected);
    }

    private Optional<ClassDef> classOf(CharacterSummary c) {
        return ctl.classes().find(c.classId());
    }

    private Component className(CharacterSummary c) {
        return classOf(c).map(CharacterScreens::name).orElse(Component.text(c.classId()));
    }

    private String crestId(CharacterSummary c) {
        return classOf(c).map(ClassDef::id).orElse("empty");
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void compose(Canvas c) {
        page = Math.clamp(page, 0, pages() - 1);
        int unlocked = unlocked();
        header(c, Messages.get("clazz.select.title"), Messages.get("clazz.select.screen.count",
                Text.ph("n", flow.characters.size()), Text.ph("max", unlocked)));
        for (int k = 0; k < PER_PAGE; k++) {
            int slot = page * PER_PAGE + k;
            if (slot >= shownSlots()) break;
            card(c, k, slot, unlocked);
        }
        if (pages() > 1) {
            c.glyph(Art.seat(HINT_ROW, false), Grid.slotX(0));
            c.glyph(Art.seat(HINT_ROW, false), Grid.slotX(8));
        }
        int hintRoom = pages() > 1 ? Grid.slotX(8) - Grid.slotX(1) - 4 : Grid.TEXT_WIDTH;
        c.text(fonts.body(), Grid.rowTop(HINT_ROW), Grid.CENTER, Messages.get(pages() > 1 ? "clazz.select.screen.hint_paged"
                : "clazz.select.screen.hint", Text.ph("page", page + 1), Text.ph("pages", pages())), Canvas.Align.CENTER, hintRoom);

        Optional<CharacterSummary> sel = selected();
        c.glyph(Art.navbar(NAV_ROW), Art.OPTION_X);
        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(LEAVE_COL));
        c.glyph(Art.button(5, sel.isPresent() ? Art.Style.PRIMARY : Art.Style.DISABLED, NAV_ROW), Grid.slotX(PLAY_COL));
        c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(PLAY_COL) + 45,
                Messages.get(sel.isPresent() ? "clazz.select.screen.play" : "clazz.select.screen.play_none"), Canvas.Align.CENTER, 76);
        if (sel.isPresent()) c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(DELETE_COL));

        if (sel.isPresent()) details(c, sel.get());
        else welcome(c);
    }

    private void card(Canvas c, int k, int slot, int unlocked) {
        int pair = k / 2;
        boolean left = k % 2 == 0;
        int row = pair * 2;
        Optional<CharacterSummary> ch = slot < unlocked ? at(slot) : Optional.empty();
        boolean isSelected = ch.isPresent() && flow.selected == slot;
        c.glyph(Art.row(left ? (isSelected ? "screen.card.l.selected" : "screen.card.l")
                : (isSelected ? "screen.card.r.selected" : "screen.card.r"), row), left ? CARD_LEFT_X : CARD_RIGHT_X);
        String crest = slot >= unlocked ? "locked" : ch.map(this::crestId).orElse("empty");
        c.glyph(Art.crest(crest, pair == 0 ? Art.CrestAt.CARD_TOP : Art.CrestAt.CARD_BOTTOM), left ? CREST_LEFT_X : CREST_RIGHT_X);
        Component name;
        Component info;
        if (slot >= unlocked) {
            name = Messages.get("clazz.select.screen.locked_name");
            info = Messages.get("clazz.select.screen.locked_info");
        } else if (ch.isEmpty()) {
            name = Messages.get("clazz.select.screen.empty_name");
            info = Messages.get("clazz.select.screen.empty_info", Text.ph("n", Formats.roman(slot + 1)));
        } else {
            CharacterSummary s = ch.get();
            name = className(s);
            info = Messages.get("clazz.select.screen.info", Text.ph("level", s.level()),
                    Text.ph("time", Formats.duration(s.playtimeSeconds())));
        }
        int x = left ? LEFT_TEXT_RIGHT : RIGHT_TEXT_LEFT;
        Canvas.Align a = left ? Canvas.Align.RIGHT : Canvas.Align.LEFT;
        c.text(fonts.heading(), NAME_TOP[pair], x, name, a, CARD_TEXT_WIDTH);
        c.text(fonts.body(), INFO_TOP[pair], x, info, a, CARD_TEXT_WIDTH);
    }

    /** Lower panel: the selected character as a table. */
    private void details(Canvas c, CharacterSummary s) {
        Optional<ClassDef> def = classOf(s);
        c.glyph(Art.TABLE_L, Art.TABLE_X);
        c.glyph(Art.TABLE_R, Art.TABLE_R_X);
        Component head = def.map(d -> Messages.get("clazz.select.screen.detail_head", Text.ph("class", CharacterScreens.name(d)),
                        Text.ph("level", s.level()), Text.ph("epithet", Text.mm(d.epithet()))))
                .orElse(Messages.get("clazz.select.screen.detail_head_plain", Text.ph("class", className(s)), Text.ph("level", s.level())));
        c.text(fonts.body(), TABLE_HEAD, Grid.CENTER, head, Canvas.Align.CENTER, Grid.TEXT_WIDTH - 12);
        pair(c, 0, "clazz.select.screen.label_level", Component.text(s.level()), "clazz.select.screen.label_paragon", Component.text(s.paragon()));
        Component last = s.lastPlayed() > 0 ? Component.text(DATE.format(Instant.ofEpochMilli(s.lastPlayed())))
                : Messages.get("clazz.select.screen.never");
        pair(c, 1, "clazz.select.screen.label_playtime", Component.text(Formats.duration(s.playtimeSeconds())), "clazz.select.screen.label_last_played", last);
        if (def.isPresent()) {
            ClassDef d = def.get();
            fact(c, TABLE_ROWS[2], L1, V1, "clazz.select.screen.label_role", Text.mm(d.role()), Grid.TEXT_RIGHT - V1 - 4);
            pair(c, 3, "clazz.select.screen.label_stat", Messages.get("stat." + d.mainStat().id()), "clazz.select.screen.label_armor", Messages.get(d.armor().langKey()));
        }
        c.text(fonts.body(), FOOTNOTE, Grid.CENTER, Messages.get(hasEmptySlot() ? "clazz.select.screen.foot_create"
                : "clazz.select.screen.foot_play"), Canvas.Align.CENTER, Grid.TEXT_WIDTH);
    }

    private boolean hasEmptySlot() {
        int unlocked = unlocked();
        for (int s = 0; s < unlocked; s++) if (at(s).isEmpty()) return true;
        return false;
    }

    private void pair(Canvas c, int row, String label1Key, Component value1, String label2Key, Component value2) {
        int top = TABLE_ROWS[row];
        fact(c, top, L1, V1, label1Key, value1, L2 - V1 - 6);
        fact(c, top, L2, V2, label2Key, value2, Grid.TEXT_RIGHT - V2 - 4);
    }

    private void fact(Canvas c, int top, int labelX, int valueX, String label, Component value, int width) {
        c.text(fonts.body(), top, labelX, Messages.get(label), Canvas.Align.LEFT, valueX - labelX - 4);
        c.text(fonts.body(), top, valueX, Messages.get("clazz.select.screen.value", Text.ph("value", value)), Canvas.Align.LEFT, width);
    }

    /** Lower panel without a selection (new account or after a deletion). */
    private void welcome(Canvas c) {
        List<TextLayout.Line> lines = new ArrayList<>(wrap(Messages.get(flow.characters.isEmpty()
                ? "clazz.select.screen.welcome_first" : "clazz.select.screen.welcome_pick"), Grid.TEXT_WIDTH - 24));
        block(c, lines, lowerTop(lines.size()), Grid.LOWER_LAST, Grid.CENTER, Canvas.Align.CENTER);
    }

    // ------------------------------------------------------------------ buttons

    @Override
    protected void render() {
        int unlocked = unlocked();
        for (int k = 0; k < PER_PAGE; k++) {
            int slot = page * PER_PAGE + k;
            if (slot >= shownSlots()) break;
            int r0 = (k / 2) * 2;
            boolean left = k % 2 == 0;
            var b = slotButton(slot, unlocked);
            for (int r = r0; r <= r0 + 1; r++) {
                for (int col = left ? 0 : 5; col <= (left ? 3 : 8); col++) set(Grid.slot(r, col), b);
            }
        }
        if (pages() > 1) {
            if (page > 0) set(Grid.slot(HINT_ROW, 0), toggle(Art.icon("gui/arrow_prev", Messages.get("ui.screen.prev"), List.of()), ctx -> {
                page--;
                sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.0f);
                reopen();
            }));
            if (page + 1 < pages()) set(Grid.slot(HINT_ROW, 8), toggle(Art.icon("gui/arrow_next", Messages.get("ui.screen.next"), List.of()), ctx -> {
                page++;
                sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.0f);
                reopen();
            }));
        }
        set(Grid.slot(NAV_ROW, LEAVE_COL), action(Art.icon("gui/back", Messages.get("clazz.select.quit.name"),
                List.of(Messages.get("clazz.select.quit.lore"))), ctx -> viewer.kick(Messages.get("clazz.select.quit.kick"))));
        Optional<CharacterSummary> sel = selected();
        if (sel.isPresent()) {
            CharacterSummary ch = sel.get();
            Component name = className(ch);
            var play = action(Art.blank(Messages.get("clazz.select.play.name"),
                    List.of(Messages.get("clazz.select.play.lore", Text.ph("class", name), Text.ph("level", ch.level())))),
                    ctx -> ctl.play(viewer, ch.slot()));
            spanRow(play, NAV_ROW, PLAY_COL, PLAY_COL + 4);
            set(Grid.slot(NAV_ROW, DELETE_COL), action(Art.icon("gui/cancel", Messages.get("clazz.select.delete.name"),
                    List.of(Messages.get("clazz.select.delete.lore", Text.ph("class", name), Text.ph("level", ch.level())))),
                    ctx -> ctl.startDeletion(viewer, ch)));
        } else {
            var none = gg.resona.ui.menu.Button.display(Art.blank(Messages.get("clazz.select.none.name"),
                    List.of(Messages.get("clazz.select.none.lore"))));
            for (int col = PLAY_COL; col <= PLAY_COL + 4; col++) set(Grid.slot(NAV_ROW, col), none);
        }
    }

    private gg.resona.ui.menu.Button slotButton(int slot, int unlocked) {
        if (slot >= unlocked) {
            return gg.resona.ui.menu.Button.display(Art.blank(Messages.get("clazz.select.locked.name"),
                    List.of(Messages.get("clazz.select.locked.lore"))));
        }
        Optional<CharacterSummary> ch = at(slot);
        if (ch.isEmpty()) {
            return action(Art.blank(Messages.get("clazz.select.empty.name", Text.ph("n", slot + 1)),
                    List.of(Messages.get("clazz.select.empty.lore"))), ctx -> {
                sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.3f);
                ctl.startCreation(viewer, slot);
            });
        }
        CharacterSummary s = ch.get();
        boolean isSelected = flow.selected == slot;
        List<Component> tip = tooltip(s, isSelected);
        Component name = Messages.get("clazz.select.character.name", Text.ph("class", className(s)), Text.ph("level", s.level()));
        if (isSelected) return action(Art.blank(name, tip), ctx -> ctl.play(viewer, slot));
        return toggle(Art.blank(name, tip), ctx -> {
            flow.selected = slot;
            sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.5f);
            reopen();
        });
    }

    private List<Component> tooltip(CharacterSummary s, boolean isSelected) {
        List<Component> tip = new ArrayList<>();
        tip.add(Messages.get("clazz.select.character.level", Text.ph("level", s.level())));
        if (s.paragon() > 0) tip.add(Messages.get("clazz.select.character.paragon", Text.ph("paragon", s.paragon())));
        tip.add(Messages.get("clazz.select.character.playtime", Text.ph("time", Formats.duration(s.playtimeSeconds()))));
        if (s.lastPlayed() > 0) {
            tip.add(Messages.get("clazz.select.character.last_played", Text.ph("date", DATE.format(Instant.ofEpochMilli(s.lastPlayed())))));
        }
        classOf(s).ifPresent(d -> {
            tip.add(Component.empty());
            tip.add(Messages.get("clazz.select.character.epithet", Text.ph("epithet", Text.mm(d.epithet()))));
        });
        tip.add(Component.empty());
        tip.add(Messages.get(isSelected ? "clazz.select.character.hint_play" : "clazz.select.character.hint_select"));
        return tip;
    }

    @Override
    protected void onEscape() {
        ctl.selectClosed(viewer);
    }

    @Override
    protected void onInterrupted(InventoryCloseEvent.Reason reason) {
        ctl.selectClosed(viewer);
    }
}
