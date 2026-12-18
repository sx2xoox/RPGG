package gg.resona.social.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.social.ChatService;
import gg.resona.social.Social;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.common.Names;
import gg.resona.social.common.SocialContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;

import java.util.Map;

/**
 * {@code /채널} (aliases {@code /channel}, {@code /ch}): no argument lists the channels; {@code <channel>} switches,
 * {@code <channel> <message>} sends one message there. {@code /귓} ({@code /w}, {@code /whisper}) {@code <player> <message>},
 * {@code /답} ({@code /r}, {@code /reply}) {@code <message>}.
 */
public final class ChatCommands {

    private final Social social;

    public ChatCommands(Social social) {
        this.social = social;
    }

    public void register(CommandRegistry registry) {
        ChatService chat = social.chat();
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("채널").executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            list(p);
            return 1;
        });
        for (ChatChannel ch : ChatChannel.VALUES) {
            String[] names = new String[ch.aliases().length];
            System.arraycopy(ch.aliases(), 0, names, 0, names.length);
            Cmd.sub(root, l -> l.executes(ctx -> {
                Player p = Cmd.player(ctx);
                if (p != null) chat.setChannel(p, ch);
                return 1;
            }).then(Commands.argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                Player p = Cmd.player(ctx);
                if (p != null) chat.sendAs(p, ch, StringArgumentType.getString(ctx, "message"));
                return 1;
            })), names);
        }
        registry.register(root.build(), "채팅 채널 변경", "channel", "ch");

        LiteralArgumentBuilder<CommandSourceStack> w = Commands.literal("귓");
        w.then(Commands.argument("player", StringArgumentType.word()).suggests(Names.onlinePlayers())
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                    Player p = Cmd.player(ctx);
                    if (p != null) chat.whisper(p, StringArgumentType.getString(ctx, "player"), StringArgumentType.getString(ctx, "message"));
                    return 1;
                })));
        registry.register(w.build(), "귓속말", "w", "whisper");

        LiteralArgumentBuilder<CommandSourceStack> r = Commands.literal("답");
        r.then(Commands.argument("message", StringArgumentType.greedyString()).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) chat.reply(p, StringArgumentType.getString(ctx, "message"));
            return 1;
        }));
        registry.register(r.build(), "마지막 귓속말에 답장", "r", "reply");
    }

    private void list(Player p) {
        ChatService chat = social.chat();
        ChatChannel cur = chat.channel(p);
        SocialContext.send(p, "social.chat.list_head", Text.ph("channel", ChatService.channelName(cur)));
        Map<ChatChannel, String> shortcuts = social.ctx().config().chat().shortcuts();
        for (ChatChannel ch : ChatChannel.VALUES) {
            String sc = shortcuts.get(ch);
            Component line = Messages.get(ch == cur ? "social.chat.list_current" : "social.chat.list_line",
                    Text.ph("channel", ChatService.channelName(ch)), Text.ph("command", "/채널 " + ch.aliases()[0]),
                    Text.ph("shortcut", sc == null ? Component.empty() : Messages.get("social.chat.list_shortcut", Text.ph("symbol", sc))))
                    .clickEvent(ClickEvent.runCommand("/channel " + ch.id()));
            p.sendMessage(line);
        }
    }
}
