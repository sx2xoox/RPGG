package gg.resona.combat;

import gg.resona.ResonaPlugin;
import gg.resona.combat.display.DamageIndicators;
import gg.resona.combat.display.LowHealthFeedback;
import gg.resona.combat.dummy.TrainingDummies;
import gg.resona.combat.engine.CombatConfig;
import gg.resona.combat.engine.CombatState;
import gg.resona.combat.engine.DamageEngine;
import gg.resona.combat.engine.DeathManager;
import gg.resona.combat.engine.EnvironmentRules;
import gg.resona.combat.listener.ProjectileTracker;
import gg.resona.combat.listener.VanillaCombatListener;
import gg.resona.combat.status.StatusEffectDef;
import gg.resona.combat.status.StatusEffectEngine;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.module.RpgModule;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;

/**
 * Combat: damage engine, status effects, deaths and respawn, vanilla damage bridge, floating combat
 * text, low-health feedback and training dummies. Publishes {@link CombatService}.
 */
public final class CombatModule implements RpgModule, Listener {

    /** Character-scoped persistent effects (e.g. the death debuff) across relogs. */
    public static final class PersistedEffects {
        public List<Entry> entries = new ArrayList<>();

        public static final class Entry {
            public String id;
            public int remaining;
            public int stacks = 1;
        }
    }

    public static final DataKey<PersistedEffects> EFFECTS =
            DataKey.character("combat.effects", PersistedEffects.class, PersistedEffects::new);

    private ResonaPlugin plugin;
    private CombatService service;
    private DamageIndicators indicators;
    private LowHealthFeedback lowHealth;
    private TrainingDummies dummies;
    private ProjectileTracker projectiles;
    private EnvironmentRules environment;
    private BukkitTask task;
    private int tick;

    @Override
    public String id() {
        return "combat";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        this.plugin = plugin;
        var cfgFile = plugin.moduleConfig(id());
        CombatConfig config = CombatConfig.load(cfgFile);
        environment = new EnvironmentRules();
        environment.load(cfgFile.getConfigurationSection("environment"), msg -> plugin.getLogger().warning("modules/combat.yml " + msg));

        service = new CombatService(plugin, config);
        indicators = new DamageIndicators(plugin, service);
        lowHealth = new LowHealthFeedback(service, plugin.sessions());
        DeathManager deaths = new DeathManager(plugin, service, lowHealth);
        DamageEngine engine = new DamageEngine(service, plugin.sessions(), service.effects(), indicators, deaths);
        ContentRegistry<StatusEffectDef> effects = plugin.content().register("status_effects", StatusEffectDef::parse);
        service.wire(engine, deaths, effects);
        plugin.content().validator(issues -> validate(effects, issues));

        projectiles = new ProjectileTracker();
        dummies = new TrainingDummies(service);
        service.registerResolver(dummies);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new VanillaCombatListener(plugin, service, deaths, projectiles, environment), plugin);
        pm.registerEvents(deaths, plugin);
        pm.registerEvents(dummies, plugin);
        pm.registerEvents(this, plugin);

        new CombatCommands(service, dummies).register(plugin.commands());
        plugin.services().register(CombatService.class, service);

        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) VanillaCombatListener.cleanLoaded(e);
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private void validate(ContentRegistry<StatusEffectDef> effects, gg.resona.core.content.ContentIssues issues) {
        for (StatusEffectDef d : effects.all()) {
            if (d.convertInto() != null && !effects.contains(d.convertInto())) {
                issues.error("status_effects:" + d.id() + ".convert.into", "unknown status effect '" + d.convertInto() + "'");
            }
        }
        String debuff = service.config().deathDebuff();
        if (debuff != null && !debuff.isBlank() && service.config().deathDebuffTicks() > 0 && !effects.contains(debuff)) {
            issues.error("modules/combat.yml:death.debuff-effect", "unknown status effect '" + debuff + "'");
        }
    }

    private void tick() {
        tick++;
        service.effects().tick();
        indicators.tick();
        if (tick % 10 == 0) {
            lowHealth.tick();
            dummies.tick();
        }
        if (tick % 600 == 0) {
            service.sweepCaches();
            projectiles.sweep(Bukkit.getCurrentTick());
        }
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        var cfgFile = plugin.moduleConfig(id());
        service.config(CombatConfig.load(cfgFile));
        environment.load(cfgFile.getConfigurationSection("environment"), msg -> plugin.getLogger().warning("modules/combat.yml " + msg));
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (task != null) task.cancel();
        HandlerList.unregisterAll(this);
        if (indicators != null) indicators.removeAll();
        if (service != null) {
            for (PlayerSession s : plugin.sessions().all()) {
                CombatState st = s.attachment(CombatState.KEY);
                if (st != null && st.tintActive) lowHealth.clear(s.player(), st);
            }
            service.effects().shutdown();
        }
        if (projectiles != null) projectiles.clear();
        if (dummies != null) dummies.clear();
    }

    // ------------------------------------------------------------------ character lifecycle

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent event) {
        PlayerSession s = event.session();
        PersistedEffects saved = s.character().peek(EFFECTS);
        if (saved.entries.isEmpty()) return;
        List<StatusEffectEngine.Persisted> list = new ArrayList<>(saved.entries.size());
        for (PersistedEffects.Entry e : saved.entries) {
            if (e.id != null && e.remaining > 0) list.add(new StatusEffectEngine.Persisted(e.id, e.remaining, Math.max(1, e.stacks)));
        }
        // Entries are rewritten on unload; clearing now keeps a crash from resurrecting expired effects.
        s.character().get(EFFECTS).entries.clear();
        Player p = s.player();
        // Restore after the join teleport so attribute modifiers land on the settled entity.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && plugin.sessions().active(p) == s) service.effects().restore(p, list);
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUnload(CharacterUnloadEvent event) {
        PlayerSession s = event.session();
        Player p = s.player();
        PersistedEffects data = s.character().get(EFFECTS);
        data.entries.clear();
        for (StatusEffectEngine.Persisted e : service.effects().exportPersistent(p)) {
            PersistedEffects.Entry en = new PersistedEffects.Entry();
            en.id = e.id();
            en.remaining = e.remainingTicks();
            en.stacks = e.stacks();
            data.entries.add(en);
        }
        service.effects().clear(p);
        CombatState st = s.attachment(CombatState.KEY);
        if (st != null && st.tintActive) lowHealth.clear(p, st);
    }
}
