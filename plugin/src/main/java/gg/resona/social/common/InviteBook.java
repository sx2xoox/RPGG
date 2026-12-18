package gg.resona.social.common;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pending requests (party invites, join requests, trade requests, friend requests) from a sender to a target with an
 * expiry. One request per (sender, target) pair; sending again refreshes it. Main-thread only; pure (time is passed in).
 *
 * @param <K> participant key (player UUID)
 * @param <V> payload (e.g. party id)
 */
public final class InviteBook<K, V> {

    public record Invite<K, V>(K from, K to, V payload, long expiresAt) {
    }

    private record Pair<K>(K from, K to) {
    }

    private final Map<Pair<K>, Invite<K, V>> invites = new HashMap<>();

    /** Adds or refreshes a request; returns true when it is new (not a refresh of a live one). */
    public boolean put(K from, K to, V payload, long now, long ttlMillis) {
        Pair<K> key = new Pair<>(from, to);
        Invite<K, V> prev = invites.get(key);
        invites.put(key, new Invite<>(from, to, payload, now + Math.max(1, ttlMillis)));
        return prev == null || prev.expiresAt() <= now;
    }

    /** Removes and returns the live request from {@code from} to {@code to}, or null. */
    public Invite<K, V> take(K from, K to, long now) {
        Invite<K, V> i = invites.remove(new Pair<>(from, to));
        return i == null || i.expiresAt() <= now ? null : i;
    }

    /** The live request without removing it, or null. */
    public Invite<K, V> peek(K from, K to, long now) {
        Invite<K, V> i = invites.get(new Pair<>(from, to));
        return i == null || i.expiresAt() <= now ? null : i;
    }

    /** Live requests addressed to {@code to}, newest expiry last. */
    public List<Invite<K, V>> to(K to, long now) {
        List<Invite<K, V>> out = new ArrayList<>();
        for (Invite<K, V> i : invites.values()) if (Objects.equals(i.to(), to) && i.expiresAt() > now) out.add(i);
        out.sort((a, b) -> Long.compare(a.expiresAt(), b.expiresAt()));
        return out;
    }

    /** Live requests sent by {@code from}. */
    public List<Invite<K, V>> from(K from, long now) {
        List<Invite<K, V>> out = new ArrayList<>();
        for (Invite<K, V> i : invites.values()) if (Objects.equals(i.from(), from) && i.expiresAt() > now) out.add(i);
        return out;
    }

    /** The single live request addressed to {@code to}, or null when there are none or several. */
    public Invite<K, V> only(K to, long now) {
        List<Invite<K, V>> l = to(to, now);
        return l.size() == 1 ? l.getFirst() : null;
    }

    /** Removes every request sent by or addressed to {@code who}. */
    public void forget(K who) {
        invites.values().removeIf(i -> Objects.equals(i.from(), who) || Objects.equals(i.to(), who));
    }

    /** Removes requests whose payload matches. */
    public void forgetPayload(V payload) {
        invites.values().removeIf(i -> Objects.equals(i.payload(), payload));
    }

    /** Drops expired requests; returns them so callers can notify. */
    public List<Invite<K, V>> purge(long now) {
        List<Invite<K, V>> out = new ArrayList<>();
        for (Iterator<Invite<K, V>> it = invites.values().iterator(); it.hasNext(); ) {
            Invite<K, V> i = it.next();
            if (i.expiresAt() <= now) {
                out.add(i);
                it.remove();
            }
        }
        return out;
    }

    public int size() {
        return invites.size();
    }
}
