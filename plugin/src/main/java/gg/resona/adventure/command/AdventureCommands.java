package gg.resona.adventure.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.adventure.Adv;
import gg.resona.adventure.Sites;
import gg.resona.adventure.event.ActiveEvent;
import gg.resona.adventure.event.EventDirector;
import gg.resona.adventure.menu.AdventureMenu;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.adventure.model.VariantDef;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.adventure.puzzle.PuzzleService;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.treasure.TreasureService;
import gg.resona.adventure.variant.VariantService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collection;
import java.util.function.Supplier;

/** {@code /모험} (journal) and {@code /rpgadv} (admin: events, maps, puzzle sites, variants). */
public final class AdventureCommands {

    private final Adv adv;
    private final EventDirector events;
    private final TreasureService treasure;
    private final PuzzleService puzzles;
    private final VariantService variants;
    private final Sites sites;

    public AdventureCommands(Adv adv, EventDirector events, TreasureService treasure, PuzzleService puzzles,
                             VariantService variants, Sites sites) {
        this.adv = adv;
        this.events = events;
        this.treasure = treasure;
        this.puzzles = puzzles;
        this.variants = variants;
        this.sites = sites;
    }

    private static void send(CommandSender to, String key, TagResolver... r) {
        to.sendMessage(Messages.get(key, r));
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Supplier<Collection<String>> ids) {
        return (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String id : ids.get()) if (id.startsWith(rem)) b.suggest(id);
            return b.buildFuture();
        };
    }

    public LiteralCommandNode<CommandSourceStack> player(String literal) {
        return Commands.literal(literal)
                .requires(src -> src.getSender() instanceof Player)
                .executes(ctx -> {
                    Player p = (Player) ctx.getSource().getSender();
                    if (adv.session(p) == null) {
                        send(p, "adventure.command.no_character");
                        return 0;
                    }
                    new AdventureMenu(p, adv, events, AdventureMenu.Tab.EVENTS).open();
                    return 1;
                }).build();
    }

    public LiteralCommandNode<CommandSourceStack> admin() {
        return Commands.literal("rpgadv")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("status").executes(this::status))
                .then(Commands.literal("event")
                        .then(Commands.literal("list").executes(this::eventList))
                        .then(Commands.literal("start").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> adv.events.asMap().keySet())).executes(this::eventStart)))
                        .then(Commands.literal("stop").then(Commands.argument("instance", StringArgumentType.word())
                                .suggests(suggest(() -> java.util.stream.Stream.concat(java.util.stream.Stream.of("last"), events.active().stream().map(e -> e.instance)).toList()))
                                .executes(ctx -> eventStop(ctx, false))))
                        .then(Commands.literal("win").then(Commands.argument("instance", StringArgumentType.word())
                                .suggests(suggest(() -> java.util.stream.Stream.concat(java.util.stream.Stream.of("last"), events.active().stream().map(e -> e.instance)).toList()))
                                .executes(ctx -> eventStop(ctx, true))))
                        .then(Commands.literal("clear").executes(ctx -> {
                            events.stopAll();
                            send(ctx.getSource().getSender(), "adventure.admin.event.cleared");
                            return 1;
                        })))
                .then(Commands.literal("map")
                        .then(Commands.literal("give").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> adv.maps.asMap().keySet())).executes(this::mapGive)))
                        .then(Commands.literal("here").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> adv.maps.asMap().keySet())).executes(this::mapHere))))
                .then(Commands.literal("puzzle")
                        .then(Commands.literal("list").executes(ctx -> {
                            for (String l : puzzles.describe()) ctx.getSource().getSender().sendMessage(Text.mm("<c:muted>" + Text.escape(l)));
                            return 1;
                        }))
                        .then(Commands.literal("place").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> adv.puzzles.asMap().keySet())).executes(this::puzzlePlace)))
                        .then(Commands.literal("clear").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> adv.puzzles.asMap().keySet())).executes(this::puzzleClear)))
                        .then(Commands.literal("tp").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> adv.puzzles.asMap().keySet())).executes(this::puzzleTp))))
                .then(Commands.literal("sites").executes(ctx -> {
                    CommandSender to = ctx.getSource().getSender();
                    to.sendMessage(Text.mm("<c:text>dig sites (checking, results follow) · random spots " + Text.escape(treasure.spots().stats())));
                    treasure.checkSites(to);
                    for (PuzzleDef def : adv.puzzles.all()) {
                        String r = puzzles.siteReport().getOrDefault(def.id(), "not visited since enable");
                        to.sendMessage(Text.mm("<c:muted>puzzle." + def.id() + " " + Text.escape(r)));
                    }
                    return 1;
                }))
                .then(Commands.literal("variant")
                        .then(Commands.literal("spawn").then(Commands.argument("id", StringArgumentType.word())
                                .suggests(suggest(() -> adv.variants.asMap().keySet())).executes(this::variantSpawn))))
                .build();
    }

    private int status(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        send(s, "adventure.admin.status", Text.ph("events", events.active().size()), Text.ph("variants", variants.variantsAlive()),
                Text.ph("digs", treasure.pendingDigs()), Text.ph("defs", adv.events.size()), Text.ph("maps", adv.maps.size()),
                Text.ph("puzzles", adv.puzzles.size()), Text.ph("variant_defs", adv.variants.size()));
        return 1;
    }

    private int eventList(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        long now = System.currentTimeMillis();
        if (events.active().isEmpty()) send(s, "adventure.admin.event.none");
        for (ActiveEvent e : events.active()) {
            Location l = e.markerLocation();
            send(s, "adventure.admin.event.line", Text.ph("instance", e.instance), Text.ph("id", e.def.id()), Text.ph("zone", e.zone),
                    Text.ph("x", l.getBlockX()), Text.ph("z", l.getBlockZ()), Text.ph("left", e.secondsLeft(now)), Text.ph("status", e.statusLine()));
        }
        return 1;
    }

    private Player player(CommandContext<CommandSourceStack> ctx) {
        if (ctx.getSource().getSender() instanceof Player p) return p;
        send(ctx.getSource().getSender(), "adventure.admin.player_only");
        return null;
    }

    private int eventStart(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        if (p == null) return 0;
        WorldEventDef def = adv.events.find(StringArgumentType.getString(ctx, "id")).orElse(null);
        if (def == null) {
            send(p, "adventure.admin.unknown");
            return 0;
        }
        String zone = adv.zoneId(p.getLocation());
        if (zone == null) zone = def.zones().getFirst();
        Location at = events.place(p.getLocation(), zone, 10, 24);
        if (at == null) at = ActiveEvent.ground(p.getWorld(), p.getX() + 12, p.getZ());
        if (at == null) {
            send(p, "adventure.admin.event.no_spot");
            return 0;
        }
        ActiveEvent ev = events.start(def, at, zone);
        if (ev == null) {
            send(p, "adventure.admin.event.refused");
            return 0;
        }
        send(p, "adventure.admin.event.started", Text.ph("instance", ev.instance), Text.ph("id", def.id()));
        return 1;
    }

    private int eventStop(CommandContext<CommandSourceStack> ctx, boolean win) {
        String inst = StringArgumentType.getString(ctx, "instance");
        // "last" = the most recently started running event (scripts and QA cannot know the random instance id)
        if ("last".equals(inst)) {
            ActiveEvent latest = null;
            for (ActiveEvent e : events.active()) latest = e;
            if (latest != null) inst = latest.instance;
        }
        boolean ok = events.stop(inst, win);
        send(ctx.getSource().getSender(), ok ? "adventure.admin.event.stopped" : "adventure.admin.unknown", Text.ph("instance", inst));
        return ok ? 1 : 0;
    }

    private int mapGive(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        if (p == null) return 0;
        TreasureMapDef def = adv.maps.find(StringArgumentType.getString(ctx, "id")).orElse(null);
        if (def == null) {
            send(p, "adventure.admin.unknown");
            return 0;
        }
        ItemStack map = treasure.create(def);
        if (map == null) {
            send(p, "adventure.admin.map.no_site");
            return 0;
        }
        adv.items().give(p, map);
        TreasureService.MapData d = treasure.read(map);
        send(p, "adventure.admin.map.given", Text.ph("id", def.id()), Text.ph("x", Math.round(d.x())), Text.ph("z", Math.round(d.z())));
        return 1;
    }

    /** A map that points a few blocks from where the admin stands (testing the dig flow). */
    private int mapHere(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        if (p == null) return 0;
        TreasureMapDef def = adv.maps.find(StringArgumentType.getString(ctx, "id")).orElse(null);
        if (def == null) {
            send(p, "adventure.admin.unknown");
            return 0;
        }
        ItemStack map = adv.items().create(def.item(), 1);
        Location at = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(8));
        var data = new TreasureService.MapData(def.id(), "admin", p.getWorld().getName(), at.getX(), at.getZ(), java.util.UUID.randomUUID().toString());
        map.editMeta(m -> m.getPersistentDataContainer().set(TreasureService.KEY, PersistentDataType.STRING, data.encode()));
        adv.items().give(p, map);
        send(p, "adventure.admin.map.given", Text.ph("id", def.id()), Text.ph("x", Math.round(data.x())), Text.ph("z", Math.round(data.z())));
        return 1;
    }

    private int puzzlePlace(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        if (p == null) return 0;
        String id = StringArgumentType.getString(ctx, "id");
        if (!adv.puzzles.contains(id)) {
            send(p, "adventure.admin.unknown");
            return 0;
        }
        Location at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
        sites.setMarker("puzzle." + id, at);
        puzzles.forgetOrigin(id);
        send(p, "adventure.admin.puzzle.placed", Text.ph("id", id), Text.ph("x", at.getBlockX()), Text.ph("y", at.getBlockY()),
                Text.ph("z", at.getBlockZ()));
        return 1;
    }

    private int puzzleClear(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        boolean ok = sites.clearMarker("puzzle." + id);
        puzzles.forgetOrigin(id);
        send(ctx.getSource().getSender(), ok ? "adventure.admin.puzzle.cleared" : "adventure.admin.unknown", Text.ph("id", id));
        return ok ? 1 : 0;
    }

    private int puzzleTp(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        if (p == null) return 0;
        String id = StringArgumentType.getString(ctx, "id");
        Location o = adv.puzzles.find(id).map(d -> puzzles.origin(d, System.currentTimeMillis())).orElse(null);
        if (o == null) {
            send(p, "adventure.admin.puzzle.unplaced", Text.ph("id", id));
            return 0;
        }
        if (Double.isNaN(o.getY())) o.setY(o.getWorld().getHighestBlockYAt(o.getBlockX(), o.getBlockZ()) + 1);
        p.teleport(o.add(0, 0, 6));
        return 1;
    }

    private int variantSpawn(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        if (p == null) return 0;
        VariantDef v = adv.variants.find(StringArgumentType.getString(ctx, "id")).orElse(null);
        if (v == null) {
            send(p, "adventure.admin.unknown");
            return 0;
        }
        Location at = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(5));
        MobView m = adv.mobs().spawn(v.id(), at, adv.levelAt(at), SpawnOptions.builder().zone(adv.mobs().zoneAt(at)).build()).orElse(null);
        if (m == null) {
            send(p, "adventure.admin.unknown");
            return 0;
        }
        variants.look(m.entity(), v);
        send(p, "adventure.admin.variant.spawned", Text.ph("name", Text.mm(m.name())));
        return 1;
    }
}
