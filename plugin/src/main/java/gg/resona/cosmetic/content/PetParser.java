package gg.resona.cosmetic.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.cosmetic.model.PetDef;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Set;

/** {@code content/pets/*.yml}. Format: docs/modules/diversity_cosmetics.md §7.1. */
public final class PetParser implements ContentParser<PetDef> {

    private static final Set<String> KEYS = Set.of("model", "frames", "frame-ticks", "movement", "scale", "height", "offset",
            "speed", "sound");

    @Override
    public PetDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        Common.Base b = Common.parse(s, ctx, KEYS);
        String model = Common.model(s, ctx, "model", ctx.string(s, "model", "pet/" + id));
        List<String> frames = s.contains("frames") ? Common.models(s, ctx, "frames", 1, 4) : List.of(model);
        int frameTicks = ctx.integer(s, "frame-ticks", 10);
        if (frameTicks < 2 || frameTicks > 200) {
            ctx.error(s, "frame-ticks", "frame-ticks must be 2..200");
            frameTicks = Math.clamp(frameTicks, 2, 200);
        }
        PetDef.Movement movement = ctx.enumValue(s, "movement", PetDef.Movement.class, PetDef.Movement.WALK);
        double scale = Common.range(s, ctx, "scale", 1.0, 0.2, 2.0);
        double height = Common.range(s, ctx, "height", movement == PetDef.Movement.HOVER ? 1.2 : 0, 0, 3);
        double side = -0.9;
        double back = -0.6;
        List<?> off = s.getList("offset");
        if (off != null) {
            if (off.size() == 2 && off.get(0) instanceof Number a && off.get(1) instanceof Number c) {
                side = a.doubleValue();
                back = c.doubleValue();
                if (Math.abs(side) > 3 || Math.abs(back) > 3 || Math.hypot(side, back) < 0.5) {
                    ctx.error(s, "offset", "offset must be within 3 blocks and at least 0.5 from the owner");
                    side = -0.9;
                    back = -0.6;
                }
            } else {
                ctx.error(s, "offset", "offset must be [side, forward]");
            }
        }
        double speed = Common.range(s, ctx, "speed", 0.45, 0.1, 1.5);
        String sound = ctx.string(s, "sound", "");
        if (!sound.isEmpty() && !sound.matches("[a-z0-9_.]+")) ctx.error(s, "sound", "sound must be a vanilla sound key");
        return new PetDef(id, b.name(), b.description(), b.rarity(), b.region(), b.item(), b.sources(), b.hidden(), b.order(),
                model, frames, frameTicks, movement, scale, height, side, back, speed, sound);
    }
}
