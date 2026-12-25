package gg.resona.hud.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.SkillBarState;
import gg.resona.clazz.SkillService;
import gg.resona.combat.CombatService;
import gg.resona.combat.status.EffectView;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudConfig;
import gg.resona.hud.HudSettings;
import gg.resona.hud.MarkerKind;
import gg.resona.hud.Toast;
import gg.resona.hud.art.HudArt;
import gg.resona.hud.dialogue.HudDialogueService;
import gg.resona.hud.layout.CompassRibbon;
import gg.resona.hud.layout.CooldownDisplay;
import gg.resona.hud.layout.DayPhase;
import gg.resona.hud.layout.HudLine;
import gg.resona.hud.layout.NumberText;
import gg.resona.hud.layout.Sig;
import gg.resona.hud.layout.ToastStack;
import gg.resona.hud.layout.Trail;
import gg.resona.hud.render.BossView;
import gg.resona.hud.render.BottomRenderer;
import gg.resona.hud.render.BottomState;
import gg.resona.hud.render.CompassFrame;
import gg.resona.hud.render.TextFont;
import gg.resona.hud.render.TopRenderer;
import gg.resona.profile.DataKey;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * The HUD engine. One task calls {@link #frame} every {@code timing.frame-ticks}; per player it gathers the state of
 * every HUD line at display precision, hashes it ({@link Sig}) and rebuilds/resends a line only when its hash
 * changed. The action bar is additionally re-sent every {@code keepalive-ms} because the client fades it out.
 * Boss-bar lines are persistent bars whose titles change only on a state change. Main thread only.
 */
public final class HudRuntime {

    /** Account settings key (also read by the service facade). */
    public static final DataKey<HudSettings> SETTINGS = DataKey.account("hud.settings", HudSettings.class, HudSettings::new);

    /** Glyph mode: compass, plate/boss, then four notification lines. */
    static final int GLYPH_BARS = 6;
    /**
     * Glyph mode with notifications in the action bar: compass, plate/boss and one empty spacer line (the boss
     * health bar hangs 12 px below line 1), so other boss bars (raids, other plugins) start at line 3 instead of 6.
     */
    static final int GLYPH_BARS_COMPACT = 3;
    /** First notification line without / with a boss bar on line 1. */
    static final int TOAST_LINE = 2;
    static final int TOAST_LINE_BOSS = 3;
    /** Text mode: info line and boss line. */
    static final int TEXT_BARS = 2;

    private final ResonaPlugin plugin;
    private final Map<UUID, PlayerHud> players = new HashMap<>();
    private final Integrations in = new Integrations();
    private final TeamMirror teams = new TeamMirror();
    private final HudBossBars bossHook = new HudBossBars(this);
    private final Sig sig = new Sig();
    private final Location scratch = new Location(null, 0, 0, 0);
    private final Location scratchTarget = new Location(null, 0, 0, 0);
    /** Told after the HUD (re)showed its own boss-bar lines, so other boss bars can be re-shown below them. */
    private final java.util.List<java.util.function.Consumer<Player>> barsShown = new java.util.concurrent.CopyOnWriteArrayList<>();

    private HudConfig cfg;
    private HudArt art;
    private TextFont font;
    private BottomRenderer bottomR;
    private TopRenderer topR;
    private int ticks;

    // ---- stats
    private long frames;
    private long frameNanos;
    private long maxFrameNanos;
    private long actionBarSends;
    private long titleSends;

    public HudRuntime(ResonaPlugin plugin, HudConfig cfg, HudArt art, TextFont font) {
        this.plugin = plugin;
        this.bottomR = new BottomRenderer(art, cfg, font);
        this.topR = new TopRenderer(art, cfg, font);
        configure(cfg, art, font);
    }

    /** Applies a (re)loaded config and art set; every line is rebuilt on the next frame. */
    public void configure(HudConfig cfg, HudArt art, TextFont font) {
        this.cfg = cfg;
        this.art = art;
        this.font = font;
        bottomR.configure(art, cfg, font);
        topR.configure(art, cfg, font);
        if (in.bound) auditSkillIcons();
        for (PlayerHud h : players.values()) {
            applyToastLimits(h);
            h.hpTrail.reset();
            h.mpTrail.reset();
            h.trackerDirty = true;
            setMode(h, PlayerHud.Mode.NONE);
            h.invalidate();
        }
    }

    public HudConfig config() {
        return cfg;
    }

    /** Action-bar notification rows in use (0 = notifications on the top title lines). */
    public int bottomToastRows() {
        return bottomR.toastRows();
    }

    public HudArt art() {
        return art;
    }

    public TextFont font() {
        return font;
    }

    // ------------------------------------------------------------------ integrations

    /** Looks up the other modules' services (called one tick after enable) and installs the HUD's hooks. */
    public void bind() {
        in.bind(plugin);
        if (in.skills != null) in.skills.setHudProvidesSkillBar(true);
        if (in.mobs != null) in.mobs.bossBarHook(bossHook);
        auditSkillIcons();
    }

    /** Resolves every skill's HUD icon once so {@code /rpghud glyphs} and the log list the art still missing. */
    private void auditSkillIcons() {
        if (in.skills == null) return;
        int total = 0, missing = 0;
        for (gg.resona.clazz.skill.SkillDef d : in.skills.all()) {
            total++;
            if (art.skillIcon(d.id()) == null) missing++;
        }
        if (missing > 0) {
            plugin.getLogger().info("HUD: " + missing + "/" + total + " skills have no HUD icon (icon.skill.<id>); their slots show"
                    + " frame, key and cooldown only (/rpghud glyphs)");
        }
    }

    public void unbind() {
        if (in.skills != null) in.skills.setHudProvidesSkillBar(false);
        if (in.mobs != null) in.mobs.bossBarHook(null);
        bossHook.clear();
        in.clear();
    }

    CombatService combat() {
        return in.combat;
    }

    gg.resona.item.ItemService items() {
        return in.items;
    }

    public boolean bound() {
        return in.bound;
    }

    /** Integration names that resolved (for the admin info command). */
    public List<String> boundModules() {
        List<String> out = new ArrayList<>(5);
        if (in.combat != null) out.add("combat");
        if (in.skills != null) out.add("clazz");
        if (in.zones != null) out.add("zone");
        if (in.mobs != null) out.add("mob");
        if (in.items != null) out.add("item");
        return out;
    }

    // ------------------------------------------------------------------ players

    public void join(Player p) {
        if (players.containsKey(p.getUniqueId())) return;
        PlayerHud h = new PlayerHud(p, cfg.trailHoldMs, cfg.trailDecayMs, cfg.toastsVisible, cfg.toastsQueued, cfg.toastQueueAgeMs);
        players.put(p.getUniqueId(), h);
        settings(h);
        applyToastLimits(h);
    }

    public void quit(Player p) {
        PlayerHud h = players.remove(p.getUniqueId());
        if (h == null) return;
        setMode(h, PlayerHud.Mode.NONE);
        removeBoard(h, false);
        bossHook.forget(p.getUniqueId());
    }

    /** Character loaded or unloaded: character-scoped state (markers, tracker, toasts) is dropped. */
    public void characterChanged(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        h.resetCharacterState();
        h.settings = null;
        settings(h);
        applyToastLimits(h);
    }

    /** Respawn or world change: the client may have dropped the boss bars; show them again in order. */
    public void reshow(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        h.reshow = true;
        h.invalidate();
    }

    public void packStatus(Player p, PlayerHud.PackState state) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        if (h.pack == state) return;
        h.pack = state;
        h.trackerDirty = true;
        h.invalidate();
    }

    PlayerHud hud(Player p) {
        return players.get(p.getUniqueId());
    }

    public int online() {
        return players.size();
    }

    public void shutdown() {
        for (PlayerHud h : players.values()) {
            setMode(h, PlayerHud.Mode.NONE);
            if (h.bottomNonEmpty) h.player.sendActionBar(Component.empty());
            // module disabled at runtime: give the main scoreboard back so the tracker sidebar does not linger
            removeBoard(h, true);
        }
        players.clear();
        teams.forget();
    }

    // ------------------------------------------------------------------ settings

    /** The player's settings (never null; defaults until the account is loaded). */
    public HudSettings settingsOf(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h != null) return settings(h).copy();
        PlayerSession s = plugin.sessions().get(p);
        return s == null ? new HudSettings() : s.account().data().get(SETTINGS).copy();
    }

    public void saveSettings(Player p, HudSettings settings) {
        PlayerSession s = plugin.sessions().get(p);
        HudSettings copy = settings.copy();
        if (s != null) s.account().data().set(SETTINGS, copy);
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        h.settings = copy;
        applyToastLimits(h);
        h.trackerDirty = true;
        h.invalidate();
    }

    private HudSettings settings(PlayerHud h) {
        if (h.settings != null) return h.settings;
        PlayerSession s = plugin.sessions().get(h.player);
        if (s == null) return new HudSettings();
        h.settings = s.account().data().get(SETTINGS);
        return h.settings;
    }

    private void applyToastLimits(PlayerHud h) {
        HudSettings st = h.settings == null ? new HudSettings() : h.settings;
        int visible = st.compact ? cfg.toastsVisibleCompact : cfg.toastsVisible;
        if (h.bottomToasts) visible = Math.min(visible, Math.min(BottomState.MAX_TOASTS, bottomR.toastRows()));
        h.toasts.configure(visible, cfg.toastsQueued, cfg.toastQueueAgeMs);
    }

    // ------------------------------------------------------------------ public API (via HudService)

    public boolean notify(Player p, Toast t) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return false;
        long ms = t.millis() > 0 ? t.millis() : cfg.toastMs;
        return h.toasts.push(t.key(), t, t.priority().ordinal(), ms, toastClock(h, System.currentTimeMillis()));
    }

    /** Adds to a running tally ("+120 골드" → "+170 골드"); returns the new total. */
    long tally(Player p, String key, long amount) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return amount;
        long now = System.currentTimeMillis();
        PlayerHud.Tally t = h.tallies.computeIfAbsent(key, k -> new PlayerHud.Tally());
        if (now > t.until) t.amount = 0;
        t.amount += amount;
        t.until = now + cfg.lootMergeMs;
        if (h.tallies.size() > 32) h.tallies.values().removeIf(x -> now > x.until);
        return t.amount;
    }

    public void clearNotifications(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h != null) h.toasts.clear();
    }

    public void setTracker(Player p, Component title, List<Component> lines) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        List<Component> copy = lines == null ? List.of() : List.copyOf(lines.subList(0, Math.min(lines.size(), cfg.trackerLines)));
        if (copy.equals(h.trackerLines) && java.util.Objects.equals(title, h.trackerTitle)) return;
        h.trackerLines = copy;
        h.trackerTitle = title;
        h.trackerDirty = true;
    }

    public void setTrackerOverlay(Player p, Component title, List<Component> lines) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null || lines.equals(h.overlayLines) && java.util.Objects.equals(title, h.overlayTitle)) return;
        h.overlayLines = List.copyOf(lines.subList(0, Math.min(lines.size(), TrackerBoard.MAX_LINES)));
        h.overlayTitle = title;
        h.trackerDirty = true;
    }

    public List<Component> trackerLines(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        return h == null ? List.of() : h.trackerLines;
    }

    /** Party member lines for the sidebar section below the tracker; empty hides the section. */
    public void setPartyLines(Player p, List<Component> lines) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        List<Component> copy = lines == null ? List.of()
                : List.copyOf(lines.subList(0, Math.min(lines.size(), TrackerBoard.MAX_LINES)));
        if (copy.equals(h.partyLines)) return;
        h.partyLines = copy;
        h.trackerDirty = true;
    }

    public void setMarker(Player p, String id, MarkerKind kind, Location loc) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null || id == null || kind == null || loc == null || loc.getWorld() == null) return;
        h.markers.put(id, new PlayerHud.Marker(kind, loc.clone(), null));
    }

    public void trackEntity(Player p, String id, MarkerKind kind, Entity e) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null || id == null || kind == null || e == null) return;
        h.markers.put(id, new PlayerHud.Marker(kind, null, e.getUniqueId()));
    }

    public boolean removeMarker(Player p, String id) {
        PlayerHud h = players.get(p.getUniqueId());
        return h != null && h.markers.remove(id) != null;
    }

    public int removeMarkers(Player p, String prefix) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null || prefix == null) return 0;
        int before = h.markers.size();
        h.markers.keySet().removeIf(k -> k.startsWith(prefix));
        return before - h.markers.size();
    }

    public void clearMarkers(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h != null) h.markers.clear();
    }

    public Map<String, MarkerKind> markers(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return Map.of();
        Map<String, MarkerKind> out = new java.util.LinkedHashMap<>();
        h.markers.forEach((k, v) -> out.put(k, v.kind()));
        return out;
    }

    /** Where every marker of a player points now, in the order they were set (entities that left are skipped). */
    public List<gg.resona.hud.MarkerView> markerViews(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return List.of();
        List<gg.resona.hud.MarkerView> out = new java.util.ArrayList<>();
        h.markers.forEach((id, m) -> {
            Entity e = m.entity() == null ? null : org.bukkit.Bukkit.getEntity(m.entity());
            Location at = m.entity() == null ? m.location().clone() : e == null ? null : e.getLocation();
            if (at != null) out.add(new gg.resona.hud.MarkerView(id, m.kind(), at, m.entity()));
        });
        return out;
    }

    /** Whether the HUD is on screen: the player has one and nothing suppresses or blanks it. */
    public boolean showing(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        return h != null && h.suppressed.isEmpty() && h.blanked.isEmpty();
    }

    /** Hides (or shows again) the whole HUD for a reason (cutscene, full-screen menu …). */
    public void suppress(Player p, String reason, boolean hidden) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        boolean changed = hidden ? h.suppressed.add(reason) : h.suppressed.remove(reason);
        if (changed) {
            h.trackerDirty = true;
            h.invalidate();
        }
    }

    /** Blanks (or restores) the HUD for a reason, see {@link gg.resona.hud.HudService#blank}. */
    public void blank(Player p, String reason, boolean blank) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return;
        boolean wasBlank = !h.blanked.isEmpty();
        boolean changed = blank ? h.blanked.add(reason) : h.blanked.remove(reason);
        if (!changed) return;
        long now = System.currentTimeMillis();
        boolean isBlank = !h.blanked.isEmpty();
        if (isBlank && !wasBlank) h.blankedAt = now;
        if (!isBlank && wasBlank) {
            h.toastClockOffset += Math.max(0, now - h.blankedAt);
            h.blankApplied = false;
            h.trackerDirty = true;
            h.invalidate();
        }
    }

    /** Notification time: wall time minus the time spent blanked (stands still while blanked). */
    private static long toastClock(PlayerHud h, long now) {
        return (h.blanked.isEmpty() ? now : h.blankedAt) - h.toastClockOffset;
    }

    public void refresh(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h != null) {
            h.trackerDirty = true;
            h.invalidate();
        }
    }

    /** True when this player currently sees the glyph (resource pack) HUD. */
    public boolean usesGlyphs(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        return h != null && glyphAllowed(h);
    }

    // ------------------------------------------------------------------ boss hook callbacks

    void bossUpdate(UUID viewer, BossView view) {
        PlayerHud h = players.get(viewer);
        if (h != null) h.bosses.put(view.id(), view);
    }

    void bossRemove(UUID viewer, UUID boss) {
        PlayerHud h = players.get(viewer);
        if (h == null) return;
        h.bosses.remove(boss);
        h.bossTrails.remove(boss);
    }

    // ------------------------------------------------------------------ frame

    public void frame() {
        long t0 = System.nanoTime();
        long now = System.currentTimeMillis();
        ticks += cfg.frameTicks;
        for (PlayerHud h : players.values()) {
            try {
                frame(h, now);
            } catch (RuntimeException ex) {
                if (now - h.lastError > 60_000) {
                    h.lastError = now;
                    plugin.getLogger().log(Level.SEVERE, "HUD frame failed for " + h.player.getName(), ex);
                }
            }
        }
        if (ticks >= cfg.teamSyncTicks) {
            ticks = 0;
            syncTeams();
        }
        long dt = System.nanoTime() - t0;
        frames++;
        frameNanos += dt;
        maxFrameNanos = Math.max(maxFrameNanos, dt);
    }

    private void frame(PlayerHud h, long now) {
        Player p = h.player;
        if (!p.isOnline()) return;
        PlayerSession s = plugin.sessions().active(p);
        boolean show = s != null && !s.isLoading() && h.suppressed.isEmpty() && p.getGameMode() != GameMode.SPECTATOR;
        HudSettings st = settings(h);
        boolean glyph = show && glyphAllowed(h);
        if (show != h.lastShow) {
            h.lastShow = show;
            h.trackerDirty = true;
        }
        HudSettings.Scale scale = st.scaleOrDefault();
        xp(p, s);
        // a dialogue box owns the action bar: if its blank was lost (the box opened before this player's HUD
        // existed, another caller cleared the reason) re-apply it, so the bottom line and its toasts are never
        // drawn over the box and the toast clock stays stopped for the whole conversation
        if (h.blanked.isEmpty() && HudDialogueService.isTalking(p)) blank(p, HudDialogueService.HUD_REASON, true);
        if (!h.blanked.isEmpty()) {
            frameBlank(h, show, glyph);
            return;
        }
        long toastNow = toastClock(h, now);
        h.toasts.tick(toastNow);
        // ---- bottom line (with the notifications when their action-bar art exists)
        boolean bottomGlyph = glyph && bottomR.glyphReady();
        boolean bottomToasts = show && bottomGlyph && bottomR.toastRows() > 0;
        if (bottomToasts != h.bottomToasts) {
            h.bottomToasts = bottomToasts;
            applyToastLimits(h);
            // the glyph top HUD needs fewer title lines without notifications: rebuild the bar set
            if (h.mode == PlayerHud.Mode.GLYPH) setMode(h, PlayerHud.Mode.NONE);
            java.util.Arrays.fill(h.barSig, Long.MIN_VALUE);
        }
        gatherBottom(h, s, show, now);
        long bsig = h.bottom.signature(h.bottomSig) * 31 + (bottomGlyph ? 17 : 3) + scale.ordinal();
        if (bsig != h.lastBottomSig) {
            h.lastBottomSig = bsig;
            Component c = !show ? Component.empty() : bottomGlyph ? bottomR.glyph(h.bottom, scale) : bottomR.text(h.bottom);
            boolean nonEmpty = show;
            if (nonEmpty || h.bottomNonEmpty) sendActionBar(h, c, now);
            h.bottomSent = c;
            h.bottomNonEmpty = nonEmpty;
        } else if (h.bottomNonEmpty && now - h.bottomSentAt >= cfg.keepaliveMs) {
            sendActionBar(h, h.bottomSent, now);
        }
        // ---- top lines
        PlayerHud.Mode mode = !show ? PlayerHud.Mode.NONE
                : glyph && topR.glyphReady() ? PlayerHud.Mode.GLYPH : PlayerHud.Mode.TEXT;
        setMode(h, mode);
        if (h.reshow) {
            h.reshow = false;
            reshowBars(h);
        }
        if (mode == PlayerHud.Mode.GLYPH) topGlyph(h, s, st, scale, now);
        else if (mode == PlayerHud.Mode.TEXT) topText(h, s, st, now);
        // ---- sidebar
        if (h.trackerDirty) applyTracker(h, show, glyph);
    }

    /**
     * Blanked frame (HUD dialogue): nothing goes to the action bar, the bars keep their place in the client's list with
     * empty titles, the tracker hides; everything is rebuilt once the blank ends.
     */
    private void frameBlank(PlayerHud h, boolean show, boolean glyph) {
        if (!h.blankApplied) {
            h.blankApplied = true;
            for (BossBar b : h.bars) b.name(Component.empty());
            if (h.mode == PlayerHud.Mode.TEXT && h.bossBarShown) {
                h.player.hideBossBar(h.bars.get(1));
                h.bossBarShown = false;
            }
            h.bottomNonEmpty = false;
            h.trackerDirty = true;
        }
        h.lastBottomSig = Long.MIN_VALUE;
        java.util.Arrays.fill(h.barSig, Long.MIN_VALUE);
        if (h.trackerDirty) applyTracker(h, false, glyph);
    }

    private boolean glyphAllowed(PlayerHud h) {
        HudSettings st = h.settings;
        if (st != null && st.textMode) return false;
        return switch (cfg.mode) {
            case TEXT -> false;
            case GLYPH -> true;
            case AUTO -> h.pack == PlayerHud.PackState.LOADED
                    || (h.pack == PlayerHud.PackState.UNKNOWN && cfg.assumePackLoaded);
        };
    }

    private void sendActionBar(PlayerHud h, Component c, long now) {
        h.player.sendActionBar(c);
        h.bottomSentAt = now;
        h.sends++;
        actionBarSends++;
    }

    // ------------------------------------------------------------------ vanilla XP bar = RPG level

    private void xp(Player p, PlayerSession s) {
        if (!cfg.xpBar) return;
        int level;
        float progress;
        if (s == null || s.isLoading()) {
            level = 0;
            progress = 0;
        } else {
            level = s.level();
            progress = (float) Math.clamp(LevelService.progress(s.character()), 0, 0.999);
        }
        if (p.getLevel() != level) p.setLevel(level);
        if (Math.abs(p.getExp() - progress) > 0.0005f) p.setExp(progress);
    }

    // ------------------------------------------------------------------ bottom gather

    private void gatherBottom(PlayerHud h, PlayerSession s, boolean show, long now) {
        BottomState b = h.bottom;
        b.visible = show;
        if (!show) return;
        b.barSpan = bottomR.barSpan();
        double max = s.maxHealth();
        double hp = s.health();
        b.hpMax = NumberText.poolMax(max);
        b.hp = NumberText.pool(hp, max);
        b.hpFrac = max > 0 ? Math.clamp(hp / max, 0, 1) : 0;
        b.hpTrailFrac = h.hpTrail.update(b.hpFrac, now);
        double mmax = s.maxMana();
        double mp = s.mana();
        b.mpMax = NumberText.poolMax(mmax);
        b.mp = NumberText.pool(mp, mmax);
        b.mpFrac = mmax > 0 ? Math.clamp(mp / mmax, 0, 1) : 0;
        b.mpTrailFrac = h.mpTrail.update(b.mpFrac, now);
        b.lowHp = b.hp > 0 && b.hpFrac <= cfg.lowHealth;
        b.pulse = (now / Math.max(1, cfg.lowPulseMs)) % 2 == 0;
        b.lowMp = b.mpMax > 0 && b.mpFrac <= cfg.lowMana;
        // ---- status effects (and shields)
        double shield = 0;
        b.statusCount = 0;
        CombatService combat = in.combat;
        if (combat != null) {
            List<EffectView> active = combat.getActive(h.player);
            for (int pass = 0; pass < 2; pass++) {
                boolean harmful = pass == 1;
                for (EffectView e : active) {
                    if (pass == 0 && e.def().mechanic() == StatusMechanic.SHIELD) shield += Math.max(0, e.potency());
                    if (e.def().harmful() != harmful) continue;
                    String icon = e.icon();
                    if (icon == null || icon.isEmpty() || b.statusCount >= BottomState.MAX_STATUS) continue;
                    BottomState.Status st = b.status[b.statusCount++];
                    st.id = e.id();
                    st.icon = icon;
                    st.nameKey = e.def().nameKey();
                    st.harmful = harmful;
                    st.stacks = e.stacks();
                    long leftMs = e.remainingTicks() * 50L;
                    st.seconds = e.durationTicks() <= 0 ? -1 : (int) Math.ceil(e.remainingTicks() / 20.0);
                    st.flash = e.durationTicks() > 0 && leftMs <= cfg.statusFlashMs && (now / 250) % 2 == 0;
                }
            }
        }
        b.shield = Math.round(shield);
        b.shieldFrac = max > 0 ? Math.clamp(shield / max, 0, 1) : 0;
        // ---- notifications: newest on the lowest row, right above the status row
        b.toastCount = 0;
        if (h.bottomToasts) {
            List<ToastStack.Entry<Toast>> vis = h.toasts.visible();
            int n = Math.min(vis.size(), Math.min(BottomState.MAX_TOASTS, bottomR.toastRows()));
            for (int r = 0; r < n; r++) {
                ToastStack.Entry<Toast> e = vis.get(vis.size() - 1 - r);
                b.toasts[r] = e.payload();
                b.toastIds[r] = toastId(e);
            }
            for (int r = n; r < BottomState.MAX_TOASTS; r++) b.toasts[r] = null;
            b.toastCount = n;
        }
        // ---- skill bar
        gatherSkills(h, s, now);
    }

    private void gatherSkills(PlayerHud h, PlayerSession s, long now) {
        BottomState b = h.bottom;
        SkillService sk = in.skills;
        b.stance = false;
        if (sk == null) return;
        // with the client mod the skill keys work whenever a class weapon is held, so the bar stays up with it
        String[] modKeys = gg.resona.client.ClientLinks.skillKeys(s.uuid());
        boolean direct = modKeys != null && in.classes != null && in.classes.heldFamily(s) != null;
        boolean stance = direct || sk.isInStance(s);
        SkillBarState st = null;
        int pollFrames = Math.max(1, cfg.skillPollTicks / Math.max(1, cfg.frameTicks));
        if (stance || (cfg.skillFeedbackToasts && ++h.skillPoll >= pollFrames)) {
            h.skillPoll = 0;
            st = sk.getSkillBarState(s);
        }
        if (st == null) return;
        feedback(h, st, now);
        if (!stance || !direct && !st.stance()) {
            java.util.Arrays.fill(h.wasCooling, false);
            return;
        }
        b.stance = true;
        List<SkillBarState.Slot> slots = st.slots();
        for (int i = 0; i < BottomState.SLOTS; i++) {
            BottomState.Slot out = b.slots[i];
            SkillBarState.Slot src = i < slots.size() ? slots.get(i) : null;
            out.silenced = !st.canCast();
            out.label = "";
            out.step = 0;
            out.key = src == null ? i + 1 : src.key();
            out.keyName = direct ? modKeys[i] : null;
            if (src == null || src.empty()) {
                out.skillId = null;
                out.name = "";
                out.mode = BottomState.SlotMode.EMPTY;
                h.wasCooling[i] = false;
                continue;
            }
            out.skillId = src.skillId();
            out.name = src.name() == null ? "" : src.name();
            boolean gcdOnly = src.cooldownRemaining() > 0 && src.cooldownRemaining() <= st.gcdRemaining()
                    && src.cooldownTotal() == st.gcdTotal();
            if (src.active() && st.cast() != null) {
                out.mode = BottomState.SlotMode.ACTIVE;
                out.step = CooldownDisplay.castStep(st.cast().progress(), st.cast().channel());
            } else if (src.levelLocked()) {
                out.mode = BottomState.SlotMode.LOCKED;
            } else if (src.cooldownRemaining() > 0) {
                out.mode = BottomState.SlotMode.COOLDOWN;
                out.step = CooldownDisplay.step(src.cooldownRemaining(), src.cooldownTotal());
                if (!gcdOnly) out.label = CooldownDisplay.label(src.cooldownRemaining());
            } else if (!src.enoughMana()) {
                out.mode = BottomState.SlotMode.NO_MANA;
            } else {
                if (h.wasCooling[i]) h.readyUntil[i] = now + cfg.readyFlashMs;
                out.mode = now < h.readyUntil[i] ? BottomState.SlotMode.READY_FLASH : BottomState.SlotMode.IDLE;
            }
            h.wasCooling[i] = out.mode == BottomState.SlotMode.COOLDOWN && !gcdOnly;
        }
    }

    private void feedback(PlayerHud h, SkillBarState st, long now) {
        if (!cfg.skillFeedbackToasts) return;
        String key = st.feedbackKey();
        if (key == null || st.feedbackUntil() <= h.lastFeedbackUntil) return;
        h.lastFeedbackKey = key;
        h.lastFeedbackUntil = st.feedbackUntil();
        long ms = Math.max(600, Math.min(cfg.toastMs, st.feedbackUntil() - now));
        Toast t = Toast.of(Toast.Kind.WARN, Messages.get(key)).withKey("skill_feedback").withMillis(ms)
                .withPriority(Toast.Priority.HIGH);
        h.toasts.push(t.key(), t, t.priority().ordinal(), ms, toastClock(h, now));
    }

    // ------------------------------------------------------------------ top gather (shared)

    private ZoneDef zone(PlayerHud h, long now) {
        ZoneService zones = in.zones;
        ZoneDef z = zones == null ? null : zones.currentZone(h.player);
        String id = z == null ? null : z.id();
        if (!java.util.Objects.equals(id, h.zoneId)) {
            h.zoneId = id;
            h.zoneChangedAt = now;
        }
        return z;
    }

    private Component zoneLabel(ZoneDef z, PlayerSession s) {
        ZoneService zones = in.zones;
        Component name = zones.displayName(z);
        if (!z.hasLevel()) return Messages.get("hud.plate.zone", Text.ph("zone", name));
        Component level = Messages.get("hud.plate.level", Text.ph("min", z.levelMin()), Text.ph("max", z.levelMax()))
                .color(Text.color(zones.danger(s.level(), z).color()));
        return Messages.get("hud.plate.zone_level", Text.ph("zone", name), Text.ph("level", level));
    }

    private void gatherCompass(PlayerHud h, boolean text) {
        CompassFrame f = h.compass;
        Player p = h.player;
        f.visible = true;
        Location loc = p.getLocation(scratch);
        World world = loc.getWorld();
        double facing = CompassRibbon.facing(loc.getYaw());
        f.facing = facing;
        CompassRibbon ribbon = topR.ribbon();
        f.offset = ribbon.offset(facing);
        HudSettings st = settings(h);
        f.phase = cfg.showTime && !st.compact && world != null && world.getEnvironment() == World.Environment.NORMAL
                ? DayPhase.of(world.getTime()) : null;
        f.markers = 0;
        if (h.markers.isEmpty()) return;
        var it = h.markers.values().iterator();
        while (it.hasNext()) {
            PlayerHud.Marker m = it.next();
            Location target;
            if (m.entity() != null) {
                Entity e = Bukkit.getEntity(m.entity());
                if (e == null || !e.isValid()) continue;
                target = e.getLocation(scratchTarget);
            } else {
                target = m.location();
            }
            if (target.getWorld() != world) continue;
            double dx = target.getX() - loc.getX(), dz = target.getZ() - loc.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < 0.75 && m.entity() == null) continue;
            int idx = f.markers;
            if (idx >= CompassFrame.MAX_MARKERS) break;
            double bearing = CompassRibbon.bearing(loc.getX(), loc.getZ(), target.getX(), target.getZ());
            double rel = CompassRibbon.normalize(bearing - facing + 180) - 180;
            int x = ribbon.position(bearing, f.offset);
            var g = art.markers.get(m.kind());
            int pw = HudLine.pixelWidth(g != null ? g : art.markers.get(MarkerKind.WAYPOINT));
            f.kind[idx] = m.kind();
            f.x[idx] = x;
            f.side[idx] = ribbon.side(x, Math.max(1, pw));
            double dy = target.getY() - loc.getY();
            f.vertical[idx] = dy > cfg.verticalThreshold ? 1 : dy < -cfg.verticalThreshold ? -1 : 0;
            f.distance[idx] = (int) Math.round(dist);
            f.relative[idx] = (int) Math.round(rel);
            f.markers++;
        }
        sortMarkers(f);
        if (f.markers > cfg.maxMarkers) f.markers = cfg.maxMarkers;
        if (!text) collapseEdges(f);
    }

    /** Most important first (quest before danger before waypoint before party), then nearest. */
    private static void sortMarkers(CompassFrame f) {
        for (int i = 1; i < f.markers; i++) {
            for (int j = i; j > 0 && before(f, j, j - 1); j--) swap(f, j, j - 1);
        }
    }

    private static boolean before(CompassFrame f, int a, int b) {
        int ka = f.kind[a].ordinal(), kb = f.kind[b].ordinal();
        if (ka != kb) return ka > kb;
        return f.distance[a] < f.distance[b];
    }

    private static void swap(CompassFrame f, int a, int b) {
        MarkerKind k = f.kind[a]; f.kind[a] = f.kind[b]; f.kind[b] = k;
        int x = f.x[a]; f.x[a] = f.x[b]; f.x[b] = x;
        CompassRibbon.Side s = f.side[a]; f.side[a] = f.side[b]; f.side[b] = s;
        int v = f.vertical[a]; f.vertical[a] = f.vertical[b]; f.vertical[b] = v;
        int d = f.distance[a]; f.distance[a] = f.distance[b]; f.distance[b] = d;
        int r = f.relative[a]; f.relative[a] = f.relative[b]; f.relative[b] = r;
    }

    /** One edge arrow per side is enough: drop further off-ribbon markers on the same side (keeps the most important). */
    private static void collapseEdges(CompassFrame f) {
        boolean left = false, right = false;
        int w = 0;
        for (int i = 0; i < f.markers; i++) {
            CompassRibbon.Side s = f.side[i];
            if (s == CompassRibbon.Side.LEFT_EDGE) {
                if (left) continue;
                left = true;
            } else if (s == CompassRibbon.Side.RIGHT_EDGE) {
                if (right) continue;
                right = true;
            }
            if (w != i) {
                f.kind[w] = f.kind[i];
                f.x[w] = f.x[i];
                f.side[w] = f.side[i];
                f.vertical[w] = f.vertical[i];
                f.distance[w] = f.distance[i];
                f.relative[w] = f.relative[i];
            }
            w++;
        }
        f.markers = w;
    }

    // ------------------------------------------------------------------ top: glyph mode

    private void topGlyph(PlayerHud h, PlayerSession s, HudSettings st, HudSettings.Scale scale, long now) {
        // line 0: compass
        gatherCompass(h, false);
        long c0 = h.compass.signature(h.topSig, false);
        if (c0 != h.barSig[0]) {
            h.barSig[0] = c0;
            title(h, 0, topR.compass(h.compass));
        }
        // line 1: boss or zone plate
        BossView boss = h.shownBoss();
        ZoneDef z = zone(h, now);
        long c1;
        if (boss != null) {
            int interior = topR.bossInterior(boss);
            Trail trail = h.bossTrails.computeIfAbsent(boss.id(), k -> new Trail(cfg.trailHoldMs, cfg.trailDecayMs));
            double tf = trail.update(boss.fraction(), now);
            sig.reset().add(1).add(boss.id().getMostSignificantBits()).add(boss.id().getLeastSignificantBits())
                    .add(BottomRenderer.fillPx(boss.fraction(), interior)).add(BottomRenderer.fillPx(tf, interior))
                    .add(BottomRenderer.fillPx(boss.shieldFraction(), interior)).add(boss.phase()).add(boss.enraged())
                    .add(boss.invulnerable()).add(boss.percent()).add(boss.level()).addHash(boss.name())
                    .add(boss.phaseMarks().length).add(scale.ordinal());
            int flow = (int) (frames % HudArt.BossSkin.FLOW) * (boss.enraged() ? 2 : 1);      // rage boils
            if (topR.flows(boss)) sig.add(flow);
            c1 = sig.value();
            if (c1 != h.barSig[1]) {
                h.barSig[1] = c1;
                Component label = Messages.get("hud.plate.boss", Text.ph("name", boss.name()), Text.ph("level", boss.level()));
                title(h, 1, topR.boss(boss, label, tf, scale, flow));
            }
        } else {
            boolean plate = z != null && in.zones != null && (!st.compact || now - h.zoneChangedAt < cfg.compactPlateMs);
            sig.reset().add(2).add(plate);
            if (plate) {
                sig.add(z.id()).add(z.name()).add(z.hasLevel() ? in.zones.danger(s.level(), z).ordinal() : -1);
            }
            c1 = sig.value();
            if (c1 != h.barSig[1]) {
                h.barSig[1] = c1;
                title(h, 1, plate ? topR.zonePlate(zoneLabel(z, s)) : Component.empty());
            }
        }
        // lines 2..5: notifications (empty while they are drawn in the action bar)
        int start = boss != null ? TOAST_LINE_BOSS : TOAST_LINE;
        List<ToastStack.Entry<Toast>> visible = h.bottomToasts ? List.of() : h.toasts.visible();
        for (int line = TOAST_LINE; line < h.bars.size(); line++) {
            int idx = line - start;
            ToastStack.Entry<Toast> e = idx >= 0 && idx < visible.size() ? visible.get(idx) : null;
            long ts = e == null ? 0 : toastId(e);
            if (ts != h.barSig[line]) {
                h.barSig[line] = ts;
                title(h, line, e == null ? Component.empty() : topR.toast(e.payload()));
            }
        }
    }

    // ------------------------------------------------------------------ top: text mode

    private void topText(PlayerHud h, PlayerSession s, HudSettings st, long now) {
        List<ToastStack.Entry<Toast>> visible = h.bottomToasts ? List.of() : h.toasts.visible();
        ToastStack.Entry<Toast> newest = visible.isEmpty() ? null : visible.getLast();
        BossBar info = h.bars.get(0);
        if (newest != null) {
            Toast t = newest.payload();
            long left = Math.max(0, newest.expiresAt() - toastClock(h, now));
            long total = t.millis() > 0 ? t.millis() : cfg.toastMs;
            int q = (int) Math.round(20.0 * Math.clamp((double) left / Math.max(1, total), 0, 1));
            long ts = (System.identityHashCode(t) * 1_000_003L + newest.seq()) * 31 + q;
            if (ts != h.barSig[0]) {
                h.barSig[0] = ts;
                info.name(topR.textToast(t));
                info.color(color(t.kind()));
                info.progress(q / 20f);
                titleSends++;
            }
        } else {
            gatherCompass(h, true);
            ZoneDef z = zone(h, now);
            long c0 = h.compass.signature(h.topSig, true) * 31
                    + (z == null ? 0 : z.id().hashCode() * 7L + (z.hasLevel() ? in.zones.danger(s.level(), z).ordinal() : 0));
            if (c0 != h.barSig[0]) {
                h.barSig[0] = c0;
                Component zl = z == null || in.zones == null ? Messages.get("hud.text.no_zone") : zoneLabel(z, s);
                info.name(topR.textInfo(h.compass, zl));
                info.color(BossBar.Color.WHITE);
                info.progress(0);
                titleSends++;
            }
        }
        BossView boss = h.shownBoss();
        BossBar bar = h.bars.get(1);
        if (boss == null) {
            if (h.bossBarShown) {
                h.player.hideBossBar(bar);
                h.bossBarShown = false;
                h.barSig[1] = Long.MIN_VALUE;
            }
            return;
        }
        float prog = (float) Math.clamp(boss.fraction(), 0, 1);
        int q = Math.round(prog * 100);
        sig.reset().add(boss.id().getLeastSignificantBits()).add(q).add(boss.phase()).add(boss.enraged())
                .add(boss.invulnerable()).add(boss.percent()).addHash(boss.name());
        long c1 = sig.value();
        if (c1 != h.barSig[1]) {
            h.barSig[1] = c1;
            bar.name(topR.textBoss(boss));
            bar.progress(prog);
            bar.color(boss.invulnerable() ? BossBar.Color.WHITE : boss.enraged() ? BossBar.Color.PURPLE : BossBar.Color.RED);
            titleSends++;
        }
        if (!h.bossBarShown) {
            h.player.showBossBar(bar);
            h.bossBarShown = true;
            barsShown(h);
        }
    }

    /** Changes when the entry or its payload (a merged update) changes; never 0. */
    static long toastId(ToastStack.Entry<Toast> e) {
        return (System.identityHashCode(e.payload()) * 1_000_003L + e.seq()) | 1;
    }

    private static BossBar.Color color(Toast.Kind k) {
        return switch (k) {
            case INFO -> BossBar.Color.BLUE;
            case QUEST -> BossBar.Color.YELLOW;
            case LOOT -> BossBar.Color.PURPLE;
            case LEVEL -> BossBar.Color.GREEN;
            case WARN -> BossBar.Color.RED;
            case ACHIEVE -> BossBar.Color.PINK;
        };
    }

    // ------------------------------------------------------------------ bars

    private void title(PlayerHud h, int line, Component c) {
        h.bars.get(line).name(c);
        titleSends++;
    }

    /** Switches the set of persistent bars (glyph: six transparent title lines; text: info + boss). */
    private void setMode(PlayerHud h, PlayerHud.Mode mode) {
        if (h.mode == mode) return;
        for (BossBar b : h.bars) h.player.hideBossBar(b);
        h.bars.clear();
        h.bossBarShown = false;
        h.mode = mode;
        int n = switch (mode) {
            case NONE -> 0;
            case GLYPH -> h.bottomToasts ? GLYPH_BARS_COMPACT : GLYPH_BARS;
            case TEXT -> TEXT_BARS;
        };
        h.barSig = new long[n];
        java.util.Arrays.fill(h.barSig, Long.MIN_VALUE);
        for (int i = 0; i < n; i++) {
            h.bars.add(BossBar.bossBar(Component.empty(), 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS));
        }
        int shown = mode == PlayerHud.Mode.TEXT ? 1 : n;
        for (int i = 0; i < shown; i++) h.player.showBossBar(h.bars.get(i));
        h.barsShown = n > 0;
        if (shown > 0) barsShown(h);
    }

    /** Other modules' boss bars (party frames) were shown before ours; the listeners re-show them after ours. */
    public void onBarsShown(java.util.function.Consumer<Player> listener) {
        if (listener != null) barsShown.add(listener);
    }

    public void removeBarsListener(java.util.function.Consumer<Player> listener) {
        barsShown.remove(listener);
    }

    private void barsShown(PlayerHud h) {
        for (java.util.function.Consumer<Player> l : barsShown) {
            try {
                l.accept(h.player);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "HUD bar listener failed", ex);
            }
        }
    }

    private void reshowBars(PlayerHud h) {
        if (h.bars.isEmpty()) return;
        for (BossBar b : h.bars) h.player.hideBossBar(b);
        int shown = h.mode == PlayerHud.Mode.TEXT ? (h.bossBarShown ? 2 : 1) : h.bars.size();
        for (int i = 0; i < shown; i++) h.player.showBossBar(h.bars.get(i));
        barsShown(h);
    }

    // ------------------------------------------------------------------ sidebar tracker

    private void applyTracker(PlayerHud h, boolean show, boolean glyph) {
        h.trackerDirty = false;
        HudSettings st = settings(h);
        // the party section is independent of the quest-tracker hide setting (it has its own player toggle)
        List<Component> tracker = st.hideTracker ? List.of() : glyph && !h.overlayLines.isEmpty() ? h.overlayLines : h.trackerLines;
        boolean want = show && (!tracker.isEmpty() || !h.partyLines.isEmpty());
        if (!want) {
            removeBoard(h, true);
            return;
        }
        if (h.board == null || h.trackerGlyphTitle != glyph || h.board.maxWidth != cfg.trackerWidth) {
            removeBoard(h, true);
            Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
            teams.sync(main, boards());
            Scoreboard sb = Bukkit.getScoreboardManager().getNewScoreboard();
            teams.copyAll(main, sb);
            h.board = new TrackerBoard(sb, trackerTitle(h, glyph, tracker), TrackerBoard.MAX_LINES, cfg.trackerWidth);
            h.trackerGlyphTitle = glyph;
            h.player.setScoreboard(sb);
        }
        h.board.title(trackerTitle(h, glyph, tracker));
        h.board.lines(TrackerBoard.compose(tracker, h.partyLines, Messages.get("hud.tracker.party")), h.overlayLines);
    }

    private Component trackerTitle(PlayerHud h, boolean glyph, List<Component> tracker) {
        if (tracker.isEmpty()) return Messages.get("hud.tracker.party");
        if (tracker == h.overlayLines && h.overlayTitle != null) return h.overlayTitle;
        if (h.trackerTitle != null) return h.trackerTitle;
        Component icon = glyph && art.trackerIcon != null
                ? Component.textOfChildren(art.trackerIcon.component(), Component.space()) : Component.empty();   // a child space took the icon font: tofu box
        return Messages.get("hud.tracker.title", Text.ph("icon", icon));
    }

    private void removeBoard(PlayerHud h, boolean restore) {
        if (h.board == null) return;
        Scoreboard sb = h.board.board();
        h.board = null;
        if (restore && h.player.isOnline() && h.player.getScoreboard() == sb) {
            h.player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    private Collection<Scoreboard> boards() {
        List<Scoreboard> out = new ArrayList<>();
        for (PlayerHud h : players.values()) if (h.board != null) out.add(h.board.board());
        return out;
    }

    private void syncTeams() {
        Collection<Scoreboard> boards = boards();
        if (boards.isEmpty()) return;
        teams.sync(Bukkit.getScoreboardManager().getMainScoreboard(), boards);
    }

    // ------------------------------------------------------------------ stats

    public record Stats(int players, long frames, double avgMicros, double maxMicros, long actionBars, long titles,
                        int trackers, int bosses) {
    }

    public Stats stats() {
        int trackers = 0, bosses = 0;
        for (PlayerHud h : players.values()) {
            if (h.board != null) trackers++;
            bosses += h.bosses.size();
        }
        return new Stats(players.size(), frames, frames == 0 ? 0 : frameNanos / 1000.0 / frames, maxFrameNanos / 1000.0,
                actionBarSends, titleSends, trackers, bosses);
    }

    public void resetStats() {
        frames = 0;
        frameNanos = 0;
        maxFrameNanos = 0;
        actionBarSends = 0;
        titleSends = 0;
    }

    /** Per-player summary for the admin info command. */
    public List<String> describe(Player p) {
        PlayerHud h = players.get(p.getUniqueId());
        if (h == null) return List.of("no HUD state");
        List<String> out = new ArrayList<>();
        out.add("pack=" + h.pack + " mode=" + h.mode + " glyph=" + glyphAllowed(h) + " suppressed=" + h.suppressed + " blanked=" + h.blanked
                + " toasts=" + (h.bottomToasts ? "action-bar" : "top"));
        HudSettings st = settings(h);
        out.add("settings compact=" + st.compact + " hideTracker=" + st.hideTracker + " scale=" + st.scaleOrDefault()
                + " textMode=" + st.textMode);
        out.add("markers=" + h.markers.keySet() + " bosses=" + h.bosses.size() + " toasts=" + h.toasts.visible().size()
                + "+" + h.toasts.queued() + " tracker=" + h.trackerLines.size() + " party=" + h.partyLines.size() + " sends=" + h.sends);
        return out;
    }
}
