package gg.resona.builds;

import gg.resona.ResonaPlugin;
import gg.resona.builds.content.UniqueEffectParser;
import gg.resona.builds.content.UniqueEffectValidator;
import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.clazz.build.EngravingDef;
import gg.resona.clazz.build.EngravingService;
import gg.resona.combat.CombatService;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.module.RpgModule;
import gg.resona.item.ItemService;
import gg.resona.item.render.Tooltips;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.logging.Level;

/**
 * Build diversity, item side (docs/modules/diversity_builds.md §3): unique effects of legendary/mythic gear,
 * 4-piece set mechanics and crafted masterworks, echo summons, and the gear skill patches handed to the class
 * module's engraving layer. Enabled after item, combat, clazz and profession.
 */
public final class BuildsModule implements RpgModule, Listener {

    private ResonaPlugin plugin;
    private ContentRegistry<UniqueEffectDef> registry;
    private UniqueEngine engine;
    private SummonController summons;
    private UniqueTooltips tooltips;
    private BukkitTask task;
    private long ticks;

    @Override
    public String id() {
        return "builds";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        this.plugin = plugin;
        YamlConfiguration cfg = plugin.moduleConfig(id());
        ItemService items = plugin.services().get(ItemService.class);
        CombatService combat = plugin.services().get(CombatService.class);
        registry = plugin.content().register("unique_effects", new UniqueEffectParser());
        summons = new SummonController(plugin, combat);
        summons.maxActive(Math.max(0, cfg.getInt("summons.max-active", 400)));
        engine = new UniqueEngine(plugin, registry, combat, items, summons);
        summons.bind(engine);
        tooltips = new UniqueTooltips(engine);
        Tooltips.addSection(tooltips);

        EngravingService engr = plugin.services().find(EngravingService.class).orElse(null);
        if (engr != null) engr.gearPatches(engine::patches);

        plugin.content().validator(issues -> {
            UniqueEffectValidator.validate(registry.asMap(), id -> items.def(id).isPresent(),
                    id -> items.set(id).map(s -> s.pieces().size()).orElse(null),
                    id -> combat.effects().registry() != null && combat.effects().registry().contains(id),
                    id -> engr == null || engr.def(id).map(EngravingDef::hidden).orElse(false), issues);
            engine.contentReloaded();
            for (var s : plugin.sessions().all()) if (s.hasCharacter() && !s.isLoading()) plugin.stats().markDirty(s);
        });
        plugin.stats().register(engine);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(engine, plugin);
        pm.registerEvents(this, plugin);
        plugin.commands().register(new UniqueCommand(plugin, registry, engine, summons).admin(), "RESONA 고유 효과 관리", "runique");
        plugin.services().register(UniqueEngine.class, engine);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
    }

    private void tick() {
        try {
            summons.tick();
            if (++ticks % 5 == 0) engine.tick();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "Unique effect tick failed", ex);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        summons.clear(e.getPlayer().getUniqueId());
        engine.forget(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onUnload(CharacterUnloadEvent e) {
        summons.clear(e.session().uuid());
        engine.forget(e.session().uuid());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) {
        summons.clear(e.getPlayer().getUniqueId());
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (task != null) task.cancel();
        if (summons != null) summons.clearAll();
        if (tooltips != null) Tooltips.removeSection(tooltips);
    }
}
