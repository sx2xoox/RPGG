package gg.resona.adventure.fx;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Glyphs;
import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.world.PlateBands;
import gg.resona.ui.world.PlateLayout;
import gg.resona.ui.world.PlateStyle;
import gg.resona.ui.world.WorldPlate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Name plate of an adventure figure (wandering merchant, caravan master) in the RESONA world-plate style: the same
 * gold-trimmed, gem-capped glyph plate and distance bands as town NPCs (docs/modules/npc_presentation.md §4), so a
 * travelling trader reads like any other person in the world. The plates ride {@code vehicle}; the bands follow it
 * through {@link #follow}. Falls back to a plain text display while the pack's plate glyphs are missing. Main thread.
 */
public final class EventPlate {

    /** NPC distance bands A–D (modules/npc.yml): plate scale per band keeps the plate about the same size on screen. */
    private static final double[] EDGES = {0, 4, 8, 16, 32};
    private static final float[] SCALES = {0.37f, 0.74f, 1.47f, 2.95f};

    private final ResonaPlugin plugin;
    private final String key;
    private final Spec spec;
    private final WorldPlate[] plates;
    private final TextDisplay fallback;

    /**
     * What the plate shows.
     *
     * @param name       first row (heading face)
     * @param secondTint colour of the second row
     * @param widest     the widest second row the plate will ever show (fixes the plate width), or null for one row
     * @param gem        gem glyph at both ends ({@code plate.gem.merchant})
     * @param pointer    pointer kind under the plate ({@code merchant}), or null
     * @param icon       role icon of the second row ({@code plate.icon.merchant@role}), or null
     */
    public record Spec(Component name, TextColor secondTint, @Nullable Component widest, String gem, @Nullable String pointer,
                       @Nullable String icon) {
    }

    private EventPlate(ResonaPlugin plugin, String key, Spec spec, WorldPlate[] plates, TextDisplay fallback) {
        this.plugin = plugin;
        this.key = key;
        this.spec = spec;
        this.plates = plates;
        this.fallback = fallback;
    }

    /**
     * Spawns the banded plates on {@code vehicle} with their bottom edge {@code base} blocks above its passenger point.
     *
     * @param owner adventure owner tag ({@code adv:<instance>}) so restarts and chunk loads sweep leftovers
     */
    public static EventPlate spawn(ResonaPlugin plugin, Entity vehicle, String owner, Spec spec, @Nullable Component second,
                                   float base) {
        String key = "adv:plate:" + vehicle.getUniqueId();
        if (!WorldPlate.available()) {
            Component text = second == null ? spec.name : spec.name.appendNewline().append(second.color(spec.secondTint));
            TextDisplay t = Displays.text(vehicle.getLocation().add(0, base + 1.6, 0), text, 0.9f, owner);
            vehicle.addPassenger(t);
            return new EventPlate(plugin, key, spec, new WorldPlate[0], t);
        }
        FontMetrics fm = FontMetrics.bundled();
        WorldPlate[] out = new WorldPlate[SCALES.length];
        for (int i = 0; i < SCALES.length; i++) {
            PlateLayout.Result r = PlateLayout.layout(layoutSpec(spec, second, fm), EventPlate::glyphWidth);
            out[i] = WorldPlate.spawn(vehicle.getLocation(), vehicle, key, r,
                    WorldPlate.Placement.billboard(SCALES[i], base, 0, (float) EDGES[i + 1] + 2, false),
                    t -> Displays.own(t, owner));
            if (out[i] == null) {
                for (WorldPlate p : out) if (p != null) p.remove();
                return null;
            }
        }
        PlateBands.shared(plugin).register(new PlateBands.Entry(key, vehicle.getLocation(), EDGES, 0.5, out, null).weight(2));
        return new EventPlate(plugin, key, spec, out, null);
    }

    private static PlateLayout.Spec layoutSpec(Spec s, @Nullable Component second, FontMetrics fm) {
        List<Span> name = Span.of(s.name, PlateStyle.UI_TEXT);
        String gem = Glyphs.has(s.gem) ? s.gem : null;
        String icon = s.icon != null && Glyphs.has(s.icon) ? s.icon : null;
        if (s.widest == null || second == null) {
            String ptr = pointer(s.pointer, PlateStyle.Size.SHORT);
            return new PlateLayout.Spec(PlateStyle.Size.SHORT, PlateLayout.Row.name(fm, name, null), null, gem, 0, ptr);
        }
        int widest = fm.body().width(Span.plain(Span.of(s.widest, s.secondTint))) + (icon == null ? 0 : PlateStyle.ICON_WIDTH + PlateStyle.ICON_GAP);
        return new PlateLayout.Spec(PlateStyle.Size.TALL, PlateLayout.Row.name(fm, name, null),
                PlateLayout.Row.second(fm, Span.of(second, s.secondTint), icon), gem, widest, pointer(s.pointer, PlateStyle.Size.TALL));
    }

    private static String pointer(String kind, PlateStyle.Size size) {
        if (kind == null) return null;
        String g = PlateStyle.pointer(kind, size);
        return Glyphs.has(g) ? g : null;
    }

    private static int glyphWidth(String name) {
        return Glyphs.get(name).width();
    }

    /** Rewrites the second row (the plate keeps its width). */
    public void second(Component second) {
        if (fallback != null) {
            if (fallback.isValid()) fallback.text(spec.name.appendNewline().append(second.color(spec.secondTint)));
            return;
        }
        FontMetrics fm = FontMetrics.bundled();
        for (WorldPlate p : plates) {
            if (p == null || !p.valid()) continue;
            p.front(PlateLayout.layout(layoutSpec(spec, second, fm), p.layout().width(), EventPlate::glyphWidth));
        }
    }

    /** Moves the distance bands with a moving vehicle (the plates themselves ride it). */
    public void follow(Location at) {
        if (fallback == null) PlateBands.shared(plugin).move(key, at);
    }

    public void remove() {
        if (fallback != null) {
            Displays.remove(fallback);
            return;
        }
        PlateBands.shared(plugin).unregister(key);
        for (WorldPlate p : plates) if (p != null) p.remove();
    }
}
