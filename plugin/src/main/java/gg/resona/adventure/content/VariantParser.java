package gg.resona.adventure.content;

import gg.resona.adventure.model.VariantDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

/** {@code content/mob_variants/*.yml} (docs/modules/diversity_world.md §5). */
public final class VariantParser implements ContentParser<VariantDef> {

    @Override
    public VariantDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String base = ctx.requireString(s, "base");
        VariantDef.Kind kind = ctx.enumValue(s, "kind", VariantDef.Kind.class, VariantDef.Kind.COLOUR);
        double chance = ctx.number(s, "chance", 0.005);
        if (chance <= 0 || chance > 0.2) ctx.error(s, "chance", "chance must be within (0, 0.2]");
        String glow = s.getString("glow", "none");
        String ev = s.getString("entity_variant", "none");
        VariantDef.Announce ann = ctx.enumValue(s, "announce", VariantDef.Announce.class, VariantDef.Announce.LOCAL);
        return new VariantDef(id, base, kind, chance, "none".equalsIgnoreCase(glow) ? null : glow,
                "none".equalsIgnoreCase(ev) ? null : ev, ann);
    }
}
