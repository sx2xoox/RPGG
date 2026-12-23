package gg.resona.clazz.spec;

import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.Canvas;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Grid;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Side-by-side comparison of a class's two specializations (전직), then a confirmation. Inventory frame.
 *
 * <pre>
 *  name (heading 21)                  | name
 *  role (34)                          | role
 *  description (46, 58)               | description
 *  ◆ passive name (70)                | ◆ passive name
 * row 4 [s30][s45][s60][psv]  .       [s30][s45][s60][psv]
 * row 5 [back][== choose A ==]  .     [== choose B ==][info]
 * </pre>
 * Text stops at line 70 (glyphs end at y 80) so nothing touches the row-4 wells (y 89); the passive's
 * summary and the exact numbers live in the skill and passive icon tooltips. Column 4 is the gutter
 * between the two specs on both button rows. In change mode the current specialization's button is
 * disabled and the header shows the gold cost.
 */
final class SpecSelectScreen extends Screen {

    private static final int LEFT_X = Grid.TEXT_LEFT + 2;
    private static final int RIGHT_X = 92;
    private static final int COL_WIDTH = 136;
    private static final int ICON_ROW = 4;
    private static final int NAV_ROW = 5;
    private static final int[] LEFT_ICONS = {0, 1, 2, 3};
    private static final int[] RIGHT_ICONS = {5, 6, 7, 8};
    private static final int BACK_COL = 0;
    private static final int LEFT_BUTTON = 1;     // 3 cells: 1..3
    private static final int INFO_COL = 8;
    private static final int RIGHT_BUTTON = 5;    // 3 cells: 5..7

    private final SpecFlow flow;
    private final PlayerSession session;
    private final boolean change;
    /** Where the back button / Escape returns (trainer dialogue, talent menu); null = just close. */
    private final Runnable back;

    SpecSelectScreen(Player viewer, SpecFlow flow, PlayerSession session, boolean change, Runnable back) {
        super(viewer, Frame.INVENTORY);
        this.flow = flow;
        this.session = session;
        this.change = change;
        this.back = back;
    }

    private ClassDef def() {
        return flow.classes().classOf(session).orElse(null);
    }

    private List<SpecDef> specs(ClassDef c) {
        List<SpecDef> l = new ArrayList<>(c.specs().values());
        return l.subList(0, Math.min(2, l.size()));
    }

    @Override
    protected void compose(Canvas c) {
        ClassDef def = def();
        if (def == null) return;
        long cost = flow.classes().specChangeCost(session);
        Component right = cost > 0
                ? Messages.get("clazz.spec.screen.cost", Text.ph("cost", Formats.integer(cost)))
                : Messages.get("clazz.spec.screen.level", Text.ph("level", ClassDef.SPEC_LEVEL));
        header(c, Messages.get("clazz.spec.screen.title", Text.ph("class", Text.mm(def.name()))), right);
        List<SpecDef> specs = specs(def);
        String current = flow.classes().specialization(session);
        // Both columns use the same passive label: the short one when either full label would be clipped.
        boolean shortPassive = specs.stream().anyMatch(sp -> TextLayout.width(spans(passiveLabel(sp, false)), fonts.body()) > COL_WIDTH);
        for (int k = 0; k < specs.size(); k++) {
            SpecDef sp = specs.get(k);
            int x = k == 0 ? LEFT_X : RIGHT_X;
            Component name = Messages.get(sp.id().equals(current) ? "clazz.spec.screen.name_current" : "clazz.spec.screen.name",
                    Text.ph("spec", Text.mm(sp.name()).color(Text.color(def.color()))));
            // Measured with the heading face it is drawn in: a body-face line is 2 px short per Hangul and the
            // pen drift shifted every later well and button (6 px per column).
            c.text(fonts.heading(), Grid.CONTENT_HEADING_TOP, x, TextLayout.fit(spans(name), fonts.heading(), COL_WIDTH), Canvas.Align.LEFT);
            c.text(fonts.body(), Grid.bodyTop(1), x, fit(roleLine(sp), COL_WIDTH), Canvas.Align.LEFT);
            List<TextLayout.Line> desc = wrap(Messages.get("clazz.spec.screen.description",
                    Text.ph("text", Text.mm(sp.description().isEmpty() ? "" : sp.description().getFirst()))), COL_WIDTH);
            if (desc.size() > 2) {
                desc = new ArrayList<>(desc.subList(0, 2));
                desc.add(TextLayout.ellipsize(desc.removeLast(), fonts.body(), COL_WIDTH));
            }
            block(c, desc, Grid.bodyTop(2), Grid.bodyTop(3), x, Canvas.Align.LEFT);
            c.text(fonts.body(), Grid.bodyTop(4), x, fit(passiveLabel(sp, shortPassive), COL_WIDTH), Canvas.Align.LEFT);
            int[] cols = k == 0 ? LEFT_ICONS : RIGHT_ICONS;
            for (int col : cols) c.glyph(Art.well(ICON_ROW), Grid.slotX(col));
            int button = k == 0 ? LEFT_BUTTON : RIGHT_BUTTON;
            boolean disabled = change && sp.id().equals(current);
            c.glyph(Art.button(3, disabled ? Art.Style.DISABLED : Art.Style.PRIMARY, NAV_ROW), Grid.slotX(button));
            c.text(fonts.body(), Grid.rowTop(NAV_ROW), Grid.slotX(button) + 27,
                    fit(Messages.get(disabled ? "clazz.spec.screen.current" : "clazz.spec.screen.choose"), 50), Canvas.Align.CENTER);
        }
        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(BACK_COL));
        c.glyph(Art.seat(NAV_ROW, false), Grid.slotX(INFO_COL));
    }

    /**
     * "role · archetype", or the role alone when it already names the archetype ("광역 강타 · 광역" read as a stutter)
     * or when the pair would not fit the column (the archetype is the lesser half; "가속 · 감속 · 지속 피해 · …").
     */
    private Component roleLine(SpecDef sp) {
        Component archetype = Messages.get("clazz.spec.archetype." + sp.archetype().name().toLowerCase(java.util.Locale.ROOT));
        Component roleOnly = Messages.get("clazz.spec.screen.role_only", Text.ph("role", Text.mm(sp.role())));
        String label = Text.plain(archetype).strip();
        if (!label.isEmpty() && sp.role().contains(label)) return roleOnly;
        Component both = Messages.get("clazz.spec.screen.role", Text.ph("role", Text.mm(sp.role())), Text.ph("archetype", archetype));
        return TextLayout.width(spans(both), fonts.body()) > COL_WIDTH ? roleOnly : both;
    }

    private static Component passiveLabel(SpecDef sp, boolean shortForm) {
        return Messages.get(shortForm ? "clazz.spec.screen.passive_short" : "clazz.spec.screen.passive",
                Text.ph("passive", Text.mm(sp.passiveName() == null ? "" : sp.passiveName())));
    }

    @Override
    protected void render() {
        ClassDef def = def();
        if (def == null) return;
        List<SpecDef> specs = specs(def);
        String current = flow.classes().specialization(session);
        for (int k = 0; k < specs.size(); k++) {
            SpecDef sp = specs.get(k);
            int[] cols = k == 0 ? LEFT_ICONS : RIGHT_ICONS;
            for (int i = 0; i < sp.skills().size() && i < 3; i++) {
                SkillDef skill = flow.skills().skill(sp.skills().get(i)).orElse(null);
                if (skill != null) set(Grid.slot(ICON_ROW, cols[i]), gg.resona.ui.menu.Button.display(skillIcon(skill)));
            }
            set(Grid.slot(ICON_ROW, cols[3]), gg.resona.ui.menu.Button.display(passiveIcon(def, sp)));
            boolean disabled = change && sp.id().equals(current);
            List<Component> tip = new ArrayList<>();
            tip.add(Messages.get("clazz.spec.screen.choose_tip", Text.ph("spec", Text.mm(sp.name()))));
            // The panel clips the description to two lines and the passive name to one: the full text lives here.
            // Wrapped here: the client breaks a long lore line flush left, which left "-20%." alone on a line.
            for (String line : sp.description()) tip.addAll(gg.resona.core.text.LoreWrap.wrap(
                    Messages.get("clazz.spec.screen.passive_text", Text.ph("text", Text.mm(line))), gg.resona.core.text.LoreWrap.WIDTH, false));
            if (sp.passiveName() != null) {
                tip.add(Messages.get("clazz.spec.screen.passive", Text.ph("passive", Text.mm(sp.passiveName()))));
                for (String line : sp.passiveDescription()) tip.addAll(gg.resona.core.text.LoreWrap.wrap(
                        Messages.get("clazz.spec.screen.passive_text", Text.ph("text", Text.mm(line))), gg.resona.core.text.LoreWrap.WIDTH));
            }
            if (sp.basic() != null) {
                tip.add(Messages.get("clazz.spec.screen.basic", Text.ph("name", sp.basic().name())));
                tip.addAll(gg.resona.core.text.LoreWrap.wrap(Messages.get("clazz.spec.screen.passive_text",
                        Text.ph("text", sp.basic().description())), gg.resona.core.text.LoreWrap.WIDTH));
            }
            if (disabled) {
                tip.add(Messages.get("clazz.spec.screen.current_tip"));
                spanRow(disabled(Art.blank(Messages.get("clazz.spec.screen.current"), tip)),
                        NAV_ROW, k == 0 ? LEFT_BUTTON : RIGHT_BUTTON, (k == 0 ? LEFT_BUTTON : RIGHT_BUTTON) + 2);
                continue;
            }
            var pick = action(Art.blank(Messages.get("clazz.spec.screen.choose"), tip), ctx -> {
                sound(org.bukkit.Sound.UI_BUTTON_CLICK, 1.2f);
                confirm(def, sp);
            });
            int b = k == 0 ? LEFT_BUTTON : RIGHT_BUTTON;
            spanRow(pick, NAV_ROW, b, b + 2);
        }
        set(Grid.slot(NAV_ROW, BACK_COL), action(Art.icon(back != null ? "gui/back" : "gui/close",
                Messages.get(back != null ? "clazz.spec.screen.back" : "ui.screen.close"), List.of()), ctx -> {
            if (back != null) back.run();
        }));
        long cost = flow.classes().specChangeCost(session);
        List<Component> info = new ArrayList<>();
        List<Integer> levels = List.of();
        for (SpecDef sp : specs) {
            List<Integer> l = skillLevels(sp);
            if (l.size() > levels.size()) levels = l;
        }
        if (!levels.isEmpty()) {
            info.add(Messages.get("clazz.spec.screen.info_skills", Text.ph("count", levels.size()), Text.ph("levels", levelsText(levels))));
        }
        info.add(Messages.get("clazz.spec.screen.info_talents"));
        info.add(Messages.get("clazz.spec.screen.info_passive"));
        info.add(Messages.get("clazz.spec.screen.info_basic", Text.ph("levels", levelsText(SpecDef.SKILL_LEVELS))));
        info.add(Component.empty());
        info.add(cost > 0 ? Messages.get("clazz.spec.screen.info_cost", Text.ph("cost", Formats.integer(cost)))
                : Messages.get("clazz.spec.screen.info_free"));
        info.add(Messages.get("clazz.spec.screen.info_change"));
        set(Grid.slot(NAV_ROW, INFO_COL), gg.resona.ui.menu.Button.display(
                Art.icon("gui/info", Messages.get("clazz.spec.screen.info"), info)));
    }

    /** Unlock levels of the spec's skills that are loaded, in spec order. */
    private List<Integer> skillLevels(SpecDef sp) {
        List<Integer> out = new ArrayList<>();
        for (String id : sp.skills()) flow.skills().skill(id).ifPresent(sk -> out.add(sk.level()));
        return out;
    }

    /** "30 · 45 · 60". */
    static String levelsText(List<Integer> levels) {
        return String.join(" · ", levels.stream().map(String::valueOf).toList());
    }

    private ItemStack skillIcon(SkillDef skill) {
        Material mat = Material.matchMaterial(skill.material());
        ItemBuilder b = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat).model(PackModels.pick(skill.icon(), null))
                .name(Messages.item("clazz.spec.screen.skill", Text.ph("name", Text.mm(skill.name())), Text.ph("level", skill.level())));
        for (String line : skill.description())
            b.lore(gg.resona.core.text.LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), gg.resona.core.text.LoreWrap.WIDTH, false));
        b.blankLine();
        b.lore(gg.resona.core.text.LoreWrap.wrapAll(flow.skills().describe(session, skill, 0, false)));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private ItemStack passiveIcon(ClassDef def, SpecDef sp) {
        ItemBuilder b = ItemBuilder.of(Material.NETHER_STAR).model(PackModels.pick(sp.icon(), null))
                .name(Messages.item("clazz.spec.screen.passive_name", Text.ph("passive", Text.mm(sp.passiveName()))));
        for (String line : sp.passiveDescription())
            b.lore(gg.resona.core.text.LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), gg.resona.core.text.LoreWrap.WIDTH));
        b.blankLine();
        b.lore(gg.resona.core.text.LoreWrap.wrapAll(flow.describer().describe(sp.passive(), 1, 1, false)));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private void confirm(ClassDef def, SpecDef sp) {
        long cost = flow.classes().specChangeCost(session);
        String current = flow.classes().specialization(session);
        int skills = skillLevels(sp).size();
        Component name = Text.mm(sp.name()).color(Text.color(def.color()));
        ConfirmScreen.builder(viewer)
                .frame(Frame.INVENTORY)
                .title(Messages.get("clazz.spec.confirm.title"))
                .medallion(Art.crest(def.id(), Art.CrestAt.MEDAL), false, List.of(name))
                .heading(Messages.get("clazz.spec.confirm.heading", Text.ph("spec", name)))
                .body(current != null ? Messages.get("clazz.spec.confirm.body_change")
                        : skills > 0 ? Messages.get("clazz.spec.confirm.body_first", Text.ph("count", skills))
                        : Messages.get("clazz.spec.confirm.body_first_no_skills"))
                .note(cost > 0 ? Messages.get("clazz.spec.confirm.cost", Text.ph("cost", Formats.integer(cost)))
                        : Messages.get("clazz.spec.confirm.free"))
                .confirm(Messages.get("clazz.spec.confirm.accept"), Art.Style.PRIMARY, p -> flow.apply(p, session, sp.id()))
                .cancel(Messages.get("clazz.spec.confirm.cancel"), p -> flow.open(p, change, back))
                .build().show();
    }

    @Override
    protected void onEscape() {
        if (back != null) back.run();
    }
}
