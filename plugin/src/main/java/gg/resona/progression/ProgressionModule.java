package gg.resona.progression;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.dungeon.RiftService;
import gg.resona.economy.ShopService;
import gg.resona.item.model.ItemCategory;
import gg.resona.mob.model.MobDef;
import gg.resona.profession.model.Profession;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.achievement.AchievementParser;
import gg.resona.progression.achievement.AchievementService;
import gg.resona.progression.codex.CodexEntry;
import gg.resona.progression.codex.CodexParser;
import gg.resona.progression.codex.CodexService;
import gg.resona.progression.codex.LoreDef;
import gg.resona.progression.codex.MonsterNote;
import gg.resona.progression.command.ProgressionCommand;
import gg.resona.progression.engine.Hooks;
import gg.resona.progression.engine.ProgressionListener;
import gg.resona.progression.engine.StateReader;
import gg.resona.progression.paragon.BoardDef;
import gg.resona.progression.paragon.BoardParser;
import gg.resona.progression.paragon.KeystoneListener;
import gg.resona.progression.paragon.ParagonService;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.reputation.FactionParser;
import gg.resona.progression.reputation.ReputationService;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.season.SeasonParser;
import gg.resona.progression.season.SeasonService;
import gg.resona.progression.title.TitleDef;
import gg.resona.progression.title.TitleParser;
import gg.resona.progression.title.TitleService;
import gg.resona.progression.ui.MenuRefresher;
import gg.resona.progression.ui.Ui;
import gg.resona.quest.QuestService;
import gg.resona.zone.model.PoiDef;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Progression (성장): paragon constellations, the account-wide codex, achievements, titles, faction reputation and the
 * season journey. See {@code docs/modules/progression.md}.
 */
public final class ProgressionModule implements RpgModule {

    private volatile ProgressionConfig config;
    private final AtomicReference<ProgressionContent> content = new AtomicReference<>(ProgressionContent.EMPTY);
    private int generation;
    private Progression pg;
    private Hooks hooks;
    private ProgressionListener listener;
    private KeystoneListener keystones;

    @Override
    public String id() {
        return "progression";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        config = ProgressionConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            Ui.loadModels(pack, plugin.getLogger());
        } catch (IOException e) {
            plugin.getLogger().warning("Progression: cannot read the bundled resource pack index: " + e);
        }

        ContentManager cm = plugin.content();
        ContentRegistry<BoardDef> boards = cm.register("constellations", new BoardParser());
        ContentRegistry<CodexEntry> codex = cm.register("codex", new CodexParser());
        ContentRegistry<AchievementDef> achievements = cm.register("achievements", new AchievementParser());
        ContentRegistry<TitleDef> titles = cm.register("titles", new TitleParser());
        ContentRegistry<FactionDef> factions = cm.register("factions", new FactionParser());
        ContentRegistry<SeasonDef> seasons = cm.register("seasons",
                new SeasonParser(() -> new SeasonParser.Clock(config.zone(), config.resetHour())));

        Ctx ctx = new Ctx(plugin, () -> config, content::get);
        ParagonService paragon = new ParagonService(ctx);
        CodexService codexService = new CodexService(ctx);
        TitleService titleService = new TitleService(ctx);
        ReputationService reputation = new ReputationService(ctx, titleService);
        SeasonService seasonService = new SeasonService(ctx, titleService);
        AtomicReference<Progression> ref = new AtomicReference<>();
        AchievementService achievementService = new AchievementService(ctx, titleService, s -> StateReader.of(ref.get(), s));
        pg = new Progression(ctx, paragon, codexService, achievementService, titleService, reputation, seasonService,
                new MenuRefresher(plugin));
        ref.set(pg);

        // every change refreshes open menus; changes other state achievements read ask for a state pass
        paragon.onChange(s -> {
            pg.refresh(s);
            achievementService.requestStates(s);
        });
        codexService.onChange(s -> {
            pg.refresh(s);
            achievementService.requestStates(s);
        });
        titleService.onChange(s -> {
            pg.refresh(s);
            achievementService.requestStates(s);
        });
        reputation.onChange(s -> {
            pg.refresh(s);
            achievementService.requestStates(s);
        });
        seasonService.onChange(s -> {
            pg.refresh(s);
            achievementService.requestStates(s);
        });
        achievementService.onChange(pg::refresh);

        cm.validator(issues -> {
            Map<String, LoreDef> lore = new HashMap<>();
            List<MonsterNote> notes = new ArrayList<>();
            for (CodexEntry e : codex.all()) {
                if (e.lore() != null) lore.put(e.lore().id(), e.lore());
                if (e.note() != null) notes.add(e.note());
            }
            Set<String> categories = new HashSet<>();
            if (ctx.mobs != null) {
                for (MobDef m : ctx.mobs.defs()) if (m.codex() != null && !m.codex().isEmpty()) categories.add(m.codex().toLowerCase(Locale.ROOT));
            }
            ProgressionValidator.categories(categories);
            ProgressionValidator.validate(boards.asMap(), lore, notes, achievements.asMap(), titles.asMap(), factions.asMap(),
                    seasons.asMap(), lookup(plugin, ctx), issues);
            Map<String, MonsterNote> byMob = new HashMap<>();
            for (MonsterNote n : notes) byMob.putIfAbsent(n.mob(), n);
            content.set(ProgressionContent.build(boards.asMap(), lore, byMob, achievements.asMap(), titles.asMap(),
                    factions.asMap(), seasons.asMap(), ++generation));
            contentReloaded();
        });

        plugin.services().register(ParagonService.class, paragon);
        plugin.services().register(CodexService.class, codexService);
        plugin.services().register(AchievementService.class, achievementService);
        plugin.services().register(TitleService.class, titleService);
        plugin.services().register(ReputationService.class, reputation);
        plugin.services().register(SeasonService.class, seasonService);
        plugin.stats().register(paragon);
        plugin.stats().register(codexService);

        titleService.cleanStale();
        hooks = new Hooks(pg, new Hooks.Registries(factions, titles, achievements, codex, seasons));
        hooks.register();

        listener = new ProgressionListener(pg);
        keystones = new KeystoneListener(ctx, paragon);
        var pm = Bukkit.getPluginManager();
        pm.registerEvents(listener, plugin);
        pm.registerEvents(keystones, plugin);
        listener.start();

        ProgressionCommand cmd = new ProgressionCommand(pg, hooks);
        plugin.commands().register(cmd.admin(), "RESONA 성장 관리 (성좌·도감·업적·칭호·평판·시즌)", "rprog");
        if (config.playerCommands()) {
            plugin.commands().register(cmd.player("성좌", "constellation"), "공명 성좌 창 열기", "constellation");
            plugin.commands().register(cmd.player("도감", "codex"), "도감 창 열기", "codex");
            plugin.commands().register(cmd.player("업적", "achievements"), "업적 창 열기", "achievements");
            plugin.commands().register(cmd.player("칭호", "titles"), "칭호 창 열기", "titles");
            plugin.commands().register(cmd.player("평판", "reputation"), "평판 창 열기", "reputation");
            plugin.commands().register(cmd.player("시즌", "season"), "시즌 기록 창 열기", "season");
        }
    }

    /** After a content swap: fix stored data that no longer fits, re-apply titles, recompute stats. */
    private void contentReloaded() {
        if (pg == null) return;
        pg.titles().contentReloaded();
        for (PlayerSession s : pg.ctx().plugin.sessions().all()) {
            if (pg.ctx().session(s.player()) == null) continue;
            pg.paragon().sanitize(s);
            pg.seasons().sync(s);
            pg.ctx().plugin.stats().markDirty(s);
            pg.achievements().requestStates(s);
        }
    }

    private static ProgressionValidator.Lookup lookup(ResonaPlugin plugin, Ctx ctx) {
        var services = plugin.services();
        QuestService quests = services.find(QuestService.class).orElse(null);
        ShopService shops = services.find(ShopService.class).orElse(null);
        RiftService rifts = services.find(RiftService.class).orElse(null);
        return new ProgressionValidator.Lookup() {
            @Override
            public Boolean mob(String id) {
                return ctx.mobs == null ? null : ctx.mobs.def(id).isPresent();
            }

            @Override
            public String mobCategory(String id) {
                if (ctx.mobs == null) return null;
                MobDef m = ctx.mobs.def(id).orElse(null);
                return m == null || m.codex() == null ? null : m.codex().toLowerCase(Locale.ROOT);
            }

            @Override
            public Boolean item(String id) {
                return ctx.items == null ? null : ctx.items.def(id).isPresent();
            }

            @Override
            public Boolean zone(String id) {
                return ctx.zones == null ? null : ctx.zones.zone(id).isPresent();
            }

            @Override
            public Boolean poi(String id) {
                return ctx.zones == null ? null : ctx.zones.poi(id).isPresent();
            }

            @Override
            public Map<String, String> poiCodex() {
                Map<String, String> m = new HashMap<>();
                if (ctx.zones != null) {
                    for (PoiDef p : ctx.zones.pois()) if (p.codex() != null && !p.codex().isEmpty()) m.put(p.id(), p.codex());
                }
                return m;
            }

            @Override
            public Boolean quest(String id) {
                return quests == null ? null : quests.quest(id).isPresent();
            }

            @Override
            public Boolean npc(String id) {
                return ctx.npcs == null ? null : ctx.npcs.npc(id).isPresent();
            }

            @Override
            public Boolean shop(String id) {
                return shops == null ? null : shops.shop(id).isPresent();
            }

            @Override
            public Boolean riftTheme(String id) {
                return rifts == null ? null : rifts.themes().contains(id);
            }

            @Override
            public Boolean profession(String id) {
                return Profession.parse(id) != null;
            }

            @Override
            public Boolean itemCategory(String id) {
                try {
                    ItemCategory.valueOf(id.toUpperCase(Locale.ROOT));
                    return true;
                } catch (IllegalArgumentException e) {
                    return false;
                }
            }
        };
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        config = ProgressionConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        if (listener != null) listener.start();
        if (pg != null) {
            for (PlayerSession s : plugin.sessions().all()) if (pg.ctx().session(s.player()) != null) pg.titles().apply(s);
        }
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (listener != null) {
            listener.stop();
            HandlerList.unregisterAll(listener);
        }
        if (keystones != null) HandlerList.unregisterAll(keystones);
        if (hooks != null) hooks.unregister();
        if (pg != null) pg.titles().shutdown();
    }
}
