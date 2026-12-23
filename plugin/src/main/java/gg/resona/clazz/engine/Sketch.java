package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Selector;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Chooses the drawing that stands for a particle spec: content describes an effect by shape, size and colour
 * ({@code shape: ring, radius: 4, color: holy}) and the pack's flipbooks show it. The drawing reaches exactly as far as
 * the spec does, so a judged area and its picture stay the same size. Pure.
 */
final class Sketch {

    private Sketch() {
    }

    /** {@code book} may be null (a few loose particles only); {@code scatter} is a native particle or null. */
    record Plan(Fx.Book book, String scatter, int count) {
    }

    /** Colour a colourless native particle stands for. */
    private static final Map<String, String> COLOR = Map.ofEntries(
            Map.entry("FLAME", "fire"), Map.entry("SMALL_FLAME", "fire"), Map.entry("LAVA", "fire"),
            Map.entry("EXPLOSION", "fire"), Map.entry("EXPLOSION_EMITTER", "fire"),
            Map.entry("SOUL_FIRE_FLAME", "secondary"), Map.entry("SNOWFLAKE", "frost"),
            Map.entry("ELECTRIC_SPARK", "lightning"), Map.entry("FIREWORK", "lightning"), Map.entry("END_ROD", "holy"),
            Map.entry("WAX_OFF", "holy"), Map.entry("TOTEM_OF_UNDYING", "gold"),
            Map.entry("REVERSE_PORTAL", "void"), Map.entry("PORTAL", "void"), Map.entry("WITCH", "void"),
            Map.entry("ENCHANT", "accent"), Map.entry("ENCHANTED_HIT", "accent"), Map.entry("NOTE", "accent"),
            Map.entry("CRIT", "physical"), Map.entry("SWEEP_ATTACK", "physical"),
            Map.entry("CHERRY_LEAVES", "mythic"), Map.entry("SMALL_GUST", "secondary"), Map.entry("GUST", "secondary"),
            Map.entry("SONIC_BOOM", "secondary"), Map.entry("GLOW", "secondary"),
            Map.entry("CLOUD", "common"), Map.entry("POOF", "common"), Map.entry("SMOKE", "dim"),
            Map.entry("LARGE_SMOKE", "dim"), Map.entry("CAMPFIRE_COSY_SMOKE", "dim"), Map.entry("HAPPY_VILLAGER", "success"),
            Map.entry("HEART", "hp"), Map.entry("DAMAGE_INDICATOR", "hp"), Map.entry("ANGRY_VILLAGER", "hp"));

    /** Native particles with a picture of their own: a handful still falls through the drawing. */
    private static final Set<String> KEEP = Set.of("CHERRY_LEAVES", "SNOWFLAKE", "NOTE", "HEART", "HAPPY_VILLAGER",
            "ENCHANT", "TOTEM_OF_UNDYING", "LAVA");
    /** A burst of these is just that: a few petals, flakes or notes in the air. */
    private static final Set<String> FALLING = Set.of("CHERRY_LEAVES", "SNOWFLAKE", "NOTE", "HEART", "HAPPY_VILLAGER", "ENCHANT");
    private static final Set<String> DUSTY = Set.of("CLOUD", "POOF", "SMOKE", "LARGE_SMOKE", "CAMPFIRE_COSY_SMOKE");
    private static final Set<String> BLAST = Set.of("EXPLOSION", "EXPLOSION_EMITTER");
    private static final Set<String> WIND = Set.of("GUST", "SMALL_GUST", "CHERRY_LEAVES");
    private static final Set<String> RAY = Set.of("fire", "holy", "void", "accent", "rare", "gold", "primary", "mp");

    /** Most loose particles one spec leaves in the air. */
    static final int SCATTER_MAX = 9;

    /** Blocks the models reach at scale 1 (slash_fx.py geometry). */
    private static final double AURA_RADIUS = 11 / 16.0, AURA_HEIGHT = 20 / 16.0, COLUMN_HEIGHT = 24 / 16.0,
            PILLAR_RADIUS = 6 / 16.0, LANE_WIDTH = 8 / 16.0, BEAM_WIDTH = 5 / 16.0;
    static final double CONE_ANGLE = 100;

    static String name(Fx.Particle p) {
        return p.particle() == null ? "" : p.particle().toUpperCase(Locale.ROOT);
    }

    static String color(String particle, String color) {
        return color != null ? color : COLOR.getOrDefault(particle, "physical");
    }

    static Plan of(Fx.Particle p, boolean mirror) {
        String n = name(p);
        String c = color(n, p.color());
        String loose = KEEP.contains(n) ? n : null;
        int few = loose == null ? 0 : Math.clamp(Math.round(p.count() * Math.max(1, p.points()) * 0.4), 3, SCATTER_MAX);
        if ("SNOWFLAKE".equals(n)) few = Math.max(2, few / 3);      // the client draws these flakes large
        double r = Math.max(0.3, p.radius());
        Fx.Book b = switch (p.shape()) {
            case RING, WAVE -> flat("wave", c, r, p.y());
            case SECTOR -> cone(c, r, p.angle(), p.y());
            case ARC, SLASH -> arc(c, r, p.angle(), p.y(), WIND.contains(n), mirror);
            case LINE -> line(c, Math.max(0.5, p.length()), p.radius() > 0 ? p.radius() * 2 : 0.8, p.y());
            case LINK -> link(c);
            case SPIRAL -> aura(c, r, Math.max(1, p.height()), p.y());
            case SPHERE -> Fx.Book.of("bubble", c, r).place(p.y(), 0, 0).play(2, 0, false, true).with(Fx.Look.of(c).stay(5));
            case PILLAR -> pillar(c, r, Math.max(1.2, p.height()), p.y());
            case POINT, BURST -> burst(n, c, p);
        };
        if (p.shape() == Fx.Shape.BURST && FALLING.contains(n)) return new Plan(null, loose, few);
        if (p.offset() != 0 && p.shape() != Fx.Shape.LINK) b = b.with(b.look().ahead(p.offset()));
        return new Plan(b, loose, few);
    }

    static Fx.Book flat(String name, String color, double radius, double y) {
        return Fx.Book.of(name, color, radius).place(Math.max(0.08, y), 0, 0);
    }

    static Fx.Book cone(String color, double radius, double angle, double y) {
        if (angle >= 200) return flat("wave", color, radius, y);
        double wide = Math.tan(Math.toRadians(Math.clamp(angle, 20, 150) / 2)) / Math.tan(Math.toRadians(CONE_ANGLE / 2));
        return flat("cone", color, radius, Math.min(y, 0.3)).with(Fx.Look.of(color).size(Math.clamp(wide, 0.35, 1.5), 1, 0));
    }

    private static Fx.Book arc(String color, double radius, double angle, double y, boolean wind, boolean mirror) {
        String side = mirror ? "_b" : "_a";
        double tilt = mirror ? -12 : 12;
        String name = angle >= 270 ? "spin" : wind ? "gust" + side : angle >= 160 ? "cleave" : radius < 2 ? "nick" + side : "slash" + side;
        return Fx.Book.of(name, color, radius).place(Math.max(0.3, y), 0, angle >= 270 ? 0 : tilt);
    }

    static Fx.Book line(String color, double length, double width, double y) {
        boolean bolt = "lightning".equals(color);
        String name = bolt ? "zap" : RAY.contains(color) ? "beam" : "lane";
        double unit = "lane".equals(name) ? LANE_WIDTH : BEAM_WIDTH;
        double thick = Math.clamp(width, 0.4, 1.6) / unit * (bolt ? 1.3 : 1);
        return Fx.Book.of(name, color, thick).place(Math.max(0.1, y), 0, 0).play("beam".equals(name) ? 2 : 1, 0, false, false)
                .with(Fx.Look.of(color).size(1, 1, length));
    }

    static Fx.Book link(String color) {
        String name = "lightning".equals(color) || "set".equals(color) ? "zap" : RAY.contains(color) ? "beam" : "chain";
        double thick = "chain".equals(name) ? 1.6 : 1.5;
        return Fx.Book.of(name, color, thick).with(new Fx.Look(color, 1, 1, 0, 0, 1, 0, 0, 0, 0, true));
    }

    private static Fx.Book aura(String color, double radius, double height, double y) {
        double scale = Math.max(0.8, radius) / AURA_RADIUS;
        return Fx.Book.of("aura", color, scale).place(Math.max(0, y), 0, 0).play(2, 0, true, false)
                .with(Fx.Look.of(color).size(1, height / (AURA_HEIGHT * scale), 0).stay(16));
    }

    private static Fx.Book pillar(String color, double radius, double height, double y) {
        double scale = Math.max(0.5, radius) / PILLAR_RADIUS;
        return Fx.Book.of("lightning".equals(color) ? "bolt" : "pillar", color, scale).place(Math.max(0, y), 0, 0).play(2, 0, false, false)
                .with(Fx.Look.of(color).size(1, height / (COLUMN_HEIGHT * scale), 0));
    }

    private static Fx.Book burst(String particle, String color, Fx.Particle p) {
        double scale = Math.clamp(0.7 + p.spread() * 1.1 + p.count() * 0.008, 0.8, 3.0);
        String name = BLAST.contains(particle) ? "boom" : DUSTY.contains(particle) || "dim".equals(color) ? "puff"
                : "fire".equals(color) && p.count() >= 20 ? "boom" : KEEP.contains(particle) || "holy".equals(color) || "success".equals(color) ? "flare" : "burst";
        if (name.equals("boom")) scale = Math.max(1.4, scale * 1.2);
        if (p.shape() == Fx.Shape.POINT) scale = Math.min(scale, 1.1);
        return Fx.Book.of(name, color, scale).place(p.y(), 0.4, 0).play(1, 0, false, true);
    }

    /** The mark a landed hit leaves on a body {@code size} blocks across. */
    static Fx.Book hit(Fx.Hit h, double size) {
        String n = h.particle() == null ? "" : h.particle().toUpperCase(Locale.ROOT);
        String c = color(n, h.color());
        String name = switch (c) {
            case "physical", "hp", "legendary", "common" -> "impact";
            case "holy", "success", "gold", "set", "primary" -> "flare";
            default -> DUSTY.contains(n) ? "puff" : "burst";
        };
        return Fx.Book.of(name, c, Math.clamp(size, 0.9, 2.4) * (name.equals("impact") ? 1.05 : 0.85)).place(0.1, 0.8, 0).play(1, 0, false, true);
    }

    /** Ground picture of a judged area that brings no drawing of its own; null for areas too small to need one. */
    static Fx.Book area(Selector sel, String color) {
        return switch (sel.shape()) {
            case CONE -> sel.radius() < 1.2 ? null : cone(color, sel.radius(), sel.angle(), 0.1);
            case CIRCLE -> sel.radius() < 1.2 ? null : flat("wave", color, sel.radius(), 0.1);
            case LINE -> sel.length() < 1.5 ? null : line(color, sel.length(), Math.max(0.8, sel.width()), 0.35);
        };
    }

    /** Drawing of a flying bolt that has no model: arrows are darts, spells comets. */
    static Fx.Book flight(Fx.Particle trail, boolean arrow, double hitRadius) {
        String c = trail == null ? "physical" : color(name(trail), trail.color());
        return Fx.Book.of(arrow ? "dart" : "comet", c, arrow ? 1.15 : Math.clamp(0.8 + hitRadius * 0.8, 0.9, 1.9)).play(2, 0, false, false);
    }

    /** Sigil drawn under a lasting area of {@code classId}. */
    static String sigil(String classId, String skillId) {
        if (skillId != null && skillId.startsWith("time_")) return "sigil_clock";
        return switch (classId == null ? "" : classId) {
            case "seeker" -> "sigil_hunt";
            case "cantor" -> "sigil_bell";
            case "dancer" -> "sigil_petal";
            case "lasher", "vanguard" -> "sigil_snare";
            default -> "sigil_rune";
        };
    }
}
