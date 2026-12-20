package gg.resona.economy;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.WalletService;
import gg.resona.core.module.RpgModule;
import gg.resona.economy.command.EconomyCommand;
import gg.resona.economy.common.ItemCodec;
import gg.resona.economy.common.Ui;
import gg.resona.economy.shop.ShopDef;
import gg.resona.economy.shop.ShopParser;
import gg.resona.economy.shop.ShopValidator;
import gg.resona.item.ItemService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import gg.resona.zone.model.ZoneType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Vendors, storage, mail and the player market. Publishes {@link ShopService}, {@link BankService},
 * {@link MailService} and {@link MarketService}; registers the NPC actions {@code shop:<id>}, {@code bank},
 * {@code bank:shared}, {@code mail} and {@code market}; routes item overflow to the mailbox.
 */
public final class EconomyModule implements RpgModule, Listener {

    private EconomyConfig config;
    private ShopService shops;
    private BankService bank;
    private MailService mail;
    private MarketService market;
    private BukkitTask housekeeping;

    @Override
    public String id() {
        return "economy";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        config = EconomyConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        ItemCodec.logger(plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            Ui.loadModels(pack, plugin.getLogger());
        } catch (IOException e) {
            plugin.getLogger().warning("Economy: cannot read the bundled resource pack index: " + e);
        }
        plugin.database().migrate(id(), EconomySchema.STEPS);

        ItemService items = plugin.services().get(ItemService.class);
        WalletService wallet = plugin.services().get(WalletService.class);

        ContentManager cm = plugin.content();
        ContentRegistry<ShopDef> shopDefs = cm.register("shops", new ShopParser());

        shops = new ShopService(plugin, items, wallet, shopDefs, config);
        mail = new MailService(plugin, plugin.database(), items, wallet, plugin.profiles(), config);
        bank = new BankService(plugin, plugin.database(), items, wallet, plugin.profiles(), mail, config);
        market = new MarketService(plugin, plugin.database(), items, wallet, plugin.profiles(), mail, config);

        cm.validator(issues -> {
            Set<String> classIds = plugin.services().find(ClassService.class)
                    .map(cs -> cs.playable().stream().map(ClassDef::id).collect(Collectors.toSet())).orElse(Set.of());
            ShopValidator.validate(shopDefs.asMap(), items, classIds, issues);
            shops.contentLoaded();
            market.contentReloaded();
        });

        plugin.services().register(ShopService.class, shops);
        plugin.services().register(BankService.class, bank);
        plugin.services().register(MailService.class, mail);
        plugin.services().register(MarketService.class, market);
        items.setOverflowHandler(mail);

        registerActions(plugin, shopDefs);

        Bukkit.getPluginManager().registerEvents(mail, plugin);
        Bukkit.getPluginManager().registerEvents(this, plugin);

        market.start();
        mail.start();
        housekeeping = Bukkit.getScheduler().runTaskTimer(plugin, bank::purgeAudit, 20L * 300, 20L * 3600 * 6);

        EconomyCommand cmd = new EconomyCommand(plugin, wallet, shops, bank, mail, market);
        plugin.commands().register(cmd.admin(), "RESONA 경제 관리", "reco");
        if (config.access().bankCommand()) {
            plugin.commands().register(cmd.open("은행", this::townAccess, p -> {
                bank.open(p, false);
                return true;
            }), "보관함 열기", "bank");
        }
        if (config.access().mailCommand()) {
            plugin.commands().register(cmd.open("우편", p -> true, p -> {
                mail.open(p);
                return true;
            }), "우편함 열기", "mail");
        }
        if (config.access().marketCommand()) {
            plugin.commands().register(cmd.open("거래소", this::townAccess, p -> {
                market.open(p);
                return true;
            }), "거래소 열기", "market");
        }
    }

    /** Bank and market commands work in safe towns only (when {@code access.town-only}). */
    private boolean townAccess(Player p) {
        if (!config.access().townOnly()) return true;
        ResonaPlugin plugin = ResonaPlugin.get();
        return plugin.services().find(ZoneService.class).map(z -> {
            ZoneDef zone = z.zoneAt(p.getLocation());
            return zone != null && zone.type() == ZoneType.SAFE_TOWN;
        }).orElse(true);
    }

    private void registerActions(ResonaPlugin plugin, ContentRegistry<ShopDef> shopDefs) {
        ActionRegistry actions = ActionRegistry.of(plugin.services());
        // back-aware: opened from NPC dialogue, slot 45 returns to the dialogue instead of closing
        actions.register("shop", (ActionRegistry.BackHandler) (p, arg, back) -> shops.open(p, arg, back),
                shops::validTarget, "상점 열기 (shop:<상점 id>[/<분류 id>])");
        actions.register("bank", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (plugin.sessions().active(p) == null) return false;
            bank.open(p, "shared".equals(arg), back);
            return true;
        }, arg -> arg.isEmpty() || arg.equals("shared"), "보관함 열기 (bank, bank:shared)");
        actions.register("mail", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (plugin.sessions().active(p) == null) return false;
            mail.open(p, back);
            return true;
        }, String::isEmpty, "우편함 열기 (mail)");
        actions.register("market", (ActionRegistry.BackHandler) (p, arg, back) -> {
            if (plugin.sessions().active(p) == null) return false;
            market.open(p, back);
            return true;
        }, String::isEmpty, "거래소 열기 (market)");
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        config = EconomyConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        shops.config(config);
        mail.config(config);
        bank.config(config);
        market.config(config);
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (housekeeping != null) housekeeping.cancel();
        if (market != null) market.stop();
        if (mail != null) mail.stop();
        ActionRegistry actions = ActionRegistry.of(plugin.services());
        for (String p : new String[]{"shop", "bank", "mail", "market"}) actions.unregister(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        market.forget(e.getPlayer().getUniqueId());
    }
}
