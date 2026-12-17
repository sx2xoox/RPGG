package gg.resona.mob.content;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.mob.model.AffixMechanic;
import gg.resona.mob.model.MobAffixDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Parses {@code content/mob_affixes/*.yml}. */
public final class MobAffixParser implements ContentParser<MobAffixDef> {

    @Override
    public MobAffixDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        AffixMechanic mechanic = ctx.enumValue(s, "mechanic", AffixMechanic.class, null);
        if (mechanic == null) {
            if (!s.contains("mechanic")) ctx.error(s, "mechanic", "required mechanic missing");
            return null;
        }
        String color = Fields.lowerId(s.getString("color", "accent"));
        if (!PaletteNames.has(color)) {
            ctx.error(s, "color", "unknown palette color '" + color + "'");
            color = "accent";
        }
        Set<MobRank> ranks = EnumSet.noneOf(MobRank.class);
        List<String> rawRanks = ctx.strings(s, "ranks");
        if (rawRanks.isEmpty()) {
            ranks.add(MobRank.ELITE);
            ranks.add(MobRank.CHAMPION);
        }
        for (String r : rawRanks) {
            try {
                MobRank rank = MobRank.valueOf(r.trim().toUpperCase(Locale.ROOT));
                if (rank == MobRank.NORMAL) ctx.error(s, "ranks", "normal mobs do not roll affixes");
                else ranks.add(rank);
            } catch (IllegalArgumentException e) {
                ctx.error(s, "ranks", "unknown rank '" + r + "'");
            }
        }
        double weight = Fields.num(ctx, s, "weight", 10, 0, 10000);
        Map<String, Double> params = new HashMap<>(mechanic.defaults());
        ConfigurationSection p = ctx.section(s, "params");
        if (p != null) {
            for (String k : p.getKeys(false)) {
                if (!mechanic.defaults().containsKey(k)) {
                    ctx.error(p, k, "unknown parameter for " + mechanic.name().toLowerCase(Locale.ROOT)
                            + " (" + String.join(", ", mechanic.defaults().keySet()) + ")");
                    continue;
                }
                params.put(k, Fields.num(ctx, p, k, mechanic.defaults().get(k), 0, 1000));
            }
        }
        validate(ctx, s, mechanic, params);
        List<String> excludes = ctx.strings(s, "excludes").stream().map(Fields::lowerId).toList();
        return new MobAffixDef(id, name, mechanic, color, ranks, weight, params, excludes, Fields.particle(ctx, s, "aura", 2));
    }

    private static void validate(ContentContext ctx, ConfigurationSection s, AffixMechanic m, Map<String, Double> p) {
        switch (m) {
            case VAMPIRIC -> bound(ctx, s, p, "leech", 0, 1);
            case REFLECT -> bound(ctx, s, p, "percent", 0, 1);
            case IRON_SKIN -> bound(ctx, s, p, "reduction", 0, 0.9);
            case SHIELDING -> {
                bound(ctx, s, p, "percent", 0.01, 2);
                bound(ctx, s, p, "cooldown", 2, 120);
            }
            case SPLITTING -> {
                bound(ctx, s, p, "count", 1, 6);
                bound(ctx, s, p, "hp", 0.05, 1);
                bound(ctx, s, p, "scale", 0.2, 1);
            }
            case SUMMONER -> {
                bound(ctx, s, p, "count", 1, 6);
                bound(ctx, s, p, "max", 1, 12);
                bound(ctx, s, p, "cooldown", 2, 120);
            }
            case FROST_AURA -> {
                bound(ctx, s, p, "radius", 1, 16);
                bound(ctx, s, p, "interval", 0.25, 10);
            }
            case FIRE_TRAIL -> {
                bound(ctx, s, p, "radius", 0.5, 4);
                bound(ctx, s, p, "duration", 0.5, 20);
            }
            case TELEPORTING -> {
                bound(ctx, s, p, "cooldown", 2, 120);
                bound(ctx, s, p, "range", 4, 48);
            }
            case BERSERK -> {
                bound(ctx, s, p, "damage", 0, 5);
                bound(ctx, s, p, "speed", 0, 2);
            }
        }
    }

    private static void bound(ContentContext ctx, ConfigurationSection s, Map<String, Double> p, String k, double lo, double hi) {
        double v = p.get(k);
        if (v < lo || v > hi) ctx.error(s, "params." + k, "value " + v + " out of range [" + lo + ", " + hi + "]");
    }
}
