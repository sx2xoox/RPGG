package gg.resona.combat.hook;

import gg.resona.profile.PlayerSession;
import org.bukkit.Location;

/** Respawn location after death (zone module: last activated waystone). Return null to fall back. */
@FunctionalInterface
public interface RespawnPointProvider {
    Location respawnPoint(PlayerSession session, Location deathLocation);
}
