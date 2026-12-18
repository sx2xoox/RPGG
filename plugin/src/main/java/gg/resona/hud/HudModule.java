package gg.resona.hud;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;
import gg.resona.hud.art.HudArt;
import gg.resona.hud.layout.GlyphSource;
import gg.resona.hud.render.TextFont;
import gg.resona.hud.runtime.HudListener;
import gg.resona.hud.runtime.HudRuntime;
import gg.resona.hud.runtime.LootToasts;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.scheduler.BukkitTask;

import java.util.logging.Logger;

/**
 * HUD module: the RPG HUD drawn with resource-pack glyphs (docs/modules/hud.md). Bottom line (action bar): HP and
 * mana bars beside the hotbar, skill bar, status effects. Top lines (transparent boss bars): compass ribbon with
 * markers and time of day, zone plate or boss health, notifications. Sidebar: quest tracker. The vanilla XP bar
 * shows the RPG level. Without the pack the same information is shown as text. Publishes {@link HudService}.
 */
public final class HudModule implements RpgModule {

    private HudRuntime runtime;
    private HudService service;
    private HudListener listener;
    private LootToasts loot;
    /** Throwaway HUD dialogue prototype (docs/modules/hud_dialogue.md §2); removed by the RUNTIME track. */
    private gg.resona.hud.dialogue.DialogueProbe dialogueProbe;
    private BukkitTask task;
    private BukkitTask bindTask;

    @Override
    public String id() {
        return "hud";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        Logger log = plugin.getLogger();
        HudConfig cfg = HudConfig.load(plugin.moduleConfig("hud"), msg -> log.warning("modules/hud.yml: " + msg));
        HudArt art = new HudArt(GlyphSource.bundled(), cfg);
        TextFont font = TextFont.resolve(cfg.textFace, cfg.textTop, log);
        runtime = new HudRuntime(plugin, cfg, art, font);
        service = new HudService(plugin, runtime);
        plugin.services().register(HudService.class, service);
        listener = new HudListener(plugin, runtime);
        loot = new LootToasts(runtime);
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        Bukkit.getPluginManager().registerEvents(loot, plugin);
        new HudCommands(service, runtime).register(plugin.commands());
        dialogueProbe = new gg.resona.hud.dialogue.DialogueProbe(plugin);
        dialogueProbe.register(plugin.commands());
        for (Player p : Bukkit.getOnlinePlayers()) runtime.join(p);
        startTask(plugin, cfg);
        // the HUD enables before the modules it reads: bind once every module is up
        bindTask = Bukkit.getScheduler().runTask(plugin, () -> {
            bindTask = null;
            runtime.bind();
            log.info("HUD: integrations " + runtime.boundModules());
        });
        report(log, art, font, runtime);
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        if (runtime == null) return;
        Logger log = plugin.getLogger();
        HudConfig cfg = HudConfig.load(plugin.moduleConfig("hud"), msg -> log.warning("modules/hud.yml: " + msg));
        HudArt art = new HudArt(GlyphSource.bundled(), cfg);
        TextFont font = TextFont.resolve(cfg.textFace, cfg.textTop, log);
        int oldTicks = runtime.config().frameTicks;
        runtime.configure(cfg, art, font);
        if (oldTicks != cfg.frameTicks) startTask(plugin, cfg);
        report(log, art, font, runtime);
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (bindTask != null) bindTask.cancel();
        if (task != null) task.cancel();
        task = null;
        if (listener != null) HandlerList.unregisterAll(listener);
        if (dialogueProbe != null) dialogueProbe.shutdown();
        dialogueProbe = null;
        if (loot != null) HandlerList.unregisterAll(loot);
        if (runtime != null) {
            runtime.unbind();
            runtime.shutdown();
        }
        runtime = null;
        service = null;
    }

    private void startTask(ResonaPlugin plugin, HudConfig cfg) {
        if (task != null) task.cancel();
        HudRuntime rt = runtime;
        task = Bukkit.getScheduler().runTaskTimer(plugin, rt::frame, cfg.frameTicks, cfg.frameTicks);
    }

    private static void report(Logger log, HudArt art, TextFont font, HudRuntime rt) {
        int rows = rt.bottomToastRows();
        String parts = "bars=" + art.barsReady + " skills=" + art.skillsReady + " status=" + art.statusReady
                + " compass=" + art.compassReady + " plate=" + art.plateReady + " toast=" + art.toastReady
                + " boss=" + art.bossReady + " text-font=" + (font != null)
                + " notifications=" + (rows > 0 ? "action-bar x" + rows : "top");
        int optional = art.missing().size() - art.missingRequired().size();
        log.info("HUD art: " + parts + (optional == 0 ? "" : " (" + optional + " optional glyph(s) not in the pack, /rpghud glyphs)"));
        if (!art.missingRequired().isEmpty()) {
            log.warning("HUD art incomplete, affected parts use the text HUD: " + art.missingRequired());
        }
    }
}
