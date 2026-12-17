package gg.resona.core.economy;

import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;

import java.util.logging.Logger;

/**
 * Character wallet. Every currency change in the game goes through this service (main thread).
 * Amounts are validated (non-negative, overflow-safe); withdrawals are all-or-nothing.
 * Large transactions are logged to the plugin logger for audit.
 */
public final class WalletService {

    public static final DataKey<WalletData> WALLET = DataKey.character("core.wallet", WalletData.class, WalletData::new);
    public static final long MAX_BALANCE = 1_000_000_000_000L;
    private static final long AUDIT_THRESHOLD = 1_000_000L;

    private final Logger log;

    public WalletService(Logger log) {
        this.log = log;
    }

    public long balance(PlayerSession s, Currency c) {
        if (!s.hasCharacter()) return 0;
        return s.character().peek(WALLET).balances.getOrDefault(c, 0L);
    }

    public boolean has(PlayerSession s, Currency c, long amount) {
        return amount <= 0 || balance(s, c) >= amount;
    }

    /** Adds currency. {@code reason} is a short machine id for audit logs (e.g. "loot", "quest:q_id"). */
    public void deposit(PlayerSession s, Currency c, long amount, String reason) {
        if (amount <= 0 || !s.hasCharacter()) return;
        WalletData w = s.character().get(WALLET);
        long cur = w.balances.getOrDefault(c, 0L);
        long next = Math.min(MAX_BALANCE, cur + amount);
        w.balances.put(c, next);
        w.earned.merge(c, amount, Long::sum);
        if (amount >= AUDIT_THRESHOLD) log.info("[audit] +" + amount + " " + c.id() + " " + s.player().getName() + " (" + reason + ")");
        RpgActivityEvent.fire(s.player(), Activity.CURRENCY_EARN, c.id(), amount, java.util.Map.of("reason", reason));
    }

    /** Removes currency if the full amount is available. Returns false (and changes nothing) otherwise. */
    public boolean withdraw(PlayerSession s, Currency c, long amount, String reason) {
        if (amount < 0 || !s.hasCharacter()) return false;
        if (amount == 0) return true;
        WalletData w = s.character().get(WALLET);
        long cur = w.balances.getOrDefault(c, 0L);
        if (cur < amount) return false;
        w.balances.put(c, cur - amount);
        if (amount >= AUDIT_THRESHOLD) log.info("[audit] -" + amount + " " + c.id() + " " + s.player().getName() + " (" + reason + ")");
        RpgActivityEvent.fire(s.player(), Activity.CURRENCY_SPEND, c.id(), amount, java.util.Map.of("reason", reason));
        return true;
    }
}
