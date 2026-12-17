package gg.resona.item;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.item.command.ItemCommand;
import gg.resona.item.content.AffixParser;
import gg.resona.item.content.ItemContentValidator;
import gg.resona.item.content.ItemDefParser;
import gg.resona.item.content.ItemSetParser;
import gg.resona.item.content.LootTableParser;
import gg.resona.item.drop.GroundDrops;
import gg.resona.item.equip.EquipmentManager;
import gg.resona.item.equip.TooltipRefresher;
import gg.resona.item.guard.AntiDupeScanner;
import gg.resona.item.guard.ConsumableListener;
import gg.resona.item.guard.VanillaGuard;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitTask;

/**
 * Custom items: definitions, affixes, sets, loot tables, rolled gear, tooltips, equipment (armor + accessory
 * slots), item stats, consumables, owned ground loot and anti-dupe auditing. Publishes {@link ItemService}.
 */
public final class ItemModule implements RpgModule, Listener {

    private ItemService service;
    private GroundDrops drops;
    private EquipmentManager equipment;
    private TooltipRefresher refresher;
    private AntiDupeScanner dupes;
    private BukkitTask ticker;

    @Override
    public String id() {
        return "item";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        YamlConfiguration cfg = plugin.moduleConfig(id());
        ContentManager cm = plugin.content();
        ContentRegistry<ItemDef> items = cm.register("items", new ItemDefParser(ItemModule::isItemMaterial));
        ContentRegistry<AffixDef> affixes = cm.register("affixes", new AffixParser());
        ContentRegistry<ItemSetDef> sets = cm.register("item_sets", new ItemSetParser());
        ContentRegistry<LootTable> tables = cm.register("loot_tables", new LootTableParser());

        service = new ItemService(plugin, items, affixes, sets, tables);
        drops = new GroundDrops(plugin, service);
        drops.configure(cfg.getConfigurationSection("drops"));
        equipment = new EquipmentManager(plugin, service, drops);
        refresher = new TooltipRefresher(plugin, service, equipment, cfg.getInt("tooltips.refresh-players-per-tick", 8));
        equipment.setRefresher(refresher);
        service.attach(equipment, drops, refresher);
        dupes = new AntiDupeScanner(plugin, service, equipment);
        dupes.configure(cfg.getConfigurationSection("anti-dupe"));

        cm.validator(issues -> {
            ItemContentValidator.validate(items.asMap(), affixes.asMap(), sets.asMap(), tables.asMap(), issues);
            service.onContentLoaded();
            for (Player p : Bukkit.getOnlinePlayers()) refresher.queue(p);
        });

        plugin.services().register(ItemService.class, service);
        plugin.stats().register(equipment);

        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(equipment, plugin);
        pm.registerEvents(drops, plugin);
        pm.registerEvents(new ConsumableListener(plugin, service), plugin);
        pm.registerEvents(new VanillaGuard(service), plugin);
        pm.registerEvents(new gg.resona.item.guard.BowAmmo(plugin, service), plugin);
        pm.registerEvents(this, plugin);

        drops.start();
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            equipment.tick();
            refresher.tick();
            dupes.tick();
        }, 1L, 1L);

        plugin.commands().register(new ItemCommand(service, plugin.sessions(), dupes).build(), "RESONA 아이템 관리", "ritem");
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        YamlConfiguration cfg = plugin.moduleConfig(id());
        drops.configure(cfg.getConfigurationSection("drops"));
        dupes.configure(cfg.getConfigurationSection("anti-dupe"));
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (ticker != null) ticker.cancel();
        if (drops != null) drops.shutdown();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        refresher.forget(e.getPlayer().getUniqueId());
        drops.forget(e.getPlayer().getUniqueId());
    }

    private static boolean isItemMaterial(String key) {
        Material m = Material.matchMaterial(key);
        return m != null && m.isItem() && !m.isLegacy();
    }
}
