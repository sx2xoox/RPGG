package gg.resona.activity.content;

import gg.resona.activity.model.FishSpecies;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/** {@code content/fish_records/*.yml}: {@code <fish item>: {length: [min, max], rarity: 1.2}}. */
public final class FishParser implements ContentParser<FishSpecies> {

    @Override
    public FishSpecies parse(String id, ConfigurationSection s, ContentContext ctx) {
        List<?> len = s.getList("length");
        if (len == null || len.size() != 2 || !(len.get(0) instanceof Number a) || !(len.get(1) instanceof Number b)) {
            ctx.error(s, "length", "length must be [min, max] in cm");
            return null;
        }
        double min = a.doubleValue(), max = b.doubleValue();
        if (min <= 0 || max <= min * 1.2) ctx.error(s, "length", "max must be at least 1.2 × min (and min > 0)");
        double rarity = ctx.number(s, "rarity", 1.0);
        if (rarity < 1 || rarity > 2) ctx.error(s, "rarity", "rarity out of range [1, 2]");
        return new FishSpecies(id, min, max, Math.clamp(rarity, 1, 2));
    }
}
