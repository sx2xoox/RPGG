package gg.resona.profession;

import gg.resona.zone.model.ZoneType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/** Parsed {@code modules/profession.yml}. Immutable; replaced on reload. */
public record ProfessionConfig(Gather gather, Scan scan, Fishing fishing, Craft craft, Mastery mastery, Buffs buffs,
                               boolean playerCommand) {

    /**
     * @param moveTolerance  blocks the player may drift during a channel
     * @param reach          max distance from the eyes to the node centre
     * @param clickCooldownMs ignore repeated clicks within this time
     * @param characterXp    character XP per gather as a fraction of a same-level normal mob
     * @param levelSpeed     channel time −levelSpeed per profession level above the node (capped by maxLevelSpeed)
     */
    public record Gather(double moveTolerance, double reach, long clickCooldownMs, double characterXp, double levelSpeed,
                         double maxLevelSpeed, int sparkleInterval, int sparkleRadius, int sparkleMax) {
    }

    /** @param band blocks below the column top that are scanned for promoted nodes */
    public record Scan(int band, int snapshotsPerTick) {
    }

    /**
     * @param rods      item id → bite wait reduction (crafted rods)
     * @param waitMin   vanilla wait range in ticks before perks
     */
    public record Fishing(Map<String, Double> rods, int waitMin, int waitMax, double characterXp, boolean vanillaOutsideRpg) {
    }

    /**
     * @param zoneTypes zone types whose station blocks open the crafting menu
     * @param stationRange max distance to the station (or NPC) while crafting
     */
    public record Craft(Set<ZoneType> zoneTypes, double stationRange, double moveTolerance, int queueSize, int maxQuantity,
                        double characterXp) {
    }

    /** @param resetGold milestone → gold to change the perk chosen there */
    public record Mastery(Map<Integer, Long> resetGold) {
        public long resetCost(int milestone) {
            return resetGold.getOrDefault(milestone, 0L);
        }
    }

    public record Buffs(int warnSeconds) {
    }

    public static ProfessionConfig load(YamlConfiguration y, Logger log) {
        Gather gather = new Gather(
                clamp(y.getDouble("gather.move-tolerance", 0.75), 0.1, 3),
                clamp(y.getDouble("gather.reach", 6), 2, 8),
                Math.max(0, y.getLong("gather.click-cooldown-ms", 250)),
                clamp(y.getDouble("gather.character-xp", 0.35), 0, 5),
                clamp(y.getDouble("gather.level-speed", 0.01), 0, 0.1),
                clamp(y.getDouble("gather.max-level-speed", 0.3), 0, 0.8),
                Math.max(5, y.getInt("gather.sparkle.interval-ticks", 20)),
                Math.max(0, Math.min(32, y.getInt("gather.sparkle.radius", 12))),
                Math.max(0, Math.min(32, y.getInt("gather.sparkle.max", 6))));
        Scan scan = new Scan(Math.max(4, Math.min(256, y.getInt("scan.band", 48))),
                Math.max(1, Math.min(64, y.getInt("scan.snapshots-per-tick", 4))));

        Map<String, Double> rods = new HashMap<>();
        ConfigurationSection rs = y.getConfigurationSection("fishing.rods");
        if (rs != null) for (String k : rs.getKeys(false)) rods.put(k, clamp(rs.getDouble(k), 0, 0.8));
        int wMin = Math.max(1, y.getInt("fishing.wait-min-ticks", 100));
        int wMax = Math.max(wMin, y.getInt("fishing.wait-max-ticks", 600));
        Fishing fishing = new Fishing(Map.copyOf(rods), wMin, wMax, clamp(y.getDouble("fishing.character-xp", 0.35), 0, 5),
                y.getBoolean("fishing.vanilla-outside-rpg", true));

        Set<ZoneType> types = EnumSet.noneOf(ZoneType.class);
        for (String raw : y.getStringList("craft.zone-types")) {
            try {
                types.add(ZoneType.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                log.warning("profession.yml craft.zone-types: unknown zone type '" + raw + "'");
            }
        }
        if (types.isEmpty()) types.add(ZoneType.SAFE_TOWN);
        Craft craft = new Craft(Set.copyOf(types), clamp(y.getDouble("craft.station-range", 6), 2, 16),
                clamp(y.getDouble("craft.move-tolerance", 0.6), 0.1, 3), Math.max(1, Math.min(9, y.getInt("craft.queue-size", 5))),
                Math.max(1, Math.min(640, y.getInt("craft.max-quantity", 50))), clamp(y.getDouble("craft.character-xp", 0.2), 0, 5));

        Map<Integer, Long> reset = new HashMap<>();
        ConfigurationSection ms = y.getConfigurationSection("mastery.reset-gold");
        if (ms != null) {
            for (String k : ms.getKeys(false)) {
                try {
                    reset.put(Integer.parseInt(k), Math.max(0, ms.getLong(k)));
                } catch (NumberFormatException e) {
                    log.warning("profession.yml mastery.reset-gold: '" + k + "' is not a milestone");
                }
            }
        }
        Mastery mastery = new Mastery(Map.copyOf(reset));
        Buffs buffs = new Buffs(Math.max(0, y.getInt("buffs.warn-seconds", 60)));
        return new ProfessionConfig(gather, scan, fishing, craft, mastery, buffs, y.getBoolean("commands.player", true));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
