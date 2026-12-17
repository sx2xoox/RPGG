package gg.resona.combat;

/**
 * Per-account combat presentation settings ({@code combat.settings}). The UI module exposes these in
 * the settings menu; changes apply immediately.
 */
public final class CombatSettings {
    /** Floating damage/heal numbers for hits you deal or receive. */
    public boolean damageNumbers = true;
    /** Heartbeat sound and red screen tint below the low-health threshold. */
    public boolean lowHealthEffects = true;
}
