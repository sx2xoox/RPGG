package gg.resona.tutorial.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.hud.HudService;
import gg.resona.hud.dialogue.MovementLock;
import gg.resona.tutorial.TutorialConfig;
import gg.resona.zone.ZoneService;
import io.papermc.paper.entity.LookAnchor;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.List;

/**
 * The intro: three titled scenes with a fixed, slowly panning camera. The player stays where they are (no spectator
 * mode, no teleport): walking and jumping are frozen with the HUD dialogue's movement lock (walk speed 0 with a PDC
 * backup restored on join, see {@link #freeze}), which keeps the camera FOV still. Sneaking skips the rest.
 */
final class Cinematic {

    static final NamespacedKey FREEZE_SPEED = Keys.of("tutorial_freeze_speed");
    static final NamespacedKey FREEZE_JUMP = Keys.of("tutorial_freeze_jump");
    private static final String SUPPRESS = "tutorial_intro";

    interface Done {
        void finished(Player player, boolean skipped);
    }

    private final ResonaPlugin plugin;
    private final Player player;
    private final List<TutorialConfig.Scene> scenes;
    private final ZoneService zones;
    private final HudService hud;
    private final int minTicksBeforeSkip;
    private final Done done;
    private BukkitTask task;
    private int scene = -1;
    private int sceneTick;
    private Location from;
    private Location to;
    private boolean over;

    Cinematic(ResonaPlugin plugin, Player player, List<TutorialConfig.Scene> scenes, ZoneService zones, HudService hud,
              int minTicksBeforeSkip, Done done) {
        this.plugin = plugin;
        this.player = player;
        this.scenes = scenes;
        this.zones = zones;
        this.hud = hud;
        this.minTicksBeforeSkip = minTicksBeforeSkip;
        this.done = done;
    }

    void start() {
        freeze(player, true);
        if (hud != null) hud.suppress(player, SUPPRESS, true);
        nextScene();
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    boolean running() {
        return !over;
    }

    /** Sneak: moves on to the next scene, or ends after the last (ignored in a scene's first moments). */
    boolean trySkip() {
        if (over || sceneTick < minTicksBeforeSkip) return false;
        if (scene + 1 >= scenes.size()) end(true, true);
        else nextScene();
        return true;
    }

    /** Ends without the callback (character unload, plugin disable). */
    void abort() {
        if (!over) end(false, false);
    }

    private void tick() {
        if (over) return;
        if (!player.isOnline()) {
            abort();
            return;
        }
        sceneTick++;
        TutorialConfig.Scene s = scenes.get(scene);
        if (to != null && (sceneTick & 1) == 0) {
            double t = Math.min(1.0, sceneTick / (double) Math.max(1, s.ticks() - 10));
            double e = t * t * (3 - 2 * t);
            Location a = from == null ? to : from;
            player.lookAt(a.getX() + (to.getX() - a.getX()) * e, a.getY() + (to.getY() - a.getY()) * e,
                    a.getZ() + (to.getZ() - a.getZ()) * e, LookAnchor.EYES);
        }
        if (sceneTick % 40 == 20 && sceneTick >= minTicksBeforeSkip) {
            player.sendActionBar(Messages.get("tutorial.intro.skip_hint"));
        }
        if (sceneTick >= s.ticks()) {
            if (scene + 1 >= scenes.size()) {
                end(false, true);
            } else {
                nextScene();
            }
        }
    }

    private void nextScene() {
        scene++;
        sceneTick = 0;
        TutorialConfig.Scene s = scenes.get(scene);
        to = anchor(s.look(), s.lookHeight());
        from = s.panFrom().isEmpty() ? null : anchor(s.panFrom(), s.lookHeight());
        int stay = Math.max(20, s.ticks() - 35);
        player.showTitle(Title.title(Messages.get("tutorial.intro." + s.id() + ".title"),
                Messages.get("tutorial.intro." + s.id() + ".subtitle"),
                Title.Times.times(Duration.ofMillis(750), Duration.ofMillis(stay * 50L), Duration.ofMillis(1000))));
        player.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, Sound.Source.MASTER, 0.6f,
                scene == 0 ? 0.7f : scene == 1 ? 0.85f : 1.0f));
        // the deckhand's line for the scene: the "page" of the intro, kept in chat so it can be read again
        String voice = "tutorial.voice.intro." + s.id();
        if (Messages.has(voice)) {
            player.sendMessage(Messages.get("tutorial.intro.line", Text.ph("speaker", Messages.get("tutorial.voice.offer.speaker")),
                    Text.ph("text", Messages.get(voice))));
        }
    }

    private Location anchor(String name, double height) {
        if (zones == null || name == null || name.isEmpty()) return null;
        Location l = zones.anchor(name).orElse(null);
        if (l == null || l.getWorld() != player.getWorld()) return null;
        return l.clone().add(0, height, 0);
    }

    private void end(boolean skipped, boolean notify) {
        over = true;
        if (task != null) task.cancel();
        task = null;
        if (player.isOnline()) {
            freeze(player, false);
            player.clearTitle();
            player.sendActionBar(net.kyori.adventure.text.Component.empty());
        }
        if (hud != null) hud.suppress(player, SUPPRESS, false);
        if (notify) done.finished(player, skipped);
    }

    /**
     * Freezes or releases walking and jumping. Uses the HUD dialogue's lock (docs/modules/hud_dialogue.md §8): walk
     * speed 0 with the old walk speed and {@code MOVEMENT_SPEED} base backed up in the player's PDC first, plus a
     * transient jump modifier. A movement-speed attribute modifier (the old freeze) zooms the camera with the default
     * FOV effect on; walk speed 0 does not. The core join cleanup ({@code MovementLock.joinCleanup}) restores the
     * backup after a crash or disconnect. Releasing is safe when nothing is applied; it also drops the modifiers the
     * old freeze left on players from before this change.
     */
    static void freeze(Player p, boolean on) {
        AttributeInstance speed = p.getAttribute(Attribute.MOVEMENT_SPEED);
        AttributeInstance jump = p.getAttribute(Attribute.JUMP_STRENGTH);
        if (speed != null) speed.removeModifier(FREEZE_SPEED);
        if (jump != null) jump.removeModifier(FREEZE_JUMP);
        if (on) MovementLock.lock(MovementLock.of(p), MovementLock.Mode.WALK);
        else MovementLock.unlock(MovementLock.of(p));
    }
}
