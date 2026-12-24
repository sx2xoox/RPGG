package gg.resona.mob.rule;

import gg.resona.core.util.ItemBuilder;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Things a boss leaves on its stage (crates, mirrors, cradles, candles): display models without collision. A prop stands
 * with its foot at its location, turns and glides on the client, and goes with its owner's fight. Main thread.
 */
public final class Props {

    public static final class Prop {
        final ActiveMob owner;
        public final ItemDisplay display;
        private float scale, height;
        private Location at;
        private float turn, tilt, lift;
        long until;
        /** Outlives its owner (a scene after the fight). */
        boolean stays;
        /** Free use by the rule that placed it. */
        public double state;

        private Prop(ActiveMob owner, ItemDisplay display, Location at, float scale, float height, long until) {
            this.owner = owner;
            this.display = display;
            this.at = at;
            this.scale = scale;
            this.height = height;
            this.until = until;
        }

        public Location at() {
            return at.clone();
        }

        public boolean alive() {
            return display.isValid();
        }

        /** Glides to {@code to} within {@code ticks}. */
        public void move(Location to, int ticks) {
            at = to.clone();
            display.setTeleportDuration(Math.clamp(ticks, 0, 59));
            Location l = to.clone();
            l.setYaw(0);
            l.setPitch(0);
            display.teleport(l);
        }

        /** Heading (0 = the model's front looks to -z), roll about its own axis and extra height, in degrees and blocks. */
        public void pose(double turnDeg, double tiltDeg, double up, int ticks) {
            turn = (float) Math.toRadians(turnDeg);
            tilt = (float) Math.toRadians(tiltDeg);
            lift = (float) up;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(Math.max(0, ticks));
            display.setTransformation(shape());
        }

        private Transformation shape() {
            return new Transformation(new Vector3f(0, height / 2 + lift, 0), new Quaternionf().rotateY(-turn).rotateX(tilt),
                    new Vector3f(scale, scale, scale), new Quaternionf());
        }

        /** New size, shown with the next {@link #pose}. */
        public void size(double blocks) {
            height *= (float) (blocks / scale);
            scale = (float) blocks;
        }

        public void remove() {
            display.remove();
        }
    }

    private final MobEngine engine;
    private final List<Prop> props = new ArrayList<>();
    private long now;

    public Props(MobEngine engine) {
        this.engine = engine;
    }

    /**
     * @param model  pack item model
     * @param scale  size of the model's 16-unit cube in blocks
     * @param height blocks between its foot and the middle of the cube, doubled
     * @param life   ticks it stays, 0 = until the fight ends
     */
    public Prop put(ActiveMob owner, String model, Location at, double scale, double height, int life) {
        Location l = at.clone();
        l.setYaw(0);
        l.setPitch(0);
        ItemDisplay d = l.getWorld().spawn(l, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(ItemBuilder.of(Material.GLASS_PANE).model(engine.rt.models.has(model) ? model : "mob/orb_prism").hideTooltip().build());
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange(1.6f);
            e.setShadowRadius((float) (scale * 0.4));
        });
        Prop p = new Prop(owner, d, l, (float) scale, (float) height, life <= 0 ? Long.MAX_VALUE : now + life);
        d.setTransformation(p.shape());
        props.add(p);
        return p;
    }

    public void tick(long tick) {
        now = tick;
        props.removeIf(p -> {
            if (now < p.until && p.alive() && (p.stays || !p.owner.removed)) return false;
            p.remove();
            return true;
        });
    }

    public void clear(UUID owner) {
        props.removeIf(p -> {
            if (!p.owner.uuid.equals(owner)) return false;
            p.remove();
            return true;
        });
    }

    public void clear() {
        for (Prop p : props) p.remove();
        props.clear();
    }
}
