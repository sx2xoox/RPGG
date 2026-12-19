package gg.resona.cosmetic.companion;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.cosmetic.CosmeticConfig;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.cosmetic.model.MountDef;
import gg.resona.dungeon.RiftService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Horse;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Mounts: an invisible tamed horse carries the rider (vanilla riding: client-predicted, no lag) and an
 * {@link ItemDisplay} with the original model rides along. Every mount runs and jumps the same (config), so mounts
 * differ in looks only. Mounts never fight: damage (falls included), attacks, skills, gathering, combat, forbidden
 * zones, teleports and water put the rider down. The horse is no combatant ({@link Keys#NO_COMBAT}): skills and arrows pass
 * through it, and a melee click on it lands on the rider ({@code CosmeticListener}).
 */
public final class MountController {

    public static final org.bukkit.NamespacedKey MOUNT_KEY = Keys.of("cosmetic_mount");

    /** Why a rider was put down (lang key suffix; forced ones start the resummon cooldown). */
    public enum Reason {
        VOLUNTARY(false), DAMAGE(true), FALL(true), ATTACK(true), SKILL(true), GATHER(false), COMBAT(true), ZONE(true), TELEPORT(true),
        WATER(true), DEATH(true), QUIT(false), SHUTDOWN(false), ADMIN(false);

        final boolean forced;

        Reason(boolean forced) {
            this.forced = forced;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Why a summon was refused (lang key suffix). */
    public enum Refusal { NONE, UNKNOWN, NOT_OWNED, COMBAT, RIFT, ZONE, COOLDOWN, AIRBORNE, WATER, RIDING, CHANNELING }

    private final CosmeticService svc;
    private final Supplier<CosmeticConfig> config;
    private final Map<UUID, Ride> rides = new HashMap<>();
    private final Map<UUID, Channel> channels = new HashMap<>();
    private final Map<UUID, Long> cooldownUntil = new HashMap<>();
    private BukkitTask task;
    private long tick;

    private static final class Ride {
        final MountDef def;
        final Horse horse;
        final ItemDisplay model;
        float yaw;
        int frame;
        Location last;
        boolean up;

        Ride(MountDef def, Horse horse, ItemDisplay model) {
            this.def = def;
            this.horse = horse;
            this.model = model;
        }
    }

    private final class Channel {
        final MountDef def;
        final Location start;
        final int total;
        int t;

        Channel(MountDef def, Location start, int total) {
            this.def = def;
            this.start = start;
            this.total = total;
        }
    }

    public MountController(CosmeticService svc, Supplier<CosmeticConfig> config) {
        this.svc = svc;
        this.config = config;
    }

    public void start() {
        if (task != null) task.cancel();
        task = svc.plugin().getServer().getScheduler().runTaskTimer(svc.plugin(), this::update, 1L, 1L);
    }

    public void shutdown() {
        if (task != null) task.cancel();
        task = null;
        for (UUID id : rides.keySet().toArray(UUID[]::new)) {
            Player p = svc.plugin().getServer().getPlayer(id);
            Ride r = rides.remove(id);
            if (r != null) cleanup(r, p);
        }
        channels.clear();
    }

    public boolean isMounted(Player p) {
        return rides.containsKey(p.getUniqueId());
    }

    public @Nullable MountDef riding(Player p) {
        Ride r = rides.get(p.getUniqueId());
        return r == null ? null : r.def;
    }

    public boolean isOurs(Entity e) {
        return e != null && e.getPersistentDataContainer().has(MOUNT_KEY, PersistentDataType.STRING);
    }

    /** The rider of one of our horses (its player passenger), or null. */
    public @Nullable Player rider(Entity horse) {
        if (!isOurs(horse)) return null;
        for (Entity e : horse.getPassengers()) if (e instanceof Player p) return p;
        return null;
    }

    /** Owner of a mount entity (horse or model), or null. */
    public @Nullable UUID owner(Entity e) {
        String s = e == null ? null : e.getPersistentDataContainer().get(MOUNT_KEY, PersistentDataType.STRING);
        try {
            return s == null ? null : UUID.fromString(s);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------ summon

    /** Checks that apply both when starting and while channelling. */
    public Refusal check(PlayerSession s, @Nullable MountDef def) {
        Player p = s.player();
        if (def == null) return Refusal.UNKNOWN;
        if (!svc.owns(s, Kind.MOUNT, def.id())) return Refusal.NOT_OWNED;
        if (isMounted(p) || p.isInsideVehicle()) return Refusal.RIDING;
        if (s.inCombat()) return Refusal.COMBAT;
        RiftService rifts = svc.plugin().services().find(RiftService.class).orElse(null);
        if (rifts != null && rifts.inRift(p)) return Refusal.RIFT;
        if (!zoneAllows(p)) return Refusal.ZONE;
        Long cd = cooldownUntil.get(p.getUniqueId());
        if (cd != null && cd > System.currentTimeMillis()) return Refusal.COOLDOWN;
        if (p.isInWater() || p.isSwimming()) return Refusal.WATER;
        if (p.isGliding() || p.isFlying()) return Refusal.AIRBORNE;
        return Refusal.NONE;
    }

    public boolean zoneAllows(Player p) {
        ZoneService zones = svc.plugin().services().find(ZoneService.class).orElse(null);
        ZoneDef z = zones == null ? null : zones.currentZone(p);
        return config.get().mountAllowed(z == null ? null : z.type().name().toLowerCase(Locale.ROOT));
    }

    public long cooldownSeconds(Player p) {
        Long cd = cooldownUntil.get(p.getUniqueId());
        return cd == null ? 0 : Math.max(0, (cd - System.currentTimeMillis() + 999) / 1000);
    }

    /** Starts the summon channel (or summons at once with summon-seconds 0). */
    public Refusal summon(PlayerSession s, String id) {
        Player p = s.player();
        if (channels.containsKey(p.getUniqueId())) return Refusal.CHANNELING;
        MountDef def = svc.mount(id);
        Refusal r = check(s, def);
        if (r != Refusal.NONE) return r;
        s.character().get(CosmeticService.COMPANION).mount = id;
        int total = (int) Math.round(config.get().summonSeconds() * 20);
        if (total <= 0) {
            mount(p, def);
            return Refusal.NONE;
        }
        channels.put(p.getUniqueId(), new Channel(def, p.getLocation(), total));
        p.playSound(p.getLocation(), Sound.ENTITY_HORSE_BREATHE, 0.6f, 1.2f);
        return Refusal.NONE;
    }

    public void cancelChannel(Player p, @Nullable String reasonKey) {
        if (channels.remove(p.getUniqueId()) != null && reasonKey != null) {
            p.sendActionBar(Messages.get(reasonKey));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.7f);
        }
    }

    private void mount(Player p, MountDef def) {
        Location at = p.getLocation();
        CosmeticConfig cfg = config.get();
        String owner = p.getUniqueId().toString();
        // vanilla passes a horse's landing on to its riders only when the horse itself would take damage
        // (AbstractHorse.causeFallDamage -> propagateFallToPassengers), so the horse falls exactly like its rider:
        // the rider's safe distance and multiplier 1. The rider then takes their own normal fall damage and is put down.
        AttributeInstance riderSafe = p.getAttribute(Attribute.SAFE_FALL_DISTANCE);
        double safeFall = riderSafe == null ? 3.0 : riderSafe.getValue();
        Horse horse = p.getWorld().spawn(at, Horse.class, h -> {
            h.setPersistent(false);
            h.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            h.getPersistentDataContainer().set(MOUNT_KEY, PersistentDataType.STRING, owner);
            h.getPersistentDataContainer().set(Keys.NO_COMBAT, PersistentDataType.BYTE, (byte) 1);
            h.setAdult();
            h.setAgeLock(true);
            h.setTamed(true);
            h.setOwner(p);
            h.setInvisible(true);
            h.setSilent(true);
            h.setInvulnerable(true);
            h.setCollidable(false);
            h.setCanPickupItems(false);
            h.setBreed(false);
            h.setLootTable(null);
            attr(h, Attribute.MOVEMENT_SPEED, cfg.mountSpeed());
            attr(h, Attribute.JUMP_STRENGTH, cfg.mountJump());
            attr(h, Attribute.MAX_HEALTH, 20);
            attr(h, Attribute.SAFE_FALL_DISTANCE, safeFall);
            attr(h, Attribute.FALL_DAMAGE_MULTIPLIER, 1.0);
            h.setHealth(20);
            h.getInventory().setSaddle(saddle());
        });
        float scale = (float) def.scale();
        ItemDisplay model = p.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            d.getPersistentDataContainer().set(MOUNT_KEY, PersistentDataType.STRING, owner);
            d.setItemStack(stack(def.model()));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setViewRange(config.get().viewRange() * 1.5f);
            d.setShadowRadius(0.7f * scale);
            d.setShadowStrength(0.6f);
            d.setRotation(at.getYaw(), 0);
            d.setTeleportDuration(2);             // turns ease over 2 ticks
            d.setTransformation(transform(def, 0));
        });
        horse.addPassenger(p);
        horse.addPassenger(model);
        Ride r = new Ride(def, horse, model);
        r.yaw = at.getYaw();
        r.last = at;
        rides.put(p.getUniqueId(), r);
        p.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 0.4, 0), 12, 0.5, 0.2, 0.5, 0.02);
        p.playSound(at, Sound.ENTITY_HORSE_SADDLE, 0.7f, 1.1f);
        p.sendActionBar(Messages.get("cosmetic.mount.mounted", Text.ph("name", def.name())));
    }

    private static void attr(Horse h, Attribute a, double v) {
        AttributeInstance i = h.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    /** A saddle that equips without an equipment asset: nothing is drawn. */
    private static ItemStack saddle() {
        ItemStack it = ItemStack.of(Material.SADDLE);
        it.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.SADDLE).build());
        return it;
    }

    private static ItemStack stack(String model) {
        ItemStack it = ItemStack.of(Material.PAPER);
        it.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", model));
        return it;
    }

    /**
     * Model transform: the model sits at the seat (the passenger point), so it is lowered by {@code seat}. The heading
     * is the display entity's own yaw, set from the horse as it turns (as for pets): a passenger's rotation is still
     * sent to clients, and a heading baked into the transform came out wrong at most angles in the client.
     */
    static Transformation transform(MountDef def, float bob) {
        float s = (float) def.scale();
        return new Transformation(new Vector3f(0, 0.5f * s - (float) def.seat() + bob, 0), new AxisAngle4f(),
                new Vector3f(s, s, s), new AxisAngle4f());
    }

    // ------------------------------------------------------------------ dismount

    /** Puts a rider down. Forced reasons start the resummon cooldown and tell the player why. */
    public void dismount(Player p, Reason reason) {
        Ride r = rides.remove(p.getUniqueId());
        if (r == null) return;
        cleanup(r, p);
        if (!p.isOnline()) return;
        if (reason.forced) cooldownUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (config.get().resummonCooldown() * 1000));
        if (reason.forced || reason == Reason.GATHER) p.sendActionBar(Messages.get("cosmetic.mount.down." + reason.id()));
    }

    private void cleanup(Ride r, @Nullable Player p) {
        if (p != null && r.horse.getPassengers().contains(p)) r.horse.removePassenger(p);
        if (r.model.isValid()) r.model.remove();
        if (r.horse.isValid()) {
            r.horse.eject();
            r.horse.remove();
        }
        if (p != null && p.isOnline()) {
            Location at = p.getLocation();
            p.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 0.4, 0), 8, 0.4, 0.2, 0.4, 0.02);
        }
    }

    /** A horse lost its rider through vanilla (sneak, other plugins): finish the ride on the next tick. */
    public void riderLeft(Player p, Entity vehicle) {
        Ride r = rides.get(p.getUniqueId());
        if (r == null || r.horse != vehicle) return;
        svc.plugin().getServer().getScheduler().runTask(svc.plugin(), () -> {
            Ride now = rides.get(p.getUniqueId());
            if (now == r && !r.horse.getPassengers().contains(p)) dismount(p, Reason.VOLUNTARY);
        });
    }

    public void forget(UUID player) {
        cooldownUntil.remove(player);
        channels.remove(player);
    }

    // ------------------------------------------------------------------ tick

    private void update() {
        tick++;
        channelTick();
        Iterator<Map.Entry<UUID, Ride>> it = rides.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Ride> e = it.next();
            Ride r = e.getValue();
            Player p = svc.plugin().getServer().getPlayer(e.getKey());
            if (p == null || !p.isOnline() || !r.horse.isValid() || !r.horse.getPassengers().contains(p)) {
                it.remove();
                cleanup(r, p);
                continue;
            }
            if (tick % 5 == 0) {
                PlayerSession s = svc.plugin().sessions().active(p);
                Reason why = null;
                if (s == null || p.isDead()) why = Reason.DEATH;
                else if (s.inCombat()) why = Reason.COMBAT;
                else if (r.horse.isUnderWater() || r.horse.isInLava()) why = Reason.WATER;
                if (why != null) {
                    it.remove();
                    cleanup(r, p);
                    if (why.forced) {
                        cooldownUntil.put(p.getUniqueId(), System.currentTimeMillis() + (long) (config.get().resummonCooldown() * 1000));
                        p.sendActionBar(Messages.get("cosmetic.mount.down." + why.id()));
                    }
                    continue;
                }
            }
            animate(r);
        }
    }

    private void animate(Ride r) {
        Location now = r.horse.getLocation();
        float yaw = now.getYaw();
        double moved = r.last == null || r.last.getWorld() != now.getWorld() ? 0
                : Math.hypot(now.getX() - r.last.getX(), now.getZ() - r.last.getZ());
        r.last = now;
        boolean turn = Math.abs(wrap(yaw - r.yaw)) > 1.5f;
        boolean step = moved > 0.04 && tick % 4 == 0;
        if (step && r.def.stride().size() > 1) {
            r.frame = (r.frame + 1) % r.def.stride().size();
            r.model.setItemStack(stack(r.def.stride().get(r.frame)));
            r.up = !r.up;
        } else if (moved <= 0.04 && r.frame != -1 && tick % 4 == 0) {
            r.frame = -1;
            r.up = false;
            r.model.setItemStack(stack(r.def.model()));
            turn = true;
        }
        if (turn || step) {
            r.yaw = yaw;
            r.model.setInterpolationDelay(0);
            r.model.setInterpolationDuration(step ? 4 : 2);
            r.model.setRotation(yaw, 0);
            r.model.setTransformation(transform(r.def, r.up ? 0.05f : 0));
        }
    }

    private static float wrap(float a) {
        a %= 360;
        if (a >= 180) a -= 360;
        if (a < -180) a += 360;
        return a;
    }

    private void channelTick() {
        if (channels.isEmpty()) return;
        Iterator<Map.Entry<UUID, Channel>> it = channels.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Channel> e = it.next();
            Channel c = e.getValue();
            Player p = svc.plugin().getServer().getPlayer(e.getKey());
            PlayerSession s = p == null ? null : svc.session(p);
            if (p == null || s == null || p.isDead()) {
                it.remove();
                continue;
            }
            Location loc = p.getLocation();
            String fail = null;
            if (loc.getWorld() != c.start.getWorld() || loc.distanceSquared(c.start) > 0.09) fail = "cosmetic.mount.channel.moved";
            else {
                Refusal r = check(s, c.def);
                if (r != Refusal.NONE) fail = "cosmetic.mount.refuse." + r.name().toLowerCase(Locale.ROOT);
            }
            if (fail != null) {
                it.remove();
                p.sendActionBar(Messages.get(fail, Text.ph("seconds", cooldownSeconds(p))));
                p.playSound(loc, Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.7f);
                continue;
            }
            c.t++;
            if (c.t % 2 == 0) {
                int cells = 12;
                int full = (int) Math.round(cells * c.t / (double) c.total);
                p.sendActionBar(Messages.get("cosmetic.mount.channel.bar", Text.ph("name", c.def.name()),
                        Text.ph("full", "▰".repeat(Math.min(cells, full))), Text.ph("empty", "▱".repeat(Math.max(0, cells - full)))));
            }
            if (c.t % 6 == 0) p.getWorld().spawnParticle(Particle.DUST_PLUME, loc.clone().add(0, 0.1, 0), 3, 0.4, 0, 0.4, 0.01);
            if (c.t >= c.total) {
                it.remove();
                mount(p, c.def);
            }
        }
    }

    /** Shared riding speed in blocks per second (the same for every mount). */
    public Component speedText() {
        return Component.text(String.format(Locale.ROOT, "%.0f", MountDef.blocksPerSecond(config.get().mountSpeed())));
    }
}
