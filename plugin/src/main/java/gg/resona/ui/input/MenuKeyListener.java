package gg.resona.ui.input;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.npc.DialogueService;
import gg.resona.profile.PlayerSession;
import gg.resona.tutorial.TutorialService;
import gg.resona.ui.MainMenuService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

/**
 * Shift + F (sneak + swap hands) opens the main menu when the player is not holding a class weapon. Runs after the
 * class module's stance handler (LOW, which cancels the swap for class weapons and stance exit) and ignores
 * cancelled swaps, so it never steals the stance key; plain F keeps its vanilla behaviour.
 */
public final class MenuKeyListener implements Listener {

    private final ResonaPlugin plugin;
    private final MainMenuService menu;

    public MenuKeyListener(ResonaPlugin plugin, MainMenuService menu) {
        this.plugin = plugin;
        this.menu = menu;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking() || !menu.config().menuKey()) return;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isLoading() || s.isDead()) return;
        if (!menu.settings(p).menuKey) return;
        if (plugin.services().find(SkillService.class).map(k -> k.isInStance(s)).orElse(false)) return;
        if (plugin.services().find(ClassService.class).map(c -> c.heldFamily(s) != null).orElse(false)) return;
        if (plugin.services().find(TutorialService.class).map(t -> t.inCinematic(p)).orElse(false)) return;
        if (plugin.services().find(DialogueService.class).map(d -> d.talking(p)).orElse(false)) return;
        e.setCancelled(true);
        menu.openHub(p);
    }
}
