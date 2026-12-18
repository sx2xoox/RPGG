package gg.resona.social.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import gg.resona.core.service.CommandRegistry;
import gg.resona.social.FriendService;
import gg.resona.social.Social;
import gg.resona.social.common.Names;
import gg.resona.social.common.SocialContext;
import gg.resona.social.common.SocialPrefs;
import gg.resona.social.friend.FriendsMenu;
import gg.resona.social.friend.SettingsMenu;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * {@code /친구} (aliases {@code /friend}, {@code /f}): no argument opens the friend list.
 * 추가|add &lt;player&gt;, 수락|accept [player], 거절|decline [player], 삭제|remove &lt;friend&gt;, 차단|block &lt;player&gt;,
 * 차단해제|unblock &lt;player&gt;, 알림|notify (toggles online notices). {@code /소셜설정} ({@code /socialsettings}) opens the
 * social settings.
 */
public final class FriendCommand {

    private final Social social;

    public FriendCommand(Social social) {
        this.social = social;
    }

    public void register(CommandRegistry registry) {
        FriendService fs = social.friends();
        SuggestionProvider<CommandSourceStack> online = Names.onlinePlayers();
        SuggestionProvider<CommandSourceStack> friends = (ctx, b) -> {
            if (ctx.getSource().getSender() instanceof Player p) {
                String rem = b.getRemainingLowerCase();
                for (var f : fs.friends(p)) if (f.name().toLowerCase(Locale.ROOT).startsWith(rem)) b.suggest(f.name());
            }
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> blocked = (ctx, b) -> {
            if (ctx.getSource().getSender() instanceof Player p) {
                String rem = b.getRemainingLowerCase();
                for (String n : fs.blocked(p).values()) if (n.toLowerCase(Locale.ROOT).startsWith(rem)) b.suggest(n);
            }
            return b.buildFuture();
        };
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("친구").executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) new FriendsMenu(p, social, null).open();
            return 1;
        });
        Cmd.sub(root, l -> l.then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.request(p, Names.online(StringArgumentType.getString(ctx, "player"), p));
            return 1;
        })), "추가", "add");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.accept(p, null);
            return 1;
        }).then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.accept(p, exact(StringArgumentType.getString(ctx, "player")));
            return 1;
        })), "수락", "accept");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.decline(p, null);
            return 1;
        }).then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.decline(p, exact(StringArgumentType.getString(ctx, "player")));
            return 1;
        })), "거절", "decline");
        Cmd.sub(root, l -> l.then(Commands.argument("friend", StringArgumentType.word()).suggests(friends).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.remove(p, StringArgumentType.getString(ctx, "friend"));
            return 1;
        })), "삭제", "remove");
        Cmd.sub(root, l -> l.then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.block(p, StringArgumentType.getString(ctx, "player"));
            return 1;
        })), "차단", "block");
        Cmd.sub(root, l -> l.then(Commands.argument("player", StringArgumentType.word()).suggests(blocked).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) fs.unblock(p, StringArgumentType.getString(ctx, "player"));
            return 1;
        })), "차단해제", "unblock");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            SocialPrefs prefs = social.ctx().prefs(p);
            if (prefs == null) return 0;
            prefs.friendNotify = !prefs.friendNotify;
            var acc = social.ctx().session(p);
            if (acc != null) acc.account().data().markDirty();
            SocialContext.send(p, prefs.friendNotify ? "social.friend.notify_on" : "social.friend.notify_off");
            return 1;
        }), "알림", "notify");
        registry.register(root.build(), "친구 목록 · 친구 관리", "friend", "f");

        registry.register(Commands.literal("소셜설정").executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) new SettingsMenu(p, social, null).open();
            return 1;
        }).build(), "파티 · 길드 · 거래 · 채팅 수신 설정", "socialsettings");
    }

    private static Player exact(String name) {
        return Names.VALID.matcher(name).matches() ? Bukkit.getPlayerExact(name) : null;
    }
}
