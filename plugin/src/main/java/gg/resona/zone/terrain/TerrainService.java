package gg.resona.zone.terrain;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.ResonaPlugin;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The loaded RESONA world: model, raster, generator and the admin command {@code /rpgworld} (permission
 * {@code resona.admin}, docs/WORLD.md §9):
 * <pre>
 * info                                   terrain facts at your position + generator stats
 * pregen start all|land|region &lt;id&gt;|radius &lt;blocks&gt;   pre-generate chunks (resumable, skips generated)
 * pregen status|pause|resume|cancel
 * tp &lt;site|region|waystone&gt; | tp &lt;x&gt; &lt;z&gt;  teleport onto the ground (or onto a sky island)
 * </pre>
 */
public final class TerrainService {

    private final ResonaPlugin plugin;
    private final World world;
    private final TerrainModel model;
    private final TerrainRaster raster;
    private final ResonaChunkGenerator gen;
    private final ResonaBiomeProvider biomes;
    private final Pregen pregen;

    TerrainService(ResonaPlugin plugin, World world, TerrainModel model, TerrainRaster raster, ResonaChunkGenerator gen,
                   ResonaBiomeProvider biomes) {
        this.plugin = plugin;
        this.world = world;
        this.model = model;
        this.raster = raster;
        this.gen = gen;
        this.biomes = biomes;
        int inflight = plugin.moduleConfig("zone").getInt("terrain.pregen.max-inflight", 48);
        this.pregen = new Pregen(plugin, world, gen, inflight, this::plan);
    }

    public World world() {
        return world;
    }

    public TerrainModel model() {
        return model;
    }

    public TerrainRaster raster() {
        return raster;
    }

    public ResonaChunkGenerator generator() {
        return gen;
    }

    // ------------------------------------------------------------------ pregen planning

    long[] plan(String spec) {
        String[] a = spec.trim().split("\\s+");
        WorldLayout L = model.layout;
        int m = TerrainRaster.MARGIN;
        int cx0 = Math.floorDiv(L.minX - m, 16), cz0 = Math.floorDiv(L.minZ - m, 16);
        int cx1 = Math.floorDiv(L.maxX + m, 16), cz1 = Math.floorDiv(L.maxZ + m, 16);
        switch (a[0]) {
            case "all" -> {
                return Pregen.regionOrder(cx0, cz0, cx1, cz1, k -> true);
            }
            case "land" -> {
                // chunks within 48 blocks (3 chunks) of any land cell: the coast and its near sea, nothing far out
                return Pregen.regionOrder(cx0, cz0, cx1, cz1, k -> nearLand((int) (k >> 32), (int) k, 3));
            }
            case "region" -> {
                int idx = regionIndex(a.length > 1 ? a[1] : "");
                if (idx < 0) return new long[0];
                return Pregen.regionOrder(cx0, cz0, cx1, cz1, k -> regionInChunk((int) (k >> 32), (int) k, idx, 2));
            }
            case "radius" -> {
                int r = Integer.parseInt(a[1]);
                int x = a.length > 3 ? Integer.parseInt(a[2]) : 0, z = a.length > 3 ? Integer.parseInt(a[3]) : 0;
                int c0x = Math.floorDiv(x - r, 16), c1x = Math.floorDiv(x + r, 16);
                int c0z = Math.floorDiv(z - r, 16), c1z = Math.floorDiv(z + r, 16);
                long r2 = (long) (r + 8) * (r + 8);
                return Pregen.regionOrder(c0x, c0z, c1x, c1z, k -> {
                    long dx = ((k >> 32) << 4) + 8 - x, dz = (((int) k) << 4) + 8 - z;
                    return dx * dx + dz * dz <= r2;
                });
            }
            default -> {
                return new long[0];
            }
        }
    }

    private boolean nearLand(int cx, int cz, int pad) {
        for (int z = (cz - pad) * 16; z < (cz + 1 + pad) * 16; z += TerrainRaster.CELL * 2) {
            for (int x = (cx - pad) * 16; x < (cx + 1 + pad) * 16; x += TerrainRaster.CELL * 2) {
                if (raster.region(x, z) >= 0 && !raster.wet(x, z)) return true;
            }
        }
        return false;
    }

    private boolean regionInChunk(int cx, int cz, int idx, int pad) {
        for (int z = (cz - pad) * 16; z < (cz + 1 + pad) * 16; z += TerrainRaster.CELL) {
            for (int x = (cx - pad) * 16; x < (cx + 1 + pad) * 16; x += TerrainRaster.CELL) {
                if (raster.region(x, z) == idx) return true;
            }
        }
        return false;
    }

    private int regionIndex(String id) {
        for (int i = 0; i < model.regionCount(); i++) if (model.regionId(i).equals(id)) return i;
        return -1;
    }

    // ------------------------------------------------------------------ commands

    void registerCommands() {
        SuggestionProvider<CommandSourceStack> places = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (String s : placeIds()) if (s.startsWith(rem)) b.suggest(s);
            return b.buildFuture();
        };
        SuggestionProvider<CommandSourceStack> regions = (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            for (int i = 0; i < model.regionCount(); i++) if (model.regionId(i).startsWith(rem)) b.suggest(model.regionId(i));
            return b.buildFuture();
        };
        LiteralCommandNode<CommandSourceStack> node = Commands.literal("rpgworld")
                .requires(src -> src.getSender().hasPermission("resona.admin"))
                .then(Commands.literal("info").executes(this::info))
                .then(Commands.literal("pregen")
                        .then(Commands.literal("start")
                                .then(Commands.literal("all").executes(ctx -> startPregen(ctx, "all")))
                                .then(Commands.literal("land").executes(ctx -> startPregen(ctx, "land")))
                                .then(Commands.literal("region").then(Commands.argument("id", StringArgumentType.word()).suggests(regions)
                                        .executes(ctx -> startPregen(ctx, "region " + StringArgumentType.getString(ctx, "id")))))
                                .then(Commands.literal("radius").then(Commands.argument("blocks", IntegerArgumentType.integer(16, 4000))
                                        .executes(ctx -> {
                                            Location l = ctx.getSource().getLocation();
                                            return startPregen(ctx, "radius " + IntegerArgumentType.getInteger(ctx, "blocks") + " "
                                                    + l.getBlockX() + " " + l.getBlockZ());
                                        }))))
                        .then(Commands.literal("status").executes(ctx -> say(ctx, pregen.status())))
                        .then(Commands.literal("pause").executes(ctx -> {
                            pregen.pause();
                            return say(ctx, "pregen paused");
                        }))
                        .then(Commands.literal("resume").executes(ctx -> say(ctx, pregen.resume(ctx.getSource().getSender())
                                ? "pregen resumed" : "no saved pregen job")))
                        .then(Commands.literal("cancel").executes(ctx -> {
                            pregen.cancel();
                            return say(ctx, "pregen cancelled");
                        })))
                .then(Commands.literal("build")
                        .then(Commands.literal("status").executes(this::buildStatus))
                        .then(Commands.literal("rebuild").then(Commands.argument("target", StringArgumentType.word()).suggests(places)
                                .executes(ctx -> buildRebuild(ctx, StringArgumentType.getString(ctx, "target"))))))
                .then(Commands.literal("tp")
                        .then(Commands.argument("place", StringArgumentType.word()).suggests(places).executes(this::tpPlace))
                        .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> tp(ctx, IntegerArgumentType.getInteger(ctx, "x") + 0.5, IntegerArgumentType.getInteger(ctx, "z") + 0.5, false)))))
                .build();
        plugin.commands().register(node, "RESONA world: terrain info, pre-generation, teleport", "rworld");
    }

    private int buildStatus(CommandContext<CommandSourceStack> ctx) {
        gg.resona.zone.build.StructureService b = gg.resona.zone.build.StructureService.current();
        if (b == null) return say(ctx, "structure builder is not running (RPG world not main?)");
        for (String line : b.statusLines()) ctx.getSource().getSender().sendMessage(Component.text(line, NamedTextColor.GRAY));
        return Command.SINGLE_SUCCESS;
    }

    private int buildRebuild(CommandContext<CommandSourceStack> ctx, String target) {
        gg.resona.zone.build.StructureService b = gg.resona.zone.build.StructureService.current();
        if (b == null) return say(ctx, "structure builder is not running (RPG world not main?)");
        return say(ctx, "queued " + b.ensure(target.toLowerCase(Locale.ROOT), true) + " site(s) for rebuild");
    }

    private int startPregen(CommandContext<CommandSourceStack> ctx, String spec) {
        pregen.start(spec, ctx.getSource().getSender());
        return Command.SINGLE_SUCCESS;
    }

    private int say(CommandContext<CommandSourceStack> ctx, String m) {
        ctx.getSource().getSender().sendMessage(Component.text("[RESONA] " + m, NamedTextColor.GRAY));
        return Command.SINGLE_SUCCESS;
    }

    private int info(CommandContext<CommandSourceStack> ctx) {
        CommandSender s = ctx.getSource().getSender();
        Location l = ctx.getSource().getLocation();
        int x = l.getBlockX(), z = l.getBlockZ();
        TerrainModel.Column c = new TerrainModel.Column();
        model.sample(x, z, c);
        List<String> lines = new ArrayList<>();
        lines.add(String.format("world %s  layout %s  model v%d", world.getName(), model.layout.hash, TerrainModel.VERSION));
        lines.add(String.format("at %d %d: region %s  biome %s (block %s)  ground %d  water %s%s", x, z,
                c.region >= 0 ? model.regionId(c.region) : "-", raster.biome(x, z).key(),
                l.getWorld() == world ? world.getBiome(x, l.getBlockY(), z).getKey().asString() : "-",
                c.top(), c.water == TerrainModel.NONE ? "-" : String.valueOf(c.water), c.frozenLake ? " (frozen)" : ""));
        lines.add(String.format("border %.1f  coast %.1f  crater r %.0f  rock %.2f  road %s  site %s%s", c.border, c.coast, c.craterR, c.rock,
                c.roadClass > 0 && c.roadD < c.roadHalf ? model.roadId(c.road) + (c.roadSpan ? " (span)" : "") : "-",
                c.site == -2 ? "hub" : c.site >= 0 ? model.siteDef(c.site).id() : "-",
                Double.isNaN(c.skyTop) ? "" : String.format("  sky island %s top %.0f bottom %.0f", model.skyIslandId(c.skyIsland), c.skyTop, c.skyBottom)));
        lines.add(String.format("generator: %d chunks, %.2f ms/chunk terrain; raster %.1f MB (%d ms); biomes from datapack: %s",
                gen.generatedChunks(), gen.meanChunkMillis(), raster.bytes() / 1048576.0, raster.buildMillis, biomes.complete()));
        lines.add(pregen.status());
        for (String line : lines) s.sendMessage(Component.text(line, NamedTextColor.GRAY));
        return Command.SINGLE_SUCCESS;
    }

    private List<String> placeIds() {
        List<String> out = new ArrayList<>();
        out.add("hub");
        for (int i = 0; i < model.regionCount(); i++) out.add(model.regionId(i));
        for (WorldLayout.Site st : model.layout.sites) out.add(st.id());
        for (WorldLayout.Waystone w : model.layout.waystones) out.add(w.id());
        for (WorldLayout.SkyIsland si : model.layout.skyIslands) out.add(si.id());
        return out;
    }

    private int tpPlace(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "place").toLowerCase(Locale.ROOT);
        WorldLayout L = model.layout;
        if (id.equals("hub")) return tp(ctx, 0.5, 8.5, false);
        for (WorldLayout.Site s : L.sites) if (s.id().equals(id)) return tp(ctx, s.x() + 0.5, s.z() + 0.5, false);
        for (WorldLayout.Waystone w : L.waystones) if (w.id().equals(id)) return tp(ctx, w.x() + 3.5, w.z() + 0.5, false);
        for (WorldLayout.SkyIsland si : L.skyIslands) if (si.id().equals(id)) return tp(ctx, si.x() + 0.5, si.z() + 0.5, true);
        int r = regionIndex(id);
        if (r >= 0) {
            WorldLayout.Region reg = L.regions.get(r);
            if (reg.sky() && !L.skyIslands.isEmpty()) {
                WorldLayout.SkyIsland si = L.skyIslands.getFirst();
                return tp(ctx, si.x() + 0.5, si.z() + 0.5, true);
            }
            if (!reg.seeds().isEmpty()) return tp(ctx, reg.seeds().getFirst().x() + 0.5, reg.seeds().getFirst().z() + 0.5, false);
            if (reg.crater()) return tp(ctx, L.crater.cx() + 0.5, L.crater.cz() + 0.5, false);
        }
        return say(ctx, "unknown place '" + id + "'");
    }

    private int tp(CommandContext<CommandSourceStack> ctx, double x, double z, boolean sky) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return say(ctx, "players only");
        world.getChunkAtAsync((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4, true).thenAccept(ch -> {
            int y = world.getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z), HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
            Location to = new Location(world, x, y, z, p.getLocation().getYaw(), p.getLocation().getPitch());
            p.teleportAsync(to);
        });
        return Command.SINGLE_SUCCESS;
    }
}
