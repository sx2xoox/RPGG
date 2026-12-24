package gg.resona.clazz.build;

import gg.resona.clazz.SkillService;
import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.engine.SkillDescriber;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.text.LoreWrap;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.ClickContext;
import gg.resona.ui.menu.IconState;
import gg.resona.ui.menu.Menu;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * Engraving screen of one skill ({@code menu.bg.engrave}): the skill as currently cast in 4, up to four engraving
 * cards in 19·21·23·25 (unlock with Shift+click, wear/remove with a click), remove-engraving in 40, back in 45 and
 * the mastery / rubbings / cost summary in 49.
 */
public final class EngravingMenu extends Menu {

    static final int[] CARDS = {19, 21, 23, 25};

    private final PlayerSession session;
    private final SkillService skills;
    private final EngravingService service;
    private final SkillDef skill;
    private final Runnable back;

    public EngravingMenu(Player viewer, PlayerSession session, SkillService skills, EngravingService service, SkillDef skill,
                         Runnable back) {
        super(viewer, 6);
        this.session = session;
        this.skills = skills;
        this.service = service;
        this.skill = skill;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title("menu.bg.engrave", Messages.get("clazz.engrave.title", Text.ph("skill", skillName())));
    }

    private boolean alive() {
        return session.hasCharacter() && viewer.isOnline() && session.player() == viewer;
    }

    @Override
    protected void render() {
        if (!alive()) return;
        set(4, Button.display(skillIcon()));
        List<EngravingDef> list = service.engravings(skill.id()).stream().map(e -> service.shown(session, e)).toList();
        EngravingDef worn = service.shown(session, service.worn(session, skill.id()));
        for (int i = 0; i < CARDS.length; i++) {
            if (i >= list.size()) {
                clear(CARDS[i]);
                continue;
            }
            EngravingDef e = list.get(i);
            set(CARDS[i], Button.of(card(e, worn), ctx -> clickCard(ctx, e)));
        }
        set(40, Button.of(clearIcon(worn), this::clickClear));
        set(45, Button.of(ItemBuilder.of(Material.PAPER).model("gui/back").name(Messages.item("clazz.menu.back"))
                .hideVanillaTooltip().menuItem().build(), ctx -> {
            viewer.closeInventory();
            if (back != null) back.run();
        }));
        set(49, Button.display(summary()));
    }

    /** The skill's name with the weapon in hand. */
    private net.kyori.adventure.text.Component skillName() {
        return Text.mm(skills.resolved(session, skill).name());
    }

    private int rank() {
        return Math.max(1, service.rank(session, skill.id()));
    }

    private ItemStack skillIcon() {
        Material mat = Material.matchMaterial(skill.material());
        SkillDef now = skills.resolved(session, skill);
        ItemBuilder b = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat).model(PackModels.pick(skill.icon(), null))
                .name(Messages.item("clazz.engrave.skill_name", Text.ph("name", skillName()), Text.ph("rank", service.rank(session, skill.id())),
                        Text.ph("max", Scaled.MAX_RANK)));
        for (String line : now.description()) b.lore(LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), LoreWrap.WIDTH, false));
        b.blankLine();
        b.lore(LoreWrap.wrapAll(skills.describe(session, skill, rank(), false)));
        return b.hideVanillaTooltip().menuItem().build();
    }

    private ItemStack card(EngravingDef e, EngravingDef worn) {
        boolean unlocked = service.unlocked(session, e);
        boolean isWorn = worn != null && worn.id().equals(e.id());
        int needRank = service.requiredRank(e);
        ItemBuilder b = ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/engrave/" + e.kind().id(), null))
                .name(Messages.item(isWorn ? "clazz.engrave.card.name_worn" : "clazz.engrave.card.name", Text.ph("name", Text.mm(e.name()))));
        b.lore(Messages.item("clazz.engrave.card.kind", Text.ph("kind", Messages.get("clazz.engrave.kind." + e.kind().id())),
                Text.ph("tier", e.tier())));
        b.blankLine();
        for (String line : e.description()) b.lore(LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), LoreWrap.WIDTH, false));
        b.blankLine();
        SkillDef preview = service.preview(session, skills.engine().variant(session, skill), e);
        b.lore(LoreWrap.wrapAll(SkillDescriber.effects(preview, rank(), false, id -> Messages.raw("combat.effect." + id + ".name"))));
        b.blankLine();
        if (!unlocked) {
            EngravingService.Tier t = service.config().tier(e.tier());
            BuildData.Unlocks u = EngravingService.unlocks(session);
            boolean can = true;
            int m = u.mastery(e.skill());
            if (t.mastery() > 0) {
                boolean ok = m >= t.mastery();
                can &= ok;
                b.lore(Messages.item(ok ? "clazz.engrave.req.mastery_ok" : "clazz.engrave.req.mastery",
                        Text.ph("have", Formats.integer(m)), Text.ph("need", Formats.integer(t.mastery()))));
            }
            for (Map.Entry<String, Integer> en : t.items().entrySet()) {
                int have = service.count(viewer, en.getKey());
                boolean ok = have >= en.getValue();
                can &= ok;
                b.lore(Messages.item(ok ? "clazz.engrave.req.item_ok" : "clazz.engrave.req.item",
                        Text.ph("item", Messages.get("clazz.engrave.item." + en.getKey())), Text.ph("have", have), Text.ph("need", en.getValue())));
            }
            if (t.gold() > 0) {
                boolean ok = service.hasGold(session, t.gold());
                can &= ok;
                b.lore(Messages.item(ok ? "clazz.engrave.req.gold_ok" : "clazz.engrave.req.gold", Text.ph("gold", Formats.integer(t.gold()))));
            }
            b.lore(Messages.item("clazz.engrave.req.rank", Text.ph("rank", needRank)));
            b.blankLine();
            b.lore(Messages.item(can ? "clazz.engrave.card.hint_unlock" : "clazz.engrave.card.hint_locked"));
            return IconState.dimIf(b.hideVanillaTooltip().menuItem().build(), !can);
        }
        if (isWorn) {
            b.lore(Messages.item("clazz.engrave.card.worn"));
            b.lore(Messages.item("clazz.engrave.card.hint_remove", Text.ph("cost", Formats.integer(service.swapCost(session, skill.id())))));
        } else if (service.rank(session, skill.id()) < needRank) {
            b.lore(Messages.item("clazz.engrave.card.need_rank", Text.ph("rank", needRank)));
        } else {
            long cost = service.swapCost(session, skill.id());
            b.lore(Messages.item(cost > 0 ? "clazz.engrave.card.hint_wear_cost" : "clazz.engrave.card.hint_wear_free",
                    Text.ph("cost", Formats.integer(cost))));
        }
        return b.glint(isWorn).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack clearIcon(EngravingDef worn) {
        ItemBuilder b = ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/engrave/clear", null))
                .name(Messages.item("clazz.engrave.clear.name"));
        if (worn == null) b.lore(Messages.item("clazz.engrave.clear.none"));
        else b.lore(Messages.item("clazz.engrave.clear.hint", Text.ph("name", Text.mm(worn.name())),
                Text.ph("cost", Formats.integer(service.swapCost(session, skill.id())))));
        return IconState.dimIf(b.hideVanillaTooltip().menuItem().build(), worn == null);
    }

    private ItemStack summary() {
        BuildData.Unlocks u = EngravingService.unlocks(session);
        ItemBuilder b = ItemBuilder.of(Material.PAPER).model("gui/info").name(Messages.item("clazz.engrave.info.name"));
        b.lore(Messages.item("clazz.engrave.info.mastery", Text.ph("count", Formats.integer(u.mastery(skill.id())))));
        b.lore(Messages.item("clazz.engrave.info.mastery_how"));
        b.blankLine();
        for (String item : List.of("engraving_rubbing", "engraving_rubbing_vivid", "engraving_rubbing_pristine")) {
            b.lore(Messages.item("clazz.engrave.info.item", Text.ph("item", Messages.get("clazz.engrave.item." + item)),
                    Text.ph("count", service.count(viewer, item))));
        }
        b.blankLine();
        b.lore(Messages.item(service.atShrine(session) ? "clazz.engrave.info.place_ok" : "clazz.engrave.info.place_no"));
        b.lore(Messages.item("clazz.engrave.info.rules"));
        return b.hideVanillaTooltip().menuItem().build();
    }

    // ------------------------------------------------------------------ clicks

    private void clickCard(ClickContext ctx, EngravingDef e) {
        if (!alive()) return;
        if (!service.unlocked(session, e)) {
            if (!ctx.shift()) {
                deny("clazz.engrave.msg.shift_unlock");
                return;
            }
            EngravingService.UnlockResult r = service.unlock(session, e, false);
            switch (r) {
                case OK -> {
                    viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_ENCHANTMENT_TABLE_USE, Sound.Source.PLAYER, 1f, 1.1f));
                    Messages.send(viewer, "clazz.engrave.msg.unlocked", Text.ph("name", Text.mm(e.name())), Text.ph("skill", skillName()));
                }
                case MASTERY -> deny("clazz.engrave.msg.need_mastery");
                case ITEMS -> deny("clazz.engrave.msg.need_items");
                case GOLD -> deny("clazz.engrave.msg.need_gold");
                default -> deny("clazz.engrave.msg.cannot");
            }
            refresh();
            return;
        }
        EngravingDef worn = service.worn(session, skill.id());
        boolean remove = worn != null && worn.id().equals(e.id());
        result(service.wear(session, skill.id(), remove ? null : e, false), remove ? null : e);
    }

    private void clickClear(ClickContext ctx) {
        if (!alive() || service.worn(session, skill.id()) == null) return;
        result(service.wear(session, skill.id(), null, false), null);
    }

    private void result(EngravingService.ChangeResult r, EngravingDef wearing) {
        switch (r) {
            case OK -> {
                viewer.playSound(Sound.sound(wearing == null ? org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_BREAK
                        : org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.PLAYER, 1f, 1.2f));
                if (wearing == null) Messages.send(viewer, "clazz.engrave.msg.removed", Text.ph("skill", skillName()));
                else Messages.send(viewer, "clazz.engrave.msg.worn", Text.ph("name", Text.mm(wearing.name())), Text.ph("skill", skillName()));
            }
            case PLACE -> deny("clazz.engrave.msg.place");
            case COMBAT -> deny("clazz.engrave.msg.combat");
            case GOLD -> deny("clazz.engrave.msg.need_gold");
            case RANK -> deny("clazz.engrave.msg.need_rank");
            case LOCKED -> deny("clazz.engrave.msg.locked");
            case SAME -> {
            }
            default -> deny("clazz.engrave.msg.cannot");
        }
        refresh();
    }

    private void deny(String key) {
        viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.6f, 0.6f));
        Messages.send(viewer, key);
    }
}
