package gg.resona.activity.content;

import gg.resona.activity.model.MilestoneDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

/** {@code content/explore_milestones/*.yml} (docs/modules/diversity_activities.md §4). */
public final class MilestoneParser implements ContentParser<MilestoneDef> {

    @Override
    public MilestoneDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        MilestoneDef.Kind kind = ctx.enumValue(s, "kind", MilestoneDef.Kind.class, null);
        if (kind == null) {
            ctx.error(s, "kind", "kind must be pois, zones or lore");
            return null;
        }
        String region = ctx.string(s, "region", "");
        if (kind == MilestoneDef.Kind.POIS && region.isEmpty()) ctx.error(s, "region", "pois milestones need a region (zone id)");
        if (kind != MilestoneDef.Kind.POIS && !region.isEmpty()) ctx.warn(s, "region", "region only applies to pois milestones");
        int count = ctx.integer(s, "count", 0);
        if (count < 0) ctx.error(s, "count", "count must be >= 0 (0 = all)");
        double bonus = ctx.number(s, "xp_bonus", 0);
        if (bonus < 0 || bonus > 0.02) ctx.error(s, "xp_bonus", "xp_bonus out of range [0, 0.02]");
        return new MilestoneDef(id, ctx.requireString(s, "name"), region, kind, Math.max(0, count),
                RewardParse.parse(s, "rewards", ctx), Math.clamp(bonus, 0, 0.02), ctx.integer(s, "order", 0));
    }
}
