package gg.resona.social.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import gg.resona.social.Social;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildMember;
import gg.resona.social.party.Party;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * {@code /rpgsocial} (alias {@code /rsocial}), permission {@code resona.admin}:
 * <pre>
 * mute &lt;player&gt; &lt;minutes&gt; [reason]   unmute &lt;player&gt;
 * guilds                                guild &lt;name&gt;
 * parties                               trade cancel &lt;player&gt;
 * </pre>
 */
public final class SocialAdminCommand {

    private final Social social;

    public SocialAdminCommand(Social social) {
        this.social = social;
    }

    public void register(CommandRegistry registry) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("rpgsocial").requires(s -> s.getSender().hasPermission("resona.admin"));
        root.then(Commands.literal("mute").then(Commands.argument("player", StringArgumentType.word())
                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 525_600)).executes(ctx -> mute(ctx, ""))
                        .then(Commands.argument("reason", StringArgumentType.greedyString()).executes(ctx -> mute(ctx,
                                StringArgumentType.getString(ctx, "reason")))))));
        root.then(Commands.literal("unmute").then(Commands.argument("player", StringArgumentType.word()).executes(this::unmute)));
        root.then(Commands.literal("guilds").executes(this::guilds));
        root.then(Commands.literal("guild").then(Commands.argument("name", StringArgumentType.greedyString()).executes(this::guild)));
        root.then(Commands.literal("parties").executes(this::parties));
        root.then(Commands.literal("trade").then(Commands.literal("cancel").then(Commands.argument("player", StringArgumentType.word()).executes(ctx -> {
            CommandSender to = ctx.getSource().getSender();
            Player p = Bukkit.getPlayerExact(StringArgumentType.getString(ctx, "player"));
            if (p == null || !social.trades().trading(p)) {
                Messages.send(to, "social.admin.no_trade");
                return 0;
            }
            social.trades().interrupt(p, "social.trade.cancelled_admin");
            Messages.send(to, "social.admin.trade_cancelled", Text.ph("player", p.getName()));
            return 1;
        }))));
        registry.register(root.build(), "RESONA 소셜 관리", "rsocial");
    }

    /** Account uuid of an online or known offline player. */
    private UUID account(String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) {
            PlayerSession s = social.ctx().session(p);
            return s == null ? p.getUniqueId() : s.account().uuid();
        }
        OfflinePlayer op = Bukkit.getOfflinePlayerIfCached(name);
        return op == null ? null : op.getUniqueId();
    }

    private int mute(CommandContext<CommandSourceStack> ctx, String reason) {
        CommandSender to = ctx.getSource().getSender();
        String name = StringArgumentType.getString(ctx, "player");
        UUID acc = account(name);
        if (acc == null) {
            Messages.send(to, "social.admin.unknown_player", Text.ph("player", name));
            return 0;
        }
        int minutes = IntegerArgumentType.getInteger(ctx, "minutes");
        social.chat().mute(acc, name, minutes * 60_000L, reason, to.getName());
        Messages.send(to, "social.admin.muted", Text.ph("player", name), Text.ph("time", Formats.duration(minutes * 60L)));
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) Messages.send(p, "social.chat.muted_notice", Text.ph("time", Formats.duration(minutes * 60L)),
                Text.ph("reason", reason.isEmpty() ? Messages.get("social.chat.mute_no_reason") : Text.mm(Text.escape(reason))));
        return 1;
    }

    private int unmute(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        String name = StringArgumentType.getString(ctx, "player");
        UUID acc = account(name);
        if (acc == null) {
            Messages.send(to, "social.admin.unknown_player", Text.ph("player", name));
            return 0;
        }
        boolean was = social.chat().unmute(acc);
        Messages.send(to, was ? "social.admin.unmuted" : "social.admin.not_muted", Text.ph("player", name));
        Player p = Bukkit.getPlayerExact(name);
        if (p != null && was) Messages.send(p, "social.chat.unmuted_notice");
        return 1;
    }

    private int guilds(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        List<Guild> all = social.guilds().all().stream().sorted(Comparator.comparingInt((Guild g) -> g.level()).reversed().thenComparing(Guild::name)).toList();
        Messages.send(to, "social.admin.guilds_head", Text.ph("count", all.size()));
        for (Guild g : all) Messages.send(to, "social.admin.guild_line", Text.ph("guild", g.name()), Text.ph("tag", g.tag()),
                Text.ph("level", g.level()), Text.ph("count", g.size()), Text.ph("online", social.guilds().onlineCount(g)), Text.ph("id", g.id()));
        return 1;
    }

    private int guild(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        String name = StringArgumentType.getString(ctx, "name");
        Guild g = social.guilds().byName(name).orElse(null);
        if (g == null) {
            Messages.send(to, "social.guild.err.unknown");
            return 0;
        }
        GuildMember m = g.master();
        Messages.send(to, "social.admin.guild_detail", Text.ph("guild", g.name()), Text.ph("tag", g.tag()), Text.ph("id", g.id()),
                Text.ph("level", g.level()), Text.ph("xp", Formats.integer(g.xp())), Text.ph("treasury", Formats.integer(g.treasury())),
                Text.ph("master", m == null ? "-" : m.name()), Text.ph("count", g.size()));
        for (GuildMember x : g.roster()) Messages.send(to, "social.admin.guild_member", Text.ph("player", x.name()),
                Text.ph("rank", gg.resona.social.GuildService.rankName(x.rank())), Text.ph("level", x.level()),
                Text.ph("contribution", Formats.integer(x.contribution())));
        return 1;
    }

    private int parties(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        var all = social.parties().all();
        Messages.send(to, "social.admin.parties_head", Text.ph("count", all.size()));
        for (Party p : all) {
            StringBuilder sb = new StringBuilder();
            for (UUID u : p.members()) {
                if (!sb.isEmpty()) sb.append(", ");
                sb.append(p.name(u)).append(p.online(u) ? "" : "(off)");
            }
            Messages.send(to, "social.admin.party_line", Text.ph("leader", p.name(p.leader())), Text.ph("members", sb.toString()),
                    Text.ph("count", p.size()));
        }
        return 1;
    }
}
