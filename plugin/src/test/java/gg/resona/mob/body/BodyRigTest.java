package gg.resona.mob.body;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.mob.content.BodyParser;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Body rig math and the {@code body:} parser (docs/modules/mob_bodies.md §4). */
class BodyRigTest {

    private static final float EPS = 1e-4f;

    private static void near(float want, float got) {
        assertEquals(want, got, EPS);
    }

    @Test
    void wrapKeepsAnglesInHalfOpenRange() {
        near(0, BodyMath.wrap(360));
        near(-180, BodyMath.wrap(180));
        near(-170, BodyMath.wrap(190));
        near(170, BodyMath.wrap(-190));
        near(-90, BodyMath.wrap(-450));
    }

    @Test
    void offsetsFollowMinecraftHeading() {
        // yaw 0 faces +Z: forward = +Z, right = -X
        Vector3f f = BodyMath.offset(0, 1, 0);
        near(0, f.x);
        near(1, f.z);
        Vector3f r = BodyMath.offset(1, 0, 0);
        near(-1, r.x);
        near(0, r.z);
        // yaw 90 faces -X (west): forward = -X, right = -Z (north)
        f = BodyMath.offset(0, 1, 90);
        near(-1, f.x);
        near(0, f.z);
        r = BodyMath.offset(1, 0, 90);
        near(0, r.x);
        near(-1, r.z);
    }

    @Test
    void headingTurnsTheModelForwardWithTheBody() {
        for (float yaw : new float[]{0, 37, 90, -135, 180}) {
            Vector3f modelForward = BodyMath.heading(yaw, 0, 0).transform(new Vector3f(0, 0, 1));
            Vector3f bodyForward = BodyMath.offset(0, 1, yaw);
            near(bodyForward.x, modelForward.x);
            near(bodyForward.z, modelForward.z);
        }
    }

    @Test
    void transformPlacesThePartRelativeToThePassengerPoint() {
        BodySpec.Part p = new BodySpec.Part("mob_body/x", 0.25, 0.6, 0.5, 1.5, List.of(), null, 0);
        Transformation t = BodyMath.transform(p, 2.0, 90, 0, 1.8f, 0, 0, 1);
        // offsets scale with the base: right 0.5, forward 1.0 at yaw 90 -> x = -1.0, z = -0.5
        near(-1.0f, t.getTranslation().x);
        near(-0.5f, t.getTranslation().z);
        near(0.6f * 2 - 1.8f, t.getTranslation().y);
        near(3.0f, t.getScale().x);
        near(3.0f, t.getScale().y);
    }

    @Test
    void squashKeepsTheFeetOnTheGround() {
        BodySpec.Part p = new BodySpec.Part("mob_body/x", 0, 0.5, 0, 1, List.of(), null, 0);
        Transformation flat = BodyMath.transform(p, 1, 0, 0, 0.5f, 0, 0, 0.85f);
        // centre height shrinks with the squash, so the bottom (centre - half height) stays at the ground
        float bottom = flat.getTranslation().y + 0.5f - 0.5f * flat.getScale().y;
        near(0, bottom);
        assertTrue(flat.getScale().x > 1, "squashed bodies get wider");
    }

    @Test
    void toppleTipsTheBodyOverOnTheGround() {
        BodySpec.Part p = new BodySpec.Part("mob_body/x", 0, 1.0, 0, 1, List.of(), null, 0);
        float attach = 1.5f;
        Transformation up = BodyMath.transform(p, 1, 0, 0, attach, 0, 0, 1);
        Transformation down = BodyMath.topple(up, 0, attach, 90);
        // the centre was 1 block above the ground; after a quarter turn it lies 1 block to the side at ground level
        near(-attach, down.getTranslation().y);
        near(1, Math.abs(down.getTranslation().x) + Math.abs(down.getTranslation().z));
        Vector3f upAxis = down.getLeftRotation().transform(new Vector3f(0, 1, 0));
        near(0, upAxis.y);
    }

    @Test
    void framesPreferAttackThenWalk() {
        BodySpec.Part p = new BodySpec.Part("a", 0, 0, 0, 1, List.of("a_a", "a_b"), "a_atk", 0);
        assertEquals("a", BodyMath.frame(p, false, 3, false));
        assertEquals("a_b", BodyMath.frame(p, true, 3, false));
        assertEquals("a_a", BodyMath.frame(p, true, 4, false));
        assertEquals("a_atk", BodyMath.frame(p, true, 4, true));
        BodySpec.Part still = new BodySpec.Part("b", 0, 0, 0, 1, List.of(), null, 0);
        assertEquals("b", BodyMath.frame(still, true, 1, true));
        assertEquals(List.of("a", "a_a", "a_b", "a_atk"), p.models());
    }

    @Test
    void spinningPartsAreSentSparselyAndKeepTheirDirection() {
        assertEquals(0, BodyMath.spinPeriod(0));
        assertEquals(10, BodyMath.spinPeriod(60));   // wraith shard: one update per half second
        assertEquals(10, BodyMath.spinPeriod(-200)); // fastest sand breeze ring: 100 degrees per update
        assertEquals(4, BodyMath.spinPeriod(600));   // a very fast part still turns < 180 degrees per update
        assertEquals(2, BodyMath.spinPeriod(5000));
        near(0, BodyMath.spinAngle(120, 0));
        near(60, BodyMath.spinAngle(120, 10));
        near(300, BodyMath.spinAngle(-120, 10));     // negative spin wraps into 0..360
        near(0, BodyMath.spinAngle(90, 80));         // 360 degrees after 4 s
    }

    @Test
    void parserAcceptsAPlateLiftOnlyBody() throws Exception {
        ContentIssues issues = new ContentIssues();
        BodySpec b = BodyParser.parse(new ContentContext(issues), yaml("body: {hide_base: false, plate_lift: 0.3}"),
                EntityType.SKELETON);
        assertTrue(issues.all().isEmpty(), issues.all()::toString);
        assertTrue(b.parts().isEmpty());
        assertEquals(0.3, b.plateLift(), 1e-9);
        // a hidden base still needs something to draw
        issues = new ContentIssues();
        assertNull(BodyParser.parse(new ContentContext(issues), yaml("body: {plate_lift: 0.3}"), EntityType.SKELETON));
        assertFalse(issues.all().isEmpty());
    }

    @Test
    void bobIsZeroWithoutAmplitude() {
        near(0, BodyMath.bob(0, 7));
        near(0.1f, BodyMath.bob(0.1, 10));
    }

    private static YamlConfiguration yaml(String text) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(text);
        return y;
    }

    @Test
    void parserReadsAFullBody() throws Exception {
        var y = yaml("""
                body:
                  hide_base: true
                  shadow: 0.7
                  plate_lift: 0.4
                  squash: true
                  hurt: none
                  death: fade
                  parts:
                    - {model: mob_body/rust_golem, at: [0, 1.4, 0], walk: [mob_body/rust_golem_a, mob_body/rust_golem_b], attack: mob_body/rust_golem_atk}
                    - {model: mob_body/gear, at: [0.2, 2, -0.3], scale: 0.5, spin: 90}
                """);
        ContentIssues issues = new ContentIssues();
        BodySpec b = BodyParser.parse(new ContentContext(issues), y, EntityType.IRON_GOLEM);
        assertTrue(issues.all().isEmpty(), issues.all()::toString);
        assertTrue(b.hideBase());
        assertEquals(0.7, b.shadow(), 1e-9);
        assertEquals(0.4, b.plateLift(), 1e-9);
        assertTrue(b.squash());
        assertEquals(BodySpec.Hurt.NONE, b.hurt());
        assertEquals(BodySpec.Death.FADE, b.death());
        assertEquals(2, b.parts().size());
        BodySpec.Part main = b.parts().getFirst();
        assertEquals(1.4, main.y(), 1e-9);
        assertEquals(List.of("mob_body/rust_golem_a", "mob_body/rust_golem_b"), main.walk());
        assertEquals("mob_body/rust_golem_atk", main.attack());
        assertEquals(90, b.parts().get(1).spin(), 1e-9);
        assertEquals(5, b.models().size());
    }

    @Test
    void parserDefaultsForAccessoryBodies() throws Exception {
        var y = yaml("""
                body: {hide_base: false, vanilla_horns: false, parts: [{model: mob_body/old_ram_horns, at: [0, 1.2, 0.55]}]}
                """);
        ContentIssues issues = new ContentIssues();
        BodySpec b = BodyParser.parse(new ContentContext(issues), y, EntityType.GOAT);
        assertTrue(issues.all().isEmpty(), issues.all()::toString);
        assertFalse(b.hideBase());
        assertFalse(b.vanillaHorns());
        assertEquals(0, b.shadow(), 1e-9);
        assertEquals(BodySpec.Death.NONE, b.death());
        assertEquals(BodySpec.Hurt.TINT, b.hurt());
    }

    @Test
    void parserRejectsBrokenBodies() throws Exception {
        ContentIssues issues = new ContentIssues();
        assertNull(BodyParser.parse(new ContentContext(issues), yaml("body: {parts: []}"), EntityType.SPIDER));
        assertFalse(issues.all().isEmpty());

        issues = new ContentIssues();
        BodyParser.parse(new ContentContext(issues), yaml("body: {parts: [{model: 'Bad Model'}]}"), EntityType.SPIDER);
        assertFalse(issues.all().isEmpty());

        issues = new ContentIssues();
        BodySpec b = BodyParser.parse(new ContentContext(issues), yaml("""
                body: {hide_base: false, frog_variant: cold, parts: [{model: mob_body/x, at: [0, 1]}]}
                """), EntityType.ZOMBIE);
        assertNull(b.frogVariant());
        assertEquals(2, issues.all().size(), issues.all()::toString); // frog_variant on a zombie + bad 'at'
    }

    @Test
    void neckPartsTurnWithTheHead() {
        // horns 0.8 above and 0.5 ahead of a neck pivot at 0.6 height
        BodySpec.Part p = new BodySpec.Part("mob_body/h", 0, 1.4, 0.5, 1, List.of(), null, 0, new BodySpec.Pivot(0, 0.6, 0));
        // head looking straight along the body (yaw 0): part sits 0.5 ahead (+Z) of the pivot
        Transformation t = BodyMath.neck(p, 1, 0, 0, 0, 1, 0);
        near(0, t.getTranslation().x);
        near(0.4f, t.getTranslation().y);
        near(0.5f, t.getTranslation().z);
        // head turned 90 degrees (yaw 90 faces -X): the part swings to -X around the pivot
        t = BodyMath.neck(p, 1, 0, 90, 0, 1, 0);
        near(-0.5f, t.getTranslation().x);
        near(0, t.getTranslation().z);
        // looking down 90 degrees: the forward offset becomes down, the up offset forward
        t = BodyMath.neck(p, 1, 0, 0, 90, 1, 0);
        near(0.6f - 0.5f - 1, t.getTranslation().y);
        near(0.8f, t.getTranslation().z);
        // base scale 2 doubles every distance
        t = BodyMath.neck(p, 2, 0, 0, 0, 1, 0);
        near(2 * 1.4f - 1, t.getTranslation().y);
        near(1.0f, t.getTranslation().z);
        near(2, t.getScale().x);
    }

    @Test
    void parserReadsANeckPivot() throws Exception {
        var y = yaml("""
                body: {hide_base: false, vanilla_horns: false, parts: [{model: mob_body/horns, at: [0, 1.4, 0.5], neck: [0, 0.6, 0]}]}
                """);
        ContentIssues issues = new ContentIssues();
        BodySpec b = BodyParser.parse(new ContentContext(issues), y, EntityType.GOAT);
        assertTrue(issues.all().isEmpty(), issues.all()::toString);
        assertEquals(0.6, b.parts().getFirst().neck().y(), 1e-9);
    }

    @Test
    void breathingPartsScaleAboutTheirCentreAndAreSentOften() {
        near(1, BodyMath.pulse(0, 7));
        near(1, BodyMath.pulse(0.2, 0));
        // peak and trough sit a quarter / three quarters of the way through the period (30 ticks: tick 7 and 22)
        int q = BodyMath.PULSE_TICKS / 4, q3 = BodyMath.PULSE_TICKS * 3 / 4;
        near((float) (1 + 0.2 * Math.sin(2 * Math.PI * q / BodyMath.PULSE_TICKS)), BodyMath.pulse(0.2, q));
        assertTrue(BodyMath.pulse(0.2, q) > 1.19f && BodyMath.pulse(0.2, q3) < 0.81f);
        BodySpec.Part ring = new BodySpec.Part("ring", 0, 2, 0.5, 1.5, List.of(), null, 0, null, 15, 0.2);
        Transformation rest = BodyMath.transform(ring, 1.6, 0, 0, 1, 0, 0, 1);
        Transformation big = BodyMath.transform(ring, 1.6, 0, 0, 1, 0, 0, 1, 1.2f);
        near(rest.getScale().x() * 1.2f, big.getScale().x());
        near(rest.getScale().y() * 1.2f, big.getScale().y());
        // the centre stays put: it is a breath, not a drift
        near(rest.getTranslation().y(), big.getTranslation().y());
        near(rest.getTranslation().z(), big.getTranslation().z());
    }

    @Test
    void ringParticlesAreEvenlySpacedUnitDirections() {
        float[][] r = BodyMath.ring(8);
        assertEquals(8, r.length);
        for (float[] d : r) near(1, (float) Math.hypot(d[0], d[1]));
        near(1, r[0][0]);
        near(0, r[0][1]);
        near(-1, r[4][0]);
        near(1, r[2][1]);
        assertEquals(0, BodyMath.ring(0).length);
    }

    @Test
    void effectPointsTurnWithTheBodyAndScale() {
        BodySpec.Fx fx = new BodySpec.Fx(new gg.resona.mob.model.ParticleSpec(org.bukkit.Particle.GLOW, 4, 0.3, 0.01),
                0.5, 2.0, 1.0, 0, 10);
        Vector3f p = BodyMath.fxPoint(fx, 1.6, 0, 0.1f);
        // yaw 0 faces +Z, the body's right is -X
        near(-0.8f, p.x());
        near(3.3f, p.y());
        near(1.6f, p.z());
        Vector3f q = BodyMath.fxPoint(fx, 1.6, 180, 0);
        near(0.8f, q.x());
        near(-1.6f, q.z());
    }

    @Test
    void parserReadsGlowPulseAndParticles() throws Exception {
        var y = yaml("""
                body:
                  ambient: {particle: glow, count: 2, spread: 0.6, speed: 0.01, at: [0, 2.9, 0.3], every: 12}
                  fx:
                    attack: {particle: scrape, count: 16, speed: 0.2, ring: 0.6, at: [0.6, 1.2, 0.8]}
                    cast: {particle: glow, count: 20, ring: 0.4, at: [0, 2.9, 0.4]}
                  parts:
                    - {model: mob_body/k, at: [0, 1.5, 0]}
                    - {model: mob_body/k_rings, at: [0, 2.9, 0.3], glow: 15, pulse: 0.15}
                """);
        ContentIssues issues = new ContentIssues();
        BodySpec b = BodyParser.parse(new ContentContext(issues), y, EntityType.ZOMBIE_VILLAGER);
        assertTrue(issues.all().isEmpty(), issues.all()::toString);
        assertEquals(-1, b.parts().get(0).glow());
        assertEquals(0, b.parts().get(0).pulse(), 1e-9);
        assertEquals(15, b.parts().get(1).glow());
        assertEquals(0.15, b.parts().get(1).pulse(), 1e-9);
        assertEquals(org.bukkit.Particle.GLOW, b.ambient().particle().particle());
        assertEquals(12, b.ambient().every());
        assertEquals(2.9, b.ambient().y(), 1e-9);
        assertEquals(0.6, b.attackFx().ring(), 1e-9);
        assertEquals(16, b.attackFx().particle().count());
        assertEquals(org.bukkit.Particle.GLOW, b.castFx().particle().particle());

        issues = new ContentIssues();
        BodyParser.parse(new ContentContext(issues), yaml("""
                body:
                  ambient: {particle: dust, every: 2}
                  fx: {strike: {particle: glow}}
                  parts: [{model: mob_body/k, glow: 20, pulse: 2}]
                """), EntityType.ZOMBIE);
        // dust needs data, every < 5, unknown fx key, glow > 15, pulse > 0.5
        assertEquals(5, issues.all().size(), issues.all()::toString);
    }
}
