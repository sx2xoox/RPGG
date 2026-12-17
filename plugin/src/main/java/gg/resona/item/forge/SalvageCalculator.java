package gg.resona.item.forge;

import gg.resona.item.model.Rarity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * Salvage (분해) yields. Pure; unit-tested.
 * <ul>
 *   <li>Shards per item: {@code floor(rule.shards × (1 + rule.ilvlScale·ilvl))} plus
 *       {@code floor(enhanceRefund × shards invested in its enhancement)}.</li>
 *   <li>Each extra of the item's rarity rule rolls independently per item (only inside its item-level range).</li>
 *   <li>Socketed gems are returned intact.</li>
 * </ul>
 */
public final class SalvageCalculator {
    private SalvageCalculator() {
    }

    /** One item to salvage. */
    public record Input(String defId, Rarity rarity, int itemLevel, int enhance, List<String> gems) {
    }

    /** A possible extra for the preview: {@code eligible} items of the batch roll it at {@code chance}. */
    public record ExtraChance(String item, double chance, int min, int max, int eligible) {
    }

    /** Guaranteed part of the batch plus the possible extras. */
    public record Preview(long shards, Map<String, Integer> gems, List<ExtraChance> extras) {
    }

    /** Rolled outcome: shards and item ids → amounts (extras and returned gems). */
    public record Result(long shards, Map<String, Integer> items) {
    }

    public static long shards(SalvageRule rule, ForgeConfig cfg, int itemLevel, int enhance) {
        if (rule == null) return 0;
        long base = (long) Math.floor(rule.shards() * (1 + rule.ilvlScale() * itemLevel) + 1e-9);
        long refund = (long) Math.floor(cfg.salvage().enhanceRefund()
                * EnhanceRules.shardsInvested(cfg.enhance(), itemLevel, enhance) + 1e-9);
        return Math.max(0, base) + Math.max(0, refund);
    }

    public static Preview preview(List<Input> batch, Function<Rarity, SalvageRule> rules, ForgeConfig cfg) {
        long shards = 0;
        Map<String, Integer> gems = new LinkedHashMap<>();
        Map<String, ExtraChance> extras = new LinkedHashMap<>();
        for (Input in : batch) {
            SalvageRule rule = rules.apply(in.rarity());
            shards += shards(rule, cfg, in.itemLevel(), in.enhance());
            for (String g : in.gems()) gems.merge(g, 1, Integer::sum);
            if (rule == null) continue;
            for (SalvageRule.Extra e : rule.extras()) {
                if (!e.appliesTo(in.itemLevel())) continue;
                String key = e.item() + "|" + e.chance() + "|" + e.min() + "|" + e.max();
                extras.merge(key, new ExtraChance(e.item(), e.chance(), e.min(), e.max(), 1),
                        (a, b) -> new ExtraChance(a.item(), a.chance(), a.min(), a.max(), a.eligible() + 1));
            }
        }
        return new Preview(shards, gems, new ArrayList<>(extras.values()));
    }

    public static Result roll(List<Input> batch, Function<Rarity, SalvageRule> rules, ForgeConfig cfg, RandomGenerator rng) {
        long shards = 0;
        Map<String, Integer> items = new LinkedHashMap<>();
        for (Input in : batch) {
            SalvageRule rule = rules.apply(in.rarity());
            shards += shards(rule, cfg, in.itemLevel(), in.enhance());
            for (String g : in.gems()) items.merge(g, 1, Integer::sum);
            if (rule == null) continue;
            for (SalvageRule.Extra e : rule.extras()) {
                if (!e.appliesTo(in.itemLevel()) || rng.nextDouble() >= e.chance()) continue;
                int n = e.max() > e.min() ? e.min() + rng.nextInt(e.max() - e.min() + 1) : e.min();
                if (n > 0) items.merge(e.item(), n, Integer::sum);
            }
        }
        return new Result(shards, items);
    }
}
