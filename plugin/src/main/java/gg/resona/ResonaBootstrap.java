package gg.resona;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;

import java.net.URL;

/**
 * Paper bootstrapper: registers the bundled {@code datapack/resona_world} (custom biomes and features of the RESONA
 * continent, docs/WORLD.md §5.2) before the server loads its registries, so the biomes exist when the world is created.
 */
public final class ResonaBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext ctx) {
        ctx.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY, e -> {
            try {
                URL url = ResonaBootstrap.class.getResource("/datapack/resona_world/pack.mcmeta");
                if (url == null) {
                    ctx.getLogger().error("bundled datapack resona_world is missing from the jar");
                    return;
                }
                String s = url.toString();
                java.net.URI root = java.net.URI.create(s.substring(0, s.length() - "pack.mcmeta".length()));
                e.registrar().discoverPack(root, "resona_world", c -> c.autoEnableOnServerStart(true));
                ctx.getLogger().info("registered datapack resona_world (RESONA biomes)");
            } catch (Exception ex) {
                ctx.getLogger().error("could not register datapack resona_world", ex);
            }
        });
    }
}
