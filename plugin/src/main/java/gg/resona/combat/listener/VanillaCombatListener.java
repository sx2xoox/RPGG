package gg.resona.combat.listener;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import gg.resona.ResonaPlugin;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.CombatantResolver;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.combat.display.DamageIndicators;
import gg.resona.combat.engine.CombatConfig;
import gg.resona.combat.engine.CombatState;
import gg.resona.combat.engine.DamageFormula;
import gg.resona.combat.engine.DeathManager;
import gg.resona.combat.engine.EnvironmentRules;
import gg.resona.combat.engine.SnapshotCombatant;
import gg.resona.combat.status.StatusEffectEngine;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.DragonFireball;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ShulkerBullet;
import org.bukkit.entity.WitherSkull;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bridges vanilla damage into the RPG pipeline. Vanilla damage is zeroed (hurt animation and knockback
 * stay) and replaced by {@link CombatService#deal}. Melee damage scales with the attack charge captured
 * just before vanilla resets it; projectiles use the shooter snapshot taken at launch; environmental
 * damage becomes a fraction of max health ({@link EnvironmentRules}).
 */
public final class VanillaCombatListener implements Listener {

    private final ResonaPlugin plugin;
    private final CombatService service;
    private final SessionRegistry sessions;
    private final DeathManager deaths;
    private final ProjectileTracker projectiles;
    private final EnvironmentRules environment;
    private final List<LivingEntity> resetInvulnerability = new ArrayList<>();

    public VanillaCombatListener(ResonaPlugin plugin, CombatService service, DeathManager deaths,
                                 ProjectileTracker projectiles, EnvironmentRules environment) {
        this.plugin = plugin;
        this.service = service;
        this.sessions = plugin.sessions();
        this.deaths = deaths;
        this.projectiles = projectiles;
        this.environment = environment;
    }

    // ------------------------------------------------------------------ damage

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof LivingEntity victim)) return;
        DamageCause cause = e.getCause();
        // /kill and similar: let vanilla kill; the death handlers run the RPG death flow.
        if (cause == DamageCause.KILL || cause == DamageCause.SUICIDE) return;
        Combatant target = service.resolve(victim);
        if (target == null) return;
        if (service.isDying(victim)) {
            e.setCancelled(true);
            return;
        }
        DamageSource src = e.getDamageSource();
        Entity causing = src.getCausingEntity();
        Entity direct = src.getDirectEntity();
        if (causing instanceof Player cp && victim instanceof Player vp && !cp.equals(vp) && !service.isPvpAllowed(cp, vp)) {
            e.setCancelled(true);
            return;
        }
        if (causing instanceof LivingEntity attacker && attacker != victim && isAttack(cause, attacker)) {
            handleAttack(e, victim, target, cause, attacker, direct);
        } else {
            handleEnvironment(e, target, cause, causing);
        }
    }

    private static boolean isAttack(DamageCause cause, LivingEntity attacker) {
        return switch (cause) {
            case ENTITY_ATTACK, ENTITY_SWEEP_ATTACK, PROJECTILE, SONIC_BOOM -> true;
            case ENTITY_EXPLOSION, MAGIC -> !(attacker instanceof Player);
            default -> false;
        };
    }

    private void handleAttack(EntityDamageEvent e, LivingEntity victim, Combatant target, DamageCause cause,
                              LivingEntity attackerEntity, Entity direct) {
        CombatConfig cfg = service.config();
        boolean projectile = direct instanceof Projectile && direct != attackerEntity;
        Combatant attacker;
        DamageType type;
        Element element = Element.PHYSICAL;
        double coefficient = 1.0;
        boolean aoe = false;

        if (projectile) {
            type = DamageType.PROJECTILE;
            element = projectileElement(direct);
            if (attackerEntity instanceof Player) {
                ProjectileTracker.Shot shot = projectiles.get(direct.getUniqueId());
                if (shot == null) {
                    // Snowballs, eggs, pearls, hooks, wind charges: knockback only.
                    e.setDamage(0);
                    return;
                }
                attacker = shot.attacker();
                coefficient = shot.charge();
            } else {
                attacker = service.resolve(attackerEntity);
            }
        } else if (cause == DamageCause.SONIC_BOOM) {
            type = DamageType.SKILL;
            element = Element.VOID;
            coefficient = cfg.sonicBoomCoefficient();
            attacker = service.resolve(attackerEntity);
        } else if (cause == DamageCause.ENTITY_EXPLOSION) {
            type = DamageType.SKILL;
            coefficient = cfg.creeperCoefficient();
            aoe = true;
            attacker = service.resolve(attackerEntity);
        } else if (cause == DamageCause.MAGIC) {
            type = DamageType.SKILL;
            element = Element.VOID;
            attacker = service.resolve(attackerEntity);
        } else {
            type = DamageType.MELEE;
            if (!service.canAct(attackerEntity)) {
                e.setCancelled(true);
                return;
            }
            attacker = service.resolve(attackerEntity);
            if (attackerEntity instanceof Player p) {
                PlayerSession s = sessions.active(p);
                if (s == null) {
                    e.setCancelled(true);
                    return;
                }
                CombatState st = service.state(s);
                int tick = Bukkit.getCurrentTick();
                float charge = st.lastChargeTick == tick ? st.lastCharge : p.getAttackCooldown();
                if (cause == DamageCause.ENTITY_SWEEP_ATTACK) {
                    coefficient = cfg.sweepCoefficient() * DamageFormula.attackChargeFactor(charge);
                    aoe = true;
                } else {
                    if (victim.getUniqueId().equals(st.lastMeleeTarget) && tick - st.lastMeleeTick < cfg.meleeMinIntervalTicks()) {
                        e.setCancelled(true);
                        return;
                    }
                    st.lastMeleeTarget = victim.getUniqueId();
                    st.lastMeleeTick = tick;
                    coefficient = DamageFormula.attackChargeFactor(charge);
                }
                if (coefficient <= 0) {
                    e.setCancelled(true);
                    return;
                }
            }
        }
        if (attacker == null) {
            handleEnvironment(e, target, cause, attackerEntity);
            return;
        }
        e.setDamage(0);
        DamageResult res = service.deal(DamageRequest.builder(attacker, target).type(type).element(element)
                .coefficient(coefficient).aoe(aoe).fromVanilla(true).build());
        switch (res.outcome()) {
            case APPLIED -> {
                if (!(victim instanceof Player) && cfg.resetMobInvulnerability()) resetInvulnerability.add(victim);
            }
            default -> e.setCancelled(true);
        }
    }

    private static Element projectileElement(Entity projectile) {
        if (projectile instanceof DragonFireball || projectile instanceof WitherSkull || projectile instanceof ShulkerBullet) {
            return Element.VOID;
        }
        if (projectile instanceof Fireball) return Element.FIRE;
        return Element.PHYSICAL;
    }

    private void handleEnvironment(EntityDamageEvent e, Combatant target, DamageCause cause, Entity causing) {
        if (target.isDummy()) {
            e.setDamage(0);
            return;
        }
        EnvironmentRules.Result r = environment.convert(cause, e.getDamage(), target.maxHealth(), target.isPlayer(), target.rank());
        String causeId = cause.name().toLowerCase(Locale.ROOT);
        if (r.kill()) {
            e.setDamage(0);
            service.deal(DamageRequest.builder(null, target).type(DamageType.TRUE).flat(DamageFormula.MAX_DAMAGE)
                    .silent(true).environmentCause(causeId).fromVanilla(true).build());
            return;
        }
        double amount = r.amount();
        if (r.nonLethal()) amount = Math.min(amount, Math.max(0, target.health() - 1));
        if (amount <= 0) {
            e.setCancelled(true);
            return;
        }
        Combatant credit = causing instanceof LivingEntity le ? service.resolve(le) : null;
        e.setDamage(0);
        DamageResult res = service.deal(DamageRequest.builder(credit, target).type(DamageType.ENVIRONMENT)
                .element(environmentElement(cause)).flat(amount).environmentCause(causeId).fromVanilla(true).build());
        if (res.outcome() != DamageResult.Outcome.APPLIED) e.setCancelled(true);
    }

    private static Element environmentElement(DamageCause cause) {
        return switch (cause) {
            case FIRE, FIRE_TICK, LAVA -> Element.FIRE;
            case FREEZE -> Element.FROST;
            case LIGHTNING -> Element.LIGHTNING;
            case MAGIC, WITHER -> Element.VOID;
            default -> Element.PHYSICAL;
        };
    }

    // ------------------------------------------------------------------ healing

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof LivingEntity le)) return;
        Combatant c = service.resolve(le);
        if (c == null) return;
        e.setCancelled(true);
        if (c.isDummy() || c.health() <= 0) return;
        CombatConfig cfg = service.config();
        double factor = switch (e.getRegainReason()) {
            case MAGIC -> cfg.potionHealFactor();
            case MAGIC_REGEN -> cfg.potionRegenFactor();
            case WITHER, WITHER_SPAWN, ENDER_CRYSTAL, CUSTOM -> c.isPlayer() ? 0 : 1.0;
            default -> 0;
        };
        if (factor <= 0) return;
        double amount = e.getAmount() / 20.0 * c.maxHealth() * factor;
        service.heal(c.isPlayer() ? c : null, c, amount, false);
    }

    // ------------------------------------------------------------------ attack charge & projectiles

    /** Captures the attack charge before vanilla resets it during the attack. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPreAttack(PrePlayerAttackEntityEvent e) {
        if (!e.willAttack()) return;
        PlayerSession s = sessions.active(e.getPlayer());
        if (s == null) return;
        CombatState st = service.state(s);
        st.lastCharge = e.getPlayer().getAttackCooldown();
        st.lastChargeTick = Bukkit.getCurrentTick();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShootCheck(EntityShootBowEvent e) {
        if (!service.canAct(e.getEntity())) e.setCancelled(true);
        else if (e.getEntity() instanceof Player p && service.player(p) == null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Combatant c = service.player(p);
        if (c == null) return;
        ItemStack bow = e.getBow();
        double charge = bow != null && bow.getType() == Material.BOW ? DamageFormula.bowForceFactor(e.getForce()) : 1.0;
        projectiles.put(e.getProjectile().getUniqueId(), new ProjectileTracker.Shot(
                new SnapshotCombatant(c, service.effects().dealtMultiplier(p)), charge, Bukkit.getCurrentTick()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        Projectile proj = e.getEntity();
        if (!(proj instanceof AbstractArrow) || !(proj.getShooter() instanceof Player p)) return;
        if (projectiles.has(proj.getUniqueId())) return;
        Combatant c = service.player(p);
        if (c == null) return;
        projectiles.put(proj.getUniqueId(), new ProjectileTracker.Shot(
                new SnapshotCombatant(c, service.effects().dealtMultiplier(p)), 1.0, Bukkit.getCurrentTick()));
    }

    // ------------------------------------------------------------------ lifecycle

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent e) {
        Entity en = e.getEntity();
        if (en instanceof Projectile) {
            projectiles.remove(en.getUniqueId());
            return;
        }
        if (!(en instanceof LivingEntity le) || en instanceof Player) return;
        CombatantResolver owner = service.owner(le);
        if (owner != null) {
            try {
                owner.onRemove(le);
            } catch (Exception ex) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "onRemove failed in " + owner.getClass().getName(), ex);
            }
        }
        service.forgetEntity(en.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) cleanLoaded(en);
    }

    /** Removes stale indicators and undoes stuns that were saved mid-effect. */
    public static void cleanLoaded(Entity en) {
        if (DamageIndicators.isIndicator(en)) {
            en.remove();
            return;
        }
        if (en instanceof LivingEntity le && le.getPersistentDataContainer().has(StatusEffectEngine.UNAWARE_MARK, PersistentDataType.BYTE)) {
            StatusEffectEngine.repairLoaded(le);
        }
    }

    @EventHandler
    public void onTickEnd(ServerTickEndEvent e) {
        deaths.flushKills();
        if (resetInvulnerability.isEmpty()) return;
        for (LivingEntity le : resetInvulnerability) {
            if (le.isValid()) le.setNoDamageTicks(0);
        }
        resetInvulnerability.clear();
    }
}
