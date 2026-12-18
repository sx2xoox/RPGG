package gg.resona.social.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import gg.resona.core.service.CommandRegistry;
import gg.resona.social.Social;
import gg.resona.social.TradeService;
import gg.resona.social.common.Names;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * {@code /거래} (alias {@code /trade}): {@code <player>} requests a trade; 수락|accept [player], 거절|decline [player],
 * 취소|cancel.
 */
public final class TradeCommand {

    private final Social social;

    public TradeCommand(Social social) {
        this.social = social;
    }

    public void register(CommandRegistry registry) {
        TradeService ts = social.trades();
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("거래");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) ts.accept(p, null);
            return 1;
        }).then(Commands.argument("player", StringArgumentType.word()).suggests(Names.onlinePlayers()).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) ts.accept(p, exact(StringArgumentType.getString(ctx, "player")));
            return 1;
        })), "수락", "accept");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) ts.decline(p, null);
            return 1;
        }).then(Commands.argument("player", StringArgumentType.word()).suggests(Names.onlinePlayers()).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) ts.decline(p, exact(StringArgumentType.getString(ctx, "player")));
            return 1;
        })), "거절", "decline");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) ts.cancel(p);
            return 1;
        }), "취소", "cancel");
        root.then(Commands.argument("player", StringArgumentType.word()).suggests(Names.onlinePlayers()).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) ts.request(p, Names.online(StringArgumentType.getString(ctx, "player"), p));
            return 1;
        }));
        root.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p != null) Cmd.fail(p, "social.trade.usage");
            return 0;
        });
        registry.register(root.build(), "거래 신청 · 수락", "trade");
    }

    private static Player exact(String name) {
        return Names.VALID.matcher(name).matches() ? Bukkit.getPlayerExact(name) : null;
    }
}
