package gg.resona.stat;

import gg.resona.profile.PlayerSession;

/**
 * Contributes stats for a player. Implementations must be fast and side-effect free; they are
 * called on the main thread whenever a session's stats are recomputed. Modules call
 * {@link StatService#markDirty(PlayerSession)} when their contribution changes.
 */
@FunctionalInterface
public interface StatProvider {
    void contribute(PlayerSession session, StatAccumulator acc);
}
