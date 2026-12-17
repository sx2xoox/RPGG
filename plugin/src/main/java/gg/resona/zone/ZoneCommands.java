package gg.resona.zone;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.service.CommandRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.model.PoiDef;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.zone.model.ZoneDef;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin command {@code /rpgzone} (alias {@code /rzone}):
 * <pre>
 * info                         zone stack, level, rules, nearby points and waystones at your position
 * list                         every zone with type, levels and shape
 * tp &lt;zone&gt;                    teleport to a zone's center (on the ground)
 * anchors                      hub anchors
 * rebuild hub|waystones        regenerate the hub / every shrine in place
 * setwaystone &lt;id&gt; &lt;name...&gt;   place a waystone here (runtime override file) and build it
 * unlock &lt;player&gt; [waystone]   activate one or all waystones for a player's character
 * </pre>
 */
final class ZoneCommands {

    private final ZoneModule module;
    private final ZoneService zones;
    private final WaystoneService waystones;

    ZoneCommands(ZoneModule module, ZoneService zones, WaystoneService waystones) {
        this.module = module;
        this.zones = zones;
        this.waystones = waystones;
    }

    void register(CommandRegistry registry) {
        SuggestionProvider<CommandSourceStack> zoneIds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (ZoneDef z : zones.zones()) if (z.id().startsWith(rem)) b.suggest(z.id());
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> waystoneIds = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (WaystoneDef d : waystones.waystones()) if (d.id().startsWith(rem)) b.suggest(d.id());
            if ("all".startsWith(rem)) b.suggest("all");
            return b.buildFuture();
        };
        LiteralCommandNode<CommandSourceStack> node = Commands.literal("rpgzone")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("info").executes(this::info))
                .then(Commands.literal("list").executes(this::list))
                .then(Commands.literal("anchors").executes(this::anchors))
                .then(Commands.literal("tp")
                        .then(Commands.argument("zone", StringArgumentType.word()).suggests(zoneIds).executes(this::tp)))
                .then(Commands.literal("rebuild")
                        .then(Commands.literal("hub").executes(ctx -> rebuild(ctx, true)))
                        .then(Commands.literal("waystones").executes(ctx -> rebuild(ctx, false))))
                .then(Commands.literal("setwaystone")
                        .then(Commands.argument("id", StringArgumentType.word()).suggests(waystoneIds)
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(this::setWaystone))))
                .then(Commands.literal("unlock")
                        .then(Commands.argument("player", ArgumentTypes.player())
                                .executes(ctx -> unlock(ctx, "all"))
                                .then(Commands.argument("waystone", StringArgumentType.word()).suggests(waystoneIds)
                                        .executes(ctx -> unlock(ctx, StringArgumentType.getString(ctx, "waystone"))))))
                .build();
        registry.register(node, "RESONA 지역·공명 신전 관리 명령", "rzone");
    }

    private static void send(CommandSender to, String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static Player self(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        if (s instanceof Player p) return p;
        s.sendMessage(Messages.get("zone.cmd.players_only"));
        return null;
    }

    private int info(CommandContext<CommandSourceStack> ctx) {
        Player p = self(ctx);
        if (p == null) return 0;
        Location loc = p.getLocation();
        List<ZoneDef> stack = zones.stack(loc);
        send(p, "zone.cmd.info.header", Text.ph("x", loc.getBlockX()), Text.ph("y", loc.getBlockY()), Text.ph("z", loc.getBlockZ()),
                Text.ph("world", loc.getWorld().getName()));
        if (stack.isEmpty()) send(p, "zone.cmd.info.none");
        for (int i = 0; i < stack.size(); i++) {
            ZoneDef z = stack.get(i);
            send(p, i == 0 ? "zone.cmd.info.top" : "zone.cmd.info.under", Text.ph("zone", zones.displayName(z)),
                    Text.ph("id", z.id()), Text.ph("type", z.type().id()), Text.ph("priority", z.priority()),
                    Text.ph("level", z.levelAt(loc.getX(), loc.getZ())));
        }
        if (!stack.isEmpty()) {
            var r = stack.getFirst().rules();
            send(p, "zone.cmd.info.rules", Text.ph("pvp", r.pvp()), Text.ph("spawning", r.mobSpawning()), Text.ph("build", r.build()),
                    Text.ph("fall", r.fallDamage()), Text.ph("flight", r.flight()), Text.ph("enterable", r.enterable()));
        }
        for (PoiDef poi : zones.poisNear(loc)) {
            double d = Math.hypot(poi.x() - loc.getX(), poi.z() - loc.getZ());
            send(p, "zone.cmd.info.poi", Text.ph("poi", Text.mm(poi.name())), Text.ph("id", poi.id()),
                    Text.ph("distance", Math.round(d)), Text.ph("radius", Math.round(poi.radius())));
        }
        WaystoneDef near = null;
        double best = Double.MAX_VALUE;
        for (WaystoneDef d : waystones.waystones()) {
            Location a = waystones.arrival(d.id()).orElse(null);
            if (a == null || a.getWorld() != loc.getWorld()) continue;
            double dist = a.distance(loc);
            if (dist < best) {
                best = dist;
                near = d;
            }
        }
        if (near != null) {
            send(p, "zone.cmd.info.waystone", Text.ph("waystone", Text.mm(near.name())), Text.ph("id", near.id()),
                    Text.ph("distance", Math.round(best)));
        }
        send(p, "zone.cmd.info.build", Text.ph("queue", module.queue().pending()),
                Text.ph("job", module.queue().current() == null ? "-" : module.queue().current()));
        return Command.SINGLE_SUCCESS;
    }

    private int list(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        Collection<ZoneDef> all = zones.zones();
        send(s, "zone.cmd.list.header", Text.ph("count", all.size()), Text.ph("waystones", waystones.waystones().size()),
                Text.ph("pois", zones.pois().size()));
        for (ZoneDef z : all) {
            send(s, z.hasLevel() ? "zone.cmd.list.entry_level" : "zone.cmd.list.entry", Text.ph("zone", zones.displayName(z)),
                    Text.ph("id", z.id()), Text.ph("type", z.type().id()), Text.ph("min", z.levelMin()), Text.ph("max", z.levelMax()),
                    Text.ph("shape", z.shape().describe()));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int anchors(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        Map<String, Location> all = zones.anchors();
        send(s, "zone.cmd.anchors.header", Text.ph("count", all.size()));
        for (Map.Entry<String, Location> e : all.entrySet()) {
            Location l = e.getValue();
            send(s, "zone.cmd.anchors.entry", Text.ph("name", e.getKey()),
                    Text.ph("x", String.format(Locale.ROOT, "%.1f", l.getX())), Text.ph("y", String.format(Locale.ROOT, "%.1f", l.getY())),
                    Text.ph("z", String.format(Locale.ROOT, "%.1f", l.getZ())));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int tp(CommandContext<CommandSourceStack> ctx) {
        Player p = self(ctx);
        if (p == null) return 0;
        String id = StringArgumentType.getString(ctx, "zone");
        ZoneDef z = zones.zone(id).orElse(null);
        if (z == null) {
            send(p, "zone.cmd.unknown_zone", Text.ph("id", id));
            return 0;
        }
        World w = z.world() == null ? module.plugin().mainWorld() : module.plugin().getServer().getWorld(z.world());
        if (w == null) {
            send(p, "zone.cmd.world_missing", Text.ph("world", z.world()));
            return 0;
        }
        double[] c = z.shape().center();
        int bx = (int) Math.floor(c[0]), bz = (int) Math.floor(c[1]);
        w.getChunkAtAsync(bx >> 4, bz >> 4).thenAccept(chunk -> {
            int y = w.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
            p.teleportAsync(new Location(w, bx + 0.5, y, bz + 0.5, p.getYaw(), p.getPitch()));
            send(p, "zone.cmd.tp", Text.ph("zone", zones.displayName(z)));
        });
        return Command.SINGLE_SUCCESS;
    }

    private int rebuild(CommandContext<CommandSourceStack> ctx, boolean hub) {
        CommandSender s = ctx.getSource().getSender();
        if (hub) module.rebuildHub();
        else module.rebuildWaystones();
        send(s, hub ? "zone.cmd.rebuild.hub" : "zone.cmd.rebuild.waystones");
        return Command.SINGLE_SUCCESS;
    }

    private int setWaystone(CommandContext<CommandSourceStack> ctx) {
        Player p = self(ctx);
        if (p == null) return 0;
        String id = StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT);
        if (!gg.resona.core.content.ContentManager.ID_PATTERN.matcher(id).matches()) {
            send(p, "zone.cmd.bad_id", Text.ph("id", id));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        Location loc = p.getLocation();
        ZoneDef z = zones.zoneAt(loc);
        if (z == null || !z.rules().enterable()) {
            send(p, "zone.cmd.setwaystone.no_zone");
            return 0;
        }
        // The arrival point goes on the side the admin looks at (docs/modules/zone.md §7).
        WaystoneDef.Facing facing = switch (gg.resona.zone.worldgen.Dir.of(-Math.sin(Math.toRadians(loc.getYaw())),
                Math.cos(Math.toRadians(loc.getYaw())))) {
            case NORTH -> WaystoneDef.Facing.NORTH;
            case EAST -> WaystoneDef.Facing.EAST;
            case SOUTH -> WaystoneDef.Facing.SOUTH;
            case WEST -> WaystoneDef.Facing.WEST;
        };
        try {
            waystones.putRuntime(id, name, z.id(), loc.getWorld(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(), facing);
        } catch (IOException e) {
            send(p, "zone.cmd.setwaystone.failed", Text.ph("error", e.getMessage()));
            return 0;
        }
        module.refreshWaystones();
        send(p, "zone.cmd.setwaystone.done", Text.ph("id", id), Text.ph("zone", zones.displayName(z)));
        return Command.SINGLE_SUCCESS;
    }

    private int unlock(CommandContext<CommandSourceStack> ctx, String which) throws CommandSyntaxException {
        CommandSender s = ctx.getSource().getSender();
        List<Player> targets = ctx.getArgument("player", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        int n = 0;
        for (Player t : targets) {
            PlayerSession session = module.plugin().sessions().active(t);
            if (session == null) continue;
            for (WaystoneDef d : waystones.waystones()) {
                if (which.equals("all") || which.equals(d.id())) {
                    if (waystones.activate(t, d.id())) n++;
                }
            }
        }
        send(s, "zone.cmd.unlock", Text.ph("count", n), Text.ph("players", targets.size()));
        return Command.SINGLE_SUCCESS;
    }
}
