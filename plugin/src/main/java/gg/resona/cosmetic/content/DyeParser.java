package gg.resona.cosmetic.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.cosmetic.model.DyeDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Set;

/** {@code content/dyes/*.yml}. Format: docs/modules/diversity_cosmetics.md §7.3. */
public final class DyeParser implements ContentParser<DyeDef> {

    private static final Set<String> KEYS = Set.of("family", "color", "ramp", "tone");

    @Override
    public DyeDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Common.Base b = Common.parse(s, ctx, KEYS);
        DyeDef.Family family = ctx.enumValue(s, "family", DyeDef.Family.class, DyeDef.Family.NEUTRAL);
        String hex = ctx.requireString(s, "color");
        int color = 0x808080;
        if (hex != null) {
            if (hex.matches("#[0-9a-fA-F]{6}")) color = Integer.parseInt(hex.substring(1), 16);
            else ctx.error(s, "color", "color must be #rrggbb");
        }
        String ramp = ctx.requireString(s, "ramp");
        int tone = ctx.integer(s, "tone", 0);
        if (tone < 0 || tone > 7) ctx.error(s, "tone", "tone must be 0..7");
        return new DyeDef(id, b.name(), b.description(), b.rarity(), b.region(), b.item(), b.sources(), b.hidden(), b.order(),
                family, color, ramp == null ? "" : ramp, tone);
    }
}
