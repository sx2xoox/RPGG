package gg.resona.economy.shop;

import gg.resona.core.economy.Currency;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** An amount per currency (immutable). Zero amounts are dropped. */
public record Price(Map<Currency, Long> amounts) {

    public static final Price FREE = new Price(Map.of());

    public Price {
        EnumMap<Currency, Long> m = new EnumMap<>(Currency.class);
        amounts.forEach((c, v) -> {
            if (v != null && v > 0) m.put(c, v);
        });
        amounts = Collections.unmodifiableMap(m);
    }

    public static Price of(Currency c, long amount) {
        return new Price(Map.of(c, amount));
    }

    public boolean isFree() {
        return amounts.isEmpty();
    }

    public long get(Currency c) {
        return amounts.getOrDefault(c, 0L);
    }

    /** {@code this × n}; throws on overflow. */
    public Price times(long n) {
        EnumMap<Currency, Long> m = new EnumMap<>(Currency.class);
        amounts.forEach((c, v) -> m.put(c, Math.multiplyExact(v, n)));
        return new Price(m);
    }

    /** {@code this + other}; throws on overflow. */
    public Price plus(Price other) {
        EnumMap<Currency, Long> m = new EnumMap<>(Currency.class);
        m.putAll(amounts);
        other.amounts.forEach((c, v) -> m.merge(c, v, Math::addExact));
        return new Price(m);
    }
}
