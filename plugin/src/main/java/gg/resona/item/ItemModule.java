package gg.resona.item;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import com.mojang.brigadier.tree.LiteralCommandNode;
import gg.resona.core.economy.WalletService;
import gg.resona.item.command.ForgeCommands;
import gg.resona.item.command.ItemCommand;
import gg.resona.item.forge.ForgeConfig;
import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.GemFamily;
import gg.resona.item.forge.SalvageRule;
import gg.resona.item.forge.content.ForgeContentValidator;
import gg.resona.item.forge.content.GemFamilyParser;
import gg.resona.item.forge.content.SalvageRuleParser;
import gg.resona.item.forge.menu.ForgeMenus;
import gg.resona.item.render.ItemModels;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import gg.resona.item.content.AffixParser;
import gg.resona.item.content.ItemContentValidator;
import gg.resona.item.content.ItemDefParser;
import gg.resona.item.content.ItemSetParser;
import gg.resona.item.content.LootTableParser;
import gg.resona.item.drop.GroundDrops;
import gg.resona.item.equip.EquipmentManager;
import gg.resona.item.equip.OffhandShieldDisplay;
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

import java.io.IOException;
import java.io.InputStream;

/**
 * Custom items: definitions, affixes, sets, loot tables, rolled gear, tooltips, equipment (armor + accessory
 * slots), item stats, consumables, owned ground loot and anti-dupe auditing, and the forge (enhancement, sockets and
 * gems, reforging, salvage, item lock). Publishes {@link ItemService} and {@link ForgeService}.
 */
public final class ItemModule implements RpgModule, Listener {

    private ItemService service;
    private GroundDrops drops;
    private EquipmentManager equipment;
    private TooltipRefresher refresher;
    private AntiDupeScanner dupes;
    private BukkitTask ticker;
    private ForgeService forge;
    private OffhandShieldDisplay offhandShields;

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
        ContentRegistry<GemFamily> gems = cm.register("gems", new GemFamilyParser());
        ContentRegistry<SalvageRule> salvage = cm.register("salvage", new SalvageRuleParser());

        service = new ItemService(plugin, items, affixes, sets, tables);
        drops = new GroundDrops(plugin, service);
        drops.configure(cfg.getConfigurationSection("drops"));
        equipment = new EquipmentManager(plugin, service, drops);
        refresher = new TooltipRefresher(plugin, service, equipment, cfg.getInt("tooltips.refresh-players-per-tick", 8));
        equipment.setRefresher(refresher);
        service.attach(equipment, drops, refresher);
        dupes = new AntiDupeScanner(plugin, service, equipment);
        dupes.configure(cfg.getConfigurationSection("anti-dupe"));

        forge = new ForgeService(plugin, service, plugin.services().get(WalletService.class), items, gems, salvage);
        configureForge(plugin, cfg);
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            ItemModels.load(pack, plugin.getLogger());
        } catch (IOException e) {
            plugin.getLogger().warning("Cannot read the bundled resource pack for forge models: " + e);
        }

        cm.validator(issues -> {
            ItemContentValidator.validate(items.asMap(), affixes.asMap(), sets.asMap(), tables.asMap(), issues);
            ForgeContentValidator.validate(items.asMap(), gems.asMap(), salvage.asMap(),
                    forge.config().gems().combineGold().size(), issues);
            service.onContentLoaded();
            forge.onContentLoaded();
            for (Player p : Bukkit.getOnlinePlayers()) refresher.queue(p);
            forge.forEachOpen(ForgeMenus.Marker::refreshView);
        });

        plugin.services().register(ItemService.class, service);
        plugin.services().register(ForgeService.class, forge);
        plugin.stats().register(equipment);

        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(equipment, plugin);
        pm.registerEvents(drops, plugin);
        pm.registerEvents(new ConsumableListener(plugin, service), plugin);
        pm.registerEvents(new VanillaGuard(service), plugin);
        pm.registerEvents(new gg.resona.item.guard.BowAmmo(plugin, service), plugin);
        pm.registerEvents(forge, plugin);
        pm.registerEvents(this, plugin);
        offhandShields = new OffhandShieldDisplay(plugin);
        pm.registerEvents(offhandShields, plugin);
        offhandShields.start();

        drops.start();
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            equipment.tick();
            refresher.tick();
            dupes.tick();
        }, 1L, 1L);

        ForgeCommands forgeCommands = new ForgeCommands(forge);
        LiteralCommandNode<CommandSourceStack> admin = new ItemCommand(service, plugin.sessions(), dupes).build();
        admin.addChild(forgeCommands.admin());
        plugin.commands().register(admin, "RESONA 아이템 관리", "ritem");
        plugin.commands().register(forgeCommands.lock(), "손에 든 장비 잠금 전환", "itemlock");
        if (forge.config().playerCommands()) {
            plugin.commands().register(forgeCommands.station("대장간", ForgeTab.ENHANCE), "대장간 열기", "forge");
            plugin.commands().register(forgeCommands.station("강화", ForgeTab.ENHANCE), "강화 열기", "enhance");
            plugin.commands().register(forgeCommands.station("보석", ForgeTab.GEMS), "보석 세공 열기", "gems");
            plugin.commands().register(forgeCommands.station("재련", ForgeTab.REFORGE), "재련 열기", "reforge");
            plugin.commands().register(forgeCommands.station("분해", ForgeTab.SALVAGE), "분해 열기", "salvage");
        }
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        YamlConfiguration cfg = plugin.moduleConfig(id());
        drops.configure(cfg.getConfigurationSection("drops"));
        dupes.configure(cfg.getConfigurationSection("anti-dupe"));
        configureForge(plugin, cfg);
        forge.forEachOpen(ForgeMenus.Marker::refreshView);
    }

    private void configureForge(ResonaPlugin plugin, YamlConfiguration cfg) {
        forge.configure(ForgeConfig.parse(cfg.getConfigurationSection("forge"),
                msg -> plugin.getLogger().warning("modules/item.yml forge: " + msg)));
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (ticker != null) ticker.cancel();
        if (offhandShields != null) offhandShields.stop();
        if (drops != null) drops.shutdown();
        if (forge != null) forge.shutdown();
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
