package gg.resona.mob.body;

import gg.resona.core.util.Keys;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.PackModels;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Display rigs of every live mob that has a {@link BodySpec} (docs/modules/mob_bodies.md §4). One tick job: heading,
 * walk frames, attack frames, hurt tint, float, squash, spin and the death animation. Parts are non-persistent,
 * {@link Keys#TRANSIENT}-tagged passengers of the mob; they are removed with the mob (death, despawn, chunk unload,
 * module stop) and orphans are swept on chunk load ({@link #isPart}). Transformations are only resent when something
 * changed, so standing rigs cost nothing on the wire; a per-tick update budget spreads big waves over several ticks.
 */
public final class BodyRigs {

    /** Horizontal move in one rig update that can only be a teleport. */
    private static final double JUMP_BLOCKS = 4.0;


    public static final NamespacedKey PART = Keys.of("mob_body_part");
    /** Part transformation updates sent per tick at most (each is one metadata packet per viewer). */
    static final int UPDATE_BUDGET = 480;
    private static final int ATTACH_AGE = 3;
    private static final int ATTACK_TICKS = 6;
    private static final int HURT_TICKS = 10; // the vanilla hurt overlay lasts 10 ticks too
    private static final int DEATH_TICKS = 10;
    private static final Color HURT_TINT = Color.fromRGB(0xFF, 0x70, 0x70);
    /** Fewest ticks between two particle bursts of one body (attack spam must not flood the wire). */
    static final int FX_GAP = 10;
    /** Players within this many blocks see a body's particles. */
    static final int FX_RANGE = 32;

    private final PackModels models;
    private final Supplier<Float> viewRange;
    private final Map<UUID, Rig> rigs = new HashMap<>();
    private final Map<String, ItemStack> stacks = new HashMap<>();
    private final Map<String, ItemStack> tinted = new HashMap<>();
    private long tick;

    /** @param viewRange display view range multiplier (1 = 64 blocks) */
    public BodyRigs(PackModels models, Supplier<Float> viewRange) {
        this.models = models;
        this.viewRange = viewRange;
    }

    static final class Slot {
        final BodySpec.Part p;
        final ItemDisplay d;
        /** Index of the part in the body spec (missing models leave gaps among the slots). */
        int index;
        String shown;
        boolean tint;
        float spin;

        Slot(BodySpec.Part p, ItemDisplay d) {
            this.p = p;
            this.d = d;
            this.shown = p.model();
        }
    }

    static final class Rig {
        final ActiveMob m;
        final BodySpec spec;
        final double s;
        final List<Slot> parts = new ArrayList<>();
        float attach = Float.NaN;
        int age;
        float yaw = Float.NaN;
        float pitch;
        float headYaw;
        float headPitch;
        boolean neck;
        int step;
        boolean up;
        boolean moving;
        Location last;
        long attackUntil;
        long hurtUntil;
        long deathStart = -1;
        boolean airborne;
        long squashUntil;
        long spinNext;
        int spinPeriod;
        float squashY = 1;
        boolean wasAttacking;
        boolean wasCasting;
        long fxNext;
        final int fxPhase;

        Rig(ActiveMob m, BodySpec spec, double s) {
            this.m = m;
            this.spec = spec;
            this.s = s;
            double spin = 0;
            for (BodySpec.Part p : spec.parts()) {
                neck |= p.neck() != null;
                spin = Math.max(spin, Math.abs(p.spin()));
            }
            spinPeriod = BodyMath.spinPeriod(spin);
            boolean pulse = false;
            for (BodySpec.Part p : spec.parts()) pulse |= p.pulse() > 0;
            // breathing parts need a steady trickle of scale updates, like spinning ones need angle updates
            if (pulse) spinPeriod = spinPeriod == 0 ? BodyMath.PULSE_STEP : Math.min(spinPeriod, BodyMath.PULSE_STEP);
            fxPhase = Math.floorMod(m.uuid.hashCode(), 200);
        }
    }

    public static boolean isPart(Entity e) {
        return e instanceof ItemDisplay && e.getPersistentDataContainer().has(PART, PersistentDataType.BYTE);
    }

    /** Whether the body can be drawn: its main part's model is in the bundled pack (else the vanilla body shows). */
    public boolean drawable(BodySpec spec) {
        return spec != null && !spec.parts().isEmpty() && models.has(spec.parts().getFirst().model());
    }

    /**
     * Builds the rig of a freshly spawned mob (before its nameplate, so {@code plate_lift} applies). Parts whose
     * models are missing from the pack are skipped; without the main part no rig is built and the base stays visible.
     */
    public void attach(ActiveMob m) {
        BodySpec spec = m.def.body();
        if (spec == null || rigs.containsKey(m.uuid)) return;
        if (!drawable(spec)) {
            // a part-less body (plate_lift only: a tall 3D helmet or crown on a shell) still raises the nameplate
            if (spec.parts().isEmpty()) m.plateLift += (float) (spec.plateLift() * scale(m.entity));
            return;
        }
        double s = scale(m.entity);
        Rig r = new Rig(m, spec, s);
        Location at = m.entity.getLocation();
        float range = viewRange.get() * (float) Math.max(1, s);
        for (int pi = 0; pi < spec.parts().size(); pi++) {
            BodySpec.Part p = spec.parts().get(pi);
            if (!models.has(p.model())) continue;
            boolean main = r.parts.isEmpty();
            ItemDisplay d = at.getWorld().spawn(at, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
                e.getPersistentDataContainer().set(PART, PersistentDataType.BYTE, (byte) 1);
                e.setItemStack(stack(p.model(), false));
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setViewRange(range);
                e.setRotation(0, 0);
                if (p.glow() >= 0) e.setBrightness(new Display.Brightness(p.glow(), p.glow()));
                if (main && spec.hideBase() && spec.shadow() > 0) {
                    e.setShadowRadius((float) (spec.shadow() * s));
                    e.setShadowStrength(0.7f);
                }
                // hidden until the passenger point is known (a part placed on the spawn tick floats, §2.4)
                e.setTransformation(new Transformation(new Vector3f(), new org.joml.Quaternionf(), new Vector3f(),
                        new org.joml.Quaternionf()));
            });
            if (!m.entity.addPassenger(d)) {
                d.remove();
                continue;
            }
            Slot slot = new Slot(p, d);
            slot.index = pi;
            r.parts.add(slot);
        }
        if (r.parts.isEmpty()) return;
        if (spec.hideBase()) m.entity.setInvisible(true);
        m.plateLift += (float) (spec.plateLift() * s);
        rigs.put(m.uuid, r);
    }

    private static double scale(LivingEntity e) {
        var a = e.getAttribute(org.bukkit.attribute.Attribute.SCALE);
        double s = a == null ? 1 : a.getValue();
        if (e instanceof org.bukkit.entity.Slime sl) s *= sl.getSize();
        return s;
    }

    public boolean has(ActiveMob m) {
        return rigs.containsKey(m.uuid);
    }

    public int size() {
        return rigs.size();
    }

    /** The mob hit something or started a cast: attack frames for a few ticks. */
    public void attack(ActiveMob m) {
        Rig r = rigs.get(m.uuid);
        if (r != null && r.deathStart < 0) r.attackUntil = tick + ATTACK_TICKS;
    }

    /** The mob took damage: tint the parts red (the hidden base has no hurt overlay of its own). */
    public void hurt(ActiveMob m) {
        Rig r = rigs.get(m.uuid);
        if (r != null && r.deathStart < 0 && r.spec.hurt() == BodySpec.Hurt.TINT) r.hurtUntil = tick + HURT_TICKS;
    }

    /** The mob died: start the death animation; the parts go with the corpse (or after the animation at the latest). */
    public void die(ActiveMob m) {
        Rig r = rigs.get(m.uuid);
        if (r == null || r.deathStart >= 0) return;
        r.deathStart = tick;
        r.hurtUntil = tick + HURT_TICKS;
        if (r.spec.death() == BodySpec.Death.NONE || Float.isNaN(r.attach)) return;
        float yaw = Float.isNaN(r.yaw) ? r.m.entity.getBodyYaw() : r.yaw;
        for (Slot sl : r.parts) {
            if (!sl.d.isValid()) continue;
            if (r.spec.hurt() == BodySpec.Hurt.TINT) sl.d.setItemStack(stack(sl.shown, true));
            Transformation t = BodyMath.transform(sl.p, r.s, yaw, r.pitch, r.attach, 0, sl.spin, 1);
            if (r.spec.death() == BodySpec.Death.TOPPLE) t = BodyMath.topple(t, yaw, r.attach, 90);
            else t = new Transformation(t.getTranslation(), t.getLeftRotation(), new Vector3f(0.01f), t.getRightRotation());
            sl.d.setInterpolationDelay(0);
            sl.d.setInterpolationDuration(DEATH_TICKS);
            sl.d.setTransformation(t);
        }
    }

    /** Removes the rig's parts (mob removed). */
    public void remove(ActiveMob m) {
        Rig r = rigs.remove(m.uuid);
        if (r != null) discard(r);
    }

    public void clear() {
        for (Rig r : rigs.values()) discard(r);
        rigs.clear();
    }

    private static void discard(Rig r) {
        for (Slot sl : r.parts) if (sl.d.isValid()) sl.d.remove();
        r.parts.clear();
    }

    /** Per-tick update; {@code awake} are the mobs near players (only those animate). */
    public void tick(Collection<ActiveMob> awake) {
        tick++;
        if (rigs.isEmpty()) return;
        int budget = UPDATE_BUDGET;
        for (Iterator<Rig> it = rigs.values().iterator(); it.hasNext(); ) {
            Rig r = it.next();
            if (r.deathStart >= 0) {
                if (tick - r.deathStart > 30 || !r.m.entity.isValid()) {
                    discard(r);
                    it.remove();
                }
                continue;
            }
            if (!r.m.entity.isValid()) {
                discard(r);
                it.remove();
                continue;
            }
            r.age++;
            if (Float.isNaN(r.attach)) {
                if (r.age >= ATTACH_AGE) budget -= measure(r);
                continue;
            }
        }
        // Start at a rotating offset so that, when the budget runs out in a big crowd, a different slice of
        // mobs misses the update each tick instead of the same ones freezing for good.
        int n = awake.size();
        if (n == 0) return;
        ActiveMob[] list = awake.toArray(new ActiveMob[0]);
        int start = (int) (tick % n);
        for (int i = 0; i < n && budget > 0; i++) {
            ActiveMob m = list[(start + i) % n];
            Rig r = rigs.get(m.uuid);
            if (r == null || r.deathStart >= 0 || Float.isNaN(r.attach)) continue;
            budget -= animate(r);
        }
    }

    /** Reads the passenger point once the parts have ticked on their vehicle, then shows them. */
    private int measure(Rig r) {
        Slot first = r.parts.getFirst();
        if (!first.d.isValid() || !first.d.isInsideVehicle()) return 0;
        r.attach = (float) (first.d.getY() - r.m.entity.getY());
        r.yaw = r.m.entity.getBodyYaw();
        r.last = r.m.entity.getLocation();
        r.headYaw = r.last.getYaw();
        r.headPitch = r.last.getPitch();
        return send(r, 0, false);
    }

    private int animate(Rig r) {
        LivingEntity e = r.m.entity;
        Location now = e.getLocation();
        float yaw = e.getBodyYaw();
        boolean sameWorld = r.last != null && r.last.getWorld() == now.getWorld();
        double dx = sameWorld ? now.getX() - r.last.getX() : 0, dz = sameWorld ? now.getZ() - r.last.getZ() : 0;
        double moved = Math.hypot(dx, dz);
        boolean jumped = r.last != null && (!sameWorld || moved > JUMP_BLOCKS);
        r.last = now;
        boolean attackingNow = tick < r.attackUntil || r.m.cast != null || r.m.vanillaAttack && e.isHandRaised();
        if (jumped) {
            // a teleport (ours, a blink ability, or a vanilla base's own) hands the riding parts the destination's
            // yaw as their own rotation; on top of the transform's heading that turns the body twice and skews it
            for (Slot sl : r.parts) if (sl.d.isValid()) sl.d.setRotation(0, 0);
            moved = 0;
        } else if (moved > 0.05 && !attackingNow) {
            // kiting and other backward moves keep the base looking at its target: the rig turns to where it walks
            // instead of moonwalking with a walk cycle
            float moveYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            if (Math.abs(BodyMath.wrap(moveYaw - yaw)) > 100f) yaw = moveYaw;
        }
        boolean changed = jumped || Math.abs(BodyMath.wrap(yaw - r.yaw)) > 1.5f;
        if (r.spec.pitch()) {
            float pitch = now.getPitch();
            if (Math.abs(pitch - r.pitch) > 2f) {
                r.pitch = pitch;
                changed = true;
            }
        }
        if (r.neck) {
            // Bukkit reports a living entity's head yaw as its location yaw
            float hy = now.getYaw(), hp = now.getPitch();
            if (Math.abs(BodyMath.wrap(hy - r.headYaw)) > 2f || Math.abs(hp - r.headPitch) > 2f) {
                r.headYaw = hy;
                r.headPitch = hp;
                changed = true;
            }
        }
        boolean wasMoving = r.moving;
        r.moving = moved > 0.02;
        boolean step = r.moving && tick % 4 == 0;
        if (step) {
            r.step++;
            r.up = !r.up;
            changed = true;
        } else if (wasMoving && !r.moving) {
            r.up = false;
            changed = true;
        }
        if (r.spec.squash()) {
            boolean air = !e.isOnGround();
            if (air != r.airborne) {
                r.airborne = air;
                r.squashY = air ? 1.15f : 0.85f;
                r.squashUntil = tick + 3;
                changed = true;
            } else if (r.squashY != 1 && tick >= r.squashUntil) {
                r.squashY = 1;
                changed = true;
            }
        }
        if (bob(r) > 0 && tick % 4 == 0) changed = true;
        // Spinning parts (rings, shards) are sent a target angle SPIN_PERIOD-ish ticks ahead and the client
        // interpolates the turn, instead of a packet every other tick while the mob stands still.
        boolean spinDue = r.spinPeriod > 0 && tick >= r.spinNext;
        // vanilla ranged attackers: the whole bow draw / crossbow load shows the aiming frame, not only the release
        boolean attacking = attackingNow;
        boolean tint = tick < r.hurtUntil;
        int sent = 0;
        // a boss phase may dress the body differently (boss.phases[].frames); casting = an ability's telegraph
        List<BodySpec.Frames> phaseFrames = r.m.boss != null ? r.m.boss.spec.framesThrough(r.m.boss.phase()) : List.of();
        boolean casting = gg.resona.mob.ability.AbilityRunner.winding(r.m);
        sent += effects(r, attacking, casting);
        for (Slot sl : r.parts) {
            BodySpec.Frames over = sl.index < phaseFrames.size() ? phaseFrames.get(sl.index) : null;
            String want = BodyMath.frame(sl.p, over, r.moving, r.step, attacking, casting);
            if (!want.equals(sl.shown) || tint != sl.tint) {
                if (!models.has(want)) want = sl.p.model();
                sl.shown = want;
                sl.tint = tint;
                sl.d.setItemStack(stack(want, tint));
                sent++;
            }
        }
        if (!changed && !spinDue) return sent;
        r.yaw = yaw;
        return sent + send(r, jumped ? 0 : step ? 4 : changed ? 2 : r.spinPeriod, step);
    }

    /** Float amplitude now: a boss phase may start (or stop) hovering ({@code boss.phases[].bob}). */
    private static double bob(Rig r) {
        return r.m.boss != null ? r.m.boss.spec.bobThrough(r.m.boss.phase(), r.spec.bob()) : r.spec.bob();
    }

    /**
     * Body particles: a burst when an attack or cast frame starts (rate-limited by {@link #FX_GAP}) and the ambient
     * trickle every {@link BodySpec.Fx#every()} ticks (staggered per mob). Only awake rigs get here, and only players
     * within {@link #FX_RANGE} blocks receive them. Returns the packets' weight against the update budget.
     */
    private int effects(Rig r, boolean attacking, boolean casting) {
        BodySpec spec = r.spec;
        int n = 0;
        BodySpec.Fx burst = null;
        if (casting && !r.wasCasting) burst = spec.castFx() != null ? spec.castFx() : spec.attackFx();
        else if (attacking && !r.wasAttacking) burst = casting && spec.castFx() != null ? spec.castFx() : spec.attackFx();
        r.wasAttacking = attacking;
        r.wasCasting = casting;
        if (burst != null && tick >= r.fxNext) {
            r.fxNext = tick + FX_GAP;
            n += spawn(r, burst);
        }
        BodySpec.Fx amb = spec.ambient();
        if (amb != null && (tick + r.fxPhase) % amb.every() == 0) n += spawn(r, amb);
        return n;
    }

    private int spawn(Rig r, BodySpec.Fx fx) {
        LivingEntity e = r.m.entity;
        float yaw = Float.isNaN(r.yaw) ? e.getBodyYaw() : r.yaw;
        Vector3f o = BodyMath.fxPoint(fx, r.s, yaw, BodyMath.bob(bob(r) * r.s, tick));
        Location at = e.getLocation().add(o.x, o.y, o.z);
        var p = fx.particle();
        if (fx.ring() <= 0) {
            double sp = p.spread() * r.s;
            p.particle().builder().location(at).count(p.count()).offset(sp, sp, sp).speed(p.speed())
                    .receivers(FX_RANGE).spawn();
            return 1;
        }
        // a ring: each particle starts on the circle and flies outward (count 0 = offset is the direction)
        double rad = fx.ring() * r.s;
        for (float[] d : BodyMath.ring(p.count())) {
            p.particle().builder().location(at.clone().add(d[0] * rad, 0, d[1] * rad)).count(0)
                    .offset(d[0], 0, d[1]).speed(p.speed()).receivers(FX_RANGE).spawn();
        }
        return Math.max(1, p.count() / 4);
    }

    private int send(Rig r, int interpolation, boolean stepped) {
        float lift = (r.up && stepped ? 0.04f : 0) + BodyMath.bob(bob(r) * r.s, tick);
        int n = 0;
        // spin angle at the end of this interpolation, so consecutive sends join into one continuous turn
        r.spinNext = tick + Math.max(1, interpolation);
        for (Slot sl : r.parts) {
            if (!sl.d.isValid()) continue;
            if (sl.p.spin() != 0) sl.spin = BodyMath.spinAngle(sl.p.spin(), tick + interpolation);
            sl.d.setInterpolationDelay(0);
            sl.d.setInterpolationDuration(interpolation);
            sl.d.setTransformation(sl.p.neck() != null
                    ? BodyMath.neck(sl.p, r.s, r.yaw, r.headYaw, r.headPitch, r.attach, lift)
                    : BodyMath.transform(sl.p, r.s, r.yaw, r.pitch, r.attach, lift, sl.spin, r.squashY,
                    BodyMath.pulse(sl.p.pulse(), tick + interpolation)));
            n++;
        }
        return n;
    }

    private ItemStack stack(String model, boolean tint) {
        Map<String, ItemStack> cache = tint ? tinted : stacks;
        return cache.computeIfAbsent(model, k -> {
            ItemStack it = ItemStack.of(Material.PAPER);
            it.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", k));
            if (tint) it.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addColor(HURT_TINT).build());
            return it;
        }).clone();
    }
}
