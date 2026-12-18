package gg.resona.progression.achievement;

import gg.resona.profile.PlayerSession;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Collected cosmetic counts for {@link StateMetric#COSMETICS}, published as a service by the cosmetic module
 * (enabled after progression, so it is looked up on every read). Main thread.
 */
@FunctionalInterface
public interface CosmeticCounter {

    Set<String> PARAMS = Set.of("appearances", "dyes", "pets", "mounts");

    /** @param kind one of {@link #PARAMS}, or null for the total */
    int count(PlayerSession session, @Nullable String kind);
}
