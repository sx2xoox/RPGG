package gg.resona.economy.common;

import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletData;
import gg.resona.core.economy.WalletService;
import gg.resona.profile.PlayerSession;

/**
 * Moves currency back into a wallet without counting it as earned: refunds of failed operations and withdrawals from
 * the player's own vault. {@link WalletService#deposit} would fire {@code CURRENCY_EARN} and raise lifetime earnings,
 * which a deposit / withdraw loop could farm.
 */
public final class Funds {

    private Funds() {
    }

    /** Adds {@code amount} (capped at {@link WalletService#MAX_BALANCE}); returns what did not fit. */
    public static long restore(PlayerSession s, Currency c, long amount) {
        if (amount <= 0 || !s.hasCharacter()) return amount;
        WalletData w = s.character().get(WalletService.WALLET);
        long cur = w.balances.getOrDefault(c, 0L);
        long room = WalletService.MAX_BALANCE - cur;
        long add = Math.min(room, amount);
        w.balances.put(c, cur + add);
        return amount - add;
    }

    /**
     * Removes {@code amount} without counting it as spent (no {@code CURRENCY_SPEND}): gold moving into the player's own
     * vault. All or nothing; false when the balance is short.
     */
    public static boolean take(PlayerSession s, Currency c, long amount) {
        if (amount < 0 || !s.hasCharacter()) return false;
        if (amount == 0) return true;
        WalletData w = s.character().get(WalletService.WALLET);
        long cur = w.balances.getOrDefault(c, 0L);
        if (cur < amount) return false;
        w.balances.put(c, cur - amount);
        return true;
    }

    /**
     * Lowers lifetime earnings (never below zero). Used when a vendor sale is reversed by a buyback, so selling and
     * buying back the same item cannot inflate the earned statistic.
     */
    public static void unearn(PlayerSession s, Currency c, long amount) {
        if (amount <= 0 || !s.hasCharacter()) return;
        WalletData w = s.character().get(WalletService.WALLET);
        long cur = w.earned.getOrDefault(c, 0L);
        w.earned.put(c, Math.max(0, cur - amount));
    }

    /** Raises lifetime earnings without firing {@code CURRENCY_EARN} (re-selling a bought-back item). */
    public static void reearn(PlayerSession s, Currency c, long amount) {
        if (amount <= 0 || !s.hasCharacter()) return;
        s.character().get(WalletService.WALLET).earned.merge(c, amount, Long::sum);
    }

    /** Room left below the wallet cap. */
    public static long room(WalletService wallet, PlayerSession s, Currency c) {
        return Math.max(0, WalletService.MAX_BALANCE - wallet.balance(s, c));
    }
}
