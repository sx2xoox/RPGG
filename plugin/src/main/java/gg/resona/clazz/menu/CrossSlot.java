package gg.resona.clazz.menu;

import gg.resona.clazz.SkillService;
import gg.resona.clazz.build.CrossMenu;
import gg.resona.clazz.build.EngravingDef;
import gg.resona.clazz.build.EngravingService;
import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.text.LoreWrap;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.ClickContext;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Skill menu pieces of the build layer: the crossing socket (slot 43) and the engraving line of skill icons. */
final class CrossSlot {

    enum Click { NONE, OPENED, PICK, UNPICK }

    private CrossSlot() {
    }

    static ItemStack icon(PlayerSession s, SkillService skills, String picked) {
        EngravingService b = skills.builds();
        int unlock = b.config().cross().unlockLevel();
        if (s.level() < unlock) {
            return ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/slot_locked", null))
                    .name(Messages.item("clazz.menu.cross.name"))
                    .lore(Messages.item("clazz.menu.cross.lore"))
                    .lore(Messages.item("clazz.cross.slot.locked", Text.ph("level", unlock)))
                    .hideVanillaTooltip().menuItem().build();
        }
        String id = b.crossSkill(s);
        SkillDef d = id == null ? null : skills.skill(id).orElse(null);
        if (d == null) {
            return ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/cross_socket", null))
                    .name(Messages.item("clazz.cross.slot.empty"))
                    .lore(Messages.item("clazz.menu.cross.lore"))
                    .lore(Messages.item("clazz.cross.slot.hint_open"))
                    .hideVanillaTooltip().menuItem().build();
        }
        int rank = b.crossRank(s);
        Material mat = Material.matchMaterial(d.material());
        ItemBuilder ib = ItemBuilder.of(mat == null || !mat.isItem() ? Material.PAPER : mat).model(PackModels.pick(d.icon(), null))
                .name(Messages.item("clazz.cross.slot.name", Text.ph("name", Text.mm(d.name())), Text.ph("rank", rank)));
        b.classDef(d.classId()).ifPresent(c -> ib.lore(Messages.item("clazz.cross.slot.from", Text.ph("class", Text.mm(c.name())))));
        ib.blankLine();
        ib.lore(LoreWrap.wrapAll(skills.describe(s, d, rank, false)));
        ib.blankLine();
        boolean isPicked = d.id().equals(picked);
        ib.lore(Messages.item(isPicked ? "clazz.menu.skill.picked" : "clazz.menu.skill.hint_pick"));
        ib.lore(Messages.item("clazz.cross.slot.hint_change"));
        return ib.glint(isPicked).hideVanillaTooltip().menuItem().build();
    }

    static Click click(ClickContext ctx, PlayerSession s, SkillService skills, String picked, Runnable reopen) {
        EngravingService b = skills.builds();
        Player p = s.player();
        if (s.level() < b.config().cross().unlockLevel()) {
            p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.PLAYER, 0.6f, 0.6f));
            Messages.send(p, "clazz.cross.msg.level");
            return Click.NONE;
        }
        String id = b.crossSkill(s);
        if (id == null || ctx.shift()) {
            new CrossMenu(p, s, skills, b, reopen).open();
            return Click.OPENED;
        }
        return id.equals(picked) ? Click.UNPICK : Click.PICK;
    }

    /** "각인: …" line (or how to open the engraving screen) under a learned skill. */
    static List<Component> engraveLines(PlayerSession s, SkillService skills, SkillDef def) {
        EngravingService b = skills.builds();
        List<Component> out = new ArrayList<>();
        List<EngravingDef> list = b.engravings(def.id());
        if (list.isEmpty()) return out;
        EngravingDef worn = b.shown(s, b.worn(s, def.id()));
        int unlocked = 0;
        for (EngravingDef e : list) if (b.unlocked(s, e)) unlocked++;
        if (worn != null) out.add(Messages.item("clazz.engrave.line.worn", Text.ph("name", Text.mm(worn.name()))));
        out.add(Messages.item("clazz.engrave.line.hint", Text.ph("have", unlocked), Text.ph("total", list.size())));
        return out;
    }
}
