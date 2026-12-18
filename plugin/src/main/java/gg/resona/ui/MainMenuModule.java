package gg.resona.ui;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import gg.resona.ResonaPlugin;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Messages;
import gg.resona.core.text.PackModels;
import gg.resona.ui.hub.HubEntry;
import gg.resona.ui.hub.HubEntryParser;
import gg.resona.ui.hub.HubMenu;
import gg.resona.ui.hub.HubValidator;
import gg.resona.ui.input.MenuKeyListener;
import gg.resona.ui.join.JoinService;
import gg.resona.ui.menu.MenuService;
import gg.resona.ui.tab.TabListService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

import java.io.InputStream;
import java.util.function.Consumer;

/**
 * Main menu (hub), character sheet with attribute allocation, settings, tab list, join experience and MOTD.
 * Publishes {@link MainMenuService}. Commands: {@code /메뉴} ({@code menu}) with {@code 캐릭터}/{@code character} and
 * {@code 설정}/{@code settings}; Shift+F opens the hub (see docs/modules/ui.md).
 */
public final class MainMenuModule implements RpgModule {

    private MainMenuService service;
    private TabListService tab;
    private JoinService join;
    private MenuKeyListener keys;

    @Override
    public String id() {
        return "ui";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        UiConfig config = loadConfig(plugin);
        indexPack(plugin);
        ContentRegistry<HubEntry> entries = plugin.content().register("main_menu",
                new HubEntryParser(() -> HubMenu.reservedSlots(service.config())));
        service = new MainMenuService(plugin, entries, config);
        service.townOnly(plugin.moduleConfig("economy").getBoolean("access.town-only", true));
        plugin.services().register(MainMenuService.class, service);
        plugin.content().validator(issues -> HubValidator.validate(entries.all(), new HubValidator.Lookups(
                a -> ActionRegistry.of(plugin.services()).isValid(a),
                p -> ActionRegistry.of(plugin.services()).hasPrefix(p),
                Messages::has,
                PackModels::contains,
                m -> plugin.moduleIds().contains(m)), issues));

        plugin.services().find(MenuService.class).ifPresent(m -> m.clickVolume(service::volume));

        tab = new TabListService(plugin, config);
        join = new JoinService(plugin, service, config);
        keys = new MenuKeyListener(plugin, service);
        var pm = plugin.getServer().getPluginManager();
        pm.registerEvents(tab, plugin);
        pm.registerEvents(join, plugin);
        pm.registerEvents(keys, plugin);
        pm.registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
            public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) {
                service.forget(e.getPlayer().getUniqueId());
            }
        }, plugin);
        tab.start();
        join.start();
        registerCommands(plugin);
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        UiConfig config = loadConfig(plugin);
        indexPack(plugin);
        service.config(config);
        service.townOnly(plugin.moduleConfig("economy").getBoolean("access.town-only", true));
        tab.reload(config);
        join.reload(config);
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (join != null) join.stop();
        if (tab != null) {
            tab.stop();
            tab.clearAll();
            HandlerList.unregisterAll(tab);
        }
        if (join != null) HandlerList.unregisterAll(join);
        if (keys != null) HandlerList.unregisterAll(keys);
        plugin.services().find(MenuService.class).ifPresent(m -> m.clickVolume(null));
    }

    private static UiConfig loadConfig(ResonaPlugin plugin) {
        Consumer<String> warn = msg -> plugin.getLogger().warning("modules/ui.yml " + msg);
        return UiConfig.load(plugin.moduleConfig("ui"), warn);
    }

    /** Indexes the bundled pack's item models once so icons fall back to vanilla items for models the pack lacks. */
    static void indexPack(ResonaPlugin plugin) {
        if (PackModels.indexed()) return;
        try (InputStream in = plugin.getResource(PackModels.PACK_RESOURCE)) {
            if (in != null) PackModels.load(in, plugin.getLogger());
        } catch (java.io.IOException e) {
            plugin.getLogger().warning("Cannot read the bundled resource pack: " + e);
        }
    }

    // ------------------------------------------------------------------ commands

    private void registerCommands(ResonaPlugin plugin) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("메뉴")
                .executes(ctx -> run(ctx, p -> service.openHub(p)));
        for (String l : new String[]{"캐릭터", "character"}) {
            root.then(Commands.literal(l).executes(ctx -> run(ctx, p -> service.openCharacter(p, null))));
        }
        for (String l : new String[]{"설정", "settings"}) {
            root.then(Commands.literal(l).executes(ctx -> run(ctx, p -> {
                if (plugin.sessions().get(p) == null) return;
                service.openSettings(p, null);
            })));
        }
        plugin.commands().register(root.build(), "메인 메뉴 · 캐릭터 정보 · 설정", "menu");
    }

    private static int run(CommandContext<CommandSourceStack> ctx, Consumer<Player> action) {
        if (!(ctx.getSource().getSender() instanceof Player p)) {
            ctx.getSource().getSender().sendMessage(Messages.get("ui.common.players_only"));
            return 0;
        }
        action.accept(p);
        return 1;
    }
}
