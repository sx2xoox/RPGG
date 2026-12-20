package gg.resona.adventure;

import gg.resona.ResonaPlugin;
import gg.resona.adventure.command.AdventureCommands;
import gg.resona.adventure.content.AdventureValidator;
import gg.resona.adventure.content.PuzzleParser;
import gg.resona.adventure.content.TreasureMapParser;
import gg.resona.adventure.content.VariantParser;
import gg.resona.adventure.content.WorldEventParser;
import gg.resona.adventure.event.EventDirector;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.menu.AdventureMenu;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.adventure.model.VariantDef;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.adventure.puzzle.PuzzleService;
import gg.resona.adventure.treasure.TreasureService;
import gg.resona.adventure.variant.VariantService;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.economy.ShopService;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.mob.model.MobDef;
import gg.resona.progression.codex.CodexEntry;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.PoiDef;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.scheduler.BukkitTask;

import java.io.InputStream;
import java.util.Locale;

/**
 * Open-world surprises (docs/modules/diversity_world.md): world events, treasure maps, environment puzzles,
 * monster variants and the journal that ties them together. Enabled after progression (codex lore, achievements
 * listen to the activities it fires).
 */
public final class AdventureModule implements RpgModule {

    private Adv adv;
    private EventDirector events;
    private TreasureService treasure;
    private PuzzleService puzzles;
    private VariantService variants;
    private AdventureListener listener;
    private BukkitTask slow;
    private BukkitTask fast;

    @Override
    public String id() {
        return "adventure";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        AdventureConfig config = AdventureConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            Displays.loadModels(pack, plugin.getLogger());
        }
        ContentManager cm = plugin.content();
        ContentRegistry<WorldEventDef> eventDefs = cm.register("world_events", new WorldEventParser());
        ContentRegistry<TreasureMapDef> mapDefs = cm.register("treasure_maps", new TreasureMapParser());
        ContentRegistry<PuzzleDef> puzzleDefs = cm.register("puzzles", new PuzzleParser());
        ContentRegistry<VariantDef> variantDefs = cm.register("mob_variants", new VariantParser());
        plugin.database().migrate(id(), TreasureService.STEPS);

        adv = new Adv(plugin, config, eventDefs, mapDefs, puzzleDefs, variantDefs);
        ZoneService zones = plugin.services().get(ZoneService.class);
        Sites sites = new Sites(zones, plugin.getDataFolder(), plugin.getLogger());
        events = new EventDirector(adv);
        treasure = new TreasureService(adv, sites);
        puzzles = new PuzzleService(adv, sites);
        variants = new VariantService(adv);
        events.mapGiver((p, zone) -> treasure.give(p, zone, "event"));
        plugin.services().get(MobService.class).variantHook(variants);
        // Escort events move: anything fighting within 40 blocks of a cart keeps fighting instead of walking home.
        final var evRef = events;
        plugin.services().get(MobService.class).leashFreeHook(at -> {
            for (var ev : evRef.active()) {
                if (ev.def.type() != gg.resona.adventure.model.EventType.CARAVAN_ESCORT) continue;
                Location h = ev.heart();
                if (h != null && h.getWorld() == at.getWorld() && h.distanceSquared(at) <= 40 * 40) return true;
            }
            return false;
        });

        cm.validator(issues -> {
            AdventureValidator.validate(eventDefs.asMap(), mapDefs.asMap(), puzzleDefs.asMap(), variantDefs.asMap(),
                    refs(plugin, cm), issues);
            variants.reload();
        });

        listener = new AdventureListener(adv, events, treasure, puzzles, variants);
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        sweep();
        slow = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            events.tick();
            treasure.tick(now);
            puzzles.tick(now);
        }, 40L, 20L);
        fast = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long now = System.currentTimeMillis();
            events.fastTick();
            treasure.fastTick(now);
            puzzles.fastTick(now);
        }, 41L, 4L);
        // authored dig sites checked against the built world once the worlds are up (§3.6)
        Bukkit.getScheduler().runTaskLater(plugin, () -> treasure.checkSites(null), 600L);

        AdventureCommands cmd = new AdventureCommands(adv, events, treasure, puzzles, variants, sites);
        plugin.commands().register(cmd.admin(), "RESONA 모험 관리 (사건·보물 지도·수수께끼·변종)", "rpgadventure");
        plugin.commands().register(cmd.player("모험"), "모험 수첩 열기", "adventure");
        plugin.services().register(AdventureService.class, new AdventureService(adv, events, treasure, puzzles, variants));
    }

    private static AdventureValidator.Refs refs(ResonaPlugin plugin, ContentManager cm) {
        var services = plugin.services();
        ZoneService zones = services.find(ZoneService.class).orElse(null);
        MobService mobs = services.find(MobService.class).orElse(null);
        ItemService items = services.find(ItemService.class).orElse(null);
        ShopService shops = services.find(ShopService.class).orElse(null);
        return new AdventureValidator.Refs() {
            @Override
            public boolean zone(String id) {
                return zones == null || zones.zone(id).isPresent();
            }

            @Override
            public boolean mob(String id) {
                return mobs == null || mobs.def(id).isPresent();
            }

            @Override
            public String entity(String mobId) {
                if (mobs == null) return null;
                MobDef d = mobs.def(mobId).orElse(null);
                return d == null ? null : d.entity().name().toLowerCase(Locale.ROOT);
            }

            @Override
            public boolean item(String id) {
                return items == null || items.def(id).isPresent();
            }

            @Override
            public boolean lootTable(String id) {
                return items == null || items.hasLootTable(id);
            }

            @Override
            public boolean shop(String id) {
                return shops == null || shops.validTarget(id);
            }

            @Override
            public boolean poi(String id) {
                return zones == null || zones.poi(id).isPresent();
            }

            @Override
            public boolean hiddenPoi(String id) {
                return zones == null || zones.poi(id).map(PoiDef::hidden).orElse(false);
            }

            @Override
            public boolean lore(String id) {
                var reg = cm.registry("codex").orElse(null);
                if (reg == null) return true;
                for (Object o : reg.all()) {
                    if (o instanceof CodexEntry e && e.lore() != null && e.lore().id().equals(id)) return true;
                }
                return false;
            }
        };
    }

    /** Removes adventure entities left in loaded chunks (crash, /reload); later chunks are swept on load. */
    private void sweep() {
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (Displays.isOurs(e)) e.remove();
            }
        }
        gg.resona.adventure.variant.VariantService.clearTeams();
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        if (adv == null) return;
        adv.config = AdventureConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            Displays.loadModels(pack, plugin.getLogger());
        } catch (Exception ignored) {
            // keep the previous model index
        }
        puzzles.cleanup();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (slow != null) slow.cancel();
        if (fast != null) fast.cancel();
        if (listener != null) HandlerList.unregisterAll(listener);
        if (events != null) events.stopAll();
        if (treasure != null) treasure.cleanup();
        if (puzzles != null) puzzles.cleanup();
        plugin.services().find(MobService.class).ifPresent(m -> {
            m.variantHook(null);
            m.leashFreeHook(null);
        });
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof AdventureMenu) p.closeInventory();
        }
    }
}
