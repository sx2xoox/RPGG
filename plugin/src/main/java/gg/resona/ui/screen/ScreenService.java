package gg.resona.ui.screen;

import gg.resona.ResonaPlugin;
import gg.resona.ui.screen.text.FontMetrics;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.InventoryView;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Registry of the screen each player is looking at ({@link Screen}, {@link TextInputScreen}).
 *
 * <p>Every open bumps the player's generation; callbacks captured for an older generation (late clicks,
 * finished database work) are ignored, see {@link #token(Player)} / {@link #isCurrent(Player, long)}.
 * Actions are rate limited per player ({@link #ACTION_COOLDOWN_MS}). Main thread only.
 * Chest screens are dispatched by {@code MenuService}; this listener owns the anvil text input.
 */
public final class ScreenService implements Listener {

    /** Minimum time between two screen actions of one player. */
    public static final long ACTION_COOLDOWN_MS = 250;

    private final ResonaPlugin plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private volatile FontMetrics fonts;

    private static final class Session {
        Object current;
        long generation;
        long lastAction;
    }

    public ScreenService(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    ResonaPlugin plugin() {
        return plugin;
    }

    /** Text metrics of the screen fonts (bundled in the jar). */
    public FontMetrics fonts() {
        FontMetrics f = fonts;
        if (f == null) fonts = f = FontMetrics.bundled();
        return f;
    }

    private Session session(Player p) {
        return sessions.computeIfAbsent(p.getUniqueId(), k -> new Session());
    }

    /** Opens a screen on the main thread (any thread may call). */
    public void show(Screen screen) {
        plugin.sync(() -> {
            if (screen.viewer().isOnline()) screen.open();
        });
    }

    /** Opens a text input on the main thread (any thread may call). */
    public void show(TextInputScreen screen) {
        plugin.sync(() -> {
            if (screen.viewer().isOnline()) screen.open();
        });
    }

    /** Marks {@code screen} as the player's current screen; returns its generation. */
    long begin(Player p, Object screen) {
        Session s = session(p);
        s.current = screen;
        return ++s.generation;
    }

    /** Current generation of the player's screens; compare later with {@link #isCurrent(Player, long)}. */
    public long token(Player p) {
        Session s = sessions.get(p.getUniqueId());
        return s == null ? 0 : s.generation;
    }

    /** True while no screen was opened for the player since {@code token} was taken. */
    public boolean isCurrent(Player p, long token) {
        Session s = sessions.get(p.getUniqueId());
        return s != null && s.generation == token && p.isOnline();
    }

    boolean isCurrent(Player p, Object screen, long generation) {
        Session s = sessions.get(p.getUniqueId());
        return s != null && s.current == screen && s.generation == generation;
    }

    /** The screen the player is looking at, or null. */
    public Object current(Player p) {
        Session s = sessions.get(p.getUniqueId());
        return s == null ? null : s.current;
    }

    /** Consumes the player's action budget; false while the cooldown runs. */
    boolean tryAction(Player p) {
        Session s = session(p);
        long now = System.currentTimeMillis();
        if (now - s.lastAction < ACTION_COOLDOWN_MS) return false;
        s.lastAction = now;
        return true;
    }

    /** The screen is gone (closed, replaced by something that is not a screen). */
    void ended(Player p, Object screen) {
        Session s = sessions.get(p.getUniqueId());
        if (s != null && s.current == screen) s.current = null;
    }

    /** Closes whatever screen the player has open without running its Escape handler. */
    public void close(Player p) {
        Session s = sessions.get(p.getUniqueId());
        if (s == null || s.current == null) return;
        Object cur = s.current;
        s.current = null;
        s.generation++;
        if (cur instanceof Screen sc && p.getOpenInventory().getTopInventory().getHolder(false) == sc) p.closeInventory();
        if (cur instanceof TextInputScreen in && p.getOpenInventory() == in.view()) p.closeInventory();
    }

    void runLater(Runnable r) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                r.run();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Screen callback failed", ex);
            }
        });
    }

    void log(String what, Exception ex) {
        plugin.getLogger().log(Level.SEVERE, what, ex);
    }

    // ------------------------------------------------------------------ anvil text input

    private TextInputScreen input(InventoryView view) {
        if (!(view.getPlayer() instanceof Player p)) return null;
        Session s = sessions.get(p.getUniqueId());
        if (s != null && s.current instanceof TextInputScreen in && in.view() == view) return in;
        return null;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        TextInputScreen in = input(e.getView());
        if (in == null) {
            if (e.getView().getPlayer() instanceof Player p && TextInputScreen.isInputView(e.getView())) e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
        try {
            in.handleClick(e);
        } catch (Exception ex) {
            log("Text input click failed", ex);
            e.getWhoClicked().closeInventory();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (input(e.getView()) != null || TextInputScreen.isInputView(e.getView())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareAnvilEvent e) {
        TextInputScreen in = input(e.getView());
        if (in != null) in.handlePrepare(e);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (TextInputScreen.isInputView(e.getView())) {
            // never let the anvil hand its display items back to the player
            e.getView().getTopInventory().clear();
        }
        TextInputScreen in = input(e.getView());
        if (in != null) in.handleClose(e.getReason());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        sessions.remove(e.getPlayer().getUniqueId());
    }
}
