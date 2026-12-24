package gg.resona.clazz.menu;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.talent.TalentDescriber;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.clazz.talent.TalentNode;
import gg.resona.clazz.talent.TalentService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Talent menu ({@code menu.bg.talents}): round sockets in columns 0,2,4,6,8 of rows 0–4, one row per tier.
 * Pages: class tree tiers 1–5, class tree tiers 6–10, specialization trees side by side (columns 0/2 and
 * 6/8, passives in row 3, choose/change in row 4 column 4), synergies. Right-click a node to buy a rank.
 * NAV6: 45 back, 48 / 50 page, 49 points (Shift+click resets), 53 rules.
 */
public final class TalentMenu extends Menu {

    /** Menu pages in order. */
    public enum Page {
        BASIC, ADVANCED, SPEC, SYNERGY;

        public String key() {
            return "clazz.talents.page." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final int BACK = 45, PREV = 48, SUMMARY = 49, NEXT = 50, HELP = 53;
    private static final int[] SPEC_LEFT_COLS = {0, 2};
    private static final int[] SPEC_RIGHT_COLS = {6, 8};
    private static final int PASSIVE_ROW = 3;
    private static final int SPEC_BUTTON = 4 * 9 + 4;

    private final PlayerSession session;
    private final TalentService talents;
    private final ClassService classes;
    private final SkillService skills;
    private final TalentDescriber describer;
    private final Runnable back;
    private final Page page;

    public TalentMenu(Player viewer, PlayerSession session, TalentService talents, ClassService classes, SkillService skills,
                      Runnable back, Page page) {
        super(viewer, 6);
        this.session = session;
        this.talents = talents;
        this.classes = classes;
        this.skills = skills;
        this.back = back;
        this.page = page == null ? Page.BASIC : page;
        this.describer = new TalentDescriber(
                id -> skills.skill(id).map(d -> Text.mm(skills.resolved(session, d).name())).orElse(Component.text(id)),
                id -> Messages.get("combat.effect." + gg.resona.clazz.build.Attribute.shownStatus(id, attribute()) + ".name"));
    }

    @Override
    protected Component title() {
        Component cls = classes.classOf(session).map(c -> Text.mm(c.name()).color(Text.color(c.color()))).orElse(Component.empty());
        return Menu.title("menu.bg.talents", Messages.get("clazz.talents.title", Text.ph("class", cls),
                Text.ph("page", Messages.get(page.key()))));
    }

    private gg.resona.combat.Element attribute() {
        return skills.engine().attribute(session);
    }

    /** Talent effects as they work for this character's resonance attribute. */
    private List<gg.resona.clazz.talent.TalentEffect> adapted(List<gg.resona.clazz.talent.TalentEffect> effects) {
        return gg.resona.clazz.build.Attribute.adapt(effects, attribute());
    }

    private boolean alive() {
        return session.hasCharacter() && viewer.isOnline() && session.player() == viewer;
    }

    @Override
    protected void render() {
        if (!alive()) return;
        ClassDef c = classes.classOf(session).orElse(null);
        if (c == null) return;
        switch (page) {
            case BASIC -> classPage(c, 1);
            case ADVANCED -> classPage(c, 6);
            case SPEC -> specPage(c);
            case SYNERGY -> synergyPage(c);
        }
        set(BACK, Button.of(icon("gui/back", Material.ARROW, Messages.item("clazz.talents.back"), List.of()), ctx -> {
            viewer.closeInventory();
            if (back != null) back.run();
        }));
        Page[] pages = Page.values();
        Page prev = pages[Math.floorMod(page.ordinal() - 1, pages.length)];
        Page next = pages[Math.floorMod(page.ordinal() + 1, pages.length)];
        set(PREV, Button.of(icon("gui/arrow_prev", Material.ARROW, Messages.item("clazz.talents.prev",
                Text.ph("page", Messages.get(prev.key()))), List.of()), ctx -> open(prev)));
        set(NEXT, Button.of(icon("gui/arrow_next", Material.ARROW, Messages.item("clazz.talents.next",
                Text.ph("page", Messages.get(next.key()))), List.of()), ctx -> open(next)));
        set(SUMMARY, Button.of(summary(), this::clickSummary));
        set(HELP, Button.display(help()));
    }

    // ------------------------------------------------------------------ pages

    private void classPage(ClassDef c, int firstTier) {
        for (TalentNode n : talents.classTree(c.id())) {
            if (n.tier() < firstTier || n.tier() >= firstTier + 5) continue;
            int slot = (n.tier() - firstTier) * 9 + n.column() * 2;
            set(slot, Button.of(nodeIcon(n), ctx -> clickNode(ctx, n)));
        }
    }

    private void specPage(ClassDef c) {
        String chosen = classes.specialization(session);
        List<SpecDef> specs = new ArrayList<>(c.specs().values());
        for (int k = 0; k < specs.size() && k < 2; k++) {
            SpecDef sp = specs.get(k);
            int[] cols = k == 0 ? SPEC_LEFT_COLS : SPEC_RIGHT_COLS;
            for (TalentNode n : talents.specTree(c.id(), sp.id())) {
                int col = cols[Math.clamp(n.column(), 0, cols.length - 1)];
                set((n.tier() - 1) * 9 + col, Button.of(nodeIcon(n), ctx -> clickNode(ctx, n)));
            }
            set(PASSIVE_ROW * 9 + (k == 0 ? 0 : 8), Button.display(passiveIcon(c, sp, sp.id().equals(chosen))));
        }
        boolean canPick = session.level() >= ClassDef.SPEC_LEVEL;
        List<Component> lore = new ArrayList<>();
        if (chosen == null) {
            lore.add(Messages.item(canPick ? "clazz.talents.spec.choose_hint" : "clazz.talents.spec.need_level",
                    Text.ph("level", ClassDef.SPEC_LEVEL)));
        } else {
            SpecDef cur = c.specs().get(chosen);
            lore.add(Messages.item("clazz.talents.spec.current", Text.ph("spec", cur == null ? Component.text(chosen) : Text.mm(cur.name()))));
            lore.add(Messages.item("clazz.talents.spec.change_hint"));
        }
        SpecDef chosenDef = chosen == null ? null : c.specs().get(chosen);
        String model = chosenDef != null ? chosenDef.icon() : "gui/feature/talents";
        set(SPEC_BUTTON, Button.of(icon(model, Material.NETHER_STAR, Messages.item("clazz.talents.spec.name"), lore), ctx -> {
            if (!alive() || chosen != null || !canPick) return;
            viewer.closeInventory();
            classes.openSpecSelect(viewer, () -> open(Page.SPEC));
        }));
    }

    /**
     * One synergy per row, between the skills it combines (skill · synergy · skill on the lattice), rows centred:
     * three synergies alone in the top row of a 25-seat lattice read as an unfinished page.
     */
    private void synergyPage(ClassDef c) {
        List<TalentNode> list = new ArrayList<>(talents.synergies(c.id()));
        list.sort(java.util.Comparator.comparingInt(TalentNode::tier).thenComparingInt(TalentNode::column));
        int rows = Math.min(5, list.size());
        int top = (5 - rows) / 2;
        for (int k = 0; k < rows; k++) {
            TalentNode n = list.get(k);
            int row = (top + k) * 9;
            set(row + 4, Button.display(synergyIcon(n)));
            List<String> ids = n.skills();
            if (ids.size() > 0) set(row + 2, Button.display(synergySkillIcon(ids.get(0))));
            if (ids.size() > 1) set(row + 6, Button.display(synergySkillIcon(ids.get(1))));
        }
    }

    /** A skill a synergy needs, coloured by whether the character has learned it. */
    private ItemStack synergySkillIcon(String id) {
        boolean learned = skills.rank(session, id) > 0;
        gg.resona.clazz.skill.SkillDef def = skills.skill(id).orElse(null);
        Component name = def == null ? Component.text(id) : Text.mm(skills.resolved(session, def).name());
        Material mat = def == null ? null : Material.matchMaterial(def.material());
        ItemBuilder b = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat)
                .model(def == null ? null : PackModels.pick(def.icon(), null))
                .name(Messages.item(learned ? "clazz.talents.synergy.skill_on" : "clazz.talents.synergy.skill_off", Text.ph("skill", name)));
        return gg.resona.ui.menu.IconState.dimIf(b.hideVanillaTooltip().menuItem().build(), !learned);
    }

    // ------------------------------------------------------------------ icons

    private static Material fallback(String category) {
        return switch (category) {
            case "offense" -> Material.IRON_SWORD;
            case "defense" -> Material.SHIELD;
            case "utility" -> Material.FEATHER;
            case "mastery" -> Material.AMETHYST_SHARD;
            case "keystone" -> Material.NETHER_STAR;
            default -> Material.ECHO_SHARD;
        };
    }

    private ItemStack nodeIcon(TalentNode n) {
        int rank = talents.rank(session, n.id());
        TalentGraph.Check check = talents.check(session, n);
        String state = rank > 0 ? "learned" : check == TalentGraph.Check.OK ? "available" : "locked";
        Material mat = state.equals("locked") ? Material.GRAY_DYE : fallback(n.category());
        String nameKey = rank > 0 ? "clazz.talents.node.name" : state.equals("available") ? "clazz.talents.node.name_available"
                : "clazz.talents.node.name_locked";
        // a node that changes one skill wears that skill's icon (grey while locked), so the tree is not a wall of
        // the same six category badges; stat and tag-wide nodes keep the category badge
        String skillModel = linkedSkillIcon(n);
        ItemBuilder b = ItemBuilder.of(skillModel != null ? Material.PAPER : mat)
                .model(skillModel != null ? skillModel : PackModels.pick(n.icon(state), null))
                .name(Messages.item(nameKey, Text.ph("name", Text.mm(n.name())), Text.ph("rank", rank), Text.ph("max", n.maxRank())));
        b.lore(Messages.item("clazz.talents.category." + n.category()));
        if (n.flavor() != null) b.lore(Text.item("<c:muted>" + n.flavor() + "</c:muted>"));
        b.blankLine();
        b.lore(describer.describe(adapted(n.effects()), rank, n.maxRank(), true));
        b.blankLine();
        requirements(b, n, rank);
        b.lore(switch (check) {
            case OK -> Messages.item(rank > 0 ? "clazz.talents.node.can_rank" : "clazz.talents.node.can_learn", Text.ph("rank", rank + 1));
            case MAX_RANK -> Messages.item("clazz.talents.node.max_rank");
            case NO_POINTS -> Messages.item("clazz.talents.node.no_points");
            case TIER -> Messages.item("clazz.talents.node.tier_locked");
            case PREREQUISITE -> Messages.item("clazz.talents.node.prereq_locked");
            case SPEC -> Messages.item(classes.specialization(session) == null ? "clazz.talents.node.choose_spec"
                    : "clazz.talents.node.other_spec");
            case LEVEL -> Messages.item("clazz.talents.node.need_level", Text.ph("level",
                    n.isSpecNode() ? Math.max(ClassDef.SPEC_LEVEL, talents.rules().startLevel()) : talents.rules().startLevel()));
            case SYNERGY, WRONG_CLASS -> Component.empty();
        });
        if (rank > 1) b.amount(rank);
        ItemStack out = b.glint(state.equals("available") && rank == 0).hideVanillaTooltip().menuItem().build();
        return skillModel != null ? gg.resona.ui.menu.IconState.dimIf(out, state.equals("locked")) : out;
    }

    /** Icon model of the one skill a node is about (its effects name skills, the first one with an icon), else null. */
    private String linkedSkillIcon(TalentNode n) {
        for (gg.resona.clazz.talent.TalentEffect e : n.effects()) {
            java.util.Set<String> ids = switch (e) {
                case gg.resona.clazz.talent.TalentEffect.SkillPower x -> x.filter().skills();
                case gg.resona.clazz.talent.TalentEffect.SkillCooldown x -> x.filter().skills();
                case gg.resona.clazz.talent.TalentEffect.SkillCost x -> x.filter().skills();
                case gg.resona.clazz.talent.TalentEffect.Damage x -> x.filter().skills();
                case gg.resona.clazz.talent.TalentEffect.CritDamage x -> x.filter().skills();
                case gg.resona.clazz.talent.TalentEffect.Trigger x -> x.filter().skills();
                default -> java.util.Set.of();
            };
            for (String id : ids.stream().sorted().toList()) {
                String model = skills.skill(id).map(d -> d.icon()).filter(PackModels::has).orElse(null);
                if (model != null) return model;
            }
        }
        return null;
    }

    /** Tier gate and prerequisite lines, each marked met or unmet. */
    private void requirements(ItemBuilder b, TalentNode n, int rank) {
        if (rank >= n.maxRank()) return;
        int need = talents.rules().tierPoints(n);
        if (need > 0) {
            int have = gg.resona.clazz.talent.TalentGraph.spentBelow(TalentService.data(session).ranks,
                    id -> talents.find(id).orElse(null), n.classId(), n.spec(), n.tier());
            b.lore(Messages.item(have >= need ? "clazz.talents.node.tier_met" : "clazz.talents.node.tier_unmet",
                    Text.ph("tier", n.tier()), Text.ph("need", need), Text.ph("have", have)));
        }
        for (Map.Entry<String, Integer> req : n.requires().entrySet()) {
            TalentNode p = talents.find(req.getKey()).orElse(null);
            Component name = p == null ? Component.text(req.getKey()) : Text.mm(p.name());
            boolean met = talents.rank(session, req.getKey()) >= req.getValue();
            b.lore(Messages.item(met ? "clazz.talents.node.req_met" : "clazz.talents.node.req_unmet",
                    Text.ph("name", name), Text.ph("rank", req.getValue())));
        }
    }

    private ItemStack passiveIcon(ClassDef c, SpecDef sp, boolean chosen) {
        ItemBuilder b = ItemBuilder.of(Material.NETHER_STAR).model(PackModels.pick(sp.icon(), null))
                .name(Messages.item(chosen ? "clazz.talents.spec.passive_on" : "clazz.talents.spec.passive_off",
                        Text.ph("spec", Text.mm(sp.name()).color(Text.color(c.color()))), Text.ph("passive", Text.mm(sp.passiveName()))));
        b.lore(Messages.item("clazz.talents.spec.role", Text.ph("role", Text.mm(sp.role()))));
        b.blankLine();
        // wrapped here, with continuation lines indented: the client breaks long lore lines flush left by itself
        for (String line : sp.passiveDescription()) b.lore(gg.resona.core.text.LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), gg.resona.core.text.LoreWrap.WIDTH));
        b.lore(gg.resona.core.text.LoreWrap.wrapAll(describer.describe(adapted(sp.passive()), 1, 1, false)));
        return b.glint(chosen).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack synergyIcon(TalentNode n) {
        boolean on = talents.synergyActive(session, n);
        ItemBuilder b = ItemBuilder.of(on ? Material.ECHO_SHARD : Material.GRAY_DYE)
                .model(PackModels.pick(n.icon(on ? "learned" : "locked"), null))
                .name(Messages.item(on ? "clazz.talents.synergy.name_on" : "clazz.talents.synergy.name_off", Text.ph("name", Text.mm(n.name()))));
        if (n.flavor() != null) b.lore(Text.item("<c:muted>" + n.flavor() + "</c:muted>"));
        b.blankLine();
        b.lore(describer.describe(adapted(n.effects()), 1, 1, false));
        b.blankLine();
        for (String id : n.skills()) {
            boolean learned = skills.rank(session, id) > 0;
            Component name = skills.skill(id).map(d -> Text.mm(skills.resolved(session, d).name())).orElse(Component.text(id));
            b.lore(Messages.item(learned ? "clazz.talents.synergy.skill_on" : "clazz.talents.synergy.skill_off", Text.ph("skill", name)));
        }
        b.lore(Messages.item(on ? "clazz.talents.synergy.active" : "clazz.talents.synergy.inactive"));
        return b.glint(on).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack summary() {
        int avail = talents.available(session);
        long cost = talents.resetCost(session);
        ItemBuilder b = ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/feature/talents", "gui/info"))
                .name(Messages.item("clazz.talents.summary.name"))
                .lore(Messages.item("clazz.talents.summary.points", Text.ph("points", avail)))
                .lore(Messages.item("clazz.talents.summary.spent", Text.ph("spent", talents.spent(session)),
                        Text.ph("earned", talents.earned(session))))
                .lore(Messages.item("clazz.talents.summary.trees", Text.ph("class", talents.spentIn(session, null)),
                        Text.ph("spec", classes.specialization(session) == null ? 0 : talents.spentIn(session, classes.specialization(session)))))
                .blankLine()
                .lore(Messages.item(cost <= 0 ? "clazz.talents.summary.reset_free" : "clazz.talents.summary.reset_cost",
                        Text.ph("cost", Formats.integer(cost))));
        return b.glint(avail > 0).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack help() {
        TalentGraph.Rules r = talents.rules();
        StringBuilder tiers = new StringBuilder();
        int[] t = r.classTierPoints();
        for (int i = 0; i < t.length; i++) {
            if (i > 0) tiers.append(" · ");
            tiers.append(t[i]);
        }
        StringBuilder spec = new StringBuilder();
        for (int i = 0; i < r.specTierPoints().length; i++) {
            if (i > 0) spec.append(" · ");
            spec.append(r.specTierPoints()[i]);
        }
        return icon("gui/info", Material.BOOK, Messages.item("clazz.talents.help.name"), List.of(
                Messages.item("clazz.talents.help.points", Text.ph("level", r.startLevel()), Text.ph("per", r.pointsPerLevel())),
                Messages.item("clazz.talents.help.tiers", Text.ph("list", tiers.toString())),
                Messages.item("clazz.talents.help.spec_tiers", Text.ph("list", spec.toString()), Text.ph("level", ClassDef.SPEC_LEVEL)),
                Messages.item("clazz.talents.help.synergy"),
                Component.empty(),
                Messages.item("clazz.talents.help.controls")));
    }

    private static ItemStack icon(String model, Material fallback, Component name, List<Component> lore) {
        return ItemBuilder.of(PackModels.has(model) ? Material.PAPER : fallback).model(PackModels.pick(model, null)).name(name)
                .lore(lore).hideVanillaTooltip().menuItem().build();
    }

    // ------------------------------------------------------------------ clicks

    private void clickNode(ClickContext ctx, TalentNode n) {
        if (!alive() || !ctx.right()) return;
        TalentGraph.Check r = talents.rankUp(session, n);
        if (r == TalentGraph.Check.OK) {
            int rank = talents.rank(session, n.id());
            viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.PLAYER, 1f, 0.8f + rank * 0.12f));
            Messages.send(viewer, rank == 1 ? "clazz.talents.learned" : "clazz.talents.ranked", Text.ph("name", Text.mm(n.name())),
                    Text.ph("rank", rank));
        } else {
            viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.6f, 0.6f));
            Messages.send(viewer, r == TalentGraph.Check.SPEC && classes.specialization(session) == null
                    ? "clazz.talents.check.no_spec" : r.key());
        }
        refresh();
    }

    private void clickSummary(ClickContext ctx) {
        if (!alive() || !ctx.shift()) return;
        long cost = talents.resetCost(session);
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("clazz.talents.reset.title"))
                .icon(Art.icon(PackModels.pick("gui/feature/talents", "gui/info"), Messages.item("clazz.talents.reset.name"), List.of()))
                .heading(Messages.get("clazz.talents.reset.heading"))
                .body(Messages.get(cost <= 0 ? "clazz.talents.reset.free" : "clazz.talents.reset.cost", Text.ph("cost", Formats.integer(cost))))
                .note(Messages.get("clazz.talents.reset.note"))
                .confirm(Messages.get("clazz.talents.reset.accept"), Art.Style.DANGER, p -> {
                    if (!alive()) return;
                    switch (talents.reset(session, true)) {
                        case OK -> {
                            viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_BREAK, Sound.Source.PLAYER, 1f, 0.8f));
                            Messages.send(viewer, "clazz.talents.reset_done");
                        }
                        case NOTHING_TO_RESET -> Messages.send(viewer, "clazz.talents.reset_nothing");
                        case NOT_ENOUGH_GOLD -> Messages.send(viewer, "clazz.talents.reset_no_gold",
                                Text.ph("cost", Formats.integer(talents.resetCost(session))));
                    }
                    open(page);
                })
                .cancel(Messages.get("clazz.talents.reset.cancel"), p -> open(page))
                .build().show();
    }

    private void open(Page p) {
        if (alive()) new TalentMenu(viewer, session, talents, classes, skills, back, p).open();
    }
}
