package gg.resona.profile;

import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Online sessions by player UUID. Main-thread only. */
public final class SessionRegistry {

    private final Map<UUID, PlayerSession> sessions = new HashMap<>();

    public PlayerSession get(Player player) {
        return sessions.get(player.getUniqueId());
    }

    public PlayerSession get(UUID uuid) {
        return sessions.get(uuid);
    }

    /** Session with a loaded character, or null. Use this in gameplay code. */
    public PlayerSession active(Player player) {
        PlayerSession s = sessions.get(player.getUniqueId());
        return s != null && s.hasCharacter() ? s : null;
    }

    public Collection<PlayerSession> all() {
        return Collections.unmodifiableCollection(sessions.values());
    }

    void put(PlayerSession s) {
        sessions.put(s.uuid(), s);
    }

    void remove(UUID uuid) {
        sessions.remove(uuid);
    }
}
