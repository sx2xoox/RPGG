package gg.resona.cosmetic.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.cosmetic.model.MountDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Set;

/**
 * {@code content/mounts/*.yml}. Format: docs/modules/diversity_cosmetics.md §7.2. Speed and jump are shared by every
 * mount (module config), so a per-mount {@code speed}/{@code jump} is an error: it would make one mount the right answer.
 */
public final class MountParser implements ContentParser<MountDef> {

    private static final Set<String> KEYS = Set.of("model", "stride", "scale", "seat", "speed", "jump");

    @Override
    public MountDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Common.Base b = Common.parse(s, ctx, KEYS);
        String model = Common.model(s, ctx, "model", ctx.string(s, "model", "mount/" + id));
        List<String> stride = s.contains("stride") ? Common.models(s, ctx, "stride", 2, 4) : List.of(model);
        for (String k : List.of("speed", "jump")) {
            if (s.contains(k)) ctx.error(s, k, k + " is shared by every mount (modules/cosmetic.yml mounts." + k + "); remove it");
        }
        double scale = Common.range(s, ctx, "scale", 1.0, 0.5, 2.0);
        double seat = Common.range(s, ctx, "seat", 1.0, 0, 3);
        return new MountDef(id, b.name(), b.description(), b.rarity(), b.region(), b.item(), b.sources(), b.hidden(), b.order(),
                model, stride, scale, seat);
    }
}
