package gg.resona.mob;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.item.ItemService;
import gg.resona.mob.command.MobCommands;
import gg.resona.mob.content.MobAffixParser;
import gg.resona.mob.content.MobContentValidator;
import gg.resona.mob.content.MobParser;
import gg.resona.mob.content.SpawnGroupParser;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import gg.resona.mob.reward.KillRewards;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobListener;
import gg.resona.mob.runtime.MobRuntime;
import gg.resona.mob.spawn.NaturalSpawnControl;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.PluginManager;

import java.io.InputStream;
import java.util.logging.Level;

/**
 * Custom mobs: data-driven definitions, natural spawning from spawn groups, abilities with telegraphs, elite
 * affixes, bosses with phases and world bosses, nameplates and kill rewards. Publishes {@link MobService}.
 */
public final class MobModule implements RpgModule, Listener {

    private MobRuntime rt;
    private MobEngine engine;
    private NaturalSpawnControl natural;
    private MobListener listener;

    @Override
    public String id() {
        return "mob";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        CombatService combat = plugin.services().get(CombatService.class);
        ItemService items = plugin.services().get(ItemService.class);
        MobConfig config = loadConfig(plugin);
        ContentManager cm = plugin.content();
        ContentRegistry<MobDef> mobs = cm.register("mobs", new MobParser(MobModule::isMaterial));
        ContentRegistry<MobAffixDef> affixes = cm.register("mob_affixes", new MobAffixParser());
        ContentRegistry<SpawnGroupDef> groups = cm.register("spawn_groups", new SpawnGroupParser());

        rt = new MobRuntime(plugin, combat, items, config, mobs, affixes, groups);
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            rt.models.load(pack, plugin.getLogger());
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Could not read bundled resource pack models", ex);
        }
        java.util.Set<String> packSounds;
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            packSounds = gg.resona.mob.content.PackSounds.read(pack);
        } catch (Exception ex) {
            packSounds = java.util.Set.of();
            plugin.getLogger().log(Level.WARNING, "Could not read bundled resource pack sounds", ex);
        }
        final java.util.Set<String> customSounds = packSounds;
        engine = new MobEngine(rt);
        natural = new NaturalSpawnControl(rt, engine.factory::isSpawning);
        listener = new MobListener(engine, natural);

        MobContentValidator.Refs refs = new MobContentValidator.Refs() {
            @Override
            public boolean lootTable(String id) {
                return items.hasLootTable(id);
            }

            @Override
            public boolean item(String id) {
                return items.def(id).isPresent();
            }

            @Override
            public boolean effect(String id) {
                var reg = combat.effects().registry();
                return reg != null && reg.contains(id);
            }

            @Override
            public boolean zone(String id) {
                return rt.zoneKnown(id);
            }

            @Override
            public boolean sound(Key key) {
                // resona: voices live only in the pack's sounds.json; vanilla keys must be real registry sounds
                if (!Key.MINECRAFT_NAMESPACE.equals(key.namespace())) return customSounds.contains(key.asString());
                return Registry.SOUNDS.get(new NamespacedKey(key.namespace(), key.value())) != null;
            }

            @Override
            public boolean biome(String key) {
                NamespacedKey k = NamespacedKey.fromString(key);
                return k != null && io.papermc.paper.registry.RegistryAccess.registryAccess()
                        .getRegistry(io.papermc.paper.registry.RegistryKey.BIOME).get(k) != null;
            }

            @Override
            public boolean world(String name) {
                return Bukkit.getWorld(name) != null || rt.config.isRpgWorld(name);
            }
        };
        cm.validator(issues -> {
            MobContentValidator.validate(mobs.asMap(), affixes.asMap(), groups.asMap(), refs, issues);
            MobContentValidator.validateWorldBosses(
                    rt.config.worldBoss().bosses().stream().map(MobConfig.WorldBossEntry::mob).toList(), mobs.asMap(), issues);
        });

        combat.registerResolver(engine);
        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(listener, plugin);
        pm.registerEvents(natural, plugin);
        pm.registerEvents(new KillRewards(rt, engine.regionBosses), plugin);
        pm.registerEvents(this, plugin);
        plugin.services().register(MobService.class, new MobService(engine));
        new MobCommands(engine).register(plugin.commands());

        natural.applyAll();
        int orphans = listener.cleanLoaded();
        if (orphans > 0) plugin.getLogger().info("Removed " + orphans + " leftover mob entities");
        engine.start();
    }

    private static MobConfig loadConfig(ResonaPlugin plugin) {
        return MobConfig.load(plugin.moduleConfig("mob"), plugin.mainWorld().getName(),
                msg -> plugin.getLogger().warning("modules/mob.yml " + msg));
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        if (rt == null) return;
        rt.config = loadConfig(plugin);
        natural.applyAll();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (engine != null) {
            engine.stop();
            try {
                plugin.services().find(CombatService.class).ifPresent(c -> c.unregisterResolver(engine));
            } catch (Exception ignored) {
                // combat already gone
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        engine.bosses.all().forEach(m -> {
            if (m.boss != null) m.boss.lastBarSig = "";
        });
    }

    private static boolean isMaterial(String key) {
        Material m = Material.matchMaterial(key);
        return m != null && !m.isLegacy();
    }
}
