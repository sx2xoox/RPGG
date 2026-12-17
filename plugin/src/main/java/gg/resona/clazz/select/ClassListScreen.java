package gg.resona.clazz.select;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Class list for a new character: up to four class cards per page ("butterfly" layout, two rows each,
 * emblems in the centre columns 3 and 5), a summary table in the lower panel. Limbo only (FULL frame).
 *
 * <pre>
 * rows 0-1   [card 0 ........ emblem][divider][emblem ........ card 1]
 * rows 2-3   [card 2 ........ emblem][divider][emblem ........ card 3]
 * row  5     [back]       [prev] [next]
 * lower      intro + one line per class (name, role, difficulty)
 * </pre>
 */
final class ClassListScreen extends Screen {

    static final int PER_PAGE = 4;
    private static final int LEFT_TEXT_RIGHT = Grid.slotX(3) - 5;      // 56
    private static final int RIGHT_TEXT_LEFT = Grid.slotX(6) + 5;      // 120
    private static final int CARD_LEFT_X = -58;
    private static final int CARD_RIGHT_X = Grid.slotX(5);
    private static final int CARD_TEXT_WIDTH = 110;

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
            int r0 = (k / 2) * 2;
            boolean left = k % 2 == 0;
            var tint = Text.color(def.color());
            if (left) {
                c.glyph(Art.card(true, r0), CARD_LEFT_X);
                c.glyph(Art.cardAccent(r0), CARD_LEFT_X + 4, tint);
            } else {
                c.glyph(Art.card(false, r0), CARD_RIGHT_X);
                c.glyph(Art.cardAccent(r0), CARD_RIGHT_X + 132, tint);
            }
            Component name = CharacterScreens.name(def);
            Component epithet = Messages.get("clazz.create.list.epithet", Text.ph("epithet", Text.mm(def.epithet())));
            int x = left ? LEFT_TEXT_RIGHT : RIGHT_TEXT_LEFT;
            Canvas.Align a = left ? Canvas.Align.RIGHT : Canvas.Align.LEFT;
            c.text(fonts.body(), Grid.rowTop(r0), x, name, a, CARD_TEXT_WIDTH);
            c.text(fonts.body(), Grid.rowTop(r0 + 1), x, epithet, a, CARD_TEXT_WIDTH);
        }
        c.glyph(Art.seat(5, false), Grid.slotX(0));
        if (pages() > 1) {
            c.glyph(Art.seat(5, false), Grid.slotX(3));
            c.glyph(Art.seat(5, false), Grid.slotX(5));
            c.text(fonts.body(), Grid.rowTop(5), Grid.CENTER, Messages.get("clazz.create.list.page",
                    Text.ph("page", page + 1), Text.ph("pages", pages())), Canvas.Align.CENTER, 16);
        }

        // lower panel: intro and a summary table
        int top = Grid.LOWER_FIRST;
        List<TextLayout.Line> intro = wrap(Messages.get("clazz.create.list.intro"), Grid.TEXT_WIDTH - 20);
        int introLines = Math.min(intro.size(), Grid.linesBetween(Grid.LOWER_FIRST, Grid.LOWER_LAST) - shown.size());
        for (var line : intro.subList(0, Math.max(0, introLines))) {
            c.text(fonts.body(), top, Grid.CENTER, line, Canvas.Align.CENTER);
            top += Grid.BODY_PITCH;
        }
        for (ClassDef def : shown) {
            if (top > Grid.LOWER_LAST) break;
            c.text(fonts.body(), top, -40, CharacterScreens.name(def), Canvas.Align.LEFT, 56);
            c.text(fonts.body(), top, 24, Messages.get("clazz.create.list.row_role", Text.ph("role", Text.mm(def.role()))),
                    Canvas.Align.LEFT, 120);
            c.text(fonts.body(), top, 216, Messages.get("clazz.create.list.row_difficulty",
                    Text.ph("difficulty", CharacterScreens.stars(def.difficulty()))), Canvas.Align.RIGHT, 72);
            top += Grid.BODY_PITCH;
        }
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
            List<Component> tip = tooltip(def);
            Component name = CharacterScreens.name(def);
            var open = action(Art.blank(name, tip), ctx -> flow.detail(viewer, slot, index, null));
            int emblemCol = left ? 3 : 5;
            for (int r = r0; r <= r0 + 1; r++) {
                for (int col = left ? 0 : 6; col <= (left ? 2 : 8); col++) set(Grid.slot(r, col), open);
            }
            set(Grid.slot(r0, emblemCol), action(Art.icon(def.buttonModel(), name, tip), ctx -> flow.detail(viewer, slot, index, null)));
            ItemStack weapon = flow.weaponIcon(def.defaultWeapon(), name, tip);
            set(Grid.slot(r0 + 1, emblemCol), action(weapon, ctx -> flow.detail(viewer, slot, index, null)));
        }
        set(Grid.slot(5, 0), action(Art.icon("gui/back", Messages.get("clazz.screen.back_to_select"), List.of()),
                ctx -> flow.backToSelect(viewer)));
        if (pages() > 1) {
            if (page > 0) set(Grid.slot(5, 3), toggle(Art.icon("gui/arrow_prev", Messages.get("ui.screen.prev"), List.of()), ctx -> {
                page--;
                reopen();
            }));
            if (page + 1 < pages()) set(Grid.slot(5, 5), toggle(Art.icon("gui/arrow_next", Messages.get("ui.screen.next"), List.of()), ctx -> {
                page++;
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
