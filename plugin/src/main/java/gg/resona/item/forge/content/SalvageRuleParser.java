package gg.resona.item.forge.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.item.forge.SalvageRule;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parses {@code content/salvage/*.yml}:
 * <pre>
 * salvage_rare:
 *   rarity: rare
 *   shards: 4              # per item, × (1 + ilvl_scale · item level)
 *   ilvl_scale: 0.02
 *   extras:
 *     - {item: reforge_stone_1, chance: 0.12, amount: 1, item_level: [1, 50]}
 * </pre>
 */
public final class SalvageRuleParser implements ContentParser<SalvageRule> {

    @Override
    public SalvageRule parse(String id, ConfigurationSection s, ContentContext ctx) {
        Rarity rarity = ctx.enumValue(s, "rarity", Rarity.class, null);
        if (rarity == null) {
            ctx.error(s, "rarity", "required");
            return null;
        }
        double shards = ctx.number(s, "shards", 0);
        if (shards < 0 || shards > 100_000) {
            ctx.error(s, "shards", "must be 0..100000");
            shards = Math.clamp(shards, 0, 100_000);
        }
        double scale = ctx.number(s, "ilvl_scale", 0);
        if (scale < 0 || scale > 1) {
            ctx.error(s, "ilvl_scale", "must be 0..1");
            scale = Math.clamp(scale, 0, 1);
        }
        List<SalvageRule.Extra> extras = new ArrayList<>();
        for (ConfigurationSection e : ctx.sectionList(s, "extras")) {
            String item = ctx.requireString(e, "item").trim().toLowerCase(Locale.ROOT);
            if (!item.isEmpty() && !ContentManager.ID_PATTERN.matcher(item).matches()) {
                ctx.error(e, "item", "invalid item id '" + item + "'");
                continue;
            }
            double chance = ctx.number(e, "chance", 1);
            if (chance <= 0 || chance > 1) {
                ctx.error(e, "chance", "must be in (0, 1]");
                continue;
            }
            int[] amount = range(ctx, e, "amount", 1, 1, 1, 64);
            int[] ilvl = range(ctx, e, "item_level", 1, ItemDef.MAX_ITEM_LEVEL, 1, ItemDef.MAX_ITEM_LEVEL);
            if (!item.isEmpty()) extras.add(new SalvageRule.Extra(item, chance, amount[0], amount[1], ilvl[0], ilvl[1]));
        }
        return new SalvageRule(id, rarity, shards, scale, List.copyOf(extras));
    }

    /** An int or a two-element {@code [min, max]} list. */
    static int[] range(ContentContext ctx, ConfigurationSection s, String key, int defMin, int defMax, int lo, int hi) {
        if (!s.contains(key)) return new int[]{defMin, defMax};
        int min, max;
        if (s.isInt(key)) {
            min = max = s.getInt(key);
        } else if (s.isList(key) && s.getList(key).size() == 2
                && s.getList(key).get(0) instanceof Number a && s.getList(key).get(1) instanceof Number b) {
            min = a.intValue();
            max = b.intValue();
        } else {
            ctx.error(s, key, "expected a number or [min, max]");
            return new int[]{defMin, defMax};
        }
        if (min > max || min < lo || max > hi) {
            ctx.error(s, key, "range [" + min + ", " + max + "] invalid (allowed " + lo + ".." + hi + ")");
            return new int[]{Math.clamp(Math.min(min, max), lo, hi), Math.clamp(Math.max(min, max), lo, hi)};
        }
        return new int[]{min, max};
    }
}
