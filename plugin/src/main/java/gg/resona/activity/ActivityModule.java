package gg.resona.activity;

import gg.resona.ResonaPlugin;
import gg.resona.activity.arena.ArenaService;
import gg.resona.activity.arena.ArenaWorld;
import gg.resona.activity.board.Leaderboards;
import gg.resona.activity.command.ActivityCommands;
import gg.resona.activity.commission.CommissionBoard;
import gg.resona.activity.commission.Commissions;
import gg.resona.activity.content.ActivityValidator;
import gg.resona.activity.content.CommissionParser;
import gg.resona.activity.content.FishParser;
import gg.resona.activity.content.MilestoneParser;
import gg.resona.activity.content.RaceParser;
import gg.resona.activity.content.TournamentParser;
import gg.resona.activity.explore.ExploreService;
import gg.resona.activity.fishing.FishingRecords;
import gg.resona.activity.fishing.TournamentDirector;
import gg.resona.activity.fx.Fx;
import gg.resona.activity.menu.ActivityMenu;
import gg.resona.activity.model.CommissionDef;
import gg.resona.activity.model.FishSpecies;
import gg.resona.activity.model.MilestoneDef;
import gg.resona.activity.model.RaceDef;
import gg.resona.activity.model.TournamentDef;
import gg.resona.activity.race.RaceService;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.hud.HudService;
import gg.resona.item.ItemService;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.DialogueService;
import gg.resona.npc.hook.NpcContext;
import gg.resona.profession.model.FishEntry;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.RecipeDef;
import gg.resona.core.action.ActionRegistry;
import gg.resona.zone.ZoneService;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Non-combat and opt-in activities (docs/modules/diversity_activities.md): fishing sizes and tournaments, the
 * commission board, exploration milestones, checkpoint races and the arena. Every one of them pays character
 * experience so any of them can carry a character to the level cap (GDD §0.3).
 */
public final class ActivityModule implements RpgModule {

    private static final List<String> ACTIONS = List.of("activities", "commissions", "arena", "races");

    private Act act;
    private ActivityService svc;
    private ActivityListener listener;
    private ArenaWorld arenaWorld;
    private BukkitTask second;
    private BukkitTask fast;
    private BukkitTask slow;
    private Consumer<Player> barsListener;
    private DialogueService dialogue;
    private boolean actionsRegistered;

    @Override
    public String id() {
        return "activity";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        ActivityConfig config = ActivityConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        ContentManager cm = plugin.content();
        ContentRegistry<FishSpecies> fish = cm.register("fish_records", new FishParser());
        ContentRegistry<TournamentDef> tournaments = cm.register("tournaments", new TournamentParser());
        ContentRegistry<CommissionDef> commissions = cm.register("commissions", new CommissionParser());
        ContentRegistry<MilestoneDef> milestones = cm.register("explore_milestones", new MilestoneParser());
        ContentRegistry<RaceDef> races = cm.register("races", new RaceParser());
        // steps are versioned in order: the two leaderboard steps, then the pending tournament results
        List<String> schema = new ArrayList<>(Leaderboards.STEPS);
        schema.add(gg.resona.activity.fishing.PendingResults.STEP);
        plugin.database().migrate(id(), schema);

        act = new Act(plugin, config, fish, tournaments, commissions, milestones, races);
        TournamentDirector director = new TournamentDirector(act);
        FishingRecords records = new FishingRecords(act, director);
        Commissions comm = new Commissions(act);
        ExploreService explore = new ExploreService(act);
        RaceService racesSvc = new RaceService(act);
        String prefix = plugin.getConfig().getString("world.instance-prefix", "resona_instance");
        arenaWorld = new ArenaWorld(prefix + "_arena", plugin.getLogger());
        if (config.arenaEnabled()) arenaWorld.create();
        ArenaService arena = new ArenaService(act, arenaWorld);
        arena.hook();
        CommissionBoard board = new CommissionBoard(act);
        svc = new ActivityService(act, director, records, comm, explore, racesSvc, arena, board);
        plugin.stats().register(explore);

        cm.validator(issues -> ActivityValidator.validate(fish.asMap(), tournaments.asMap(), commissions.asMap(),
                milestones.asMap(), races.asMap(), refs(plugin, cm), issues));

        listener = new ActivityListener(svc);
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        sweep();
        second = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            director.tick();
            racesSvc.tickSecond();
            arena.tick();
            board.tick();
        }, 40L, 20L);
        fast = Bukkit.getScheduler().runTaskTimer(plugin, racesSvc::tickFast, 41L, 2L);
        slow = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) explore.check(p);
        }, 600L, 600L);

        HudService hud = plugin.services().find(HudService.class).orElse(null);
        if (hud != null) {
            barsListener = p -> {
                director.reshow(p);
                arena.reshow(p);
            };
            hud.onBarsShown(barsListener);
        }

        ActivityCommands cmd = new ActivityCommands(svc);
        plugin.commands().register(cmd.admin(), "RESONA 활동 관리 (낚시 대회·의뢰·경주·투기장·탐험)", "rpgactivity");
        plugin.commands().register(cmd.player("활동"), "활동 수첩 열기 (의뢰·낚시·경주·투기장·탐험)", "activities");
        registerActions(plugin);
        registerDialogue(plugin);
        plugin.services().register(ActivityService.class, svc);
    }

    private void registerActions(ResonaPlugin plugin) {
        ActionRegistry ar = ActionRegistry.of(plugin.services());
        Map<String, ActivityMenu.Tab> tabs = Map.of("activities", ActivityMenu.Tab.COMMISSIONS, "commissions", ActivityMenu.Tab.COMMISSIONS,
                "arena", ActivityMenu.Tab.ARENA, "races", ActivityMenu.Tab.RACES);
        Map<String, String> desc = Map.of("activities", "활동 수첩 열기 (activities[:tab])", "commissions", "의뢰 게시판 열기 (commissions)",
                "arena", "투기장 창 열기 (arena)", "races", "경주 창 열기 (races)");
        for (String a : ACTIONS) {
            if (ar.hasPrefix(a)) continue;
            // back-aware: the hub tile (action:activities) and NPC dialogue get the slot-45 back button
            ar.register(a, (ActionRegistry.BackHandler) (p, arg, back) -> {
                if (act.session(p) == null) return false;
                svc.open(p, arg == null || arg.isEmpty() ? tabs.get(a) : ActivityMenu.Tab.parse(arg), back);
                return true;
            }, arg -> true, desc.get(a));
        }
        actionsRegistered = true;
    }

    private void registerDialogue(ResonaPlugin plugin) {
        dialogue = plugin.services().find(DialogueService.class).orElse(null);
        if (dialogue == null) return;
        dialogue.registerAction("commission_board", new ActionHook() {
            @Override
            public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                if (act.session(player) == null) return false;
                svc.open(player, ActivityMenu.Tab.COMMISSIONS, back);
                return true;
            }
        });
        dialogue.registerAction("arena_desk", new ActionHook() {
            @Override
            public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                if (act.session(player) == null) return false;
                svc.open(player, ActivityMenu.Tab.ARENA, back);
                return true;
            }
        });
    }

    private static ActivityValidator.Refs refs(ResonaPlugin plugin, ContentManager cm) {
        var services = plugin.services();
        ZoneService zones = services.find(ZoneService.class).orElse(null);
        ItemService items = services.find(ItemService.class).orElse(null);
        return new ActivityValidator.Refs() {
            @Override
            public boolean zone(String id) {
                return zones == null || zones.zone(id).isPresent();
            }

            @Override
            public boolean item(String id) {
                return items == null || items.def(id).isPresent();
            }

            @Override
            public boolean title(String id) {
                return cm.registry("titles").map(r -> r.find(id).isPresent()).orElse(true);
            }

            @Override
            public boolean faction(String id) {
                return cm.registry("factions").map(r -> r.find(id).isPresent()).orElse(true);
            }

            @Override
            public boolean poi(String id) {
                return zones == null || zones.poi(id).isPresent();
            }

            @Override
            public boolean profession(String id) {
                return Profession.parse(id) != null;
            }

            @Override
            public String recipeProfession(String id) {
                return cm.registry("recipes").flatMap(r -> r.find(id))
                        .map(o -> o instanceof RecipeDef rd ? rd.profession().id() : null).orElse(null);
            }

            @Override
            public String nodeProfession(String id) {
                return cm.registry("gathering_nodes").flatMap(r -> r.find(id)).map(o -> switch (o) {
                    case NodeDef n -> n.profession().id();
                    case FishTableDef f -> Profession.FISHING.id();
                    default -> null;
                }).orElse(null);
            }

            @Override
            public Set<String> catchableFish() {
                Set<String> out = new HashSet<>();
                cm.registry("gathering_nodes").ifPresent(r -> {
                    for (Object o : r.all()) if (o instanceof FishTableDef f) for (FishEntry e : f.fish()) out.add(e.item());
                });
                return out;
            }
        };
    }

    /** Removes activity entities left in loaded chunks (crash, /reload). */
    private void sweep() {
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) if (Fx.isOurs(e)) e.remove();
        }
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        if (act == null) return;
        act.config = ActivityConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        svc.board.clear();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (second != null) second.cancel();
        if (fast != null) fast.cancel();
        if (slow != null) slow.cancel();
        if (listener != null) HandlerList.unregisterAll(listener);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof ActivityMenu) p.closeInventory();
        }
        if (svc != null) {
            svc.tournaments.stopAll();
            svc.races.stopAll();
            svc.arena.stopAll();
            svc.arena.unhook();
            svc.board.clear();
        }
        if (arenaWorld != null) arenaWorld.destroy();
        plugin.services().find(HudService.class).ifPresent(h -> {
            if (barsListener != null) h.removeBarsListener(barsListener);
        });
        if (dialogue != null) {
            dialogue.unregisterAction("commission_board");
            dialogue.unregisterAction("arena_desk");
        }
        if (actionsRegistered) {
            ActionRegistry ar = ActionRegistry.of(plugin.services());
            for (String a : ACTIONS) ar.unregister(a);
        }
    }
}
