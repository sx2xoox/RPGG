package gg.resona.clazz.select;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.model.WeaponType;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * One class in detail: banner with the crest in the left wing, epithet, a fact panel (role, difficulty,
 * stats, armor, specializations), the starting weapon pick, and the class lore in the lower panel.
 * Prev/next cycle through the classes in place.
 *
 * <pre>
 * banner | epithet                                   (body 22)
 *        | [facts: role        difficulty]           (34)
 *        | [       main stat   armor     ]           (46)
 *        | [       specs                 ]           (58)
 *        | ◆ starting weapon                         (70)
 * row 4  | [icon| weapon A    ]   [icon| weapon B    ]
 * row 5  [back] [prev] [===== choose =====] [next]
 * lower  description, chosen weapon summary
 * </pre>
 */
final class ClassDetailScreen extends Screen {

    private static final int TEXT_X = 4;
    private static final int LABEL_X = 8;
    private static final int VALUE_X = 62;
    private static final int LABEL2_X = 162;
    private static final int VALUE2_X = 196;
    private static final int VALUE2_WIDTH = 30;
    private static final int[] FACT_TOPS = {34, 46, 58};
    private static final int SECTION_TOP = 70;
    private static final int WEAPON_ROW = 4;
    private static final int[] WEAPON_COLS = {0, 5};
    private static final int NAV_ROW = 5;
    private static final int BACK_COL = 0;
    private static final int PREV_COL = 1;
    private static final int CHOOSE_COL = 2;          // 5 cells: columns 2..6
    private static final int NEXT_COL = 7;

    private final CharacterScreens flow;
    private final int slot;
    private int index;
    private WeaponType weapon;

    ClassDetailScreen(Player viewer, CharacterScreens flow, int slot, int index, WeaponType weapon) {
        super(viewer, Frame.FULL);
        this.flow = flow;
        this.slot = slot;
        this.index = index;
        this.weapon = weapon;
    }

    private List<ClassDef> classes() {
        return flow.ctl().classes().playable();
    }

    /** The class shown; normalises index and weapon. Null when no class is playable. */
    private ClassDef current() {
        List<ClassDef> all = classes();
        if (all.isEmpty()) return null;
        index = Math.floorMod(index, all.size());
        ClassDef def = all.get(index);
        if (weapon == null || !def.weapons().containsKey(weapon)) weapon = def.defaultWeapon().type();
        return def;
    }

    private List<WeaponFamily> weapons(ClassDef def) {
        List<WeaponFamily> list = new ArrayList<>(def.weapons().values());
        return list.subList(0, Math.min(WEAPON_COLS.length, list.size()));
    }

    @Override
    protected void compose(Canvas c) {
        ClassDef def = current();
        if (def == null) return;
        header(c, CharacterScreens.name(def), Messages.get("clazz.create.detail.counter",
                Text.ph("i", index + 1), Text.ph("n", classes().size())));
        c.glyph(Art.banner(def.color()), Art.BANNER_LEFT_X);
        c.glyph(Art.crest(def.id(), Art.CrestAt.BANNER), Art.BANNER_CREST_X);

        int width = Grid.TEXT_RIGHT - TEXT_X;
        c.text(fonts.body(), Grid.bodyTop(0), TEXT_X, Messages.get("clazz.create.detail.epithet",
                Text.ph("epithet", Text.mm(def.epithet()))), Canvas.Align.LEFT, width);

        c.glyph(Art.FACTS, Art.FACTS_X);
        fact(c, 0, LABEL_X, VALUE_X, "clazz.create.detail.label_role",
                Messages.get("clazz.create.detail.value_role", Text.ph("role", Text.mm(def.role()))), LABEL2_X - VALUE_X - 4);
        fact(c, 0, LABEL2_X, VALUE2_X, "clazz.create.detail.label_difficulty",
                Messages.get("clazz.create.detail.value_difficulty", Text.ph("difficulty", CharacterScreens.stars(def.difficulty()))), VALUE2_WIDTH);
        fact(c, 1, LABEL_X, VALUE_X, "clazz.create.detail.label_stats",
                Messages.get("clazz.create.detail.value_stats",
                        Text.ph("main", Messages.get("stat." + def.mainStat().id())),
                        Text.ph("secondary", Messages.get("stat." + def.secondaryStat().id()))), LABEL2_X - VALUE_X - 4);
        fact(c, 1, LABEL2_X, VALUE2_X, "clazz.create.detail.label_armor",
                Messages.get("clazz.create.detail.value_armor", Text.ph("armor", Messages.get(def.armor().langKey()))), VALUE2_WIDTH);
        if (!def.specs().isEmpty()) {
            List<Component> specs = new ArrayList<>();
            for (SpecDef sp : def.specs().values()) specs.add(Messages.get("clazz.create.detail.spec", Text.ph("spec", Text.mm(sp.name()))));
            fact(c, 2, LABEL_X, VALUE_X, "clazz.create.detail.label_spec",
                    Messages.get("clazz.create.detail.value_spec", Text.ph("level", ClassDef.SPEC_LEVEL),
                            Text.ph("list", Component.join(JoinConfiguration.separator(Messages.get("clazz.create.detail.spec_sep")), specs))),
                    Grid.TEXT_RIGHT - VALUE_X - 4);
        }
        c.text(fonts.body(), SECTION_TOP, TEXT_X, Messages.get("clazz.create.detail.weapon_label"), Canvas.Align.LEFT, width);

        List<WeaponFamily> ws = weapons(def);
        for (int k = 0; k < ws.size(); k++) {
            WeaponFamily w = ws.get(k);
            boolean on = w.type() == weapon;
            int col = WEAPON_COLS[k];
            c.glyph(Art.choice(on, WEAPON_ROW), Grid.slotX(col));
            c.text(fonts.body(), Grid.rowTop(WEAPON_ROW), Grid.slotX(col) + Art.CHOICE_LABEL_DX,
                    Messages.get(on ? "clazz.create.detail.weapon_on" : "clazz.create.detail.weapon_off",
                            Text.ph("weapon", Messages.get(w.type().langKey()))), Canvas.Align.LEFT, Art.CHOICE_LABEL_WIDTH);
        }

        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(BACK_COL));
        if (classes().size() > 1) {
            c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(PREV_COL));
            c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(NEXT_COL));
        }
        c.glyph(Art.button(5, Art.Style.PRIMARY, NAV_ROW), Grid.slotX(CHOOSE_COL));
        c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(CHOOSE_COL) + 45, Messages.get("clazz.create.detail.choose"),
                Canvas.Align.CENTER, 76);

        // lower panel: lore, then the chosen weapon's summary
        int lowerWidth = Grid.TEXT_WIDTH - 8;
        List<TextLayout.Line> tail = new ArrayList<>();
        WeaponFamily fam = def.weapon(weapon);
        if (fam != null) {
            tail.addAll(wrap(Messages.get("clazz.create.detail.weapon", Text.ph("weapon", Messages.get(weapon.langKey())),
                    Text.ph("summary", Text.mm(fam.summary()))), lowerWidth));
        }
        int capacity = Grid.linesBetween(Grid.LOWER_FIRST, Grid.LOWER_LAST);
        List<TextLayout.Line> lore = wrap(Messages.get("clazz.create.detail.lore", Text.ph("lore", CharacterScreens.joinLines(def.description()))),
                lowerWidth);
        int room = Math.max(1, capacity - tail.size() - (tail.isEmpty() ? 0 : 1));
        List<TextLayout.Line> lines = new ArrayList<>(lore.subList(0, Math.min(room, lore.size())));
        if (lore.size() > room) {
            lines.add(TextLayout.ellipsize(lines.removeLast(), fonts.body(), lowerWidth));
        }
        if (!lines.isEmpty() && !tail.isEmpty()) lines.add(TextLayout.Line.EMPTY);
        lines.addAll(tail);
        block(c, lines, Grid.LOWER_FIRST, Grid.LOWER_LAST, Grid.TEXT_LEFT + 4, Canvas.Align.LEFT);
    }

    /** One label/value pair on fact line {@code line}. */
    private void fact(Canvas c, int line, int labelX, int valueX, String labelKey, Component value, int valueWidth) {
        int top = FACT_TOPS[line];
        c.text(fonts.body(), top, labelX, Messages.get(labelKey), Canvas.Align.LEFT, valueX - labelX - 4);
        c.text(fonts.body(), top, valueX, value, Canvas.Align.LEFT, valueWidth);
    }

    @Override
    protected void render() {
        ClassDef def = current();
        if (def == null) return;
        Component name = CharacterScreens.name(def);
        List<WeaponFamily> ws = weapons(def);
        for (int k = 0; k < ws.size(); k++) {
            WeaponFamily w = ws.get(k);
            boolean on = w.type() == weapon;
            List<Component> tip = new ArrayList<>();
            tip.add(Messages.get("clazz.create.detail.weapon", Text.ph("weapon", Messages.get(w.type().langKey())),
                    Text.ph("summary", Text.mm(w.summary()))));
            tip.add(Component.empty());
            tip.add(Messages.get(on ? "clazz.create.detail.weapon_selected" : "clazz.create.detail.weapon_pick"));
            Component label = Messages.get(on ? "clazz.create.detail.weapon_on" : "clazz.create.detail.weapon_off",
                    Text.ph("weapon", Messages.get(w.type().langKey())));
            var pick = toggle(flow.weaponIcon(w, label, tip), ctx -> {
                if (weapon == w.type()) return;
                weapon = w.type();
                sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.4f);
                reopen();
            });
            int col = WEAPON_COLS[k];
            set(Grid.slot(WEAPON_ROW, col), pick);
            var rest = gg.resona.ui.menu.Button.of(Art.blank(label, tip), pick.onClick());   // same guarded handler
            for (int cc = col + 1; cc <= col + 3; cc++) set(Grid.slot(WEAPON_ROW, cc), rest);
        }

        set(Grid.slot(NAV_ROW, BACK_COL), action(Art.icon("gui/back", Messages.get("clazz.screen.back_to_list"), List.of()),
                ctx -> flow.list(viewer, slot, index / ClassListScreen.PER_PAGE)));
        List<ClassDef> all = classes();
        if (all.size() > 1) {
            ClassDef prev = all.get(Math.floorMod(index - 1, all.size()));
            ClassDef next = all.get(Math.floorMod(index + 1, all.size()));
            set(Grid.slot(NAV_ROW, PREV_COL), toggle(Art.icon("gui/arrow_prev",
                    Messages.get("clazz.create.detail.prev", Text.ph("class", CharacterScreens.name(prev))), List.of()), ctx -> step(-1)));
            set(Grid.slot(NAV_ROW, NEXT_COL), toggle(Art.icon("gui/arrow_next",
                    Messages.get("clazz.create.detail.next", Text.ph("class", CharacterScreens.name(next))), List.of()), ctx -> step(1)));
        }
        Component chooseTip = Messages.get("clazz.create.detail.choose_tip", Text.ph("class", name),
                Text.ph("weapon", Messages.get(weapon.langKey())));
        List<Component> chooseLines = new ArrayList<>(List.of(chooseTip));
        if (!def.specs().isEmpty()) {
            chooseLines.add(Component.empty());
            chooseLines.add(Messages.get("clazz.create.detail.specs", Text.ph("level", ClassDef.SPEC_LEVEL), Text.ph("list", Component.empty())));
            for (SpecDef sp : def.specs().values()) {
                chooseLines.add(Messages.get("clazz.create.detail.spec_tip", Text.ph("spec", Text.mm(sp.name())), Text.ph("role", Text.mm(sp.role()))));
            }
        }
        var choose = action(Art.blank(Messages.get("clazz.create.detail.choose"), chooseLines), ctx -> {
            sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.2f);
            flow.confirm(viewer, slot, index, weapon);
        });
        spanRow(choose, NAV_ROW, CHOOSE_COL, CHOOSE_COL + 4);
    }

    private void step(int delta) {
        index += delta;
        weapon = null;
        sound(org.bukkit.Sound.ITEM_BOOK_PAGE_TURN, 1.0f);
        reopen();
    }

    @Override
    protected void onEscape() {
        flow.list(viewer, slot, index / ClassListScreen.PER_PAGE);
    }

    @Override
    protected void onInterrupted(InventoryCloseEvent.Reason reason) {
        flow.interrupted(viewer);
    }
}
