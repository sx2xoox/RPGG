package gg.resona.hud;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.CombatSettings;
import gg.resona.hud.runtime.HudRuntime;
import gg.resona.profile.DataKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/**
 * Public API of the HUD module. Other modules publish notifications, the quest tracker and compass markers here;
 * the HUD decides placement, styling and when to resend. Every method may be called from any thread (work is moved
 * to the main thread) and is a no-op for players who are not online.
 *
 * <pre>{@code
 * HudService hud = plugin.services().get(HudService.class);
 * hud.notify(player, Messages.get("quest.toast.updated", ...), Toast.Priority.NORMAL);
 * hud.setTrackerLines(player, List.of(line1, line2));
 * hud.setMarker(player, "quest:echo_rats", MarkerKind.QUEST, location);
 * }</pre>
 */
public final class HudService {

    /** Per-account HUD settings ({@code hud.settings}). */
    public static final DataKey<HudSettings> SETTINGS = HudRuntime.SETTINGS;

    private final ResonaPlugin plugin;
    private final HudRuntime runtime;

    HudService(ResonaPlugin plugin, HudRuntime runtime) {
        this.plugin = plugin;
        this.runtime = runtime;
    }

    // ------------------------------------------------------------------ notifications

    /** Shows an information notification for {@code toast-ms} (default 3 s); at most 3 are visible, the rest queue. */
    public void notify(Player player, Component text, Toast.Priority priority) {
        if (text == null) return;
        notify(player, Toast.of(Toast.Kind.INFO, text).withPriority(priority == null ? Toast.Priority.NORMAL : priority));
    }

    /**
     * Shows a styled notification. A toast with a {@link Toast#key()} replaces a visible or queued toast with the
     * same key (and restarts its timer) instead of stacking.
     */
    public void notify(Player player, Toast toast) {
        if (player == null || toast == null) return;
        plugin.sync(() -> runtime.notify(player, toast));
    }

    public void clearNotifications(Player player) {
        plugin.sync(() -> runtime.clearNotifications(player));
    }

    // ------------------------------------------------------------------ other boss bars

    /**
     * Runs {@code listener} (main thread) right after the HUD showed or re-showed its own boss-bar lines for a player
     * (mode change, respawn, screen closed, boss bar in text mode). The client draws boss bars in the order they were
     * shown, so a module with its own bars hides and re-shows them here to stay below the HUD lines.
     */
    public void onBarsShown(java.util.function.Consumer<Player> listener) {
        runtime.onBarsShown(listener);
    }

    public void removeBarsListener(java.util.function.Consumer<Player> listener) {
        runtime.removeBarsListener(listener);
    }

    // ------------------------------------------------------------------ quest tracker (sidebar)

    /** Sets the tracker lines (at most {@code tracker.max-lines}, default 5); an empty list hides the sidebar. */
    public void setTrackerLines(Player player, List<Component> lines) {
        setTracker(player, null, lines);
    }

    /** Sets the tracker title (null = default "진행 중인 퀘스트") and lines. */
    public void setTracker(Player player, Component title, List<Component> lines) {
        List<Component> copy = lines == null ? List.of() : List.copyOf(lines);
        plugin.sync(() -> runtime.setTracker(player, title, copy));
    }

    /**
     * Shows ready-drawn lines (glyph bars, not fitted or cut) in place of the quest tracker until cleared, e.g. the
     * damage meter in a rift. Hidden together with the tracker; the party section stays.
     */
    public void setTrackerOverlay(Player player, Component title, List<Component> lines) {
        List<Component> copy = List.copyOf(lines);
        plugin.sync(() -> runtime.setTrackerOverlay(player, title, copy));
    }

    public void clearTrackerOverlay(Player player) {
        setTrackerOverlay(player, null, List.of());
    }

    public void clearTracker(Player player) {
        setTracker(player, null, List.of());
    }

    // ------------------------------------------------------------------ party frames (sidebar section)

    /**
     * Sets the party member lines shown in their own section of the same right-edge sidebar, below the quest
     * tracker (the sidebar is the one surface the client anchors to a screen edge at every GUI scale; boss bars
     * stack in the top centre). An empty list hides the section. Independent of the tracker hide setting.
     */
    public void setPartyLines(Player player, List<Component> lines) {
        List<Component> copy = lines == null ? List.of() : List.copyOf(lines);
        plugin.sync(() -> runtime.setPartyLines(player, copy));
    }

    public void clearPartyLines(Player player) {
        setPartyLines(player, List.of());
    }

    // ------------------------------------------------------------------ compass markers

    /** Places (or moves) a marker at a fixed location. Markers are dropped when the character changes. */
    public void setMarker(Player player, String id, MarkerKind kind, Location location) {
        Location copy = location == null ? null : location.clone();
        plugin.sync(() -> runtime.setMarker(player, id, kind, copy));
    }

    /** A marker that follows an entity (party member, escort target) while it is in the player's world. */
    public void trackEntity(Player player, String id, MarkerKind kind, Entity entity) {
        plugin.sync(() -> runtime.trackEntity(player, id, kind, entity));
    }

    public void removeMarker(Player player, String id) {
        plugin.sync(() -> runtime.removeMarker(player, id));
    }

    /** Removes every marker whose id starts with {@code prefix} (e.g. {@code "quest:"}). */
    public void removeMarkers(Player player, String prefix) {
        plugin.sync(() -> runtime.removeMarkers(player, prefix));
    }

    public void clearMarkers(Player player) {
        plugin.sync(() -> runtime.clearMarkers(player));
    }

    /** Whether the player's HUD is on screen right now (no cutscene, character screen ...). */
    public boolean showing(Player player) {
        return runtime.showing(player);
    }

    /** Every marker with its current place, for map screens (main thread). */
    public List<MarkerView> markerViews(Player player) {
        return runtime.markerViews(player);
    }

    /** Marker ids and kinds of a player (main thread). */
    public Map<String, MarkerKind> markers(Player player) {
        return runtime.markers(player);
    }

    // ------------------------------------------------------------------ visibility

    /**
     * Hides the whole HUD while {@code hidden} is true for at least one reason (cutscenes, full-screen menus).
     * Reasons are independent: each caller removes only its own.
     */
    public void suppress(Player player, String reason, boolean hidden) {
        plugin.sync(() -> runtime.suppress(player, reason, hidden));
    }

    /**
     * Blanks the HUD for a reason without tearing it down (the HUD dialogue box owns the action bar): the action bar
     * is not sent, the HUD's boss-bar lines stay shown with empty titles (so other boss bars keep their order), the
     * tracker sidebar hides and notifications wait with their clocks stopped. Reasons are independent.
     */
    public void blank(Player player, String reason, boolean blank) {
        plugin.sync(() -> runtime.blank(player, reason, blank));
    }

    /** Forces every HUD line of the player to be rebuilt and resent on the next frame. */
    public void refresh(Player player) {
        plugin.sync(() -> runtime.refresh(player));
    }

    /** True while the player sees the resource-pack HUD (false: text fallback). Main thread. */
    public boolean usesGlyphHud(Player player) {
        return runtime.usesGlyphs(player);
    }

    // ------------------------------------------------------------------ settings

    /** A copy of the player's HUD settings. Main thread. */
    public HudSettings settings(Player player) {
        return runtime.settingsOf(player);
    }

    /** Stores the settings on the account and applies them on the next frame. Main thread. */
    public void saveSettings(Player player, HudSettings settings) {
        runtime.saveSettings(player, settings);
    }

    /** Floating damage numbers (stored in the combat module's settings). False when combat is disabled. */
    public boolean damageNumbers(Player player) {
        CombatService combat = combat();
        return combat != null && combat.settings(player).damageNumbers;
    }

    public boolean setDamageNumbers(Player player, boolean enabled) {
        CombatService combat = combat();
        if (combat == null) return false;
        CombatSettings s = combat.settings(player);
        s.damageNumbers = enabled;
        combat.saveSettings(player, s);
        return true;
    }

    private CombatService combat() {
        return plugin.services().find(CombatService.class).orElse(null);
    }

    HudRuntime runtime() {
        return runtime;
    }
}
