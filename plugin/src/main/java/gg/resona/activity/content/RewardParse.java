package gg.resona.activity.content;

import gg.resona.activity.model.ActReward;
import gg.resona.core.content.ContentContext;
import org.bukkit.configuration.ConfigurationSection;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** {@code rewards: {xp, gold: N | [min, max], seals, reputation: {faction: n}, titles: [..], items: {item: n}}}. */
public final class RewardParse {

    private RewardParse() {
    }

    public static ActReward parse(ConfigurationSection s, String key, ContentContext ctx) {
        if (s == null || !s.contains(key)) return ActReward.NONE;
        ConfigurationSection r = ctx.section(s, key);
        if (r == null) return ActReward.NONE;
        for (String k : r.getKeys(false)) {
            if (!List.of("xp", "gold", "seals", "reputation", "titles", "items").contains(k)) ctx.warn(r, k, "unknown reward key");
        }
        double xp = ctx.number(r, "xp", 0);
        if (xp < 0 || xp > 500) {
            ctx.error(r, "xp", "xp (normal-mob equivalents) out of range [0, 500]");
            xp = Math.clamp(xp, 0, 500);
        }
        long gMin = 0, gMax = 0;
        if (r.isList("gold")) {
            List<?> l = r.getList("gold");
            if (l != null && l.size() == 2 && l.get(0) instanceof Number a && l.get(1) instanceof Number b) {
                gMin = a.longValue();
                gMax = b.longValue();
            } else {
                ctx.error(r, "gold", "gold must be a number or [min, max]");
            }
        } else if (r.contains("gold")) {
            gMin = gMax = r.getLong("gold");
        }
        if (gMin < 0 || gMax < gMin) ctx.error(r, "gold", "bad gold range");
        long seals = r.getLong("seals", 0);
        if (seals < 0 || seals > 1000) ctx.error(r, "seals", "seals out of range [0, 1000]");
        Map<String, Integer> rep = ints(r, "reputation", ctx);
        Map<String, Integer> items = ints(r, "items", ctx);
        return new ActReward(xp, Math.max(0, gMin), Math.max(0, gMax), Math.clamp(seals, 0, 1000), rep,
                ctx.strings(r, "titles"), items);
    }

    static Map<String, Integer> ints(ConfigurationSection r, String key, ContentContext ctx) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (!r.contains(key)) return out;
        ConfigurationSection m = ctx.section(r, key);
        if (m == null) return out;
        for (String k : m.getKeys(false)) {
            if (!m.isInt(k)) {
                ctx.error(m, k, "expected an integer");
                continue;
            }
            out.put(k, m.getInt(k));
        }
        return out;
    }
}
