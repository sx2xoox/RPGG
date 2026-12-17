package gg.resona.hud;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.runtime.HudRuntime;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Player command {@code /화면설정} (alias {@code /hud}) and admin command {@code /rpghud} (alias {@code /rhud}).
 * <pre>
 * /화면설정                    settings overview with clickable toggles
 * /화면설정 간결|compact        compact mode (zone plate only after entering a zone, fewer notifications)
 * /화면설정 추적기|tracker      quest tracker sidebar on/off
 * /화면설정 피해숫자|damage     floating damage numbers on/off
 * /화면설정 숫자|scale          bar numbers normal/small
 * /화면설정 텍스트|text         text HUD instead of the graphic HUD
 * /화면설정 초기화|reset        defaults
 *
 * /rpghud toast &lt;player&gt; &lt;kind&gt; &lt;text&gt;     test notification (MiniMessage)
 * /rpghud tracker &lt;player&gt; set &lt;a|b|c&gt;       tracker lines separated by |
 * /rpghud tracker &lt;player&gt; clear
 * /rpghud marker &lt;player&gt; set &lt;id&gt; &lt;kind&gt;   marker at your position
 * /rpghud marker &lt;player&gt; clear
 * /rpghud demo &lt;player&gt;                      sample notifications, tracker and markers
 * /rpghud info &lt;player&gt;                      mode, pack state, settings, counts
 * /rpghud glyphs                             art the HUD references but the pack lacks
 * /rpghud stats [reset]                      frame cost and packet counters
 * </pre>
 */
final class HudCommands {

    private final HudService service;
    private final HudRuntime runtime;

    HudCommands(HudService service, HudRuntime runtime) {
        this.service = service;
        this.runtime = runtime;
    }

    void register(CommandRegistry registry) {
        registry.register(player(), "화면(HUD) 설정", "hud");
        registry.register(admin(), "RESONA HUD 관리 명령", "rhud");
    }

    // ------------------------------------------------------------------ player

    private enum Option { COMPACT, TRACKER, DAMAGE, SCALE, TEXT }

    private LiteralCommandNode<CommandSourceStack> player() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("화면설정").executes(this::overview);
        toggle(root, Option.COMPACT, "간결", "compact");
        toggle(root, Option.TRACKER, "추적기", "tracker");
        toggle(root, Option.DAMAGE, "피해숫자", "damage");
        toggle(root, Option.SCALE, "숫자", "scale");
        toggle(root, Option.TEXT, "텍스트", "text");
        root.then(Commands.literal("초기화").executes(this::reset));
        root.then(Commands.literal("reset").executes(this::reset));
        return root.build();
    }

    private void toggle(LiteralArgumentBuilder<CommandSourceStack> root, Option o, String ko, String en) {
        root.then(Commands.literal(ko).executes(ctx -> toggle(ctx, o)));
        root.then(Commands.literal(en).executes(ctx -> toggle(ctx, o)));
    }

    private static Player self(CommandContext<CommandSourceStack> ctx) {
        Entity e = ctx.getSource().getExecutor();
        if (e instanceof Player p) return p;
        Messages.send(ctx.getSource().getSender(), "hud.cmd.players_only");
        return null;
    }

    private int overview(CommandContext<CommandSourceStack> ctx) {
        Player p = self(ctx);
        if (p == null) return 0;
        HudSettings s = service.settings(p);
        p.sendMessage(Messages.get("hud.cmd.header"));
        for (Option o : Option.values()) p.sendMessage(row(p, s, o));
        p.sendMessage(Messages.get("hud.cmd.footer").clickEvent(ClickEvent.runCommand("/hud reset"))
                .hoverEvent(HoverEvent.showText(Messages.get("hud.cmd.reset_hover"))));
        return Command.SINGLE_SUCCESS;
    }

    private Component row(Player p, HudSettings s, Option o) {
        String id = o.name().toLowerCase(Locale.ROOT);
        return Messages.get("hud.cmd.row", Text.ph("name", Messages.get("hud.setting." + id + ".name")),
                        Text.ph("state", state(p, s, o)), Text.ph("desc", Messages.get("hud.setting." + id + ".desc")))
                .clickEvent(ClickEvent.runCommand("/hud " + id))
                .hoverEvent(HoverEvent.showText(Messages.get("hud.cmd.toggle_hover")));
    }

    private Component state(Player p, HudSettings s, Option o) {
        return switch (o) {
            case COMPACT -> onOff(s.compact);
            case TRACKER -> onOff(!s.hideTracker);
            case DAMAGE -> onOff(service.damageNumbers(p));
            case SCALE -> Messages.get(s.scaleOrDefault() == HudSettings.Scale.COMPACT ? "hud.cmd.scale_small" : "hud.cmd.scale_normal");
            case TEXT -> onOff(s.textMode);
        };
    }

    private static Component onOff(boolean on) {
        return Messages.get(on ? "hud.cmd.on" : "hud.cmd.off");
    }

    private int toggle(CommandContext<CommandSourceStack> ctx, Option o) {
        Player p = self(ctx);
        if (p == null) return 0;
        HudSettings s = service.settings(p);
        switch (o) {
            case COMPACT -> s.compact = !s.compact;
            case TRACKER -> s.hideTracker = !s.hideTracker;
            case DAMAGE -> {
                if (!service.setDamageNumbers(p, !service.damageNumbers(p))) {
                    Messages.send(p, "hud.cmd.damage_unavailable");
                    return 0;
                }
            }
            case SCALE -> s.scale = s.scaleOrDefault() == HudSettings.Scale.COMPACT ? HudSettings.Scale.NORMAL : HudSettings.Scale.COMPACT;
            case TEXT -> s.textMode = !s.textMode;
        }
        if (o != Option.DAMAGE) service.saveSettings(p, s);
        String id = o.name().toLowerCase(Locale.ROOT);
        Messages.send(p, "hud.cmd.changed", Text.ph("name", Messages.get("hud.setting." + id + ".name")),
                Text.ph("state", state(p, service.settings(p), o)));
        return Command.SINGLE_SUCCESS;
    }

    private int reset(CommandContext<CommandSourceStack> ctx) {
        Player p = self(ctx);
        if (p == null) return 0;
        service.saveSettings(p, new HudSettings());
        service.setDamageNumbers(p, true);
        Messages.send(p, "hud.cmd.reset");
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ admin

    private LiteralCommandNode<CommandSourceStack> admin() {
        return Commands.literal("rpghud")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("toast")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("kind", StringArgumentType.word())
                                        .suggests((ctx, b) -> {
                                            for (Toast.Kind k : Toast.Kind.values()) if (k.id().startsWith(b.getRemainingLowerCase())) b.suggest(k.id());
                                            return b.buildFuture();
                                        })
                                        .then(Commands.argument("text", StringArgumentType.greedyString()).executes(this::toast)))))
                .then(Commands.literal("tracker")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.literal("set")
                                        .then(Commands.argument("lines", StringArgumentType.greedyString()).executes(this::trackerSet)))
                                .then(Commands.literal("clear").executes(ctx -> each(ctx, p -> service.clearTracker(p), "hud.admin.tracker_cleared")))))
                .then(Commands.literal("marker")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.literal("set")
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("kind", StringArgumentType.word())
                                                        .suggests((ctx, b) -> {
                                                            for (MarkerKind k : MarkerKind.values()) if (k.id().startsWith(b.getRemainingLowerCase())) b.suggest(k.id());
                                                            return b.buildFuture();
                                                        })
                                                        .executes(this::markerSet))))
                                .then(Commands.literal("clear").executes(ctx -> each(ctx, p -> service.clearMarkers(p), "hud.admin.markers_cleared")))))
                .then(Commands.literal("demo")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::demo)))
                .then(Commands.literal("info")
                        .then(Commands.argument("player", ArgumentTypes.player()).executes(this::info)))
                .then(Commands.literal("glyphs").executes(this::glyphs))
                .then(Commands.literal("stats").executes(ctx -> stats(ctx, false))
                        .then(Commands.literal("reset").executes(ctx -> stats(ctx, true))))
                .build();
    }

    private static List<Player> targets(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
    }

    private int each(CommandContext<CommandSourceStack> ctx, Consumer<Player> action, String doneKey) throws CommandSyntaxException {
        List<Player> list = targets(ctx);
        for (Player p : list) action.accept(p);
        Messages.send(ctx.getSource().getSender(), doneKey, Text.ph("count", list.size()));
        return list.size();
    }

    private int toast(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String raw = StringArgumentType.getString(ctx, "kind").toUpperCase(Locale.ROOT);
        Toast.Kind kind;
        try {
            kind = Toast.Kind.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            Messages.send(ctx.getSource().getSender(), "hud.admin.unknown_kind", Text.ph("kind", raw.toLowerCase(Locale.ROOT)),
                    Text.ph("kinds", String.join(", ", Arrays.stream(Toast.Kind.values()).map(Toast.Kind::id).toList())));
            return 0;
        }
        Component text = Text.mm(StringArgumentType.getString(ctx, "text"));
        return each(ctx, p -> service.notify(p, Toast.of(kind, text)), "hud.admin.toast_sent");
    }

    private int trackerSet(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<Component> lines = new ArrayList<>();
        for (String part : StringArgumentType.getString(ctx, "lines").split("\\|")) {
            if (!part.isBlank()) lines.add(Text.mm(part.trim()));
        }
        return each(ctx, p -> service.setTrackerLines(p, lines), "hud.admin.tracker_set");
    }

    private int markerSet(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, "id");
        String rawKind = StringArgumentType.getString(ctx, "kind");
        MarkerKind kind = MarkerKind.parse(rawKind);
        if (kind == null) {
            Messages.send(sender, "hud.admin.unknown_marker", Text.ph("kind", rawKind),
                    Text.ph("kinds", String.join(", ", Arrays.stream(MarkerKind.values()).map(MarkerKind::id).toList())));
            return 0;
        }
        var loc = ctx.getSource().getLocation();
        return each(ctx, p -> service.setMarker(p, id, kind, loc), "hud.admin.marker_set");
    }

    private int demo(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return each(ctx, p -> {
            service.notify(p, Toast.of(Toast.Kind.QUEST, Messages.get("hud.demo.quest")));
            service.notify(p, Toast.of(Toast.Kind.LOOT, Messages.get("hud.demo.loot")).withPriority(Toast.Priority.HIGH));
            service.notify(p, Toast.of(Toast.Kind.LEVEL, Messages.get("hud.demo.level")));
            service.setTracker(p, null, List.of(Messages.get("hud.demo.tracker_1"), Messages.get("hud.demo.tracker_2"),
                    Messages.get("hud.demo.tracker_3")));
            var base = p.getLocation();
            double yaw = Math.toRadians(base.getYaw());
            // a quest marker 40 blocks ahead-right, a waypoint behind, a danger marker to the left
            service.setMarker(p, "demo:quest", MarkerKind.QUEST, base.clone().add(-Math.sin(yaw + 0.35) * 40, 0, Math.cos(yaw + 0.35) * 40));
            service.setMarker(p, "demo:waypoint", MarkerKind.WAYPOINT, base.clone().add(Math.sin(yaw) * 60, 8, -Math.cos(yaw) * 60));
            service.setMarker(p, "demo:danger", MarkerKind.DANGER, base.clone().add(-Math.sin(yaw - 0.5) * 30, 0, Math.cos(yaw - 0.5) * 30));
        }, "hud.admin.demo");
    }

    private int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender sender = ctx.getSource().getSender();
        for (Player p : targets(ctx)) {
            Messages.send(sender, "hud.admin.info_header", Text.ph("player", p.getName()));
            for (String line : runtime.describe(p)) Messages.send(sender, "hud.admin.info_line", Text.ph("text", line));
        }
        Messages.send(sender, "hud.admin.info_line", Text.ph("text", "bound=" + runtime.boundModules()));
        return Command.SINGLE_SUCCESS;
    }

    private int glyphs(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        List<String> missing = runtime.art().missing();
        List<String> icons = runtime.art().missingIcons();
        Messages.send(sender, "hud.admin.glyphs", Text.ph("missing", missing.size()), Text.ph("icons", icons.size()),
                Text.ph("font", runtime.font() == null ? "-" : runtime.font().font().asString()));
        for (String name : missing) Messages.send(sender, "hud.admin.info_line", Text.ph("text", name));
        for (String name : icons) Messages.send(sender, "hud.admin.info_line", Text.ph("text", name));
        return Command.SINGLE_SUCCESS;
    }

    private int stats(CommandContext<CommandSourceStack> ctx, boolean reset) {
        HudRuntime.Stats s = runtime.stats();
        Messages.send(ctx.getSource().getSender(), "hud.admin.stats", Text.ph("players", s.players()), Text.ph("frames", s.frames()),
                Text.ph("avg", String.format(Locale.ROOT, "%.1f", s.avgMicros())), Text.ph("max", String.format(Locale.ROOT, "%.1f", s.maxMicros())),
                Text.ph("actionbars", s.actionBars()), Text.ph("titles", s.titles()), Text.ph("trackers", s.trackers()),
                Text.ph("bosses", s.bosses()));
        if (reset) runtime.resetStats();
        return Command.SINGLE_SUCCESS;
    }
}
