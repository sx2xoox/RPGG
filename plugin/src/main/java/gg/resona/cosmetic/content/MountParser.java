package gg.resona.cosmetic.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.cosmetic.model.MountDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Set;

/** {@code content/mounts/*.yml}. Format: docs/modules/diversity_cosmetics.md §7.2. Speed is capped again at runtime. */
public final class MountParser implements ContentParser<MountDef> {

    private static final Set<String> KEYS = Set.of("model", "stride", "speed", "jump", "scale", "seat");
    public static final double MIN_SPEED = 0.18;
    public static final double MAX_SPEED = 0.34;

    @Override
    public MountDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Common.Base b = Common.parse(s, ctx, KEYS);
        String model = Common.model(s, ctx, "model", ctx.string(s, "model", "mount/" + id));
        List<String> stride = s.contains("stride") ? Common.models(s, ctx, "stride", 2, 4) : List.of(model);
        double speed = Common.range(s, ctx, "speed", 0.24, MIN_SPEED, MAX_SPEED);
        double jump = Common.range(s, ctx, "jump", 0.5, 0.3, 1.0);
        double scale = Common.range(s, ctx, "scale", 1.0, 0.5, 2.0);
        double seat = Common.range(s, ctx, "seat", 1.0, 0, 3);
        return new MountDef(id, b.name(), b.description(), b.rarity(), b.region(), b.item(), b.sources(), b.hidden(), b.order(),
                model, stride, speed, jump, scale, seat);
    }
}
