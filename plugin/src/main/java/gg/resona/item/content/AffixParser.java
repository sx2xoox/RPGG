package gg.resona.item.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.AffixTier;
import gg.resona.item.model.ArmorType;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.WeaponType;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parses {@code content/affixes/*.yml}. */
public final class AffixParser implements ContentParser<AffixDef> {

    static final Set<String> WEIGHT_KEYS = new HashSet<>();

    static {
        WEIGHT_KEYS.add("any");
        for (WeaponType w : WeaponType.values()) WEIGHT_KEYS.add(w.id());
        for (ArmorType a : ArmorType.values()) WEIGHT_KEYS.add(a.id());
        for (EquipSlot s : EquipSlot.values()) WEIGHT_KEYS.add(s.id());
        for (ItemCategory c : ItemCategory.values()) if (c.isGear()) WEIGHT_KEYS.add(c.id());
    }

    @Override
    public AffixDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        AffixKind kind = ctx.enumValue(s, "kind", AffixKind.class, null);
        if (kind == null) {
            ctx.error(s, "kind", "required (prefix, suffix, implicit, unique)");
            return null;
        }
        String rawStat = ctx.requireString(s, "stat");
        Stat stat = rawStat.isEmpty() ? null : Parse.stat(ctx, s, "stat", rawStat);
        if (stat == null) return null;
        if (stat == Stat.WEAPON_DAMAGE_MIN || stat == Stat.WEAPON_DAMAGE_MAX) {
            ctx.error(s, "stat", "weapon damage comes from the base roll, not affixes");
            return null;
        }

        Map<String, Double> weights = new LinkedHashMap<>();
        ConfigurationSection ws = ctx.section(s, "weights");
        if (ws != null) {
            for (String k : ws.getKeys(false)) {
                if (!WEIGHT_KEYS.contains(k)) {
                    ctx.error(ws, k, "unknown weight key (use weapon/armor type, slot, gear category or any)");
                    continue;
                }
                double w = ctx.number(ws, k, 0);
                if (w < 0) ctx.error(ws, k, "negative weight");
                weights.put(k, Math.max(0, w));
            }
        }
        if (kind.isRandom() && !ctx.bool(s, "retired", false) && weights.values().stream().noneMatch(w -> w > 0)) {
            ctx.error(s, "weights", "random affix with no positive weight can never roll");
        }

        List<AffixTier> tiers = new ArrayList<>();
        List<ConfigurationSection> ts = ctx.sectionList(s, "tiers");
        int prevLevel = 0;
        double prevMax = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < ts.size(); i++) {
            ConfigurationSection t = ts.get(i);
            int lvl = ctx.requireInt(t, "ilvl", 1, 150);
            double min = ctx.number(t, "min", 0), max = ctx.number(t, "max", min);
            if (max < min) ctx.error(t, "max", "max < min");
            if (lvl < prevLevel) ctx.error(t, "ilvl", "tiers must be in ascending item level");
            if (max < prevMax) ctx.warn(t, "max", "tier is weaker than the previous tier");
            if (stat.format() == Stat.Format.PERCENT && max > 2) {
                ctx.error(t, "max", "percent stats are fractions (0.05 = 5%)");
            }
            if (min <= 0) ctx.error(t, "min", "affix values must be positive");
            tiers.add(new AffixTier(i + 1, lvl, min, max));
            prevLevel = lvl;
            prevMax = max;
        }
        if (tiers.isEmpty()) {
            ctx.error(s, "tiers", "at least one tier required");
            return null;
        }
        if (kind.isRandom() && tiers.size() != 5) ctx.error(s, "tiers", "prefix/suffix affixes need exactly 5 tiers");
        if (tiers.size() > 5) ctx.error(s, "tiers", "at most 5 tiers");

        String group = Parse.lower(ctx.string(s, "group", stat.id()));
        String name = s.getString("name");
        if (kind.isRandom() && (name == null || name.isBlank())) ctx.error(s, "name", "random affixes need a display name");
        return new AffixDef(id, kind, stat, name, Map.copyOf(weights), List.copyOf(tiers), group);
    }
}
