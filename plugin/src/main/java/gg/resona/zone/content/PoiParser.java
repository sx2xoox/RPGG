package gg.resona.zone.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.zone.model.PoiDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Set;

/** Parses {@code content/points_of_interest/*.yml}. Format: {@code docs/modules/zone.md} §3.3. */
public final class PoiParser implements ContentParser<PoiDef> {

    private static final Set<String> KEYS = Set.of("name", "zone", "world", "location", "radius", "height", "codex",
            "discovery_xp", "hidden", "description");

    @Override
    public PoiDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        for (String k : s.getKeys(false)) {
            if (!KEYS.contains(k)) ctx.warn(s, k, "unknown key");
        }
        String name = ctx.requireString(s, "name");
        String zone = Yaml.id(s.getString("zone"));
        if (zone == null) ctx.error(s, "zone", "required zone id missing");
        String world = s.getString("world");
        if (world != null && world.isBlank()) world = null;
        double[] loc = Yaml.numbers(ctx, s, "location", 2, 3);
        if (loc == null) {
            if (!s.contains("location")) ctx.error(s, "location", "required location [x, z] or [x, y, z] missing");
            return null;
        }
        double x = loc[0], y = loc.length == 3 ? loc[1] : Double.NaN, z = loc.length == 3 ? loc[2] : loc[1];
        double radius = ctx.number(s, "radius", 12);
        if (radius < 2 || radius > 128) {
            ctx.error(s, "radius", "radius must be within 2..128");
            radius = Math.clamp(radius, 2, 128);
        }
        double height = ctx.number(s, "height", 24);
        if (height <= 0) {
            ctx.error(s, "height", "height must be positive");
            height = 24;
        }
        String codex = Yaml.id(s.getString("codex"));
        long xp = ctx.integer(s, "discovery_xp", 0);
        if (xp < 0) {
            ctx.error(s, "discovery_xp", "must be >= 0");
            xp = 0;
        }
        return new PoiDef(id, name, zone, world, x, y, z, radius, height, codex, xp, ctx.bool(s, "hidden", false),
                ctx.strings(s, "description"));
    }
}
