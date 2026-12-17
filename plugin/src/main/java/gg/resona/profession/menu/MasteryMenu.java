package gg.resona.profession.menu;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profession.model.PerkDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.progress.ProfessionData;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.menu.Button;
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

/**
 * Mastery choices of one profession ({@code menu.bg.profession_mastery}, fallback {@code menu.bg.generic_6}): one row
 * per milestone 25/50/75/100 with the marker at column 1 and the two options at columns 3 and 5; 45 back, 49 info,
 * 53 help. Choosing is free; changing a choice costs gold ({@code mastery.reset-gold}).
 */
public final class MasteryMenu extends Menu {

    static final int MARKER = 1, OPTION_A = 3, OPTION_B = 5;
    static final int BACK = 45, INFO = 49, HELP = 53;

    private final MenuContext ctx;
    private final Profession profession;
    private final Runnable back;

    public MasteryMenu(MenuContext ctx, Player viewer, Profession profession, Runnable back) {
        super(viewer, 6);
        this.ctx = ctx;
        this.profession = profession;
        this.back = back;
    }

    @Override
    protected Component title() {
        return Menu.title(Ui.background("menu.bg.profession_mastery", "menu.bg.generic_6"),
                Messages.get("profession.mastery.title", Text.ph("profession", Ui.profession(profession))));
    }

    @Override
    protected void render() {
        PlayerSession s = ctx.plugin().sessions().active(viewer);
        if (s == null) return;
        ProfessionDef def = ctx.view().get().profession(profession);
        if (def == null) return;
        ProfessionData.Entry e = ctx.progress().data(s).entry(profession);
        int row = 0;
        for (int m : ProfessionDef.MILESTONES) {
            int base = row * 9;
            boolean reached = e.level >= m;
            String chosen = e.perks.get(String.valueOf(m));
            List<Component> markerLore = new ArrayList<>();
            markerLore.add(Ui.line(reached ? (chosen == null ? "profession.mastery.marker.ready" : "profession.mastery.marker.done")
                    : "profession.mastery.marker.locked", Text.ph("milestone", m), Text.ph("level", e.level)));
            if (chosen != null) markerLore.add(Ui.line("profession.mastery.marker.reset", Text.ph("cost", Formats.integer(ctx.config().get().mastery().resetCost(m)))));
            set(base + MARKER, Button.display(Ui.icon(reached ? "gui/toggle_on" : "gui/slot_locked", reached ? Material.EXPERIENCE_BOTTLE : Material.GRAY_DYE,
                    Ui.line("profession.mastery.marker.name", Text.ph("milestone", m)), markerLore, reached && chosen == null)));
            List<PerkDef> options = def.perksAt(m);
            for (int i = 0; i < options.size() && i < 2; i++) {
                PerkDef perk = options.get(i);
                int slot = base + (i == 0 ? OPTION_A : OPTION_B);
                set(slot, Button.of(option(perk, reached, chosen), c -> pick(s, m, perk, reached, chosen)));
            }
            row++;
        }
        set(BACK, Button.of(Ui.icon("gui/back", Material.ARROW, Ui.line("profession.ui.back"), List.of()), c -> {
            if (back != null) back.run();
            else viewer.closeInventory();
        }));
        set(INFO, Button.display(Ui.icon(def.icon(), def.fallback(), Text.noItalic(Messages.get("profession.menu.emblem",
                Text.ph("profession", Ui.profession(profession)), Text.ph("level", e.level))), Ui.lines("profession.mastery.info"))));
        set(HELP, Button.display(Ui.icon("gui/info", Material.WRITABLE_BOOK, Ui.line("profession.mastery.help.name"), Ui.lines("profession.mastery.help.lore"))));
    }

    private ItemStack option(PerkDef perk, boolean reached, String chosen) {
        boolean mine = perk.id().equals(chosen);
        List<Component> lore = new ArrayList<>();
        for (String d : perk.description()) lore.add(Text.item("<c:text>" + d + "</c:text>"));
        lore.add(Ui.line("profession.mastery.effect", Text.ph("effect", Messages.get("profession.perk_effect." + perk.effect().id(),
                Text.ph("value", Formats.percent(perk.value()))))));
        lore.add(Component.empty());
        String state;
        if (mine) state = "profession.mastery.state.chosen";
        else if (!reached) state = "profession.mastery.state.locked";
        else if (chosen == null) state = "profession.mastery.state.choose";
        else state = "profession.mastery.state.switch";
        lore.add(Ui.line(state, Text.ph("milestone", perk.milestone()),
                Text.ph("cost", Formats.integer(ctx.config().get().mastery().resetCost(perk.milestone())))));
        String model = mine ? "gui/confirm" : reached ? "gui/toggle_off" : "gui/slot_locked";
        Material fb = mine ? Material.ENCHANTED_BOOK : reached ? Material.BOOK : Material.GRAY_DYE;
        return Ui.icon(model, fb, Text.noItalic(Text.mm("<c:" + (mine ? "primary" : reached ? "text" : "dim") + ">"
                + Text.escape(perk.name()) + "</c:" + (mine ? "primary" : reached ? "text" : "dim") + ">")), lore, mine);
    }

    private void pick(PlayerSession s, int milestone, PerkDef perk, boolean reached, String chosen) {
        if (!reached || perk.id().equals(chosen)) {
            viewer.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.7f));
            return;
        }
        long cost = chosen == null ? 0 : ctx.config().get().mastery().resetCost(milestone);
        Component body = cost > 0
                ? Messages.get("profession.mastery.confirm.body_switch", Text.ph("cost", Formats.integer(cost)))
                : Messages.get("profession.mastery.confirm.body");
        ConfirmScreen.builder(viewer)
                .frame(Screen.Frame.INVENTORY)
                .title(Messages.get("profession.mastery.confirm.title"))
                .icon(Ui.icon("gui/confirm", Material.ENCHANTED_BOOK, Text.noItalic(Text.mm(Text.escape(perk.name()))), List.of()))
                .heading(Messages.get("profession.mastery.confirm.heading", Text.ph("perk", Text.mm(Text.escape(perk.name()))),
                        Text.ph("milestone", milestone)))
                .body(body)
                .confirm(Messages.get("profession.mastery.confirm.ok"), Art.Style.PRIMARY, p -> {
                    apply(p, milestone, perk, chosen, cost);
                    new MasteryMenu(ctx, p, profession, back).open();
                })
                .cancel(Messages.get("profession.ui.cancel"), p -> new MasteryMenu(ctx, p, profession, back).open())
                .build().show();
    }

    private void apply(Player p, int milestone, PerkDef perk, String expected, long cost) {
        PlayerSession s = ctx.plugin().sessions().active(p);
        if (s == null) return;
        ProfessionData.Entry e = ctx.progress().data(s).entry(profession);
        String key = String.valueOf(milestone);
        String now = e.perks.get(key);
        // the screen may be stale (second window, admin change): only apply what the player confirmed
        if (e.level < milestone || (now == null ? expected != null : !now.equals(expected))) {
            Messages.send(p, "profession.mastery.stale");
            return;
        }
        if (cost > 0) {
            if (ctx.wallet() == null || !ctx.wallet().withdraw(s, Currency.GOLD, cost, "profession:perk:" + profession.id())) {
                Messages.send(p, "profession.mastery.no_gold", Text.ph("cost", Formats.integer(cost)));
                p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.7f));
                return;
            }
        }
        e.perks.put(key, perk.id());
        Messages.send(p, "profession.mastery.chosen", Text.ph("perk", Text.mm(Text.escape(perk.name()))),
                Text.ph("profession", Ui.profession(profession)));
        p.playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.PLAYER, 0.5f, 1.4f));
    }
}
