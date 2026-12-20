package gg.resona.tutorial;

import gg.resona.ResonaPlugin;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Messages;
import gg.resona.hud.HudService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.hook.DialogueExtension;
import gg.resona.profile.PlayerSession;
import gg.resona.tutorial.command.TutorialCommands;
import gg.resona.tutorial.content.TipParser;
import gg.resona.tutorial.content.TutorialValidator;
import gg.resona.tutorial.content.StopParser;
import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.menu.TutorialScreens;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.model.TourStop;
import gg.resona.tutorial.runtime.TutorialArt;
import gg.resona.tutorial.runtime.TutorialListener;
import gg.resona.tutorial.runtime.TutorialRuntime;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.scheduler.BukkitTask;

import java.io.InputStream;
import java.util.List;
import java.util.function.Consumer;

/**
 * New player onboarding (GDD §7): a resumable, skippable step machine started for every new character, plus
 * contextual tips shown once per character. Publishes {@link TutorialService}.
 * Content: {@code content/tutorial_stops} (harbour tour) and {@code content/tutorial_tips} (contextual tips).
 */
public final class TutorialModule implements RpgModule {

    private ResonaPlugin plugin;
    private ContentRegistry<TourStop> stops;
    private ContentRegistry<TipDef> tips;
    private TutorialRuntime rt;
    private TutorialScreens screens;
    private TutorialListener listener;
    private BukkitTask ticker;
    private Consumer<Player> barsListener;
    private DialogueExtension extension;

    @Override
    public String id() {
        return "tutorial";
    }

    @Override
    public void enable(ResonaPlugin plugin) throws Exception {
        this.plugin = plugin;
        TutorialConfig config = TutorialConfig.load(plugin.moduleConfig("tutorial"), plugin.getLogger());
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            TutorialArt.load(pack, plugin.getLogger());
        }
        stops = plugin.content().register("tutorial_stops", new StopParser());
        tips = plugin.content().register("tutorial_tips", new TipParser());

        rt = new TutorialRuntime(plugin, config, stops, tips);
        screens = new TutorialScreens(rt);
        rt.screens(screens);

        listener = new TutorialListener(rt);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);

        plugin.services().find(HudService.class).ifPresent(h -> {
            barsListener = rt::reshowBar;
            h.onBarsShown(barsListener);
        });
        plugin.services().find(DialogueService.class).ifPresent(d -> {
            extension = this::guideChoices;
            d.addExtension(extension);
        });
        ActionRegistry.of(plugin.services()).register("tutorial",
                (gg.resona.core.action.ActionRegistry.BackHandler) (p, arg, back) -> {
                    if (rt.session(p) == null) return false;
                    screens.menu(p, back);
                    return true;
                }, String::isEmpty, "튜토리얼 메뉴 열기");

        new TutorialCommands(plugin, rt, screens).register(plugin.commands());
        plugin.content().validator(this::validate);
        plugin.services().register(TutorialService.class, new TutorialService(rt, screens));

        ticker = plugin.getServer().getScheduler().runTaskTimer(plugin, rt::tick, TutorialRuntime.PERIOD, TutorialRuntime.PERIOD);

        // Characters already loaded (module enabled late): pick their state up without the first-time path.
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerSession s = rt.session(p);
            if (s != null) rt.onLoad(s, false);
        }
    }

    /** "What now?" on the guide's greeting while the tutorial runs, "show me around" before it starts. */
    private List<DialogueExtension.Choice> guideChoices(PlayerSession s, gg.resona.npc.hook.NpcContext ctx) {
        if (!ctx.npcId().equals(rt.config().guideNpc()) || s.player() == null) return List.of();
        Status status = rt.peek(s).status();
        return switch (status) {
            case ACTIVE -> List.of(new DialogueExtension.Choice(Messages.get("tutorial.guide.next"),
                    List.of(Messages.get("tutorial.guide.next_tip")),
                    TutorialArt.icon(Material.COMPASS, Messages.get("tutorial.guide.next"), List.of(), "gui/tutorial/guide", "gui/quest/tutorial"),
                    screens::guideTalk));
            case NONE -> List.of(new DialogueExtension.Choice(Messages.get("tutorial.guide.start"),
                    List.of(Messages.get("tutorial.guide.start_tip")),
                    TutorialArt.icon(Material.WRITABLE_BOOK, Messages.get("tutorial.guide.start"), List.of(), "gui/tutorial/start", "gui/quest/available"),
                    screens::offer));
            default -> List.of();
        };
    }

    private void validate(ContentIssues issues) {
        TutorialValidator.validate(plugin, rt.config(), stops.asMap(), tips.asMap(), issues);
        rt.rebuildPlan();
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        rt.config(TutorialConfig.load(plugin.moduleConfig("tutorial"), plugin.getLogger()));
        rt.rebuildPlan();
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (ticker != null) ticker.cancel();
        ticker = null;
        if (rt != null) rt.shutdown();
        if (listener != null) HandlerList.unregisterAll(listener);
        listener = null;
        if (barsListener != null) plugin.services().find(HudService.class).ifPresent(h -> h.removeBarsListener(barsListener));
        barsListener = null;
        if (extension != null) plugin.services().find(DialogueService.class).ifPresent(d -> d.removeExtension(extension));
        extension = null;
        ActionRegistry.of(plugin.services()).unregister("tutorial");
    }
}
