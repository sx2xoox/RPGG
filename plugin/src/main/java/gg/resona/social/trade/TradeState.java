package gg.resona.social.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * The 1:1 trade state machine. Pure (time passed in); unit-tested.
 *
 * <pre>
 *  OPEN ──both confirmed──▶ COUNTDOWN ──countdown elapsed──▶ (due) ──swap ok──▶ COMPLETE
 *    ▲                          │
 *    └──── any offer change ────┘   (both confirmations cleared, countdown aborted)
 *  any state ──cancel──▶ CANCELLED
 * </pre>
 *
 * <ul>
 *   <li>Any change to either offer (item added or removed, gold changed) clears both confirmations, stops a running
 *       countdown and starts the change lock: nobody can confirm for {@code changeLockMs} after the latest change, so an
 *       offer cannot be swapped out right under the other player's click.</li>
 *   <li>Changes are refused once the trade is complete or cancelled.</li>
 * </ul>
 *
 * @param <T> offer entry type (an inventory slot reference in the plugin)
 */
public final class TradeState<T> {

    public enum Phase { OPEN, COUNTDOWN, COMPLETE, CANCELLED }

    public enum Result { OK, CLOSED, FULL, DUPLICATE, MISSING, LOCKED, UNCHANGED, INVALID }

    private final int maxItems;
    private final long countdownMs;
    private final long changeLockMs;
    private final BiPredicate<T, T> sameEntry;
    private final List<List<T>> items = List.of(new ArrayList<>(), new ArrayList<>());
    private final long[] gold = new long[2];
    private final boolean[] confirmed = new boolean[2];
    private Phase phase = Phase.OPEN;
    private long countdownAt;
    private long lastChangeAt = Long.MIN_VALUE / 2;
    private int revision;

    /**
     * @param sameEntry whether two entries refer to the same source (same inventory slot); such a second entry is a
     *                  duplicate
     */
    public TradeState(int maxItems, long countdownMs, long changeLockMs, BiPredicate<T, T> sameEntry) {
        this.maxItems = Math.max(1, maxItems);
        this.countdownMs = Math.max(0, countdownMs);
        this.changeLockMs = Math.max(0, changeLockMs);
        this.sameEntry = sameEntry;
    }

    // ------------------------------------------------------------------ reads

    public Phase phase() {
        return phase;
    }

    public boolean active() {
        return phase == Phase.OPEN || phase == Phase.COUNTDOWN;
    }

    public List<T> items(int side) {
        return List.copyOf(items.get(check(side)));
    }

    public long gold(int side) {
        return gold[check(side)];
    }

    public boolean confirmed(int side) {
        return confirmed[check(side)];
    }

    /** Increments on every offer change; views compare it to know when to redraw. */
    public int revision() {
        return revision;
    }

    public boolean empty() {
        return items.get(0).isEmpty() && items.get(1).isEmpty() && gold[0] == 0 && gold[1] == 0;
    }

    /** Milliseconds until a confirmation is accepted again after the latest change (0 = now). */
    public long lockRemaining(long now) {
        return Math.max(0, lastChangeAt + changeLockMs - now);
    }

    /** Milliseconds left in the countdown, or -1 when no countdown runs. */
    public long countdownRemaining(long now) {
        if (phase != Phase.COUNTDOWN) return -1;
        return Math.max(0, countdownAt + countdownMs - now);
    }

    /** True once the countdown has elapsed: the caller validates and performs the swap now. */
    public boolean due(long now) {
        return phase == Phase.COUNTDOWN && now - countdownAt >= countdownMs;
    }

    // ------------------------------------------------------------------ changes

    public Result addItem(int side, T entry, long now) {
        if (!active()) return Result.CLOSED;
        List<T> l = items.get(check(side));
        for (T t : l) if (sameEntry.test(t, entry)) return Result.DUPLICATE;
        if (l.size() >= maxItems) return Result.FULL;
        l.add(entry);
        changed(now);
        return Result.OK;
    }

    public Result removeItem(int side, int index, long now) {
        if (!active()) return Result.CLOSED;
        List<T> l = items.get(check(side));
        if (index < 0 || index >= l.size()) return Result.MISSING;
        l.remove(index);
        changed(now);
        return Result.OK;
    }

    /** Replaces an entry in place (e.g. the stack in a referenced slot changed). Counts as a change. */
    public Result replaceItem(int side, int index, T entry, long now) {
        if (!active()) return Result.CLOSED;
        List<T> l = items.get(check(side));
        if (index < 0 || index >= l.size()) return Result.MISSING;
        l.set(index, entry);
        changed(now);
        return Result.OK;
    }

    public Result setGold(int side, long amount, long now) {
        if (!active()) return Result.CLOSED;
        if (amount < 0) return Result.INVALID;
        int s = check(side);
        if (gold[s] == amount) return Result.UNCHANGED;
        gold[s] = amount;
        changed(now);
        return Result.OK;
    }

    /** Confirms a side; when both have confirmed the countdown starts. */
    public Result confirm(int side, long now) {
        if (!active()) return Result.CLOSED;
        if (lockRemaining(now) > 0) return Result.LOCKED;
        if (empty()) return Result.INVALID;
        int s = check(side);
        if (confirmed[s]) return Result.UNCHANGED;
        confirmed[s] = true;
        if (confirmed[0] && confirmed[1]) {
            phase = Phase.COUNTDOWN;
            countdownAt = now;
        }
        return Result.OK;
    }

    /** Withdraws a side's confirmation (stops the countdown). */
    public Result unconfirm(int side) {
        if (!active()) return Result.CLOSED;
        int s = check(side);
        if (!confirmed[s]) return Result.UNCHANGED;
        confirmed[s] = false;
        phase = Phase.OPEN;
        revision++;
        return Result.OK;
    }

    public void complete() {
        if (phase == Phase.COUNTDOWN) phase = Phase.COMPLETE;
    }

    public void cancel() {
        if (phase != Phase.COMPLETE) phase = Phase.CANCELLED;
    }

    private void changed(long now) {
        confirmed[0] = false;
        confirmed[1] = false;
        phase = Phase.OPEN;
        lastChangeAt = now;
        revision++;
    }

    private static int check(int side) {
        if (side != 0 && side != 1) throw new IllegalArgumentException("side " + side);
        return side;
    }
}
