package gg.resona.profession.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profession.ContentView;
import gg.resona.profession.ProfessionService;
import gg.resona.profession.buff.BuffController;
import gg.resona.profession.gather.GatherController;
import gg.resona.profession.gather.NodeIndex;
import gg.resona.profession.menu.Ui;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.progress.ProfessionData;
import gg.resona.profession.progress.Progress;
import gg.resona.profession.progress.XpCurve;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * {@code /rpgprof} (alias {@code rprof}, permission {@code resona.admin}): setlevel, addxp, info, perk reset, buff clear,
 * open, nodes rescan|info|near. Player command {@code /전문기술} ({@code professions}).
 */
public final class ProfessionCommand {

    private final ResonaPlugin plugin;
    private final ProfessionService service;
    private final Progress progress;
    private final GatherController gather;
    private final BuffController buffs;
    private final Supplier<ContentView> view;

    public ProfessionCommand(ResonaPlugin plugin, ProfessionService service, Progress progress, GatherController gather,
                             BuffController buffs, Supplier<ContentView> view) {
        this.plugin = plugin;
        this.service = service;
        this.progress = progress;
        this.gather = gather;
        this.buffs = buffs;
        this.view = view;
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static Player player(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    private static final SuggestionProvider<CommandSourceStack> PROFESSIONS = (ctx, b) -> {
        String rem = b.getRemainingLowerCase();
        for (Profession p : Profession.VALUES) if (p.id().startsWith(rem)) b.suggest(p.id());
        return b.buildFuture();
    };

    private RequiredArgumentBuilder<CommandSourceStack, String> profession() {
        return Commands.argument("profession", StringArgumentType.word()).suggests(PROFESSIONS);
    }

    public LiteralCommandNode<CommandSourceStack> player() {
        return Commands.literal("전문기술")
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    Player p = (Player) ctx.getSource().getSender();
                    if (!service.openOverview(p, null)) send(p, "profession.cmd.no_character");
                    return 1;
                })
                .build();
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        return Commands.literal("rpgprof")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("setlevel")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(profession()
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, XpCurve.MAX_LEVEL))
                                                .executes(this::setLevel)))))
                .then(Commands.literal("addxp")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(profession()
                                        .then(Commands.argument("amount", LongArgumentType.longArg(1, 100_000_000))
                                                .executes(this::addXp)))))
                .then(Commands.literal("info")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::info)))
                .then(Commands.literal("perk")
                        .then(Commands.literal("reset")
                                .then(Commands.argument("player", ArgumentTypes.player())
                                        .then(profession().executes(this::perkReset)))))
                .then(Commands.literal("buff")
                        .then(Commands.literal("clear")
                                .then(Commands.argument("player", ArgumentTypes.player()).executes(this::buffClear))))
                .then(Commands.literal("open")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(profession().executes(this::open))))
                .then(Commands.literal("nodes")
                        .then(Commands.literal("rescan").executes(ctx -> {
                            gather.scanner().rescanAll();
                            send(ctx.getSource().getSender(), "profession.admin.rescan", Text.ph("chunks", gather.scanner().pendingCount()));
                            return 1;
                        }))
                        .then(Commands.literal("info").executes(this::nodesInfo))
                        .then(Commands.literal("near").executes(this::nodesNear)))
                .build();
    }

    private Profession parse(CommandContext<CommandSourceStack> ctx) {
        String raw = StringArgumentType.getString(ctx, "profession");
        Profession p = Profession.parse(raw);
        if (p == null) send(ctx.getSource().getSender(), "profession.admin.unknown_profession", Text.ph("id", raw));
        return p;
    }

    private PlayerSession session(CommandContext<CommandSourceStack> ctx, Player target) {
        PlayerSession s = plugin.sessions().active(target);
        if (s == null) send(ctx.getSource().getSender(), "profession.admin.no_character", Text.ph("player", target.getName()));
        return s;
    }

    private int setLevel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        Profession p = parse(ctx);
        PlayerSession s = p == null ? null : session(ctx, target);
        if (s == null) return 0;
        int level = IntegerArgumentType.getInteger(ctx, "level");
        progress.setLevel(s, p, level);
        send(ctx.getSource().getSender(), "profession.admin.level_set", Text.ph("player", target.getName()),
                Text.ph("profession", Ui.profession(p)), Text.ph("level", level));
        return 1;
    }

    private int addXp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        Profession p = parse(ctx);
        PlayerSession s = p == null ? null : session(ctx, target);
        if (s == null) return 0;
        long amount = LongArgumentType.getLong(ctx, "amount");
        progress.add(s, p, amount);
        send(ctx.getSource().getSender(), "profession.admin.xp_added", Text.ph("player", target.getName()),
                Text.ph("profession", Ui.profession(p)), Text.ph("xp", amount), Text.ph("level", progress.level(s, p)));
        return 1;
    }

    private int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        PlayerSession s = session(ctx, target);
        if (s == null) return 0;
        CommandSender to = ctx.getSource().getSender();
        send(to, "profession.admin.info_header", Text.ph("player", target.getName()));
        ProfessionData data = progress.data(s);
        for (Profession p : Profession.VALUES) {
            ProfessionData.Entry e = data.entry(p);
            send(to, "profession.admin.info_line", Text.ph("profession", Ui.profession(p)), Text.ph("level", e.level),
                    Text.ph("xp", e.xp), Text.ph("next", XpCurve.toNext(e.level)), Text.ph("perks", String.join(", ", new TreeMap<>(e.perks).values())));
        }
        for (BuffController.ActiveBuff b : buffs.active(s)) {
            send(to, "profession.admin.info_buff", Text.ph("kind", b.kind().id()), Text.ph("item", b.def().id()),
                    Text.ph("seconds", b.remainingMs() / 1000));
        }
        return 1;
    }

    private int perkReset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        Profession p = parse(ctx);
        PlayerSession s = p == null ? null : session(ctx, target);
        if (s == null) return 0;
        progress.data(s).entry(p).perks.clear();
        send(ctx.getSource().getSender(), "profession.admin.perks_reset", Text.ph("player", target.getName()), Text.ph("profession", Ui.profession(p)));
        return 1;
    }

    private int buffClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        PlayerSession s = session(ctx, target);
        if (s == null) return 0;
        buffs.clear(s);
        send(ctx.getSource().getSender(), "profession.admin.buffs_cleared", Text.ph("player", target.getName()));
        return 1;
    }

    private int open(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = player(ctx);
        Profession p = parse(ctx);
        if (p == null || session(ctx, target) == null) return 0;
        boolean ok = p.crafting() ? service.openCrafting(target, p, target.getLocation(), null) : service.openMastery(target, p, null);
        return ok ? 1 : 0;
    }

    private int nodesInfo(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        ContentView v = view.get();
        Map<Profession, Integer> perProf = new TreeMap<>();
        for (NodeDef n : v.nodes()) perProf.merge(n.profession(), 1, Integer::sum);
        NodeIndex index = gather.index();
        send(to, "profession.admin.nodes_info", Text.ph("defs", v.nodes().size()), Text.ph("tables", v.fishTables().size()),
                Text.ph("chunks", index.chunkCount()), Text.ph("indexed", index.nodeCount()), Text.ph("pending", gather.scanner().pendingCount()),
                Text.ph("depleted", gather.depletion().size()), Text.ph("recipes", v.allRecipes().size()), Text.ph("buffs", v.buffs().size()));
        for (Map.Entry<Profession, Integer> e : perProf.entrySet()) {
            send(to, "profession.admin.nodes_line", Text.ph("profession", Ui.profession(e.getKey())), Text.ph("count", e.getValue()));
        }
        return 1;
    }

    private int nodesNear(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player p)) {
            send(ctx.getSource().getSender(), "profession.admin.players_only");
            return 0;
        }
        Block target = p.getTargetBlockExact(8);
        int found = 0;
        int r = 6;
        Block at = p.getLocation().getBlock();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    Block b = at.getRelative(dx, dy, dz);
                    NodeDef d = gather.identify(b);
                    if (d == null) continue;
                    if (++found <= 12) {
                        send(p, "profession.admin.near_line", Text.ph("node", d.id()), Text.ph("x", b.getX()), Text.ph("y", b.getY()), Text.ph("z", b.getZ()));
                    }
                }
            }
        }
        NodeDef looked = target == null ? null : gather.identify(target);
        send(p, "profession.admin.near_summary", Text.ph("count", found), Text.ph("target", looked == null ? "-" : looked.id()));
        return 1;
    }
}
