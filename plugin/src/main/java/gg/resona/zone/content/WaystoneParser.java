package gg.resona.zone.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.zone.model.WaystoneDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Set;

/** Parses {@code content/waystones/*.yml} and the runtime override file. Format: {@code docs/modules/zone.md} §3.2. */
public final class WaystoneParser implements ContentParser<WaystoneDef> {

    private static final Set<String> KEYS = Set.of("name", "zone", "world", "location", "facing", "map_slot", "starter",
            "palette", "build", "description");

    @Override
    public WaystoneDef parse(String id, ConfigurationSection s, ContentContext ctx) {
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
        for (double v : loc) {
            if (v != Math.rint(v)) {
                ctx.error(s, "location", "waystone coordinates must be whole block coordinates");
                return null;
            }
        }
        int x = (int) loc[0], z = (int) (loc.length == 3 ? loc[2] : loc[1]);
        int y = loc.length == 3 ? (int) loc[1] : WaystoneDef.GROUND;
        WaystoneDef.Facing facing = ctx.enumValue(s, "facing", WaystoneDef.Facing.class, WaystoneDef.Facing.SOUTH);
        int slot = ctx.integer(s, "map_slot", -1);
        String palette = Yaml.id(s.getString("palette"));
        return new WaystoneDef(id, name, zone, world, x, y, z, facing, slot, ctx.bool(s, "starter", false), palette,
                ctx.bool(s, "build", true), ctx.strings(s, "description"));
    }
}
