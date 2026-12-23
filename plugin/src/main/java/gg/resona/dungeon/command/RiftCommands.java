package gg.resona.dungeon.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.dungeon.build.BuildPlan;
import gg.resona.dungeon.build.RiftBuilder;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.data.RiftProgress;
import gg.resona.dungeon.layout.LayoutGenerator;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.dungeon.logic.RiftSeason;
import gg.resona.dungeon.logic.SlotAllocator;
import gg.resona.dungeon.run.FightRecords;
import gg.resona.dungeon.run.RiftManager;
import gg.resona.dungeon.ui.LeaderboardMenu;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Player command {@code /균열} (alias {@code /rift}):
 * <pre>
 * (none)    gate menu near the rift gate, run status inside a rift
 * 포기       leave the current rift (confirm screen)
 * 순위       season leaderboard
 * 정보       keystone, season and this week's modifiers
 * </pre>
 * Admin command {@code /rpgrift} (alias {@code /rrift}):
 * <pre>
 * list                       running instances
 * end &lt;id&gt;                   end a run without rewards
 * start &lt;theme|random&gt; &lt;tier&gt;  open a rift for your party now (no gate, no keystone check, no countdown)
 * keystone &lt;player&gt; &lt;tier&gt;   set a character's keystone
 * test [seed]                generate and validate every theme's layout and blocks
 * room [index]               rooms of your run / teleport to a room (inspection)
 * damage                     sample damage meter and record screen
 * season                     current season and reset time
 * modifiers                  weekly modifier picks and the full pool
 * </pre>
 */
public final class RiftCommands {

    private final ResonaPlugin plugin;
    private final RiftManager mgr;

    public RiftCommands(ResonaPlugin plugin, RiftManager mgr) {
        this.plugin = plugin;
        this.mgr = mgr;
    }

    public void register(CommandRegistry registry) {
        LiteralCommandNode<CommandSourceStack> player = Commands.literal("균열")
                .executes(this::main)
                .then(Commands.literal("포기").executes(ctx -> withPlayer(ctx, mgr::confirmLeave)))
                .then(Commands.literal("순위").executes(ctx -> withPlayer(ctx, this::board)))
                .then(Commands.literal("정보").executes(ctx -> withPlayer(ctx, this::info)))
                .build();
        registry.register(player, "균열 입장·현황·순위", "rift");
        registry.register(Commands.literal(FightRecords.COMMAND)
                .executes(ctx -> withPlayer(ctx, mgr.records()::open)).build(), "마지막 균열·보스 전투의 피해 기록", "damage");

        SuggestionProvider<CommandSourceStack> themes = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            if ("random".startsWith(rem)) b.suggest("random");
            for (ThemeDef t : mgr.themes()) if (t.id().startsWith(rem)) b.suggest(t.id());
            return b.buildFuture();
        };
        LiteralCommandNode<CommandSourceStack> admin = Commands.literal("rpgrift")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("list").executes(this::list))
                .then(Commands.literal("end")
                        .then(Commands.argument("id", LongArgumentType.longArg(1)).executes(this::end)))
                .then(Commands.literal("start")
                        .then(Commands.argument("theme", StringArgumentType.word()).suggests(themes)
                                .then(Commands.argument("tier", IntegerArgumentType.integer(1, 999)).executes(this::start))))
                .then(Commands.literal("keystone")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .then(Commands.argument("tier", IntegerArgumentType.integer(1, 999)).executes(this::keystone))))
                .then(Commands.literal("test").executes(ctx -> test(ctx, 1))
                        .then(Commands.argument("seed", LongArgumentType.longArg()).executes(ctx -> test(ctx, LongArgumentType.getLong(ctx, "seed")))))
                .then(Commands.literal("room").executes(ctx -> withPlayer(ctx, this::rooms))
                        .then(Commands.argument("index", IntegerArgumentType.integer(0, 64)).executes(this::gotoRoom)))
                .then(Commands.literal("damage").executes(ctx -> withPlayer(ctx, mgr.records()::sample)))
                .then(Commands.literal("season").executes(this::season))
                .then(Commands.literal("modifiers").executes(this::modifiers))
                .build();
        registry.register(admin, "RESONA 균열 관리", "rrift");
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private int withPlayer(CommandContext<CommandSourceStack> ctx, java.util.function.Consumer<Player> action) {
        // Executor first so "/execute as <player> run 균열 …" (and command blocks) act on that player.
        Player p = ctx.getSource().getExecutor() instanceof Player ex ? ex
                : ctx.getSource().getSender() instanceof Player snd ? snd : null;
        if (p == null) {
            send(ctx.getSource().getSender(), "dungeon.cmd.players_only");
            return 0;
        }
        action.accept(p);
        return 1;
    }

    // ------------------------------------------------------------------ player

    private int main(CommandContext<CommandSourceStack> ctx) {
        return withPlayer(ctx, p -> {
            if (mgr.busy(p)) {
                mgr.sendStatus(p);
                return;
            }
            Location gate = mgr.gateLocation().orElse(null);
            double r = mgr.config().commandRadius();
            boolean near = gate != null && gate.getWorld() == p.getWorld() && gate.distanceSquared(p.getLocation()) <= r * r;
            if (!near && !p.hasPermission("resona.admin")) {
                send(p, "dungeon.cmd.too_far");
                return;
            }
            mgr.openGate(p);
        });
    }

    private void board(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || !s.hasCharacter()) {
            send(p, "dungeon.gate.no_character");
            return;
        }
        new LeaderboardMenu(p, s, mgr, null).show();
    }

    private void info(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || !s.hasCharacter()) {
            send(p, "dungeon.gate.no_character");
            return;
        }
        RiftProgress pr = mgr.peekProgress(s);
        RiftSeason season = mgr.season();
        send(p, "dungeon.cmd.info.header", Text.ph("season", season.index()));
        send(p, "dungeon.cmd.info.keystone", Text.ph("keystone", mgr.keystone(s)), Text.ph("clears", pr.clears),
                Text.ph("timed", pr.timedClears));
        send(p, "dungeon.cmd.info.reset", Text.ph("time", gg.resona.core.util.Formats.duration(season.remainingMillis(System.currentTimeMillis()) / 1000)));
        List<ModifierDef> mods = mgr.weeklyModifierDefs();
        if (mods.isEmpty()) send(p, "dungeon.cmd.info.no_modifiers");
        for (ModifierDef m : mods) {
            send(p, "dungeon.cmd.info.modifier", Text.ph("name", Text.mm(m.name()).color(Text.color(m.color()))),
                    Text.ph("desc", Text.mm(String.join(" ", m.description()))));
        }
    }

    // ------------------------------------------------------------------ admin

    private int list(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        SlotAllocator slots = mgr.slots();
        send(s, "dungeon.cmd.admin.list_header", Text.ph("active", slots.count(SlotAllocator.State.ACTIVE)),
                Text.ph("cleaning", slots.count(SlotAllocator.State.CLEANING)), Text.ph("capacity", slots.capacity()));
        List<String> lines = mgr.describeRuns();
        if (lines.isEmpty()) send(s, "dungeon.cmd.admin.list_empty");
        for (String l : lines) send(s, "dungeon.cmd.admin.list_line", Text.ph("line", l));
        return 1;
    }

    private int end(CommandContext<CommandSourceStack> ctx) {
        long id = LongArgumentType.getLong(ctx, "id");
        boolean ok = mgr.end(id);
        send(ctx.getSource().getSender(), ok ? "dungeon.cmd.admin.ended" : "dungeon.cmd.admin.no_run", Text.ph("id", id));
        return ok ? 1 : 0;
    }

    private int start(CommandContext<CommandSourceStack> ctx) {
        return withPlayer(ctx, p -> {
            String theme = StringArgumentType.getString(ctx, "theme");
            int tier = IntegerArgumentType.getInteger(ctx, "tier");
            if (!theme.equals("random") && mgr.theme(theme).isEmpty()) {
                send(p, "dungeon.cmd.admin.no_theme", Text.ph("theme", theme));
                return;
            }
            mgr.open(p, theme.equals("random") ? null : theme, Math.min(tier, mgr.config().keystoneCap()), true);
        });
    }

    private int keystone(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        List<Player> targets = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        int tier = IntegerArgumentType.getInteger(ctx, "tier");
        CommandSender s = ctx.getSource().getSender();
        int n = 0;
        for (Player t : targets) {
            PlayerSession ts = plugin.sessions().active(t);
            if (ts == null || !ts.hasCharacter()) continue;
            mgr.setKeystone(ts, tier);
            send(s, "dungeon.cmd.admin.keystone_set", Text.ph("name", t.getName()), Text.ph("keystone", mgr.keystone(ts)));
            n++;
        }
        if (n == 0) send(s, "dungeon.cmd.admin.no_character");
        return n;
    }

    private void rooms(Player p) {
        List<String> lines = mgr.describeRooms(p);
        if (lines.isEmpty()) {
            send(p, "dungeon.cmd.not_in_rift");
            return;
        }
        send(p, "dungeon.cmd.admin.rooms_header", Text.ph("count", lines.size()));
        for (String l : lines) send(p, "dungeon.cmd.admin.list_line", Text.ph("line", l));
    }

    private int gotoRoom(CommandContext<CommandSourceStack> ctx) {
        int index = IntegerArgumentType.getInteger(ctx, "index");
        return withPlayer(ctx, p -> {
            if (!mgr.gotoRoom(p, index)) send(p, "dungeon.cmd.admin.no_room", Text.ph("index", index));
        });
    }

    /** Generates every theme with the seed, checks every block string and reports sizes. */
    private int test(CommandContext<CommandSourceStack> ctx, long seed) {
        CommandSender s = ctx.getSource().getSender();
        int bad = 0;
        for (ThemeDef t : mgr.themes()) {
            try {
                RiftLayout layout = LayoutGenerator.generate(seed, mgr.config().layout());
                BuildPlan plan = new BuildPlan();
                RiftBuilder.build(layout, t.style(), plan);
                plan.seal();
                Set<String> invalid = new HashSet<>();
                for (String block : plan.palette()) {
                    try {
                        Bukkit.createBlockData(block);
                    } catch (IllegalArgumentException e) {
                        invalid.add(block);
                    }
                }
                int[] b = layout.bounds();
                send(s, invalid.isEmpty() ? "dungeon.cmd.admin.test_ok" : "dungeon.cmd.admin.test_bad",
                        Text.ph("theme", t.id()), Text.ph("rooms", layout.rooms().size()), Text.ph("blocks", plan.size()),
                        Text.ph("palette", plan.palette().size()), Text.ph("width", b[2] - b[0] + 1), Text.ph("depth", b[3] - b[1] + 1),
                        Text.ph("fallback", layout.fallback()), Text.ph("invalid", String.join(", ", invalid)));
                if (!invalid.isEmpty()) bad++;
            } catch (RuntimeException e) {
                bad++;
                send(s, "dungeon.cmd.admin.test_error", Text.ph("theme", t.id()), Text.ph("error", String.valueOf(e)));
            }
        }
        send(s, bad == 0 ? "dungeon.cmd.admin.test_done" : "dungeon.cmd.admin.test_failed", Text.ph("count", mgr.themes().size()),
                Text.ph("bad", bad));
        return bad == 0 ? 1 : 0;
    }

    private int season(CommandContext<CommandSourceStack> ctx) {
        RiftSeason season = mgr.season();
        send(ctx.getSource().getSender(), "dungeon.cmd.admin.season", Text.ph("season", season.index()),
                Text.ph("time", gg.resona.core.util.Formats.duration(season.remainingMillis(System.currentTimeMillis()) / 1000)));
        return 1;
    }

    private int modifiers(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        send(s, "dungeon.cmd.admin.modifiers_weekly", Text.ph("ids", String.join(", ", mgr.weeklyModifiers())));
        for (ModifierDef m : mgr.modifierDefs().values()) {
            send(s, "dungeon.cmd.admin.modifier_line", Text.ph("id", m.id()), Text.ph("name", Text.mm(m.name()).color(Text.color(m.color()))),
                    Text.ph("weight", m.weight()), Text.ph("excludes", String.join(", ", m.excludes())));
        }
        return 1;
    }
}
