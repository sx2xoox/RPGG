package gg.resona.finale.runtime;

import gg.resona.core.util.Keys;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A hand bell hung on a rope by one post of the spire's empty bell frame: an item display to look at and an
 * interaction box to ring it. Non-persistent and tagged {@link Keys#TRANSIENT}, so a crash leaves nothing behind.
 * Lit (glowing, sparks) while the hush holds and this is the bell that breaks it.
 */
final class BellPost {

    private static final Color LIT = Color.fromRGB(0xF2, 0xC9, 0x4C);

    final Location at;
    private ItemDisplay bell;
    private Interaction box;
    private boolean lit;

    BellPost(Location at) {
        this.at = at.clone();
    }

    void spawn() {
        remove();
        bell = at.getWorld().spawn(at.clone().add(0, 1.7, 0), ItemDisplay.class, d -> {
            tag(d);
            d.setItemStack(new ItemStack(Material.BELL));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1.3f), new Quaternionf()));
            d.setViewRange(2f);
            d.setShadowRadius(0.4f);
        });
        box = at.getWorld().spawn(at, Interaction.class, i -> {
            tag(i);
            i.setInteractionWidth(1.6f);
            i.setInteractionHeight(2.6f);
            i.setResponsive(true);
        });
    }

    boolean owns(Entity e) {
        return e != null && ((box != null && e.getUniqueId().equals(box.getUniqueId()))
                || (bell != null && e.getUniqueId().equals(bell.getUniqueId())));
    }

    boolean lit() {
        return lit;
    }

    void light(boolean on) {
        lit = on;
        if (bell != null && bell.isValid()) {
            bell.setGlowing(on);
            if (on) bell.setGlowColorOverride(LIT);
        }
    }

    /** Sparks round a lit bell, called once a second. */
    void shimmer() {
        if (!lit || at.getWorld() == null) return;
        at.getWorld().spawnParticle(Particle.WAX_ON, at.clone().add(0, 1.8, 0), 8, 0.35, 0.4, 0.35, 0);
        at.getWorld().spawnParticle(Particle.END_ROD, at.clone().add(0, 2.4, 0), 2, 0.1, 0.6, 0.1, 0.01);
    }

    /** The bell swings once (a tilt the client interpolates, then back). */
    void swing(boolean out) {
        if (bell == null || !bell.isValid()) return;
        bell.setInterpolationDelay(0);
        bell.setInterpolationDuration(out ? 5 : 10);
        bell.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ(out ? 0.55f : 0f),
                new Vector3f(1.3f), new Quaternionf()));
    }

    void remove() {
        if (bell != null) bell.remove();
        if (box != null) box.remove();
        bell = null;
        box = null;
        lit = false;
    }

    private static void tag(Entity e) {
        e.setPersistent(false);
        e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
    }
}
