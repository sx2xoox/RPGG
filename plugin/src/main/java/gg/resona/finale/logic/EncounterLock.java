package gg.resona.finale.logic;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * One fight on the spire at a time. While a fight runs only its participants (everyone on the stage when it started)
 * may be up there; players who arrive are turned back and queued. When the stage frees up the first queued player still
 * waiting gets a short reservation so a fresh arrival cannot jump the line. Pure state, main thread, ticks are server
 * ticks.
 */
public final class EncounterLock {

    public enum State {IDLE, ACTIVE, COOLDOWN}

    /** How long the head of the queue has the stage to themselves. */
    public static final long RESERVE_TICKS = 90 * 20L;

    private State state = State.IDLE;
    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Deque<UUID> queue = new ArrayDeque<>();
    private long cooldownUntil;
    private UUID reserved;
    private long reservedUntil;

    public State state() {
        return state;
    }

    public Set<UUID> participants() {
        return Set.copyOf(participants);
    }

    public boolean isParticipant(UUID id) {
        return state == State.ACTIVE && participants.contains(id);
    }

    public UUID reserved(long now) {
        return reserved != null && now < reservedUntil ? reserved : null;
    }

    /** Whether {@code who} may start a fight now. */
    public boolean canStart(UUID who, long now) {
        if (state != State.IDLE) return false;
        UUID r = reserved(now);
        return r == null || r.equals(who);
    }

    /** Starts a fight; false when one cannot start now (state, reservation, nobody named). */
    public boolean start(UUID starter, Collection<UUID> onStage, long now) {
        if (!canStart(starter, now)) return false;
        participants.clear();
        participants.add(starter);
        participants.addAll(onStage);
        queue.removeAll(participants);
        reserved = null;
        state = State.ACTIVE;
        return true;
    }

    /**
     * Queues a player turned back from a running fight. Returns the 1-based place in line, or 0 when they are a
     * participant (they may come back in) or no fight is running.
     */
    public int enqueue(UUID id) {
        if (state != State.ACTIVE || participants.contains(id)) return 0;
        if (!queue.contains(id)) queue.addLast(id);
        int i = 1;
        for (UUID q : queue) {
            if (q.equals(id)) return i;
            i++;
        }
        return 0;
    }

    public void leaveQueue(UUID id) {
        queue.remove(id);
        if (id.equals(reserved)) reserved = null;
    }

    public int queued() {
        return queue.size();
    }

    /** The fight ended (won, wiped, aborted): the stage reopens after {@code cooldownTicks}. */
    public void finish(long now, long cooldownTicks) {
        if (state != State.ACTIVE) return;
        participants.clear();
        state = State.COOLDOWN;
        cooldownUntil = now + Math.max(0, cooldownTicks);
    }

    /**
     * Advances the cooldown and the reservation. Returns the player who has just been given the stage (they should
     * be told), or null. {@code waiting} filters queued players who are gone (offline, no character).
     */
    public UUID tick(long now, Predicate<UUID> waiting) {
        if (state == State.COOLDOWN && now >= cooldownUntil) state = State.IDLE;
        if (state != State.IDLE) return null;
        if (reserved != null && now < reservedUntil) return null;
        reserved = null;
        while (!queue.isEmpty()) {
            UUID next = queue.pollFirst();
            if (waiting.test(next)) {
                reserved = next;
                reservedUntil = now + RESERVE_TICKS;
                return next;
            }
        }
        return null;
    }
}
