package gg.resona.npc.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.economy.BankService;
import gg.resona.economy.MailService;
import gg.resona.economy.MarketService;
import gg.resona.economy.ShopService;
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
        economy(plugin, hooks);
        if (items != null) {
            hooks.builtinAction("equipment", (p, ctx, args, back) -> {
                if (plugin.sessions().active(p) == null) return false;
                items.openEquipment(p);
                return true;
            });
        }
    }

    /**
     * Bridges to the economy module's menus ({@code shop id:<shop>}, {@code bank [shared: true]}, {@code market},
     * {@code mail}). Replaced as soon as the economy module registers its own hook under the same name.
     */
    private static void economy(ResonaPlugin plugin, Hooks hooks) {
        ShopService shops = plugin.services().find(ShopService.class).orElse(null);
        BankService bank = plugin.services().find(BankService.class).orElse(null);
        MarketService market = plugin.services().find(MarketService.class).orElse(null);
        MailService mail = plugin.services().find(MailService.class).orElse(null);
        if (shops != null) {
            hooks.fallbackAction("shop", new ActionHook() {
                @Override
                public boolean open(Player p, NpcContext ctx, Map<String, String> args, Runnable back) {
                    String id = args.get("id");
                    return id != null && shops.open(p, id);
                }

                @Override
                public String validate(Map<String, String> args) {
                    return args.get("id") == null ? "shop needs id: <shop id>" : null;
                }

                @Override
                public Component unavailable(Player p, Map<String, String> args) {
                    String id = args.get("id");
                    return id == null || shops.shop(id).isEmpty() ? Messages.item("npc.req.unavailable") : null;
                }
            });
        }
        if (bank != null) {
            hooks.fallbackAction("bank", (p, ctx, args, back) -> {
                if (plugin.sessions().active(p) == null) return false;
                bank.open(p, Boolean.parseBoolean(args.getOrDefault("shared", "false")));
                return true;
            });
        }
        if (market != null) {
            hooks.fallbackAction("market", (p, ctx, args, back) -> {
                if (plugin.sessions().active(p) == null) return false;
                market.open(p);
                return true;
            });
        }
        if (mail != null) {
            hooks.fallbackAction("mail", (p, ctx, args, back) -> {
                if (plugin.sessions().active(p) == null) return false;
                mail.open(p);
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
            return classes.openSpecChange(p);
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
            ConfirmScreen.builder(p)
                    .frame(Screen.Frame.INVENTORY)
                    .title(Messages.get("npc.trainer.reset_title"))
                    .icon(Art.icon("gui/feature/skills", Messages.item("npc.trainer.reset_title"), List.of()))
                    .heading(Messages.get("npc.trainer.reset_heading", Text.ph("points", skills.spentPoints(s))))
                    .body(Messages.get(affordable ? "npc.trainer.reset_body" : "npc.trainer.reset_body_short",
                            Text.ph("cost", Formats.integer(cost)), Text.ph("gold", Formats.integer(gold))))
                    .note(Messages.get("npc.trainer.reset_note"))
                    .confirm(Messages.get("npc.trainer.reset_confirm"), affordable ? Art.Style.DANGER : Art.Style.DISABLED, pl -> {
                        PlayerSession cur = plugin.sessions().active(pl);
                        if (cur == null || cur.character().id() != s.character().id()) return;
                        switch (skills.reset(cur, true)) {
                            case OK -> Messages.send(pl, "npc.trainer.reset_done", Text.ph("cost", Formats.integer(cost)));
                            case NOT_ENOUGH_GOLD -> Messages.send(pl, "npc.trainer.reset_gold", Text.ph("cost", Formats.integer(cost)));
                            case NOTHING_TO_RESET -> Messages.send(pl, "npc.trainer.reset_nothing");
                        }
                        back.run();
                    })
                    .cancel(Messages.get("ui.screen.cancel"), pl -> back.run())
                    .build().show();
            return true;
        }
    }
}
