package gg.resona.clazz.skill;

/**
 * Which entities an action affects.
 *
 * @param target  PRIMARY = the entity the delivery hit/locked on, SELF = the caster, AREA = shape query
 * @param who     relation filter; null means "action default" (damage → enemies, heal → allies)
 * @param shape   for AREA: circle around the anchor, cone from the caster, or line along the aim
 * @param radius  circle/cone radius (blocks)
 * @param angle   cone full angle (degrees)
 * @param length  line length (blocks)
 * @param width   line full width (blocks)
 * @param anchor  where the area is centred: the action origin (impact point), the caster, or the primary target
 * @param max     maximum entities affected (nearest first)
 * @param includeSelf allies selections include the caster
 * @param lineOfSight require an unobstructed line from the area centre to the target
 * @param offset  CIRCLE only: centre moved this many blocks forward along the horizontal aim (a whip tip)
 */
public record Selector(Target target, Who who, Shape shape, double radius, double angle, double length, double width,
                       Anchor anchor, int max, boolean includeSelf, boolean lineOfSight, double offset) {

    public Selector(Target target, Who who, Shape shape, double radius, double angle, double length, double width,
                    Anchor anchor, int max, boolean includeSelf, boolean lineOfSight) {
        this(target, who, shape, radius, angle, length, width, anchor, max, includeSelf, lineOfSight, 0);
    }

    public enum Target { PRIMARY, SELF, AREA }

    public enum Who { ENEMIES, ALLIES, ALL }

    public enum Shape { CIRCLE, CONE, LINE }

    public enum Anchor { ORIGIN, CASTER, PRIMARY }

    public static final int DEFAULT_MAX = 12;

    public static Selector primary(Who who) {
        return new Selector(Target.PRIMARY, who, Shape.CIRCLE, 0, 0, 0, 0, Anchor.ORIGIN, 1, true, false);
    }

    public static Selector self() {
        return new Selector(Target.SELF, Who.ALLIES, Shape.CIRCLE, 0, 0, 0, 0, Anchor.CASTER, 1, true, false);
    }

    public Selector withWho(Who w) {
        return new Selector(target, w, shape, radius, angle, length, width, anchor, max, includeSelf, lineOfSight, offset);
    }

    public boolean isArea() {
        return target == Target.AREA;
    }

    /** Horizontal reach used to size the spatial query. */
    public double reach() {
        return switch (shape) {
            case CIRCLE -> radius + Math.abs(offset);
            case CONE -> radius;
            case LINE -> length;
        };
    }
}
