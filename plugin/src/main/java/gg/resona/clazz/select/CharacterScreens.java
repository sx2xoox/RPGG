package gg.resona.clazz.select;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.WeaponType;
import gg.resona.profile.CharacterSummary;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.ScreenService;
import gg.resona.ui.screen.TextInputScreen;
import gg.resona.ui.screen.text.Josa;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Character creation (class list → class detail with weapon choice → confirmation) and deletion
 * (warning → typed class name on the anvil) on the RESONA screen framework ({@code gg.resona.ui.screen}).
 * Escape always lands on a defined screen: detail → list → selection menu; confirmations → their
 * previous screen. Every entry point re-checks that the player is still in limbo.
 */
final class CharacterScreens {

    private final SelectController ctl;

    CharacterScreens(SelectController ctl) {
        this.ctl = ctl;
    }

    SelectController ctl() {
        return ctl;
    }

    private boolean enter(Player p) {
        if (!p.isOnline() || !ctl.inLimbo(p.getUniqueId())) return false;
        ctl.flow(p).screen = SelectController.Screen.SCREEN;
        return true;
    }

    // ------------------------------------------------------------------ shared formatting

    static Component name(ClassDef c) {
        return Text.mm(c.name()).color(Text.color(c.color()));
    }

    static String plainName(ClassDef c) {
        return Text.plain(Text.mm(c.name()));
    }

    static String stars(int difficulty) {
        int d = Math.clamp(difficulty, 1, 3);
        return "★".repeat(d) + "☆".repeat(3 - d);
    }

    static Component joinLines(List<String> mini) {
        return Text.mm(String.join(" ", mini));
    }

    /** GUI-only icon of a weapon family (the kit weapon's model). */
    ItemStack weaponIcon(WeaponFamily w, Component name, List<Component> lore) {
        String model = ctl.plugin().services().get(ItemService.class).def(w.kitItem()).map(ItemDef::model).orElse(Art.OPTION_MODEL);
        return Art.icon(model == null || model.isBlank() ? Art.OPTION_MODEL : model, name, lore);
    }

    private static ItemStack emblem(ClassDef c) {
        return Art.icon(c.buttonModel(), name(c), List.of());
    }

    // ------------------------------------------------------------------ navigation

    void backToSelect(Player p) {
        if (ctl.inLimbo(p.getUniqueId())) ctl.openMenu(p);
    }

    /** A screen was closed by something else than the player (teleport, death...): back to the menu. */
    void interrupted(Player p) {
        if (!p.isOnline() || !ctl.inLimbo(p.getUniqueId())) return;
        if (ctl.flow(p).screen == SelectController.Screen.SCREEN) ctl.openMenu(p);
    }

    /** Closes any screen of this flow (character loaded, module shutdown). */
    void close(Player p) {
        ScreenService screens = ctl.plugin().services().get(ScreenService.class);
        Object cur = screens.current(p);
        if (cur instanceof Screen || cur instanceof TextInputScreen) {
            screens.close(p);
        }
    }

    // ------------------------------------------------------------------ creation

    void list(Player p, int slot, int page) {
        if (!enter(p)) return;
        new ClassListScreen(p, this, slot, page).show();
    }

    void detail(Player p, int slot, int index, WeaponType weapon) {
        if (!enter(p)) return;
        if (ctl.classes().playable().isEmpty()) {
            ctl.openMenu(p);
            return;
        }
        new ClassDetailScreen(p, this, slot, index, weapon).show();
    }

    void confirm(Player p, int slot, int index, WeaponType weapon) {
        if (!enter(p)) return;
        List<ClassDef> classes = ctl.classes().playable();
        if (classes.isEmpty()) {
            ctl.openMenu(p);
            return;
        }
        ClassDef c = classes.get(Math.floorMod(index, classes.size()));
        WeaponFamily fam = c.weapon(weapon);
        Component body = fam == null ? Component.empty()
                : Messages.get("clazz.create.confirm.summary", Text.ph("summary", Text.mm(fam.summary())));
        ConfirmScreen.builder(p)
                .frame(Screen.Frame.FULL)
                .title(Messages.get("clazz.create.confirm.title"))
                .medallion(Art.crest(c.id(), Art.CrestAt.MEDAL), false,
                        List.of(Messages.get("clazz.create.list.epithet", Text.ph("epithet", Text.mm(c.epithet())))))
                .heading(Messages.get("clazz.create.confirm.body", Text.ph("class", name(c)),
                        Text.ph("weapon", Messages.get(weapon.langKey()))))
                .body(body)
                .note(Messages.get("clazz.create.confirm.note"))
                .confirm(Messages.get("clazz.create.confirm.accept"), Art.Style.PRIMARY, pl -> {
                    if (ctl.inLimbo(pl.getUniqueId())) ctl.create(pl, slot, c.id(), weapon);
                })
                .cancel(Messages.get("clazz.create.confirm.back"), pl -> detail(pl, slot, index, weapon))
                .build()
                .show();
    }

    // ------------------------------------------------------------------ deletion

    void deleteConfirm(Player p, CharacterSummary ch) {
        if (!enter(p)) return;
        ClassDef c = ctl.classes().find(ch.classId()).orElse(null);
        if (c == null) {
            ctl.openMenu(p);
            return;
        }
        ConfirmScreen.builder(p)
                .frame(Screen.Frame.FULL)
                .title(Messages.get("clazz.delete.title"))
                .medallion(Art.crest(c.id(), Art.CrestAt.MEDAL), true, List.of())
                .heading(Messages.get("clazz.delete.summary", Text.ph("class", name(c)), Text.ph("level", ch.level()),
                        Text.ph("time", Formats.duration(ch.playtimeSeconds()))))
                .note(Messages.get("clazz.delete.warning"))
                .confirm(Messages.get("clazz.delete.continue"), Art.Style.DANGER, pl -> deleteTyped(pl, ch))
                .cancel(Messages.get("clazz.delete.cancel"), this::backToSelect)
                .build()
                .show();
    }

    private void deleteTyped(Player p, CharacterSummary ch) {
        if (!enter(p)) return;
        ClassDef c = ctl.classes().find(ch.classId()).orElse(null);
        if (c == null) {
            ctl.openMenu(p);
            return;
        }
        String expected = plainName(c);
        Component prompt = Component.join(JoinConfiguration.newlines(),
                Messages.get("clazz.delete.type_prompt", Text.ph("class", name(c)), Text.ph("eul", Josa.object(expected))),
                Component.empty(),
                Messages.get("clazz.delete.type_target", Text.ph("class", name(c)), Text.ph("level", ch.level())));
        TextInputScreen.builder(p)
                .title(Messages.get("clazz.delete.title"))
                .label(Messages.get("clazz.delete.type_label", Text.ph("class", name(c))))
                .prompt(prompt)
                .subject(emblem(c))
                .validator(typed -> typed.isEmpty() ? Messages.get("clazz.delete.type_empty")
                        : typed.equals(expected) ? null : Messages.get("clazz.delete.type_mismatch"))
                .confirmLabel(Messages.get("clazz.delete.final"))
                .cancelLabel(Messages.get("clazz.delete.cancel"))
                .onSubmit((pl, typed) -> delete(pl, ch, c))
                .onCancel(this::backToSelect)
                .build()
                .show();
    }

    private void delete(Player p, CharacterSummary ch, ClassDef c) {
        if (!ctl.inLimbo(p.getUniqueId())) return;
        SelectController.Flow f = ctl.flow(p);
        f.screen = SelectController.Screen.LOADING;
        ctl.plugin().profiles().deleteCharacter(p, ch.id(), ok -> {
            if (!p.isOnline()) return;
            Messages.send(p, ok ? "clazz.delete.done" : "clazz.delete.failed", Text.ph("class", name(c)), Text.ph("level", ch.level()));
            if (ok && f.selected == ch.slot()) f.selected = -1;
            ctl.refreshAndOpen(p);
        });
    }
}
