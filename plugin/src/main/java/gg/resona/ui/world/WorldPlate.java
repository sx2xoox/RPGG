package gg.resona.ui.world;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Space;
import gg.resona.core.util.Keys;
import gg.resona.mob.logic.GlyphLine;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Consumer;

/**
 * One world plate: a back display (the plate) and a front display (gems, icons, text) 0.015 blocks closer to the camera
 * (docs/modules/npc_presentation.md §4.1, §5). Both are non-persistent, unshadowed, full-bright, centred billboards.
 * Main thread only.
 */
public final class WorldPlate {

    /** Marks plate displays (value = owner key, e.g. {@code npc:garon}). */
    public static final NamespacedKey KEY = Keys.of("world_plate");

    /** How a plate is placed. */
    public record Placement(float scale, float base, float forward, float viewRange, boolean visibleByDefault,
                            Billboard billboard, float yaw) {
        public static Placement billboard(float scale, float base, float forward, float viewRange, boolean visibleByDefault) {
            return new Placement(scale, base, forward, viewRange, visibleByDefault, Billboard.CENTER, 0);
        }
    }

    public enum Billboard { CENTER, FIXED }

    private final TextDisplay back;
    private final TextDisplay front;
    private final PlateLayout.Result layout;
    private final Placement placement;

    private WorldPlate(TextDisplay back, TextDisplay front, PlateLayout.Result layout, Placement placement) {
        this.back = back;
        this.front = front;
        this.layout = layout;
        this.placement = placement;
    }

    public static boolean isPlate(Entity e) {
        return e instanceof TextDisplay && e.getPersistentDataContainer().has(KEY, PersistentDataType.STRING);
    }

    /** True when the pack's plate glyphs are loaded (else callers keep a plain-text label). */
    public static boolean available() {
        return Glyphs.has("plate.tall.left") && Glyphs.has("plate.short.run_1");
    }

    /**
     * Spawns the plate at {@code at}; when {@code vehicle} is not null both displays ride it (placement offsets are
     * relative to the vehicle's passenger point). Returns null if mounting fails.
     */
    public static WorldPlate spawn(Location at, Entity vehicle, String owner, PlateLayout.Result layout, Placement p,
                                   Consumer<TextDisplay> extra) {
        TextDisplay back = display(at, owner, p, layout.size(), 0f, extra);
        TextDisplay front = display(at, owner, p, layout.size(), Math.max(1f, p.scale()) * PlateStyle.FRONT_DEPTH, extra);
        back.text(backText(layout));
        front.text(frontText(layout));
        if (vehicle != null && (!vehicle.addPassenger(back) || !vehicle.addPassenger(front))) {
            back.remove();
            front.remove();
            return null;
        }
        return new WorldPlate(back, front, layout, p);
    }

    private static TextDisplay display(Location at, String owner, Placement p, PlateStyle.Size size, float depth,
                                       Consumer<TextDisplay> extra) {
        return at.getWorld().spawn(at, TextDisplay.class, t -> {
            t.setPersistent(false);
            t.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, owner);
            t.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            t.setBillboard(p.billboard() == Billboard.FIXED ? Display.Billboard.FIXED : Display.Billboard.CENTER);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setDefaultBackground(false);
            t.setShadowed(false);
            t.setSeeThrough(false);
            t.setLineWidth(4096);
            t.setViewRange(p.viewRange() / 64f);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setVisibleByDefault(p.visibleByDefault());
            t.setTransformation(transform(p, size, depth));
            if (p.billboard() == Billboard.FIXED) t.setRotation(p.yaw(), 0);
            if (extra != null) extra.accept(t);
        });
    }

    /** Translation that puts the plate's bottom edge {@code base} blocks above the origin. */
    static Transformation transform(Placement p, PlateStyle.Size size, float depth) {
        float y = p.base() + size.belowOrigin * PlateStyle.PX * p.scale();
        return new Transformation(new Vector3f(0, y, p.forward() + depth), new Quaternionf(),
                new Vector3f(p.scale(), p.scale(), p.scale()), new Quaternionf());
    }

    /** Height of the plate in blocks (without the gems' rise). */
    public static float height(PlateStyle.Size size, float scale) {
        return size.height * PlateStyle.PX * scale;
    }

    public static Component backText(PlateLayout.Result r) {
        TextComponent.Builder b = Component.text();
        for (GlyphLine.Op op : r.back()) b.append(op.glyph() == null ? Space.of(op.shift()) : Glyphs.of(op.glyph()));
        return b.build();
    }

    public static Component frontText(PlateLayout.Result r) {
        TextComponent.Builder b = Component.text();
        for (PlateLayout.Piece piece : r.front()) {
            switch (piece) {
                case PlateLayout.Shift s -> b.append(Space.of(s.px()));
                case PlateLayout.Glyph g -> b.append(Glyphs.of(g.name()));
                case PlateLayout.Text t -> b.append(Component.text(t.text()).font(t.font()).color(t.color())
                        .shadowColor(ShadowColor.none()));
            }
        }
        return b.build();
    }

    /** Replaces the front text (live values on a plate of fixed width). */
    public void front(PlateLayout.Result r) {
        if (front.isValid()) front.text(frontText(r));
    }

    public TextDisplay back() {
        return back;
    }

    public TextDisplay front() {
        return front;
    }

    public PlateLayout.Result layout() {
        return layout;
    }

    public Placement placement() {
        return placement;
    }

    public boolean valid() {
        return back.isValid() && front.isValid();
    }

    public void remove() {
        if (back.isValid()) back.remove();
        if (front.isValid()) front.remove();
    }
}
