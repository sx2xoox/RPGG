package gg.resona.profession.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.profession.model.PerkDef;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * {@code content/professions/*.yml}:
 * <pre>
 * smithing:
 *   name: 대장 기술
 *   description: [..]
 *   icon: profession/smithing        # item model of the menu emblem
 *   fallback: anvil                   # vanilla icon while the pack lacks the model
 *   sparkle: "#e0b060"               # gathering: node sparkle colour
 *   stations: [anvil, smithing_table] # crafting: blocks that open the crafting menu
 *   perks:
 *     25:
 *       - {id: smith_fast, name: .., effect: craft_speed, value: 0.15, description: [..]}
 *       - {...}
 * </pre>
 */
public final class ProfessionParser implements ContentParser<ProfessionDef> {

    private final Blocks blocks;

    public ProfessionParser(Blocks blocks) {
        this.blocks = blocks;
    }

    @Override
    public ProfessionDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Profession type = Profession.parse(id);
        if (type == null) {
            ctx.error(s, "id", "unknown profession '" + id + "' (mining, woodcutting, herbalism, fishing, smithing, alchemy, cooking, jewelcrafting)");
            return null;
        }
        String name = ctx.requireString(s, "name");
        List<String> description = ctx.strings(s, "description");
        String icon = ctx.string(s, "icon", "profession/" + id);
        Material fallback = Material.matchMaterial(ctx.string(s, "fallback", "book"));
        if (fallback == null || fallback.isLegacy()) {
            ctx.error(s, "fallback", "unknown material '" + s.getString("fallback") + "'");
            fallback = Material.BOOK;
        }
        int sparkle = 0xF2C46D;
        String rawSparkle = s.getString("sparkle");
        if (rawSparkle != null) {
            try {
                sparkle = Integer.parseInt(rawSparkle.startsWith("#") ? rawSparkle.substring(1) : rawSparkle, 16) & 0xFFFFFF;
            } catch (NumberFormatException e) {
                ctx.error(s, "sparkle", "expected #rrggbb");
            }
        }

        Set<Material> stations = new LinkedHashSet<>();
        for (String raw : ctx.strings(s, "stations")) {
            Material m = blocks.block(raw);
            if (m == null) ctx.error(s, "stations", "unknown block '" + raw + "'");
            else stations.add(m);
        }
        if (type.crafting() && stations.isEmpty()) ctx.error(s, "stations", "a crafting profession needs at least one station block");
        if (type.gathering() && !stations.isEmpty()) ctx.warn(s, "stations", "ignored: gathering professions have no stations");

        Map<Integer, List<PerkDef>> perks = new HashMap<>();
        ConfigurationSection ps = ctx.section(s, "perks");
        for (int milestone : ProfessionDef.MILESTONES) {
            List<PerkDef> list = new ArrayList<>();
            if (ps != null) {
                for (ConfigurationSection p : ctx.sectionList(ps, String.valueOf(milestone))) {
                    PerkDef perk = perk(type, milestone, p, ctx);
                    if (perk != null) list.add(perk);
                }
            }
            if (list.size() != 2) ctx.error(s, "perks." + milestone, "each milestone needs exactly two perks (has " + list.size() + ")");
            perks.put(milestone, list);
        }
        if (ps != null) {
            for (String k : ps.getKeys(false)) {
                boolean known = false;
                for (int m : ProfessionDef.MILESTONES) if (k.equals(String.valueOf(m))) known = true;
                if (!known) ctx.error(ps, k, "milestones are 25, 50, 75 and 100");
            }
        }
        return new ProfessionDef(type, name, description, icon, fallback, stations, perks, sparkle);
    }

    private static PerkDef perk(Profession type, int milestone, ConfigurationSection p, ContentContext ctx) {
        String pid = ctx.requireString(p, "id");
        if (!pid.matches("[a-z0-9_]+")) {
            ctx.error(p, "id", "perk ids are lower_snake_case");
            return null;
        }
        PerkEffect effect = ctx.enumValue(p, "effect", PerkEffect.class, null);
        if (effect == null) {
            if (!p.contains("effect")) ctx.error(p, "effect", "required");
            return null;
        }
        if (!effect.appliesTo(type)) {
            ctx.error(p, "effect", effect.id() + " does nothing for " + type.id());
            return null;
        }
        if (effect == PerkEffect.BITE_SPEED && type != Profession.FISHING) {
            ctx.error(p, "effect", "bite_speed is a fishing perk");
            return null;
        }
        if (type == Profession.FISHING && (effect == PerkEffect.GATHER_SPEED || effect == PerkEffect.NODE_RESPAWN)) {
            ctx.error(p, "effect", effect.id() + " does nothing for fishing (no nodes)");
            return null;
        }
        double value = ctx.number(p, "value", 0);
        if (value <= 0 || value > 1) {
            ctx.error(p, "value", "must be in (0, 1]");
            return null;
        }
        return new PerkDef(pid, type, milestone, ctx.requireString(p, "name"), ctx.strings(p, "description"), effect, value);
    }
}
