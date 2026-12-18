package gg.resona.progression.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.engine.Hooks;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.title.TitleDef;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Player commands {@code /성좌 /도감 /업적 /칭호 /평판 /시즌} (aliases constellation, codex, achievements, titles,
 * reputation, season) and the admin command {@code /rpgprog} (alias {@code rprog}, permission {@code resona.admin}).
 */
public final class ProgressionCommand {

    private final Progression pg;
    private final Hooks hooks;

    public ProgressionCommand(Progression pg, Hooks hooks) {
        this.pg = pg;
        this.hooks = hooks;
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    // ------------------------------------------------------------------ player

    public LiteralCommandNode<CommandSourceStack> player(String literal, String what) {
        LiteralArgumentBuilder<CommandSourceStack> b = Commands.literal(literal)
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> openFor(ctx, what, null));
        if (what.equals("constellation")) {
            b.then(Commands.argument("board", StringArgumentType.word()).suggests(suggest(() -> pg.ctx().content().boardMap().keySet()))
                    .executes(ctx -> openFor(ctx, what, StringArgumentType.getString(ctx, "board"))));
        }
        return b.build();
    }

    private int openFor(CommandContext<CommandSourceStack> ctx, String what, String arg) {
        Player p = (Player) ctx.getSource().getSender();
        if (pg.ctx().session(p) == null) {
            send(p, "progression.cmd.no_character");
            return 0;
        }
        if (!hooks.open(p, what, arg, null)) {
            send(p, "progression.cmd.unknown_target", Text.ph("id", arg == null ? "" : arg));
            return 0;
        }
        return 1;
    }

    // ------------------------------------------------------------------ admin

    private static SuggestionProvider<CommandSourceStack> suggest(Supplier<Collection<String>> ids) {
        return (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String id : ids.get()) if (id.startsWith(rem)) b.suggest(id);
            return b.buildFuture();
        };
    }

    private RequiredArgumentBuilder<CommandSourceStack, PlayerSelectorArgumentResolver> target() {
        return Commands.argument("player", ArgumentTypes.player());
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> id(String name, Supplier<Collection<String>> ids) {
        return Commands.argument(name, StringArgumentType.word()).suggests(suggest(ids));
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        Supplier<Collection<String>> achievements = () -> pg.ctx().content().achievementMap().keySet();
        Supplier<Collection<String>> titles = () -> pg.ctx().content().titleMap().keySet();
        Supplier<Collection<String>> factions = () -> pg.ctx().content().factionMap().keySet();
        Supplier<Collection<String>> lore = () -> pg.ctx().content().loreMap().keySet();
        return Commands.literal("rpgprog")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("info").then(target().executes(this::info)))
                .then(Commands.literal("open").then(target()
                        .then(Commands.argument("menu", StringArgumentType.word())
                                .suggests(suggest(() -> java.util.List.of("constellation", "codex", "achievements", "titles", "reputation", "season")))
                                .executes(this::open))))
                .then(Commands.literal("paragon").then(target().then(Commands.argument("levels", IntegerArgumentType.integer(1, 1000))
                        .executes(this::paragon))))
                .then(Commands.literal("constellation").then(Commands.literal("clear").then(target().executes(ctx -> {
                    PlayerSession s = session(ctx);
                    if (s == null) return 0;
                    pg.paragon().clearAll(s);
                    send(ctx.getSource().getSender(), "progression.admin.done");
                    return 1;
                }))))
                .then(Commands.literal("codex")
                        .then(Commands.literal("reset").then(target().executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            pg.codex().reset(s);
                            send(ctx.getSource().getSender(), "progression.admin.done");
                            return 1;
                        })))
                        .then(Commands.literal("kills").then(target().then(Commands.argument("mob", StringArgumentType.word())
                                .suggests(suggest(() -> {
                                    java.util.List<String> ids = new java.util.ArrayList<>(java.util.List.of("all"));
                                    pg.codex().monsters().forEach(m -> ids.add(m.id()));
                                    return ids;
                                }))
                                .then(Commands.argument("kills", LongArgumentType.longArg(0)).executes(ctx -> {
                                    PlayerSession s = session(ctx);
                                    if (s == null) return 0;
                                    String mob = StringArgumentType.getString(ctx, "mob");
                                    if (pg.codex().setKills(s, mob, LongArgumentType.getLong(ctx, "kills")) == 0) return unknown(ctx, mob);
                                    send(ctx.getSource().getSender(), "progression.admin.done");
                                    return 1;
                                })))))
                        .then(Commands.literal("lore").then(target().then(id("id", lore).executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            String id = StringArgumentType.getString(ctx, "id");
                            if (!pg.ctx().content().loreMap().containsKey(id)) return unknown(ctx, id);
                            pg.codex().unlockLore(s, id, true);
                            send(ctx.getSource().getSender(), "progression.admin.done");
                            return 1;
                        })))))
                .then(Commands.literal("achievement")
                        .then(Commands.literal("grant").then(target().then(id("id", achievements)
                                .executes(ctx -> grantAchievement(ctx, Integer.MAX_VALUE))
                                .then(Commands.argument("tier", IntegerArgumentType.integer(1, 3))
                                        .executes(ctx -> grantAchievement(ctx, IntegerArgumentType.getInteger(ctx, "tier")))))))
                        .then(Commands.literal("reset").then(target()
                                .then(Commands.literal("all").executes(ctx -> {
                                    PlayerSession s = session(ctx);
                                    if (s == null) return 0;
                                    pg.achievements().resetAll(s);
                                    send(ctx.getSource().getSender(), "progression.admin.done");
                                    return 1;
                                }))
                                .then(id("id", achievements).executes(ctx -> {
                                    PlayerSession s = session(ctx);
                                    if (s == null) return 0;
                                    String id = StringArgumentType.getString(ctx, "id");
                                    AchievementDef d = pg.achievements().def(id);
                                    if (d == null) return unknown(ctx, id);
                                    pg.achievements().reset(s, d);
                                    send(ctx.getSource().getSender(), "progression.admin.done");
                                    return 1;
                                })))))
                .then(Commands.literal("title")
                        .then(Commands.literal("grant").then(target().then(id("id", titles).executes(ctx -> title(ctx, true)))))
                        .then(Commands.literal("revoke").then(target().then(id("id", titles).executes(ctx -> title(ctx, false))))))
                .then(Commands.literal("reputation")
                        .then(Commands.literal("add").then(target().then(id("faction", factions)
                                .then(Commands.argument("amount", IntegerArgumentType.integer(-100000, 100000)).executes(ctx -> reputation(ctx, true))))))
                        .then(Commands.literal("set").then(target().then(id("faction", factions)
                                .then(Commands.argument("amount", IntegerArgumentType.integer(-100000, 100000)).executes(ctx -> reputation(ctx, false))))))
                        .then(Commands.literal("reset").then(target().executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            pg.reputation().reset(s);
                            send(ctx.getSource().getSender(), "progression.admin.done");
                            return 1;
                        }))))
                .then(Commands.literal("season")
                        .then(Commands.literal("points").then(target().then(Commands.argument("points", LongArgumentType.longArg(0, 10_000_000)).executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            if (!pg.seasons().setPoints(s, LongArgumentType.getLong(ctx, "points"))) {
                                send(ctx.getSource().getSender(), "progression.admin.no_season");
                                return 0;
                            }
                            send(ctx.getSource().getSender(), "progression.admin.done");
                            return 1;
                        }))))
                        .then(Commands.literal("reset").then(target().executes(ctx -> {
                            PlayerSession s = session(ctx);
                            if (s == null) return 0;
                            pg.seasons().resetCurrent(s);
                            send(ctx.getSource().getSender(), "progression.admin.done");
                            return 1;
                        }))))
                .then(Commands.literal("states").then(target().executes(ctx -> {
                    PlayerSession s = session(ctx);
                    if (s == null) return 0;
                    pg.achievements().evaluateStates(s, true);
                    send(ctx.getSource().getSender(), "progression.admin.done");
                    return 1;
                })))
                .build();
    }

    private PlayerSession session(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Player target = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
        PlayerSession s = pg.ctx().session(target);
        if (s == null) send(ctx.getSource().getSender(), "progression.admin.no_character", Text.ph("player", target.getName()));
        return s;
    }

    private int unknown(CommandContext<CommandSourceStack> ctx, String id) {
        send(ctx.getSource().getSender(), "progression.admin.unknown", Text.ph("id", id));
        return 0;
    }

    private int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        CommandSender to = ctx.getSource().getSender();
        send(to, "progression.admin.info.header", Text.ph("player", s.player().getName()));
        send(to, "progression.admin.info.paragon", Text.ph("paragon", pg.paragon().paragon(s)), Text.ph("spent", pg.paragon().spent(s)),
                Text.ph("keystones", pg.paragon().keystones(s).size()));
        send(to, "progression.admin.info.codex", Text.ph("monsters", pg.codex().monstersSeen(s)), Text.ph("items", pg.codex().itemsFound(s, null)),
                Text.ph("lore", pg.codex().loreCount(s)));
        send(to, "progression.admin.info.achievements", Text.ph("points", Formats.integer(pg.achievements().points(s))),
                Text.ph("tiers", pg.achievements().unlockedTiers(s, null)), Text.ph("slots", s.account().unlockedSlots()));
        String eq = pg.titles().equipped(s);
        send(to, "progression.admin.info.titles", Text.ph("owned", pg.titles().ownedCount(s)), Text.ph("equipped", eq == null ? "-" : eq),
                Text.ph("tokens", pg.achievements().tokens(s)));
        for (FactionDef f : pg.reputation().factions()) {
            send(to, "progression.admin.info.reputation", Text.ph("faction", f.name()), Text.ph("value", pg.reputation().value(s, f)),
                    Text.ph("rank", pg.reputation().rank(s, f)), Text.ph("best", pg.reputation().best(s, f)));
        }
        var d = pg.seasons().active();
        send(to, "progression.admin.info.season", Text.ph("season", d == null ? "-" : d.id()), Text.ph("points", pg.seasons().points(s)),
                Text.ph("tier", pg.seasons().tier(s)));
        return 1;
    }

    private int open(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        String menu = StringArgumentType.getString(ctx, "menu").toLowerCase(Locale.ROOT);
        if (!hooks.open(s.player(), menu, null, null)) return unknown(ctx, menu);
        return 1;
    }

    /**
     * Grants exactly enough XP (admin source, through {@code LevelService}) for {@code levels} more paragon levels, so the
     * real level-up path runs: {@code LevelUpEvent}, {@code PARAGON_UP}, board unlock notices and state achievements.
     */
    private int paragon(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        CommandSender to = ctx.getSource().getSender();
        if (s.level() < gg.resona.core.balance.Balance.MAX_LEVEL) {
            send(to, "progression.admin.paragon_need_max", Text.ph("level", gg.resona.core.balance.Balance.MAX_LEVEL));
            return 0;
        }
        int levels = IntegerArgumentType.getInteger(ctx, "levels");
        int p = s.character().paragon();
        long need = -s.character().paragonXp();
        for (int i = 0; i < levels; i++) need += gg.resona.core.balance.Balance.paragonXpToNext(p + i);
        if (need > 0) pg.ctx().plugin.levels().grant(s, need, gg.resona.profile.LevelService.Source.ADMIN);
        send(to, "progression.admin.paragon", Text.ph("player", s.player().getName()), Text.ph("paragon", pg.paragon().paragon(s)),
                Text.ph("points", pg.paragon().points(s)));
        return 1;
    }

    private int grantAchievement(CommandContext<CommandSourceStack> ctx, int tiers) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        String id = StringArgumentType.getString(ctx, "id");
        AchievementDef d = pg.achievements().def(id);
        if (d == null) return unknown(ctx, id);
        boolean changed = pg.achievements().grant(s, d, Math.min(tiers, d.tiers().size()));
        send(ctx.getSource().getSender(), changed ? "progression.admin.done" : "progression.admin.nothing");
        return 1;
    }

    private int title(CommandContext<CommandSourceStack> ctx, boolean grant) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        String id = StringArgumentType.getString(ctx, "id");
        TitleDef d = pg.titles().def(id);
        if (d == null) return unknown(ctx, id);
        boolean changed = grant ? pg.titles().grant(s, id) : pg.titles().revoke(s, id);
        send(ctx.getSource().getSender(), changed ? "progression.admin.done" : "progression.admin.nothing");
        return 1;
    }

    private int reputation(CommandContext<CommandSourceStack> ctx, boolean add) throws CommandSyntaxException {
        PlayerSession s = session(ctx);
        if (s == null) return 0;
        String id = StringArgumentType.getString(ctx, "faction");
        FactionDef f = pg.reputation().faction(id);
        if (f == null) return unknown(ctx, id);
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        if (add) pg.reputation().add(s, f.id(), amount, "admin", true);
        else pg.reputation().set(s, f, amount);
        send(ctx.getSource().getSender(), "progression.admin.reputation", Text.ph("faction", f.name()), Text.ph("value", pg.reputation().value(s, f)),
                Text.ph("rank", f.rankName(pg.reputation().rank(s, f))));
        return 1;
    }
}
