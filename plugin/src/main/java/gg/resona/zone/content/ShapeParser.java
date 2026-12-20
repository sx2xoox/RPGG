package gg.resona.zone.content;

import gg.resona.core.content.ContentContext;
import gg.resona.zone.model.CuboidShape;
import gg.resona.zone.model.CylinderShape;
import gg.resona.zone.model.PolygonShape;
import gg.resona.zone.model.RingShape;
import gg.resona.zone.model.Shape;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;

/**
 * Parses a {@code shape} section:
 * <pre>
 * {type: ring, center: [x, z], inner: 80, outer: 400}            # outer may be "infinite"
 * {type: cuboid, min: [x, y, z], max: [x, y, z]}                  # inclusive block corners
 * {type: cylinder, center: [x, z], radius: 12, min_y: 60, max_y: 90}
 * {type: polygon, points: [[x, z], [x, z], [x, z], ...], min_y: 0, max_y: 255}
 * {type: layout, region: ashen_mire, min_y: 165}                 # a world/layout.yml region (docs/WORLD.md §11.1)
 * </pre>
 * {@code min_y}/{@code max_y} are inclusive block heights and optional (unbounded) except for cuboids.
 */
public final class ShapeParser {

    private ShapeParser() {
    }

    public static Shape parse(ConfigurationSection s, ContentContext ctx) {
        return parse(s, ctx, 0, 0);
    }

    /**
     * @param levelMin the zone's level range, for a layout shape's level gradient (0 when the zone has none)
     */
    public static Shape parse(ConfigurationSection s, ContentContext ctx, int levelMin, int levelMax) {
        if (s == null) return null;
        String type = s.getString("type", "").trim().toLowerCase(Locale.ROOT);
        double minY = s.contains("min_y") ? ctx.number(s, "min_y", 0) : Double.NEGATIVE_INFINITY;
        double maxY = s.contains("max_y") ? ctx.number(s, "max_y", 0) + 1 : Double.POSITIVE_INFINITY;
        if (maxY <= minY) {
            ctx.error(s, "max_y", "max_y must be >= min_y");
            return null;
        }
        try {
            return switch (type) {
                case "ring" -> {
                    double[] c = Yaml.numbers(ctx, s, "center", 2, 2);
                    if (c == null) {
                        if (!s.contains("center")) ctx.error(s, "center", "ring needs center: [x, z]");
                        yield null;
                    }
                    double inner = ctx.number(s, "inner", 0);
                    double outer = Yaml.numberOrInfinite(ctx, s, "outer", Double.NaN);
                    if (Double.isNaN(outer)) {
                        ctx.error(s, "outer", "ring needs outer (number or 'infinite')");
                        yield null;
                    }
                    if (inner < 0 || outer <= inner) {
                        ctx.error(s, "outer", "ring needs 0 <= inner < outer");
                        yield null;
                    }
                    yield new RingShape(c[0], c[1], inner, outer, minY, maxY);
                }
                case "cuboid" -> {
                    double[] a = Yaml.numbers(ctx, s, "min", 3, 3), b = Yaml.numbers(ctx, s, "max", 3, 3);
                    if (a == null || b == null) {
                        if (a == null && !s.contains("min")) ctx.error(s, "min", "cuboid needs min: [x, y, z]");
                        if (b == null && !s.contains("max")) ctx.error(s, "max", "cuboid needs max: [x, y, z]");
                        yield null;
                    }
                    yield CuboidShape.ofBlocks((int) Math.floor(a[0]), (int) Math.floor(a[1]), (int) Math.floor(a[2]),
                            (int) Math.floor(b[0]), (int) Math.floor(b[1]), (int) Math.floor(b[2]));
                }
                case "cylinder" -> {
                    double[] c = Yaml.numbers(ctx, s, "center", 2, 2);
                    if (c == null) {
                        if (!s.contains("center")) ctx.error(s, "center", "cylinder needs center: [x, z]");
                        yield null;
                    }
                    double r = ctx.number(s, "radius", 0);
                    if (r <= 0) {
                        ctx.error(s, "radius", "cylinder needs a positive radius");
                        yield null;
                    }
                    yield new CylinderShape(c[0], c[1], r, minY, maxY);
                }
                case "polygon" -> {
                    List<?> pts = s.getList("points");
                    if (pts == null || pts.size() < 3) {
                        ctx.error(s, "points", "polygon needs at least 3 points [[x, z], ...]");
                        yield null;
                    }
                    double[] xs = new double[pts.size()], zs = new double[pts.size()];
                    for (int i = 0; i < pts.size(); i++) {
                        if (!(pts.get(i) instanceof List<?> p) || p.size() != 2
                                || !(p.get(0) instanceof Number px) || !(p.get(1) instanceof Number pz)) {
                            ctx.error(s, "points", "point " + i + " must be [x, z]");
                            yield null;
                        }
                        xs[i] = px.doubleValue();
                        zs[i] = pz.doubleValue();
                    }
                    try {
                        yield new PolygonShape(xs, zs, minY, maxY);
                    } catch (IllegalArgumentException e) {
                        ctx.error(s, "points", e.getMessage());
                        yield null;
                    }
                }
                case "layout" -> {
                    String region = s.getString("region", "").trim().toLowerCase(Locale.ROOT);
                    if (region.isEmpty()) {
                        ctx.error(s, "region", "layout shape needs region: <layout region id>");
                        yield null;
                    }
                    Shape shape = LayoutShapes.create(region, minY, maxY, levelMin, levelMax);
                    if (shape == null) ctx.error(s, "region", "world/layout.yml has no region '" + region + "'");
                    yield shape;
                }
                default -> {
                    ctx.error(s, "type", "unknown shape type '" + type + "' (ring, cuboid, cylinder, polygon, layout)");
                    yield null;
                }
            };
        } catch (IllegalArgumentException e) {
            ctx.error(s, "type", e.getMessage());
            return null;
        }
    }
}
