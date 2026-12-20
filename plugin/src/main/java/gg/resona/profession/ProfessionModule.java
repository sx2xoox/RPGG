package gg.resona.profession;

import gg.resona.ResonaPlugin;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.WalletService;
import gg.resona.core.module.RpgModule;
import gg.resona.hud.HudService;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.npc.DialogueService;
import gg.resona.profession.buff.BuffController;
import gg.resona.profession.command.ProfessionCommand;
import gg.resona.profession.content.Blocks;
import gg.resona.profession.content.BuffParser;
import gg.resona.profession.content.GatheringParser;
import gg.resona.profession.content.ProfessionParser;
import gg.resona.profession.content.ProfessionValidator;
import gg.resona.profession.content.RecipeParser;
import gg.resona.profession.craft.CraftController;
import gg.resona.profession.craft.StationListener;
import gg.resona.profession.gather.Depletion;
import gg.resona.profession.gather.FishingController;
import gg.resona.profession.gather.GatherController;
import gg.resona.profession.gather.NodeIndex;
import gg.resona.profession.hook.NpcHooks;
import gg.resona.profession.menu.MenuContext;
import gg.resona.profession.menu.OpenMenus;
import gg.resona.profession.menu.Ui;
import gg.resona.profession.model.BuffDef;
import gg.resona.profession.model.GatheringDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profession.progress.Progress;
import gg.resona.zone.ZoneService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * Professions: four gathering (mining, woodcutting, herbalism, fishing) and four crafting (smithing, alchemy, cooking,
 * jewelcrafting) professions with levels 1–100, mastery perks, per-player gathering nodes, zone fishing tables,
 * station crafting with quality, and food/elixir buffs. Publishes {@link ProfessionService}; registers the NPC open
 * target and condition {@code profession}, the action {@code profession[:<id>]}, {@code /rpgprof} and
 * {@code /전문기술}. See docs/modules/profession.md.
 */
public final class ProfessionModule implements RpgModule, Listener {

    private volatile ProfessionConfig config;
    private volatile ContentView view = ContentView.EMPTY;
    private int generation;
    private GatherController gather;
    private FishingController fishing;
    private CraftController craft;
    private BuffController buffs;
    private StationListener stations;
    private OpenMenus openMenus;
    private BukkitTask menuTask;
    private DialogueService dialogue;

    @Override
    public String id() {
        return "profession";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        config = ProfessionConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            Ui.loadModels(pack, plugin.getLogger());
        } catch (IOException e) {
            plugin.getLogger().warning("Profession: cannot read the bundled resource pack index: " + e);
        }

        ItemService items = plugin.services().get(ItemService.class);
        HudService hud = plugin.services().get(HudService.class);
        ZoneService zones = plugin.services().get(ZoneService.class);
        WalletService wallet = plugin.services().find(WalletService.class).orElse(null);

        Blocks blocks = new Blocks(Material::isBlock);
        ContentManager cm = plugin.content();
        ContentRegistry<ProfessionDef> professions = cm.register("professions", new ProfessionParser(blocks));
        ContentRegistry<GatheringDef> gathering = cm.register("gathering_nodes", new GatheringParser(blocks));
        ContentRegistry<RecipeDef> recipes = cm.register("recipes", new RecipeParser());
        ContentRegistry<BuffDef> buffDefs = cm.register("buffs", new BuffParser());

        Progress progress = new Progress(() -> view, hud);
        gather = new GatherController(plugin, () -> config, () -> view, zones, items, hud, progress, new NodeIndex(), new Depletion());
        fishing = new FishingController(plugin, () -> config, () -> view, zones, items, hud, progress);
        craft = new CraftController(plugin, () -> config, () -> view, items, hud, progress);
        buffs = new BuffController(plugin, () -> config, () -> view, items, hud);
        openMenus = new OpenMenus();
        MenuContext menus = new MenuContext(plugin, items, progress, craft, buffs, wallet, () -> view, () -> config, openMenus);
        ProfessionService service = new ProfessionService(() -> view, progress, gather, craft, buffs, menus);
        stations = new StationListener(plugin, () -> config, () -> view, zones,
                (p, prof, loc) -> service.openCrafting(p, prof, loc, null));
        craft.onChange(openMenus::refreshAll);

        cm.validator(issues -> {
            ProfessionValidator.validate(professions.asMap(), gathering.asMap(), recipes.asMap(), buffDefs.asMap(),
                    new ProfessionValidator.Lookup() {
                        @Override
                        public ProfessionValidator.ItemInfo item(String id) {
                            ItemDef d = items.def(id).orElse(null);
                            return d == null ? null : new ProfessionValidator.ItemInfo(d.isGear(), d.consume() != null);
                        }

                        @Override
                        public boolean lootTable(String id) {
                            return items.hasLootTable(id);
                        }

                        @Override
                        public String zone(String idOrAlias) {
                            return zones.canonical(idOrAlias);
                        }
                    }, issues);
            view = new ContentView(professions.asMap(), gathering.asMap(), recipes.asMap(), buffDefs.asMap(), zones::canonical, ++generation);
            gather.contentReloaded();
        });

        plugin.services().register(ProfessionService.class, service);
        plugin.stats().register(buffs);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(stations, plugin);
        pm.registerEvents(gather, plugin);
        pm.registerEvents(fishing, plugin);
        pm.registerEvents(craft, plugin);
        pm.registerEvents(buffs, plugin);
        pm.registerEvents(this, plugin);

        gather.start();
        craft.start();
        buffs.start();
        menuTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> openMenus.refreshCrafting(craft::crafting), 10L, 10L);

        dialogue = plugin.services().find(DialogueService.class).orElse(null);
        if (dialogue != null) NpcHooks.register(dialogue, service);
        ActionRegistry.of(plugin.services()).register("profession", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (arg == null || arg.isEmpty()) return service.openOverview(p, back);
            Profession prof = Profession.parse(arg);
            if (prof == null) return false;
            return prof.crafting() ? service.openCrafting(p, prof, null, back) : service.openMastery(p, prof, back);
        }, arg -> arg.isEmpty() || Profession.parse(arg) != null, "전문 기술 창 열기 (profession, profession:<전문 기술 id>)");

        ProfessionCommand cmd = new ProfessionCommand(plugin, service, progress, gather, buffs, () -> view);
        plugin.commands().register(cmd.admin(), "RESONA 전문 기술 관리", "rprof");
        if (config.playerCommand()) plugin.commands().register(cmd.player(), "전문 기술 창 열기", "professions");
    }

    /** A block may open only one profession's crafting menu. */

    @Override
    public void reload(ResonaPlugin plugin) {
        config = ProfessionConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (menuTask != null) menuTask.cancel();
        if (craft != null) craft.stop();
        if (gather != null) gather.stop();
        if (buffs != null) buffs.stop();
        if (dialogue != null) NpcHooks.unregister(dialogue);
        ActionRegistry.of(plugin.services()).unregister("profession");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        openMenus.forget(e.getPlayer().getUniqueId());
        stations.forget(e.getPlayer().getUniqueId());
    }
}
