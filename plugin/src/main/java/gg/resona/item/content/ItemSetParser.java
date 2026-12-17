package gg.resona.item.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.item.model.ItemSetDef;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/** Parses {@code content/item_sets/*.yml}. */
public final class ItemSetParser implements ContentParser<ItemSetDef> {

    @Override
    public ItemSetDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        List<String> pieces = ctx.strings(s, "pieces");
        if (pieces.size() < 2) ctx.error(s, "pieces", "a set needs at least 2 pieces");
        NavigableMap<Integer, Map<Stat, Double>> bonuses = new TreeMap<>();
        ConfigurationSection bs = ctx.section(s, "bonuses");
        if (bs == null) {
            ctx.error(s, "bonuses", "required");
        } else {
            for (String k : bs.getKeys(false)) {
                int count;
                try {
                    count = Integer.parseInt(k);
                } catch (NumberFormatException e) {
                    ctx.error(bs, k, "bonus key must be a piece count");
                    continue;
                }
                if (count < 2 || count > pieces.size()) {
                    ctx.error(bs, k, "piece count must be 2.." + pieces.size());
                    continue;
                }
                Map<Stat, Double> stats = Parse.stats(ctx, bs, k);
                if (stats.isEmpty()) ctx.error(bs, k, "bonus grants no stats");
                bonuses.put(count, Map.copyOf(stats));
            }
        }
        return new ItemSetDef(id, name, List.copyOf(ctx.strings(s, "flavor")), List.copyOf(pieces),
                Collections.unmodifiableNavigableMap(bonuses));
    }
}
