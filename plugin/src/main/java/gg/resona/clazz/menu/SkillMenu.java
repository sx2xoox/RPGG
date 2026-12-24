package gg.resona.clazz.menu;

import gg.resona.clazz.model.BasicGrowth;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.data.ClassSettings;
import gg.resona.clazz.engine.SkillProgression;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Skill menu ({@code menu.bg.skills}): learnable skills in 1–7·10–16·19–25, the bar in 37–41.
 * Left-click a skill to pick it, then click a bar slot to equip; right-click a skill to learn or rank
 * it up. Right-click a bar slot to empty it. 49 shows points and resets, 53 holds casting settings.
 */
public final class SkillMenu extends Menu {

    private static final int[] LIST = {1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
    private static final int[] BAR = {37, 38, 39, 40, 41};

    private final PlayerSession session;
    private final SkillService skills;
    private final ClassService classes;
    private final Runnable back;
    private String picked;

    public SkillMenu(Player viewer, PlayerSession session, SkillService skills, ClassService classes, Runnable back) {
        super(viewer, 6);
        this.session = session;
        this.skills = skills;
        this.classes = classes;
        this.back = back;
    }

    @Override
    protected Component title() {
        Component cls = classes.classOf(session).map(c -> Text.mm(c.name()).color(Text.color(c.color()))).orElse(Component.empty());
        return Menu.title("menu.bg.skills", Messages.get("clazz.menu.title", Text.ph("class", cls)));
    }

    private boolean alive() {
        return session.hasCharacter() && viewer.isOnline() && session.player() == viewer;
    }

    @Override
    protected void render() {
        if (!alive()) return;
        List<SkillDef> list = skills.learnable(session);
        for (int i = 0; i < LIST.length && i < list.size(); i++) {
            SkillDef def = list.get(i);
            set(LIST[i], Button.of(skillIcon(def), ctx -> clickSkill(ctx, def)));
        }
        List<String> bar = skills.loadout(session);
        for (int i = 0; i < BAR.length; i++) {
            int slot = i;
            String id = bar.get(i);
            SkillDef def = id.isEmpty() ? null : skills.skill(id).orElse(null);
            set(BAR[i], Button.of(barIcon(slot, def), ctx -> clickBar(ctx, slot, def)));
        }
        set(45, Button.of(ItemBuilder.of(Material.PAPER).model("gui/back").name(Messages.item("clazz.menu.back"))
                .hideVanillaTooltip().menuItem().build(), ctx -> {
            viewer.closeInventory();
            if (back != null) back.run();
        }));
        set(49, Button.of(summary(), this::clickSummary));
        set(53, Button.of(settingsIcon(), this::clickSettings));
        if (skills.builds() == null) set(43, Button.display(crossSlotIcon()));
        else set(43, Button.of(CrossSlot.icon(session, skills, picked), ctx -> {
            if (!alive()) return;
            CrossSlot.Click c = CrossSlot.click(ctx, session, skills, picked, this::reopen);
            if (c == CrossSlot.Click.PICK) picked = skills.builds().crossSkill(session);
            else if (c == CrossSlot.Click.UNPICK) picked = null;
            if (c != CrossSlot.Click.OPENED) refresh();
        }));
        if (skills.builds() != null) set(48, Button.of(gg.resona.clazz.build.AttributeMenu.button(session, skills.builds()), ctx -> {
            if (alive()) new gg.resona.clazz.build.AttributeMenu(viewer, session, skills.builds(), this::reopen).open();
        }));
        set(50, Button.of(talentsIcon(), ctx -> {
            if (alive()) classes.openTalentMenu(viewer, this::reopen);
        }));
    }

    private ItemStack talentsIcon() {
        String model = PackModels.pick("gui/feature/talents", null);
        ItemBuilder b = ItemBuilder.of(model != null ? Material.PAPER : Material.ENCHANTED_BOOK).model(model)
                .name(Messages.item("clazz.menu.talents.name"));
        gg.resona.clazz.talent.TalentService t = classes.talents();
        if (t != null) b.lore(Messages.item("clazz.menu.talents.points", Text.ph("points", t.available(session))));
        b.lore(Messages.item("clazz.menu.talents.hint"));
        return b.hideVanillaTooltip().menuItem().build();
    }

    // ------------------------------------------------------------------ icons

    private Component skillName(SkillDef def) {
        return Text.mm(skills.resolved(session, def).name());
    }

    private ItemStack skillIcon(SkillDef def) {
        int rank = skills.rank(session, def.id());
        boolean learned = rank > 0;
        boolean isPicked = def.id().equals(picked);
        Material mat = Material.matchMaterial(def.material());
        ItemBuilder b = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat).model(PackModels.pick(def.icon(), null));
        String nameKey = learned ? "clazz.menu.skill.name" : "clazz.menu.skill.name_unlearned";
        b.name(Messages.item(nameKey, Text.ph("name", skillName(def)), Text.ph("rank", rank), Text.ph("max", Scaled.MAX_RANK)));
        // one tag line under the name: 궁극기 / 전직 · <spec>, then "든 무기에 따라 바뀐다" on the same line, so the
        // tallest level-60 tooltips still fit a 1080p screen at GUI scale 4 (SkillTooltipTextTest)
        Component tag = null;
        if (def.tags().contains(gg.resona.clazz.content.ClassContentValidator.ULTIMATE_TAG)) {
            tag = Messages.item("clazz.menu.skill.ultimate");
        } else if (def.spec() != null) {
            tag = classes.classOf(session).map(c -> c.specs().get(def.spec()))
                    .map(sp -> Messages.item("clazz.menu.skill.spec", Text.ph("spec", Text.mm(sp.name())))).orElse(null);
        }
        if (def.hasVariants())
            tag = tag == null ? Messages.item("clazz.menu.skill.by_weapon") : tag.append(Messages.item("clazz.menu.skill.by_weapon_tail"));
        if (tag != null) b.lore(tag);
        if (!learned) b.lore(Messages.item("clazz.menu.skill.unlearned"));
        b.blankLine();
        // wrapped here, not by the client: the client breaks lines past ~170 px with no indent (LoreWrap)
        for (String line : skills.resolved(session, def).description())
            b.lore(gg.resona.core.text.LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), gg.resona.core.text.LoreWrap.WIDTH, false));
        b.blankLine();
        b.lore(gg.resona.core.text.LoreWrap.wrapAll(skills.describe(session, def, rank, true)));
        b.blankLine();
        SkillProgression.RankUp r = skills.canRankUp(session, def);
        int nextRank = rank + 1;
        switch (r) {
            case OK -> b.lore(Messages.item(learned ? "clazz.menu.skill.can_rank" : "clazz.menu.skill.can_learn",
                    Text.ph("cost", skills.progression().costOf(nextRank)), Text.ph("rank", nextRank)));
            case MAX_RANK -> b.lore(Messages.item("clazz.menu.skill.max_rank"));
            case LEVEL -> b.lore(Messages.item("clazz.menu.skill.need_level", Text.ph("level", skills.requiredLevel(def, nextRank)),
                    Text.ph("rank", nextRank)));
            case POINTS -> b.lore(Messages.item("clazz.menu.skill.need_points", Text.ph("cost", skills.progression().costOf(nextRank)),
                    Text.ph("rank", nextRank)));
        }
        if (learned && !isPicked) b.lore(Messages.item("clazz.menu.skill.hint_key", Text.ph("keys", keyList())));
        if (learned) b.lore(Messages.item(isPicked ? "clazz.menu.skill.picked" : "clazz.menu.skill.hint_pick"));
        if (learned && skills.builds() != null) b.lore(CrossSlot.engraveLines(session, skills, def));
        // unlearned = grey copy of the icon (pack: items/ui_states.yml), so learned skills stand out at a glance
        return gg.resona.ui.menu.IconState.dimIf(b.glint(isPicked).hideVanillaTooltip().menuItem().build(), !learned);
    }

    /** Slot 43 (the crystal-rimmed socket): 공명 교차, not in the game yet - say so instead of an unexplained hole. */
    private ItemStack crossSlotIcon() {
        return ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/slot_locked", null))
                .name(Messages.item("clazz.menu.cross.name"))
                .lore(Messages.item("clazz.menu.cross.lore"))
                .lore(Messages.item("clazz.menu.cross.locked"))
                .hideVanillaTooltip().menuItem().build();
    }

    /** The key that casts this slot: the client mod's own key, else the stance number. */
    private String keyName(int slot) {
        String[] keys = gg.resona.client.ClientLinks.skillKeys(viewer.getUniqueId());
        return keys == null ? Integer.toString(slot + 1) : keys[slot];
    }

    private String keyList() {
        String[] keys = gg.resona.client.ClientLinks.skillKeys(viewer.getUniqueId());
        return keys == null ? "1~5" : String.join(" ", keys);
    }

    private ItemStack barIcon(int slot, SkillDef def) {
        if (def == null) {
            ItemBuilder b = ItemBuilder.of(PackModels.has("gui/slot_skill") ? Material.PAPER : Material.LIGHT_GRAY_STAINED_GLASS_PANE)
                    .model(PackModels.pick("gui/slot_skill", null))
                    .name(Messages.item("clazz.menu.bar.empty", Text.ph("key", keyName(slot))));
            b.lore(Messages.item(picked != null ? "clazz.menu.bar.hint_place" : "clazz.menu.bar.hint_empty"));
            return b.hideVanillaTooltip().menuItem().build();
        }
        int rank = skills.rank(session, def.id());
        Material mat = Material.matchMaterial(def.material());
        ItemBuilder b = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat).model(PackModels.pick(def.icon(), null))
                .name(Messages.item("clazz.menu.bar.name", Text.ph("key", keyName(slot)), Text.ph("name", skillName(def)), Text.ph("rank", rank)));
        b.lore(gg.resona.core.text.LoreWrap.wrapAll(skills.describe(session, def, rank, false)));
        b.blankLine();
        b.lore(Messages.item(picked != null ? "clazz.menu.bar.hint_swap" : "clazz.menu.bar.hint_filled"));
        return b.glint(def.id().equals(picked)).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack summary() {
        int avail = skills.availablePoints(session);
        long cost = skills.resetCost(session);
        ItemBuilder b = ItemBuilder.of(Material.PAPER).model("gui/feature/skills")
                .name(Messages.item("clazz.menu.summary.name"))
                .lore(Messages.item("clazz.menu.summary.points", Text.ph("points", avail)))
                .lore(Messages.item("clazz.menu.summary.spent", Text.ph("spent", skills.spentPoints(session)),
                        Text.ph("earned", skills.earnedPoints(session))))
                .blankLine()
                .lore(basicLines())
                .blankLine()
                .lore(gg.resona.client.ClientLinks.linked(viewer.getUniqueId())
                        ? Messages.item("clazz.menu.summary.controls_mod", Text.ph("keys", keyList()))
                        : Messages.item("clazz.menu.summary.controls"))
                .blankLine()
                .lore(Messages.item(cost <= 0 ? "clazz.menu.summary.reset_free" : "clazz.menu.summary.reset_cost",
                        Text.ph("cost", Formats.integer(cost))));
        return b.glint(avail > 0).hideVanillaTooltip().menuItem().build();
    }

    /** What the specialization makes of the basic attack, and when it grows next. */
    private List<Component> basicLines() {
        List<Component> out = new ArrayList<>();
        String spec = classes.specialization(session);
        SpecDef sp = spec == null ? null : classes.classOf(session).map(c -> c.specs().get(spec)).orElse(null);
        BasicGrowth.Tier t = BasicGrowth.of(sp, session.level());
        if (t.step() > 0) {
            out.add(Messages.item("clazz.menu.summary.basic", Text.ph("step", t.step()), Text.ph("damage", percent(t.damage()))));
            out.add(Messages.item("clazz.menu.summary.basic_size", Text.ph("size", percent(t.size() - 1))));
            out.add(Messages.item("clazz.menu.summary.basic_finisher", Text.ph("name", sp.basic().name())));
            out.addAll(gg.resona.core.text.LoreWrap.wrap(Messages.item("clazz.menu.summary.basic_text",
                    Text.ph("text", sp.basic().description())), gg.resona.core.text.LoreWrap.WIDTH, false));
            BasicGrowth.Tier next = BasicGrowth.next(session.level());
            if (next != null) out.add(Messages.item("clazz.menu.summary.basic_next", Text.ph("level", next.level()), Text.ph("step", next.step())));
        } else {
            out.add(Messages.item("clazz.menu.summary.basic_locked", Text.ph("level", BasicGrowth.TIERS.getFirst().level())));
        }
        return out;
    }

    private static String percent(double v) {
        return Math.round(v * 100) + "%";
    }

    private ItemStack settingsIcon() {
        ClassSettings st = skills.settings(session);
        return ItemBuilder.of(Material.PAPER).model("gui/info")
                .name(Messages.item("clazz.menu.settings.name"))
                .lore(Messages.item(st.quickCast ? "clazz.menu.settings.quick_on" : "clazz.menu.settings.quick_off"))
                .lore(Messages.item(st.autoExitStance ? "clazz.menu.settings.auto_on" : "clazz.menu.settings.auto_off"))
                .blankLine()
                .lore(Messages.item("clazz.menu.settings.hint"))
                .hideVanillaTooltip().menuItem().build();
    }

    // ------------------------------------------------------------------ clicks

    /** A skill key pressed over an icon: a learned skill goes straight onto that bar slot (vanilla 1-5, client mod keys). */
    public void assign(int topSlot, int barSlot) {
        if (!alive() || barSlot < 0 || barSlot >= BAR.length) return;
        List<SkillDef> list = skills.learnable(session);
        for (int i = 0; i < LIST.length && i < list.size(); i++) {
            if (LIST[i] == topSlot) {
                equipAt(barSlot, list.get(i).id());
                return;
            }
        }
        List<String> bar = skills.loadout(session);
        for (int i = 0; i < BAR.length; i++) {
            if (BAR[i] == topSlot && !bar.get(i).isEmpty()) equipAt(barSlot, bar.get(i));
        }
    }

    private void equipAt(int barSlot, String id) {
        if (skills.rank(session, id) < 1) {
            deny("clazz.skills.not_learned");
            return;
        }
        if (skills.equip(session, barSlot, id)) {
            viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_PLACE, Sound.Source.PLAYER, 1f, 1.2f));
        }
        picked = null;
        refresh();
    }

    private void clickSkill(ClickContext ctx, SkillDef def) {
        if (!alive()) return;
        if (ctx.hotbar() >= 0) {
            assign(ctx.slot(), ctx.hotbar());
            return;
        }
        if (ctx.shift() && skills.builds() != null && skills.rank(session, def.id()) > 0
                && !skills.builds().engravings(def.id()).isEmpty()) {
            new gg.resona.clazz.build.EngravingMenu(viewer, session, skills, skills.builds(), def, this::reopen).open();
            return;
        }
        if (ctx.right()) {
            SkillProgression.RankUp r = skills.rankUp(session, def);
            switch (r) {
                case OK -> {
                    int rank = skills.rank(session, def.id());
                    viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.PLAYER, 1f, 0.9f + rank * 0.12f));
                    Messages.send(viewer, rank == 1 ? "clazz.skills.learned" : "clazz.skills.ranked",
                            Text.ph("name", skillName(def)), Text.ph("rank", rank));
                }
                case MAX_RANK -> deny("clazz.skills.max_rank");
                case LEVEL -> deny("clazz.skills.need_level");
                case POINTS -> deny("clazz.skills.need_points");
            }
            refresh();
            return;
        }
        if (skills.rank(session, def.id()) < 1) {
            deny("clazz.skills.not_learned");
            return;
        }
        picked = def.id().equals(picked) ? null : def.id();
        refresh();
    }

    private void clickBar(ClickContext ctx, int slot, SkillDef current) {
        if (!alive()) return;
        if (ctx.hotbar() >= 0) {
            assign(ctx.slot(), ctx.hotbar());
            return;
        }
        if (picked != null) {
            if (skills.equip(session, slot, picked)) {
                viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_PLACE, Sound.Source.PLAYER, 1f, 1.2f));
            }
            picked = null;
            refresh();
            return;
        }
        if (current == null) return;
        if (ctx.right()) {
            skills.unequip(session, slot);
            viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_BREAK, Sound.Source.PLAYER, 0.7f, 1.2f));
        } else {
            picked = current.id();
        }
        refresh();
    }

    private void clickSummary(ClickContext ctx) {
        if (!alive() || !ctx.shift()) return;
        long cost = skills.resetCost(session);
        new ConfirmMenu(viewer, Messages.get("clazz.menu.reset.title"),
                ItemBuilder.of(Material.PAPER).model("gui/feature/skills")
                        .name(Messages.item("clazz.menu.reset.name"))
                        .lore(Messages.item(cost <= 0 ? "clazz.menu.reset.free" : "clazz.menu.reset.cost", Text.ph("cost", Formats.integer(cost))))
                        .lore(Messages.item("clazz.menu.reset.note"))
                        .hideVanillaTooltip().menuItem().build(),
                () -> {
                    if (!alive()) return;
                    switch (skills.reset(session, true)) {
                        case OK -> {
                            viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_BREAK, Sound.Source.PLAYER, 1f, 0.8f));
                            Messages.send(viewer, "clazz.skills.reset_done");
                        }
                        case NOTHING_TO_RESET -> Messages.send(viewer, "clazz.skills.reset_nothing");
                        case NOT_ENOUGH_GOLD -> Messages.send(viewer, "clazz.skills.reset_no_gold", Text.ph("cost", Formats.integer(cost)));
                    }
                    reopen();
                },
                this::reopen).open();
    }

    private void reopen() {
        if (alive()) new SkillMenu(viewer, session, skills, classes, back).open();
    }

    private void clickSettings(ClickContext ctx) {
        if (!alive()) return;
        ClassSettings st = skills.settings(session);
        if (ctx.right()) st.autoExitStance = !st.autoExitStance;
        else st.quickCast = !st.quickCast;
        skills.saveSettings(session);
        refresh();
    }

    private void deny(String key) {
        viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.6f, 0.6f));
        Messages.send(viewer, key);
    }
}
