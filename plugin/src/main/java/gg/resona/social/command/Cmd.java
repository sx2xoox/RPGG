package gg.resona.social.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import gg.resona.social.common.SocialContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.function.Function;

/** Shared helpers for the social commands: Korean + English sub-command literals, player-only guard. */
final class Cmd {

    private Cmd() {
    }

    /** Adds the same sub-command under each literal (e.g. "초대" and "invite"). */
    static void sub(LiteralArgumentBuilder<CommandSourceStack> root, Function<LiteralArgumentBuilder<CommandSourceStack>,
            LiteralArgumentBuilder<CommandSourceStack>> body, String... literals) {
        for (String l : literals) root.then(body.apply(Commands.literal(l)));
    }

    /** The sending player, or null after telling a console sender that only players can use it. */
    static Player player(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        if (s instanceof Player p) return p;
        s.sendMessage(gg.resona.core.text.Messages.get("social.common.err.players_only"));
        return null;
    }

    static int fail(Player p, String key) {
        SocialContext.send(p, key);
        SocialContext.deny(p);
        return 0;
    }
}
