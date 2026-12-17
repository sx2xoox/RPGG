package gg.resona.combat.engine;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.CombatantResolver;
import gg.resona.combat.Contributions;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.display.LowHealthFeedback;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.hook.RespawnPointProvider;
import gg.resona.core.balance.Balance;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.CharacterRecord;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Death flow for players and mobs.
 *
 * <p>When a pool reaches zero inside a vanilla damage event the entity cannot be killed re-entrantly,
 * so kills are queued and executed at the end of the same server tick ({@link #flushKills()}).
 * Meanwhile the victim is "dying": it takes no damage, deals no damage and cannot be healed.
 */
public final class DeathManager implements Listener {

    private final ResonaPlugin plugin;
    private final CombatService service;
    private final SessionRegistry sessions;
    private final LevelService levels;
    private final LowHealthFeedback lowHealth;
    private final Set<UUID> dying = new HashSet<>();
    private final List<LivingEntity> pendingMobs = new ArrayList<>();
    private final List<Player> pendingPlayers = new ArrayList<>();

    public DeathManager(ResonaPlugin plugin, CombatService service, LowHealthFeedback lowHealth) {
        this.plugin = plugin;
        this.service = service;
        this.sessions = plugin.sessions();
        this.levels = plugin.levels();
        this.lowHealth = lowHealth;
    }

    public boolean isDying(LivingEntity e) {
        if (e instanceof Player p) {
            PlayerSession s = sessions.active(p);
            return s != null && s.isDead();
        }
        return dying.contains(e.getUniqueId());
    }

    public void forget(UUID uuid) {
        dying.remove(uuid);
    }

    /** A combatant's pool reached zero. Idempotent per victim. */
    public void onZero(Combatant victim, Combatant attacker, DamageRequest cause) {
        if (victim.isDummy()) return;
        LivingEntity e = victim.entity();
        if (e == null) return;
        if (victim.isPlayer()) {
            if (!(e instanceof Player p)) return;
            PlayerSession s = sessions.active(p);
            if (s == null) return;
            CombatState st = service.state(s);
            if (st.pendingKill) return;
            st.pendingKill = true;
            pendingPlayers.add(p);
            return;
        }
        if (!dying.add(e.getUniqueId())) return;
        Contributions contrib = service.tracker().snapshot(e.getUniqueId());
        Player killer = killer(attacker, contrib);
        CombatantResolver owner = service.owner(e);
        if (owner != null) {
            try {
                owner.onDeath(victim, killer, contrib);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "onDeath failed in " + owner.getClass().getName(), ex);
            }
        }
        if (killer != null) new CombatKillEvent(victim, killer, contrib, e.getLocation()).callEvent();
        if (killer != null) e.setKiller(killer);
        pendingMobs.add(e);
    }

    private Player killer(Combatant attacker, Contributions contrib) {
        if (attacker != null && attacker.isPlayer()) {
            Player p = Bukkit.getPlayer(attacker.uuid());
            if (p != null && sessions.active(p) != null) return p;
        }
        UUID top = contrib.top();
        if (top != null) {
            Player p = Bukkit.getPlayer(top);
            if (p != null && sessions.active(p) != null) return p;
        }
        return null;
    }

    /** Executes queued kills. Called at the end of every server tick. */
    public void flushKills() {
        if (!pendingPlayers.isEmpty()) {
            Player[] batch = pendingPlayers.toArray(new Player[0]);
            pendingPlayers.clear();
            for (Player p : batch) {
                PlayerSession s = sessions.active(p);
                if (s == null || !p.isOnline() || p.isDead()) continue;
                if (!s.isDead()) {
                    service.state(s).pendingKill = false; // healed before the kill executed
                    continue;
                }
                p.setHealth(0);
            }
        }
        if (!pendingMobs.isEmpty()) {
            LivingEntity[] batch = pendingMobs.toArray(new LivingEntity[0]);
            pendingMobs.clear();
            for (LivingEntity e : batch) {
                if (e.isValid() && !e.isDead()) {
                    e.setHealth(0);
                    // A plugin could have cancelled the death event; never leave an immortal husk behind.
                    if (e.isValid() && !e.isDead()) e.remove();
                }
                dying.remove(e.getUniqueId());
            }
        }
    }

    // ------------------------------------------------------------------ mob death

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (e instanceof Player) return;
        boolean ours = dying.contains(e.getUniqueId());
        Combatant victim = service.resolve(e);
        if (victim == null && !ours) return;
        if (victim != null && victim.isDummy()) return;
        if (!ours && victim != null) {
            // Died outside the RPG pipeline (/kill, unhandled vanilla damage): still run the death flow.
            Contributions contrib = service.tracker().snapshot(e.getUniqueId());
            Player killer = e.getKiller() != null && sessions.active(e.getKiller()) != null ? e.getKiller() : killer(null, contrib);
            CombatantResolver owner = service.owner(e);
            if (owner != null) {
                try {
                    owner.onDeath(victim, killer, contrib);
                } catch (Exception ex) {
                    plugin.getLogger().log(Level.SEVERE, "onDeath failed in " + owner.getClass().getName(), ex);
                }
            }
            if (killer != null) new CombatKillEvent(victim, killer, contrib, e.getLocation()).callEvent();
        }
        boolean vanillaOwned = victim instanceof VanillaCombatant;
        if (!(vanillaOwned && service.config().vanillaMobDrops())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
        dying.remove(e.getUniqueId());
        service.forgetEntity(e.getUniqueId());
    }

    // ------------------------------------------------------------------ player death

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player p = event.getPlayer();
        event.setKeepInventory(true);
        event.getDrops().clear();
        event.setKeepLevel(true);
        event.setDroppedExp(0);
        event.setShouldDropExperience(false);
        event.deathMessage(null);
        PlayerSession s = sessions.active(p);
        if (s == null) return;
        CombatState st = service.state(s);
        st.pendingKill = false;
        st.deathLocation = p.getLocation();
        s.setHealth(0);
        CombatConfig cfg = service.config();

        boolean recent = System.currentTimeMillis() - st.lastHitAt <= cfg.killCreditMillis();
        Component victimName = Component.text(p.getName());
        Component message;
        String killerKey;
        if (recent && st.lastAttackerName != null) {
            message = Messages.get("combat.death.killed_by", Text.ph("victim", victimName), Text.ph("killer", st.lastAttackerName));
            killerKey = st.lastAttackerType == null ? "unknown" : st.lastAttackerType;
        } else {
            String cause = recent && st.lastCause != null ? st.lastCause : vanillaCause(p);
            String key = "combat.death.cause." + cause;
            message = Messages.get(Messages.has(key) ? key : "combat.death.cause.generic", Text.ph("victim", victimName));
            killerKey = "environment:" + cause;
        }

        long lost = applyPenalty(s, cfg.deathXpPenalty());
        event.deathScreenMessageOverride(Messages.get("combat.death.screen", Text.ph("message", message),
                Text.ph("xp", Formats.integer(lost))));
        double r2 = cfg.deathMessageRadius() * cfg.deathMessageRadius();
        for (Player other : p.getWorld().getPlayers()) {
            if (other.equals(p) || other.getLocation().distanceSquared(p.getLocation()) <= r2) other.sendMessage(message);
        }
        if (lost > 0) Messages.send(p, "combat.death.penalty", Text.ph("xp", Formats.integer(lost)),
                Text.ph("percent", Formats.percent(cfg.deathXpPenalty())));

        service.effects().clear(p);
        lowHealth.clear(p, st);
        RpgActivityEvent.fire(p, Activity.DEATH, "death", 1, Map.of("killer", killerKey));
    }

    private long applyPenalty(PlayerSession s, double fraction) {
        if (fraction <= 0) return 0;
        CharacterRecord c = s.character();
        boolean paragon = c.level() >= Balance.MAX_LEVEL;
        long before = paragon ? c.paragonXp() : c.xp();
        levels.deathPenalty(s, fraction);
        long after = paragon ? c.paragonXp() : c.xp();
        return Math.max(0, before - after);
    }

    private static String vanillaCause(Player p) {
        EntityDamageEvent last = p.getLastDamageCause();
        if (last == null) return "generic";
        return last.getCause().name().toLowerCase(Locale.ROOT);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        if (event.getRespawnReason() != PlayerRespawnEvent.RespawnReason.DEATH) return;
        Player p = event.getPlayer();
        PlayerSession s = sessions.active(p);
        if (s == null) return;
        CombatState st = service.state(s);
        Location target = null;
        RespawnPointProvider provider = service.respawnPointProvider();
        if (provider != null) {
            try {
                target = provider.respawnPoint(s, st.deathLocation);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Respawn point provider failed", ex);
            }
        }
        if (target == null || target.getWorld() == null) target = plugin.spawnLocation();
        event.setRespawnLocation(target);
        Bukkit.getScheduler().runTask(plugin, () -> afterRespawn(p));
    }

    private void afterRespawn(Player p) {
        PlayerSession s = sessions.active(p);
        if (s == null || !p.isOnline() || p.isDead()) return;
        CombatConfig cfg = service.config();
        CombatState st = service.state(s);
        st.pendingKill = false;
        st.lastAttackerName = null;
        st.lastCause = null;
        s.setHealth(s.maxHealth());
        s.setMana(s.maxMana());
        st.protectedUntil = System.currentTimeMillis() + cfg.respawnProtectionMillis();
        if (cfg.deathDebuffTicks() > 0 && cfg.deathDebuff() != null && !cfg.deathDebuff().isBlank()) {
            service.effects().apply(p, cfg.deathDebuff(), null, cfg.deathDebuffTicks(), 1, 0, null);
        }
        p.setFireTicks(0);
        p.setFreezeTicks(0);
        p.showTitle(Title.title(Messages.get("combat.respawn.title"),
                Messages.get("combat.respawn.subtitle", Text.ph("seconds", cfg.deathDebuffTicks() / 20)),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(600))));
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_BELL_RESONATE, Sound.Source.PLAYER, 0.6f, 1.2f));
    }

    /** Logout or character switch while a lethal hit is still queued: apply the penalty now. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(CharacterUnloadEvent event) {
        PlayerSession s = event.session();
        CombatState st = s.attachment(CombatState.KEY);
        if (st != null && st.pendingKill && s.isDead() && !s.player().isDead()) {
            st.pendingKill = false;
            applyPenalty(s, service.config().deathXpPenalty());
        }
        pendingPlayers.remove(s.player());
    }
}
