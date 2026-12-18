package gg.resona.dungeon.run;

import gg.resona.dungeon.build.RoomFeatures;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.dungeon.logic.WavePlanner;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Live state of one room. Main thread. */
final class RoomRuntime {

    enum Phase { IDLE, ACTIVE, CLEARED }

    final RiftLayout.Room room;
    final RoomFeatures features;
    final List<WavePlanner.Wave> waves;
    Phase phase = Phase.IDLE;
    /** Index of the last wave spawned (-1 = none yet). */
    int wave = -1;
    /** Tick at which the next wave (or the guardian) spawns; 0 = nothing scheduled. */
    long spawnAt;
    /** Spawn telegraph shown for the scheduled spawn. */
    boolean telegraphed;
    final Set<UUID> alive = new HashSet<>();
    /** Entries still alive when the room reset; respawned first on re-entry. */
    final List<WavePlanner.SpawnEntry> pending = new ArrayList<>();
    long emptySince;
    boolean sealed;
    // lever room
    int puzzleStep;
    boolean solved;
    final Set<UUID> chestOpened = new HashSet<>();

    RoomRuntime(RiftLayout.Room room, RoomFeatures features, List<WavePlanner.Wave> waves) {
        this.room = room;
        this.features = features;
        this.waves = waves;
    }

    int plannedPoints() {
        int p = 0;
        for (WavePlanner.Wave w : waves) p += w.points();
        return p;
    }

    boolean wavesLeft() {
        return !pending.isEmpty() || wave < waves.size() - 1;
    }
}
