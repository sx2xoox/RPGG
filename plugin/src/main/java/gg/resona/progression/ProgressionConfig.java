package gg.resona.progression;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.item.model.ItemCategory;
import gg.resona.progression.codex.CodexMath;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/** {@code modules/progression.yml}. Immutable; replaced on reload. Bad values are logged and replaced by defaults. */
public record ProgressionConfig(long refundBase, long refundPerParagon, double resetMultiplier,
                                Map<MobRank, long[]> milestones, Map<String, CodexMath.BonusRule> bonuses,
                                List<ItemCategory> itemCategories, int flagCheckTicks,
                                int[] slotThresholds, int stateSweepSeconds, int recent, boolean broadcast,
                                boolean nameplate, ZoneId zone, int resetHour, int archiveKeep, boolean playerCommands) {

    private static final long[] DEFAULT_MILESTONES = {1, 50, 500, 5000};

    public long[] milestones(MobRank rank) {
        return milestones.getOrDefault(rank, DEFAULT_MILESTONES);
    }

    public static ProgressionConfig load(YamlConfiguration y, Logger log) {
        long refundBase = Math.max(0, y.getLong("paragon.refund-base", 200));
        long refundPer = Math.max(0, y.getLong("paragon.refund-per-paragon", 20));
        double reset = Math.clamp(y.getDouble("paragon.reset-multiplier", 0.5), 0, 10);

        Map<MobRank, long[]> ms = new EnumMap<>(MobRank.class);
        for (MobRank r : MobRank.values()) {
            String path = "codex.milestones." + r.name().toLowerCase(Locale.ROOT);
            List<Long> raw = y.getLongList(path);
            long[] arr = raw.stream().mapToLong(Long::longValue).toArray();
            if (arr.length == 0) arr = DEFAULT_MILESTONES;
            if (!CodexMath.validThresholds(arr)) {
                log.warning("Progression: " + path + " must ascend from 1; using " + java.util.Arrays.toString(DEFAULT_MILESTONES));
                arr = DEFAULT_MILESTONES;
            }
            ms.put(r, arr);
        }

        Map<String, CodexMath.BonusRule> bonuses = new LinkedHashMap<>();
        ConfigurationSection b = y.getConfigurationSection("codex.bonuses");
        if (b != null) {
            for (String cat : b.getKeys(false)) {
                ConfigurationSection c = b.getConfigurationSection(cat);
                if (c == null) continue;
                try {
                    Stat stat = Stat.parse(c.getString("stat", ""));
                    double per = c.getDouble("per-tier", 0);
                    double cap = c.getDouble("cap", 0);
                    if (per <= 0 || cap <= 0) throw new IllegalArgumentException("per-tier and cap must be positive");
                    bonuses.put(cat.toLowerCase(Locale.ROOT), new CodexMath.BonusRule(stat, per, cap));
                } catch (IllegalArgumentException e) {
                    log.warning("Progression: codex.bonuses." + cat + " ignored: " + e.getMessage());
                }
            }
        }

        List<ItemCategory> cats = new ArrayList<>();
        for (String s : y.getStringList("codex.item-categories")) {
            try {
                ItemCategory c = ItemCategory.valueOf(s.trim().toUpperCase(Locale.ROOT));
                if (!cats.contains(c)) cats.add(c);
            } catch (IllegalArgumentException e) {
                log.warning("Progression: unknown item category '" + s + "' in codex.item-categories");
            }
        }
        if (cats.isEmpty()) cats = List.of(ItemCategory.WEAPON, ItemCategory.ARMOR, ItemCategory.ACCESSORY);
        int flagTicks = Math.clamp(y.getInt("codex.flag-check-ticks", 40), 10, 1200);

        List<Integer> th = y.getIntegerList("achievements.slot-thresholds");
        int[] slots = th.stream().mapToInt(Integer::intValue).filter(v -> v > 0).sorted().toArray();
        int sweep = Math.clamp(y.getInt("achievements.state-sweep-seconds", 60), 10, 3600);
        int recent = Math.clamp(y.getInt("achievements.recent", 12), 1, 45);
        boolean broadcast = y.getBoolean("achievements.broadcast", true);

        boolean nameplate = y.getBoolean("titles.nameplate", true);

        ZoneId zone;
        try {
            zone = ZoneId.of(y.getString("season.zone", "Asia/Seoul"));
        } catch (DateTimeException e) {
            log.warning("Progression: season.zone '" + y.getString("season.zone") + "' is not a time zone; using Asia/Seoul");
            zone = ZoneId.of("Asia/Seoul");
        }
        int hour = Math.clamp(y.getInt("season.reset-hour", 6), 0, 23);
        int keep = Math.clamp(y.getInt("season.archive-keep", 12), 1, 100);
        boolean player = y.getBoolean("commands.player", true);
        return new ProgressionConfig(refundBase, refundPer, reset, ms, Map.copyOf(bonuses), List.copyOf(cats), flagTicks,
                slots, sweep, recent, broadcast, nameplate, zone, hour, keep, player);
    }
}
