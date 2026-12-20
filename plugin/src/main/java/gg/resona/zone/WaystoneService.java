package gg.resona.zone;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.text.Glyphs;
import gg.resona.profile.PlayerSession;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.world.PlateBands;
import gg.resona.ui.world.PlateLayout;
import gg.resona.ui.world.PlateStyle;
import gg.resona.ui.world.WorldPlate;
import gg.resona.zone.terrain.ResonaChunkGenerator;
import gg.resona.zone.terrain.TerrainService;
import gg.resona.zone.terrain.WorldBootstrap;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.BuildQueue;
import gg.resona.zone.worldgen.BuiltState;
import gg.resona.zone.worldgen.ShrinePlanner;
import gg.resona.zone.content.WaystoneParser;
import gg.resona.zone.data.ZoneCharacterData;
import gg.resona.zone.menu.WaystoneMenu;
import gg.resona.zone.model.ShrinePalette;
import gg.resona.zone.model.WaystoneDef;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Waystones (공명 신전): shrine placement and generation, per-character activation, respawn points and paid travel
 * with a short channel. Published through {@code plugin.services()}.
 */
public final class WaystoneService implements Listener {

    /** Bump when the shrine plan changes so existing shrines are rebuilt in place. */
    public static final int SHRINE_VERSION = 2;

    private static final Key ACTIVATE_SOUND = Key.key("minecraft:block.beacon.activate");
    private static final Key CHANNEL_SOUND = Key.key("minecraft:block.beacon.ambient");
    private static final Key ARRIVE_SOUND = Key.key("minecraft:block.amethyst_block.resonate");
    private static final Particle.DustOptions CHANNEL_TEAL = new Particle.DustOptions(Color.fromRGB(0x7FE3E0), 0.9f);
    private static final Particle.DustOptions CHANNEL_VIOLET = new Particle.DustOptions(Color.fromRGB(0xB58CF0), 0.9f);
    /**
     * Shrine name plates (docs/modules/npc_presentation.md §5): near band two rows, far band the name alone. Distances
     * are measured from the shrine floor (where players stand), not from the plate 7 blocks up, so the edges are
     * about the walking distance from the centre. Closer than {@code LABEL_EDGES[1]} the plate is not shown: from there
     * the eye is under or just outside the roof and the ceiling slabs cut the plate's lower row whatever its height
     * (critic1/g2b/10, 42). The near plate is lifted {@link #LABEL_LIFT_NEAR} so that it is whole from the first
     * distance it shows at.
     */
    private static final float LABEL_SCALE_NEAR = 1.4f;
    private static final float LABEL_SCALE_FAR = 3.0f;
    private static final float LABEL_LIFT_NEAR = 0.6f;
    private static final double[] LABEL_EDGES = {0, 5, 14, 48};
    private static final Key FAIL_SOUND = Key.key("minecraft:block.note_block.bass");

    /** A waystone with its resolved floor position ({@code floorY} is null until the ground is measured). */
    public record Site(WaystoneDef def, String world, Integer floorY) {
        public boolean resolved() {
            return floorY != null;
        }
    }

    private final ResonaPlugin plugin;
    private final ZoneService zones;
    private final ContentRegistry<WaystoneDef> content;
    private final BuildQueue queue;
    private final File runtimeFile;
    private final Map<UUID, Channel> channels = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private final Map<String, WorldPlate[]> labels = new HashMap<>();
    private volatile Map<String, WaystoneDef> defs = Map.of();
    private volatile Map<String, Site> sites = Map.of();
    private volatile Map<BlockPos, String> blockIndex = Map.of();
    private BukkitTask labelTask;
    private WalletService wallet;

    WaystoneService(ResonaPlugin plugin, ZoneService zones, ContentRegistry<WaystoneDef> content, BuildQueue queue) {
        this.plugin = plugin;
        this.zones = zones;
        this.content = content;
        this.queue = queue;
        this.runtimeFile = new File(plugin.getDataFolder(), "zone/waystones_runtime.yml");
    }

    void start() {
        wallet = plugin.services().find(WalletService.class).orElse(null);
        labelTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickLabels, 40L, 40L);
    }

    void stop() {
        if (labelTask != null) labelTask.cancel();
        for (Channel c : new ArrayList<>(channels.values())) c.cancel(null);
        channels.clear();
        removeLabels();
    }

    // ------------------------------------------------------------------ definitions & sites

    /** Content definitions merged with the runtime override file (runtime wins). */
    void rebuild() {
        Map<String, WaystoneDef> merged = new LinkedHashMap<>(content.asMap());
        merged.putAll(readRuntime());
        defs = Collections.unmodifiableMap(merged);
        Map<String, Site> s = new LinkedHashMap<>();
        Map<String, BuiltState> states = new HashMap<>();
        for (WaystoneDef d : merged.values()) {
            String world = worldName(d);
            Integer floor = d.onGround() ? null : d.y();
            if (floor == null) {
                World w = plugin.getServer().getWorld(world);
                if (w != null) {
                    BuiltState.Shrine rec = states.computeIfAbsent(world, k -> BuiltState.load(w)).shrines.get(d.id());
                    if (rec != null && rec.x == d.x() && rec.z == d.z()) floor = rec.floorY;
                }
            }
            s.put(d.id(), new Site(d, world, floor));
        }
        sites = Collections.unmodifiableMap(s);
        reindex();
        removeLabels();
    }

    private String worldName(WaystoneDef d) {
        return d.world() == null ? plugin.mainWorld().getName() : d.world();
    }

    private void reindex() {
        Map<BlockPos, String> idx = new HashMap<>();
        for (Site s : sites.values()) {
            if (!s.resolved() || !s.world().equals(plugin.mainWorld().getName()) && plugin.getServer().getWorld(s.world()) == null) continue;
            for (int dy : ShrinePlanner.INTERACTIVE_DY) idx.put(blockKey(s.world(), s.def().x(), s.floorY() + dy, s.def().z()), s.def().id());
        }
        blockIndex = Map.copyOf(idx);
    }

    private record BlockPos(String world, int x, int y, int z) {
    }

    private static BlockPos blockKey(String world, int x, int y, int z) {
        return new BlockPos(world, x, y, z);
    }

    /**
     * Measures unresolved positions and builds missing (or outdated) shrines through the build queue.
     *
     * @param force rebuild every shrine even when it is recorded as built
     */
    CompletableFuture<Void> ensureBuilt(boolean force) {
        List<CompletableFuture<?>> jobs = new ArrayList<>();
        for (Site site : sites.values()) {
            World w = plugin.getServer().getWorld(site.world());
            if (w == null || !plugin.isPersistentWorld(w)) continue;
            WaystoneDef d = site.def();
            boolean build = d.build() && zones.config().buildShrines();
            String sig = signature(d);
            BuiltState.Shrine rec = BuiltState.load(w).shrines.get(d.id());
            boolean recorded = rec != null && rec.x == d.x() && rec.z == d.z();
            if (rec != null && !recorded && rec.signature != null) {
                // The definition moved (e.g. the layout-coordinate migration, docs/WORLD.md §11.1): the shrine
                // recorded at the old place is an orphan. Queue its cleanup ahead of the build below, while the
                // record still points at it — if the server stops mid-cleanup, the record is untouched and the
                // next start retries. A null signature means the plugin never finished building it, so there is
                // nothing of ours to remove.
                BuiltState.Shrine orphan = rec;
                jobs.add(queue.submit("waystone " + d.id() + " orphan cleanup", w, orphan.x, orphan.z,
                        world -> orphanPlan(world, orphan, palette(d))));
            }
            if (!force && site.resolved() && (!build || recorded && sig.equals(rec.signature))) continue;
            jobs.add(queue.submit("waystone " + d.id(), w, d.x(), d.z(), world -> {
                int floor = !d.onGround() ? d.y() : recorded ? rec.floorY
                        : world.getHighestBlockYAt(d.x(), d.z(), HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
                BuiltState st = BuiltState.load(world);
                BuiltState.Shrine r = new BuiltState.Shrine();
                r.x = d.x();
                r.z = d.z();
                r.floorY = floor;
                // The signature is recorded once the blocks are placed, so an interrupted build is redone next start.
                r.signature = recorded ? rec.signature : null;
                r.builtAt = recorded ? rec.builtAt : 0;
                st.shrines.put(d.id(), r);
                st.save(world);
                updateSite(d.id(), floor);
                return build ? ShrinePlanner.plan(d.x(), floor, d.z(), palette(d)) : null;
            }).thenAccept(plan -> {
                if (plan == null) return;
                BuiltState st = BuiltState.load(w);
                BuiltState.Shrine r = st.shrines.get(d.id());
                if (r == null) return;
                r.signature = sig;
                r.builtAt = System.currentTimeMillis();
                st.save(w);
            }));
        }
        return CompletableFuture.allOf(jobs.toArray(CompletableFuture[]::new)).handle((v, e) -> null);
    }

    /**
     * Plan that removes a shrine the plugin built at a place its definition no longer points to. In the RPG
     * continent world the 7×7 footprint (and the foundation fill under it) is restored to the generated
     * terrain, the same restore a structure rebuild uses (docs/WORLD.md §8). In any other world there is no
     * generator to restore from, so only blocks made of the shrine palette's materials inside the footprint
     * are cleared; the foundation patch the build levelled into the ground stays.
     */
    private BlockPlan orphanPlan(World world, BuiltState.Shrine rec, ShrinePalette palette) {
        BlockPlan plan = new BlockPlan();
        TerrainService terrain = WorldBootstrap.service();
        if (terrain != null && terrain.world().equals(world)) {
            ResonaChunkGenerator gen = terrain.generator();
            int minH = world.getMinHeight(), maxH = world.getMaxHeight();
            int y0 = Math.max(minH + 1, rec.floorY - 13), y1 = Math.min(maxH - 1, rec.floorY + 7);
            Map<String, BlockSpec> specs = new HashMap<>();
            int[] lastXZ = {Integer.MIN_VALUE, Integer.MIN_VALUE};
            Material[][] col = new Material[1][];
            BlockPlan.Restorer src = (x, y, z) -> {
                if (x != lastXZ[0] || z != lastXZ[1]) {
                    col[0] = gen.column(x, z, y0, y1, minH, maxH);
                    lastXZ[0] = x;
                    lastXZ[1] = z;
                }
                Material m = y < y0 || y > y1 ? Material.AIR : col[0][y - y0];
                return specs.computeIfAbsent(m.name(), BlockSpec::of);
            };
            plan.restore(new BlockPlan.RestoreOp(rec.x - 3, rec.z - 3, rec.x + 3, rec.z + 3, y0, y1, src));
            return plan;
        }
        java.util.Set<String> materials = new java.util.HashSet<>();
        for (BlockSpec cell : ShrinePlanner.plan(rec.x, rec.floorY, rec.z, palette).cells().values()) {
            if (!cell.isAir()) materials.add(cell.material());
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = 0; dy <= 6; dy++) {
                    Block b = world.getBlockAt(rec.x + dx, rec.floorY + dy, rec.z + dz);
                    if (materials.contains(b.getType().name())) {
                        plan.set(rec.x + dx, rec.floorY + dy, rec.z + dz, BlockSpec.AIR);
                    }
                }
            }
        }
        return plan;
    }

    private void updateSite(String id, int floor) {
        Map<String, Site> s = new LinkedHashMap<>(sites);
        Site old = s.get(id);
        if (old == null) return;
        s.put(id, new Site(old.def(), old.world(), floor));
        sites = Collections.unmodifiableMap(s);
        reindex();
    }

    private String signature(WaystoneDef d) {
        return SHRINE_VERSION + ":" + new java.util.TreeMap<>(palette(d).blocks());
    }

    /** Shrine palette of a waystone: its {@code palette} zone, else its own zone, else the default. */
    public ShrinePalette palette(WaystoneDef d) {
        String z = d.palette() != null ? d.palette() : d.zone();
        return zones.zone(z).map(ZoneDef::palette).orElse(ShrinePalette.DEFAULT);
    }

    // ------------------------------------------------------------------ queries

    public Collection<WaystoneDef> waystones() {
        return defs.values();
    }

    public Optional<WaystoneDef> waystone(String id) {
        return Optional.ofNullable(defs.get(id));
    }

    public Optional<Site> site(String id) {
        return Optional.ofNullable(sites.get(id));
    }

    /** Where travelers arrive: on the shrine floor in front of the core, looking at it. Empty until resolved. */
    public Optional<Location> arrival(String id) {
        Site s = sites.get(id);
        if (s == null || !s.resolved()) return Optional.empty();
        World w = plugin.getServer().getWorld(s.world());
        if (w == null) return Optional.empty();
        WaystoneDef d = s.def();
        return Optional.of(new Location(w, d.x() + 0.5 + d.facing().dx * 2, s.floorY() + 1, d.z() + 0.5 + d.facing().dz * 2,
                d.facing().opposite().yaw, 0));
    }

    /** Center of the core block. */
    public Optional<Location> core(String id) {
        Site s = sites.get(id);
        if (s == null || !s.resolved()) return Optional.empty();
        World w = plugin.getServer().getWorld(s.world());
        return w == null ? Optional.empty() : Optional.of(new Location(w, s.def().x() + 0.5, s.floorY() + 2.5, s.def().z() + 0.5));
    }

    /** Waystone whose interactive blocks include {@code block}, or null. */
    public @Nullable String at(Block block) {
        return blockIndex.get(blockKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ()));
    }

    public boolean isActivated(PlayerSession s, String id) {
        if (!s.hasCharacter()) return false;
        WaystoneDef d = defs.get(id);
        return d != null && (d.starter() || s.character().peek(ZoneService.DATA).waystones.contains(id));
    }

    public List<String> activated(PlayerSession s) {
        if (!s.hasCharacter()) return List.of();
        List<String> out = new ArrayList<>();
        for (WaystoneDef d : defs.values()) if (isActivated(s, d.id())) out.add(d.id());
        return out;
    }

    /** The waystone the character respawns at, if any. */
    public Optional<WaystoneDef> respawnWaystone(PlayerSession s) {
        if (!s.hasCharacter()) return Optional.empty();
        String id = s.character().peek(ZoneService.DATA).respawn;
        WaystoneDef d = id == null ? null : defs.get(id);
        if (d != null) return Optional.of(d);
        return defs.values().stream().filter(WaystoneDef::starter).findFirst();
    }

    /** Respawn location for the combat module: the last activated waystone, else the first starter, else null. */
    @Nullable Location respawnPoint(PlayerSession s) {
        return respawnWaystone(s).flatMap(d -> arrival(d.id())).orElse(null);
    }

    /** Gold cost from one waystone (or, for remote travel, from the player's position) to another. */
    public long travelCost(@Nullable String fromId, Location fromPos, String toId) {
        Site to = sites.get(toId);
        if (to == null) return Long.MAX_VALUE;
        double fx, fz;
        String fw;
        Site from = fromId == null ? null : sites.get(fromId);
        if (from != null) {
            fx = from.def().x();
            fz = from.def().z();
            fw = from.world();
        } else {
            fx = fromPos.getX();
            fz = fromPos.getZ();
            fw = fromPos.getWorld().getName();
        }
        return zones.config().cost().cost(fx, fz, to.def().x(), to.def().z(), fw.equals(to.world()), from == null);
    }

    /** Seconds until the character may travel again (0 = ready). */
    public int cooldownLeft(PlayerSession s) {
        if (!s.hasCharacter()) return 0;
        long last = s.character().peek(ZoneService.DATA).lastTravel;
        long left = last + zones.config().cooldownSeconds() * 1000L - System.currentTimeMillis();
        return left <= 0 ? 0 : (int) Math.ceil(left / 1000.0);
    }

    public long gold(PlayerSession s) {
        return wallet == null ? 0 : wallet.balance(s, Currency.GOLD);
    }

    public boolean isTraveling(Player p) {
        return channels.containsKey(p.getUniqueId());
    }

    // ------------------------------------------------------------------ activation

    /** Activates a waystone for the player's character (no-op when already active). Returns true if newly activated. */
    public boolean activate(Player p, String id) {
        PlayerSession s = plugin.sessions().active(p);
        WaystoneDef d = defs.get(id);
        if (s == null || d == null) return false;
        ZoneCharacterData data = s.character().get(ZoneService.DATA);
        if (data.waystones.contains(id)) return false;
        data.waystones.add(id);
        return true;
    }

    public void setRespawn(PlayerSession s, String id) {
        if (!s.hasCharacter() || !defs.containsKey(id)) return;
        s.character().get(ZoneService.DATA).respawn = id;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterLoad(CharacterLoadEvent e) {
        PlayerSession s = e.session();
        ZoneCharacterData data = s.character().peek(ZoneService.DATA);
        boolean dirty = false;
        for (WaystoneDef d : defs.values()) {
            if (d.starter() && !data.waystones.contains(d.id())) dirty = true;
        }
        if (data.respawn == null && defs.values().stream().anyMatch(WaystoneDef::starter)) dirty = true;
        if (!dirty) return;
        data = s.character().get(ZoneService.DATA);
        for (WaystoneDef d : defs.values()) {
            if (d.starter() && !data.waystones.contains(d.id())) data.waystones.add(d.id());
        }
        if (data.respawn == null) {
            defs.values().stream().filter(WaystoneDef::starter).findFirst().ifPresent(d -> s.character().get(ZoneService.DATA).respawn = d.id());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterUnload(CharacterUnloadEvent e) {
        Channel c = channels.get(e.session().uuid());
        if (c != null) c.cancel(null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        Channel c = channels.get(e.getPlayer().getUniqueId());
        if (c != null) c.cancel(null);
        lastClick.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        if (gg.resona.hud.dialogue.HudDialogues.talking(e.getPlayer())) return; // the HUD dialogue box takes clicks
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        String id = at(e.getClickedBlock());
        if (id == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        Long last = lastClick.put(p.getUniqueId(), now);
        if (last != null && now - last < 400) return;
        use(p, id);
    }

    /** A player used the shrine: activate, set respawn, open the travel menu. */
    public void use(Player p, String id) {
        PlayerSession s = plugin.sessions().active(p);
        WaystoneDef d = defs.get(id);
        if (s == null || d == null || isTraveling(p)) return;
        boolean fresh = activate(p, id);
        ZoneCharacterData data = s.character().get(ZoneService.DATA);
        boolean respawnChanged = !id.equals(data.respawn);
        data.respawn = id;
        RpgActivityEvent.fire(p, Activity.INTERACT, "waystone:" + id, 1, Map.of("first", Boolean.toString(fresh)));
        Component name = Text.mm(d.name());
        if (fresh) {
            Messages.send(p, "zone.waystone.activated", Text.ph("waystone", name));
            p.playSound(Sound.sound(ACTIVATE_SOUND, Sound.Source.BLOCK, 0.8f, 1.2f));
            core(id).ifPresent(c -> {
                c.getWorld().spawnParticle(Particle.END_ROD, c, 40, 0.3, 0.6, 0.3, 0.06);
                c.getWorld().spawnParticle(Particle.DUST, c, 30, 0.6, 0.8, 0.6, 0,
                        new Particle.DustOptions(Color.fromRGB(0x7FE3E0), 1.2f));
            });
        } else if (respawnChanged) {
            p.sendActionBar(Messages.get("zone.waystone.respawn_set", Text.ph("waystone", name)));
        }
        new WaystoneMenu(p, s, this, zones, id, null).open();
    }

    /** Opens the travel menu away from a shrine (requires {@code waystones.remote-travel}); costs are multiplied. */
    public boolean openTravelMenu(Player p, @Nullable Runnable back) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return false;
        if (!zones.config().remoteTravel()) {
            Messages.send(p, "zone.travel.remote_disabled");
            return false;
        }
        new WaystoneMenu(p, s, this, zones, null, back).open();
        return true;
    }

    // ------------------------------------------------------------------ travel

    /** Why travel was refused, or {@link Refusal#NONE}. */
    public enum Refusal { NONE, UNKNOWN, SAME, LOCKED, COMBAT, COOLDOWN, GOLD, BUSY, UNRESOLVED }

    public Refusal canTravel(PlayerSession s, @Nullable String fromId, String toId) {
        if (!defs.containsKey(toId)) return Refusal.UNKNOWN;
        if (toId.equals(fromId)) return Refusal.SAME;
        if (!isActivated(s, toId)) return Refusal.LOCKED;
        if (arrival(toId).isEmpty()) return Refusal.UNRESOLVED;
        if (isTraveling(s.player())) return Refusal.BUSY;
        if (s.inCombat()) return Refusal.COMBAT;
        if (cooldownLeft(s) > 0) return Refusal.COOLDOWN;
        long cost = travelCost(fromId, s.player().getLocation(), toId);
        if (wallet == null || !wallet.has(s, Currency.GOLD, cost)) return Refusal.GOLD;
        return Refusal.NONE;
    }

    /** Starts the travel channel. Returns false (with a message) when refused. */
    public boolean travel(Player p, @Nullable String fromId, String toId) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return false;
        Refusal r = canTravel(s, fromId, toId);
        if (r != Refusal.NONE) {
            refuse(p, s, r, fromId, toId);
            return false;
        }
        long cost = travelCost(fromId, p.getLocation(), toId);
        Channel c = new Channel(p, s.character().id(), fromId, toId, cost);
        channels.put(p.getUniqueId(), c);
        c.start();
        return true;
    }

    private void refuse(Player p, PlayerSession s, Refusal r, @Nullable String fromId, String toId) {
        String key = switch (r) {
            case SAME -> "zone.travel.same";
            case LOCKED -> "zone.travel.locked";
            case COMBAT -> "zone.travel.combat";
            case COOLDOWN -> "zone.travel.cooldown";
            case GOLD -> "zone.travel.gold";
            case BUSY -> "zone.travel.busy";
            case UNRESOLVED -> "zone.travel.unavailable";
            default -> "zone.travel.unknown";
        };
        p.sendActionBar(Messages.get(key, Text.ph("seconds", cooldownLeft(s)),
                Text.ph("cost", Formats.integer(travelCost(fromId, p.getLocation(), toId)))));
        p.playSound(Sound.sound(FAIL_SOUND, Sound.Source.MASTER, 0.6f, 0.7f));
    }

    public void cancelTravel(Player p) {
        Channel c = channels.get(p.getUniqueId());
        if (c != null) c.cancel("zone.travel.cancelled");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getFinalDamage() <= 0) return;
        Channel c = channels.get(p.getUniqueId());
        if (c != null) c.cancel("zone.travel.interrupted");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRpgDamage(gg.resona.combat.event.RpgPostDamageEvent e) {
        var r = e.result();
        if (r.outcome() != gg.resona.combat.DamageResult.Outcome.APPLIED || r.amount() <= 0) return;
        var target = r.request().target();
        if (target == null || !target.isPlayer() || target.entity() == null) return;
        Channel c = channels.get(target.uuid());
        if (c != null) c.cancel("zone.travel.interrupted");
    }

    /** The 3-second channel before a jump; broken by movement, combat or damage. */
    private final class Channel implements Runnable {
        private final Player player;
        private final long character;
        private final String from;
        private final String to;
        private final long cost;
        private final Location start;
        private final int total;
        private int tick;
        private BukkitTask task;

        Channel(Player player, long character, String from, String to, long cost) {
            this.player = player;
            this.character = character;
            this.from = from;
            this.to = to;
            this.cost = cost;
            this.start = player.getLocation();
            this.total = zones.config().channelTicks();
        }

        void start() {
            player.playSound(Sound.sound(CHANNEL_SOUND, Sound.Source.MASTER, 0.8f, 1.4f));
            if (total <= 0) {
                complete();
                return;
            }
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this, 1L, 1L);
        }

        @Override
        public void run() {
            PlayerSession s = plugin.sessions().active(player);
            if (!player.isOnline() || s == null || s.character().id() != character || player.isDead()) {
                cancel(null);
                return;
            }
            Location now = player.getLocation();
            double tol = zones.config().moveTolerance();
            if (now.getWorld() != start.getWorld() || now.distanceSquared(start) > tol * tol) {
                cancel("zone.travel.moved");
                return;
            }
            if (s.inCombat()) {
                cancel("zone.travel.combat");
                return;
            }
            tick++;
            if (tick % 2 == 0) {
                Component name = waystone(to).map(d -> Text.mm(d.name())).orElse(Component.empty());
                player.sendActionBar(Messages.get("zone.travel.channel", Text.ph("waystone", name),
                        Text.ph("bar", bar(tick / (double) total))));
            }
            double a = tick * 0.45;
            double r = 1.25;
            Location base = now.clone().add(0, 0.1 + 2.0 * tick / total, 0);
            for (int i = 0; i < 2; i++) {
                double ang = a + i * Math.PI;
                player.getWorld().spawnParticle(Particle.DUST, base.clone().add(Math.cos(ang) * r, 0, Math.sin(ang) * r),
                        1, 0, 0, 0, 0, i == 0 ? CHANNEL_TEAL : CHANNEL_VIOLET);
            }
            if (tick >= total) complete();
        }

        private void complete() {
            if (task != null) task.cancel();
            channels.remove(player.getUniqueId(), this);
            PlayerSession s = plugin.sessions().active(player);
            if (s == null) return;
            Location dest = arrival(to).orElse(null);
            if (dest == null) {
                refuse(player, s, Refusal.UNRESOLVED, from, to);
                return;
            }
            if (wallet == null || !wallet.withdraw(s, Currency.GOLD, cost, "waystone:" + to)) {
                refuse(player, s, Refusal.GOLD, from, to);
                return;
            }
            s.character().get(ZoneService.DATA).lastTravel = System.currentTimeMillis();
            Location origin = player.getLocation();
            origin.getWorld().spawnParticle(Particle.REVERSE_PORTAL, origin.add(0, 1, 0), 40, 0.3, 0.8, 0.3, 0.05);
            player.teleportAsync(dest).thenAccept(ok -> {
                if (!ok) {
                    // Teleport refused (another plugin, player gone): give the fare and the cooldown back.
                    PlayerSession now = plugin.sessions().active(player);
                    if (now != null && now.character().id() == character) {
                        if (cost > 0 && wallet != null) wallet.deposit(now, Currency.GOLD, cost, "waystone_refund:" + to);
                        now.character().get(ZoneService.DATA).lastTravel = 0;
                    }
                    if (player.isOnline()) refuse(player, s, Refusal.UNRESOLVED, from, to);
                    return;
                }
                Component name = waystone(to).map(d -> Text.mm(d.name())).orElse(Component.empty());
                player.sendActionBar(Messages.get(cost > 0 ? "zone.travel.arrived" : "zone.travel.arrived_free", Text.ph("waystone", name),
                        Text.ph("cost", Formats.integer(cost))));
                player.playSound(Sound.sound(ARRIVE_SOUND, Sound.Source.MASTER, 1f, 1.1f));
                dest.getWorld().spawnParticle(Particle.END_ROD, dest.clone().add(0, 0.3, 0), 16, 0.8, 0.2, 0.8, 0.02);
                dest.getWorld().spawnParticle(Particle.DUST, dest.clone().add(0, 0.8, 0), 24, 0.9, 0.6, 0.9, 0, CHANNEL_TEAL);
            });
        }

        void cancel(@Nullable String messageKey) {
            if (task != null) task.cancel();
            channels.remove(player.getUniqueId(), this);
            if (messageKey != null && player.isOnline()) {
                player.sendActionBar(Messages.get(messageKey));
                player.playSound(Sound.sound(FAIL_SOUND, Sound.Source.MASTER, 0.6f, 0.7f));
            }
        }
    }

    private static Component bar(double f) {
        int n = 12;
        int filled = (int) Math.round(Math.clamp(f, 0, 1) * n);
        return Text.mm("<c:secondary>" + "|".repeat(filled) + "</c:secondary><c:dark>" + "|".repeat(n - filled) + "</c:dark>");
    }

    // ------------------------------------------------------------------ labels

    private void tickLabels() {
        int range = Math.max(zones.config().labelRange(), (int) LABEL_EDGES[LABEL_EDGES.length - 1]);
        PlateBands bands = PlateBands.shared(plugin);
        for (Site s : sites.values()) {
            if (!s.resolved()) continue;
            World w = plugin.getServer().getWorld(s.world());
            String key = "waystone:" + s.def().id();
            WorldPlate[] label = labels.get(s.def().id());
            boolean wanted = w != null && w.isChunkLoaded(s.def().x() >> 4, s.def().z() >> 4)
                    && !w.getNearbyPlayers(new Location(w, s.def().x() + 0.5, s.floorY(), s.def().z() + 0.5), range).isEmpty();
            if (!wanted) {
                if (label != null) removeLabel(key, label);
                labels.remove(s.def().id());
                continue;
            }
            if (label != null && label[1].valid() && label[2].valid()) continue;
            if (label != null) removeLabel(key, label);
            if (!WorldPlate.available()) continue;
            Location at = new Location(w, s.def().x() + 0.5, s.floorY() + ShrinePlanner.LABEL_DY, s.def().z() + 0.5);
            String zoneName = zones.zone(s.def().zone()).map(z -> Text.plain(zones.displayName(z))).orElse("");
            FontMetrics fm = FontMetrics.bundled();
            List<Span> name = Span.of(Messages.get("zone.waystone.label.name", Text.ph("waystone", Text.mm(s.def().name()))),
                    PlateStyle.CYAN_5);
            List<Span> zone = Span.of(Messages.get("zone.waystone.label.zone", Text.ph("zone", zoneName)), PlateStyle.PARCH_4);
            String gem = Glyphs.has(PlateStyle.GEM_SHRINE) ? PlateStyle.GEM_SHRINE : null;
            PlateLayout.Spec near = zoneName.isBlank()
                    ? new PlateLayout.Spec(PlateStyle.Size.SHORT, PlateLayout.Row.name(fm, name, null), null, gem, 0)
                    : new PlateLayout.Spec(PlateStyle.Size.TALL, PlateLayout.Row.name(fm, name, null),
                    PlateLayout.Row.second(fm, zone, null), gem, 0);
            PlateLayout.Spec far = new PlateLayout.Spec(PlateStyle.Size.SHORT, PlateLayout.Row.name(fm, name, null), null, gem, 0);
            WorldPlate[] plates = {null,
                    WorldPlate.spawn(at, null, key, PlateLayout.layout(near, n -> Glyphs.get(n).width()),
                            WorldPlate.Placement.billboard(LABEL_SCALE_NEAR, LABEL_LIFT_NEAR, 0, (float) LABEL_EDGES[2] + 4, false), null),
                    WorldPlate.spawn(at, null, key, PlateLayout.layout(far, n -> Glyphs.get(n).width()),
                            WorldPlate.Placement.billboard(LABEL_SCALE_FAR, 0, 0, (float) LABEL_EDGES[3] + 4, false), null)};
            labels.put(s.def().id(), plates);
            Location floor = new Location(w, s.def().x() + 0.5, s.floorY() + 1, s.def().z() + 0.5);
            bands.register(new PlateBands.Entry(key, floor, LABEL_EDGES, 0.5, plates, null).weight(2));
        }
    }

    private void removeLabel(String key, WorldPlate[] label) {
        PlateBands.shared(plugin).unregister(key);
        for (WorldPlate p : label) if (p != null) p.remove();
    }

    private void removeLabels() {
        for (Map.Entry<String, WorldPlate[]> e : labels.entrySet()) removeLabel("waystone:" + e.getKey(), e.getValue());
        labels.clear();
    }

    // ------------------------------------------------------------------ runtime overrides

    private Map<String, WaystoneDef> readRuntime() {
        Map<String, WaystoneDef> out = new LinkedHashMap<>();
        if (!runtimeFile.isFile()) return out;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(runtimeFile);
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        ctx.setFile("zone/" + runtimeFile.getName());
        WaystoneParser parser = new WaystoneParser();
        for (String id : y.getKeys(false)) {
            ConfigurationSection sec = y.getConfigurationSection(id);
            if (sec == null || !ContentManager.ID_PATTERN.matcher(id).matches()) continue;
            WaystoneDef d = parser.parse(id, sec, ctx);
            if (d != null) out.put(id, d);
        }
        for (ContentIssues.Issue i : issues.all()) plugin.getLogger().warning("waystones_runtime.yml: " + i);
        return out;
    }

    /** Writes (or replaces) a runtime waystone entry and rebuilds. */
    void putRuntime(String id, String name, String zone, World world, int x, int floorY, int z, WaystoneDef.Facing facing)
            throws IOException {
        YamlConfiguration y = runtimeFile.isFile() ? YamlConfiguration.loadConfiguration(runtimeFile) : new YamlConfiguration();
        if (!runtimeFile.isFile()) {
            y.options().setHeader(List.of("RESONA 공명 신전 런타임 배치 (/rpgzone setwaystone). content/waystones 의 같은 id 를 덮어쓴다."));
        }
        WaystoneDef prior = defs.get(id);
        y.set(id, null);
        y.set(id + ".name", name);
        y.set(id + ".zone", zone);
        if (!world.equals(plugin.mainWorld())) y.set(id + ".world", world.getName());
        y.set(id + ".location", List.of(x, floorY, z));
        y.set(id + ".facing", facing.id());
        if (prior != null && prior.mapSlot() >= 0) y.set(id + ".map_slot", prior.mapSlot());
        if (prior != null && prior.starter()) y.set(id + ".starter", true);
        File dir = runtimeFile.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create " + dir);
        y.save(runtimeFile);
    }
}
