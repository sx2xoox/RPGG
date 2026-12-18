package gg.resona.social.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.social.GuildService;
import gg.resona.social.Social;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.common.Names;
import gg.resona.social.common.SocialContext;
import gg.resona.social.guild.Guild;
import gg.resona.social.guild.GuildMember;
import gg.resona.social.guild.menu.GuildMenu;
import gg.resona.social.guild.menu.GuildUi;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * {@code /길드} (aliases {@code /guild}, {@code /g}). No argument opens the guild window (or the founding screen).
 * <pre>
 * 창설|create                    초대|invite &lt;player&gt;       수락|accept [player]     거절|decline [player]
 * 탈퇴|leave                     추방|kick &lt;member&gt;          승급|promote &lt;member&gt;  강등|demote &lt;member&gt;
 * 위임|transfer &lt;member&gt;        공지|motd [text]               창고|bank                해산|disband
 * 정보|info [guild]              채팅|chat [message]
 * </pre>
 */
public final class GuildCommand {

    private final Social social;

    public GuildCommand(Social social) {
        this.social = social;
    }

    public void register(CommandRegistry registry) {
        GuildService gs = social.guilds();
        SuggestionProvider<CommandSourceStack> online = Names.onlinePlayers();
        SuggestionProvider<CommandSourceStack> members = (ctx, b) -> {
            if (ctx.getSource().getSender() instanceof Player p) {
                String rem = b.getRemainingLowerCase();
                gs.guild(p).ifPresent(g -> {
                    for (GuildMember m : g.members()) if (!m.name().equalsIgnoreCase(p.getName()) && m.name().toLowerCase(Locale.ROOT).startsWith(rem)) b.suggest(m.name());
                });
            }
            return b.buildFuture();
        };
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("길드").executes(ctx -> run(ctx, p -> GuildUi.open(p, social, null)));
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> GuildUi.foundIntro(p, social, null))), "창설", "create");
        Cmd.sub(root, l -> l.then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> run(ctx, p ->
                gs.invite(p, Names.online(StringArgumentType.getString(ctx, "player"), p))))), "초대", "invite");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> gs.accept(p, null)))
                .then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> run(ctx, p ->
                        gs.accept(p, exact(StringArgumentType.getString(ctx, "player")))))), "수락", "accept");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> gs.decline(p, null)))
                .then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> run(ctx, p ->
                        gs.decline(p, exact(StringArgumentType.getString(ctx, "player")))))), "거절", "decline");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, gs::leave)), "탈퇴", "leave");
        Cmd.sub(root, l -> l.then(Commands.argument("member", StringArgumentType.word()).suggests(members).executes(ctx -> run(ctx, p ->
                withMember(p, StringArgumentType.getString(ctx, "member"), m -> gs.kick(p, m.charId()))))), "추방", "kick");
        Cmd.sub(root, l -> l.then(Commands.argument("member", StringArgumentType.word()).suggests(members).executes(ctx -> run(ctx, p ->
                withMember(p, StringArgumentType.getString(ctx, "member"), m -> gs.promote(p, m.charId()))))), "승급", "promote");
        Cmd.sub(root, l -> l.then(Commands.argument("member", StringArgumentType.word()).suggests(members).executes(ctx -> run(ctx, p ->
                withMember(p, StringArgumentType.getString(ctx, "member"), m -> gs.demote(p, m.charId()))))), "강등", "demote");
        Cmd.sub(root, l -> l.then(Commands.argument("member", StringArgumentType.word()).suggests(members).executes(ctx -> run(ctx, p ->
                withMember(p, StringArgumentType.getString(ctx, "member"), m -> gs.transfer(p, m.charId()))))), "위임", "transfer");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> gs.guild(p).ifPresentOrElse(g -> {
                    if (g.motd().isEmpty()) SocialContext.send(p, "social.guild.motd_empty");
                    else gs.showMotd(p, g);
                }, () -> Cmd.fail(p, "social.guild.err.no_guild"))))
                .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> run(ctx, p ->
                        gs.setMotd(p, StringArgumentType.getString(ctx, "text"))))), "공지", "motd");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> gs.withBank(p, b ->
                new gg.resona.social.guild.menu.GuildBankMenu(p, social, 0, () -> new GuildMenu(p, social, null).open()).open()))), "창고", "bank");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> gs.disband(p, null))), "해산", "disband");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> gs.guild(p).ifPresentOrElse(g -> info(p, g), () -> Cmd.fail(p, "social.guild.err.no_guild"))))
                .then(Commands.argument("guild", StringArgumentType.greedyString()).executes(ctx -> run(ctx, p ->
                        gs.byName(StringArgumentType.getString(ctx, "guild")).ifPresentOrElse(g -> info(p, g),
                                () -> Cmd.fail(p, "social.guild.err.unknown"))))), "정보", "info");
        Cmd.sub(root, l -> l.executes(ctx -> run(ctx, p -> social.chat().toggleChannel(p, ChatChannel.GUILD)))
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(ctx -> run(ctx, p ->
                        social.chat().sendAs(p, ChatChannel.GUILD, StringArgumentType.getString(ctx, "message"))))), "채팅", "chat");
        registry.register(root.build(), "길드 창 열기 · 길드 관리", "guild", "g");
    }

    private void info(Player p, Guild g) {
        GuildService gs = social.guilds();
        GuildMember master = g.master();
        SocialContext.send(p, "social.guild.info", Text.ph("guild", g.name()), Text.ph("tag", g.tag()), Text.ph("level", g.level()),
                Text.ph("count", g.size()), Text.ph("max", gs.memberSlots(g)), Text.ph("online", gs.onlineCount(g)),
                Text.ph("master", master == null ? "-" : master.name()), Text.ph("treasury", Formats.integer(g.treasury())));
    }

    private void withMember(Player p, String name, java.util.function.Consumer<GuildMember> then) {
        Guild g = social.guilds().guild(p).orElse(null);
        if (g == null) {
            Cmd.fail(p, "social.guild.err.no_guild");
            return;
        }
        g.memberByName(name).ifPresentOrElse(then, () -> {
            SocialContext.send(p, "social.guild.err.no_member", Text.ph("player", name));
            SocialContext.deny(p);
        });
    }

    private static Player exact(String name) {
        return Names.VALID.matcher(name).matches() ? Bukkit.getPlayerExact(name) : null;
    }

    private static int run(CommandContext<CommandSourceStack> ctx, java.util.function.Consumer<Player> action) {
        Player p = Cmd.player(ctx);
        if (p == null) return 0;
        action.accept(p);
        return 1;
    }
}
