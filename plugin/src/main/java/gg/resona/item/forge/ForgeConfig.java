package gg.resona.item.forge;

import gg.resona.item.model.Rarity;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Forge economy and limits from {@code modules/item.yml → forge}. Every value is range-checked; an invalid value
 * is reported through {@code warn} and replaced by its default, so a typo never disables the forge.
 *
 * @param actionCooldownMs minimum time between two forge actions of one player
 * @param playerCommands   whether {@code /강화 /보석 /재련 /분해 /대장간} open the forge (NPC smiths use the service)
 * @param townOnly         commands and tabs reach enhancing, gems and reforging in safe towns only; salvage works anywhere
 */
public record ForgeConfig(Enhance enhance, Gems gems, Reforge reforge, Salvage salvage, long actionCooldownMs,
                          boolean playerCommands, boolean townOnly) {

    /**
     * Enhancement costs. Gold for reaching {@code target}:
     * {@code goldBase × (1 + goldPerIlvl·ilvl) × goldGrowth^(target−1) × (1 + rarityStep·rarity)}; shards from
     * {@code shardStart}: {@code ceil((1 + shardPerIlvl·ilvl) × (target − shardStart + 1)^shardExponent)}.
     *
     * @param blessingBonus  success chance added by a blessing scroll
     * @param dropFrom       target level from which a failure drops one level (unless protected)
     * @param animationTicks length of the enhancement sequence before the result is committed
     */
    public record Enhance(double goldBase, double goldPerIlvl, double goldGrowth, double rarityStep,
                          int shardStart, double shardPerIlvl, double shardExponent,
                          double blessingBonus, int dropFrom, int animationTicks) {
    }

    /**
     * Gem costs. List index {@code r − 1} belongs to rank {@code r}.
     *
     * @param combineGold   gold to combine three rank-r gems (size ≥ 9: ranks 1..9)
     * @param combineChance success chance of combining three rank-r gems
     * @param failLose      gems destroyed by a failed combine (the others are kept)
     * @param removeGold    gold to unsocket a rank-r gem (the gem is returned)
     * @param socketGold    gold to open socket n (index 0 = first socket), × (1 + socketIlvlScale·ilvl)
     * @param socketShards  shards to open socket n, × (1 + socketIlvlScale·ilvl)
     * @param rarityCap     socket limit by rarity (the definition's {@code max_sockets} also applies)
     */
    public record Gems(List<Long> combineGold, List<Double> combineChance, int failLose, List<Long> removeGold,
                       List<Long> socketGold, List<Long> socketShards, double socketIlvlScale, Map<Rarity, Integer> rarityCap) {

        public int rarityCap(Rarity r) {
            return rarityCap.getOrDefault(r, 0);
        }
    }

    /**
     * Reforge cost: {@code goldBase × (1 + goldPerIlvl·ilvl) × (1 + rarityStep·rarity) × min(cap, 1 + escalation·reforges)}
     * gold plus {@code stones} reforge stones of the item's level band.
     */
    public record Reforge(double goldBase, double goldPerIlvl, double rarityStep, double escalation, double escalationCap,
                          int stones) {
    }

    /**
     * @param maxBatch        items per salvage batch (the menu shows a 3×3 grid)
     * @param enhanceRefund   fraction of the enhancement shards invested that salvage returns
     * @param confirmFrom     batches with an item of this rarity or higher (or a bound item) need a second click
     * @param confirmWindowMs how long the armed second click stays valid
     */
    public record Salvage(int maxBatch, double enhanceRefund, Rarity confirmFrom, long confirmWindowMs) {
    }

    public static ForgeConfig defaults() {
        return parse(null, w -> {
        });
    }

    public static ForgeConfig parse(ConfigurationSection root, Consumer<String> warn) {
        Reader r = new Reader(root, warn);
        Enhance enhance = new Enhance(
                r.num("enhance.gold-base", 25, 1, 1e7),
                r.num("enhance.gold-per-ilvl", 0.10, 0, 10),
                r.num("enhance.gold-growth", 1.25, 1, 3),
                r.num("enhance.rarity-step", 0.15, 0, 5),
                (int) r.num("enhance.shard-start", 4, 1, 16),
                r.num("enhance.shard-per-ilvl", 0.03, 0, 10),
                r.num("enhance.shard-exponent", 1.3, 0.5, 4),
                r.num("enhance.blessing-bonus", 0.10, 0, 1),
                (int) r.num("enhance.drop-from", 10, 1, 16),
                (int) r.num("enhance.animation-ticks", 32, 0, 100));
        Map<Rarity, Integer> caps = new EnumMap<>(Rarity.class);
        int[] capDefaults = {1, 1, 2, 2, 3, 3};
        for (Rarity rar : Rarity.VALUES) {
            caps.put(rar, (int) r.num("gems.rarity-socket-cap." + rar.id(), capDefaults[rar.ordinal()], 0, 3));
        }
        Gems gems = new Gems(
                r.longs("gems.combine-gold", List.of(60L, 150L, 360L, 850L, 2000L, 4500L, 10000L, 22000L, 48000L), 9),
                r.doubles("gems.combine-chance", List.of(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.7, 0.7), 9),
                (int) r.num("gems.combine-fail-lose", 1, 1, 3),
                r.longs("gems.remove-gold", List.of(25L, 50L, 100L, 200L, 400L, 800L, 1600L, 3200L, 6400L, 12800L), 10),
                r.longs("gems.socket-gold", List.of(300L, 1200L, 4000L), 3),
                r.longs("gems.socket-shards", List.of(6L, 15L, 40L), 3),
                r.num("gems.socket-ilvl-scale", 0.02, 0, 1),
                Map.copyOf(caps));
        Reforge reforge = new Reforge(
                r.num("reforge.gold-base", 80, 0, 1e7),
                r.num("reforge.gold-per-ilvl", 0.12, 0, 10),
                r.num("reforge.rarity-step", 0.25, 0, 5),
                r.num("reforge.escalation", 0.10, 0, 5),
                r.num("reforge.escalation-cap", 3, 1, 50),
                (int) r.num("reforge.stones", 1, 1, 64));
        Rarity confirm = Rarity.parseOrNull(root == null ? null : root.getString("salvage.confirm-min-rarity"));
        if (confirm == null) {
            if (root != null && root.contains("salvage.confirm-min-rarity")) warn.accept("salvage.confirm-min-rarity: unknown rarity, using epic");
            confirm = Rarity.EPIC;
        }
        Salvage salvage = new Salvage(
                (int) r.num("salvage.max-batch", 9, 1, 9),
                r.num("salvage.enhance-refund", 0.3, 0, 1),
                confirm,
                (long) r.num("salvage.confirm-window-ms", 5000, 1000, 60000));
        return new ForgeConfig(enhance, gems, reforge, salvage,
                (long) r.num("action-cooldown-ms", 300, 0, 10000),
                root == null || root.getBoolean("player-commands", true),
                root == null || root.getBoolean("town-only", true));
    }

    private record Reader(ConfigurationSection root, Consumer<String> warn) {

        double num(String path, double def, double min, double max) {
            if (root == null || !root.contains(path)) return def;
            Object o = root.get(path);
            if (!(o instanceof Number n)) {
                warn.accept(path + ": expected a number, using " + def);
                return def;
            }
            double v = n.doubleValue();
            if (Double.isNaN(v) || v < min || v > max) {
                warn.accept(path + ": " + v + " outside [" + min + ", " + max + "], using " + def);
                return def;
            }
            return v;
        }

        List<Long> longs(String path, List<Long> def, int size) {
            if (root == null || !root.contains(path)) return def;
            List<?> raw = root.getList(path);
            List<Long> out = new ArrayList<>();
            if (raw != null) {
                for (Object o : raw) {
                    if (!(o instanceof Number n) || n.longValue() < 0) {
                        warn.accept(path + ": entries must be non-negative integers, using defaults");
                        return def;
                    }
                    out.add(n.longValue());
                }
            }
            if (out.size() != size) {
                warn.accept(path + ": expected " + size + " entries, using defaults");
                return def;
            }
            return List.copyOf(out);
        }

        List<Double> doubles(String path, List<Double> def, int size) {
            if (root == null || !root.contains(path)) return def;
            List<?> raw = root.getList(path);
            List<Double> out = new ArrayList<>();
            if (raw != null) {
                for (Object o : raw) {
                    if (!(o instanceof Number n) || n.doubleValue() <= 0 || n.doubleValue() > 1) {
                        warn.accept(path + ": entries must be in (0, 1], using defaults");
                        return def;
                    }
                    out.add(n.doubleValue());
                }
            }
            if (out.size() != size) {
                warn.accept(path + ": expected " + size + " entries, using defaults");
                return def;
            }
            return List.copyOf(out);
        }
    }
}
