package gg.resona.item.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.forge.EnhanceRules;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.Selection;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.SplittableRandom;

/**
 * Player commands of the forge ({@code /강화 /보석 /재련 /분해 /대장간}, toggled by {@code forge.player-commands};
 * {@code /잠금} is always available) and the admin subtree {@code /rpgitem forge ...}.
 */
public final class ForgeCommands {

    private final ForgeService forge;

    public ForgeCommands(ForgeService forge) {
        this.forge = forge;
    }

    /** {@code /강화}, {@code /보석}, {@code /재련}, {@code /분해}: opens the station with the held gear preselected.
     * All but salvage need a safe town. */
    public LiteralCommandNode<CommandSourceStack> station(String literal, ForgeTab tab) {
        return Commands.literal(literal)
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    Player p = (Player) ctx.getSource().getSender();
                    if (!forge.allowedHere(p, tab)) {
                        forge.denyOutsideTown(p);
                        return 0;
                    }
                    Selection held = tab == ForgeTab.SALVAGE ? null : forge.heldSelection(p);
                    forge.open(p, tab, null, held);
                    return 1;
                })
                .build();
    }

    /** {@code /잠금}: toggles the lock of the held gear. */
    public LiteralCommandNode<CommandSourceStack> lock() {
        return Commands.literal("잠금")
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    forge.toggleHeldLock((Player) ctx.getSource().getSender());
                    return 1;
                })
                .build();
    }

    /** {@code forge} child of {@code /rpgitem}: open a station for a player, enhancement cost simulation. */
    public LiteralCommandNode<CommandSourceStack> admin() {
        SuggestionProvider<CommandSourceStack> tabs = (ctx, b) -> {
            for (ForgeTab t : ForgeTab.values()) if (t.id().startsWith(b.getRemainingLowerCase())) b.suggest(t.id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> rarities = (ctx, b) -> {
            for (Rarity r : Rarity.VALUES) if (r.id().startsWith(b.getRemainingLowerCase())) b.suggest(r.id());
            return b.buildFuture();
        };
        return Commands.literal("forge")
                .then(Commands.literal("open")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("tab", StringArgumentType.word()).suggests(tabs)
                                        .executes(this::open))))
                .then(Commands.literal("sim")
                        .then(Commands.argument("ilvl", IntegerArgumentType.integer(1, ItemDef.MAX_ITEM_LEVEL))
                                .then(Commands.argument("rarity", StringArgumentType.word()).suggests(rarities)
                                        .executes(ctx -> sim(ctx, 0, EnhanceRules.MAX, true, false))
                                        .then(Commands.argument("from", IntegerArgumentType.integer(0, EnhanceRules.MAX - 1))
                                                .then(Commands.argument("to", IntegerArgumentType.integer(1, EnhanceRules.MAX))
                                                        .executes(ctx -> sim(ctx, IntegerArgumentType.getInteger(ctx, "from"),
                                                                IntegerArgumentType.getInteger(ctx, "to"), true, false))
                                                        .then(Commands.argument("protect", BoolArgumentType.bool())
                                                                .executes(ctx -> sim(ctx, IntegerArgumentType.getInteger(ctx, "from"),
                                                                        IntegerArgumentType.getInteger(ctx, "to"),
                                                                        BoolArgumentType.getBool(ctx, "protect"), false))
                                                                .then(Commands.argument("bless", BoolArgumentType.bool())
                                                                        .executes(ctx -> sim(ctx, IntegerArgumentType.getInteger(ctx, "from"),
                                                                                IntegerArgumentType.getInteger(ctx, "to"),
                                                                                BoolArgumentType.getBool(ctx, "protect"),
                                                                                BoolArgumentType.getBool(ctx, "bless"))))))))))
                .build();
    }

    private int open(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        Player target = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
        String raw = StringArgumentType.getString(ctx, "tab");
        ForgeTab tab = ForgeTab.parse(raw);
        if (tab == null) {
            sender.sendMessage(Messages.get("item.forge.cmd.unknown_tab", Text.ph("tab", raw)));
            return 0;
        }
        forge.open(target, tab, null, tab == ForgeTab.SALVAGE ? null : forge.heldSelection(target));
        sender.sendMessage(Messages.get("item.forge.cmd.opened", Text.ph("player", target.getName()), Text.ph("tab", Messages.get("item.forge.tab." + tab.id()))));
        return 1;
    }

    private int sim(CommandContext<CommandSourceStack> ctx, int from, int to, boolean protect, boolean bless) {
        CommandSender sender = ctx.getSource().getSender();
        int ilvl = IntegerArgumentType.getInteger(ctx, "ilvl");
        String raw = StringArgumentType.getString(ctx, "rarity");
        Rarity rarity = Rarity.parseOrNull(raw);
        if (rarity == null) {
            sender.sendMessage(Messages.get("item.cmd.unknown_rarity", Text.ph("rarity", raw)));
            return 0;
        }
        if (to <= from) {
            sender.sendMessage(Messages.get("item.forge.cmd.sim_range"));
            return 0;
        }
        int runs = 20_000;
        EnhanceRules.Simulation s = EnhanceRules.simulate(forge.config().enhance(), ilvl, rarity, from, to, protect, bless,
                runs, new SplittableRandom());
        sender.sendMessage(Messages.get("item.forge.cmd.sim", Text.ph("ilvl", ilvl), Text.ph("rarity", Messages.get(rarity.langKey())),
                Text.ph("from", from), Text.ph("to", to), Text.ph("runs", Formats.integer(runs)),
                Text.ph("attempts", Formats.decimal(s.attempts())), Text.ph("gold", Formats.integer(s.gold())),
                Text.ph("shards", Formats.integer(s.shards())), Text.ph("protections", Formats.decimal(s.protections())),
                Text.ph("blessings", Formats.decimal(s.blessings())),
                Text.ph("protect", Messages.get(protect ? "item.forge.cmd.yes" : "item.forge.cmd.no")),
                Text.ph("bless", Messages.get(bless ? "item.forge.cmd.yes" : "item.forge.cmd.no"))));
        return 1;
    }
}
