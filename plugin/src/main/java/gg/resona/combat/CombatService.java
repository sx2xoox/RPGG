package gg.resona.combat;

import gg.resona.ResonaPlugin;
import gg.resona.combat.engine.CombatConfig;
import gg.resona.combat.engine.CombatState;
import gg.resona.combat.engine.ContributionTracker;
import gg.resona.combat.engine.DamageEngine;
import gg.resona.combat.engine.DamageLogStats;
import gg.resona.combat.engine.DeathManager;
import gg.resona.combat.engine.PlayerCombatant;
import gg.resona.combat.engine.VanillaCombatant;
import gg.resona.combat.hook.MainStatResolver;
import gg.resona.combat.hook.PvpRule;
import gg.resona.combat.hook.RespawnPointProvider;
import gg.resona.combat.hook.ZoneLevelHook;
import gg.resona.combat.status.EffectView;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.combat.status.StatusEffectEngine;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.util.Keys;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;

/**
 * Public combat API: damage and healing, status effects, the {@link Combatant} SPI and the hooks other
 * modules plug into (main stat, zone level, PvP rules, respawn points). Main-thread only.
 */
public final class CombatService {

    public static final DataKey<CombatSettings> SETTINGS = DataKey.account("combat.settings", CombatSettings.class, CombatSettings::new);

    private final ResonaPlugin plugin;
    private final SessionRegistry sessions;
    private final List<CombatantResolver> resolvers = new CopyOnWriteArrayList<>();
    private final Map<UUID, VanillaCombatant> vanilla = new HashMap<>();
    private final List<PvpRule> pvpRules = new CopyOnWriteArrayList<>();
    private final ContributionTracker contributions = new ContributionTracker();
    private final StatusEffectEngine status;
    private DamageEngine damage;
    /** Players whose outgoing hits are logged term by term ({@code /rpgcombat log}), with the running
     *  per-component distribution for the summary: balance checks, off by default. */
    private final Map<UUID, DamageLogStats> damageLog = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<UUID, DamageLogStats> finishedDamageLogs = new java.util.concurrent.ConcurrentHashMap<>();
    private DeathManager deaths;
    private volatile MainStatResolver mainStat;
    private volatile ZoneLevelHook zoneLevel;
    private volatile RespawnPointProvider respawnPoints;
    private CombatConfig config;

    public CombatService(ResonaPlugin plugin, CombatConfig config) {
        this.plugin = plugin;
        this.sessions = plugin.sessions();
        this.config = config;
        this.status = new StatusEffectEngine(new StatusEffectEngine.Host() {
            @Override
            public Combatant resolve(LivingEntity entity) {
                return CombatService.this.resolve(entity);
            }

            @Override
            public void deal(DamageRequest request) {
                CombatService.this.deal(request);
            }

            @Override
            public void heal(Combatant source, Combatant target, double amount) {
                CombatService.this.damage.heal(source, target, amount, false, true);
            }

            @Override
            public boolean harmAllowed(Combatant source, Combatant target) {
                return CombatService.this.harmAllowed(source, target);
            }
        });
        this.status.configure(config.controlDrWindowTicks());
    }

    /** Internal wiring by the module. */
    /** Turns the per-hit damage log of a player on or off; returns the new state. Turning it on
     *  starts a fresh distribution; the finished one stays readable via {@link #damageLogStats}
     *  until the next time it is turned on. */
    public boolean toggleDamageLog(UUID player) {
        DamageLogStats running = damageLog.remove(player);
        if (running != null) {
            finishedDamageLogs.put(player, running);
            return false;
        }
        finishedDamageLogs.remove(player);
        damageLog.put(player, new DamageLogStats());
        return true;
    }

    public boolean logsDamage(UUID player) {
        return player != null && damageLog.containsKey(player);
    }

    /** Records one applied outgoing hit into the player's running distribution, if logging. */
    public void recordDamageLog(UUID player, String skill, double coefficient, double amount, boolean crit) {
        DamageLogStats stats = player == null ? null : damageLog.get(player);
        if (stats != null) stats.record(skill, coefficient, amount, crit);
    }

    /** The running (or most recently finished) distribution of a player, or null if never logged. */
    public DamageLogStats damageLogStats(UUID player) {
        DamageLogStats stats = damageLog.get(player);
        return stats != null ? stats : finishedDamageLogs.get(player);
    }

    public java.util.logging.Logger logger() {
        return plugin.getLogger();
    }

    public void wire(DamageEngine damage, DeathManager deaths, ContentRegistry<StatusEffectDef> effects) {
        this.damage = damage;
        this.deaths = deaths;
        this.status.registry(effects);
    }

    public CombatConfig config() {
        return config;
    }

    public void config(CombatConfig config) {
        this.config = Objects.requireNonNull(config);
        status.configure(config.controlDrWindowTicks());
    }

    // ------------------------------------------------------------------ SPI and hooks

    /** Registers a resolver for entities owned by another module. */
    public void registerResolver(CombatantResolver resolver) {
        resolvers.add(resolver);
        List<CombatantResolver> sorted = new ArrayList<>(resolvers);
        sorted.sort(Comparator.comparingInt(CombatantResolver::priority).reversed());
        resolvers.clear();
        resolvers.addAll(sorted);
    }

    public void unregisterResolver(CombatantResolver resolver) {
        resolvers.remove(resolver);
    }

    private java.util.function.Function<PlayerSession, Element> basicElement = s -> null;

    /** Element of a player's vanilla-driven basic attacks (bow, plain melee); null = physical. */
    public void basicElement(java.util.function.Function<PlayerSession, Element> resolver) {
        this.basicElement = resolver == null ? s -> null : resolver;
    }

    public Element basicElement(PlayerSession s) {
        Element e = s == null ? null : basicElement.apply(s);
        return e == null ? Element.PHYSICAL : e;
    }

    /** Main-stat source for players (class module). Null restores the default (STRENGTH). */
    public void mainStatResolver(MainStatResolver resolver) {
        this.mainStat = resolver;
    }

    public MainStatResolver mainStatResolver() {
        return mainStat;
    }

    /** Level source for unmanaged vanilla mobs (zone module). */
    public void zoneLevelHook(ZoneLevelHook hook) {
        this.zoneLevel = hook;
    }

    /** Respawn location after death (zone module waystones). */
    public void respawnPointProvider(RespawnPointProvider provider) {
        this.respawnPoints = provider;
    }

    public RespawnPointProvider respawnPointProvider() {
        return respawnPoints;
    }

    public void addPvpRule(PvpRule rule) {
        pvpRules.add(rule);
    }

    public void removePvpRule(PvpRule rule) {
        pvpRules.remove(rule);
    }

    /** True when at least one rule exists and all rules allow {@code attacker} to harm {@code victim}. */
    public boolean isPvpAllowed(Player attacker, Player victim) {
        if (attacker == null || victim == null) return false;
        if (attacker.equals(victim)) return true;
        if (pvpRules.isEmpty()) return false;
        for (PvpRule r : pvpRules) {
            try {
                if (!r.allows(attacker, victim)) return false;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "PvP rule failed: " + r.getClass().getName(), e);
                return false;
            }
        }
        return true;
    }

    /** Whether {@code source} may harm {@code target} (PvP rules between two players; always true otherwise). */
    public boolean harmAllowed(Combatant source, Combatant target) {
        if (source == null || target == null) return true;
        if (!source.isPlayer() || !target.isPlayer()) return true;
        if (source.uuid().equals(target.uuid())) return true;
        return isPvpAllowed(Bukkit.getPlayer(source.uuid()), Bukkit.getPlayer(target.uuid()));
    }

    // ------------------------------------------------------------------ combatants

    /**
     * The combatant for an entity: players with a loaded character, entities claimed by a registered
     * resolver, or a default combatant for vanilla mobs. Null for armor stands, NPCs, players without a
     * character and other non-combat entities.
     */
    public Combatant resolve(LivingEntity e) {
        if (e == null) return null;
        if (e instanceof Player p) return player(p);
        if (e.getPersistentDataContainer().has(Keys.NO_COMBAT)) return null;
        for (CombatantResolver r : resolvers) {
            Combatant c;
            try {
                c = r.resolve(e);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Combatant resolver failed: " + r.getClass().getName(), ex);
                continue;
            }
            if (c != null) return c;
        }
        if (!(e instanceof Mob) || e instanceof ArmorStand) return null;
        if (e.getPersistentDataContainer().has(Keys.NPC_ID)) return null;
        VanillaCombatant v = vanilla.get(e.getUniqueId());
        if (v == null || v.entity() != e) {
            v = new VanillaCombatant(e, defaultLevel(e.getLocation()));
            vanilla.put(e.getUniqueId(), v);
        }
        return v;
    }

    /** The resolver owning {@code e}, or null for players and default vanilla combatants. */
    public CombatantResolver owner(LivingEntity e) {
        if (e == null || e instanceof Player) return null;
        for (CombatantResolver r : resolvers) {
            try {
                if (r.resolve(e) != null) return r;
            } catch (Exception ignored) {
                // already logged by resolve()
            }
        }
        return null;
    }

    /** Combatant of a player with a loaded character, else null. */
    public Combatant player(Player p) {
        PlayerSession s = sessions.active(p);
        if (s == null) return null;
        CombatState st = state(s);
        if (st.combatant == null || st.combatant.session() != s) st.combatant = new PlayerCombatant(s, () -> mainStat);
        return st.combatant;
    }

    public CombatState state(PlayerSession s) {
        return s.attachment(CombatState.KEY, CombatState::new);
    }

    private int defaultLevel(Location loc) {
        ZoneLevelHook hook = zoneLevel;
        if (hook == null) return 1;
        try {
            return Math.max(1, hook.levelAt(loc));
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Zone level hook failed", e);
            return 1;
        }
    }

    /** Internal: forget cached default combatants of removed entities. */
    public void forgetEntity(UUID uuid) {
        vanilla.remove(uuid);
        contributions.reset(uuid);
        status.forget(uuid);
        if (deaths != null) deaths.forget(uuid);
    }

    public void sweepCaches() {
        vanilla.values().removeIf(v -> !v.entity().isValid());
        contributions.sweep(System.currentTimeMillis(), config.contributionIdleMillis(), uuid -> {
            var e = Bukkit.getEntity(uuid);
            return e != null && e.isValid();
        });
    }

    // ------------------------------------------------------------------ damage & healing

    /** Runs the full damage pipeline. Never throws for invalid targets; check {@link DamageResult#outcome()}. */
    public DamageResult deal(DamageRequest request) {
        return damage.deal(request);
    }

    private java.util.function.BiPredicate<UUID, UUID> healRule = (source, target) -> true;

    /** Who may heal whom (a duel keeps helpers out); null = everyone. */
    public void healRule(java.util.function.BiPredicate<UUID, UUID> rule) {
        healRule = rule == null ? (source, target) -> true : rule;
    }

    public boolean healAllowed(Combatant source, Combatant target) {
        return source == null || target == null || healRule.test(source.uuid(), target.uuid());
    }

    /**
     * Heals {@code target}, applying the source's HEALING_PERCENT. Shows a heal number to the involved
     * players. Returns the health actually restored.
     */
    public double heal(Combatant source, Combatant target, double amount, boolean isCrit) {
        return damage.heal(source, target, amount, isCrit, true);
    }

    /** Kills a combatant through the normal death flow, crediting {@code killer} (may be null). */
    public void kill(Combatant target, Combatant killer) {
        if (target == null || target.health() <= 0 || target.isDummy()) return;
        target.setHealth(0);
        deaths.onZero(target, killer, null);
    }

    public boolean isDying(LivingEntity e) {
        return deaths.isDying(e);
    }

    /** Current contributions on a victim. */
    public Contributions contributions(LivingEntity victim) {
        return contributions.snapshot(victim.getUniqueId());
    }

    /** Clears contributions (mob reset/leash back to spawn). */
    public void resetContributions(LivingEntity victim) {
        contributions.reset(victim.getUniqueId());
    }

    public ContributionTracker tracker() {
        return contributions;
    }

    // ------------------------------------------------------------------ status effects

    public StatusEffectEngine effects() {
        return status;
    }

    /** Applies an effect; see {@link StatusEffectEngine#apply}. Duration in ticks (0 = definition default). */
    public StatusEffectEngine.ApplyResult applyEffect(LivingEntity target, String effectId, Combatant source,
                                                       int durationTicks, int stacks, double potency, String skill) {
        return status.apply(target, effectId, source, durationTicks, stacks, potency, skill);
    }

    public boolean removeEffect(LivingEntity target, String effectId) {
        return status.remove(target, effectId);
    }

    public boolean hasEffect(LivingEntity target, String effectId) {
        return status.has(target, effectId);
    }

    public int effectStacks(LivingEntity target, String effectId) {
        return status.stacks(target, effectId);
    }

    /** Active effects for HUD/nameplates. */
    public List<EffectView> getActive(LivingEntity target) {
        return status.getActive(target);
    }

    public Component describe(EffectView view) {
        return status.describe(view);
    }

    public boolean canCast(LivingEntity e) {
        return status.canCast(e);
    }

    public boolean canAct(LivingEntity e) {
        return status.canAct(e);
    }

    /** Rooted (bind): may attack and cast but must not move itself (mob charges, leaps, teleports). */
    public boolean isRooted(LivingEntity e) {
        return status.isRooted(e);
    }

    // ------------------------------------------------------------------ settings

    /** The player's account combat settings (never null). */
    public CombatSettings settings(Player p) {
        PlayerSession s = sessions.get(p);
        if (s == null) return new CombatSettings();
        return s.account().data().get(SETTINGS);
    }

    /** Persists a settings change (marks the account document dirty). */
    public void saveSettings(Player p, CombatSettings settings) {
        PlayerSession s = sessions.get(p);
        if (s == null) return;
        s.account().data().set(SETTINGS, settings);
    }

    ResonaPlugin plugin() {
        return plugin;
    }
}
