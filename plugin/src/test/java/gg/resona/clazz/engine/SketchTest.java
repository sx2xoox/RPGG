package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Fx;
import gg.resona.clazz.skill.Selector;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Particle specs become drawings of the same size, and every drawing the code names exists in the pack source. */
class SketchTest {

    private static Fx.Particle spec(String particle, String color, Fx.Shape shape, double radius, double angle, double length) {
        return new Fx.Particle(particle, color, 1, shape, Fx.At.ORIGIN, radius, angle, length, 3, 2, 12, 10, 0.4, 0, 0.1, 0);
    }

    @Test
    void everyShapeHasADrawing() {
        for (Fx.Shape shape : Fx.Shape.values()) {
            for (String p : new String[]{"DUST", "flame", "ELECTRIC_SPARK", "CLOUD", "EXPLOSION", "CHERRY_LEAVES", "END_ROD"}) {
                Fx.Book b = Sketch.of(spec(p, null, shape, 3, 120, 6), true).book();
                if (b == null) {
                    assertEquals(Fx.Shape.BURST, shape);
                    continue;
                }
                assertNotNull(Flipbook.of(b.name()), shape + " " + p + " -> " + b.name());
            }
        }
    }

    @Test
    void theDrawingReachesAsFarAsTheSpec() {
        assertEquals(4.5, Sketch.of(spec("DUST", "holy", Fx.Shape.RING, 4.5, 0, 0), false).book().scale(), 1e-6);
        assertEquals(3.2, Sketch.of(spec("DUST", "hp", Fx.Shape.ARC, 3.2, 120, 0), false).book().scale(), 1e-6);
        assertEquals(9, Sketch.of(spec("DUST", "fire", Fx.Shape.LINE, 0, 0, 9), false).book().look().length(), 1e-9);
        Selector cone = new Selector(Selector.Target.AREA, Selector.Who.ENEMIES, Selector.Shape.CONE, 5, 100, 0, 0, Selector.Anchor.CASTER, 8, true, true);
        assertEquals("cone", Sketch.area(cone, "fire").name());
        assertEquals(5, Sketch.area(cone, "fire").scale(), 1e-6);
        assertEquals(1, Sketch.area(cone, "fire").look().wide(), 1e-6);
    }

    @Test
    void looseParticlesStayFew() {
        Sketch.Plan petals = Sketch.of(spec("CHERRY_LEAVES", null, Fx.Shape.RING, 5, 0, 0), false);
        assertEquals("CHERRY_LEAVES", petals.scatter());
        assertTrue(petals.count() <= Sketch.SCATTER_MAX);
        assertNull(Sketch.of(spec("CRIT", null, Fx.Shape.BURST, 1, 0, 0), false).scatter());
    }

    @Test
    void flipbooksMatchThePack() throws Exception {
        String items = Files.readString(Path.of("../resourcepack/items/fx_slash.yml"));
        for (Map.Entry<String, Flipbook> e : Flipbook.all().entrySet()) {
            int n = e.getValue().frames();
            assertTrue(items.contains("fx/slash/" + e.getKey() + "_" + (n - 1) + ":"), e.getKey() + " has fewer frames");
            assertTrue(!items.contains("fx/slash/" + e.getKey() + "_" + n + ":"), e.getKey() + " has more frames");
        }
    }

    @Test
    void aRestingDrawingHoldsItsFullestFrame() {
        Flipbook sigil = Flipbook.of("sigil_rune");
        assertEquals(40 + 10, sigil.life(2, 40));
        assertEquals(2, sigil.frameAt(4, 2, 40));
        assertEquals(2, sigil.frameAt(43, 2, 40));
        assertEquals(4, sigil.frameAt(49, 2, 40));
        assertEquals(30, Flipbook.of("aura").life(2, 30));
    }
}
