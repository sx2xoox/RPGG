package gg.resona.clazz.talent;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parses {@code content/talents/*.yml}. Graph rules are checked by {@link TalentGraph#validate}. */
public final class TalentParser implements ContentParser<TalentNode> {

    public static final Set<String> CATEGORIES = Set.of("offense", "defense", "utility", "mastery", "keystone", "synergy");

    @Override
    public TalentNode parse(String id, ConfigurationSection s, ContentContext ctx) {
        String classId = EffectParser.lower(ctx.requireString(s, "class"));
        String spec = s.contains("spec") ? EffectParser.lower(s.getString("spec")) : null;
        boolean synergy = ctx.bool(s, "synergy", false);
        String name = ctx.requireString(s, "name");
        String flavor = s.getString("flavor");
        String category = EffectParser.lower(s.getString("category", synergy ? "synergy" : "offense"));
        if (!CATEGORIES.contains(category)) {
            ctx.error(s, "category", "unknown category '" + category + "' " + CATEGORIES);
            category = "offense";
        }
        if (synergy && !category.equals("synergy")) ctx.error(s, "category", "synergies use category synergy");
        if (!synergy && category.equals("synergy")) ctx.error(s, "category", "category synergy is for synergies");
        int tier = ctx.requireInt(s, "tier", 1, TalentNode.CLASS_TIERS);
        int column = ctx.requireInt(s, "column", 0, TalentNode.COLUMNS - 1);
        int maxRank = synergy ? 1 : ctx.requireInt(s, "max_rank", 1, TalentNode.MAX_RANK);
        if (synergy && s.contains("max_rank") && s.getInt("max_rank") != 1) ctx.error(s, "max_rank", "synergies have one rank");

        Map<String, Integer> requires = new LinkedHashMap<>();
        if (s.isConfigurationSection("requires")) {
            ConfigurationSection r = s.getConfigurationSection("requires");
            for (String k : r.getKeys(false)) {
                int rank = r.getInt(k, 1);
                requires.put(EffectParser.lower(k), rank);
            }
        } else {
            for (String k : ctx.strings(s, "requires")) requires.put(EffectParser.lower(k), 1);
        }
        for (String k : requires.keySet()) {
            if (!ContentManager.ID_PATTERN.matcher(k).matches()) ctx.error(s, "requires", "invalid id '" + k + "'");
        }
        List<String> skills = List.copyOf(EffectParser.ids(ctx, s, "skills"));
        List<TalentEffect> effects = EffectParser.effects(ctx, s, "effects");
        if (effects.isEmpty()) ctx.error(s, "effects", "talent has no effects");
        return new TalentNode(id, classId, spec, synergy, name, flavor, category, tier, column, maxRank, java.util.Collections.unmodifiableMap(requires),
                skills, effects);
    }
}
