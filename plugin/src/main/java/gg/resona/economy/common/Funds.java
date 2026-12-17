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

    /** Room left below the wallet cap. */
    public static long room(WalletService wallet, PlayerSession s, Currency c) {
        return Math.max(0, WalletService.MAX_BALANCE - wallet.balance(s, c));
    }
}
