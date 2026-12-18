package gg.resona.activity.content;

import gg.resona.activity.model.CommissionDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.LinkedHashSet;
import java.util.List;

/** {@code content/commissions/*.yml} (docs/modules/diversity_activities.md §3). */
public final class CommissionParser implements ContentParser<CommissionDef> {

    @Override
    public CommissionDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        CommissionDef.Kind kind = ctx.enumValue(s, "kind", CommissionDef.Kind.class, null);
        if (kind == null) {
            ctx.error(s, "kind", "kind must be craft, gather or fish");
            return null;
        }
        CommissionDef.Cadence cadence = ctx.enumValue(s, "cadence", CommissionDef.Cadence.class, CommissionDef.Cadence.DAILY);
        String profession = ctx.requireString(s, "profession");
        if (kind == CommissionDef.Kind.FISH && !"fishing".equals(profession)) ctx.error(s, "profession", "fish commissions use profession fishing");
        int count = ctx.integer(s, "count", 1);
        if (count < 1 || count > 200) ctx.error(s, "count", "count out of range [1, 200]");
        List<Integer> lv = s.getIntegerList("levels");
        int min = lv.size() == 2 ? lv.get(0) : 1, max = lv.size() == 2 ? lv.get(1) : 100;
        if (lv.size() != 2 && s.contains("levels")) ctx.error(s, "levels", "levels must be [min, max]");
        if (min < 1 || max > 100 || max < min) ctx.error(s, "levels", "bad profession level range");
        int q = ctx.integer(s, "min_quality", 0);
        if (q < 0 || q > 4) ctx.error(s, "min_quality", "min_quality out of range [0, 4]");
        if (q > 0 && kind != CommissionDef.Kind.CRAFT) ctx.warn(s, "min_quality", "min_quality only applies to craft commissions");
        double len = ctx.number(s, "min_length", 0);
        if (len > 0 && kind != CommissionDef.Kind.FISH) ctx.warn(s, "min_length", "min_length only applies to fish commissions");
        List<String> text = ctx.strings(s, "text");
        if (text.isEmpty()) ctx.error(s, "text", "a commission needs the requester's note");
        return new CommissionDef(id, name, kind, cadence, profession, new LinkedHashSet<>(ctx.strings(s, "keys")),
                Math.clamp(q, 0, 4), Math.max(0, len), Math.clamp(count, 1, 200), Math.clamp(min, 1, 100), Math.clamp(max, 1, 100),
                Math.max(1, ctx.integer(s, "weight", 10)), s.getString("faction"), RewardParse.parse(s, "rewards", ctx),
                ctx.string(s, "requester", ""), text);
    }
}
