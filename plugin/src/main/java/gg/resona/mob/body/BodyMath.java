package gg.resona.mob.body;

import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * Pure transform math of a body rig (docs/modules/mob_bodies.md §2.4). Parts ride the base as passengers, so their
 * translation is relative to the passenger point ({@code attach} blocks above the base's feet). A passenger display
 * does not turn with its vehicle: the heading is carried by the transformation (left rotation {@code rotY(-yaw)}),
 * and the part offset is turned by the same angle.
 *
 * <p>Body space: {@code x} = the body's right, {@code y} = height of the model centre above the ground, {@code z} =
 * forward. Minecraft yaw 0 faces +Z, so the body's right is -X at yaw 0.
 */
public final class BodyMath {

    private BodyMath() {
    }

    /** Wraps an angle in degrees to [-180, 180). */
    public static float wrap(float a) {
        a %= 360;
        if (a >= 180) a -= 360;
        if (a < -180) a += 360;
        return a;
    }

    /** World-space offset (x, z) of a body-space point (right, forward) for a body facing {@code yaw}. */
    public static Vector3f offset(double right, double forward, float yaw) {
        double r = Math.toRadians(yaw);
        double sin = Math.sin(r), cos = Math.cos(r);
        // forward = (-sin, cos), right = (-cos, -sin)
        return new Vector3f((float) (-right * cos - forward * sin), 0, (float) (-right * sin + forward * cos));
    }

    /** Heading rotation of a part for a body facing {@code yaw} (degrees), pitched by {@code pitch} degrees. */
    public static Quaternionf heading(float yaw, float pitch, float spin) {
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-yaw));
        if (pitch != 0) q.rotateX((float) Math.toRadians(pitch));
        if (spin != 0) q.rotateY((float) Math.toRadians(spin));
        return q;
    }

    /**
     * Transformation of one part.
     *
     * @param p       the part
     * @param s       base scale (the mob's scale attribute)
     * @param yaw     body yaw, degrees
     * @param pitch   body pitch (flyers), degrees; 0 for ground bodies
     * @param attach  passenger point height above the base's feet, blocks
     * @param lift    extra height (walk bob, float), blocks
     * @param spin    current spin angle of the part, degrees
     * @param squashY vertical squash factor (1 = none); width gets the inverse so volume reads constant
     */
    public static Transformation transform(BodySpec.Part p, double s, float yaw, float pitch, float attach, float lift,
                                           float spin, float squashY) {
        return transform(p, s, yaw, pitch, attach, lift, spin, squashY, 1);
    }

    /** As above with the part's scale multiplied by {@code grow} about its centre ({@link #pulse}). */
    public static Transformation transform(BodySpec.Part p, double s, float yaw, float pitch, float attach, float lift,
                                           float spin, float squashY, float grow) {
        Vector3f o = offset(p.x() * s, p.z() * s, yaw);
        float k = (float) (p.scale() * s * grow);
        float cy = (float) (p.y() * s);
        // squash about the ground, not the model centre: the feet stay planted
        float y = cy * squashY - attach + lift;
        float wide = squashY == 1 ? 1 : 1 / (float) Math.sqrt(squashY);
        return new Transformation(new Vector3f(o.x, y, o.z), heading(yaw, pitch, spin),
                new Vector3f(k * wide, k * squashY, k * wide), new Quaternionf());
    }

    /**
     * Transformation of a part that follows the base's head ({@link BodySpec.Part#neck()}): the part's offset from
     * the neck pivot and its heading turn with the head yaw and pitch, the pivot itself with the body.
     *
     * @param headYaw   absolute head yaw, degrees
     * @param headPitch head pitch, degrees (positive looks down)
     */
    public static Transformation neck(BodySpec.Part p, double s, float yaw, float headYaw, float headPitch,
                                      float attach, float lift) {
        BodySpec.Pivot n = p.neck();
        Vector3f pivot = offset(n.x() * s, n.z() * s, yaw);
        // display-local vector of the part centre relative to the pivot: (-right, up, forward)
        Vector3f d = new Vector3f((float) (-(p.x() - n.x()) * s), (float) ((p.y() - n.y()) * s), (float) ((p.z() - n.z()) * s));
        Quaternionf h = heading(headYaw, headPitch, 0);
        d.rotate(h);
        float k = (float) (p.scale() * s);
        Vector3f t = new Vector3f(pivot.x + d.x, (float) (n.y() * s) + d.y - attach + lift, pivot.z + d.z);
        return new Transformation(t, h, new Vector3f(k, k, k), new Quaternionf());
    }

    /**
     * The same transformation tipped over sideways by {@code angle} degrees around the body's forward axis, pivoting on
     * the ground below the passenger point (death topple).
     */
    public static Transformation topple(Transformation t, float yaw, float attach, float angle) {
        Vector3f fwd = offset(0, 1, yaw);
        Quaternionf r = new Quaternionf(new AxisAngle4f((float) Math.toRadians(angle), fwd.x, 0, fwd.z));
        Vector3f pivot = new Vector3f(0, -attach, 0);
        Vector3f tr = new Vector3f(t.getTranslation()).sub(pivot).rotate(r).add(pivot);
        Quaternionf left = new Quaternionf(r).mul(t.getLeftRotation());
        return new Transformation(tr, left, new Vector3f(t.getScale()), new Quaternionf(t.getRightRotation()));
    }

    /** The model a part shows: attack frame while attacking, walk frame {@code step} while moving, else the rest model. */
    /**
     * As {@link #frame(BodySpec.Part, boolean, int, boolean)} with a boss phase's frame set on top ({@code over} may be
     * null). While {@code casting} (an ability's telegraph) the cast frame shows, else the attack frame.
     */
    public static String frame(BodySpec.Part p, BodySpec.Frames over, boolean moving, int step, boolean attacking,
                               boolean casting) {
        if (over == null) return frame(p, moving, step, attacking);
        String attack = over.attack() != null ? over.attack() : p.attack();
        if (casting && over.cast() != null) return over.cast();
        if (attacking && attack != null) return attack;
        List<String> walk = !over.walk().isEmpty() ? over.walk() : p.walk();
        if (moving && !walk.isEmpty()) return walk.get(Math.floorMod(step, walk.size()));
        return over.model() != null ? over.model() : p.model();
    }

    public static String frame(BodySpec.Part p, boolean moving, int step, boolean attacking) {
        if (attacking && p.attack() != null) return p.attack();
        List<String> walk = p.walk();
        if (moving && !walk.isEmpty()) return walk.get(Math.floorMod(step, walk.size()));
        return p.model();
    }

    /** Longest spin update interval, ticks (the client interpolates the turn between updates). */
    static final int SPIN_PERIOD = 10;
    /** Largest turn per spin update, degrees: well under 180 so the interpolated rotation keeps its direction. */
    static final double SPIN_STEP = 120;

    /**
     * Ticks between transformation updates of a rig whose fastest part spins at {@code degPerSec}: 0 = no spin,
     * else {@link #SPIN_PERIOD} unless the part would turn more than {@link #SPIN_STEP} degrees in that time.
     */
    public static int spinPeriod(double degPerSec) {
        double v = Math.abs(degPerSec);
        if (v == 0) return 0;
        return (int) Math.max(2, Math.min(SPIN_PERIOD, Math.floor(SPIN_STEP * 20 / v)));
    }

    /** Spin angle (degrees, 0..360) of a part spinning at {@code degPerSec} at tick {@code t}. */
    public static float spinAngle(double degPerSec, long t) {
        return (float) Math.floorMod((long) Math.round(degPerSec * t * 50), 360_000L) / 1000f;
    }

    /** Period of a part's scale breathing ({@link BodySpec.Part#pulse()}), ticks. */
    public static final int PULSE_TICKS = 30;
    /** Update interval of a breathing part, ticks: the client interpolates the scale linearly between updates. */
    static final int PULSE_STEP = 5;

    /** Scale factor of a part breathing with amplitude {@code amp} at tick {@code t} (1 = rest size). */
    public static float pulse(double amp, long t) {
        return amp <= 0 ? 1 : (float) (1 + amp * Math.sin(t * 2 * Math.PI / PULSE_TICKS));
    }

    /**
     * Horizontal unit directions (x, z) of {@code n} particles evenly spaced on a ring (resonance waves), starting at
     * angle 0; the caller scales them by the ring radius and uses them as the outward velocity too.
     */
    public static float[][] ring(int n) {
        float[][] out = new float[Math.max(0, n)][];
        for (int i = 0; i < out.length; i++) {
            double a = 2 * Math.PI * i / out.length;
            out[i] = new float[]{(float) Math.cos(a), (float) Math.sin(a)};
        }
        return out;
    }

    /** World offset (x, y, z from the base's feet) of a body-space effect point for a body facing {@code yaw}. */
    public static Vector3f fxPoint(BodySpec.Fx fx, double s, float yaw, float lift) {
        Vector3f o = offset(fx.x() * s, fx.z() * s, yaw);
        return new Vector3f(o.x, (float) (fx.y() * s) + lift, o.z);
    }

    /** Float offset of a hovering body at tick {@code t} (2 s period). */
    public static float bob(double amplitude, long t) {
        return amplitude <= 0 ? 0 : (float) (amplitude * Math.sin(t * Math.PI / 20.0));
    }
}
