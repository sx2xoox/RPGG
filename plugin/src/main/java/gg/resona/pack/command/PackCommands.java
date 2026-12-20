package gg.resona.pack.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.pack.PackConfig;
import gg.resona.pack.PackService;
import gg.resona.pack.PackState;
import gg.resona.pack.check.ManifestReport;
import gg.resona.pack.check.PackReference;
import gg.resona.pack.http.PackHttpServer;
import gg.resona.pack.source.PackArtifact;
import gg.resona.pack.source.PackSources;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Player command {@code /리소스팩} (alias {@code /resourcepack}) and admin command {@code /rpgpack} (alias {@code /rpack}).
 * <pre>
 * /리소스팩                    receive the server pack again (after declining it in soft mode, or a failed download)
 *
 * /rpgpack                    source, hash, size, hosting, delivery mode, players per state, HTTP counters
 * /rpgpack reload             re-read modules/pack.yml and the pack; a new hash is pushed to everyone online
 * /rpgpack send &lt;players&gt;     send the current pack again
 * /rpgpack check              references (items, skills, NPCs, glyph fonts, runtime glyphs) missing from the pack
 * /rpgpack url                download URL (click to copy)
 * </pre>
 */
public final class PackCommands {

    /** Missing ids listed per kind in chat; the console always gets the complete list. */
    private static final int CHAT_LIMIT = 8;

    private final PackService service;
    private final Logger log;

    public PackCommands(PackService service, Logger log) {
        this.service = service;
        this.log = log;
    }

    public void register(CommandRegistry registry) {
        registry.register(player(), "서버 리소스팩 다시 받기", "resourcepack");
        registry.register(admin(), "RESONA 리소스팩 관리 명령", "rpack");
    }

    // ------------------------------------------------------------------ player

    private LiteralCommandNode<CommandSourceStack> player() {
        return Commands.literal("리소스팩").executes(this::resend).build();
    }

    private int resend(CommandContext<CommandSourceStack> ctx) {
        Entity e = ctx.getSource().getExecutor();
        if (!(e instanceof Player p)) {
            Messages.send(ctx.getSource().getSender(), "pack.cmd.players_only");
            return 0;
        }
        if (service.state(p).waiting()) {
            Messages.send(p, "pack.cmd.self_waiting");
            return 0;
        }
        long r = service.resendFor(p);
        if (r < 0) {
            Messages.send(p, "pack.cmd.self_unavailable");
            return 0;
        }
        if (r > 0) {
            Messages.send(p, "pack.cmd.self_cooldown", Text.ph("seconds", r));
            return 0;
        }
        Messages.send(p, "pack.cmd.self_sent");
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------ admin

    private LiteralCommandNode<CommandSourceStack> admin() {
        return Commands.literal("rpgpack")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .executes(this::status)
                .then(Commands.literal("reload").executes(this::reload))
                .then(Commands.literal("send")
                        .then(Commands.argument("players", ArgumentTypes.players()).executes(this::send)))
                .then(Commands.literal("check").executes(this::check))
                .then(Commands.literal("url").executes(this::url))
                .build();
    }

    private int status(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        PackConfig cfg = service.config();
        Messages.send(s, "pack.cmd.status.header");
        PackArtifact a = service.artifact().orElse(null);
        if (a == null) {
            Messages.send(s, "pack.cmd.status.no_pack", Text.ph("reason", service.problem() == null ? "-" : service.problem()));
        } else {
            Messages.send(s, "pack.cmd.status.source", Text.ph("origin", Messages.get("pack.cmd.origin." + a.origin().name().toLowerCase(Locale.ROOT))),
                    Text.ph("location", a.location()), Text.ph("size", PackSources.bytes(a.size())));
            s.sendMessage(Messages.get("pack.cmd.status.sha1", Text.ph("sha1", a.sha1()))
                    .clickEvent(ClickEvent.copyToClipboard(a.sha1()))
                    .hoverEvent(HoverEvent.showText(Messages.get("pack.cmd.copy_hover"))));
        }
        Messages.send(s, "pack.cmd.status.delivery",
                Text.ph("phase", Messages.get("pack.cmd.phase." + cfg.phase.name().toLowerCase(Locale.ROOT))),
                Text.ph("enforce", Messages.get(cfg.enforce ? "pack.cmd.enforce.strict" : "pack.cmd.enforce.soft")),
                Text.ph("state", Messages.get(!cfg.deliveryEnabled ? "pack.cmd.delivery.off"
                        : service.available() ? "pack.cmd.delivery.on" : "pack.cmd.delivery.broken")));
        if (service.problem() != null && a != null) Messages.send(s, "pack.cmd.status.problem", Text.ph("reason", service.problem()));
        if (service.hosting()) {
            PackHttpServer.Stats st = service.httpStats();
            Messages.send(s, "pack.cmd.status.http", Text.ph("bind", cfg.hostBind.isBlank() ? "*" : cfg.hostBind),
                    Text.ph("port", service.httpPort()), Text.ph("served", Formats.integer(st.served())),
                    Text.ph("bytes", PackSources.bytes(st.bytesSent())), Text.ph("limited", Formats.integer(st.rateLimited())),
                    Text.ph("busy", Formats.integer(st.busy())), Text.ph("missing", Formats.integer(st.notFound())));
        }
        Messages.send(s, "pack.cmd.status.ports", Text.ph("game", Bukkit.getPort()),
                Text.ph("pack", service.httpPort()), Text.ph("upnp", service.upnpResult()));
        Map<PackState, Integer> counts = service.counts();
        StringBuilder sb = new StringBuilder();
        for (PackState st : PackState.values()) {
            int n = counts.getOrDefault(st, 0);
            if (n == 0) continue;
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append(Text.plain(Messages.get("pack.state." + st.name().toLowerCase(Locale.ROOT)))).append(' ').append(n);
        }
        Messages.send(s, "pack.cmd.status.players", Text.ph("list", sb.isEmpty() ? "-" : sb.toString()));
        return Command.SINGLE_SUCCESS;
    }

    private int reload(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        // the archive is read and hashed off the main thread; the answer follows when it is in service
        service.reload().thenAccept(r -> {
            if (s instanceof Player p && !p.isOnline()) return;
            if (!r.ok()) {
                Messages.send(s, "pack.cmd.reload_failed", Text.ph("reason", r.error() == null ? "-" : r.error()));
            } else if (!r.changed() && r.pushed() > 0) {
                Messages.send(s, "pack.cmd.reload_same_pushed", Text.ph("sha1", shortHash(r.newSha1())), Text.ph("count", r.pushed()));
            } else if (!r.changed()) {
                Messages.send(s, "pack.cmd.reload_same", Text.ph("sha1", shortHash(r.newSha1())));
            } else {
                Messages.send(s, "pack.cmd.reload_changed", Text.ph("old", shortHash(r.oldSha1())), Text.ph("new", shortHash(r.newSha1())),
                        Text.ph("count", r.pushed()));
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    private int send(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSender s = ctx.getSource().getSender();
        List<Player> list = ctx.getArgument("players", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        if (!service.available()) {
            Messages.send(s, "pack.cmd.unavailable", Text.ph("reason", service.problem() == null ? "-" : service.problem()));
            return 0;
        }
        int sent = 0;
        for (Player p : list) if (service.send(p)) sent++;
        Messages.send(s, "pack.cmd.sent", Text.ph("count", sent));
        return sent;
    }

    private int check(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        ManifestReport report = service.check();
        if (service.manifestFromEmbedded()) Messages.send(s, "pack.cmd.check.embedded_copy");
        if (report.missingCount() == 0) {
            Messages.send(s, "pack.cmd.check.ok", Text.ph("count", Formats.integer(report.checkedCount())));
            return Command.SINGLE_SUCCESS;
        }
        Messages.send(s, "pack.cmd.check.header", Text.ph("missing", Formats.integer(report.missingCount())),
                Text.ph("count", Formats.integer(report.checkedCount())));
        boolean console = !(s instanceof Player);
        for (PackReference.Kind kind : PackReference.Kind.values()) {
            List<ManifestReport.Missing> missing = report.missing(kind);
            int checked = report.checked().getOrDefault(kind, 0);
            if (checked == 0) continue;
            Messages.send(s, "pack.cmd.check.kind", Text.ph("kind", Messages.get("pack.kind." + kind.id())),
                    Text.ph("missing", missing.size()), Text.ph("count", checked));
            int shown = 0;
            for (ManifestReport.Missing m : missing) {
                if (!console && shown >= CHAT_LIMIT) break;
                Messages.send(s, "pack.cmd.check.entry", Text.ph("id", m.id()), Text.ph("origin", origins(m.origins())));
                shown++;
            }
            if (shown < missing.size()) Messages.send(s, "pack.cmd.check.more", Text.ph("count", missing.size() - shown));
            if (!console) {
                for (ManifestReport.Missing m : missing) log.info("[rpgpack check] " + kind.id() + " " + m.id() + " <- " + String.join(", ", m.origins()));
            }
        }
        return Command.SINGLE_SUCCESS;
    }

    private int url(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        URI uri = ctx.getSource().getExecutor() instanceof Player p
                ? service.url(p).orElse(null)
                : service.url(Bukkit.getIp().isBlank() ? null : Bukkit.getIp()).orElse(null);
        if (uri == null) {
            Messages.send(s, "pack.cmd.url_none", Text.ph("reason", service.problem() != null ? service.problem()
                    : Text.plain(Messages.get("pack.cmd.url_no_host"))));
            return 0;
        }
        String u = uri.toString();
        s.sendMessage(Messages.get("pack.cmd.url", Text.ph("url", u))
                .clickEvent(ClickEvent.copyToClipboard(u))
                .hoverEvent(HoverEvent.showText(Messages.get("pack.cmd.copy_hover"))));
        return Command.SINGLE_SUCCESS;
    }

    private static String origins(List<String> origins) {
        if (origins.size() <= 3) return String.join(", ", origins);
        return String.join(", ", origins.subList(0, 3)) + " +" + (origins.size() - 3);
    }

    private static String shortHash(String sha1) {
        return sha1 == null ? "-" : sha1.substring(0, Math.min(10, sha1.length()));
    }
}
