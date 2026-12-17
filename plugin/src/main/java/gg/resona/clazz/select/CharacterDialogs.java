package gg.resona.clazz.select;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.ItemBuilder;
import gg.resona.item.model.WeaponType;
import gg.resona.profile.CharacterSummary;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Character creation (class list → class detail with weapon choice → confirmation) and deletion
 * (summary → typed class-name confirmation) built on the Paper dialog API. Every dialog has explicit
 * back buttons; Escape is disabled so the player always lands on a defined screen.
 */
final class CharacterDialogs {

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1).lifetime(Duration.ofMinutes(20)).build();
    private static final int BODY_WIDTH = 300;

    private final SelectController ctl;

    CharacterDialogs(SelectController ctl) {
        this.ctl = ctl;
    }

    // ------------------------------------------------------------------ plumbing

    private int begin(Player p) {
        SelectController.Flow f = ctl.flow(p);
        f.screen = SelectController.Screen.DIALOG;
        return ++f.token;
    }

    /** A click action that only runs for this player, on the main thread, while this dialog is current. */
    private DialogAction act(Player p, int token, BiConsumer<Player, DialogResponseView> handler) {
        UUID id = p.getUniqueId();
        return DialogAction.customClick((view, audience) -> ctl.plugin().sync(() -> {
            Player pl = Bukkit.getPlayer(id);
            if (pl == null || !(audience instanceof Player who) || !who.getUniqueId().equals(id)) return;
            if (!ctl.inLimbo(id)) return;
            if (ctl.flow(pl).token != token) {
                ctl.openMenu(pl);
                return;
            }
            handler.accept(pl, view);
        }), ONCE);
    }

    private ActionButton button(String key, int width, DialogAction action, Component tooltip) {
        ActionButton.Builder b = ActionButton.builder(Messages.get(key)).width(width).action(action);
        if (tooltip != null) b.tooltip(tooltip);
        return b.build();
    }

    /** Navigation dialogs: the client waits for the next screen the server sends. */
    private static DialogBase base(Component title, List<DialogBody> body, List<DialogInput> inputs) {
        return base(title, body, inputs, DialogBase.DialogAfterAction.WAIT_FOR_RESPONSE);
    }

    /**
     * {@code CLOSE} for dialogs whose main button leaves the dialogs for the world: the client's
     * "waiting for server" screen is not closed by a clear-dialog packet, only replaced by a new screen.
     */
    private static DialogBase base(Component title, List<DialogBody> body, List<DialogInput> inputs,
                                   DialogBase.DialogAfterAction after) {
        return DialogBase.builder(title)
                .externalTitle(title)
                .canCloseWithEscape(false)
                .pause(false)
                .afterAction(after)
                .body(body)
                .inputs(inputs)
                .build();
    }

    private static void show(Player p, DialogBase base, DialogType type) {
        p.showDialog(Dialog.create(f -> f.empty().base(base).type(type)));
    }

    private static Component name(ClassDef c) {
        return Text.mm(c.name()).color(Text.color(c.color()));
    }

    private static String plainName(ClassDef c) {
        return Text.plain(Text.mm(c.name()));
    }

    private static ItemStack emblem(ClassDef c) {
        return ItemBuilder.of(Material.PAPER).model(c.buttonModel()).name(name(c)).hideTooltip().build();
    }

    private static Component lines(List<String> mini) {
        return Text.mm(String.join("<newline>", mini));
    }

    private static String stars(int difficulty) {
        return "★".repeat(Math.clamp(difficulty, 1, 3)) + "☆".repeat(3 - Math.clamp(difficulty, 1, 3));
    }

    // ------------------------------------------------------------------ creation

    void classList(Player p, int slot) {
        int token = begin(p);
        List<ClassDef> classes = ctl.classes().playable();
        List<ActionButton> buttons = new ArrayList<>();
        for (int i = 0; i < classes.size(); i++) {
            ClassDef c = classes.get(i);
            int index = i;
            Component tooltip = Messages.get("clazz.create.list.tooltip",
                    Text.ph("epithet", Text.mm(c.epithet())), Text.ph("role", Text.mm(c.role())),
                    Text.ph("difficulty", stars(c.difficulty())), Text.ph("stat", Messages.get("stat." + c.mainStat().id())));
            buttons.add(ActionButton.builder(Messages.get("clazz.create.list.button", Text.ph("class", name(c)),
                            Text.ph("epithet", Text.mm(c.epithet()))))
                    .tooltip(tooltip).width(150)
                    .action(act(p, token, (pl, v) -> classDetail(pl, slot, index, null))).build());
        }
        ActionButton back = button("clazz.dialog.back_to_select", 200, act(p, token, (pl, v) -> ctl.openMenu(pl)), null);
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.plainMessage(Messages.get("clazz.create.list.intro", Text.ph("n", slot + 1)), BODY_WIDTH));
        for (ClassDef c : classes) {
            body.add(DialogBody.item(emblem(c)).showDecorations(false).showTooltip(false)
                    .description(DialogBody.plainMessage(Messages.get("clazz.create.list.entry",
                            Text.ph("class", name(c)), Text.ph("epithet", Text.mm(c.epithet())), Text.ph("role", Text.mm(c.role())),
                            Text.ph("difficulty", stars(c.difficulty())), Text.ph("stat", Messages.get("stat." + c.mainStat().id()))),
                            260)).build());
        }
        DialogBase base = base(Messages.get("clazz.create.list.title"), body, List.of());
        show(p, base, DialogType.multiAction(buttons).exitAction(back).columns(2).build());
    }

    void classDetail(Player p, int slot, int index, WeaponType preselect) {
        List<ClassDef> classes = ctl.classes().playable();
        if (classes.isEmpty()) {
            ctl.openMenu(p);
            return;
        }
        int i = Math.floorMod(index, classes.size());
        ClassDef c = classes.get(i);
        int token = begin(p);

        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.item(emblem(c))
                .description(DialogBody.plainMessage(Messages.get("clazz.create.detail.heading",
                        Text.ph("class", name(c)), Text.ph("epithet", Text.mm(c.epithet()))), 260))
                .showDecorations(false).showTooltip(false).build());
        body.add(DialogBody.plainMessage(lines(c.description()), BODY_WIDTH));
        body.add(DialogBody.plainMessage(Messages.get("clazz.create.detail.facts",
                Text.ph("role", Text.mm(c.role())),
                Text.ph("difficulty", stars(c.difficulty())),
                Text.ph("main", Messages.get("stat." + c.mainStat().id())),
                Text.ph("secondary", Messages.get("stat." + c.secondaryStat().id())),
                Text.ph("armor", Messages.get(c.armor().langKey()))), BODY_WIDTH));
        List<Component> weaponLines = new ArrayList<>();
        for (WeaponFamily w : c.weapons().values()) {
            weaponLines.add(Messages.get("clazz.create.detail.weapon", Text.ph("weapon", Messages.get(w.type().langKey())),
                    Text.ph("summary", Text.mm(w.summary()))));
        }
        body.add(DialogBody.plainMessage(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), weaponLines), BODY_WIDTH));
        if (!c.specs().isEmpty()) {
            List<Component> specLines = new ArrayList<>();
            for (SpecDef sp : c.specs().values()) {
                specLines.add(Messages.get("clazz.create.detail.spec", Text.ph("spec", Text.mm(sp.name())), Text.ph("role", Text.mm(sp.role()))));
            }
            body.add(DialogBody.plainMessage(Messages.get("clazz.create.detail.specs", Text.ph("level", ClassDef.SPEC_LEVEL),
                    Text.ph("list", Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Messages.get("clazz.create.detail.spec_sep")), specLines))),
                    BODY_WIDTH));
        }

        List<SingleOptionDialogInput.OptionEntry> options = new ArrayList<>();
        WeaponType initial = preselect != null && c.weapons().containsKey(preselect) ? preselect : c.defaultWeapon().type();
        for (WeaponFamily w : c.weapons().values()) {
            options.add(SingleOptionDialogInput.OptionEntry.create(w.type().id(), Messages.get(w.type().langKey()), w.type() == initial));
        }
        DialogInput weaponInput = DialogInput.singleOption("weapon", Messages.get("clazz.create.detail.weapon_label"), options)
                .width(200).build();

        ClassDef prev = classes.get(Math.floorMod(i - 1, classes.size()));
        ClassDef next = classes.get(Math.floorMod(i + 1, classes.size()));
        List<ActionButton> buttons = List.of(
                ActionButton.builder(Messages.get("clazz.create.detail.prev", Text.ph("class", name(prev)))).width(100)
                        .action(act(p, token, (pl, v) -> classDetail(pl, slot, i - 1, null))).build(),
                ActionButton.builder(Messages.get("clazz.create.detail.choose")).width(100)
                        .action(act(p, token, (pl, v) -> confirm(pl, slot, i, weapon(c, v)))).build(),
                ActionButton.builder(Messages.get("clazz.create.detail.next", Text.ph("class", name(next)))).width(100)
                        .action(act(p, token, (pl, v) -> classDetail(pl, slot, i + 1, null))).build());
        ActionButton back = button("clazz.dialog.back_to_list", 200, act(p, token, (pl, v) -> classList(pl, slot)), null);
        DialogBase base = base(Messages.get("clazz.create.detail.title", Text.ph("class", name(c))), body, List.of(weaponInput));
        show(p, base, DialogType.multiAction(buttons).exitAction(back).columns(3).build());
    }

    private static WeaponType weapon(ClassDef c, DialogResponseView v) {
        String raw = v == null ? null : v.getText("weapon");
        if (raw != null) {
            for (WeaponType t : c.weapons().keySet()) if (t.id().equals(raw)) return t;
        }
        return c.defaultWeapon().type();
    }

    private void confirm(Player p, int slot, int index, WeaponType weapon) {
        List<ClassDef> classes = ctl.classes().playable();
        ClassDef c = classes.get(Math.floorMod(index, classes.size()));
        int token = begin(p);
        WeaponFamily fam = c.weapon(weapon);
        DialogBase base = base(Messages.get("clazz.create.confirm.title"),
                List.of(DialogBody.item(emblem(c)).showDecorations(false).showTooltip(false)
                                .description(DialogBody.plainMessage(Messages.get("clazz.create.confirm.body",
                                        Text.ph("class", name(c)), Text.ph("weapon", Messages.get(weapon.langKey()))), 260)).build(),
                        DialogBody.plainMessage(Messages.get("clazz.create.confirm.note",
                                Text.ph("summary", fam == null ? Component.empty() : Text.mm(fam.summary()))), BODY_WIDTH)),
                List.of(), DialogBase.DialogAfterAction.CLOSE);
        ActionButton yes = button("clazz.create.confirm.accept", 150, act(p, token, (pl, v) -> ctl.create(pl, slot, c.id(), weapon)), null);
        ActionButton no = button("clazz.create.confirm.back", 150, act(p, token, (pl, v) -> classDetail(pl, slot, index, weapon)), null);
        show(p, base, DialogType.confirmation(yes, no));
    }

    // ------------------------------------------------------------------ deletion

    void deleteConfirm(Player p, CharacterSummary ch) {
        ClassDef c = ctl.classes().find(ch.classId()).orElse(null);
        if (c == null) {
            ctl.openMenu(p);
            return;
        }
        int token = begin(p);
        List<DialogBody> body = List.of(
                DialogBody.item(emblem(c)).showDecorations(false).showTooltip(false)
                        .description(DialogBody.plainMessage(Messages.get("clazz.delete.summary", Text.ph("class", name(c)),
                                Text.ph("level", ch.level()), Text.ph("time", Formats.duration(ch.playtimeSeconds()))), 260)).build(),
                DialogBody.plainMessage(Messages.get("clazz.delete.warning"), BODY_WIDTH));
        ActionButton yes = button("clazz.delete.continue", 150, act(p, token, (pl, v) -> deleteTyped(pl, ch, false)), null);
        ActionButton no = button("clazz.delete.cancel", 150, act(p, token, (pl, v) -> ctl.openMenu(pl)), null);
        show(p, base(Messages.get("clazz.delete.title"), body, List.of()), DialogType.confirmation(yes, no));
    }

    private void deleteTyped(Player p, CharacterSummary ch, boolean mismatch) {
        ClassDef c = ctl.classes().find(ch.classId()).orElse(null);
        if (c == null) {
            ctl.openMenu(p);
            return;
        }
        int token = begin(p);
        String expected = plainName(c);
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.plainMessage(Messages.get("clazz.delete.type_prompt", Text.ph("class", name(c)),
                Text.ph("level", ch.level())), BODY_WIDTH));
        if (mismatch) body.add(DialogBody.plainMessage(Messages.get("clazz.delete.type_mismatch"), BODY_WIDTH));
        DialogInput input = DialogInput.text("confirm", Messages.get("clazz.delete.type_label", Text.ph("class", name(c))))
                .width(200).maxLength(24).build();
        ActionButton yes = button("clazz.delete.final", 150, act(p, token, (pl, v) -> {
            String typed = v == null ? null : v.getText("confirm");
            if (typed == null || !typed.strip().equals(expected)) {
                deleteTyped(pl, ch, true);
                return;
            }
            SelectController.Flow f = ctl.flow(pl);
            f.screen = SelectController.Screen.LOADING;
            pl.closeDialog();
            ctl.plugin().profiles().deleteCharacter(pl, ch.id(), ok -> {
                if (!pl.isOnline()) return;
                Messages.send(pl, ok ? "clazz.delete.done" : "clazz.delete.failed", Text.ph("class", name(c)), Text.ph("level", ch.level()));
                if (ok && f.selected == ch.slot()) f.selected = -1;
                ctl.refreshAndOpen(pl);
            });
        }), null);
        ActionButton no = button("clazz.delete.cancel", 150, act(p, token, (pl, v) -> ctl.openMenu(pl)), null);
        show(p, base(Messages.get("clazz.delete.title"), body, List.of(input)), DialogType.confirmation(yes, no));
    }
}
