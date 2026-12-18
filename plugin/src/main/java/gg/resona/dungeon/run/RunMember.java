package gg.resona.dungeon.run;

import org.bukkit.Location;

import java.util.UUID;

/** A character taking part in a run. Main thread. */
final class RunMember {
    final UUID uuid;
    final long characterId;
    final String name;
    final String classId;
    final int level;
    final boolean opener;
    final int keystoneBefore;
    /** Where the member returns to (the rift gate). */
    final Location returnTo;

    /** Inside the instance (or reconnecting within the grace window). False once left, forfeited or sent out. */
    boolean present = true;
    boolean online = true;
    /** Reconnected and being moved back into the start room; world changes until then are the login flow. */
    boolean rejoining;
    long disconnectedAt;
    int deaths;
    double damageDealt;
    double damageTaken;
    int skillCasts;
    long lastActiveAt;
    int index;

    RunMember(UUID uuid, long characterId, String name, String classId, int level, boolean opener, int keystoneBefore,
              Location returnTo) {
        this.uuid = uuid;
        this.characterId = characterId;
        this.name = name;
        this.classId = classId;
        this.level = level;
        this.opener = opener;
        this.keystoneBefore = keystoneBefore;
        this.returnTo = returnTo;
    }

    void active(long now) {
        lastActiveAt = now;
    }
}
