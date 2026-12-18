package gg.resona.ui.data;

/**
 * Account data {@code ui.presence}: when the account was last seen online (the core account row's last-login column
 * is overwritten at every login, so the previous visit is kept here for the welcome-back panel).
 */
public final class UiPresence {
    /** Epoch millis of the last logout (or of the last login when the server stopped uncleanly); 0 = never. */
    public long lastSeen;
}
