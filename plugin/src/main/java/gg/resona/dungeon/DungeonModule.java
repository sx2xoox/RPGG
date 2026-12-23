package gg.resona.dungeon;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.hook.RespawnPointProvider;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.dungeon.command.RiftCommands;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ModifierParser;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.content.ThemeParser;
import gg.resona.dungeon.data.LeaderboardRepo;
import gg.resona.dungeon.run.RiftListener;
import gg.resona.dungeon.run.RiftManager;
import gg.resona.dungeon.ui.RiftIcons;
import gg.resona.dungeon.world.InstanceWorld;
import gg.resona.stat.Stat;
import org.bukkit.Material;
import org.bukkit.event.HandlerList;
import org.bukkit.scheduler.BukkitTask;

import java.io.InputStream;

/**
 * Rifts: procedural, timed group dungeons in a void instance world. Publishes {@link RiftService}.
 * Content: {@code content/rifts} (themes) and {@code content/rift_modifiers} (weekly modifiers).
 */
public final class DungeonModule implements RpgModule {

    private ResonaPlugin plugin;
    private RiftConfig config;
    private ContentRegistry<ThemeDef> themes;
    private ContentRegistry<ModifierDef> modifiers;
    private InstanceWorld instance;
    private RiftManager mgr;
    private RiftListener listener;
    private BukkitTask ticker;
    private RespawnPointProvider previousRespawn;
    private RespawnPointProvider respawn;
    private java.util.function.Consumer<org.bukkit.entity.Player> barsListener;
    private static volatile RiftManager statTarget;
    private static volatile boolean statRegistered;

    @Override
    public String id() {
        return "dungeon";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        this.plugin = plugin;
        config = RiftConfig.load(plugin.moduleConfig("dungeon"), plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            RiftIcons.load(pack, plugin.getLogger());
        }
        themes = plugin.content().register("rifts", new ThemeParser(DungeonModule::isBlock));
        modifiers = plugin.content().register("rift_modifiers", new ModifierParser());

        plugin.database().migrate(id(), LeaderboardRepo.MIGRATIONS);
        LeaderboardRepo repo = new LeaderboardRepo(plugin.database());
        repo.cacheSeconds(config.cacheSeconds());

        String prefix = plugin.getConfig().getString("world.instance-prefix", "resona_instance");
        instance = new InstanceWorld(prefix + "_" + config.worldSuffix(), plugin.getLogger());
        instance.create(config.viewDistance());

        mgr = new RiftManager(plugin, config, themes, modifiers, instance, repo);
        listener = new RiftListener(mgr);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        plugin.getServer().getPluginManager().registerEvents(mgr.records(), plugin);

        hookRespawn();
        hookStats();
        plugin.services().find(gg.resona.hud.HudService.class).ifPresent(h -> {
            barsListener = mgr::reshowBar;
            h.onBarsShown(barsListener);
        });
        ActionRegistry.of(plugin.services()).register("rift",
                (ActionRegistry.BackHandler) (p, arg, back) -> {
                    mgr.openGate(p, back);
                    return true;
                }, String::isEmpty, "균열 관문 메뉴 열기");
        new RiftCommands(plugin, mgr).register(plugin.commands());
        plugin.content().validator(this::validate);
        plugin.services().register(RiftService.class, new RiftService(mgr));

        long[] tick = {0};
        ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            long t = tick[0]++;
            mgr.tick(t);
            if (t % 1200 == 0) mgr.seasonCheck();
            if (t % 1200 == 600) mgr.sweepRecords();
        }, 1L, 1L);
    }

    private static boolean isBlock(String name) {
        Material m = Material.matchMaterial(name);
        return m != null && m.isBlock() && !m.isLegacy();
    }

    /** Members respawn in the start room of their running rift; everyone else keeps the previous provider. */
    private void hookRespawn() {
        CombatService combat = plugin.services().find(CombatService.class).orElse(null);
        if (combat == null) return;
        previousRespawn = combat.respawnPointProvider();
        RespawnPointProvider prev = previousRespawn;
        respawn = (session, death) -> {
            var at = mgr.respawnPoint(session.player());
            if (at != null) return at;
            return prev == null ? null : prev.respawnPoint(session, death);
        };
        combat.respawnPointProvider(respawn);
    }

    /** 저주받은 회복: healing done and natural regeneration of members inside a rift. */
    private void hookStats() {
        statTarget = mgr;
        if (statRegistered) return;
        statRegistered = true;
        plugin.stats().register((session, acc) -> {
            RiftManager m = statTarget;
            if (m == null || session.player() == null) return;
            double mult = m.healingMultiplier(session.player());
            if (mult == 1) return;
            acc.add(Stat.HEALING_PERCENT, mult - 1);
            acc.increase(Stat.HEALTH_REGEN, mult - 1);
        });
    }

    private void validate(ContentIssues issues) {
        RiftValidator.validate(plugin, themes.asMap(), modifiers.asMap(), config, issues);
        mgr.contentReloaded();
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        config = RiftConfig.load(plugin.moduleConfig("dungeon"), plugin.getLogger());
        mgr.config(config);
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (ticker != null) ticker.cancel();
        if (mgr != null) mgr.shutdown();
        statTarget = null;
        if (listener != null) HandlerList.unregisterAll(listener);
        if (mgr != null) HandlerList.unregisterAll(mgr.records());
        if (barsListener != null) plugin.services().find(gg.resona.hud.HudService.class).ifPresent(h -> h.removeBarsListener(barsListener));
        barsListener = null;
        ActionRegistry.of(plugin.services()).unregister("rift");
        CombatService combat = plugin.services().find(CombatService.class).orElse(null);
        if (combat != null && respawn != null && combat.respawnPointProvider() == respawn) combat.respawnPointProvider(previousRespawn);
        if (instance != null) instance.unload();
    }
}
