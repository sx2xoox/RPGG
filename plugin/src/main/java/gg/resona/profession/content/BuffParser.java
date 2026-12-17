package gg.resona.profession.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.profession.model.BuffDef;
import gg.resona.profession.model.BuffKind;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.Map;

/**
 * {@code content/buffs/*.yml} — the entry id is the item id that grants the buff:
 * <pre>
 * grilled_crucian:
 *   kind: food            # food | elixir
 *   duration: 1800        # seconds (counted while online)
 *   stats: {damage_percent: 0.01, crit_damage: 0.02}
 * </pre>
 */
public final class BuffParser implements ContentParser<BuffDef> {

    @Override
    public BuffDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        BuffKind kind = ctx.enumValue(s, "kind", BuffKind.class, null);
        if (kind == null) {
            if (!s.contains("kind")) ctx.error(s, "kind", "required (food or elixir)");
            return null;
        }
        int seconds = ctx.requireInt(s, "duration", 10, 86_400);
        Map<Stat, Double> stats = new EnumMap<>(Stat.class);
        ConfigurationSection ss = ctx.section(s, "stats");
        if (ss != null) {
            for (String k : ss.getKeys(false)) {
                Stat stat;
                try {
                    stat = Stat.parse(k);
                } catch (IllegalArgumentException e) {
                    ctx.error(ss, k, "unknown stat '" + k + "'");
                    continue;
                }
                double v = ctx.number(ss, k, 0);
                if (v == 0) {
                    ctx.error(ss, k, "a zero bonus does nothing");
                    continue;
                }
                if (stat.format() == Stat.Format.PERCENT && Math.abs(v) > 1) {
                    ctx.error(ss, k, "percent stats are fractions (0.05 = 5%)");
                    continue;
                }
                stats.put(stat, v);
            }
        }
        if (stats.isEmpty()) ctx.error(s, "stats", "a buff needs at least one stat");
        return new BuffDef(id, kind, seconds, stats);
    }
}
