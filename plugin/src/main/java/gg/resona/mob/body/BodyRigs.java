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
    /** Ticks the strike frame stays after a blow lands. */
    private static final int STRIKE_HOLD = 6;
    /** Fewest ticks between two frames of a walk cycle. */
    private static final int FRAME_GAP = 2;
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
        /** Taken off for now ({@link #hide}). */
        boolean hidden;
        float spin;
        /** Frame set in use (the part's own, or a boss phase's on top) with its in-between frames. */
        BodyFrames frames;
        BodySpec.Frames over;

        Slot(BodySpec.Part p, ItemDisplay d, BodyFrames frames) {
            this.p = p;
            this.d = d;
            this.shown = p.model();
            this.frames = frames;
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
        /** Walk cycle position (turns) and the tick its frame last changed. */
        double cycle;
        long frameNext;
        boolean moving;
        long movingUntil;
        Location last;
        /** Current blow: started, lands, strike frame ends. */
        long attackStart = Long.MIN_VALUE / 4;
        long attackLands;
        long attackUntil;
        long hurtUntil;
        BodyPose pose = BodyPose.REST;
        final BodyPose.Input in = new BodyPose.Input();
        long poseNext;
        double speed;
        boolean glowing;
        long deathStart = -1;
        boolean airborne;
        long landedAt = Long.MIN_VALUE / 4;
        long spinNext;
        int spinPeriod;
        boolean wasAttacking;
        boolean wasCasting;
        long castUntil;
        /** Named frame held for now ({@link #pose}). */
        String held;
        long heldUntil;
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
        attach(m, m.def.body());
    }

    /** Dresses a living mob in another body ({@code null} = its own again), at the size it has now. */
    public void wear(ActiveMob m, BodySpec other) {
        Rig old = rigs.get(m.uuid);
        if (old == null || old.deathStart >= 0) return;
        BodySpec want = other == null ? m.def.body() : other;
        if (!drawable(want)) return;
        m.plateLift -= (float) (old.spec.plateLift() * old.s);
        remove(m);
        attach(m, want);
        m.plateDirty = true;
    }

    private void attach(ActiveMob m, BodySpec spec) {
        if (spec == null || rigs.containsKey(m.uuid)) return;
        if (!drawable(spec)) {
            // a part-less body (plate_lift only: a tall 3D helmet or crown on a shell) still raises the nameplate
            if (spec.parts().isEmpty()) m.plateLift += (float) (spec.plateLift() * scale(m));
            return;
        }
        double s = scale(m);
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
            Slot slot = new Slot(p, d, BodyFrames.of(p, null, models::has));
            slot.index = pi;
            r.parts.add(slot);
        }
        if (r.parts.isEmpty()) return;
        if (spec.hideBase()) m.entity.setInvisible(true);
        m.plateLift += (float) (spec.plateLift() * s);
        r.in.gait = m.def.move();
        r.in.height = m.entity.getHeight();
        rigs.put(m.uuid, r);
    }

    /**
     * Outline of a mob in {@code colour} (null = off). The hidden carrier never glows (its vanilla shape would show):
     * the parts carry the outline. False when the mob has no rig.
     */
    public boolean glow(ActiveMob m, Color colour) {
        Rig r = rigs.get(m.uuid);
        if (r == null) return false;
        r.glowing = colour != null;
        for (Slot sl : r.parts) {
            if (!sl.d.isValid()) continue;
            sl.d.setGlowColorOverride(colour);
            sl.d.setGlowing(r.glowing);
        }
        return true;
    }

    /** Size the body is drawn at (its carrier may be cut smaller, {@link BodySpec#box()}). */
    private static double scale(ActiveMob m) {
        var a = m.entity.getAttribute(org.bukkit.attribute.Attribute.SCALE);
        double s = a == null ? 1 : a.getValue();
        return m.def.body() == null ? s : s / m.def.body().box();
    }

    public boolean has(ActiveMob m) {
        return rigs.containsKey(m.uuid);
    }

    public int size() {
        return rigs.size();
    }

    /** A blow or shot starts now and lands {@code wind} ticks later: draws back, strikes, recovers. */
    public void attack(ActiveMob m, int wind) {
        attack(m, wind, STRIKE_HOLD);
    }

    /** As above, holding the strike frame for {@code hold} ticks after it lands. */
    public void attack(ActiveMob m, int wind, int hold) {
        Rig r = rigs.get(m.uuid);
        if (r == null || r.deathStart >= 0) return;
        r.attackStart = tick;
        r.attackLands = tick + wind;
        r.attackUntil = r.attackLands + hold;
        r.poseNext = 0;
    }

    /** Holds the casting pose for {@code ticks} (signature attacks with a gesture instead of a blow). */
    public void cast(ActiveMob m, int ticks) {
        Rig r = rigs.get(m.uuid);
        if (r == null || r.deathStart >= 0) return;
        r.castUntil = tick + ticks;
        r.poseNext = 0;
    }

    /**
     * Holds the frame {@code <rest>_<name>} on every part that has one (a dive, a roll, a raised head) for {@code ticks};
     * 0 lets go. It wins over walking and striking.
     */
    public void pose(ActiveMob m, String name, int ticks) {
        Rig r = rigs.get(m.uuid);
        if (r == null || r.deathStart >= 0) return;
        r.held = ticks > 0 ? name : null;
        r.heldUntil = tick + ticks;
        r.poseNext = 0;
    }

    /** Takes parts off the body, or puts them back: those whose model id contains one of {@code names} (none = every part). */
    public void hide(ActiveMob m, boolean hidden, String... names) {
        Rig r = rigs.get(m.uuid);
        if (r == null || r.deathStart >= 0) return;
        for (Slot sl : r.parts) {
            boolean hit = names.length == 0;
            for (String n : names) hit |= sl.p.model().contains(n);
            if (!hit || sl.hidden == hidden) continue;
            sl.hidden = hidden;
            if (sl.d.isValid()) sl.d.setItemStack(hidden ? ItemStack.empty() : stack(sl.shown, sl.tint));
        }
    }

    /** Damage dealt outside a basic attack (abilities, contact): strike frame at once, unless a blow is under way. */
    public void attack(ActiveMob m) {
        Rig r = rigs.get(m.uuid);
        if (r != null && tick >= r.attackUntil) attack(m, 0);
    }

    /** The mob took damage: tint the parts red (the hidden base has no hurt overlay of its own). */
    public void hurt(ActiveMob m) {
        Rig r = rigs.get(m.uuid);
        if (r != null && r.deathStart < 0 && r.spec.hurt() == BodySpec.Hurt.TINT) {
            r.hurtUntil = tick + HURT_TICKS;
            r.poseNext = 0;
        }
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
            if (r.spec.hurt() == BodySpec.Hurt.TINT && !sl.hidden) sl.d.setItemStack(stack(sl.shown, true));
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
        return send(r, 0);
    }

    private int animate(Rig r) {
        LivingEntity e = r.m.entity;
        Location now = e.getLocation();
        float yaw = e.getBodyYaw();
        boolean sameWorld = r.last != null && r.last.getWorld() == now.getWorld();
        double dx = sameWorld ? now.getX() - r.last.getX() : 0, dz = sameWorld ? now.getZ() - r.last.getZ() : 0;
        double dy = sameWorld ? now.getY() - r.last.getY() : 0;
        double moved = Math.hypot(dx, dz);
        boolean jumped = r.last != null && (!sameWorld || moved > JUMP_BLOCKS);
        r.last = now;
        boolean attacking = tick < r.attackUntil || r.m.cast != null;
        straighten(r);
        if (jumped) {
            moved = 0;
            dy = 0;
        } else if (moved > 0.05 && !attacking && !r.in.gait.flies() && e.isOnGround() && tick >= r.hurtUntil) {
            // kiting and other backward moves keep the base looking at its target: the rig turns to where it walks
            // instead of moonwalking with a walk cycle (a backward leap or a knockback keeps its facing)
            float moveYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            if (Math.abs(BodyMath.wrap(moveYaw - yaw)) > 100f) yaw = moveYaw;
        }
        // big bodies turn slowly; the frame heading eases toward the carrier's instead of snapping to it
        boolean glides = r.in.gait == gg.resona.mob.model.Gait.GLIDE;
        float maxTurn = r.in.gait == gg.resona.mob.model.Gait.LUMBER || glides ? 9 : 24;
        float turn = Math.clamp(BodyMath.wrap(yaw - r.yaw), -maxTurn, maxTurn);
        if (jumped) turn = BodyMath.wrap(yaw - r.yaw);
        float heading = r.yaw + turn;
        boolean changed = jumped;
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
        r.speed += (moved - r.speed) * 0.35;
        if (moved > 0.02) r.movingUntil = tick + 4; // one stalled tick must not break the stride
        r.moving = tick < r.movingUntil;
        boolean flying = r.in.gait.flies();
        // legs follow the ground covered, wings the clock
        double stride = 1.1 * Math.min(3.2, r.in.height) + 0.4;
        if (flying) r.cycle += dy > 0.05 ? 1 / 12.0 : 1 / 18.0;
        else if (glides) r.cycle += r.moving ? 1 / 36.0 : 1 / 56.0; // cloth and chains never hang still
        else if (r.moving) r.cycle += Math.min(1 / 9.0, moved / stride);
        boolean air = !flying && !e.isOnGround();
        if (!air && r.airborne) r.landedAt = tick;
        r.airborne = air;

        BodyPose.Input in = r.in;
        in.cycle = r.cycle;
        in.speed = r.moving || flying ? r.speed : 0;
        in.rise = dy;
        in.turn = jumped ? 0 : turn; // facing another way after a blink is no banked curve
        in.grounded = !air;
        in.clock = gg.resona.mob.runtime.MobRuntime.now() + (r.m.uuid.hashCode() & 31);
        in.lands = (int) (r.attackLands - r.attackStart);
        in.since = tick - r.attackLands < BodyPose.RECOVER && r.attackStart >= 0 ? (int) (tick - r.attackStart) : -1;
        in.hurt = tick < r.hurtUntil ? (int) (HURT_TICKS - (r.hurtUntil - tick)) : -1;
        in.landed = (int) Math.min(100, tick - r.landedAt);
        boolean lively = r.moving || flying || glides || in.since >= 0 || in.hurt >= 0 || in.landed < 6 || Math.abs(turn) > 1;
        BodyPose pose = r.pose;
        if (tick >= r.poseNext) {
            pose = BodyPose.of(in);
            r.poseNext = tick + (lively ? 2 : 8);
            if (pose.differs(r.pose) || Math.abs(BodyMath.wrap(heading - r.yaw)) > 1.5f) changed = true;
            if (bob(r) > 0) changed = true;
        }
        // Spinning parts (rings, shards) are sent a target angle SPIN_PERIOD-ish ticks ahead and the client
        // interpolates the turn, instead of a packet every other tick while the mob stands still.
        boolean spinDue = r.spinPeriod > 0 && tick >= r.spinNext;
        boolean tint = tick < r.hurtUntil;
        int sent = 0;
        // a boss phase may dress the body differently (boss.phases[].frames); casting = an ability's telegraph
        List<BodySpec.Frames> phaseFrames = r.m.boss != null && r.spec == r.m.def.body() ? r.m.boss.spec.framesThrough(r.m.boss.phase()) : List.of();
        boolean casting = gg.resona.mob.ability.AbilityRunner.winding(r.m) || tick < r.castUntil;
        sent += effects(r, attacking, casting);
        boolean flip = tick >= r.frameNext;
        if (flip) r.frameNext = tick + FRAME_GAP;
        for (Slot sl : r.parts) {
            BodySpec.Frames over = sl.index < phaseFrames.size() ? phaseFrames.get(sl.index) : null;
            if (over != sl.over) {
                sl.over = over;
                sl.frames = BodyFrames.of(sl.p, over, models::has);
            }
            String want = sl.frames.at(r.moving || flying || glides, r.cycle, casting, r.m.cast != null || tick < r.castUntil,
                    attacking || in.since >= 0 ? (int) (tick - r.attackStart) : -1, in.lands, (int) (r.attackUntil - r.attackStart));
            String held = tick < r.heldUntil && r.held != null ? sl.frames.rest() + "_" + r.held : null;
            if (held != null && models.has(held)) want = held;
            else if (!attacking && !flip && !want.equals(sl.shown)) want = sl.shown;
            if (sl.hidden) continue;
            if (!want.equals(sl.shown) || tint != sl.tint) {
                if (!models.has(want)) want = sl.p.model();
                sl.shown = want;
                sl.tint = tint;
                sl.d.setItemStack(stack(want, tint));
                sent++;
            }
        }
        if (!changed && !spinDue) return sent;
        r.yaw = heading;
        r.pose = pose;
        return sent + send(r, jumped ? 0 : !changed ? r.spinPeriod : lively ? 3 : 9);
    }

    /**
     * Any teleport hands the riding parts the destination's yaw and pitch as their own rotation, however short it was;
     * on top of the transform's heading that turns the body twice and skews it.
     */
    private static void straighten(Rig r) {
        for (Slot sl : r.parts) {
            if (sl.d.isValid() && (sl.d.getYaw() != 0 || sl.d.getPitch() != 0)) sl.d.setRotation(0, 0);
        }
    }

    /** The mob was just teleported: rights its parts before the client is told about the move. */
    public void teleported(ActiveMob m) {
        Rig r = rigs.get(m.uuid);
        if (r != null) straighten(r);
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

    private int send(Rig r, int interpolation) {
        float lift = BodyMath.bob(bob(r) * r.s, tick);
        float pivot = r.in.gait.flies() ? (float) r.in.height / 2 : 0;
        int n = 0;
        // spin angle at the end of this interpolation, so consecutive sends join into one continuous turn
        r.spinNext = tick + Math.max(1, interpolation);
        for (Slot sl : r.parts) {
            if (!sl.d.isValid()) continue;
            if (sl.p.spin() != 0) sl.spin = BodyMath.spinAngle(sl.p.spin(), tick + interpolation);
            sl.d.setInterpolationDelay(0);
            sl.d.setInterpolationDuration(interpolation);
            Transformation t = sl.p.neck() != null
                    ? BodyMath.neck(sl.p, r.s, r.yaw, r.headYaw, r.headPitch, r.attach, lift)
                    : BodyMath.transform(sl.p, r.s, r.yaw, r.pitch, r.attach, lift, sl.spin, r.pose.squash(),
                    BodyMath.pulse(sl.p.pulse(), tick + interpolation));
            sl.d.setTransformation(r.pose.on(t, r.yaw, r.attach, pivot));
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
