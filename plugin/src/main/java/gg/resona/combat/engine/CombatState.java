package gg.resona.combat.engine;

import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

import java.util.UUID;

/**
 * Runtime combat state of one player character, stored as a session attachment (so it is dropped on
 * character switch). Main-thread only.
 */
public final class CombatState {

    public static final PlayerSession.Attachment<CombatState> KEY = new PlayerSession.Attachment<>("combat.state", CombatState.class);

    public PlayerCombatant combatant;

    // Last damage taken, for death messages.
    public Component lastAttackerName;
    public String lastAttackerType;
    public String lastCause;
    public long lastHitAt;

    // Melee charge captured right before vanilla resets it.
    public float lastCharge = 1f;
    public int lastChargeTick = Integer.MIN_VALUE;
    public UUID lastMeleeTarget;
    public int lastMeleeTick = Integer.MIN_VALUE;

    public long protectedUntil;
    public boolean pendingKill;
    public Location deathLocation;

    // Low-health feedback.
    public boolean tintActive;
    public double tintApplied;
    public int heartbeatIn;
    public int tintRefreshIn;
}
