package gg.resona.activity.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.activity.Act;
import gg.resona.activity.ActivityService;
import gg.resona.activity.arena.ArenaService;
import gg.resona.activity.fishing.TournamentDirector;
import gg.resona.activity.logic.PathPacing;
import gg.resona.activity.menu.ActivityMenu;
import gg.resona.activity.model.RaceDef;
import gg.resona.activity.model.TournamentDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.function.Supplier;

/** {@code /활동} (player) and {@code /rpgact} (admin). */
public final class ActivityCommands {

    private final ActivityService svc;
    private final Act act;

    public ActivityCommands(ActivityService svc) {
        this.svc = svc;
        this.act = svc.act;
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Supplier<Collection<String>> ids) {
        return (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String id : ids.get()) if (id.toLowerCase().startsWith(rem)) b.suggest(id);
            return b.buildFuture();
        };
    }

    private Player player(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getSender() instanceof Player p ? p : null;
    }

    // ------------------------------------------------------------------ player

    public LiteralCommandNode<CommandSourceStack> player(String literal) {
        return Commands.literal(literal)
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> open(ctx, ActivityMenu.Tab.COMMISSIONS))
                .then(Commands.literal("투기장")
                        .executes(ctx -> open(ctx, ActivityMenu.Tab.ARENA))
                        .then(Commands.literal("1대1").executes(ctx -> queue(ctx, ArenaService.Mode.DUEL)))
                        .then(Commands.literal("2대2").executes(ctx -> queue(ctx, ArenaService.Mode.PAIRS)))
                        .then(Commands.literal("취소").executes(ctx -> {
                            Player p = player(ctx);
                            if (p != null) svc.arena.leaveQueue(p);
                            return 1;
                        }))
                        .then(Commands.literal("포기").executes(ctx -> {
                            Player p = player(ctx);
                            if (p != null) svc.arena.forfeit(p);
                            return 1;
                        })))
                .then(Commands.literal("경주")
                        .executes(ctx -> open(ctx, ActivityMenu.Tab.RACES))
                        .then(Commands.literal("그만").executes(ctx -> {
                            Player p = player(ctx);
                            if (p != null && svc.races.running(p)) svc.races.cancel(p, "quit");
                            return 1;
                        })))
                .then(Commands.literal("의뢰").executes(ctx -> open(ctx, ActivityMenu.Tab.COMMISSIONS)))
                .then(Commands.literal("낚시").executes(ctx -> open(ctx, ActivityMenu.Tab.FISHING)))
                .then(Commands.literal("탐험").executes(ctx -> open(ctx, ActivityMenu.Tab.EXPLORE)))
                .build();
    }

    private int open(CommandContext<CommandSourceStack> ctx, ActivityMenu.Tab tab) {
        Player p = player(ctx);
        if (p == null) return 0;
        if (act.session(p) == null) {
            send(p, "activity.command.no_character");
            return 0;
        }
        svc.open(p, tab);
        return 1;
    }

    private int queue(CommandContext<CommandSourceStack> ctx, ArenaService.Mode mode) {
        Player p = player(ctx);
        if (p == null) return 0;
        svc.arena.join(p, mode);
        return 1;
    }

    // ------------------------------------------------------------------ admin

    public LiteralCommandNode<CommandSourceStack> admin() {
        return Commands.literal("rpgact")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("status").executes(this::status))
                .then(Commands.literal("pacing").executes(this::pacing))
                .then(Commands.literal("tournament")
                        .then(Commands.literal("start").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> act.tournaments.asMap().keySet()))
                                .executes(ctx -> tournamentStart(ctx, -1))
                                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 60))
                                        .executes(ctx -> tournamentStart(ctx, IntegerArgumentType.getInteger(ctx, "minutes"))))))
                        .then(Commands.literal("stop").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> act.tournaments.asMap().keySet()))
                                .executes(ctx -> tournamentStop(ctx, true, false))
                                .then(Commands.literal("void").executes(ctx -> tournamentStop(ctx, false, false)))
                                .then(Commands.literal("later").executes(ctx -> tournamentStop(ctx, true, true)))))
                        .then(Commands.literal("claim").executes(ctx -> {
                            Player p = player(ctx);
                            PlayerSession s = p == null ? null : act.session(p);
                            if (s != null) svc.tournaments.claimPending(p, s);
                            return s == null ? 0 : 1;
                        })))
                .then(Commands.literal("commission")
                        .then(Commands.literal("complete").then(Commands.argument("slot", IntegerArgumentType.integer(0, 9)).executes(ctx -> {
                            Player p = player(ctx);
                            boolean ok = p != null && svc.commissions.forceComplete(p, IntegerArgumentType.getInteger(ctx, "slot"));
                            send(ctx.getSource().getSender(), ok ? "activity.admin.done" : "activity.admin.failed");
                            return ok ? 1 : 0;
                        })))
                        .then(Commands.literal("reroll").then(Commands.argument("slot", IntegerArgumentType.integer(0, 9)).executes(ctx -> {
                            Player p = player(ctx);
                            PlayerSession s = act.session(p);
                            boolean ok = s != null && svc.commissions.reroll(s, IntegerArgumentType.getInteger(ctx, "slot"), true);
                            send(ctx.getSource().getSender(), ok ? "activity.admin.done" : "activity.admin.failed");
                            return ok ? 1 : 0;
                        })))
                        .then(Commands.literal("reset").executes(ctx -> {
                            PlayerSession s = act.session(player(ctx));
                            if (s == null) return 0;
                            svc.commissions.reset(s);
                            svc.commissions.ensure(s);
                            send(ctx.getSource().getSender(), "activity.admin.done");
                            return 1;
                        }))
                        .then(Commands.literal("board").executes(ctx -> {
                            Player p = player(ctx);
                            Location at = svc.board == null ? null : svc.board.location();
                            if (p == null || at == null) {
                                send(ctx.getSource().getSender(), "activity.admin.failed");
                                return 0;
                            }
                            p.teleport(at.clone().add(at.getDirection().multiply(3)).setDirection(at.getDirection().multiply(-1)));
                            return 1;
                        })))
                .then(Commands.literal("race")
                        .then(Commands.literal("start").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> act.races.asMap().keySet())).executes(ctx -> raceStart(ctx, true))))
                        .then(Commands.literal("tp").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> act.races.asMap().keySet())).executes(this::raceTp)))
                        .then(Commands.literal("reset").executes(ctx -> {
                            PlayerSession s = act.session(player(ctx));
                            if (s == null) return 0;
                            svc.races.reset(s);
                            send(ctx.getSource().getSender(), "activity.admin.done");
                            return 1;
                        })))
                .then(Commands.literal("arena")
                        .then(Commands.literal("duel").then(Commands.argument("player", StringArgumentType.word())
                                .suggests(suggest(() -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList())).executes(ctx -> {
                                    Player p = player(ctx);
                                    Player o = Bukkit.getPlayerExact(StringArgumentType.getString(ctx, "player"));
                                    boolean ok = p != null && o != null && svc.arena.force(p, o);
                                    send(ctx.getSource().getSender(), ok ? "activity.admin.done" : "activity.admin.failed");
                                    return ok ? 1 : 0;
                                })))
                        .then(Commands.literal("end").executes(ctx -> {
                            Player p = player(ctx);
                            boolean ok = p != null && svc.arena.end(p);
                            send(ctx.getSource().getSender(), ok ? "activity.admin.done" : "activity.admin.failed");
                            return ok ? 1 : 0;
                        }))
                        .then(Commands.literal("tp").executes(ctx -> {
                            Player p = player(ctx);
                            if (p == null || svc.arena.world().world() == null) return 0;
                            svc.arena.world().build(0);
                            p.teleport(svc.arena.world().center(0));
                            return 1;
                        })))
                .then(Commands.literal("fish").then(Commands.argument("item", StringArgumentType.word())
                        .suggests(suggest(() -> act.fish.asMap().keySet())).executes(ctx -> adminFish(ctx, -1))
                        .then(Commands.argument("roll", DoubleArgumentType.doubleArg(0, 0.999))
                                .executes(ctx -> adminFish(ctx, DoubleArgumentType.getDouble(ctx, "roll"))))))
                .then(Commands.literal("explore")
                        .then(Commands.literal("check").executes(ctx -> {
                            Player p = player(ctx);
                            if (p != null) svc.explore.check(p);
                            return 1;
                        }))
                        .then(Commands.literal("reset").executes(ctx -> {
                            PlayerSession s = act.session(player(ctx));
                            if (s == null) return 0;
                            svc.explore.reset(s);
                            send(ctx.getSource().getSender(), "activity.admin.done");
                            return 1;
                        })))
                .build();
    }

    private int status(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        send(to, "activity.admin.status", Text.ph("fish", act.fish.size()), Text.ph("tournaments", act.tournaments.size()),
                Text.ph("commissions", act.commissions.size()), Text.ph("milestones", act.milestones.size()),
                Text.ph("races", act.races.size()), Text.ph("running", svc.tournaments.running().size()),
                Text.ph("queue1", svc.arena.queueSize(ArenaService.Mode.DUEL)), Text.ph("queue2", svc.arena.queueSize(ArenaService.Mode.PAIRS)),
                Text.ph("matches", svc.arena.matches()));
        return 1;
    }

    /** A catch without a rod; {@code roll} in [0, 1) fixes the size draw (0.99 = record class), negative = random. */
    private int adminFish(CommandContext<CommandSourceStack> ctx, double roll) {
        Player p = player(ctx);
        if (p == null) return 0;
        String item = StringArgumentType.getString(ctx, "item");
        String zone = act.zoneId(p.getLocation());
        String z = zone == null ? "" : zone;
        // inside a running tournament's zone the catch counts as from its pool, so the tournament scores it
        TournamentDirector.Running running = svc.tournaments.runningIn(z);
        String table = running != null && !running.def.tables().isEmpty() ? running.def.tables().iterator().next() : "admin";
        double cm = roll < 0 ? svc.fishing.onCatch(p, item, table, z) : svc.fishing.onCatch(p, item, table, z, roll);
        svc.commissions.onFish(p, item, cm);
        return 1;
    }

    /** Hours to the level cap per path with the live configuration (§0.3). */
    private int pacing(CommandContext<CommandSourceStack> ctx) {
        CommandSender to = ctx.getSource().getSender();
        YamlConfiguration prof = act.plugin.moduleConfig("profession");
        PathPacing.Inputs in = PathPacing.Inputs.defaults(prof.getDouble("gather.character-xp", 0.35),
                prof.getDouble("fishing.character-xp", 0.35), prof.getDouble("craft.character-xp", 0.2),
                act.config.winXp(), act.config.lossXp(), act.config.fullMatches(), dailyCommissionXp(), weeklyCommissionXp(), 30);
        for (PathPacing.Path p : PathPacing.paths(in)) {
            send(to, "activity.admin.pacing", Text.ph("path", p.id()), Text.ph("rate", String.format("%.2f", p.perMinute())),
                    Text.ph("hours", String.format("%.1f", p.hours())));
        }
        return 1;
    }

    private double dailyCommissionXp() {
        return act.commissions.all().stream().filter(c -> c.cadence() == gg.resona.activity.model.CommissionDef.Cadence.DAILY)
                .mapToDouble(c -> c.rewards().xp()).average().orElse(0) * act.config.dailyCommissions();
    }

    private double weeklyCommissionXp() {
        return act.commissions.all().stream().filter(c -> c.cadence() == gg.resona.activity.model.CommissionDef.Cadence.WEEKLY)
                .mapToDouble(c -> c.rewards().xp()).average().orElse(0) * act.config.weeklyCommissions();
    }

    private int tournamentStart(CommandContext<CommandSourceStack> ctx, int minutes) {
        TournamentDef d = act.tournaments.find(StringArgumentType.getString(ctx, "id")).orElse(null);
        if (d == null) {
            send(ctx.getSource().getSender(), "activity.admin.unknown");
            return 0;
        }
        long now = act.now();
        long len = minutes > 0 ? minutes * 60_000L : d.durationSeconds() * 1000L;
        boolean ok = svc.tournaments.start(d, now, now + len);
        send(ctx.getSource().getSender(), ok ? "activity.admin.done" : "activity.admin.failed");
        return ok ? 1 : 0;
    }

    private int tournamentStop(CommandContext<CommandSourceStack> ctx, boolean pay, boolean later) {
        boolean ok = svc.tournaments.stop(StringArgumentType.getString(ctx, "id"), pay, later);
        send(ctx.getSource().getSender(), ok ? "activity.admin.done" : "activity.admin.failed");
        return ok ? 1 : 0;
    }

    private int raceStart(CommandContext<CommandSourceStack> ctx, boolean teleport) {
        Player p = player(ctx);
        RaceDef d = act.races.find(StringArgumentType.getString(ctx, "id")).orElse(null);
        if (p == null || d == null) return 0;
        raceTp(ctx);
        boolean ok = svc.races.start(p, d, teleport);
        send(ctx.getSource().getSender(), ok ? "activity.admin.done" : "activity.admin.failed");
        return ok ? 1 : 0;
    }

    private int raceTp(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        RaceDef d = act.races.find(StringArgumentType.getString(ctx, "id")).orElse(null);
        if (p == null || d == null) return 0;
        var w = svc.races.world(d);
        if (w == null) return 0;
        double[] s = svc.races.resolve(d.start());
        w.getChunkAt((int) Math.floor(s[0]) >> 4, (int) Math.floor(s[1]) >> 4).load();
        Location at = svc.races.startLocation(d);
        if (at == null) return 0;
        p.teleport(at);
        return 1;
    }
}
