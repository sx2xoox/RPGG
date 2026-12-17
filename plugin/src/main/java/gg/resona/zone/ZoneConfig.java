package gg.resona.zone;

import gg.resona.zone.logic.TravelCost;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;
import java.util.logging.Logger;

/** Settings from {@code modules/zone.yml}. */
public record ZoneConfig(
        List<String> rpgWorlds,
        boolean worldRules,
        boolean adventureMode,
        boolean manageGamerules,
        int moveThrottleMillis,
        int cacheChunks,
        int presentationCooldownSeconds,
        int borderMessageCooldownSeconds,
        boolean hubGenerate,
        String hubWorld,
        int hubX,
        int hubZ,
        boolean manageSpawn,
        int buildMillisPerTick,
        boolean buildShrines,
        double channelSeconds,
        int cooldownSeconds,
        double moveTolerance,
        boolean remoteTravel,
        TravelCost cost,
        int labelRange) {

    public static ZoneConfig load(YamlConfiguration y, Logger log) {
        ConfigurationSection cost = y.getConfigurationSection("waystones.cost");
        TravelCost tc;
        try {
            tc = new TravelCost(
                    cost == null ? 20 : cost.getDouble("base", 20),
                    cost == null ? 0.08 : cost.getDouble("per-block", 0.08),
                    cost == null ? 10 : cost.getLong("min", 10),
                    cost == null ? 2000 : cost.getLong("max", 2000),
                    cost == null ? 500 : cost.getLong("cross-world", 500),
                    cost == null ? 2.0 : cost.getDouble("remote-multiplier", 2.0));
        } catch (IllegalArgumentException e) {
            log.warning("modules/zone.yml waystones.cost invalid (" + e.getMessage() + "); using defaults");
            tc = new TravelCost(20, 0.08, 10, 2000, 500, 2.0);
        }
        List<Integer> center = y.getIntegerList("hub.center");
        return new ZoneConfig(
                y.getStringList("world-rules.worlds"),
                y.getBoolean("world-rules.enabled", true),
                y.getBoolean("world-rules.adventure-mode", true),
                y.getBoolean("world-rules.gamerules", true),
                Math.max(0, y.getInt("tracking.move-throttle-ms", 200)),
                Math.max(256, y.getInt("tracking.cache-chunks", 65536)),
                Math.max(0, y.getInt("presentation.repeat-cooldown-seconds", 60)),
                Math.max(1, y.getInt("border.message-cooldown-seconds", 3)),
                y.getBoolean("hub.generate", true),
                y.getString("hub.world", ""),
                center.size() >= 2 ? center.get(0) : 0,
                center.size() >= 2 ? center.get(1) : 0,
                y.getBoolean("hub.manage-spawn", true),
                Math.clamp(y.getInt("hub.build-millis-per-tick", 12), 1, 40),
                y.getBoolean("waystones.build", true),
                Math.clamp(y.getDouble("waystones.channel-seconds", 3), 0, 30),
                Math.max(0, y.getInt("waystones.cooldown-seconds", 30)),
                Math.clamp(y.getDouble("waystones.move-tolerance", 0.6), 0.1, 5),
                y.getBoolean("waystones.remote-travel", false),
                tc,
                Math.clamp(y.getInt("waystones.label-range", 40), 8, 128));
    }

    public int channelTicks() {
        return (int) Math.round(channelSeconds * 20);
    }
}
