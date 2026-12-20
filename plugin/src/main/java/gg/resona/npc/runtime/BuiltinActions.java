package gg.resona.npc.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.ItemService;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.NpcContext;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.Screen;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Open targets implemented by the npc module on top of other modules' services: the smith's forge benches, the
 * class trainer's specialization change / skill reset / skill and talent menus, and the equipment screen.
 * Registered only when the owning service exists.
 */
public final class BuiltinActions {

    private BuiltinActions() {
    }

    public static void register(ResonaPlugin plugin, Hooks hooks) {
        ItemService items = plugin.services().find(ItemService.class).orElse(null);
        ForgeService forge = plugin.services().find(ForgeService.class).orElse(null);
        ClassService classes = plugin.services().find(ClassService.class).orElse(null);
        SkillService skills = plugin.services().find(SkillService.class).orElse(null);
        if (forge != null) hooks.builtinAction("forge", new Forge(forge));
        if (classes != null) {
            hooks.builtinAction("spec_change", new SpecChange(plugin, classes));
            hooks.builtinAction("talents", (p, ctx, args, back) -> classes.openTalentMenu(p, back));
        }
        if (skills != null) {
            hooks.builtinAction("skills", (p, ctx, args, back) -> {
                if (plugin.sessions().active(p) == null) return false;
                skills.openSkillMenu(p, back);
                return true;
            });
            hooks.builtinAction("skill_reset", new SkillReset(plugin, skills));
        }
        hooks.registry(ActionRegistry.of(plugin.services()));
        if (items != null) {
            hooks.builtinAction("equipment", (p, ctx, args, back) -> {
                if (plugin.sessions().active(p) == null) return false;
                items.openEquipment(p, back);
                return true;
            });
        }
    }

    /** {@code open: forge, tab: enhance | gems | reforge | salvage}. Enhance preselects the held gear. */
    private record Forge(ForgeService forge) implements ActionHook {
        @Override
        public boolean open(Player p, NpcContext ctx, Map<String, String> args, Runnable back) {
            ForgeTab tab = tab(args);
            if (tab == null) return false;
            if (tab == ForgeTab.ENHANCE) forge.open(p, tab, back, forge.heldSelection(p));
            else forge.open(p, tab, back);
            return true;
        }

        @Override
        public String validate(Map<String, String> args) {
            return tab(args) == null ? "tab must be enhance, gems, reforge or salvage" : null;
        }

        private static ForgeTab tab(Map<String, String> args) {
            String t = args.getOrDefault("tab", "enhance").toUpperCase(Locale.ROOT);
            try {
                return ForgeTab.valueOf(t);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    /** {@code open: spec_change}: the class module's specialization comparison in change mode. */
    private record SpecChange(ResonaPlugin plugin, ClassService classes) implements ActionHook {
        @Override
        public boolean open(Player p, NpcContext ctx, Map<String, String> args, Runnable back) {
            return classes.openSpecChange(p, back);
        }

        @Override
        public Component unavailable(Player p, Map<String, String> args) {
            PlayerSession s = plugin.sessions().active(p);
            if (s != null && s.level() < ClassDef.SPEC_LEVEL) {
                return Messages.item("npc.req.level", Text.ph("min", ClassDef.SPEC_LEVEL));
            }
            return null;
        }
    }

    /** {@code open: skill_reset}: confirm with the price, then refund every skill point. */
    private record SkillReset(ResonaPlugin plugin, SkillService skills) implements ActionHook {
        @Override
        public boolean open(Player p, NpcContext ctx, Map<String, String> args, Runnable back) {
            PlayerSession s = plugin.sessions().active(p);
            if (s == null) return false;
            if (skills.spentPoints(s) == 0) {
                Messages.send(p, "npc.trainer.reset_nothing");
                return false;
            }
            long cost = skills.resetCost(s);
            WalletService wallet = plugin.services().find(WalletService.class).orElse(null);
            long gold = wallet == null ? 0 : wallet.balance(s, Currency.GOLD);
            boolean affordable = gold >= cost;
            java.util.function.Consumer<Player> confirm = pl -> {
                PlayerSession cur = plugin.sessions().active(pl);
                if (cur == null || cur.character().id() != s.character().id()) return;
                switch (skills.reset(cur, true)) {
                    case OK -> Messages.send(pl, "npc.trainer.reset_done", Text.ph("cost", Formats.integer(cost)));
                    case NOT_ENOUGH_GOLD -> Messages.send(pl, "npc.trainer.reset_gold", Text.ph("cost", Formats.integer(cost)));
                    case NOTHING_TO_RESET -> Messages.send(pl, "npc.trainer.reset_nothing");
                }
                back.run();
            };
            Component body = Messages.get(affordable ? "npc.trainer.reset_body" : "npc.trainer.reset_body_short",
                    Text.ph("cost", Formats.integer(cost)), Text.ph("balance", Formats.integer(gold)));
            // HUD box: the trainer asks, cancel is preselected; the chest confirm screen where the box cannot draw
            gg.resona.npc.NpcService npcs = plugin.services().find(gg.resona.npc.NpcService.class).orElse(null);
            gg.resona.npc.model.NpcDef npc = npcs == null ? null : npcs.npc(ctx.npcId()).orElse(null);
            gg.resona.hud.dialogue.Scene.Builder scene = gg.resona.hud.dialogue.Scene.builder()
                    .speaker(npc != null ? Text.mm(npc.name()) : Messages.get("npc.trainer.reset_title"))
                    .place(npc != null ? Messages.get("npc.trainer.reset_title") : null)
                    .portrait(npc, null)
                    .text(Messages.get("npc.trainer.reset_heading", Text.ph("points", skills.spentPoints(s)))
                            .append(Component.newline()).append(body)
                            .append(Component.newline()).append(Messages.get("npc.trainer.reset_note")))
                    .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("npc.trainer.reset_confirm"), confirm)
                            .withDanger(true).withLocked(!affordable))
                    .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("ui.screen.cancel"), pl -> back.run()))
                    .initial(1);
            if (npcs != null && npcs.entity(ctx.npcId()) != null) scene.anchor(npcs.entity(ctx.npcId()), false);
            gg.resona.hud.dialogue.HudDialogues.present(p, scene.build(), () -> ConfirmScreen.builder(p)
                    .frame(Screen.Frame.INVENTORY)
                    .title(Messages.get("npc.trainer.reset_title"))
                    .icon(Art.icon("gui/feature/skills", Messages.item("npc.trainer.reset_title"), List.of()))
                    .heading(Messages.get("npc.trainer.reset_heading", Text.ph("points", skills.spentPoints(s))))
                    .body(body)
                    .note(Messages.get("npc.trainer.reset_note"))
                    .confirm(Messages.get("npc.trainer.reset_confirm"), affordable ? Art.Style.DANGER : Art.Style.DISABLED, confirm)
                    .cancel(Messages.get("ui.screen.cancel"), pl -> back.run())
                    .build().show());
            return true;
        }
    }
}
