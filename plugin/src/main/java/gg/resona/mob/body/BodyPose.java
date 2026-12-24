package gg.resona.mob.body;

import gg.resona.mob.logic.GaitMath;
import gg.resona.mob.model.Gait;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Whole-body motion laid over a rig's frames (pure): step bob and sway, lean into a run, banking in turns, ooze
 * contraction, leap stretch, breathing, the wind-up and lunge of a blow, hurt recoil. The client interpolates between
 * the poses sent, so the body moves smoothly although the frames themselves switch.
 *
 * @param forward shift forward, blocks
 * @param up      shift up, blocks
 * @param pitch   lean forward, degrees
 * @param roll    lean to the right, degrees
 * @param squash  vertical stretch about the ground (1 = none)
 */
public record BodyPose(float forward, float up, float pitch, float roll, float squash) {

    public static final BodyPose REST = new BodyPose(0, 0, 0, 0, 1);

    /** What the body is doing right now. */
    public static final class Input {
        public Gait gait = Gait.STRIDE;
        /** Body height, blocks. */
        public double height = 2;
        /** Walk cycle position, turns (1 = both feet once). */
        public double cycle;
        /** Horizontal speed, blocks per tick; vertical speed. */
        public double speed, rise;
        /** Heading change, degrees per tick (positive = clockwise). */
        public double turn;
        public boolean grounded = true;
        /** Shared clock of the gait ({@link gg.resona.mob.runtime.Locomotion} paces by the same one). */
        public long clock;
        /** Ticks since a blow started and the tick it lands on (since &lt; 0: none). */
        public int since = -1, lands;
        /** Ticks since it was last hurt (&lt; 0: long ago). */
        public int hurt = -1;
        /** Ticks since it touched ground after being in the air (&lt; 0: long ago). */
        public int landed = -1;
    }

    /** Ticks the body needs to settle after a blow. */
    public static final int RECOVER = 8;

    public static BodyPose of(Input in) {
        double h = Math.min(3.2, in.height);
        double fwd = 0, up = 0, pitch = 0, roll = 0, squash = 1;
        double run = Math.min(1, in.speed / 0.22);
        double w = 2 * Math.PI * in.cycle;
        switch (in.gait) {
            case STRIDE, PROWL, BARGE, SKITTER, SCURRY, LUMBER -> {
                double lift = switch (in.gait) {
                    case LUMBER -> 0.045;
                    case BARGE, PROWL -> 0.05;
                    case SKITTER -> 0.015;
                    default -> 0.03;
                };
                double sway = switch (in.gait) {
                    case LUMBER -> 4.0;
                    case STRIDE -> 1.8;
                    case SCURRY -> 2.5;
                    default -> 1.0;
                };
                double lean = switch (in.gait) {
                    case BARGE -> 7;
                    case LUMBER -> 2.5;
                    case STRIDE -> 5;
                    default -> 3;
                };
                up = Math.abs(Math.sin(w)) * lift * h * run;
                roll = Math.sin(w) * sway * run;
                pitch = lean * Math.clamp(in.speed / 0.25, 0, 1.3);
                if (in.gait == Gait.BARGE || in.gait == Gait.PROWL) pitch += 3.5 * Math.sin(2 * w) * run; // gallop rock
                roll += Math.clamp(-in.turn * 0.5, -6, 6) * run;
            }
            case GLIDE -> {
                pitch = Math.clamp(in.speed * 32, 0, 7);
                roll = 0.8 * Math.sin(in.clock * 0.035) + Math.clamp(-in.turn * 0.6, -4, 4);
            }
            case SURGE -> {
                double s = Math.sin(2 * Math.PI * in.clock / GaitMath.SURGE_PERIOD);
                double amp = 0.035 + 0.13 * run;
                squash = 1 - amp * s; // long and low while it pours forward, tall while it gathers
                fwd = 0.05 * h * s * run;
            }
            case LEAP -> {
                if (!in.grounded) {
                    squash = 1.10;
                    pitch = Math.clamp(-in.rise * 55, -22, 28);
                } else {
                    squash = 1 + 0.02 * Math.sin(in.clock * 0.16);
                }
            }
            case HOVER -> {
                pitch = Math.clamp(in.speed * 45, 0, 12);
                roll = 2.5 * Math.sin(in.clock * 0.09) + Math.clamp(-in.turn * 0.8, -10, 10);
            }
            case SOAR -> roll = Math.clamp(-in.turn * 4.5, -38, 38);
        }
        if (run < 0.1 && !in.gait.flies() && in.gait != Gait.SURGE && in.gait != Gait.LEAP && in.gait != Gait.GLIDE) {
            squash = 1 + 0.013 * Math.sin(in.clock * (in.gait == Gait.LUMBER ? 0.07 : 0.11)); // breathing
        }
        if (in.landed >= 0 && in.landed < 5 && !in.gait.flies()) squash *= 0.86 + 0.028 * in.landed;
        if (in.since >= 0) {
            double b = blow(in.since, in.lands);
            fwd += b * (b < 0 ? 0.10 : 0.17) * h;
            pitch += b * (b < 0 ? 8 : 11);
        }
        if (in.hurt >= 0 && in.hurt < 6) {
            double k = 1 - in.hurt / 6.0;
            fwd -= 0.05 * h * k;
            pitch -= 6 * k;
        }
        return new BodyPose((float) fwd, (float) up, (float) pitch, (float) roll, (float) squash);
    }

    /** Course of a blow: 0 → -1 (drawn back) → 1 at the moment it lands → 0. */
    static double blow(int since, int lands) {
        if (since < lands) {
            double k = since / (double) Math.max(1, lands);
            return k < 0.75 ? -Math.sin(k / 0.75 * Math.PI / 2) : -1 + 2 * (k - 0.75) / 0.25;
        }
        return Math.max(0, 1 - (since - lands) / (double) RECOVER);
    }

    /** Whether this pose differs enough from {@code o} to be worth a packet. */
    public boolean differs(BodyPose o) {
        return Math.abs(forward - o.forward) > 0.008 || Math.abs(up - o.up) > 0.008 || Math.abs(pitch - o.pitch) > 0.7
                || Math.abs(roll - o.roll) > 0.7 || Math.abs(squash - o.squash) > 0.004;
    }

    /**
     * Lays the pose over a part's transformation. Ground bodies turn about the ground below them, fliers about their
     * centre ({@code pivot} blocks above the ground).
     */
    public Transformation on(Transformation t, float yaw, float attach, float pivot) {
        if (forward == 0 && up == 0 && pitch == 0 && roll == 0) return t;
        Quaternionf head = BodyMath.heading(yaw, 0, 0);
        // display space of a body facing yaw: +Z ahead, -X right; leaning forward turns +Y toward +Z
        Quaternionf lean = new Quaternionf(head).rotateX((float) Math.toRadians(pitch)).rotateZ((float) Math.toRadians(roll))
                .mul(new Quaternionf(head).conjugate());
        Vector3f p = new Vector3f(0, pivot - attach, 0);
        Vector3f tr = new Vector3f(t.getTranslation()).sub(p).rotate(lean).add(p);
        Vector3f f = BodyMath.offset(0, forward, yaw);
        tr.add(f.x, up, f.z);
        return new Transformation(tr, new Quaternionf(lean).mul(t.getLeftRotation()), new Vector3f(t.getScale()),
                new Quaternionf(t.getRightRotation()));
    }
}
