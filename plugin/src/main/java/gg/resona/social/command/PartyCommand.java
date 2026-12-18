package gg.resona.social.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import gg.resona.core.service.CommandRegistry;
import gg.resona.social.PartyService;
import gg.resona.social.Social;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.common.Names;
import gg.resona.social.party.Party;
import gg.resona.social.party.PartyFinderMenu;
import gg.resona.social.party.PartyMenu;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;

/**
 * {@code /파티} (aliases {@code /party}, {@code /p}). No argument opens the party window. Sub-commands have a Korean and
 * an English literal; chat buttons use the English ones.
 * <pre>
 * 초대|invite &lt;player&gt;      수락|accept [player]     거절|decline [player]
 * 승인|approve &lt;player&gt;     반려|deny &lt;player&gt;        (finder join requests, leader)
 * 탈퇴|leave                 추방|kick &lt;member&gt;       위임|promote &lt;member&gt;     해산|disband
 * 모집|list &lt;goal|off&gt;      찾기|finder              채팅|chat &lt;message&gt;
 * </pre>
 */
public final class PartyCommand {

    private final Social social;

    public PartyCommand(Social social) {
        this.social = social;
    }

    public void register(CommandRegistry registry) {
        PartyService parties = social.parties();
        SuggestionProvider<CommandSourceStack> online = Names.onlinePlayers();
        SuggestionProvider<CommandSourceStack> members = (ctx, b) -> {
            if (ctx.getSource().getSender() instanceof Player p) {
                String rem = b.getRemainingLowerCase();
                parties.party(p).ifPresent(party -> {
                    for (UUID u : party.members()) {
                        String n = party.name(u);
                        if (!u.equals(p.getUniqueId()) && n.toLowerCase(Locale.ROOT).startsWith(rem)) b.suggest(n);
                    }
                });
            }
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> goals = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String g : social.ctx().config().party().goals()) if (g.startsWith(rem)) b.suggest(g);
            if ("off".startsWith(rem)) b.suggest("off");
            return b.buildFuture();
        };

        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("파티").executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            new PartyMenu(p, social, null).open();
            return 1;
        });
        Cmd.sub(root, l -> l.then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            parties.invite(p, Names.online(StringArgumentType.getString(ctx, "player"), p));
            return 1;
        })), "초대", "invite");
        Cmd.sub(root, l -> l.executes(ctx -> answer(ctx, true, false))
                .then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> answer(ctx, true, true))), "수락", "accept");
        Cmd.sub(root, l -> l.executes(ctx -> answer(ctx, false, false))
                .then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> answer(ctx, false, true))), "거절", "decline");
        Cmd.sub(root, l -> l.then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            parties.approve(p, Names.online(StringArgumentType.getString(ctx, "player"), null));
            return 1;
        })), "승인", "approve");
        Cmd.sub(root, l -> l.then(Commands.argument("player", StringArgumentType.word()).suggests(online).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            parties.deny(p, Names.online(StringArgumentType.getString(ctx, "player"), null));
            return 1;
        })), "반려", "deny");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            parties.leave(p);
            return 1;
        }), "탈퇴", "leave");
        Cmd.sub(root, l -> l.then(Commands.argument("member", StringArgumentType.word()).suggests(members).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            parties.kick(p, member(p, StringArgumentType.getString(ctx, "member")));
            return 1;
        })), "추방", "kick");
        Cmd.sub(root, l -> l.then(Commands.argument("member", StringArgumentType.word()).suggests(members).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            parties.promote(p, member(p, StringArgumentType.getString(ctx, "member")));
            return 1;
        })), "위임", "promote");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            parties.disband(p);
            return 1;
        }), "해산", "disband");
        Cmd.sub(root, l -> l.then(Commands.argument("goal", StringArgumentType.word()).suggests(goals).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            String g = StringArgumentType.getString(ctx, "goal").toLowerCase(Locale.ROOT);
            parties.listOnBoard(p, g.equals("off") || g.equals("해제") ? null : g);
            return 1;
        })), "모집", "list");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            new PartyFinderMenu(p, social, null).open();
            return 1;
        }), "찾기", "finder");
        Cmd.sub(root, l -> l.executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            social.chat().toggleChannel(p, ChatChannel.PARTY);
            return 1;
        }).then(Commands.argument("message", StringArgumentType.greedyString()).executes(ctx -> {
            Player p = Cmd.player(ctx);
            if (p == null) return 0;
            social.chat().sendAs(p, ChatChannel.PARTY, StringArgumentType.getString(ctx, "message"));
            return 1;
        })), "채팅", "chat");
        registry.register(root.build(), "파티 창 열기 · 파티 관리", "party", "p");
    }

    private int answer(CommandContext<CommandSourceStack> ctx, boolean accept, boolean named) {
        Player p = Cmd.player(ctx);
        if (p == null) return 0;
        Player from = null;
        if (named) {
            String name = StringArgumentType.getString(ctx, "player");
            from = Names.VALID.matcher(name).matches() ? Bukkit.getPlayerExact(name) : null;
            if (from == null) return Cmd.fail(p, "social.party.err.no_invite");
        }
        if (accept) social.parties().accept(p, from);
        else social.parties().decline(p, from);
        return 1;
    }

    private UUID member(Player p, String name) {
        Party party = social.parties().party(p).orElse(null);
        return party == null ? null : social.parties().memberByName(party, name).orElse(null);
    }
}
