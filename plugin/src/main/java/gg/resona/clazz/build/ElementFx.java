package gg.resona.clazz.build;

import gg.resona.clazz.skill.Fx;
import gg.resona.combat.Element;

import java.util.Map;
import java.util.Set;

/**
 * Recolours skill visuals for an element engraving: element-looking particles become the new element's
 * particle, element-palette dust becomes the new element's colour, projectile displays become the element
 * orb ({@code fx/element/<id>}). Neutral effects (sweeps, smoke, explosions, petals) are left alone. Pure.
 */
public final class ElementFx {

    private ElementFx() {
    }

    /** Particles that read as "this element" in skill content. */
    private static final Set<String> ELEMENTAL = Set.of("flame", "small_flame", "lava", "soul_fire_flame", "snowflake",
            "electric_spark", "end_rod", "reverse_portal", "portal", "witch", "crit", "enchanted_hit");
    private static final Set<String> ELEMENT_COLORS = Set.of("physical", "fire", "frost", "lightning", "void", "holy");

    /**
     * Colours a skill uses as its own accent. A chosen attribute repaints these too, so the whole attack reads as
     * one element; dust, smoke and stone (dim, shade, muted, common) stay.
     */
    private static final Set<String> ACCENTS = Set.of("legendary", "mythic", "gold", "hp", "mp", "uncommon", "rare", "set",
            "accent", "venom", "primary", "secondary", "warning");

    private static boolean painted(String color, boolean whole) {
        return color != null && (ELEMENT_COLORS.contains(color) || whole && ACCENTS.contains(color));
    }

    private static final Map<Element, String> PARTICLE = Map.of(
            Element.PHYSICAL, "crit",
            Element.FIRE, "flame",
            Element.FROST, "snowflake",
            Element.LIGHTNING, "electric_spark",
            Element.VOID, "reverse_portal",
            Element.HOLY, "end_rod");

    private static final Map<Element, String> CARRIER = Map.of(
            Element.PHYSICAL, "iron_nugget",
            Element.FIRE, "fire_charge",
            Element.FROST, "snowball",
            Element.LIGHTNING, "glowstone_dust",
            Element.VOID, "ender_pearl",
            Element.HOLY, "glowstone");

    public static String particleFor(Element e) {
        return PARTICLE.get(e);
    }

    public static String color(Element e) {
        return e.id();
    }

    public static Fx.Particle particle(Fx.Particle p, Element e) {
        return particle(p, e, false);
    }

    public static Fx.Particle particle(Fx.Particle p, Element e, boolean whole) {
        if (p == null || e == null) return p;
        String name = p.particle();
        String color = p.color();
        boolean changed = false;
        if (name != null && ELEMENTAL.contains(name.toLowerCase(java.util.Locale.ROOT))) {
            name = PARTICLE.get(e);
            changed = true;
        }
        if (painted(color, whole)) {
            color = color(e);
            changed = true;
        }
        if (!changed) return p;
        return new Fx.Particle(name, color, p.size(), p.shape(), p.at(), p.radius(), p.angle(), p.length(), p.height(),
                p.turns(), p.points(), p.count(), p.spread(), p.speed(), p.y(), p.offset());
    }

    public static Fx.Hit hit(Fx.Hit h, Element e) {
        return hit(h, e, false);
    }

    public static Fx.Hit hit(Fx.Hit h, Element e, boolean whole) {
        if (h == null || e == null) return h;
        String name = h.particle();
        String color = h.color();
        boolean changed = false;
        if (name != null && ELEMENTAL.contains(name.toLowerCase(java.util.Locale.ROOT))) {
            name = PARTICLE.get(e);
            changed = true;
        }
        if (painted(color, whole)) {
            color = color(e);
            changed = true;
        }
        return changed ? new Fx.Hit(name, color, h.count(), book(h.flash(), e, whole)) : h.flash() == null ? h : new Fx.Hit(name, color, h.count(), book(h.flash(), e, whole));
    }

    /** Drawn effects painted in an element's colour take the new element's. */
    public static Fx.Book book(Fx.Book b, Element e) {
        return book(b, e, false);
    }

    public static Fx.Book book(Fx.Book b, Element e, boolean whole) {
        if (b == null || e == null || !painted(b.look().color(), whole)) return b;
        return b.with(b.look().color(color(e)));
    }

    public static Fx.Display display(Fx.Display d, Element e) {
        if (d == null || e == null) return d;
        return new Fx.Display("fx/element/" + e.id(), CARRIER.get(e), d.scale(), d.height(), d.spin());
    }

    /** Ring drawn around zones created by a form engraving. */
    public static Fx.Particle ring(Element e, double radius) {
        Element el = e == null ? Element.PHYSICAL : e;
        return new Fx.Particle("dust", color(el), 1.1f, Fx.Shape.RING, Fx.At.ORIGIN, radius, 0, 0, 0, 0,
                Math.max(12, (int) Math.round(radius * 8)), 1, 0.02, 0, 0.1);
    }

    /** Telegraph of an echo (delayed repeat). */
    public static Fx.Particle telegraph(Element e, double radius) {
        Element el = e == null ? Element.PHYSICAL : e;
        return new Fx.Particle(PARTICLE.get(el), null, 1f, Fx.Shape.RING, Fx.At.ORIGIN, radius, 0, 0, 0, 0,
                Math.max(10, (int) Math.round(radius * 6)), 1, 0.02, 0, 0.1);
    }

    /** Link drawn between chain jumps. */
    public static Fx.Particle link(Element e) {
        Element el = e == null ? Element.LIGHTNING : e;
        return new Fx.Particle(PARTICLE.get(el), null, 1f, Fx.Shape.LINK, Fx.At.ORIGIN, 0, 0, 0, 0, 0, 10, 1, 0.02, 0, 0);
    }
}
