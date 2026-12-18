package gg.resona.tutorial.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.menu.TutorialScreens;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.runtime.TutorialRuntime;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Player command {@code /튜토리얼} (alias {@code /tutorial}):
 * <pre>
 * (none)          menu: current step, step list, tips, toggles, attributes, skip
 * 안내             what the current step asks for (the "다시 보기" chat button)
 * 단계             step list
 * 시작             first dialog (when not started)
 * 건너뛰기          skip confirmation
 * 능력치           attribute screen
 * 장비             equipment window (growth step)
 * 도움말 [tip]      tip list / a seen tip again
 * </pre>
 * Admin command {@code /rpgtutorial} (alias {@code /rtut}, permission {@code resona.admin}):
 * <pre>
 * status &lt;player&gt;            state, step, objectives, rewards, tips
 * start &lt;player&gt;             start now (plays the intro)
 * offer &lt;player&gt;             show the first dialog
 * step &lt;player&gt; &lt;step&gt;       jump to a step
 * complete &lt;player&gt;          finish as completed (all rewards)
 * skip &lt;player&gt;              finish as skipped (on-skip rewards)
 * reset &lt;player&gt;             back to not started (claimed rewards and seen tips stay)
 * tip &lt;player&gt; &lt;tip&gt;         show a tip
 * validate                   content issues of tutorial_stops / tutorial_tips and the plan
 * </pre>
 */
public final class TutorialCommands {

    private final ResonaPlugin plugin;
    private final TutorialRuntime rt;
    private final TutorialScreens screens;

    public TutorialCommands(ResonaPlugin plugin, TutorialRuntime rt, TutorialScreens screens) {
        this.plugin = plugin;
        this.rt = rt;
        this.screens = screens;
    }

    public void register(CommandRegistry registry) {
        SuggestionProvider<CommandSourceStack> seenTips = (ctx, b) -> {
            Player p = executor(ctx.getSource());
            PlayerSession s = rt.session(p);
            TutorialData d = s == null ? null : rt.peek(s);
            String rem = b.getRemainingLowerCase();
            for (TipDef t : rt.allTips()) if (d != null && d.tips.contains(t.id()) && t.id().startsWith(rem)) b.suggest(t.id());
            return b.buildFuture();
        };
        LiteralCommandNode<CommandSourceStack> player = Commands.literal("튜토리얼")
                .executes(ctx -> withPlayer(ctx, screens::menu))
                .then(Commands.literal("안내").executes(ctx -> withPlayer(ctx, screens::stepDetail)))
                .then(Commands.literal("단계").executes(ctx -> withPlayer(ctx, screens::steps)))
                .then(Commands.literal("시작").executes(ctx -> withPlayer(ctx, this::start)))
                .then(Commands.literal("건너뛰기").executes(ctx -> withPlayer(ctx, this::skip)))
                .then(Commands.literal("능력치").executes(ctx -> withPlayer(ctx, p -> {
                    if (rt.hooks().attributes() == null) send(p, "tutorial.cmd.unavailable");
                    else screens.attributes(p, null);
                })))
                .then(Commands.literal("장비").executes(ctx -> withPlayer(ctx, screens::openEquipment)))
                .then(Commands.literal("도움말").executes(ctx -> withPlayer(ctx, screens::tips))
                        .then(Commands.argument("tip", StringArgumentType.word()).suggests(seenTips)
                                .executes(ctx -> withPlayer(ctx, p -> tip(p, StringArgumentType.getString(ctx, "tip"))))))
                .build();
        registry.register(player, "튜토리얼 단계·도움말", "tutorial");

        SuggestionProvider<CommandSourceStack> steps = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (TutorialPlan.Step s : rt.machine().plan().steps()) if (s.id().id().startsWith(rem)) b.suggest(s.id().id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> tips = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (TipDef t : rt.allTips()) if (t.id().startsWith(rem)) b.suggest(t.id());
            return b.buildFuture();
        };
        LiteralCommandNode<CommandSourceStack> admin = Commands.literal("rpgtutorial")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("status").then(target(this::status)))
                .then(Commands.literal("start").then(target((src, p) -> result(src, rt.begin(p, true), p))))
                .then(Commands.literal("offer").then(target((src, p) -> {
                    PlayerSession s = rt.session(p);
                    boolean ok = s != null && rt.peek(s).status() == Status.NONE;
                    if (ok) rt.offer(p);
                    result(src, ok, p);
                })))
                .then(Commands.literal("step").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("step", StringArgumentType.word()).suggests(steps).executes(this::step))))
                .then(Commands.literal("complete").then(target((src, p) -> result(src, rt.forceComplete(p), p))))
                .then(Commands.literal("skip").then(target((src, p) -> result(src, rt.skip(p), p))))
                .then(Commands.literal("reset").then(target((src, p) -> {
                    rt.reset(p);
                    result(src, rt.session(p) != null, p);
                })))
                .then(Commands.literal("tip").then(Commands.argument("player", ArgumentTypes.player())
                        .then(Commands.argument("tip", StringArgumentType.word()).suggests(tips).executes(this::adminTip))))
                .then(Commands.literal("validate").executes(this::validate))
                .build();
        registry.register(admin, "RESONA 튜토리얼 관리", "rtut");
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static Player executor(CommandSourceStack src) {
        return src.getExecutor() instanceof Player ex ? ex : src.getSender() instanceof Player snd ? snd : null;
    }

    private int withPlayer(CommandContext<CommandSourceStack> ctx, Consumer<Player> action) {
        Player p = executor(ctx.getSource());
        if (p == null) {
            send(ctx.getSource().getSender(), "tutorial.cmd.players_only");
            return 0;
        }
        if (rt.session(p) == null) {
            send(p, "tutorial.cmd.no_character");
            return 0;
        }
        action.accept(p);
        return 1;
    }

    // ------------------------------------------------------------------ player

    private void start(Player p) {
        PlayerSession s = rt.session(p);
        Status st = rt.peek(s).status();
        if (st == Status.NONE) screens.offer(p);
        else if (st == Status.ACTIVE) screens.stepDetail(p);
        else send(p, "tutorial.cmd.already_finished");
    }

    private void skip(Player p) {
        if (rt.peek(rt.session(p)).status().finished()) {
            send(p, "tutorial.cmd.already_finished");
            return;
        }
        screens.skipConfirm(p, null);
    }

    private void tip(Player p, String id) {
        TipDef t = rt.allTips().stream().filter(x -> x.id().equals(id.toLowerCase(Locale.ROOT))).findFirst().orElse(null);
        if (t == null || !rt.peek(rt.session(p)).tips.contains(t.id())) {
            send(p, "tutorial.cmd.tip_unknown");
            return;
        }
        screens.tipDetail(p, t, null);
    }

    // ------------------------------------------------------------------ admin

    private com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, PlayerSelectorArgumentResolver> target(
            BiConsumer<CommandSender, Player> action) {
        return Commands.argument("player", ArgumentTypes.player()).executes(ctx -> {
            List<Player> targets = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
            for (Player p : targets) action.accept(ctx.getSource().getSender(), p);
            return targets.size();
        });
    }

    private static void result(CommandSender to, boolean ok, Player p) {
        send(to, ok ? "tutorial.admin.done" : "tutorial.admin.no_change", Text.ph("player", p.getName()));
    }

    private void status(CommandSender to, Player p) {
        PlayerSession s = rt.session(p);
        if (s == null) {
            send(to, "tutorial.admin.no_character", Text.ph("player", p.getName()));
            return;
        }
        TutorialData d = rt.peek(s);
        String step = d.step == null ? "-" : d.step.id();
        send(to, "tutorial.admin.status", Text.ph("player", p.getName()), Text.ph("status", d.status().name().toLowerCase(Locale.ROOT)),
                Text.ph("step", step), Text.ph("eligible", String.valueOf(d.eligible)), Text.ph("offers", d.offers));
        if (d.status() == Status.ACTIVE) {
            for (var o : rt.machine().objectives(d)) {
                send(to, "tutorial.admin.objective", Text.ph("id", o.id()), Text.ph("count", rt.machine().count(d, o)),
                        Text.ph("required", o.required()), Text.ph("done", String.valueOf(d.done.contains(o.id()))));
            }
        }
        send(to, "tutorial.admin.lists", Text.ph("rewards", d.rewards.isEmpty() ? "-" : String.join(", ", d.rewards)),
                Text.ph("tips", d.tips.isEmpty() ? "-" : String.join(", ", d.tips)));
    }

    private int step(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        StepId step = StepId.parse(StringArgumentType.getString(ctx, "step")).orElse(null);
        if (step == null || rt.machine().plan().step(step).isEmpty()) {
            send(to, "tutorial.admin.unknown_step");
            return 0;
        }
        List<Player> targets = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        for (Player p : targets) result(to, !rt.jump(p, step).isEmpty(), p);
        return targets.size();
    }

    private int adminTip(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender to = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, "tip");
        List<Player> targets = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        for (Player p : targets) {
            if (!rt.showTip(p, id)) {
                send(to, "tutorial.admin.unknown_tip");
                return 0;
            }
            result(to, true, p);
        }
        return targets.size();
    }

    private int validate(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        ContentIssues issues = plugin.content().issues();
        int errors = 0;
        int warnings = 0;
        for (ContentIssues.Issue i : issues.all()) {
            if (!i.where().startsWith("tutorial")) continue;
            if (i.severity() == ContentIssues.Severity.ERROR) errors++;
            else warnings++;
            to.sendMessage(Text.mm("<c:muted>" + Text.escape(i.toString()) + "</c:muted>"));
        }
        send(to, "tutorial.admin.validate", Text.ph("stops", rt.stops().size()), Text.ph("tips", rt.tipDefs().size()),
                Text.ph("steps", rt.machine().plan().size()), Text.ph("objectives",
                        rt.machine().plan().steps().stream().mapToInt(st -> st.objectives().size()).sum()),
                Text.ph("errors", errors), Text.ph("warnings", warnings));
        plugin.getLogger().info("Tutorial validate: " + rt.stops().size() + " stops, " + rt.tipDefs().size() + " tips, "
                + rt.machine().plan().size() + " steps, " + errors + " errors, " + warnings + " warnings");
        return 1;
    }
}
