package gg.resona.adventure.content;

import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.EventType;
import gg.resona.adventure.model.RewardSpec;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/** {@code content/world_events/*.yml} (docs/modules/diversity_world.md §2.2). */
public final class WorldEventParser implements ContentParser<WorldEventDef> {

    @Override
    public WorldEventDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        EventType type = ctx.enumValue(s, "type", EventType.class, null);
        if (type == null) {
            ctx.error(s, "type", "required: shard_fall | discord_invasion | caravan_escort | rare_monster | wandering_merchant");
            return null;
        }
        List<String> zones = ctx.strings(s, "zones");
        if (zones.isEmpty()) ctx.error(s, "zones", "at least one zone");
        double weight = ctx.number(s, "weight", 10);
        int duration = ctx.integer(s, "duration", 300);
        int cooldown = ctx.integer(s, "cooldown", 1800);
        int minPlayers = ctx.integer(s, "min_players", 1);
        if (duration < 60 || duration > 3600) ctx.error(s, "duration", "60..3600 seconds");
        if (cooldown < 0) ctx.error(s, "cooldown", "must be >= 0");
        RewardSpec rewards = type.rewarded() ? Read.rewards(s, ctx) : RewardSpec.NONE;
        String key = type.id();
        ConfigurationSection p = ctx.section(s, key);
        if (p == null) {
            ctx.error(s, key, "missing '" + key + "' settings");
            return null;
        }
        EventParams params = switch (type) {
            case SHARD_FALL -> new EventParams.ShardFall(range(ctx, p, "shards", 6, 1, 16),
                    Math.clamp(ctx.number(p, "harvest", 3), 0.5, 10), range(ctx, p, "waves", 3, 0, 8),
                    range(ctx, p, "wave_size", 3, 1, 10), Read.ids(p, "mobs", ctx));
            case DISCORD_INVASION -> new EventParams.Invasion(range(ctx, p, "waves", 4, 1, 8),
                    range(ctx, p, "wave_size", 4, 1, 10), Read.ids(p, "mobs", ctx), p.getString("lieutenant"));
            case CARAVAN_ESCORT -> new EventParams.Caravan(range(ctx, p, "length", 120, 40, 400),
                    Math.clamp(ctx.number(p, "speed", 1.6), 0.5, 4), Math.max(10, ctx.number(p, "cart_hp", 100)),
                    range(ctx, p, "ambushes", 3, 0, 8), range(ctx, p, "ambush_size", 3, 1, 8), Read.ids(p, "mobs", ctx),
                    p.getString("master", "상단주"), p.getString("skin"));
            case RARE_MONSTER -> new EventParams.RareMonster(ctx.requireString(p, "mob"));
            case WANDERING_MERCHANT -> new EventParams.Merchant(ctx.requireString(p, "id"), ctx.requireString(p, "name"),
                    ctx.requireString(p, "shop"), p.getString("skin"), p.getString("fallback_skin", "steve"),
                    p.getBoolean("slim", false), p.getString("pack", "llama"), ctx.strings(p, "lines"));
        };
        return new WorldEventDef(id, type, zones, weight, duration, cooldown, minPlayers, rewards, params);
    }

    private static int range(ContentContext ctx, ConfigurationSection s, String key, int def, int min, int max) {
        int v = ctx.integer(s, key, def);
        if (v < min || v > max) {
            ctx.error(s, key, key + " must be within " + min + ".." + max);
            return Math.clamp(v, min, max);
        }
        return v;
    }
}
