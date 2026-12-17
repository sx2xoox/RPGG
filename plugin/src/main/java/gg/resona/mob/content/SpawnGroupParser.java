package gg.resona.mob.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.mob.model.LevelRange;
import gg.resona.mob.model.SpawnGroupDef;
import gg.resona.mob.model.TimeWindow;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parses {@code content/spawn_groups/*.yml}. */
public final class SpawnGroupParser implements ContentParser<SpawnGroupDef> {

    @Override
    public SpawnGroupDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String zone = Fields.lowerId(s.getString("zone"));
        String world = s.getString("world");
        SpawnGroupDef.Region region = null;
        ConfigurationSection r = ctx.section(s, "region");
        if (r != null) {
            double[] min = Fields.doublePair(ctx, r, "min", null);
            double[] max = Fields.doublePair(ctx, r, "max", null);
            if (min == null || max == null) {
                ctx.error(s, "region", "region needs min: [x, z] and max: [x, z]");
            } else {
                region = new SpawnGroupDef.Region((int) Math.min(min[0], max[0]), (int) Math.min(min[1], max[1]),
                        (int) Math.max(min[0], max[0]), (int) Math.max(min[1], max[1]));
            }
        }
        List<SpawnGroupDef.Anchor> anchors = new ArrayList<>();
        if (s.contains("anchors")) {
            if (!s.isList("anchors")) {
                ctx.error(s, "anchors", "expected a list of [x, z] or [x, y, z]");
            } else {
                for (Object o : s.getList("anchors")) {
                    if (o instanceof List<?> l && (l.size() == 2 || l.size() == 3) && l.stream().allMatch(v -> v instanceof Number)) {
                        double x = ((Number) l.get(0)).doubleValue();
                        if (l.size() == 2) {
                            anchors.add(new SpawnGroupDef.Anchor(x, Double.NaN, ((Number) l.get(1)).doubleValue()));
                        } else {
                            anchors.add(new SpawnGroupDef.Anchor(x, ((Number) l.get(1)).doubleValue(), ((Number) l.get(2)).doubleValue()));
                        }
                    } else {
                        ctx.error(s, "anchors", "invalid anchor " + o + " (expected [x, z] or [x, y, z])");
                    }
                }
            }
        }
        if (zone == null && region == null && anchors.isEmpty()) {
            ctx.error(s, "zone", "spawn group needs a zone, a region or anchors");
        }
        double radius = Fields.num(ctx, s, "radius", anchors.isEmpty() ? 0 : 10, 0, 128);
        Map<String, Double> mobs = new LinkedHashMap<>();
        ConfigurationSection m = ctx.section(s, "mobs");
        if (m == null) {
            ctx.error(s, "mobs", "required mobs {id: weight} missing");
        } else {
            for (String k : m.getKeys(false)) mobs.put(Fields.lowerId(k), Fields.num(ctx, m, k, 1, 0.001, 10000));
            if (mobs.isEmpty()) ctx.error(s, "mobs", "no mobs listed");
        }
        LevelRange level = Fields.range(ctx, s, "level", null, 1, 200);
        int maxAlive = (int) Fields.num(ctx, s, "max_alive", 8, 1, 500);
        int perPlayer = (int) Fields.num(ctx, s, "per_player", Math.min(maxAlive, 6), 1, 500);
        int respawn = Fields.ticks(ctx, s, "respawn", 30, 1, 86400);
        double elite = Fields.num(ctx, s, "elite_chance", 0.03, 0, 1);
        double champion = Fields.num(ctx, s, "champion_chance", 0.004, 0, 1);
        if (elite + champion > 1) ctx.error(s, "elite_chance", "elite_chance + champion_chance exceeds 1");
        TimeWindow time = ctx.enumValue(s, "time", TimeWindow.class, TimeWindow.ANY);
        Set<String> biomes = new HashSet<>();
        for (String b : ctx.strings(s, "biomes")) {
            String k = Fields.lowerId(b);
            biomes.add(k.contains(":") ? k : "minecraft:" + k);
        }
        int maxLight = (int) Fields.num(ctx, s, "max_block_light", 7, -1, 15);
        int minY = (int) Fields.num(ctx, s, "min_y", -64, -2048, 2048);
        int maxY = (int) Fields.num(ctx, s, "max_y", 320, -2048, 2048);
        if (minY > maxY) ctx.error(s, "min_y", "min_y greater than max_y");
        boolean announce = ctx.bool(s, "announce", false);
        return new SpawnGroupDef(id, zone, world, region, anchors, radius, mobs, level, maxAlive, perPlayer, respawn,
                elite, champion, time, biomes, maxLight, minY, maxY, announce);
    }
}
