package gg.resona.npc;

import gg.resona.npc.logic.CommandWhitelist;
import org.bukkit.configuration.file.YamlConfiguration;

/** {@code modules/npc.yml}. */
public record NpcConfig(long interactCooldownMs, double maxDistance, double lookRange, int lookInterval, float lookStep,
                        float pitchLimit, double idleRange, int plateViewRange, double plateHeight, double markerRange,
                        float markerScale, boolean markerBob, int respawnInterval, CommandWhitelist commands) {

    public static NpcConfig load(YamlConfiguration y) {
        return new NpcConfig(
                Math.max(100, y.getLong("interaction.cooldown-ms", 600)),
                Math.max(3, y.getDouble("interaction.max-distance", 8.0)),
                Math.clamp(y.getDouble("look.range", 7.0), 2, 32),
                Math.clamp(y.getInt("look.interval-ticks", 4), 1, 40),
                (float) Math.clamp(y.getDouble("look.max-step-degrees", 28), 5, 180),
                (float) Math.clamp(y.getDouble("look.pitch-limit", 30), 0, 89),
                Math.clamp(y.getDouble("look.idle-range", 24.0), 4, 64),
                Math.clamp(y.getInt("nameplate.view-range", 28), 4, 128),
                Math.clamp(y.getDouble("nameplate.height", 0.22), -1, 2),
                Math.clamp(y.getDouble("markers.range", 48), 8, 128),
                (float) Math.clamp(y.getDouble("markers.scale", 2.4), 0.5, 6),
                y.getBoolean("markers.bob", true),
                Math.clamp(y.getInt("respawn.check-interval-ticks", 20), 5, 1200),
                new CommandWhitelist(y.getStringList("commands.whitelist")));
    }
}
