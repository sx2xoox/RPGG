package gg.resona.zone.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import io.papermc.paper.event.player.PlayerOpenSignEvent;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.event.raid.RaidTriggerEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.DoubleChestInventory;
import org.bukkit.inventory.EquipmentSlot;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * World protection for RPG worlds: adventure mode outside build zones (applied by {@link ZoneTracker}), no griefing,
 * no vanilla progression shortcuts (ender chests, beds, anchors, portals, elytra), no raids/phantoms/fire spread,
 * explosions that leave blocks intact, protected decorations and crops, and natural spawning only where the zone
 * allows it. Everything is skipped for players with {@code resona.zone.bypass} or in creative mode.
 */
public final class WorldRules implements Listener {

    /** Spawn reasons that count as "natural": blocked in zones with {@code mob_spawning: false}. */
    private static final Set<CreatureSpawnEvent.SpawnReason> NATURAL = EnumSet.of(
            CreatureSpawnEvent.SpawnReason.NATURAL,
            CreatureSpawnEvent.SpawnReason.PATROL, CreatureSpawnEvent.SpawnReason.RAID,
            CreatureSpawnEvent.SpawnReason.REINFORCEMENTS, CreatureSpawnEvent.SpawnReason.TRAP,
            CreatureSpawnEvent.SpawnReason.VILLAGE_DEFENSE, CreatureSpawnEvent.SpawnReason.VILLAGE_INVASION,
            CreatureSpawnEvent.SpawnReason.JOCKEY, CreatureSpawnEvent.SpawnReason.SILVERFISH_BLOCK,
            CreatureSpawnEvent.SpawnReason.LIGHTNING, CreatureSpawnEvent.SpawnReason.SPAWNER,
            CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER, CreatureSpawnEvent.SpawnReason.ENDER_PEARL,
            CreatureSpawnEvent.SpawnReason.BREEDING, CreatureSpawnEvent.SpawnReason.EGG,
            CreatureSpawnEvent.SpawnReason.SLIME_SPLIT, CreatureSpawnEvent.SpawnReason.BUILD_IRONGOLEM,
            CreatureSpawnEvent.SpawnReason.BUILD_SNOWMAN, CreatureSpawnEvent.SpawnReason.BUILD_WITHER);

    private final ResonaPlugin plugin;
    private final ZoneService zones;
    private final Map<UUID, Long> notified = new HashMap<>();

    public WorldRules(ResonaPlugin plugin, ZoneService zones) {
        this.plugin = plugin;
        this.zones = zones;
    }

    /** Applies the protective game rules to every loaded RPG world. */
    public void applyGameRules() {
        if (!zones.config().worldRules() || !zones.config().manageGamerules()) return;
        for (World w : plugin.getServer().getWorlds()) applyGameRules(w);
    }

    private void applyGameRules(World w) {
        if (!zones.isRpgWorld(w)) return;
        w.setGameRule(GameRules.MOB_GRIEFING, false);
        w.setGameRule(GameRules.RAIDS, false);
        w.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        w.setGameRule(GameRules.SPAWN_PATROLS, false);
        w.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        w.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
        w.setGameRule(GameRules.TNT_EXPLODES, false);
        w.setGameRule(GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS, false);
        w.setGameRule(GameRules.PROJECTILES_CAN_BREAK_BLOCKS, false);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        if (zones.config().worldRules() && zones.config().manageGamerules()) applyGameRules(e.getWorld());
    }

    // ------------------------------------------------------------------ helpers

    private boolean active(World w) {
        return zones.config().worldRules() && zones.isRpgWorld(w);
    }

    private boolean exempt(Player p) {
        return p.getGameMode() == org.bukkit.GameMode.CREATIVE || p.hasPermission("resona.zone.bypass");
    }

    /** True when the player may not change blocks at the location. */
    private boolean denied(Player p, Location loc) {
        return active(loc.getWorld()) && !exempt(p) && !zones.rules(loc).build();
    }

    private void notify(Player p, String key) {
        long now = System.currentTimeMillis();
        Long last = notified.get(p.getUniqueId());
        if (last != null && now - last < 1500) return;
        notified.put(p.getUniqueId(), now);
        p.sendActionBar(Messages.get(key));
    }

    public void forget(UUID player) {
        notified.remove(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        forget(e.getPlayer().getUniqueId());
    }

    private static boolean openable(Material m) {
        String n = m.name();
        if (m == Material.IRON_DOOR || m == Material.IRON_TRAPDOOR) return false;
        return n.endsWith("_DOOR") || n.endsWith("_TRAPDOOR") || n.endsWith("_FENCE_GATE") || n.endsWith("_BUTTON")
                || m == Material.BELL;
    }

    // ------------------------------------------------------------------ blocks

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (denied(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            notify(e.getPlayer(), "zone.rule.build");
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (denied(e.getPlayer(), e.getBlock().getLocation())) {
            e.setCancelled(true);
            notify(e.getPlayer(), "zone.rule.build");
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (denied(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (denied(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || !active(b.getWorld())) return;
        Player p = e.getPlayer();
        Material m = b.getType();
        if (e.getAction() == Action.PHYSICAL) {
            if (m == Material.FARMLAND || m == Material.TURTLE_EGG || m == Material.SNIFFER_EGG) e.setCancelled(true);
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        // Vanilla progression shortcuts are off for everyone without the bypass permission.
        if (!p.hasPermission("resona.zone.bypass")) {
            if (m == Material.ENDER_CHEST) {
                e.setUseInteractedBlock(Event.Result.DENY);
                if (e.getHand() == EquipmentSlot.HAND) notify(p, "zone.rule.ender_chest");
                return;
            }
            if (m == Material.RESPAWN_ANCHOR || m.name().endsWith("_BED")) {
                e.setUseInteractedBlock(Event.Result.DENY);
                if (e.getHand() == EquipmentSlot.HAND) notify(p, "zone.rule.bed");
                return;
            }
        }
        if (exempt(p) || zones.rules(b.getLocation()).build()) return;
        if (openable(m) || zones.whitelisted(b)) return;
        e.setUseInteractedBlock(Event.Result.DENY);
        if (e.getItem() != null && e.getItem().getType().name().endsWith("_SPAWN_EGG")) e.setUseItemInHand(Event.Result.DENY);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityTrample(EntityInteractEvent e) {
        if (!active(e.getBlock().getWorld())) return;
        Material m = e.getBlock().getType();
        if (m == Material.FARMLAND || m == Material.TURTLE_EGG || m == Material.SNIFFER_EGG) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !active(p.getWorld())) return;
        InventoryType t = e.getInventory().getType();
        if (t == InventoryType.ENDER_CHEST && !p.hasPermission("resona.zone.bypass")) {
            e.setCancelled(true);
            notify(p, "zone.rule.ender_chest");
            return;
        }
        Object holder = e.getInventory().getHolder(false);
        boolean blockInv = holder instanceof BlockInventoryHolder || e.getInventory() instanceof DoubleChestInventory;
        if (!blockInv) return;
        Location at = e.getInventory().getLocation();
        if (at != null && denied(p, at) && !zones.whitelisted(at.getBlock())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBed(PlayerBedEnterEvent e) {
        if (active(e.getBed().getWorld()) && !e.getPlayer().hasPermission("resona.zone.bypass")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSignOpen(PlayerOpenSignEvent e) {
        if (denied(e.getPlayer(), e.getSign().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent e) {
        if (denied(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onLectern(PlayerTakeLecternBookEvent e) {
        if (denied(e.getPlayer(), e.getLectern().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent e) {
        if (e.getPlayer() != null && denied(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        if (!active(e.getBlock().getWorld())) return;
        Entity en = e.getEntity();
        if (en instanceof Player p) {
            if (denied(p, e.getBlock().getLocation())) e.setCancelled(true);
            return;
        }
        if (en instanceof FallingBlock) return;
        e.setCancelled(true);
    }

    // ------------------------------------------------------------------ fire & explosions

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (!active(e.getBlock().getWorld())) return;
        if (e.getPlayer() != null) {
            if (denied(e.getPlayer(), e.getBlock().getLocation())) e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        if (active(e.getBlock().getWorld())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) {
        if (active(e.getBlock().getWorld()) && e.getSource().getType() == Material.FIRE) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (active(e.getLocation().getWorld())) e.blockList().clear();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (active(e.getBlock().getWorld())) e.blockList().clear();
    }

    // ------------------------------------------------------------------ decorations & vehicles

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakEvent e) {
        if (!active(e.getEntity().getWorld())) return;
        if (e instanceof HangingBreakByEntityEvent be && be.getRemover() instanceof Player p) {
            if (denied(p, e.getEntity().getLocation())) e.setCancelled(true);
            return;
        }
        if (e.getCause() != HangingBreakEvent.RemoveCause.PHYSICS) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent e) {
        if (e.getPlayer() != null && denied(e.getPlayer(), e.getEntity().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityPlace(EntityPlaceEvent e) {
        if (e.getPlayer() != null && denied(e.getPlayer(), e.getEntity().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        Entity en = e.getRightClicked();
        if ((en instanceof Hanging || en instanceof ArmorStand) && denied(e.getPlayer(), en.getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (denied(e.getPlayer(), e.getRightClicked().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDecorationDamage(EntityDamageEvent e) {
        Entity en = e.getEntity();
        if (!(en instanceof Hanging) && !(en instanceof ArmorStand)) return;
        if (!active(en.getWorld())) return;
        if (e instanceof EntityDamageByEntityEvent be) {
            Entity d = be.getDamager();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Player sp) d = sp;
            if (d instanceof Player p && !denied(p, en.getLocation())) return;
        }
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicleDestroy(VehicleDestroyEvent e) {
        if (e.getAttacker() instanceof Player p && denied(p, e.getVehicle().getLocation())) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ portals, elytra, raids

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent e) {
        if (active(e.getFrom().getWorld()) && !e.getPlayer().hasPermission("resona.zone.bypass")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent e) {
        if (active(e.getFrom().getWorld())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPortalCreate(PortalCreateEvent e) {
        if (active(e.getWorld())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent e) {
        if (!e.isGliding() || !(e.getEntity() instanceof Player p) || !active(p.getWorld())) return;
        if (p.hasPermission("resona.zone.bypass")) return;
        e.setCancelled(true);
        notify(p, "zone.rule.elytra");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRaid(RaidTriggerEvent e) {
        if (active(e.getWorld())) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ spawning

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        Location at = e.getLocation();
        if (!active(at.getWorld())) return;
        if (e.getEntityType() == EntityType.PHANTOM && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM
                && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.COMMAND) {
            e.setCancelled(true);
            return;
        }
        if (!NATURAL.contains(e.getSpawnReason())) return;
        ZoneDef z = zones.zoneAt(at);
        if (z != null && !z.rules().mobSpawning()) e.setCancelled(true);
    }
}
