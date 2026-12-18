package gg.resona.social.common;

import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletData;
import gg.resona.core.economy.WalletService;
import gg.resona.profile.PlayerSession;

/**
 * Gold moving between players and the guild treasury. These are transfers, not income or spending: they do not fire
 * {@code CURRENCY_EARN}/{@code CURRENCY_SPEND} and do not change lifetime earnings, so trading gold back and forth or
 * cycling it through a treasury cannot farm quest, achievement or season progress.
 */
public final class Funds {

    private Funds() {
    }

    public static long balance(PlayerSession s) {
        if (!s.hasCharacter()) return 0;
        return s.character().peek(WalletService.WALLET).balances.getOrDefault(Currency.GOLD, 0L);
    }

    /** Room below the wallet cap. */
    public static long room(PlayerSession s) {
        return Math.max(0, WalletService.MAX_BALANCE - balance(s));
    }

    /** Removes gold, all or nothing. */
    public static boolean take(PlayerSession s, long amount) {
        if (amount < 0 || !s.hasCharacter()) return false;
        if (amount == 0) return true;
        WalletData w = s.character().get(WalletService.WALLET);
        long cur = w.balances.getOrDefault(Currency.GOLD, 0L);
        if (cur < amount) return false;
        w.balances.put(Currency.GOLD, cur - amount);
        return true;
    }

    /** Adds gold up to the cap; returns what did not fit. */
    public static long give(PlayerSession s, long amount) {
        if (amount <= 0 || !s.hasCharacter()) return Math.max(0, amount);
        WalletData w = s.character().get(WalletService.WALLET);
        long cur = w.balances.getOrDefault(Currency.GOLD, 0L);
        long add = Math.min(WalletService.MAX_BALANCE - cur, amount);
        w.balances.put(Currency.GOLD, cur + add);
        return amount - add;
    }
}
