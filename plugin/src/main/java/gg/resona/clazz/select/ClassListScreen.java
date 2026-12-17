package gg.resona.clazz.select;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Class list for a new character: up to four class cards per page ("butterfly" layout, two slot rows
 * each, crests at the inner ends), a hint line, the back button with its label, and a comparison table
 * (role, main stat, difficulty) in the lower panel. Limbo only (FULL frame).
 *
 * <pre>
 * rows 0-1   [card 0: name / epithet  (crest)] [(crest)  name / epithet: card 1]
 * rows 2-3   [card 2 ...                     ] [                    ... card 3]
 * row  4     hint
 * row  5     [back] label          [prev] page [next]
 * lower      table header, one row per class, footnote
 * </pre>
 * Card click areas: columns 0-3 (left cards) and 5-8 (right cards); column 4 is the gap.
 */
final class ClassListScreen extends Screen {

    static final int PER_PAGE = 4;
    private static final int CARD_LEFT_X = -58;
    private static final int CARD_RIGHT_X = 90;
    private static final int CREST_LEFT_X = 52;
    private static final int CREST_RIGHT_X = 93;
    /** Text edge on the cards: left cards right-aligned to 47, right cards left-aligned from 129. */
    private static final int LEFT_TEXT_RIGHT = 47;
    private static final int RIGHT_TEXT_LEFT = 129;
    private static final int CARD_TEXT_WIDTH = 100;
    private static final int[] NAME_TOP = {21, 57};
    private static final int[] EPITHET_TOP = {40, 76};
    private static final int HINT_ROW = 4;
    private static final int NAV_ROW = 5;
    /** Table columns (lower panel). */
    private static final int COL_NAME = -40;
    private static final int COL_ROLE = 30;
    private static final int COL_STAT = 140;
    private static final int COL_DIFF_RIGHT = 226;
    private static final int TABLE_HEAD = 142;
    private static final int TABLE_FIRST = 154;
    private static final int FOOTNOTE = 202;

    private final CharacterScreens flow;
    private final int slot;
    private int page;

    ClassListScreen(Player viewer, CharacterScreens flow, int slot, int page) {
        super(viewer, Frame.FULL);
        this.flow = flow;
        this.slot = slot;
        this.page = page;
    }

    private List<ClassDef> classes() {
        return flow.ctl().classes().playable();
    }

    private int pages() {
        return Math.max(1, (classes().size() + PER_PAGE - 1) / PER_PAGE);
    }

    private List<ClassDef> shown() {
        List<ClassDef> all = classes();
        page = Math.clamp(page, 0, pages() - 1);
        int from = page * PER_PAGE;
        return all.subList(Math.min(from, all.size()), Math.min(from + PER_PAGE, all.size()));
    }

    @Override
    protected void compose(Canvas c) {
        header(c, Messages.get("clazz.create.list.title"), Messages.get("clazz.create.list.slot", Text.ph("n", slot + 1)));
        List<ClassDef> shown = shown();
        for (int k = 0; k < shown.size(); k++) {
            ClassDef def = shown.get(k);
            int pair = k / 2;
            boolean left = k % 2 == 0;
            int row = pair * 2;
            Art.CrestAt at = pair == 0 ? Art.CrestAt.CARD_TOP : Art.CrestAt.CARD_BOTTOM;
            c.glyph(Art.card(left, row), left ? CARD_LEFT_X : CARD_RIGHT_X);
            c.glyph(Art.crest(def.id(), at), left ? CREST_LEFT_X : CREST_RIGHT_X);
            Component epithet = Messages.get("clazz.create.list.epithet", Text.ph("epithet", Text.mm(def.epithet())));
            int x = left ? LEFT_TEXT_RIGHT : RIGHT_TEXT_LEFT;
            Canvas.Align a = left ? Canvas.Align.RIGHT : Canvas.Align.LEFT;
            c.text(fonts.heading(), NAME_TOP[pair], x, CharacterScreens.name(def), a, CARD_TEXT_WIDTH);
            c.text(fonts.body(), EPITHET_TOP[pair], x, epithet, a, CARD_TEXT_WIDTH);
        }
        c.text(fonts.body(), Grid.rowTop(HINT_ROW), Grid.CENTER, Messages.get("clazz.create.list.hint_line"), Canvas.Align.CENTER,
                Grid.TEXT_WIDTH);

        c.glyph(Art.navbar(NAV_ROW), Art.OPTION_X);
        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(0));
        int backRoom = (pages() > 1 ? Grid.slotX(6) : Grid.slotX(9)) - Grid.slotX(1) - 8;
        c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(1) + 4, Messages.get("clazz.screen.back_to_select"), Canvas.Align.LEFT, backRoom);
        if (pages() > 1) {
            c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(6));
            c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(8));
            c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(7) + 9, Messages.get("clazz.create.list.page",
                    Text.ph("page", page + 1), Text.ph("pages", pages())), Canvas.Align.CENTER, 18);
        }

        // lower panel: comparison table
        c.glyph(Art.TABLE_L, Art.TABLE_X);
        c.glyph(Art.TABLE_R, Art.TABLE_R_X);
        c.text(fonts.body(), TABLE_HEAD, COL_NAME, Messages.get("clazz.create.list.col_class"), Canvas.Align.LEFT, 60);
        c.text(fonts.body(), TABLE_HEAD, COL_ROLE, Messages.get("clazz.create.list.col_role"), Canvas.Align.LEFT, 100);
        c.text(fonts.body(), TABLE_HEAD, COL_STAT, Messages.get("clazz.create.list.col_stat"), Canvas.Align.LEFT, 60);
        c.text(fonts.body(), TABLE_HEAD, COL_DIFF_RIGHT, Messages.get("clazz.create.list.col_difficulty"), Canvas.Align.RIGHT, 50);
        int top = TABLE_FIRST;
        for (ClassDef def : shown) {
            c.text(fonts.body(), top, COL_NAME, CharacterScreens.name(def), Canvas.Align.LEFT, 66);
            c.text(fonts.body(), top, COL_ROLE, Messages.get("clazz.create.list.row_role", Text.ph("role", Text.mm(def.role()))),
                    Canvas.Align.LEFT, COL_STAT - COL_ROLE - 6);
            c.text(fonts.body(), top, COL_STAT, Messages.get("clazz.create.list.row_stat",
                    Text.ph("stat", Messages.get("stat." + def.mainStat().id()))), Canvas.Align.LEFT, 50);
            c.text(fonts.body(), top, COL_DIFF_RIGHT, Messages.get("clazz.create.list.row_difficulty",
                    Text.ph("difficulty", CharacterScreens.stars(def.difficulty()))), Canvas.Align.RIGHT, 40);
            top += Grid.BODY_PITCH;
        }
        c.text(fonts.body(), FOOTNOTE, Grid.CENTER, Messages.get("clazz.create.list.footnote"), Canvas.Align.CENTER, Grid.TEXT_WIDTH);
    }

    @Override
    protected void render() {
        List<ClassDef> shown = shown();
        int base = page * PER_PAGE;
        for (int k = 0; k < shown.size(); k++) {
            ClassDef def = shown.get(k);
            int index = base + k;
            int r0 = (k / 2) * 2;
            boolean left = k % 2 == 0;
            var open = action(Art.blank(CharacterScreens.name(def), tooltip(def)), ctx -> {
                sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.3f);
                flow.detail(viewer, slot, index, null);
            });
            for (int r = r0; r <= r0 + 1; r++) {
                for (int col = left ? 0 : 5; col <= (left ? 3 : 8); col++) set(Grid.slot(r, col), open);
            }
        }
        set(Grid.slot(NAV_ROW, 0), action(Art.icon("gui/back", Messages.get("clazz.screen.back_to_select"), List.of()),
                ctx -> flow.backToSelect(viewer)));
        var backLabel = action(Art.blank(Messages.get("clazz.screen.back_to_select"), List.of()), ctx -> flow.backToSelect(viewer));
        set(Grid.slot(NAV_ROW, 1), backLabel);
        set(Grid.slot(NAV_ROW, 2), backLabel);
        set(Grid.slot(NAV_ROW, 3), backLabel);
        if (pages() > 1) {
            if (page > 0) set(Grid.slot(NAV_ROW, 6), toggle(Art.icon("gui/arrow_prev", Messages.get("ui.screen.prev"), List.of()), ctx -> {
                page--;
                sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.0f);
                reopen();
            }));
            if (page + 1 < pages()) set(Grid.slot(NAV_ROW, 8), toggle(Art.icon("gui/arrow_next", Messages.get("ui.screen.next"), List.of()), ctx -> {
                page++;
                sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.0f);
                reopen();
            }));
        }
    }

    private List<Component> tooltip(ClassDef def) {
        List<Component> tip = new ArrayList<>();
        tip.add(Messages.get("clazz.create.list.epithet", Text.ph("epithet", Text.mm(def.epithet()))));
        tip.add(Messages.get("clazz.create.list.tip_role", Text.ph("role", Text.mm(def.role()))));
        tip.add(Messages.get("clazz.create.list.tip_difficulty", Text.ph("difficulty", CharacterScreens.stars(def.difficulty()))));
        tip.add(Messages.get("clazz.create.list.tip_stat", Text.ph("stat", Messages.get("stat." + def.mainStat().id()))));
        List<Component> weapons = new ArrayList<>();
        for (WeaponFamily w : def.weapons().values()) weapons.add(Messages.get(w.type().langKey()));
        tip.add(Messages.get("clazz.create.list.weapon", Text.ph("weapons",
                Component.join(JoinConfiguration.separator(Messages.get("clazz.create.list.weapon_sep")), weapons))));
        tip.add(Component.empty());
        tip.add(Messages.get("clazz.create.list.hint"));
        return tip;
    }

    @Override
    protected void onEscape() {
        flow.backToSelect(viewer);
    }

    @Override
    protected void onInterrupted(InventoryCloseEvent.Reason reason) {
        flow.interrupted(viewer);
    }
}
