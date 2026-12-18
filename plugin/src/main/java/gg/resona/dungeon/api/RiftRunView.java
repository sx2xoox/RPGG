package gg.resona.dungeon.api;

import java.util.List;
import java.util.UUID;

/**
 * Read-only snapshot of a running rift.
 *
 * @param state        PREPARING, RUNNING, COMPLETE, FAILED
 * @param elapsedMillis clock including death penalties
 * @param meter        rift meter 0..1
 */
public record RiftRunView(long id, String theme, int tier, String state, long elapsedMillis, long limitMillis,
                          double meter, List<UUID> members, List<String> modifiers) {
}
