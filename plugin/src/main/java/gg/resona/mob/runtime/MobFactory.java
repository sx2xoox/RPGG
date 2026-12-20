package gg.resona.mob.runtime;

import com.destroystokyo.paper.entity.ai.VanillaGoal;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.util.Keys;
import gg.resona.mob.SpawnOptions;
import gg.resona.mob.logic.AffixRoller;
import gg.resona.mob.model.EquipSpec;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.ParticleSpec;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.DyedItemColor;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Creature;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hoglin;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.random.RandomGenerator;

/**
 * Creates custom mob entities: vanilla carrier configured before it enters the world (no flicker of vanilla gear or
 * names), PDC tags, attributes, equipment, then registration, nameplate, mount/passengers and spawn effects.
 */
public final class MobFactory {

    /** PDC rank marker (orphan detection and debugging). */
    public static final NamespacedKey RANK = Keys.of("mob_rank");

    private final MobRuntime rt;
    private Consumer<ActiveMob> onCreated = m -> {
    };
    /** Set while this factory spawns, so the natural-spawn guard lets our CUSTOM spawns through. */
    private boolean spawning;

    public MobFactory(MobRuntime rt) {
        this.rt = rt;
    }

    /** Hook run after registration (nameplate, abilities, boss state). */
    public void onCreated(Consumer<ActiveMob> hook) {
        this.onCreated = hook;
    }

    public boolean isSpawning() {
        return spawning;
    }

    /**
     * Spawns a mob. Returns null if the location is invalid, the chunk is not loaded or another plugin cancelled
     * the spawn.
     */
    public ActiveMob spawn(MobDef def, Location at, int level, SpawnOptions opt) {
        World world = at.getWorld();
        if (world == null || !world.isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) return null;
        RandomGenerator rng = ThreadLocalRandom.current();
        MobRank rank = opt.rank() != null ? opt.rank() : def.rank();
        List<MobAffixDef> affixes = affixes(def, rank, opt, rng);
        int lvl = Math.clamp(level, 1, 200);
        double scale = def.scale() * opt.scaleMult();
        @SuppressWarnings("unchecked")
        Class<? extends Mob> type = (Class<? extends Mob>) def.entity().getEntityClass();
        Mob entity;
        spawning = true;
        try {
            entity = world.spawn(at, type, CreatureSpawnEvent.SpawnReason.CUSTOM, false, e -> configure(e, def, lvl, rank, scale));
        } catch (Exception ex) {
            rt.plugin.getLogger().log(Level.SEVERE, "Spawning mob '" + def.id() + "' failed", ex);
            return null;
        } finally {
            spawning = false;
        }
        if (!entity.isValid()) return null;
        Location home = opt.home() != null ? opt.home() : at.clone();
        String zone = opt.zone() != null ? opt.zone() : rt.zoneAt(at);
        double leash = opt.noLeash() ? 0 : opt.leash() > 0 ? opt.leash() : def.isBoss() && def.boss() != null ? def.boss().arenaRadius() : def.leashRange();
        ActiveMob m = new ActiveMob(def, entity, lvl, rank, affixes, opt, opt.group(), zone, home, leash, MobRuntime.now());
        m.restoreFull();
        rt.registry.add(m);
        try {
            onCreated.accept(m);
        } catch (Exception ex) {
            rt.plugin.getLogger().log(Level.SEVERE, "Initializing mob '" + def.id() + "' failed", ex);
        }
        spawnFx(def.spawnParticles(), entity.getLocation().add(0, entity.getHeight() / 2, 0));
        if (def.mount() != null) mount(m, def.mount(), lvl, opt);
        for (String p : def.passengers()) passenger(m, p, lvl, opt);
        return m;
    }

    private List<MobAffixDef> affixes(MobDef def, MobRank rank, SpawnOptions opt, RandomGenerator rng) {
        if (rank != MobRank.ELITE && rank != MobRank.CHAMPION && (opt.affixes() == null || opt.affixes().isEmpty())
                && (def.affixes().isEmpty() || rank == MobRank.NORMAL)) {
            return List.of();
        }
        List<String> fixed = opt.affixes() != null ? opt.affixes() : rank == MobRank.NORMAL ? List.of() : def.affixes();
        if (!fixed.isEmpty()) {
            List<MobAffixDef> out = new ArrayList<>();
            for (String id : fixed) rt.affixes.find(id).ifPresent(out::add);
            return out;
        }
        int count = def.affixCount() >= 0 ? def.affixCount() : AffixRoller.defaultCount(rank, rng);
        return AffixRoller.roll(rt.affixes.all(), rank, count, rng);
    }

    @SuppressWarnings("deprecation") // setRemoveWhenFarAway: still the only switch for vanilla far-away despawn
    private void configure(Mob e, MobDef def, int level, MobRank rank, double scale) {
        var pdc = e.getPersistentDataContainer();
        pdc.set(Keys.MOB_ID, PersistentDataType.STRING, def.id());
        pdc.set(Keys.MOB_LEVEL, PersistentDataType.INTEGER, level);
        pdc.set(RANK, PersistentDataType.STRING, rank.name());
        e.setPersistent(false);
        e.setRemoveWhenFarAway(false);
        e.setCanPickupItems(false);
        // Base entity is only AI/hitbox: always silence it so vanilla ambient/hurt/death/step
        // sounds never leak. Mob voice comes from the definition sounds (or silence by design).
        e.setSilent(true);
        e.customName(null);
        e.setCustomNameVisible(false);
        attribute(e, Attribute.MAX_HEALTH, ActiveMob.VANILLA_MAX);
        e.setHealth(ActiveMob.VANILLA_MAX);
        attribute(e, Attribute.SCALE, scale);
        AttributeInstance speed = e.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(speed.getBaseValue() * def.speedMult());
        attribute(e, Attribute.FOLLOW_RANGE, Math.clamp(Math.max(def.aggroRange() * 2, def.leashRange()) + 8, 16, 96));
        attribute(e, Attribute.KNOCKBACK_RESISTANCE, def.knockbackResist());
        if (rank.ordinal() >= MobRank.BOSS.ordinal()) attribute(e, Attribute.EXPLOSION_KNOCKBACK_RESISTANCE, 1);
        if (e instanceof Ageable a) {
            if (def.baby()) a.setBaby();
            else a.setAdult();
        }
        if (e instanceof Slime s && def.size() > 0) s.setSize(def.size());
        if (e instanceof Zombie z) z.setShouldBurnInDay(false);
        if (e instanceof AbstractSkeleton sk) sk.setShouldBurnInDay(false);
        if (e instanceof Phantom ph) ph.setShouldBurnInDay(false);
        if (e instanceof PiglinAbstract pa) pa.setImmuneToZombification(true);
        if (e instanceof Hoglin h) h.setImmuneToZombification(true);
        // Fleeing goals fight the brain's pathing for neutral bodies (parrot, wolf): hostile mobs never panic.
        if (e instanceof Creature c) {
            Bukkit.getMobGoals().removeGoal(c, VanillaGoal.PANIC);
            Bukkit.getMobGoals().removeGoal(c, VanillaGoal.AVOID_ENTITY);
        }
        if (e instanceof Wolf w) Bukkit.getMobGoals().removeGoal(w, VanillaGoal.WOLF_AVOID_ENTITY);
        EntityEquipment eq = e.getEquipment();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!slot.isHand() && !slot.isArmor() && slot != EquipmentSlot.BODY) continue;
            if (slot == EquipmentSlot.BODY && !e.canUseEquipmentSlot(slot)) continue;
            eq.setItem(slot, null, true);
            eq.setDropChance(slot, 0f);
        }
        boolean hidden = hidesBase(def);
        for (Map.Entry<EquipmentSlot, EquipSpec> en : def.equipment().entrySet()) {
            if (en.getKey() == EquipmentSlot.BODY && !e.canUseEquipmentSlot(en.getKey())) continue;
            ItemStack item = item(en.getValue(), en.getKey());
            if (item == null) continue;
            if (hidden) {
                // An invisible base still renders its equipment on the hidden vanilla bones (a floating axe or
                // crossbow beside the rig): the rig draws the mob's weapon and head itself. Only the launcher the
                // vanilla ranged goals check for stays in hand, drawn with the empty item model.
                if (!keptOnHiddenBase(en.getKey(), item.getType())) continue;
                if (rt.models.has(HIDDEN_MODEL)) item.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", HIDDEN_MODEL));
            }
            eq.setItem(en.getKey(), item, true);
        }
        body(e, def);
    }

    /** Item model that draws nothing (resourcepack/items/mob_hidden.yml). */
    public static final String HIDDEN_MODEL = "mob/hidden";

    /** Whether the mob's base entity will be invisible: its body hides the base and the rig's main model ships. */
    private boolean hidesBase(MobDef def) {
        gg.resona.mob.body.BodySpec b = def.body();
        return b != null && b.hideBase() && !b.parts().isEmpty() && rt.models.has(b.parts().getFirst().model());
    }

    /**
     * Equipment a hidden base keeps (drawn invisible): only a bow or crossbow in the main hand, which the vanilla
     * skeleton/pillager ranged goals need to shoot at all. Everything else would float on the invisible bones.
     */
    public static boolean keptOnHiddenBase(EquipmentSlot slot, Material type) {
        return slot == EquipmentSlot.HAND && (type == Material.BOW || type == Material.CROSSBOW);
    }

    /** Vanilla body tweaks of an original body (docs/modules/mob_bodies.md §4.1), only when its rig will be drawn. */
    private void body(Mob e, MobDef def) {
        gg.resona.mob.body.BodySpec b = def.body();
        if (b == null || b.parts().isEmpty() || !rt.models.has(b.parts().getFirst().model())) return;
        if (e instanceof Slime s && s.getSize() > 1) {
            // The 26.4 client seats passengers of a big cube mob about twice as high as the server reports (rust
            // ooze size 3: server 1.51 blocks), so a rig measured on the server floats above the body. A size-1 body
            // grown by the scale attribute has the same hitbox and seats passengers where the server says.
            int size = s.getSize();
            AttributeInstance sc = e.getAttribute(Attribute.SCALE);
            double grow = (sc == null ? 1 : sc.getBaseValue()) * size;
            s.setSize(1); // also resets max health, speed and damage to size-1 values
            attribute(e, Attribute.SCALE, grow);
            attribute(e, Attribute.MAX_HEALTH, ActiveMob.VANILLA_MAX);
            e.setHealth(ActiveMob.VANILLA_MAX);
            attribute(e, Attribute.MOVEMENT_SPEED, (0.2 + 0.1 * size) * def.speedMult()); // vanilla speed of that size
        }
        if (e instanceof org.bukkit.entity.Goat g && !b.vanillaHorns()) {
            g.setLeftHorn(false);
            g.setRightHorn(false);
        }
        if (e instanceof org.bukkit.entity.Frog f && b.frogVariant() != null) {
            f.setVariant(switch (b.frogVariant()) {
                case "cold" -> org.bukkit.entity.Frog.Variant.COLD;
                case "warm" -> org.bukkit.entity.Frog.Variant.WARM;
                default -> org.bukkit.entity.Frog.Variant.TEMPERATE;
            });
        }
    }

    private static void attribute(LivingEntity e, Attribute a, double v) {
        AttributeInstance inst = e.getAttribute(a);
        if (inst != null) inst.setBaseValue(v);
    }

    /** Builds an equipment/projectile item: vanilla carrier, pack model if present, dye. */
    public ItemStack item(EquipSpec spec) {
        return item(spec, null);
    }

    /**
     * Builds an equipment item for {@code slot}: an {@code asset} spec is drawn with that equipment asset's worn
     * layers (mob shell, wolf coat) while the asset is in the pack; otherwise the carrier's own look.
     */
    public ItemStack item(EquipSpec spec, EquipmentSlot slot) {
        ItemStack stack = baseItem(spec);
        if (stack == null || slot == null) return stack;
        if (spec.asset() != null && rt.models.hasEquipment(spec.asset())) {
            stack.setData(DataComponentTypes.EQUIPPABLE, io.papermc.paper.datacomponent.item.Equippable.equippable(slot)
                    .assetId(Key.key("resona", spec.asset())).build());
        } else if (slot == EquipmentSlot.HEAD && spec.model() != null && rt.models.has(spec.model())) {
            // a 3D head model: drop the carrier's worn asset so the head layer draws the item model instead
            stack.setData(DataComponentTypes.EQUIPPABLE, io.papermc.paper.datacomponent.item.Equippable.equippable(slot).build());
        }
        return stack;
    }

    private ItemStack baseItem(EquipSpec spec) {
        if (spec.item() != null) {
            try {
                return rt.items.create(spec.item(), 1);
            } catch (Exception ex) {
                rt.plugin.getLogger().warning("Mob equipment item '" + spec.item() + "' unavailable: " + ex.getMessage());
                return null;
            }
        }
        Material mat = Material.matchMaterial(spec.material());
        if (mat == null || !mat.isItem() || mat.isAir()) return null;
        ItemStack stack = ItemStack.of(mat);
        if (spec.model() != null && rt.models.has(spec.model())) {
            stack.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", spec.model()));
        }
        if (spec.dye() >= 0) stack.setData(DataComponentTypes.DYED_COLOR, DyedItemColor.dyedItemColor(Color.fromRGB(spec.dye())));
        return stack;
    }

    private void mount(ActiveMob rider, String mountId, int level, SpawnOptions opt) {
        MobDef md = rt.mobs.find(mountId).orElse(null);
        if (md == null) return;
        ActiveMob mount = spawnCompanion(md, rider, level, opt);
        if (mount == null) return;
        mount.entity.addPassenger(rider.entity);
        gg.resona.mob.display.Nameplates.stackUnder(mount, rider, rt.config.nameplateHeight());
    }

    private void passenger(ActiveMob carrier, String id, int level, SpawnOptions opt) {
        MobDef pd = rt.mobs.find(id).orElse(null);
        if (pd == null) return;
        ActiveMob p = spawnCompanion(pd, carrier, level, opt);
        if (p == null) return;
        carrier.entity.addPassenger(p.entity);
        gg.resona.mob.display.Nameplates.stackUnder(carrier, p, rt.config.nameplateHeight());
    }

    private ActiveMob spawnCompanion(MobDef def, ActiveMob owner, int level, SpawnOptions opt) {
        SpawnOptions co = opt.toBuilder().rank(null).affixes(List.of()).summoner(null).build();
        MobDef plain = def;
        ActiveMob c = spawnPlain(plain, owner.entity.getLocation(), level, co);
        if (c != null) c.companion = true;
        return c;
    }

    /** Spawn without companions (avoids mount recursion). */
    private ActiveMob spawnPlain(MobDef def, Location at, int level, SpawnOptions opt) {
        World world = at.getWorld();
        MobRank rank = def.rank();
        @SuppressWarnings("unchecked")
        Class<? extends Mob> type = (Class<? extends Mob>) def.entity().getEntityClass();
        Mob entity;
        spawning = true;
        try {
            entity = world.spawn(at, type, CreatureSpawnEvent.SpawnReason.CUSTOM, false, e -> configure(e, def, level, rank, def.scale()));
        } catch (Exception ex) {
            rt.plugin.getLogger().log(Level.SEVERE, "Spawning companion '" + def.id() + "' failed", ex);
            return null;
        } finally {
            spawning = false;
        }
        if (!entity.isValid()) return null;
        String zone = opt.zone() != null ? opt.zone() : rt.zoneAt(at);
        Location home = opt.home() != null ? opt.home() : at.clone();
        // Companions (mounts/passengers) share the owner's leash rules, including leashless event mobs.
        double leash = opt.noLeash() ? 0 : opt.leash() > 0 ? opt.leash() : def.leashRange();
        ActiveMob m = new ActiveMob(def, entity, level, rank, List.of(), opt, opt.group(), zone, home, leash, MobRuntime.now());
        m.companion = true;
        m.restoreFull();
        rt.registry.add(m);
        try {
            onCreated.accept(m);
        } catch (Exception ex) {
            rt.plugin.getLogger().log(Level.SEVERE, "Initializing mob '" + def.id() + "' failed", ex);
        }
        return m;
    }

    public static void spawnFx(ParticleSpec p, Location at) {
        if (p == null || at.getWorld() == null) return;
        p.particle().builder().location(at).count(p.count()).offset(p.spread(), p.spread(), p.spread()).speed(p.speed())
                .receivers(48).spawn();
    }

    /** Whether an entity carries our mob tag (orphan checks). */
    public static boolean tagged(Entity e) {
        return e.getPersistentDataContainer().has(Keys.MOB_ID, PersistentDataType.STRING);
    }
}
