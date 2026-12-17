package gg.resona.npc;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Glyphs;
import gg.resona.item.ItemService;
import gg.resona.npc.command.NpcCommands;
import gg.resona.npc.content.DialogueParser;
import gg.resona.npc.content.NpcParser;
import gg.resona.npc.content.NpcValidator;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.hook.QuestActionHook;
import gg.resona.npc.logic.CommandWhitelist;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.runtime.BuiltinActions;
import gg.resona.npc.runtime.DialogueRunner;
import gg.resona.npc.runtime.Hooks;
import gg.resona.npc.runtime.NpcListener;
import gg.resona.npc.runtime.NpcRuntime;
import gg.resona.npc.runtime.PackTextures;
import gg.resona.npc.runtime.QuestMarkers;
import gg.resona.ui.screen.ScreenService;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.event.HandlerList;

import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

/**
 * Town and field NPCs (mannequins with skins, nameplates, idle gestures, per-player quest markers) and their
 * branching dialogues. Publishes {@link NpcService} and {@link DialogueService}.
 */
public final class NpcModule implements RpgModule {

    private ResonaPlugin plugin;
    private volatile NpcConfig config;
    private ContentRegistry<NpcDef> npcReg;
    private ContentRegistry<DialogueDef> dialogueReg;
    private PackTextures textures;
    private Hooks hooks;
    private NpcRuntime runtime;
    private QuestMarkers markers;
    private DialogueRunner runner;
    private NpcListener listener;
    private boolean started;

    @Override
    public String id() {
        return "npc";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        this.plugin = plugin;
        config = NpcConfig.load(plugin.moduleConfig("npc"));
        textures = new PackTextures();
        loadTextures();

        npcReg = plugin.content().register("npcs", new NpcParser(NpcModule::isItemMaterial));
        dialogueReg = plugin.content().register("dialogues", new DialogueParser());

        hooks = new Hooks();
        runtime = new NpcRuntime(plugin, config, textures);
        markers = new QuestMarkers(plugin, runtime, () -> config);
        runner = new DialogueRunner(plugin, npcReg, dialogueReg, hooks, runtime, () -> config);
        listener = new NpcListener(plugin, runner, markers, () -> config);
        BuiltinActions.register(plugin, hooks);

        NpcService npcService = new NpcService(npcReg, runtime, markers, runner);
        DialogueService dialogueService = new DialogueService(dialogueReg, hooks, runner, runtime, this::revalidate);
        plugin.services().register(NpcService.class, npcService);
        plugin.services().register(DialogueService.class, dialogueService);

        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        plugin.getServer().getPluginManager().registerEvents(runtime, plugin);
        plugin.content().validator(this::onContentLoaded);
        new NpcCommands(plugin, npcService, dialogueService, runtime, this::loadTextures).register(plugin.commands());
    }

    private int loadTextures() {
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            return textures.load(pack, plugin.getLogger());
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "[npc] cannot read pack textures", e);
            return 0;
        }
    }

    private static boolean isItemMaterial(String name) {
        Material m = Material.matchMaterial(name);
        return m != null && m.isItem() && !m.isAir();
    }

    private static boolean isSound(String key) {
        if (key == null || !Key.parseable(key)) return false;
        Key k = Key.key(key);
        return !Key.MINECRAFT_NAMESPACE.equals(k.namespace()) || Registry.SOUNDS.get(k) != null;
    }

    private void onContentLoaded(ContentIssues issues) {
        NpcValidator.validate(npcReg.asMap(), dialogueReg.asMap(), lookup(), issues);
        runtime.reconcile(npcReg.all());
        markers.invalidateAll();
        if (!started) {
            started = true;
            runtime.start();
            markers.start();
        }
    }

    /** Validation after a hook registered late (quest ids): problems are logged, nothing is unloaded. */
    private void revalidate() {
        ContentIssues issues = new ContentIssues();
        NpcValidator.validate(npcReg.asMap(), dialogueReg.asMap(), lookup(), issues);
        for (ContentIssues.Issue i : issues.all()) {
            plugin.getLogger().log(i.severity() == ContentIssues.Severity.ERROR ? Level.SEVERE : Level.WARNING, "[npc] " + i);
        }
    }

    private NpcValidator.Lookup lookup() {
        ZoneService zones = plugin.services().find(ZoneService.class).orElse(null);
        WaystoneService waystones = plugin.services().find(WaystoneService.class).orElse(null);
        ItemService items = plugin.services().find(ItemService.class).orElse(null);
        ClassService classes = plugin.services().find(ClassService.class).orElse(null);
        ScreenService screens = plugin.services().find(ScreenService.class).orElse(null);
        CommandWhitelist commands = config.commands();
        return new NpcValidator.Lookup() {
            @Override
            public boolean zone(String id) {
                return zones == null || zones.zone(id).isPresent();
            }

            @Override
            public boolean waystone(String id) {
                return waystones == null || waystones.waystone(id).isPresent();
            }

            @Override
            public boolean poi(String id) {
                return zones == null || zones.poi(id).isPresent();
            }

            @Override
            public Set<String> anchors() {
                if (zones == null) return null;
                Map<String, ?> a = zones.anchors();
                return a == null || a.isEmpty() ? null : a.keySet();
            }

            @Override
            public boolean item(String id) {
                return items == null || items.def(id).isPresent();
            }

            @Override
            public boolean classId(String id) {
                return classes == null || classes.find(id).isPresent();
            }

            @Override
            public boolean spec(String id) {
                if (classes == null) return true;
                for (ClassDef c : classes.playable()) if (c.specs().containsKey(id)) return true;
                return false;
            }

            @Override
            public boolean sound(String key) {
                return isSound(key);
            }

            @Override
            public boolean glyph(String name) {
                return Glyphs.has(name);
            }

            @Override
            public boolean openTarget(String name) {
                return hooks.action(name) != null;
            }

            @Override
            public boolean reservedOpenTarget(String name) {
                return Hooks.RESERVED_OPEN.contains(name) || Hooks.BUILTIN_OPEN.contains(name);
            }

            @Override
            public String validateOpen(String name, Map<String, String> args) {
                ActionHook h = hooks.action(name);
                return h == null ? null : h.validate(args);
            }

            @Override
            public boolean conditionType(String type) {
                return hooks.condition(type) != null;
            }

            @Override
            public boolean reservedConditionType(String type) {
                return Hooks.RESERVED_CONDITIONS.contains(type);
            }

            @Override
            public String validateCondition(String type, Map<String, String> args) {
                ConditionProvider c = hooks.condition(type);
                return c == null ? null : c.validate(args);
            }

            @Override
            public String validateQuest(String id) {
                QuestActionHook q = hooks.quest();
                return q == null ? null : q.validate(id);
            }

            @Override
            public CommandWhitelist commands() {
                return commands;
            }

            @Override
            public FontMetrics fonts() {
                return screens == null ? FontMetrics.bundled() : screens.fonts();
            }
        };
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        config = NpcConfig.load(plugin.moduleConfig("npc"));
        runtime.config(config);
        loadTextures();
        runtime.refreshSkins();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (markers != null) markers.stop();
        if (runtime != null) {
            runtime.stop();
            HandlerList.unregisterAll(runtime);
        }
        if (listener != null) HandlerList.unregisterAll(listener);
    }
}
