package gg.resona.social.chat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

/**
 * Per-player chat flood protection: a token bucket for all chat, a cooldown per server-wide channel, the repeat filter
 * and strikes. Each refused message is a strike; {@code strikeLimit} strikes within {@code strikeWindowMs} trigger an
 * automatic mute ({@link Verdict#AUTO_MUTE}). Thread-safe (async chat thread and main-thread commands).
 * Pure apart from synchronization; unit-tested.
 */
public final class ChatGuard {

    public enum Verdict { OK, TOO_FAST, COOLDOWN, REPEAT, AUTO_MUTE }

    /** Verdict plus the wait in milliseconds for TOO_FAST / COOLDOWN. */
    public record Check(Verdict verdict, long waitMs) {
        public boolean ok() {
            return verdict == Verdict.OK;
        }
    }

    public record Settings(int burst, long refillMs, Map<ChatChannel, Long> cooldownMs, int repeatHistory, long repeatWindowMs,
                           int strikeLimit, long strikeWindowMs) {
        public Settings {
            cooldownMs = cooldownMs.isEmpty() ? new EnumMap<>(ChatChannel.class) : new EnumMap<>(cooldownMs);
        }
    }

    private final Settings settings;
    private final RateLimiter bucket;
    private final RepeatFilter repeats;
    private final EnumMap<ChatChannel, Long> lastByChannel = new EnumMap<>(ChatChannel.class);
    private final Deque<Long> strikes = new ArrayDeque<>();

    public ChatGuard(Settings settings) {
        this.settings = settings;
        this.bucket = new RateLimiter(settings.burst(), settings.refillMs());
        this.repeats = new RepeatFilter(settings.repeatHistory(), settings.repeatWindowMs());
    }

    public synchronized Check check(ChatChannel channel, String message, long now) {
        Long cd = settings.cooldownMs().get(channel);
        if (cd != null && cd > 0) {
            Long last = lastByChannel.get(channel);
            if (last != null && now - last < cd) return strike(Verdict.COOLDOWN, cd - (now - last), now);
        }
        long wait = bucket.waitMs(now);
        if (wait > 0) return strike(Verdict.TOO_FAST, wait, now);
        if (repeats.repeated(message, now)) return strike(Verdict.REPEAT, 0, now);
        bucket.tryAcquire(now);
        if (cd != null && cd > 0) lastByChannel.put(channel, now);
        return new Check(Verdict.OK, 0);
    }

    private Check strike(Verdict v, long wait, long now) {
        strikes.addLast(now);
        while (!strikes.isEmpty() && now - strikes.peekFirst() > settings.strikeWindowMs()) strikes.removeFirst();
        if (settings.strikeLimit() > 0 && strikes.size() >= settings.strikeLimit()) {
            strikes.clear();
            return new Check(Verdict.AUTO_MUTE, 0);
        }
        return new Check(v, wait);
    }
}
