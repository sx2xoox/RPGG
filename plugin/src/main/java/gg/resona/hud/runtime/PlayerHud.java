package gg.resona.hud.runtime;

import gg.resona.hud.HudSettings;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.hud.layout.Sig;
import gg.resona.hud.layout.ToastStack;
import gg.resona.hud.layout.Drain;
import gg.resona.hud.layout.Trail;
import gg.resona.hud.render.BossView;
import gg.resona.hud.render.BottomState;
import gg.resona.hud.render.CompassFrame;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Runtime HUD state of one online player. Main thread only. */
final class PlayerHud {

    enum PackState { UNKNOWN, LOADED, FAILED }

    enum Mode { NONE, GLYPH, TEXT }

    /** A compass marker: a fixed location or a tracked entity. */
    record Marker(MarkerKind kind, Location location, UUID entity) {
    }

    /** Running tally behind a merged pickup notification. */
    static final class Tally {
        long amount;
        long until;
    }

    final Player player;
    PackState pack = PackState.UNKNOWN;
    /** Account HUD settings (cached; written back through the service). Null until the account is known. */
    HudSettings settings;

    // ---- bottom line
    final BottomState bottom = new BottomState();
    final Sig bottomSig = new Sig();
    long lastBottomSig = Long.MIN_VALUE;
    Component bottomSent = Component.empty();
    boolean bottomNonEmpty;
    long bottomSentAt;
    final Trail hpTrail;
    final Trail mpTrail;
    final long[] readyUntil = new long[BottomState.SLOTS];
    final boolean[] wasCooling = new boolean[BottomState.SLOTS];
    String lastFeedbackKey;
    long lastFeedbackUntil;
    int skillPoll;

    // ---- top lines (boss bars)
    Mode mode = Mode.NONE;
    final List<BossBar> bars = new ArrayList<>(6);
    long[] barSig = new long[0];
    boolean barsShown;
    boolean reshow;
    boolean bossBarShown;          // text mode: the boss bar is currently shown
    final CompassFrame compass = new CompassFrame();
    final Sig topSig = new Sig();

    // ---- feature state
    final Map<String, Marker> markers = new LinkedHashMap<>();
    final ToastStack<Toast> toasts;
    final Map<String, Tally> tallies = new HashMap<>();
    final LinkedHashMap<UUID, BossView> bosses = new LinkedHashMap<>();
    final Map<UUID, Drain> bossDrains = new HashMap<>();
    final Set<String> suppressed = new HashSet<>();
    /** Reasons the HUD is blanked (HUD dialogue): bars kept with empty titles, no action bar, toast clocks stopped. */
    final Set<String> blanked = new HashSet<>();
    /** The blank was applied to the bars (titles emptied, tracker hidden). */
    boolean blankApplied;
    /** Wall time the current blank started, and the total blanked time the toast clock skips. */
    long blankedAt;
    long toastClockOffset;
    String zoneId;
    long zoneChangedAt;
    List<Component> trackerLines = List.of();
    /** Drawn instead of the tracker while not empty. */
    List<Component> overlayLines = List.of();
    Component overlayTitle;
    Component trackerTitle;
    /** Party member lines for the sidebar section below the tracker (social module). */
    List<Component> partyLines = List.of();
    /** Notifications are drawn in the action bar (art rows exist and the bottom line is graphic). */
    boolean bottomToasts;
    TrackerBoard board;
    boolean trackerDirty = true;
    boolean lastShow;
    boolean trackerGlyphTitle;

    // ---- vanilla XP mirror
    int xpLevel = -1;
    float xpProgress = -1;

    // ---- stats
    long sends;
    long lastError;

    PlayerHud(Player player, long trailHold, long trailDecay, int toastsVisible, int toastsQueued, long queueAge) {
        this.player = player;
        this.hpTrail = new Trail(trailHold, trailDecay);
        this.mpTrail = new Trail(trailHold, trailDecay);
        this.toasts = new ToastStack<>(toastsVisible, toastsQueued, queueAge);
    }

    UUID id() {
        return player.getUniqueId();
    }

    /** Forces every line to be rebuilt and resent on the next frame. */
    void invalidate() {
        lastBottomSig = Long.MIN_VALUE;
        java.util.Arrays.fill(barSig, Long.MIN_VALUE);
        xpLevel = -1;
    }

    /**
     * Forgets character-scoped state (character switch or unload). Bars stay owned by the caller; boss views stay
     * because the mob module tracks viewers by player, not by character.
     */
    void resetCharacterState() {
        markers.clear();
        toasts.clear();
        tallies.clear();
        trackerLines = List.of();
        trackerTitle = null;
        overlayLines = List.of();
        overlayTitle = null;
        // partyLines stay: party membership is per player, not per character, and the social module re-sends
        // them on character load anyway
        trackerDirty = true;
        zoneId = null;
        zoneChangedAt = 0;
        hpTrail.reset();
        mpTrail.reset();
        java.util.Arrays.fill(readyUntil, 0);
        java.util.Arrays.fill(wasCooling, false);
        lastFeedbackKey = null;
        lastFeedbackUntil = 0;
        invalidate();
    }

    /** The boss shown on the plate line: the first one that became visible to this player. */
    BossView shownBoss() {
        if (bosses.isEmpty()) return null;
        return bosses.values().iterator().next();
    }
}
