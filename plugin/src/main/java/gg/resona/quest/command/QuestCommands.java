package gg.resona.quest.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.QuestService;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.menu.BountyBoardScreen;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestText;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Supplier;

/**
 * Player command {@code /퀘스트} (aliases {@code /quest}, {@code /journal}, {@code /일지}): opens the journal.
 *
 * <p>Admin command {@code /rpgquest} (alias {@code /rquest}), permission {@code resona.admin}:
 * <pre>
 * list &lt;player&gt;                       accepted and finished quests of a character
 * info &lt;quest&gt;                        definition summary
 * accept &lt;player&gt; &lt;quest&gt; [force]    accept (force skips requirements)
 * advance &lt;player&gt; &lt;quest&gt;           finish the current stage
 * complete &lt;player&gt; &lt;quest&gt;          finish every stage and hand it in (first reward choice)
 * abandon &lt;player&gt; &lt;quest&gt;           drop it
 * reset &lt;player&gt; &lt;quest|all&gt;         forget it (or everything)
 * bounty &lt;player&gt; show|reroll|reset    bounty boards
 * board &lt;player&gt; / journal &lt;player&gt;   open the screens for a player
 * validate                            check quest content against the loaded world
 * </pre>
 */
public final class QuestCommands {

    private final QuestEngine engine;
    private final QuestText text;
    private final QuestService service;
    private final BountyBoardScreen.Factory boards;
    private final Supplier<ContentIssues> validate;

    public QuestCommands(QuestEngine engine, QuestText text, QuestService service, BountyBoardScreen.Factory boards,
                         Supplier<ContentIssues> validate) {
        this.engine = engine;
        this.text = text;
        this.service = service;
        this.boards = boards;
        this.validate = validate;
    }

    public void register(CommandRegistry registry) {
        registry.register(Commands.literal("퀘스트").executes(this::journal).build(), "퀘스트 일지 열기", "quest", "journal", "일지");
        registry.register(admin(), "RESONA 퀘스트 관리 명령", "rquest");
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private int journal(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        if (!(s instanceof Player p)) {
            send(s, "quest.cmd.players_only");
            return 0;
        }
        service.openJournal(p);
        return 1;
    }

    private LiteralCommandNode<CommandSourceStack> admin() {
        SuggestionProvider<CommandSourceStack> ids = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String id : engine.all().keySet()) if (id.startsWith(rem)) b.suggest(id);
            return b.buildFuture();
        };
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("rpgquest")
                .requires(src -> src.getSender().hasPermission("resona.admin"));
        root.then(Commands.literal("list").then(Commands.argument("player", ArgumentTypes.player()).executes(this::list)));
        root.then(Commands.literal("info").then(Commands.argument("quest", StringArgumentType.word()).suggests(ids).executes(this::info)));
        root.then(Commands.literal("accept").then(Commands.argument("player", ArgumentTypes.player())
                .then(Commands.argument("quest", StringArgumentType.word()).suggests(ids).executes(ctx -> accept(ctx, false))
                        .then(Commands.literal("force").executes(ctx -> accept(ctx, true))))));
        root.then(Commands.literal("advance").then(Commands.argument("player", ArgumentTypes.player())
                .then(Commands.argument("quest", StringArgumentType.word()).suggests(ids).executes(this::advance))));
        root.then(Commands.literal("complete").then(Commands.argument("player", ArgumentTypes.player())
                .then(Commands.argument("quest", StringArgumentType.word()).suggests(ids).executes(this::complete))));
        root.then(Commands.literal("abandon").then(Commands.argument("player", ArgumentTypes.player())
                .then(Commands.argument("quest", StringArgumentType.word()).suggests(ids).executes(this::abandon))));
        root.then(Commands.literal("reset").then(Commands.argument("player", ArgumentTypes.player())
                .then(Commands.literal("all").executes(this::resetAll))
                .then(Commands.argument("quest", StringArgumentType.word()).suggests(ids).executes(this::reset))));
        root.then(Commands.literal("bounty").then(Commands.argument("player", ArgumentTypes.player())
                .then(Commands.literal("show").executes(this::bountyShow))
                .then(Commands.literal("reroll").executes(this::bountyReroll))
                .then(Commands.literal("reset").executes(this::bountyReset))));
        root.then(Commands.literal("board").then(Commands.argument("player", ArgumentTypes.player()).executes(this::board)));
        root.then(Commands.literal("journal").then(Commands.argument("player", ArgumentTypes.player()).executes(this::openJournal)));
        root.then(Commands.literal("validate").executes(this::validate));
        return root.build();
    }

    private record Target(Player player, PlayerSession session) {
    }

    private Target target(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<Player> list = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        CommandSender to = ctx.getSource().getSender();
        if (list.isEmpty()) {
            send(to, "quest.cmd.no_player");
            return null;
        }
        Player p = list.getFirst();
        PlayerSession s = engine.session(p);
        if (s == null) {
            send(to, "quest.cmd.no_character", Text.ph("player", p.getName()));
            return null;
        }
        return new Target(p, s);
    }

    private QuestDef quest(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "quest");
        QuestDef d = engine.def(id).orElse(null);
        if (d == null) send(ctx.getSource().getSender(), "quest.cmd.unknown", Text.ph("id", id));
        return d;
    }

    private int list(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        if (t == null) return 0;
        CommandSender to = ctx.getSource().getSender();
        QuestData data = engine.peek(t.session());
        send(to, "quest.cmd.list_head", Text.ph("player", t.player().getName()), Text.ph("active", data.active.size()),
                Text.ph("completed", data.completed.size()));
        for (ActiveQuest a : data.active.values()) {
            QuestDef d = engine.def(a.quest).orElse(null);
            String state = d == null ? "?" : Progression.ready(d, a) ? "ready" : "stage " + (a.stage + 1) + "/" + d.stages().size() + " " + a.progress;
            send(to, "quest.cmd.list_line", Text.ph("id", a.quest), Text.ph("state", state),
                    Text.ph("tracked", data.tracked.contains(a.quest) ? "*" : ""));
        }
        return 1;
    }

    private int info(CommandContext<CommandSourceStack> ctx) {
        QuestDef d = quest(ctx);
        if (d == null) return 0;
        CommandSender to = ctx.getSource().getSender();
        send(to, "quest.cmd.info", Text.ph("id", d.id()), Text.ph("type", d.type().id()), Text.ph("title", text.plainTitle(d)),
                Text.ph("level", d.level()), Text.ph("giver", d.giver() == null ? "-" : d.giver()),
                Text.ph("turnin", d.turnIn() == null ? "-" : d.turnIn()), Text.ph("stages", d.stages().size()),
                Text.ph("requires", String.join(", ", d.requires().quests())));
        return 1;
    }

    private int accept(CommandContext<CommandSourceStack> ctx, boolean force) throws CommandSyntaxException {
        Target t = target(ctx);
        QuestDef d = quest(ctx);
        if (t == null || d == null) return 0;
        QuestEngine.AcceptResult r = engine.accept(t.session(), d, force);
        send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", d.id()), Text.ph("result", r.name()));
        return r.ok() ? 1 : 0;
    }

    private int advance(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        QuestDef d = quest(ctx);
        if (t == null || d == null) return 0;
        boolean ok = engine.forceStage(t.session(), d.id());
        send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", d.id()), Text.ph("result", ok ? "OK" : "NOT_ACTIVE"));
        return ok ? 1 : 0;
    }

    private int complete(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        QuestDef d = quest(ctx);
        if (t == null || d == null) return 0;
        PlayerSession s = t.session();
        if (engine.active(s, d.id()) == null) {
            QuestEngine.AcceptResult r = engine.accept(s, d, true);
            if (!r.ok()) {
                send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", d.id()), Text.ph("result", r.name()));
                return 0;
            }
        }
        for (int i = 0; i <= d.stages().size() && engine.active(s, d.id()) != null && !engine.ready(s, d.id()); i++) {
            engine.forceStage(s, d.id());
        }
        QuestEngine.TurnInResult r = engine.active(s, d.id()) == null ? QuestEngine.TurnInResult.OK
                : engine.turnIn(s, d.id(), null, d.rewards().choice().isEmpty() ? null : engine.choices(s, d).getFirst());
        send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", d.id()), Text.ph("result", r.name()));
        return r.ok() ? 1 : 0;
    }

    private int abandon(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        QuestDef d = quest(ctx);
        if (t == null || d == null) return 0;
        boolean ok = engine.abandon(t.session(), d.id(), true);
        send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", d.id()), Text.ph("result", ok ? "OK" : "NOT_ACTIVE"));
        return ok ? 1 : 0;
    }

    private int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        String id = StringArgumentType.getString(ctx, "quest");
        if (t == null) return 0;
        boolean ok = engine.reset(t.session(), id);
        send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", id), Text.ph("result", ok ? "OK" : "NOTHING"));
        return 1;
    }

    private int resetAll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        if (t == null) return 0;
        engine.resetAll(t.session());
        send(ctx.getSource().getSender(), "quest.cmd.reset_all", Text.ph("player", t.player().getName()));
        return 1;
    }

    private int bountyShow(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        if (t == null) return 0;
        engine.refreshBoards(t.session());
        QuestData data = engine.peek(t.session());
        CommandSender to = ctx.getSource().getSender();
        send(to, "quest.cmd.bounty", Text.ph("kind", "daily"), Text.ph("board", BountyBoardScreen.describe(data.daily)));
        send(to, "quest.cmd.bounty", Text.ph("kind", "weekly"), Text.ph("board", BountyBoardScreen.describe(data.weekly)));
        return 1;
    }

    private int bountyReroll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        if (t == null) return 0;
        var r = engine.boards().reroll(t.session(), QuestType.DAILY_BOUNTY);
        send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", "bounty"), Text.ph("result", r.name()));
        return 1;
    }

    private int bountyReset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        if (t == null) return 0;
        engine.boards().reset(t.session());
        send(ctx.getSource().getSender(), "quest.cmd.result", Text.ph("id", "bounty"), Text.ph("result", "OK"));
        return 1;
    }

    private int board(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        if (t == null) return 0;
        boards.open(t.player(), QuestType.DAILY_BOUNTY, null);
        return 1;
    }

    private int openJournal(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Target t = target(ctx);
        if (t == null) return 0;
        service.openJournal(t.player());
        return 1;
    }

    private int validate(CommandContext<CommandSourceStack> ctx) {
        ContentIssues issues = validate.get();
        CommandSender to = ctx.getSource().getSender();
        long errors = issues.errorCount();
        long warnings = issues.all().size() - errors;
        send(to, "quest.cmd.validate", Text.ph("quests", engine.quests().size()), Text.ph("bounties", engine.bounties().size()),
                Text.ph("errors", errors), Text.ph("warnings", warnings));
        int shown = 0;
        for (ContentIssues.Issue i : issues.all()) {
            if (shown++ >= 20) break;
            send(to, i.severity() == ContentIssues.Severity.ERROR ? "quest.cmd.issue_error" : "quest.cmd.issue_warn",
                    Text.ph("text", i.toString()));
        }
        return errors == 0 ? 1 : 0;
    }
}
