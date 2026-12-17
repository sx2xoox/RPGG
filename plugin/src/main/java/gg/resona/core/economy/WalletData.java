package gg.resona.core.economy;

import java.util.EnumMap;
import java.util.Map;

/** {@code core.wallet} character data. */
public final class WalletData {
    public Map<Currency, Long> balances = new EnumMap<>(Currency.class);
    /** Lifetime earned per currency (statistics, achievements). */
    public Map<Currency, Long> earned = new EnumMap<>(Currency.class);
}
