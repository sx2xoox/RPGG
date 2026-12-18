package gg.resona.hud.dialogue;

import org.bukkit.entity.Player;

/**
 * Entry point for code that shows NPC talk (npc, quest, tutorial modules). Uses the HUD box when it can and the chest
 * {@link gg.resona.ui.screen.DialogueScreen} otherwise, so callers never need to know whether the HUD module, the art
 * or the player's pack is there. Main thread.
 */
public final class HudDialogues {

    private HudDialogues() {
    }

    /** Shows the scene: HUD box, chat lines, or the chest screen. */
    public static void present(Player p, Scene scene) {
        HudDialogueService svc = HudDialogueService.get();
        HudDialogueService.Result r = svc == null ? HudDialogueService.Result.FALLBACK : svc.show(p, scene);
        switch (r) {
            case FALLBACK -> scene.toScreen(p).show();
            case REFUSED -> {
                if (scene.onRefuse() != null) scene.onRefuse().accept(p);
            }
            default -> {
            }
        }
    }

    /**
     * Shows the scene in the HUD box or chat; where neither can draw, runs {@code fallback} instead of the chest
     * dialogue screen (a caller whose chest form is another screen, e.g. a confirm screen).
     */
    public static void present(Player p, Scene scene, Runnable fallback) {
        HudDialogueService svc = HudDialogueService.get();
        HudDialogueService.Result r = svc == null ? HudDialogueService.Result.FALLBACK : svc.show(p, scene);
        switch (r) {
            case FALLBACK -> fallback.run();
            case REFUSED -> {
                if (scene.onRefuse() != null) scene.onRefuse().accept(p);
            }
            default -> {
            }
        }
    }

    /** True while the player has a HUD box (or chat dialogue) open. */
    public static boolean talking(Player p) {
        return HudDialogueService.isTalking(p);
    }

    /** True while the player's HUD box talks with this NPC entity (head tracking prefers that player). */
    public static boolean talkingTo(Player p, java.util.UUID entity) {
        return HudDialogueService.isTalkingTo(p, entity);
    }

    /** A feature screen with a way back opens from the conversation: the box waits (see {@link HudDialogueService#pause}). */
    public static void pause(Player p) {
        HudDialogueService svc = HudDialogueService.get();
        if (svc != null) svc.pause(p);
    }

    /** Closes the player's box now (e.g. before a screen without a way back opens). */
    public static void close(Player p, String reason) {
        HudDialogueService svc = HudDialogueService.get();
        if (svc != null) svc.close(p, reason);
    }

    /** Closes the box only while it shows a scene of {@code owner}. */
    public static void closeOwned(Player p, Object owner, String reason) {
        HudDialogueService svc = HudDialogueService.get();
        if (svc != null) svc.closeOwned(p, owner, reason);
    }
}
