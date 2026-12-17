package gg.resona.clazz.select;

import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.profile.CharacterSummary;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
import gg.resona.ui.menu.Menu;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Character selection ({@code menu.bg.character_select}): six alcoves (columns 1,2,3,5,6,7) with a
 * portrait (row 1) and a class socket (row 2) each. 45 leave, 49 play, 53 delete.
 */
final class CharacterSelectMenu extends Menu {

    static final int[] ALCOVES = {1, 2, 3, 5, 6, 7};
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd").withZone(ZoneId.systemDefault());

    private final SelectController ctl;
    private final SelectController.Flow flow;

    CharacterSelectMenu(Player viewer, SelectController ctl, SelectController.Flow flow) {
        super(viewer, 6);
        this.ctl = ctl;
        this.flow = flow;
    }

    @Override
    protected Component title() {
        return Menu.title("menu.bg.character_select", Messages.get("clazz.select.title"));
    }

    private int unlocked() {
        PlayerSession s = ctl.plugin().sessions().get(viewer);
        int max = Math.min(ALCOVES.length, ctl.plugin().profiles().maxSlots());
        return s == null ? 0 : Math.min(max, s.account().unlockedSlots());
    }

    private Optional<CharacterSummary> at(int slot) {
        return flow.characters.stream().filter(c -> c.slot() == slot).findFirst();
    }

    @Override
    protected void render() {
        int unlocked = unlocked();
        int shown = Math.min(ALCOVES.length, ctl.plugin().profiles().maxSlots());
        for (int i = 0; i < shown; i++) {
            int col = ALCOVES[i];
            int slot = i;
            if (i >= unlocked) {
                set(9 + col, Button.display(ItemBuilder.of(Material.PAPER).model("gui/slot_locked")
                        .name(Messages.item("clazz.select.locked.name"))
                        .lore(Messages.item("clazz.select.locked.lore")).hideVanillaTooltip().menuItem().build()));
                continue;
            }
            Optional<CharacterSummary> c = at(slot);
            if (c.isEmpty()) {
                set(9 + col, Button.of(ItemBuilder.of(Material.PAPER).model(PackModels.pick("gui/character_create", "gui/feature/character"))
                        .name(Messages.item("clazz.select.empty.name", Text.ph("n", slot + 1)))
                        .lore(Messages.item("clazz.select.empty.lore")).hideVanillaTooltip().menuItem().build(),
                        ctx -> ctl.startCreation(viewer, slot)));
                continue;
            }
            CharacterSummary ch = c.get();
            ClassDef def = ctl.classes().find(ch.classId()).orElse(null);
            boolean selected = flow.selected == slot;
            set(9 + col, Button.of(portrait(ch, def, selected), ctx -> {
                if (flow.selected == slot && (ctx.click().isLeftClick() || ctx.click().isRightClick())) {
                    ctl.play(viewer, slot);
                    return;
                }
                flow.selected = slot;
                refresh();
            }));
            set(18 + col, Button.of(socket(ch, def, selected), ctx -> {
                flow.selected = slot;
                refresh();
            }));
        }

        set(45, Button.of(ItemBuilder.of(Material.PAPER).model("gui/back")
                .name(Messages.item("clazz.select.quit.name"))
                .lore(Messages.item("clazz.select.quit.lore")).hideVanillaTooltip().menuItem().build(),
                ctx -> viewer.kick(Messages.get("clazz.select.quit.kick"))));

        Optional<CharacterSummary> sel = flow.selected < 0 ? Optional.empty() : at(flow.selected);
        if (sel.isPresent()) {
            CharacterSummary ch = sel.get();
            Component name = className(ch.classId());
            set(49, Button.of(ItemBuilder.of(Material.PAPER).model("gui/confirm")
                    .name(Messages.item("clazz.select.play.name"))
                    .lore(Messages.item("clazz.select.play.lore", Text.ph("class", name), Text.ph("level", ch.level())))
                    .glint(true).hideVanillaTooltip().menuItem().build(), ctx -> ctl.play(viewer, ch.slot())));
            set(53, Button.of(ItemBuilder.of(Material.PAPER).model("gui/cancel")
                    .name(Messages.item("clazz.select.delete.name"))
                    .lore(Messages.item("clazz.select.delete.lore", Text.ph("class", name), Text.ph("level", ch.level())))
                    .hideVanillaTooltip().menuItem().build(), ctx -> ctl.startDeletion(viewer, ch)));
        } else {
            set(49, Button.display(ItemBuilder.of(Material.PAPER).model("gui/info")
                    .name(Messages.item("clazz.select.none.name"))
                    .lore(Messages.item("clazz.select.none.lore")).hideVanillaTooltip().menuItem().build()));
        }
    }

    private Component className(String classId) {
        return ctl.classes().find(classId)
                .map(d -> Text.mm(d.name()).color(Text.color(d.color())))
                .orElse(Component.text(classId));
    }

    private ItemStack portrait(CharacterSummary ch, ClassDef def, boolean selected) {
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(viewer.getPlayerProfile()));
        Component cls = className(ch.classId());
        ItemBuilder b = ItemBuilder.of(head)
                .name(Messages.item("clazz.select.character.name", Text.ph("class", cls), Text.ph("level", ch.level())))
                .lore(Messages.item("clazz.select.character.level", Text.ph("level", ch.level())));
        if (ch.paragon() > 0) b.lore(Messages.item("clazz.select.character.paragon", Text.ph("paragon", ch.paragon())));
        b.lore(Messages.item("clazz.select.character.playtime", Text.ph("time", Formats.duration(ch.playtimeSeconds()))));
        if (ch.lastPlayed() > 0) {
            b.lore(Messages.item("clazz.select.character.last_played", Text.ph("date", DATE.format(Instant.ofEpochMilli(ch.lastPlayed())))));
        }
        if (def != null) {
            b.blankLine().lore(Messages.item("clazz.select.character.epithet", Text.ph("epithet", Text.mm(def.epithet()))));
        }
        b.blankLine().lore(Messages.item(selected ? "clazz.select.character.hint_play" : "clazz.select.character.hint_select"));
        return b.glint(selected).hideVanillaTooltip().menuItem().build();
    }

    private ItemStack socket(CharacterSummary ch, ClassDef def, boolean selected) {
        ItemBuilder b = ItemBuilder.of(Material.PAPER).model(def != null ? def.buttonModel() : "gui/info")
                .name(Messages.item("clazz.select.socket.name", Text.ph("class", className(ch.classId()))));
        if (def != null) {
            b.lore(Messages.item("clazz.select.socket.role", Text.ph("role", Text.mm(def.role()))));
            b.lore(Messages.item("clazz.select.socket.stat", Text.ph("stat", Messages.get("stat." + def.mainStat().id()))));
        }
        return b.glint(selected).hideVanillaTooltip().menuItem().build();
    }

    @Override
    protected void onClose() {
        ctl.menuClosed(viewer);
    }
}
