package gg.resona.activity.content;

import gg.resona.activity.model.RaceDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** {@code content/races/*.yml} (docs/modules/diversity_activities.md §6). */
public final class RaceParser implements ContentParser<RaceDef> {

    @Override
    public RaceDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String zone = ctx.requireString(s, "zone");
        RaceDef.Mode mode = ctx.enumValue(s, "mode", RaceDef.Mode.class, RaceDef.Mode.ANY);
        RaceDef.Point start = point(ctx.section(s, "start"), ctx, s, "start");
        if (start == null) return null;
        List<RaceDef.Point> cps = new ArrayList<>();
        List<Map<?, ?>> raw = s.getMapList("checkpoints");
        for (int i = 0; i < raw.size(); i++) {
            ConfigurationSection c = s.createSection("__cp" + i, raw.get(i));
            RaceDef.Point p = point(c, ctx, s, "checkpoints[" + i + "]");
            if (p != null) cps.add(p);
            s.set("__cp" + i, null);
        }
        if (cps.size() < 3) ctx.error(s, "checkpoints", "a course needs at least 3 checkpoints");
        if (cps.size() > 40) ctx.error(s, "checkpoints", "at most 40 checkpoints");
        List<Integer> medals = s.getIntegerList("medals");
        if (medals.size() != 3 || !(medals.get(0) < medals.get(1) && medals.get(1) < medals.get(2))) {
            ctx.error(s, "medals", "medals must be [gold, silver, bronze] seconds, increasing");
            medals = List.of(60, 90, 120);
        }
        double radius = ctx.number(s, "radius", 4);
        if (radius < 2 || radius > 12) ctx.error(s, "radius", "radius out of range [2, 12]");
        int laps = ctx.integer(s, "laps", 1);
        if (laps < 1 || laps > 5) ctx.error(s, "laps", "laps out of range [1, 5]");
        int level = ctx.integer(s, "level", 1);
        if (level < 1 || level > 100) ctx.error(s, "level", "level out of range [1, 100]");
        return new RaceDef(id, name, zone, mode, start, (float) ctx.number(ctx.section(s, "start"), "yaw", 0), cps,
                Math.clamp(radius, 2, 12), Math.clamp(laps, 1, 5),
                new long[]{medals.get(0) * 1000L, medals.get(1) * 1000L, medals.get(2) * 1000L},
                Math.clamp(level, 1, 100), RewardParse.parse(s, "rewards", ctx), ctx.strings(s, "description"));
    }

    /** {@code {at: [x, z]}} / {@code {at: [x, y, z]}} / {@code {poi: id, offset: [dx, dz]}}. */
    static RaceDef.Point point(ConfigurationSection c, ContentContext ctx, ConfigurationSection parent, String key) {
        if (c == null) {
            ctx.error(parent, key, "missing point");
            return null;
        }
        String poi = c.getString("poi");
        List<Double> v = c.getDoubleList(poi != null ? "offset" : "at");
        if (poi == null && !c.contains("at")) {
            ctx.error(parent, key, "point needs at: [x, z] or poi: id");
            return null;
        }
        if (v.isEmpty() && poi != null) v = List.of(0.0, 0.0);
        if (v.size() == 2) return new RaceDef.Point(poi, v.get(0), v.get(1), Double.NaN);
        if (v.size() == 3) return new RaceDef.Point(poi, v.get(0), v.get(2), v.get(1));
        ctx.error(parent, key, "point coordinates must be [x, z] or [x, y, z]");
        return null;
    }
}
