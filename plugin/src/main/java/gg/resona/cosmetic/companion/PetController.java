package gg.resona.cosmetic.companion;

import gg.resona.core.util.Keys;
import gg.resona.cosmetic.CosmeticConfig;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Companion pets: one {@link ItemDisplay} per player that follows its owner. No hitbox, no AI, no stats. Entities
 * are transient (never saved); the chosen pet is stored per character and summoned again on load.
 */
public final class PetController {

    public static final org.bukkit.NamespacedKey PET_KEY = Keys.of("cosmetic_pet");

    private final CosmeticService svc;
    private final Supplier<CosmeticConfig> config;
    private final Map<UUID, Runtime> pets = new HashMap<>();
    private BukkitTask task;
    private long tick;

    private static final class Runtime {
        final PetDef def;
        final UUID owner;
        @Nullable ItemDisplay display;
        int frame;
        double y;
        Location lastOwner;
        int idle;
        int lastBlockX = Integer.MIN_VALUE;
        int lastBlockZ = Integer.MIN_VALUE;
        int lastBlockY;
        double groundY;
        boolean breathe;
        boolean bobUp;

        Runtime(PetDef def, UUID owner) {
            this.def = def;
            this.owner = owner;
        }
    }

    public PetController(CosmeticService svc, Supplier<CosmeticConfig> config) {
        this.svc = svc;
        this.config = config;
    }

    public void start() {
        stopTask();
        int every = config.get().followTicks();
        task = svc.plugin().getServer().getScheduler().runTaskTimer(svc.plugin(), this::update, every, every);
    }

    private void stopTask() {
        if (task != null) task.cancel();
        task = null;
    }

    public void shutdown() {
        stopTask();
        for (Runtime r : pets.values()) despawn(r);
        pets.clear();
    }

    public @Nullable PetDef active(Player p) {
        Runtime r = pets.get(p.getUniqueId());
        return r == null ? null : r.def;
    }

    public int activeCount() {
        return pets.size();
    }

    /** Outcome of a summon request (lang key suffix). */
    public enum Result { OK, NOT_OWNED, UNKNOWN, LIMIT }

    /** Summons an owned pet and stores the choice on the character. */
    public Result summon(PlayerSession s, String id, boolean remember) {
        PetDef def = svc.pet(id);
        if (def == null) return Result.UNKNOWN;
        if (!svc.owns(s, Kind.PET, id)) return Result.NOT_OWNED;
        Player p = s.player();
        Runtime old = pets.remove(p.getUniqueId());
        if (old != null) despawn(old);
        if (pets.size() >= config.get().maxPets()) return Result.LIMIT;
        Runtime r = new Runtime(def, p.getUniqueId());
        pets.put(p.getUniqueId(), r);
        if (remember) s.character().get(CosmeticService.COMPANION).pet = id;
        spawn(r, p);
        return Result.OK;
    }

    /** Sends the pet home; {@code forget} also clears the stored choice. */
    public void dismiss(Player p, @Nullable PlayerSession s, boolean forget) {
        Runtime r = pets.remove(p.getUniqueId());
        if (r != null) despawn(r);
        if (forget && s != null && s.hasCharacter() && s.character().peek(CosmeticService.COMPANION).pet != null) {
            s.character().get(CosmeticService.COMPANION).pet = null;
        }
    }

    /** Character load: summon the stored pet again. */
    public void restore(PlayerSession s) {
        String id = s.character().peek(CosmeticService.COMPANION).pet;
        if (id == null) return;
        if (summon(s, id, false) == Result.NOT_OWNED || svc.pet(id) == null) s.character().get(CosmeticService.COMPANION).pet = null;
    }

    /** Applies "hide other players' pets" for one viewer. */
    public void applyVisibility(Player viewer) {
        PlayerSession s = svc.plugin().sessions().active(viewer);
        boolean hide = s != null && svc.peek(s).hideOthersPets;
        for (Runtime r : pets.values()) {
            if (r.display == null || r.owner.equals(viewer.getUniqueId())) continue;
            if (hide) viewer.hideEntity(svc.plugin(), r.display);
            else viewer.showEntity(svc.plugin(), r.display);
        }
    }

    private void hideFromViewers(ItemDisplay d, UUID owner) {
        for (Player v : svc.plugin().getServer().getOnlinePlayers()) {
            if (v.getUniqueId().equals(owner)) continue;
            PlayerSession s = svc.plugin().sessions().active(v);
            if (s != null && svc.peek(s).hideOthersPets) v.hideEntity(svc.plugin(), d);
        }
    }

    // ------------------------------------------------------------------ entity

    private static ItemStack stack(String model) {
        ItemStack it = ItemStack.of(Material.PAPER);
        it.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", model));
        return it;
    }

    private void spawn(Runtime r, Player p) {
        if (!allowedHere(p) || p.isDead()) return;
        double[] a = PetMath.anchor(p.getX(), p.getZ(), p.getYaw(), r.def.side(), r.def.back());
        Location at = new Location(p.getWorld(), a[0], p.getY(), a[1], p.getYaw(), 0);
        r.y = targetY(r, p, at.getX(), at.getZ());
        at.setY(r.y);
        float scale = (float) r.def.scale();
        r.display = p.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            d.getPersistentDataContainer().set(PET_KEY, PersistentDataType.STRING, r.owner.toString());
            d.setItemStack(stack(r.def.frames().getFirst()));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setBillboard(Display.Billboard.FIXED);
            d.setViewRange(config.get().viewRange());
            d.setShadowRadius(0.35f * scale);
            d.setShadowStrength(0.55f);
            d.setTeleportDuration(Math.min(59, config.get().followTicks() + 1));
            d.setTransformation(base(scale, 0));
        });
        r.lastOwner = p.getLocation();
        hideFromViewers(r.display, r.owner);
    }

    /** Model space is 0..16 with feet at y=0; with transform NONE the model is centred on the entity, so lift it. */
    private static Transformation base(float scale, float lift) {
        return new Transformation(new Vector3f(0, 0.5f * scale + lift, 0), new AxisAngle4f(), new Vector3f(scale, scale, scale),
                new AxisAngle4f());
    }

    private static void despawn(Runtime r) {
        if (r.display != null && r.display.isValid()) r.display.remove();
        r.display = null;
    }

    private boolean allowedHere(Player p) {
        var off = config.get().petDisabledZones();
        if (off.isEmpty()) return true;
        ZoneService zones = svc.plugin().services().find(ZoneService.class).orElse(null);
        ZoneDef z = zones == null ? null : zones.currentZone(p);
        return z == null || !off.contains(z.type().name().toLowerCase(java.util.Locale.ROOT));
    }

    private double targetY(Runtime r, Player p, double x, double z) {
        if (r.def.movement() == PetDef.Movement.HOVER) return p.getY() + r.def.height(); // the bob is in the transform
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int by = (int) Math.floor(p.getY());
        if (bx != r.lastBlockX || bz != r.lastBlockZ || by != r.lastBlockY) {
            r.lastBlockX = bx;
            r.lastBlockZ = bz;
            r.lastBlockY = by;
            r.groundY = ground(p.getWorld(), bx, by, bz, p.getY());
        }
        return r.groundY;
    }

    /** Standing height at a column: scans from one block above the owner down to four below. */
    private static double ground(World w, int x, int y, int z, double fallback) {
        for (int dy = 1; dy >= -4; dy--) {
            Block b = w.getBlockAt(x, y + dy, z);
            Block above = b.getRelative(0, 1, 0);
            if (!b.isPassable() && above.isPassable()) {
                double top = b.getBoundingBox().getMaxY();
                return Double.isFinite(top) && top > b.getY() ? top : b.getY() + 1;
            }
        }
        return fallback;
    }

    // ------------------------------------------------------------------ tick

    private void update() {
        tick += config.get().followTicks();
        Iterator<Map.Entry<UUID, Runtime>> it = pets.entrySet().iterator();
        while (it.hasNext()) {
            Runtime r = it.next().getValue();
            Player p = svc.plugin().getServer().getPlayer(r.owner);
            if (p == null || !p.isOnline()) {
                despawn(r);
                it.remove();
                continue;
            }
            if (p.isDead() || p.getGameMode() == org.bukkit.GameMode.SPECTATOR || (tick % 20 < config.get().followTicks() && !allowedHere(p))) {
                despawn(r);
                continue;
            }
            if (r.display == null || !r.display.isValid()) {
                r.display = null;
                spawn(r, p);
                if (r.display == null) continue;
            }
            follow(r, p);
        }
    }

    private void follow(Runtime r, Player p) {
        ItemDisplay d = r.display;
        Location cur = d.getLocation();
        Location owner = p.getLocation();
        if (cur.getWorld() != owner.getWorld() || cur.distanceSquared(owner) > PetMath.SNAP_DISTANCE * PetMath.SNAP_DISTANCE) {
            despawn(r);
            spawn(r, p);
            return;
        }
        boolean ownerMoved = r.lastOwner == null || r.lastOwner.distanceSquared(owner) > 0.0025;
        r.lastOwner = owner;
        r.idle = ownerMoved ? 0 : r.idle + config.get().followTicks();
        double[] a = PetMath.anchor(owner.getX(), owner.getZ(), owner.getYaw(), r.def.side(), r.def.back());
        double[] s = PetMath.step(cur.getX(), cur.getZ(), a[0], a[1], r.def.speed());
        boolean moving = s[2] > 0.02;
        double y = targetY(r, p, s[0], s[1]);
        if (r.def.movement() == PetDef.Movement.HOP && moving) y += PetMath.hop(tick, 8, 0.28);
        else if (r.def.movement() == PetDef.Movement.WALK && moving) y += PetMath.hop(tick, 6, 0.06);
        float yaw = moving ? PetMath.yaw(s[0] - cur.getX(), s[1] - cur.getZ())
                : r.idle > 60 ? PetMath.yaw(owner.getX() - cur.getX(), owner.getZ() - cur.getZ()) : cur.getYaw();
        if (PetMath.needsTeleport(s[2], y - cur.getY(), yaw - cur.getYaw())) {
            d.teleport(new Location(cur.getWorld(), s[0], y, s[1], yaw, 0));
        }
        // walkers step only while moving (idle = first frame); fliers and hoppers keep their idle cycle (wings, throat)
        int frameTicks = r.def.frameTicks();
        boolean animate = moving || r.def.movement() != PetDef.Movement.WALK;
        if (r.def.frames().size() > 1 && animate && tick % frameTicks < config.get().followTicks()) {
            r.frame = (r.frame + 1) % r.def.frames().size();
            d.setItemStack(stack(r.def.frames().get(r.frame)));
        } else if (!animate && r.frame != 0) {
            r.frame = 0;
            d.setItemStack(stack(r.def.frames().getFirst()));
        }
        // fliers bob up and down in the display transform: the client interpolates it, so a hovering pet next to a
        // still owner sends one small metadata packet per half bob instead of a teleport every follow tick
        if (r.def.movement() == PetDef.Movement.HOVER) {
            if (tick % PetMath.BOB_HALF_TICKS < config.get().followTicks()) {
                r.bobUp = !r.bobUp;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(PetMath.BOB_HALF_TICKS);
                d.setTransformation(base((float) r.def.scale(), (float) (r.bobUp ? PetMath.BOB_AMPLITUDE : -PetMath.BOB_AMPLITUDE)));
            }
        } else if (!moving && tick % 30 < config.get().followTicks()) {
            // idle breathing: a slow squash the client interpolates (no per-tick packets)
            r.breathe = !r.breathe;
            float sc = (float) r.def.scale();
            Transformation t = base(sc, 0);
            if (r.breathe) t.getScale().set(sc * 1.02f, sc * 0.97f, sc * 1.02f);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(28);
            d.setTransformation(t);
        }
        if (!r.def.sound().isEmpty() && r.idle > 100 && ThreadLocalRandom.current().nextInt(900) == 0) {
            p.playSound(d.getLocation(), r.def.sound(), 0.35f, 1.15f + ThreadLocalRandom.current().nextFloat() * 0.2f);
        }
    }
}
