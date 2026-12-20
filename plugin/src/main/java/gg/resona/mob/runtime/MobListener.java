package gg.resona.mob.runtime;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.display.Nameplates;
import gg.resona.mob.spawn.NaturalSpawnControl;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntitySpellCastEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.SlimeSplitEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesLoadEvent;

import java.util.EnumSet;
import java.util.Set;

/**
 * Bukkit and combat events for custom mobs: target control, damage modifiers and reactions, vanilla side effects
 * (sunlight, transformation, block griefing, potions) and orphan cleanup of tagged entities left in chunks.
 */
public final class MobListener implements Listener {

    private static final Set<EntityTargetEvent.TargetReason> HOSTILE_REASONS = EnumSet.of(
            EntityTargetEvent.TargetReason.CLOSEST_PLAYER, EntityTargetEvent.TargetReason.RANDOM_TARGET,
            EntityTargetEvent.TargetReason.CLOSEST_ENTITY, EntityTargetEvent.TargetReason.COLLISION,
            EntityTargetEvent.TargetReason.REINFORCEMENT_TARGET, EntityTargetEvent.TargetReason.TARGET_ATTACKED_NEARBY_ENTITY,
            EntityTargetEvent.TargetReason.FOLLOW_LEADER, EntityTargetEvent.TargetReason.DEFEND_VILLAGE,
            EntityTargetEvent.TargetReason.UNKNOWN);

    private static final Set<EntityPotionEffectEvent.Cause> VANILLA_POTION_CAUSES = EnumSet.of(
            EntityPotionEffectEvent.Cause.POTION_DRINK, EntityPotionEffectEvent.Cause.POTION_SPLASH,
            EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD, EntityPotionEffectEvent.Cause.ARROW,
            EntityPotionEffectEvent.Cause.ATTACK, EntityPotionEffectEvent.Cause.WITHER_ROSE,
            EntityPotionEffectEvent.Cause.BEACON, EntityPotionEffectEvent.Cause.CONDUIT,
            EntityPotionEffectEvent.Cause.FOOD, EntityPotionEffectEvent.Cause.TOTEM,
            EntityPotionEffectEvent.Cause.SPIDER_SPAWN,
            EntityPotionEffectEvent.Cause.ILLUSION);

    private final MobEngine engine;
    private final MobRuntime rt;
    private final NaturalSpawnControl natural;

    public MobListener(MobEngine engine, NaturalSpawnControl natural) {
        this.engine = engine;
        this.rt = engine.rt;
        this.natural = natural;
    }

    private ActiveMob mob(Entity e) {
        ActiveMob m = rt.registry.get(e.getUniqueId());
        return m == null || m.removed ? null : m;
    }

    // ------------------------------------------------------------------ targeting

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        ActiveMob m = mob(e.getEntity());
        if (m == null) return;
        LivingEntity target = e.getTarget();
        if (e.getReason() == EntityTargetEvent.TargetReason.CUSTOM) {
            if (target != null && (!(target instanceof Player) || (m.evading && m.boss != null && m.leash > 0))) {
                e.setCancelled(true); // a resetting boss is never re-aimed; a normal mob turns back and fights
                return;
            }
            // Plugin-forced target (class taunt, scripts): the brain must follow it, otherwise its next think re-aims
            // the mob at its old target (and non-vanilla attackers never look at the vanilla target at all). The
            // brain's own setTarget calls already point m.target at the player, so this never re-enters.
            if (target instanceof Player p && m.target != p && engine.validTarget(p)) {
                engine.brain.engage(m, p, MobRuntime.now(), false);
            }
            return;
        }
        if (target == null) {
            // Vanilla wants to drop the target (forgot it, follow range); keep chasing while the brain still wants it.
            if (m.vanillaAttack && m.target != null && engine.validTarget(m.target) && !m.evading) e.setCancelled(true);
            return;
        }
        if (!(target instanceof Player p) || !m.vanillaAttack || m.evading || !engine.validTarget(p)) {
            e.setCancelled(true);
            return;
        }
        if (m.target == p) return;
        boolean provoked = e.getReason() == EntityTargetEvent.TargetReason.TARGET_ATTACKED_ENTITY;
        if (!provoked) {
            double r = m.def.aggroRange();
            if (r <= 0 || !HOSTILE_REASONS.contains(e.getReason())
                    || p.getLocation().distanceSquared(m.entity.getLocation()) > r * r) {
                e.setCancelled(true);
                return;
            }
        }
        engine.brain.engage(m, p, MobRuntime.now(), false);
    }

    // ------------------------------------------------------------------ damage

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(RpgDamageEvent e) {
        Combatant attacker = e.request().attacker();
        Combatant target = e.request().target();
        ActiveMob a = attacker instanceof ActiveMob am ? am : null;
        ActiveMob t = target instanceof ActiveMob tm ? tm : null;
        if (a != null && t != null) {
            e.setCancelled(true); // no friendly fire between custom mobs
            return;
        }
        if (t != null) {
            if (t.isInvulnerable(MobRuntime.now())) {
                e.setCancelled(true);
                return;
            }
            if (e.request().type() != DamageType.TRUE) e.amount(e.amount() * t.takenMult);
        }
        if (a != null && e.request().type() != DamageType.THORNS) {
            e.amount(e.amount() * a.dealtMultiplier());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPostDamage(RpgPostDamageEvent e) {
        DamageResult r = e.result();
        if (!r.applied()) return;
        long now = MobRuntime.now();
        Combatant attacker = r.request().attacker();
        if (r.request().target() instanceof ActiveMob t && !t.removed) {
            Player by = attacker != null && attacker.isPlayer() && attacker.entity() instanceof Player p ? p : null;
            // Combat memory (player-caused only: lava/cactus ticks must not pin a mob in place forever).
            if (by != null && r.amount() > 0) t.lastHurtTick = now;
            // Hitting a mob that lost its target (grace) or is walking home re-engages it where it stands;
            // engage() itself refuses to pull back a resetting boss.
            if (by != null && t.health() > 0 && engine.validTarget(by)
                    && (t.evading || t.target == null || t.engagedSince < 0)) {
                engine.brain.engage(t, by);
            }
            if (t.health() > 0) {
                if (r.amount() > 0) engine.bodies.hurt(t);
                if (now - t.lastHurtSoundTick >= 8 && r.amount() > 0) {
                    t.lastHurtSoundTick = now;
                    engine.sound(t, t.def.hurt(), false, t.entity.getLocation());
                }
                engine.bosses.onDamaged(t, now);
                engine.affixes.onDamaged(t, by, r, now);
            }
        }
        ActiveMob a = attacker instanceof ActiveMob am ? am : null;
        if (a != null && r.request().target() != null && r.request().target().isPlayer()) {
            a.lastDealtTick = now;
            engine.bodies.attack(a);
            engine.affixes.onDealt(a, r);
        }
    }

    /**
     * Vanilla melee swing of a mob whose vanilla goals attack (zombie, skeleton, piglin brute bases): vanilla calls
     * doHurtTarget on the swing, so this fires at swing time even when the RPG hit is then dodged or blocked. The
     * rig shows its attack frame here (the hidden base's own swing animation is invisible).
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onVanillaSwing(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        ActiveMob m = mob(e.getDamager());
        if (m != null && m.vanillaAttack) engine.bodies.attack(m);
    }

    // ------------------------------------------------------------------ projectiles

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        Projectile pr = e.getEntity();
        if (!(pr.getShooter() instanceof Entity shooter)) return;
        ActiveMob m = mob(shooter);
        if (m == null || engine.projectiles.isLaunching()) return;
        boolean plain = pr instanceof AbstractArrow || pr instanceof Snowball || pr instanceof Trident;
        if (!m.vanillaAttack || !plain || m.evading) e.setCancelled(true);
        else engine.bodies.attack(m);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProjectileHit(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        Strike s = engine.projectiles.claim(pr);
        if (s == null) return;
        e.setCancelled(true);
        Entity hit = e.getHitEntity();
        pr.remove();
        if (hit instanceof Player p && engine.validTarget(p)) s.apply(rt, p, pr.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent e) {
        if (e.getEntity() instanceof Projectile) engine.projectiles.forget(e.getEntity().getUniqueId());
    }

    // ------------------------------------------------------------------ vanilla side effects

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent e) {
        if (e instanceof EntityCombustByEntityEvent || e instanceof EntityCombustByBlockEvent) return;
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) {
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSplit(SlimeSplitEvent e) {
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPrime(ExplosionPrimeEvent e) {
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        if (mob(e.getEntity()) != null) e.blockList().clear();
    }

    @EventHandler(ignoreCancelled = true)
    public void onChangeBlock(EntityChangeBlockEvent e) {
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpell(EntitySpellCastEvent e) {
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    /** Vanilla potion effects (witch drinks, splash clouds, wither roses) would bypass the RPG status system. */
    @EventHandler(ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent e) {
        if (e.getAction() == EntityPotionEffectEvent.Action.REMOVED || e.getAction() == EntityPotionEffectEvent.Action.CLEARED) return;
        if (!VANILLA_POTION_CAUSES.contains(e.getCause()) || mob(e.getEntity()) == null) return;
        e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEvent e) {
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(EntityDropItemEvent e) {
        if (mob(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent e) {
        Entity en = e.getRightClicked();
        if (mob(en) != null || Nameplates.isPlate(en)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteractAt(PlayerInteractAtEntityEvent e) {
        Entity en = e.getRightClicked();
        if (mob(en) != null || Nameplates.isPlate(en)) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ orphans

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) clean(en);
    }

    /** Removes tagged mobs and plates that no longer belong to a live registry entry (crash leftovers). */
    public int clean(Entity en) {
        if (Nameplates.isPlate(en) || gg.resona.mob.body.BodyRigs.isPart(en)) {
            Entity vehicle = en.getVehicle();
            if (vehicle == null || mob(vehicle) == null) {
                en.remove();
                return 1;
            }
            return 0;
        }
        if (MobFactory.tagged(en) && mob(en) == null) {
            en.remove();
            return 1;
        }
        if (natural.isStrayVanillaHostile(en) || natural.isStrayVanillaAnimal(en)) {
            en.remove();
            return 1;
        }
        return 0;
    }

    /** Startup sweep over already loaded entities (one pass). */
    public int cleanLoaded() {
        int n = 0;
        for (World w : Bukkit.getWorlds()) {
            for (Entity en : w.getEntities()) n += clean(en);
        }
        return n;
    }
}
