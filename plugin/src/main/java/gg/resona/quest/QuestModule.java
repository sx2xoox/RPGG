package gg.resona.quest;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.mob.MobService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.DialogueNode;
import gg.resona.npc.model.NpcDef;
import gg.resona.profession.ProfessionService;
import gg.resona.quest.api.ReputationHook;
import gg.resona.quest.api.TitleHook;
import gg.resona.quest.command.QuestCommands;
import gg.resona.quest.content.BountyParser;
import gg.resona.quest.content.QuestParser;
import gg.resona.quest.content.QuestValidator;
import gg.resona.quest.menu.BountyBoardScreen;
import gg.resona.quest.menu.QuestScenes;
import gg.resona.quest.menu.QuestUi;
import gg.resona.quest.model.ObjectiveType;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.runtime.Deps;
import gg.resona.quest.runtime.QuestDialogue;
import gg.resona.quest.runtime.QuestEngine;
import gg.resona.quest.runtime.QuestListener;
import gg.resona.quest.runtime.QuestMarkers;
import gg.resona.quest.runtime.QuestPresenter;
import gg.resona.quest.runtime.QuestText;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumSet;
import java.util.Set;
import java.util.logging.Level;

/**
 * Quests, the journal and the bounty boards. Content: {@code content/quests}, {@code content/bounties}; config
 * {@code modules/quest.yml}; character data {@code quest.progress}. Publishes {@link QuestService}.
 * Docs: docs/modules/quest.md.
 */
public final class QuestModule implements RpgModule {

    /** Activities the bundled modules fire without declaring them (CRAFT and GATHER need the profession module). */
    private static final Set<ObjectiveType> EMITTED = EnumSet.of(ObjectiveType.KILL, ObjectiveType.COLLECT, ObjectiveType.TALK,
            ObjectiveType.REACH, ObjectiveType.INTERACT, ObjectiveType.LEVEL_UP, ObjectiveType.ENHANCE, ObjectiveType.SKILL_CAST);
    private static final Set<ObjectiveType> PROFESSION = EnumSet.of(ObjectiveType.CRAFT, ObjectiveType.GATHER);

    private ResonaPlugin plugin;
    private QuestConfig config = QuestConfig.defaults();
    private ContentRegistry<QuestDef> quests;
    private ContentRegistry<QuestDef> bounties;
    private QuestEngine engine;
    private QuestMarkers markers;
    private QuestPresenter presenter;
    private QuestListener listener;
    private QuestDialogue dialogue;
    private QuestService service;
    private FontMetrics fonts;

    @Override
    public String id() {
        return "quest";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        this.plugin = plugin;
        config = QuestConfig.read(plugin.moduleConfig(id()), plugin.getLogger());
        quests = plugin.content().register("quests", new QuestParser());
        bounties = plugin.content().register("bounties", new BountyParser(() -> config));
        Deps deps = new Deps(plugin);
        engine = new QuestEngine(plugin, deps, quests, bounties, config);
        QuestText text = new QuestText(engine);
        markers = new QuestMarkers(engine);
        presenter = new QuestPresenter(plugin, engine, text, markers);
        engine.listener(presenter);
        QuestScenes scenes = new QuestScenes(engine, text);
        BountyBoardScreen.Factory boards = new BountyBoardScreen.Factory(engine, text, scenes);
        dialogue = new QuestDialogue(engine, text, scenes, () -> boards);
        service = new QuestService(engine, text, scenes, boards);

        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            QuestUi.loadModels(pack, plugin.getLogger());
        } catch (IOException e) {
            plugin.getLogger().warning("[quest] cannot read the bundled resource pack index: " + e);
        }
        try {
            fonts = FontMetrics.bundled();
        } catch (RuntimeException e) {
            plugin.getLogger().warning("[quest] screen font metrics unavailable, label widths not checked: " + e);
        }

        plugin.content().validator(this::onContentLoaded);
        listener = new QuestListener(plugin, engine, presenter);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);

        NpcService npcs = deps.npcs();
        if (npcs != null) npcs.setQuestMarkerProvider(markers);
        DialogueService ds = deps.dialogues();
        if (ds != null) dialogue.register(ds);

        ActionRegistry.of(plugin.services()).register("journal", (ActionRegistry.BackHandler) (player, arg, back) -> {
            service.openJournal(player, back == null ? null : p -> back.run());
            return true;
        }, arg -> arg.isEmpty(), "퀘스트 일지 열기");

        new QuestCommands(engine, text, service, boards, this::validateNow).register(plugin.commands());
        plugin.services().register(QuestService.class, service);
        presenter.start();
        listener.start();
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        config = QuestConfig.read(plugin.moduleConfig(id()), plugin.getLogger());
        engine.config(config);
        listener.start();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (presenter != null) presenter.stop();
        if (listener != null) {
            listener.stop();
            HandlerList.unregisterAll(listener);
        }
        DialogueService ds = plugin.services().find(DialogueService.class).orElse(null);
        if (ds != null && dialogue != null) dialogue.unregister(ds);
        NpcService npcs = plugin.services().find(NpcService.class).orElse(null);
        if (npcs != null) npcs.setQuestMarkerProvider(null);
        ActionRegistry.of(plugin.services()).unregister("journal");
    }

    // ------------------------------------------------------------------ content

    private void onContentLoaded(ContentIssues issues) {
        QuestValidator.validate(engine.all(), lookup(), issues);
        markers.invalidateAll();
        NpcService npcs = plugin.services().find(NpcService.class).orElse(null);
        if (npcs != null) npcs.refreshMarkers();
        for (var s : plugin.sessions().all()) {
            if (s.hasCharacter()) plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (s.isOnline() && s.hasCharacter()) {
                    engine.refreshBoards(s);
                    presenter.redraw(s);
                }
            });
        }
    }

    /** Runs the cross-reference checks against what is loaded now ({@code /rpgquest validate}). */
    private ContentIssues validateNow() {
        ContentIssues issues = new ContentIssues();
        QuestValidator.validate(engine.all(), lookup(), issues);
        for (ContentIssues.Issue i : issues.all()) {
            plugin.getLogger().log(i.severity() == ContentIssues.Severity.ERROR ? Level.SEVERE : Level.WARNING, "[quest] " + i);
        }
        return issues;
    }

    private QuestValidator.Lookup lookup() {
        NpcService npcs = plugin.services().find(NpcService.class).orElse(null);
        DialogueService dialogues = plugin.services().find(DialogueService.class).orElse(null);
        MobService mobs = plugin.services().find(MobService.class).orElse(null);
        ItemService items = plugin.services().find(ItemService.class).orElse(null);
        ZoneService zones = plugin.services().find(ZoneService.class).orElse(null);
        WaystoneService waystones = plugin.services().find(WaystoneService.class).orElse(null);
        SkillService skills = plugin.services().find(SkillService.class).orElse(null);
        ClassService classes = plugin.services().find(ClassService.class).orElse(null);
        ProfessionService professions = plugin.services().find(ProfessionService.class).orElse(null);
        QuestConfig cfg = config;
        return new QuestValidator.Lookup() {
            @Override
            public boolean npc(String id) {
                return npcs == null || npcs.npc(id).isPresent();
            }

            @Override
            public boolean npcTakesQuests(String id) {
                if (npcs == null || dialogues == null) return true;
                NpcDef n = npcs.npc(id).orElse(null);
                if (n == null || n.dialogue() == null) return false;
                DialogueDef d = dialogues.dialogue(n.dialogue()).orElse(null);
                if (d == null) return false;
                for (DialogueNode node : d.nodes().values()) if (node.extensions()) return true;
                return false;
            }

            @Override
            public boolean dialogue(String id, @Nullable String node) {
                if (dialogues == null) return true;
                DialogueDef d = dialogues.dialogue(id).orElse(null);
                return d != null && (node == null || d.nodes().containsKey(node));
            }

            @Override
            public boolean mob(String id) {
                return mobs == null || mobs.def(id).isPresent();
            }

            @Override
            public boolean item(String id) {
                return items == null || items.def(id).isPresent();
            }

            @Override
            public boolean gear(String id) {
                if (items == null) return true;
                return items.def(id).map(ItemDef::isGear).orElse(false);
            }

            @Override
            public boolean zone(String id) {
                return zones == null || zones.zone(id).isPresent();
            }

            @Override
            public @Nullable String canonicalZone(String id) {
                return zones == null ? id : zones.canonical(id);
            }

            @Override
            public int @Nullable [] zoneLevels(String id) {
                if (zones == null) return null;
                ZoneDef z = zones.zone(id).orElse(null);
                return z == null || !z.hasLevel() ? null : new int[]{z.levelMin(), z.levelMax()};
            }

            @Override
            public boolean poi(String id) {
                return zones == null || zones.poi(id).isPresent();
            }

            @Override
            public boolean waystone(String id) {
                return waystones == null || waystones.waystone(id).isPresent();
            }

            @Override
            public boolean skill(String id) {
                return skills == null || skills.skill(id).isPresent();
            }

            @Override
            public boolean recipe(String id) {
                // the raw registry: content validators run in module order, before profession builds its view
                var reg = plugin.content().registry("recipes");
                if (reg.isPresent()) return reg.get().find(id).isPresent();
                return professions == null || professions.recipe(id).isPresent();
            }

            @Override
            public boolean classId(String id) {
                return classes == null || classes.find(id).isPresent();
            }

            @Override
            public boolean faction(String id) {
                ReputationHook h = engine.reputation();
                return h != null ? h.knows(id) : cfg.factions().contains(id);
            }

            @Override
            public boolean title(String id) {
                TitleHook h = engine.titles();
                return h == null || h.knows(id);
            }

            @Override
            public boolean emitted(ObjectiveType type) {
                if (EMITTED.contains(type) || service.emits(type)) return true;
                return PROFESSION.contains(type) && professions != null;
            }

            @Override
            public int labelWidth(String miniMessage) {
                if (fonts == null) return 0;
                return fonts.body().width(Text.plain(Text.mm(miniMessage)));
            }
        };
    }
}
