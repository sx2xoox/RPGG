package gg.resona.hud.dialogue;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.layout.HudLine;
import gg.resona.profile.PlayerSession;
import gg.resona.tutorial.TutorialService;
import gg.resona.ui.screen.ScreenService;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import gg.resona.zone.WaystoneService;
import io.papermc.paper.entity.LookAnchor;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * NPC conversations drawn as a HUD box over the live game view (docs/modules/hud_dialogue.md): one session per player,
 * keys instead of a cursor, movement locked while talking, the combat HUD blanked. Shows a {@link Scene}; callers use
 * {@link HudDialogues#present}, which falls back to the chest screen when this service cannot draw (no service, art
 * missing from the pack, {@code dialogue.mode: screen}). Main thread only, except {@link #isTalking} and the chat hold.
 */
public final class HudDialogueService {

    /** HUD blank reason while a box is open (the HUD frame re-applies it if it is ever lost, see HudRuntime). */
    public static final String HUD_REASON = "dialogue";

    public enum Result {
        /** The scene is on screen (HUD box or chat lines), or will be next tick. */
        SHOWN,
        /** This service cannot draw it: show the chest screen instead. */
        FALLBACK,
        /** Not now (combat, dead, another container open …); the caller should not show anything. */
        REFUSED
    }

    private static volatile HudDialogueService instance;

    private final ResonaPlugin plugin;
    private final Map<UUID, DialogueSession> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, long[]> recentlyClosed = new HashMap<>();
    private final Map<UUID, UUID> recentAnchor = new HashMap<>();
    private final HudLine line = new HudLine();
    private DialogueConfig cfg;
    private DialogueRenderer renderer;
    private String unavailable;
    private long tick;
    private volatile boolean debugOverride;

    public HudDialogueService(ResonaPlugin plugin, DialogueConfig cfg) {
        this.plugin = plugin;
        configure(cfg);
    }

    /** (Re)reads the config and checks the pack; closes every box when the HUD dialogue became unusable. */
    public void configure(DialogueConfig cfg) {
        this.cfg = cfg;
        String why;
        DialogueRenderer r = null;
        try {
            FontMetrics m = FontMetrics.bundled();
            why = DialogueGlyphs.unavailable(Glyphs::has, m);
            if (why == null) r = new DialogueRenderer(m.body(), m.heading(), DialogueHud::pixelWidth);
        } catch (RuntimeException ex) {
            why = "screen fonts unreadable: " + ex.getMessage();
        }
        this.unavailable = why;
        this.renderer = r;
        if (!cfg.enabled) closeAll("disabled");
        else if (r == null) closeAll("disabled");
    }

    public DialogueConfig config() {
        return cfg;
    }

    /** Why the HUD box cannot be drawn (art or line fonts missing), or null. Chat lines still work. */
    public @Nullable String unavailableReason() {
        return unavailable;
    }

    void activate() {
        instance = this;
    }

    void deactivate() {
        closeAll("unload");
        if (instance == this) instance = null;
    }

    // ------------------------------------------------------------------ static queries (guards in other modules)

    /**
     * True while the player has a HUD dialogue open (any thread). Interaction handlers that do not skip cancelled
     * events return early on this (docs/modules/hud_dialogue.md §7.3).
     */
    public static boolean isTalking(Player p) {
        HudDialogueService s = instance;
        return s != null && p != null && s.sessions.containsKey(p.getUniqueId());
    }

    /** True while the player's open HUD dialogue is anchored to {@code entity} (the NPC they are talking to). */
    public static boolean isTalkingTo(Player p, UUID entity) {
        HudDialogueService s = instance;
        if (s == null || p == null || entity == null) return false;
        DialogueSession ses = s.sessions.get(p.getUniqueId());
        return ses != null && entity.equals(ses.anchorEntity);
    }

    /** The active service, or null when the HUD module is off. */
    public static @Nullable HudDialogueService get() {
        return instance;
    }

    public boolean talking(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    DialogueSession session(Player p) {
        return sessions.get(p.getUniqueId());
    }

    Iterable<DialogueSession> sessions() {
        return sessions.values();
    }

    long now() {
        return tick;
    }

    // ------------------------------------------------------------------ show

    /** Shows a scene: replaces the open one (same box, no relock) or opens a new box. */
    public Result show(Player p, Scene scene) {
        if (p == null || !p.isOnline() || scene == null) return Result.REFUSED;
        DialogueSession cur = sessions.get(p.getUniqueId());
        if (cur != null) {
            replace(p, cur, scene);
            return Result.SHOWN;
        }
        if (!cfg.enabled) return Result.FALLBACK;
        DialogueSettings st = settings(p);
        if (st.modeOrDefault() == DialogueSettings.Mode.SCREEN) return Result.FALLBACK;
        boolean chat = st.modeOrDefault() == DialogueSettings.Mode.CHAT || !glyphHud(p);
        if (!chat && renderer == null) return Result.FALLBACK;
        String why = refusal(p, scene);
        if (why != null) {
            if (why.equals("combat")) Messages.send(p, "hud.dialogue.in_combat");
            debug(p, "refused " + why);
            return Result.REFUSED;
        }
        if (p.getOpenInventory().getType() != InventoryType.CRAFTING) {
            ScreenService screens = plugin.services().find(ScreenService.class).orElse(null);
            if (screens == null || screens.current(p) == null) return Result.REFUSED;
            // a RESONA screen is open (e.g. the tutorial guide's "start"): close it and open the box next tick
            screens.close(p);
            if (p.getOpenInventory().getType() != InventoryType.CRAFTING) p.closeInventory();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!p.isOnline() || sessions.containsKey(p.getUniqueId())) return;
                if (p.getOpenInventory().getType() != InventoryType.CRAFTING) return;
                if (refusal(p, scene) != null) return;
                open(p, scene, chat, st);
            });
            return Result.SHOWN;
        }
        open(p, scene, chat, st);
        return Result.SHOWN;
    }

    private String refusal(Player p, Scene scene) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isLoading()) return "loading";
        if (s.isDead() || p.isDead()) return "dead";
        if (s.inCombat()) return "combat";
        if (p.getGameMode() == GameMode.SPECTATOR) return "spectator";
        if (p.isInsideVehicle()) return "vehicle";
        if (p.isGliding()) return "glide";
        if (p.isFlying() && p.getGameMode() != GameMode.CREATIVE) return "flying";
        if (p.isUnderWater()) return "water";
        TutorialService tut = plugin.services().find(TutorialService.class).orElse(null);
        if (tut != null && tut.inCinematic(p)) return "cinematic";
        WaystoneService ws = plugin.services().find(WaystoneService.class).orElse(null);
        if (ws != null && ws.isTraveling(p)) return "traveling";
        long[] closed = recentlyClosed.get(p.getUniqueId());
        UUID lastAnchor = recentAnchor.get(p.getUniqueId());
        // only a click on the NPC (camera turn) is held back: it may be the click that just closed the box
        if (closed != null && scene.face() && scene.anchorEntity() != null && scene.anchorEntity().equals(lastAnchor)
                && tick - closed[0] < cfg.reopenCooldownTicks) {
            closed[0] = tick; // a held button keeps repeating the click: it must be let go first
            return "cooldown";
        }
        return null;
    }

    private void open(Player p, Scene scene, boolean chat, DialogueSettings st) {
        DialogueSession s = new DialogueSession(p.getUniqueId(), chat, st.holdChat, st.mouseHints, st.tickSound,
                cfg.timing(chat ? DialogueSettings.Speed.INSTANT : st.speed()), tick);
        s.anchorEntity = scene.anchorEntity();
        s.anchor = scene.anchor() != null ? scene.anchor() : p.getLocation();
        sessions.put(p.getUniqueId(), s);
        try {
            park(p, s);
            MovementLock.lock(MovementLock.of(p), cfg.lock);
            if (scene.face() && cfg.faceNpc) face(p, s);
            hud(p, true);
            setScene(p, s, scene, false);
            debug(p, "open chat=" + chat + " park=" + s.park + " orig=" + s.origSlot + " pages=" + s.pages.size()
                    + " choices=" + scene.choices().size());
            render(p, s, true);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "HUD dialogue: open failed for " + p.getName(), ex);
            close(p, "error");
        }
    }

    private void replace(Player p, DialogueSession s, Scene scene) {
        boolean instant = s.scene != null && s.scene.sameContent(scene);
        if (s.inPick) {
            s.replaced = true;
            s.closeAfterPick = false;
        }
        if (scene.anchorEntity() != null) {
            s.anchorEntity = scene.anchorEntity();
            s.anchor = scene.anchor();
        } else if (scene.anchor() != null && s.anchorEntity == null) {
            s.anchor = scene.anchor();
        }
        if (s.paused) {
            if (p.getOpenInventory().getType() != InventoryType.CRAFTING) {
                // back to the box while a feature screen is still up: the screen goes first
                ScreenService screens = plugin.services().find(ScreenService.class).orElse(null);
                if (screens != null) screens.close(p);
                if (p.getOpenInventory().getType() != InventoryType.CRAFTING) p.closeInventory();
            }
            s.paused = false;
            s.pausedIdle = 0;
            park(p, s);
            MovementLock.lock(MovementLock.of(p), cfg.lock);
        }
        setScene(p, s, scene, instant);
        render(p, s, true);
    }

    private void setScene(Player p, DialogueSession s, Scene scene, boolean instant) {
        s.scene = scene;
        s.generation++;
        boolean portrait = scene.hudPortrait() != null;
        FontMetrics.Face face = renderer != null ? renderer.body() : FontMetrics.bundled().body();
        List<List<TextLayout.Line>> pages = new ArrayList<>(DialoguePages.paginate(
                Span.of(scene.text(), Palette.TEXT), face, DialogueLayout.bodyWidth(portrait)));
        if (pages.size() == 1 && pages.getFirst().isEmpty() && scene.card() != null) pages.clear();
        s.cardPage = scene.card() != null;
        if (s.cardPage) pages.add(List.of());
        s.pages = pages;
        boolean[] locked = new boolean[scene.choices().size()];
        for (int i = 0; i < locked.length; i++) locked[i] = scene.choices().get(i).locked();
        s.flow = new DialogueFlow(s.text(), locked, scene.choices().isEmpty() && scene.onNext() != null, s.timing, scene.initial());
        s.flow.start(tick, instant || s.chat);
        s.viewSig = Long.MIN_VALUE;
        if (s.chat) ChatDialogue.show(p, s, this);
    }

    // ------------------------------------------------------------------ pause / close

    /**
     * A feature screen opens from the scene with a way back (shop, forge …): nothing is drawn, the lock and the held
     * slot are released, the HUD stays blanked. The next {@link #show} resumes the same box.
     */
    public void pause(Player p) {
        DialogueSession s = sessions.get(p.getUniqueId());
        if (s == null || s.paused) return;
        s.paused = true;
        s.pausedIdle = 0;
        s.flow.pause();
        if (!s.chat) p.sendActionBar(Component.empty());
        s.sent = null;
        release(p, s);
        debug(p, "paused");
    }

    /** Closes the player's box (no-op without one). */
    public void close(Player p, String reason) {
        DialogueSession s = sessions.remove(p.getUniqueId());
        if (s == null) return;
        s.closed = true;
        if (s.flow != null) s.flow.close();
        if (p.isOnline() && !s.chat) p.sendActionBar(Component.empty());
        try {
            release(p, s);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "HUD dialogue: release failed for " + p.getName(), ex);
        }
        hud(p, false);
        if (p.isOnline()) ChatHold.flush(p, s);
        recentlyClosed.put(p.getUniqueId(), new long[]{tick});
        if (s.anchorEntity != null) recentAnchor.put(p.getUniqueId(), s.anchorEntity);
        debug(p, "close reason=" + reason);
        if (!reason.equals("picked") && s.scene != null && s.scene.onClose() != null && p.isOnline()) {
            try {
                s.scene.onClose().accept(p);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "HUD dialogue: onClose failed", ex);
            }
        }
    }

    /** Closes the box only while it shows a scene of {@code owner}; inside a pick the close waits for the pick to end. */
    public void closeOwned(Player p, Object owner, String reason) {
        DialogueSession s = sessions.get(p.getUniqueId());
        if (s == null || owner == null || s.scene == null || s.scene.owner() != owner) return;
        if (s.inPick) {
            s.closeAfterPick = true;
            s.closeReason = reason;
            return;
        }
        close(p, reason);
    }

    public void closeAll(String reason) {
        for (UUID id : new ArrayList<>(sessions.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) close(p, reason);
            else sessions.remove(id);
        }
    }

    /** Lock off, held slot back, slot backup gone. */
    private void release(Player p, DialogueSession s) {
        MovementLock.unlock(MovementLock.of(p));
        PlayerInventory inv = p.getInventory();
        if (s.origSlot >= 0 && s.origSlot != s.park && inv.getHeldItemSlot() == s.park) inv.setHeldItemSlot(s.origSlot);
        p.getPersistentDataContainer().remove(MovementLock.SLOT_KEY);
    }

    private void park(Player p, DialogueSession s) {
        PlayerInventory inv = p.getInventory();
        int held = inv.getHeldItemSlot();
        s.origSlot = held;
        s.park = SlotInput.choosePark(held, cfg.parkSlots, slot -> empty(inv.getItem(slot)));
        s.slots = new SlotInput(s.park);
        p.getPersistentDataContainer().set(MovementLock.SLOT_KEY, PersistentDataType.INTEGER, held);
        if (s.park != held) inv.setHeldItemSlot(s.park);
    }

    private static boolean empty(ItemStack it) {
        return it == null || it.isEmpty();
    }

    private void hud(Player p, boolean blank) {
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        if (hud != null) hud.blank(p, HUD_REASON, blank);
    }

    private boolean glyphHud(Player p) {
        HudService hud = plugin.services().find(HudService.class).orElse(null);
        return hud == null || hud.usesGlyphHud(p);
    }

    /** The player's dialogue preferences (defaults without a session). Edit a {@link DialogueSettings#copy}. */
    public DialogueSettings settings(Player p) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null) return new DialogueSettings();
        try {
            return s.account().data().get(DialogueSettings.KEY);
        } catch (RuntimeException ex) {
            return new DialogueSettings();
        }
    }

    /** Stores the settings on the account (applies from the next conversation). */
    public void saveSettings(Player p, DialogueSettings st) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null) return;
        s.account().data().set(DialogueSettings.KEY, st.copy());
    }

    private void face(Player p, DialogueSession s) {
        Entity e = s.anchorEntity == null ? null : Bukkit.getEntity(s.anchorEntity);
        if (e == null || !e.getWorld().equals(p.getWorld())) return;
        Location eye = p.getEyeLocation();
        Location l = e.getLocation();
        Vector target = new Vector(l.getX(), l.getY() + 0.9, l.getZ());
        if (cfg.faceOffset != 0) {
            Vector d = target.clone().subtract(eye.toVector()).setY(0);
            if (d.lengthSquared() > 1e-6) {
                d.normalize();
                target.add(new Vector(-d.getZ(), 0, d.getX()).multiply(cfg.faceOffset));
            }
        }
        Vector to = target.clone().subtract(eye.toVector());
        if (to.lengthSquared() < 1e-6) return;
        Vector look = eye.getDirection();
        double angle = Math.toDegrees(look.angle(to));
        if (angle <= cfg.faceThresholdDeg) return;
        p.lookAt(target.getX(), target.getY(), target.getZ(), LookAnchor.EYES);
    }

    // ------------------------------------------------------------------ tick

    /** Every server tick. */
    public void tick() {
        tick++;
        for (DialogueSession s : new ArrayList<>(sessions.values())) {
            Player p = Bukkit.getPlayer(s.player);
            if (p == null || !p.isOnline()) {
                sessions.remove(s.player);
                continue;
            }
            try {
                tick(p, s);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "HUD dialogue tick failed for " + p.getName(), ex);
                close(p, "error");
            }
        }
    }

    private void tick(Player p, DialogueSession s) {
        if (s.paused) {
            if (p.getOpenInventory().getType() == InventoryType.CRAFTING) {
                if (++s.pausedIdle > 10) {
                    // the screen closed without calling back (closed by another plugin, switched away …)
                    Consumer<Player> r = s.scene.onResume();
                    if (r != null) dispatch(p, s, r, "paused_lost");
                    DialogueSession now = sessions.get(p.getUniqueId());
                    if (now == s && s.paused) close(p, "paused_lost");
                }
            } else {
                s.pausedIdle = 0;
            }
            return;
        }
        if ((tick - s.openedAt) % 20 == 0 && tooFar(p, s)) {
            Messages.send(p, "npc.dialogue.too_far");
            close(p, "distance");
            return;
        }
        DialogueFlow.Effect e = s.flow.tick(tick);
        if (e.sound() && s.tickSound && !s.chat) tickSound(p);
        switch (e.kind()) {
            case TIMEOUT -> {
                close(p, "timeout");
                return;
            }
            default -> render(p, s, false);
        }
    }

    private boolean tooFar(Player p, DialogueSession s) {
        Location at = null;
        if (s.anchorEntity != null) {
            Entity e = Bukkit.getEntity(s.anchorEntity);
            if (e != null && e.isValid()) at = e.getLocation();
        }
        if (at == null) at = s.anchor;
        if (at == null || at.getWorld() == null) return false;
        if (!at.getWorld().equals(p.getWorld())) return true;
        return at.distanceSquared(p.getLocation()) > cfg.maxDistance * cfg.maxDistance;
    }

    private void tickSound(Player p) {
        if (cfg.tickSound == null || cfg.tickSound.isBlank() || !Key.parseable(cfg.tickSound)) return;
        p.playSound(Sound.sound(Key.key(cfg.tickSound), Sound.Source.MASTER, cfg.tickVolume, cfg.tickPitch));
    }

    // ------------------------------------------------------------------ input (from DialogueInput)

    void confirm(Player p, DialogueSession s, DialogueFlow.Source src) {
        if (s.paused) return;
        DialogueFlow.Effect e = s.flow.confirm(src, tick);
        debug(p, "in=" + src + " state=" + s.flow.state() + " -> " + e.kind());
        apply(p, s, e);
    }

    void held(Player p, DialogueSession s, int slot) {
        if (s.paused) return;
        SlotInput.Decoded d = s.slots.decode(slot, tick);
        debug(p, "in=slot " + slot + " " + d.kind() + " " + d.value());
        switch (d.kind()) {
            case NUMBER -> {
                if (s.chat) {
                    // no highlight in chat: a number picks its row directly
                    if (s.flow.state() == DialogueFlow.State.CHOOSING && d.value() < s.flow.rows().size()) {
                        apply(p, s, s.flow.pickRow(d.value(), tick));
                    }
                    return;
                }
                apply(p, s, s.flow.number(d.value(), tick));
            }
            case WHEEL -> {
                if (!s.chat) apply(p, s, s.flow.wheel(d.value(), tick));
            }
            default -> {
            }
        }
    }

    /** Chat callback: confirm row {@code row} of the scene generation {@code gen}. */
    void chatPick(Player p, int gen, int row) {
        DialogueSession s = sessions.get(p.getUniqueId());
        if (s == null || s.generation != gen || s.paused) return;
        if (s.flow.state() != DialogueFlow.State.CHOOSING || row >= s.flow.rows().size()) return;
        apply(p, s, s.flow.pickRow(row, tick));
    }

    void chatNext(Player p, int gen) {
        DialogueSession s = sessions.get(p.getUniqueId());
        if (s == null || s.generation != gen || s.paused) return;
        apply(p, s, s.flow.confirm(DialogueFlow.Source.KEY, tick));
    }

    /** Shift pressed: leave (after the grace ticks). */
    void sneak(Player p, DialogueSession s) {
        // the grace counts from when the box opened, not from the last scene change inside it
        boolean may = tick - s.openedAt >= cfg.sneakGraceTicks;
        debug(p, "in=sneak mayLeave=" + may);
        if (!may) return;
        close(p, "sneak");
    }

    private void apply(Player p, DialogueSession s, DialogueFlow.Effect e) {
        switch (e.kind()) {
            case REDRAW -> {
                click(p, 1.6f);
                if (s.chat) ChatDialogue.answers(p, s, this);
                else render(p, s, true);
            }
            case PICK -> {
                click(p, 1.3f);
                Scene.Choice c = s.scene.choices().get(e.index());
                dispatch(p, s, c.onPick(), "picked");
            }
            case LOCKED -> p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.8f));
            case NEXT -> {
                click(p, 1.5f);
                Consumer<Player> n = s.scene.onNext();
                if (n != null) dispatch(p, s, n, "picked");
                else close(p, "end");
            }
            case END -> close(p, "end");
            case TIMEOUT -> close(p, "timeout");
            default -> {
            }
        }
    }

    /**
     * Runs a pick (or continue / resume) handler. The box stays when the handler shows another scene or pauses for a
     * feature screen; otherwise it closes once the handler returns ({@code reason}).
     */
    private void dispatch(Player p, DialogueSession s, Consumer<Player> handler, String reason) {
        s.inPick = true;
        s.replaced = false;
        s.closeAfterPick = false;
        try {
            handler.accept(p);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "HUD dialogue: choice handler failed", ex);
            s.inPick = false;
            close(p, "error");
            return;
        } finally {
            s.inPick = false;
        }
        if (sessions.get(p.getUniqueId()) != s) return;
        if (s.paused && !s.closeAfterPick) return;
        if (!s.replaced || s.closeAfterPick) close(p, s.closeAfterPick && s.closeReason != null ? s.closeReason : reason);
    }

    /** A container opened while talking: a paused box keeps waiting, otherwise the box closes. */
    void inventoryOpened(Player p, DialogueSession s) {
        if (s.paused) return;
        if (s.inPick) {
            s.closeAfterPick = true;
            s.closeReason = "screen";
            return;
        }
        close(p, "screen");
    }

    private static void click(Player p, float pitch) {
        p.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.MASTER, 0.25f, pitch));
    }

    // ------------------------------------------------------------------ render

    private void render(Player p, DialogueSession s, boolean force) {
        if (s.chat || s.paused || renderer == null) return;
        int phase = (int) ((tick / DialogueLayout.ARROW_PERIOD) % 2);
        long sig = ((((long) s.generation * 31 + s.flow.state().ordinal()) * 31 + s.flow.page()) * 1009 + s.flow.shown()) * 31
                + s.flow.selectedRow() * 7L + s.flow.rows().hashCode() * 13L + phase;
        if (force || sig != s.viewSig || s.sent == null) {
            s.viewSig = sig;
            s.sent = DialogueHud.component(renderer, line, s, phase);
            send(p, s);
        } else if (tick - s.sentAt >= cfg.keepaliveTicks) {
            send(p, s);
        }
    }

    private void send(Player p, DialogueSession s) {
        p.sendActionBar(s.sent);
        s.sentAt = tick;
    }

    // ------------------------------------------------------------------ admin

    /** Ends the box and forces the movement lock off (admin command). */
    public void unlock(Player p) {
        close(p, "admin");
        MovementLock.forceUnlock(MovementLock.of(p));
    }

    /** One line per open box (admin info). */
    public List<String> describe() {
        List<String> out = new ArrayList<>();
        for (DialogueSession s : sessions.values()) {
            Player p = Bukkit.getPlayer(s.player);
            out.add((p == null ? s.player.toString() : p.getName()) + " state=" + (s.flow == null ? "-" : s.flow.state())
                    + " page=" + (s.flow == null ? 0 : s.flow.page() + 1) + "/" + s.pages.size() + " chat=" + s.chat
                    + " paused=" + s.paused + " park=" + s.park + " orig=" + s.origSlot
                    + " speaker=" + (s.scene == null ? "-" : Text.plain(s.scene.speaker())));
        }
        return out;
    }

    /** Turns the debug log on or off until the next restart ({@code /rpgdialogue debug}); config {@code debug} also turns it on. */
    public void debugLog(boolean on) {
        debugOverride = on;
    }

    void debug(Player p, String msg) {
        if (cfg.debug || debugOverride) {
            plugin.getLogger().info("[hud-dialogue] " + p.getName() + " " + msg);
        }
    }
}
