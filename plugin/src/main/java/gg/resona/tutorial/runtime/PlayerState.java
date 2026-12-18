package gg.resona.tutorial.runtime;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

import java.util.UUID;

/** Runtime state of one online player with a loaded character (never persisted). */
final class PlayerState {

    final UUID uuid;
    final long characterId;
    /** Objective line at the top (white progress bar: transparent with the pack, only the title shows). */
    final BossBar bar = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.WHITE, BossBar.Overlay.PROGRESS);
    boolean barShown;
    long barSig = Long.MIN_VALUE;
    Location target;
    String markerSig;
    Cinematic cinematic;
    long lastActivity = System.currentTimeMillis();
    long lastReminder;
    int reminders;
    boolean leftTownWarned;
    boolean yardFullWarned;
    long lastDodgeHint;
    /** Told that the drill construct cannot be killed (once per step). */
    boolean mendTold;
    /** Clicked in the own inventory since it was opened (inventory tip on close). */
    boolean inventoryClicked;
    /** Died; the death tip waits for the respawn. */
    boolean deathTipPending;
    /** Character load finished (arrival delay over). */
    boolean arrived;

    PlayerState(UUID uuid, long characterId) {
        this.uuid = uuid;
        this.characterId = characterId;
    }

    void stepChanged(long now) {
        lastActivity = now;
        lastReminder = 0;
        reminders = 0;
        leftTownWarned = false;
        yardFullWarned = false;
        mendTold = false;
        barSig = Long.MIN_VALUE;
        markerSig = null;
    }
}
