package gg.resona.pack;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;
import gg.resona.pack.check.BuiltinReferences;
import gg.resona.pack.check.ManifestReport;
import gg.resona.pack.command.PackCommands;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;

/**
 * Resource pack delivery (docs/modules/pack.md): resolves and hashes the pack, hosts it on an embedded HTTP server
 * (or points at a CDN), offers it to players during the configuration phase and enforces the answer. Publishes
 * {@link PackService}. Enabled first so every later module can rely on the pack state.
 */
public final class PackModule implements RpgModule {

    private PackService service;
    private PackListener listener;

    @Override
    public String id() {
        return "pack";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        service = new PackService(plugin);
        plugin.services().register(PackService.class, service);
        listener = new PackListener(service);
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        new PackCommands(service, plugin.getLogger()).register(plugin.commands());
        BuiltinReferences.register(plugin, service);
        service.start();
        // content loads after every module is enabled; the first tick sees the full registries
        if (service.config().checkOnStartup) Bukkit.getScheduler().runTask(plugin, () -> reportCheck(plugin));
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        if (service != null) service.reload();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (listener != null) HandlerList.unregisterAll(listener);
        listener = null;
        if (service != null) service.shutdown();
        service = null;
    }

    private void reportCheck(ResonaPlugin plugin) {
        if (service == null) return;
        ManifestReport r = service.check();
        if (r.missingCount() == 0) {
            plugin.getLogger().info("Pack check: all " + r.checkedCount() + " referenced assets are in the pack");
        } else {
            plugin.getLogger().info("Pack check: " + r.missingCount() + " of " + r.checkedCount()
                    + " referenced assets are not in the pack (they fall back to vanilla visuals); /rpgpack check lists them");
        }
    }
}
