package gg.resona.profession.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.profession.model.FishEntry;
import gg.resona.profession.model.FishTableDef;
import gg.resona.profession.model.GatheringDef;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.Yield;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * {@code content/gathering_nodes/*.yml}: block nodes and zone fishing tables (see docs/modules/profession.md §3).
 * Item and zone references are checked by {@link ProfessionValidator}.
 */
public final class GatheringParser implements ContentParser<GatheringDef> {

    public static final int MAX_TIER = 8;

    private final Blocks blocks;

    public GatheringParser(Blocks blocks) {
        this.blocks = blocks;
    }

    @Override
    public GatheringDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String zone = ctx.requireString(s, "zone").trim().toLowerCase(Locale.ROOT);
        String type = ctx.string(s, "type", "node").trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "node" -> node(id, zone, s, ctx);
            case "fishing" -> fishing(id, zone, s, ctx);
            default -> {
                ctx.error(s, "type", "expected node or fishing");
                yield null;
            }
        };
    }

    private NodeDef node(String id, String zone, ConfigurationSection s, ContentContext ctx) {
        Profession prof = Profession.parse(ctx.requireString(s, "profession"));
        if (prof == null || !prof.gathering() || prof == Profession.FISHING) {
            ctx.error(s, "profession", "expected mining, woodcutting or herbalism");
            return null;
        }
        int tier = ctx.requireInt(s, "tier", 1, MAX_TIER);
        int level = ctx.requireInt(s, "level", 1, 100);
        Set<Material> blockSet = new LinkedHashSet<>();
        for (String raw : ctx.strings(s, "blocks")) {
            Material m = blocks.block(raw);
            if (m == null) ctx.error(s, "blocks", "unknown block '" + raw + "'");
            else blockSet.add(m);
        }
        if (blockSet.isEmpty()) ctx.error(s, "blocks", "at least one block is required");

        Material display = null;
        if (s.contains("display")) {
            display = blocks.block(s.getString("display"));
            if (display == null) ctx.error(s, "display", "unknown block '" + s.getString("display") + "'");
        }
        NodeDef.Depleted mode;
        Material depleted = null;
        String rawDepleted = ctx.string(s, "depleted", display != null ? "real" : "air").trim().toLowerCase(Locale.ROOT);
        switch (rawDepleted) {
            case "real" -> mode = NodeDef.Depleted.REAL;
            case "stripped" -> {
                mode = NodeDef.Depleted.STRIPPED;
                for (Material b : blockSet) {
                    if (stripped(b) == null) ctx.error(s, "depleted", "'" + b.getKey().getKey() + "' has no stripped variant");
                }
            }
            default -> {
                mode = NodeDef.Depleted.MATERIAL;
                depleted = blocks.block(rawDepleted);
                if (depleted == null) {
                    ctx.error(s, "depleted", "expected real, stripped or a block");
                    depleted = Material.AIR;
                }
            }
        }
        if (mode == NodeDef.Depleted.REAL && display == null) {
            ctx.error(s, "depleted", "'real' only makes sense with a display look (the node would look unchanged)");
        }
        double density = ctx.number(s, "density", 1);
        if (density <= 0 || density > 1) ctx.error(s, "density", "must be in (0, 1]");
        boolean exposed = ctx.bool(s, "exposed", display != null);
        int minY = ctx.integer(s, "min_y", -64);
        int maxY = ctx.integer(s, "max_y", 320);
        if (minY > maxY) ctx.error(s, "min_y", "min_y is above max_y");
        int respawn = ctx.requireInt(s, "respawn", 5, 3600);
        double seconds = ctx.number(s, "gather_time", 3);
        if (seconds < 0.5 || seconds > 30) ctx.error(s, "gather_time", "must be 0.5..30 seconds");
        int xp = ctx.requireInt(s, "xp", 1, 100_000);
        List<Yield> yields = new ArrayList<>();
        for (ConfigurationSection y : ctx.sectionList(s, "yields")) {
            Yield parsed = parseYield(y, ctx);
            if (parsed != null) yields.add(parsed);
        }
        if (yields.stream().noneMatch(y -> !y.rare() && y.chance() >= 1)) {
            ctx.error(s, "yields", "needs one guaranteed (chance 1) common yield");
        }
        boolean sparkle = ctx.bool(s, "sparkle", display != null);
        return new NodeDef(id, zone, prof, tier, level, blockSet, display, mode, depleted, Math.max(1e-6, Math.min(1, density)),
                exposed, minY, maxY, respawn, Math.max(0.5, seconds), xp, yields, sparkle);
    }

    private static Yield parseYield(ConfigurationSection y, ContentContext ctx) {
        List<String> items = new ArrayList<>(ctx.strings(y, "items"));
        if (y.contains("item")) items.add(0, ctx.requireString(y, "item"));
        if (items.isEmpty()) {
            ctx.error(y, "item", "required");
            return null;
        }
        int min = ctx.integer(y, "min", ctx.integer(y, "amount", 1));
        int max = ctx.integer(y, "max", Math.max(min, ctx.integer(y, "amount", min)));
        if (min < 1 || max < min || max > 64) {
            ctx.error(y, "min", "amounts must satisfy 1 <= min <= max <= 64");
            return null;
        }
        double chance = ctx.number(y, "chance", 1);
        if (chance <= 0 || chance > 1) {
            ctx.error(y, "chance", "must be in (0, 1]");
            return null;
        }
        return new Yield(items, min, max, chance, ctx.bool(y, "rare", false));
    }

    private FishTableDef fishing(String id, String zone, ConfigurationSection s, ContentContext ctx) {
        int tier = ctx.requireInt(s, "tier", 1, MAX_TIER);
        int level = ctx.integer(s, "level", 1);
        List<FishEntry> fish = entries(s, "fish", false, ctx);
        List<FishEntry> junk = entries(s, "junk", false, ctx);
        List<FishEntry> treasure = entries(s, "treasure", true, ctx);
        if (fish.isEmpty()) ctx.error(s, "fish", "a fishing table needs fish");
        if (fish.stream().noneMatch(f -> f.level() <= Math.max(1, level))) {
            ctx.error(s, "fish", "no fish is catchable at the table level " + level);
        }
        double junkChance = ctx.number(s, "junk_chance", 0.1);
        double treasureChance = ctx.number(s, "treasure_chance", 0.02);
        if (junkChance < 0 || junkChance > 0.5) ctx.error(s, "junk_chance", "must be 0..0.5");
        if (treasureChance < 0 || treasureChance > 0.25) ctx.error(s, "treasure_chance", "must be 0..0.25");
        if (junkChance > 0 && junk.isEmpty()) ctx.error(s, "junk", "junk_chance > 0 needs junk entries");
        if (treasureChance > 0 && treasure.isEmpty()) ctx.error(s, "treasure", "treasure_chance > 0 needs treasure entries");
        return new FishTableDef(id, zone, tier, Math.max(1, level), fish, junk, treasure, junkChance, treasureChance);
    }

    private static List<FishEntry> entries(ConfigurationSection s, String key, boolean tables, ContentContext ctx) {
        List<FishEntry> out = new ArrayList<>();
        for (ConfigurationSection e : ctx.sectionList(s, key)) {
            String item = e.getString("item");
            String table = e.getString("table");
            if ((item == null) == (table == null)) {
                ctx.error(e, "item", tables ? "set exactly one of item or table" : "item is required");
                continue;
            }
            if (table != null && !tables) {
                ctx.error(e, "table", "loot tables are only allowed for treasure");
                continue;
            }
            int min = ctx.integer(e, "min", 1);
            int max = ctx.integer(e, "max", min);
            if (min < 1 || max < min || max > 64) {
                ctx.error(e, "min", "amounts must satisfy 1 <= min <= max <= 64");
                continue;
            }
            double weight = ctx.number(e, "weight", 1);
            if (weight <= 0) {
                ctx.error(e, "weight", "must be > 0");
                continue;
            }
            int level = ctx.integer(e, "level", 1);
            int xp = ctx.integer(e, "xp", 0);
            if (xp < 0) ctx.error(e, "xp", "must be >= 0");
            out.add(new FishEntry(item, table, min, max, weight, Math.max(1, level), Math.max(0, xp)));
        }
        return out;
    }

    /** Stripped log/wood/stem variant, or null. */
    public static Material stripped(Material log) {
        String n = log.name();
        if (n.startsWith("STRIPPED_")) return null;
        if (!(n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM") || n.endsWith("_HYPHAE") || n.equals("BAMBOO_BLOCK"))) return null;
        return Material.getMaterial("STRIPPED_" + n);
    }
}
