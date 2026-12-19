package gg.resona.clazz.build;

import gg.resona.clazz.SkillService;
import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.engine.SkillDescriber;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.text.LoreWrap;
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
import java.util.Map;

/**
 * Resonance crossing screen ({@code menu.bg.cross}): the crossed skill in 4 (Shift+click clears it), the other
 * classes as tabs in 11–15, the chosen class's borrowable base skills in 28–34·37–43, back in 45, rules in 49.
 */
public final class CrossMenu extends Menu {

    static final int[] TABS = {11, 12, 13, 14, 15};
    static final int[] SKILLS = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private final PlayerSession session;
    private final SkillService skills;
    private final EngravingService service;
    private final Runnable back;
    private String tab;

    public CrossMenu(Player viewer, PlayerSession session, SkillService skills, EngravingService service, Runnable back) {
        super(viewer, 6);
        this.session = session;
        this.skills = skills;
        this.service = service;
        this.back = back;
        String cross = service.crossSkill(session);
        this.tab = cross == null ? null : skills.skill(cross).map(SkillDef::classId).orElse(null);
    }

    @Override
    protected Component title() {
        return Menu.title("menu.bg.cross", Messages.get("clazz.cross.title"));
    }

    private boolean alive() {
        return session.hasCharacter() && viewer.isOnline() && session.player() == viewer;
    }

    @Override
    protected void render() {
        if (!alive()) return;
        Map<ClassDef, List<SkillDef>> all = service.crossCandidates(session);
        List<ClassDef> classes = new ArrayList<>(all.keySet());
        if (tab == null && !classes.isEmpty()) tab = classes.getFirst().id();
        set(4, Button.of(currentIcon(), this::clickCurrent));
        for (int i = 0; i < TABS.length; i++) {
            if (i >= classes.size()) {
                clear(TABS[i]);
                continue;
            }
            ClassDef c = classes.get(i);
            set(TABS[i], Button.of(tabIcon(c, all.get(c).size()), ctx -> {
                tab = c.id();
                gg.resona.ui.menu.MenuService.ownSound();
                viewer.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.PLAYER, 0.5f, 1.2f));
                refresh();
            }));
        }
        List<SkillDef> list = List.of();
        for (Map.Entry<ClassDef, List<SkillDef>> en : all.entrySet()) if (en.getKey().id().equals(tab)) list = en.getValue();
        for (int i = 0; i < SKILLS.length; i++) {
            if (i >= list.size()) {
                clear(SKILLS[i]);
                continue;
            }
            SkillDef d = list.get(i);
            set(SKILLS[i], Button.of(skillIcon(d), ctx -> clickSkill(ctx, d)));
        }
        set(45, Button.of(ItemBuilder.of(Material.PAPER).model("gui/back").name(Messages.item("clazz.menu.back"))
                .hideVanillaTooltip().menuItem().build(), ctx -> {
            viewer.closeInventory();
            if (back != null) back.run();
        }));
        set(49, Button.display(rules()));
    }

    private ItemStack currentIcon() {
        String id = service.crossSkill(session);
        SkillDef d = id == null ? null : skills.skill(id).orElse(null);
        if (d == null) {
            return ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/cross_socket", null))
                    .name(Messages.item("clazz.cross.current.empty"))
                    .lore(Messages.item("clazz.cross.current.empty_hint"))
                    .hideVanillaTooltip().menuItem().build();
        }
        Material mat = Material.matchMaterial(d.material());
        ItemBuilder b = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat).model(PackModels.pick(d.icon(), null))
                .name(Messages.item("clazz.cross.current.name", Text.ph("name", Text.mm(d.name())), Text.ph("rank", service.crossRank(session))));
        b.lore(LoreWrap.wrapAll(skills.describe(session, d, service.crossRank(session), false)));
        b.blankLine();
        b.lore(Messages.item("clazz.cross.current.hint", Text.ph("cost", Formats.integer(service.crossCost(session)))));
        return b.glint(true).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack tabIcon(ClassDef c, int count) {
        boolean on = c.id().equals(tab);
        return ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/class/" + c.id(), null))
                .name(Messages.item(on ? "clazz.cross.tab.name_on" : "clazz.cross.tab.name", Text.ph("class", Text.mm(c.name()))))
                .lore(Messages.item("clazz.cross.tab.count", Text.ph("count", count)))
                .glint(on).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack skillIcon(SkillDef d) {
        boolean current = d.id().equals(service.crossSkill(session));
        int rank = Math.max(1, service.crossRank(session));
        Material mat = Material.matchMaterial(d.material());
        ItemBuilder b = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat).model(PackModels.pick(d.icon(), null))
                .name(Messages.item(current ? "clazz.cross.skill.name_on" : "clazz.cross.skill.name", Text.ph("name", Text.mm(d.name()))));
        for (String line : d.description()) b.lore(LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), LoreWrap.WIDTH, false));
        b.blankLine();
        b.lore(LoreWrap.wrapAll(SkillDescriber.effects(service.apply(session, d), rank, false,
                id -> Messages.raw("combat.effect." + id + ".name"))));
        b.blankLine();
        b.lore(Messages.item("clazz.cross.skill.penalty", Text.ph("power", Math.round(service.config().cross().power() * 100)),
                Text.ph("cooldown", Math.round(service.config().cross().cooldown() * 100)), Text.ph("rank", rank)));
        long cost = service.chosen(session).cross == null ? 0 : service.crossCost(session);
        if (!current) b.lore(Messages.item(cost > 0 ? "clazz.cross.skill.hint_cost" : "clazz.cross.skill.hint_free",
                Text.ph("cost", Formats.integer(cost))));
        return b.glint(current).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack rules() {
        var lim = service.config().cross();
        return ItemBuilder.of(Material.PAPER).model("gui/info").name(Messages.item("clazz.cross.rules.name"))
                .lore(Messages.item("clazz.cross.rules.body", Text.ph("power", Math.round(lim.power() * 100)),
                        Text.ph("cooldown", Math.round(lim.cooldown() * 100))))
                .blankLine()
                .lore(Messages.item(service.atShrine(session) ? "clazz.engrave.info.place_ok" : "clazz.engrave.info.place_no"))
                .hideVanillaTooltip().menuItem().build();
    }

    private void clickSkill(ClickContext ctx, SkillDef d) {
        if (!alive()) return;
        result(service.setCross(session, d.id(), false), d);
    }

    private void clickCurrent(ClickContext ctx) {
        if (!alive() || !ctx.shift() || service.chosen(session).cross == null) return;
        result(service.setCross(session, null, false), null);
    }

    private void result(EngravingService.ChangeResult r, SkillDef d) {
        switch (r) {
            case OK -> {
                skills.ensureValid(session);
                gg.resona.ui.menu.MenuService.ownSound();
                viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 1f, d == null ? 0.7f : 1.3f));
                if (d == null) Messages.send(viewer, "clazz.cross.msg.cleared");
                else Messages.send(viewer, "clazz.cross.msg.set", Text.ph("name", Text.mm(d.name())));
            }
            case PLACE -> deny("clazz.engrave.msg.place");
            case COMBAT -> deny("clazz.engrave.msg.combat");
            case GOLD -> deny("clazz.engrave.msg.need_gold");
            case LEVEL -> deny("clazz.cross.msg.level");
            case SAME -> {
            }
            default -> deny("clazz.cross.msg.cannot");
        }
        refresh();
    }

    private void deny(String key) {
        gg.resona.ui.menu.MenuService.ownSound();
        viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.6f, 0.6f));
        Messages.send(viewer, key);
    }
}
