package gg.resona.hud.dialogue;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import gg.resona.ResonaPlugin;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.npc.model.NpcDef;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /대화설정} (player settings) and {@code /rpgdialogue} (admin).
 * <pre>
 * /대화설정                               current settings with clickable toggles
 * /대화설정 속도 느림|보통|빠름|즉시
 * /대화설정 방식 화면|채팅|상자             HUD box (chat lines without the pack) / chat lines / chest screen
 * /대화설정 채팅모으기 | 마우스안내 | 글자소리   toggles
 *
 * /rpgdialogue preview &lt;player&gt; &lt;scene&gt; [npc]   scene = npc|long|confirm|card|many|noportrait
 * /rpgdialogue unlock &lt;player&gt;                   end the box and force the movement lock off
 * /rpgdialogue info                              open boxes, why the box is unavailable
 * /rpgdialogue debug on|off                      open / close / input log lines until the next restart
 * </pre>
 */
final class DialogueCommands {

    private final ResonaPlugin plugin;
    private final HudDialogueService svc;

    DialogueCommands(ResonaPlugin plugin, HudDialogueService svc) {
        this.plugin = plugin;
        this.svc = svc;
    }

    void register(CommandRegistry registry) {
        registry.register(player().build(), "대화 표시 설정");
        registry.register(admin().build(), "HUD 대화창 관리 명령");
    }

    // ------------------------------------------------------------------ player

    private LiteralArgumentBuilder<CommandSourceStack> player() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("대화설정").executes(this::overview);
        LiteralArgumentBuilder<CommandSourceStack> speed = Commands.literal("속도");
        speed.then(Commands.literal("느림").executes(c -> set(c, st -> st.textSpeed = DialogueSettings.Speed.SLOW)));
        speed.then(Commands.literal("보통").executes(c -> set(c, st -> st.textSpeed = DialogueSettings.Speed.NORMAL)));
        speed.then(Commands.literal("빠름").executes(c -> set(c, st -> st.textSpeed = DialogueSettings.Speed.FAST)));
        speed.then(Commands.literal("즉시").executes(c -> set(c, st -> st.textSpeed = DialogueSettings.Speed.INSTANT)));
        root.then(speed);
        LiteralArgumentBuilder<CommandSourceStack> mode = Commands.literal("방식");
        mode.then(Commands.literal("화면").executes(c -> set(c, st -> st.mode = DialogueSettings.Mode.HUD)));
        mode.then(Commands.literal("채팅").executes(c -> set(c, st -> st.mode = DialogueSettings.Mode.CHAT)));
        mode.then(Commands.literal("상자").executes(c -> set(c, st -> st.mode = DialogueSettings.Mode.SCREEN)));
        root.then(mode);
        root.then(Commands.literal("채팅모으기").executes(c -> set(c, st -> st.holdChat = !st.holdChat)));
        root.then(Commands.literal("마우스안내").executes(c -> set(c, st -> st.mouseHints = !st.mouseHints)));
        root.then(Commands.literal("글자소리").executes(c -> set(c, st -> st.tickSound = !st.tickSound)));
        return root;
    }

    private int set(CommandContext<CommandSourceStack> ctx, java.util.function.Consumer<DialogueSettings> change) {
        if (!(self(ctx) instanceof Player p)) {
            Messages.send(ctx.getSource().getSender(), "hud.cmd.players_only");
            return 0;
        }
        DialogueSettings st = svc.settings(p).copy();
        change.accept(st);
        svc.saveSettings(p, st);
        return overview(ctx);
    }

    private int overview(CommandContext<CommandSourceStack> ctx) {
        if (!(self(ctx) instanceof Player p)) {
            Messages.send(ctx.getSource().getSender(), "hud.cmd.players_only");
            return 0;
        }
        DialogueSettings st = svc.settings(p);
        p.sendMessage(Messages.get("hud.dialogue.settings.head"));
        p.sendMessage(Messages.get("hud.dialogue.settings.speed", Text.ph("value", Messages.get(valueKey("speed_", st.speed())))));
        p.sendMessage(Messages.get("hud.dialogue.settings.mode", Text.ph("value", Messages.get(valueKey("mode_", st.modeOrDefault())))));
        p.sendMessage(Messages.get("hud.dialogue.settings.hold_chat", Text.ph("value", onOff(st.holdChat))));
        p.sendMessage(Messages.get("hud.dialogue.settings.mouse_hints", Text.ph("value", onOff(st.mouseHints))));
        p.sendMessage(Messages.get("hud.dialogue.settings.tick_sound", Text.ph("value", onOff(st.tickSound))));
        return Command.SINGLE_SUCCESS;
    }

    private static Component onOff(boolean on) {
        return Messages.get(on ? "hud.dialogue.settings.on" : "hud.dialogue.settings.off");
    }

    // ------------------------------------------------------------------ admin

    private LiteralArgumentBuilder<CommandSourceStack> admin() {
        return Commands.literal("rpgdialogue")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("preview")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("scene", StringArgumentType.word())
                                        .suggests((c, b) -> {
                                            for (String s : List.of("npc", "long", "confirm", "card", "many", "noportrait")) b.suggest(s);
                                            return b.buildFuture();
                                        })
                                        .executes(c -> preview(c, null))
                                        .then(Commands.argument("npc", StringArgumentType.word())
                                                .executes(c -> preview(c, StringArgumentType.getString(c, "npc")))))))
                .then(Commands.literal("unlock")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::unlock)))
                .then(Commands.literal("close")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(c -> {
                            for (Player p : players(c)) svc.close(p, "admin");
                            return Command.SINGLE_SUCCESS;
                        })))
                .then(Commands.literal("debug")
                        .then(Commands.literal("on").executes(c -> debug(c, true)))
                        .then(Commands.literal("off").executes(c -> debug(c, false))))
                .then(Commands.literal("info").executes(this::info));
    }

    private static List<Player> players(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
    }

    private int unlock(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        for (Player p : players(ctx)) {
            svc.unlock(p);
            Messages.send(ctx.getSource().getSender(), "hud.dialogue.admin.unlocked", Text.ph("player", p.getName()));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int debug(CommandContext<CommandSourceStack> ctx, boolean on) {
        svc.debugLog(on);
        ctx.getSource().getSender().sendMessage(Component.text("[hud-dialogue] debug log " + (on ? "on" : "off")));
        return Command.SINGLE_SUCCESS;
    }

    private int info(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        String why = svc.unavailableReason();
        to.sendMessage(Messages.get("hud.dialogue.admin.state", Text.ph("state", why == null ? "ready" : "chat/screen only: " + why),
                Text.ph("enabled", String.valueOf(svc.config().enabled))));
        for (String line : svc.describe()) to.sendMessage(Component.text(line));
        return Command.SINGLE_SUCCESS;
    }

    private int preview(CommandContext<CommandSourceStack> ctx, String npcArg) throws CommandSyntaxException {
        String scene = StringArgumentType.getString(ctx, "scene");
        for (Player p : players(ctx)) {
            svc.close(p, "admin");
            NpcService npcs = plugin.services().find(NpcService.class).orElse(null);
            NpcDef npc = npcs == null || npcArg == null ? null : npcs.npc(npcArg).orElse(null);
            Entity ent = npc == null || npcs == null ? null : npcs.entity(npc.id());
            if (scene.equals("npc")) {
                DialogueService ds = plugin.services().find(DialogueService.class).orElse(null);
                if (ds == null || npcArg == null || !ds.open(p, npcArg)) {
                    Messages.send(ctx.getSource().getSender(), "hud.dialogue.admin.no_scene", Text.ph("scene", scene));
                }
                continue;
            }
            Scene.Builder b = Scene.builder().speaker(npc == null ? Messages.get("hud.dialogue.preview.speaker") : Text.mm(npc.name()))
                    .place(Messages.get("hud.dialogue.preview.place"));
            if (!scene.equals("noportrait")) b.portrait(npc, null);
            if (ent != null) b.anchor(ent, false);
            Scene.Choice close = Scene.Choice.of(Messages.get("hud.dialogue.preview.leave"), pl -> {
            });
            switch (scene) {
                case "long" -> b.text(Messages.get("hud.dialogue.preview.long")).onClose(pl -> {
                });
                case "noportrait" -> b.text(Messages.get("hud.dialogue.preview.text")).choice(close)
                        .choice(Scene.Choice.of(Messages.get("hud.dialogue.preview.again"), pl -> {
                        }));
                case "confirm" -> b.text(Messages.get("hud.dialogue.preview.confirm"))
                        .choice(Scene.Choice.of(Messages.get("hud.dialogue.preview.confirm_yes"), pl -> {
                        }).withDanger(true))
                        .choice(Scene.Choice.of(Messages.get("hud.dialogue.preview.confirm_no"), pl -> {
                        })).initial(1);
                case "card" -> b.text(Messages.get("hud.dialogue.preview.text"))
                        .card(new Scene.Card("side", Messages.get("hud.dialogue.preview.card_title"),
                                Messages.get("hud.dialogue.preview.card_objective"), Messages.get("hud.dialogue.preview.card_reward")))
                        .choice(Scene.Choice.of(Messages.get("hud.dialogue.preview.accept"), pl -> {
                        })).choice(close);
                case "many" -> {
                    b.text(Messages.get("hud.dialogue.preview.text"));
                    List<Scene.Choice> cs = new ArrayList<>();
                    for (int i = 1; i <= 6; i++) {
                        Component label = Messages.get("hud.dialogue.preview.option", Text.ph("n", i));
                        Scene.Choice c = Scene.Choice.of(label, pl -> {
                        });
                        if (i == 2) c = c.withLocked(true).withDescription(Messages.get("hud.dialogue.preview.locked_reason"));
                        cs.add(c);
                    }
                    b.choices(cs);
                }
                default -> {
                    Messages.send(ctx.getSource().getSender(), "hud.dialogue.admin.no_scene", Text.ph("scene", scene));
                    continue;
                }
            }
            HudDialogueService.Result r = svc.show(p, b.build());
            if (r != HudDialogueService.Result.SHOWN) {
                Messages.send(ctx.getSource().getSender(), "hud.dialogue.admin.not_shown", Text.ph("result", r.name()),
                        Text.ph("reason", svc.unavailableReason() == null ? "-" : svc.unavailableReason()));
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    /** {@code hud.dialogue.settings.speed_normal} etc. (checked by DialogueLangTest). */
    private static String valueKey(String prefix, Enum<?> value) {
        return "hud.dialogue.settings." + prefix + value.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The player the settings are for: the executor ({@code execute as}), else the sender. */
    private static Object self(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getExecutor() instanceof Player p ? p : ctx.getSource().getSender();
    }
}
