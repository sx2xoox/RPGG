package gg.resona.combat.status;

import com.destroystokyo.paper.ParticleBuilder;
import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageType;
import gg.resona.combat.engine.SnapshotCombatant;
import gg.resona.core.balance.Balance;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.core.util.Keys;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Status effects on players and mobs. One ticker walks only entities that currently have effects
 * ({@link #tick()} is called every server tick by the module). Effects are runtime-only except
 * definitions marked {@code persist} on players, which survive relogs through {@link #exportPersistent}.
 *
 * <p>Attribute changes use transient modifiers (never saved). Stunned mobs are made unaware and
 * tagged with a PDC marker so a crash or unload during a stun cannot leave them permanently frozen
 * ({@link #repairLoaded(LivingEntity)}).
 */
public final class StatusEffectEngine {

    /** Callbacks into the combat service. */
    public interface Host {
        Combatant resolve(LivingEntity entity);

        void deal(DamageRequest request);

        void heal(Combatant source, Combatant target, double amount);

        boolean harmAllowed(Combatant source, Combatant target);
    }

    public enum ApplyResult {
        APPLIED, REFRESHED, CONVERTED,
        /** Control effect fully negated by diminishing returns or control resistance. */
        IMMUNE,
        /** Harmful effect between players where PvP is not allowed. */
        BLOCKED,
        UNKNOWN_EFFECT,
        INVALID_TARGET
    }

    public record Persisted(String id, int remainingTicks, int stacks) {
    }

    private static final NamespacedKey MOVE_KEY = Keys.of("combat_status_move");
    private static final NamespacedKey JUMP_KEY = Keys.of("combat_status_jump");
    private static final NamespacedKey ATTACK_KEY = Keys.of("combat_status_attack");
    public static final NamespacedKey UNAWARE_MARK = Keys.of("combat_stun_unaware");
    private static final int MIN_CONTROL_TICKS = 4;
    /** Root on players lasts at most 1 s (PvP: movement lock is the strongest control a player can suffer). */
    private static final int PLAYER_ROOT_MAX_TICKS = 20;
    private static final int PARTICLE_RANGE = 32;

    private static final class Holder {
        final LivingEntity entity;
        final LinkedHashMap<String, ActiveEffect> effects = new LinkedHashMap<>(4);
        boolean attributesDirty;
        boolean madeUnaware;
        boolean prevAware;
        double lastX, lastY, lastZ;
        boolean hasLast;

        Holder(LivingEntity entity) {
            this.entity = entity;
        }
    }

    private final Host host;
    private final Map<UUID, Holder> holders = new HashMap<>();
    private final Map<UUID, DiminishingReturns> diminishing = new HashMap<>();
    private ContentRegistry<StatusEffectDef> registry;
    private long now;
    private int drWindowTicks = 300;

    public StatusEffectEngine(Host host) {
        this.host = host;
    }

    public void registry(ContentRegistry<StatusEffectDef> registry) {
        this.registry = registry;
    }

    public ContentRegistry<StatusEffectDef> registry() {
        return registry;
    }

    public void configure(int drWindowTicks) {
        this.drWindowTicks = Math.max(20, drWindowTicks);
    }

    public long now() {
        return now;
    }

    // ------------------------------------------------------------------ application

    /**
     * Applies (or re-applies) an effect.
     *
     * @param durationTicks 0 for the definition's default
     * @param stacks        stacks to add (≥1)
     * @param potency       flat strength: shield amount, DoT damage per second, heal per second; 0 = derive
     * @param source        applier (snapshotted for DoT), or null
     * @param skill         skill id for damage attribution, or null
     */
    public ApplyResult apply(LivingEntity target, String effectId, Combatant source, int durationTicks, int stacks,
                             double potency, String skill) {
        StatusEffectDef def = registry == null ? null : registry.find(effectId).orElse(null);
        if (def == null) return ApplyResult.UNKNOWN_EFFECT;
        if (target == null || !target.isValid() || target.isDead()) return ApplyResult.INVALID_TARGET;
        Combatant victim = host.resolve(target);
        if (victim == null || victim.health() <= 0) return ApplyResult.INVALID_TARGET;
        if (def.harmful() && source != null && !host.harmAllowed(source, victim)) return ApplyResult.BLOCKED;

        int duration = durationTicks > 0 ? durationTicks : def.durationTicks();
        duration = Math.min(duration, def.maxDurationTicks());
        if (def.mechanic() == StatusMechanic.ROOT && target instanceof Player) {
            duration = Math.min(duration, PLAYER_ROOT_MAX_TICKS);
        }
        if (def.mechanic().diminished()) {
            DiminishingReturns dr = diminishing.computeIfAbsent(target.getUniqueId(), k -> new DiminishingReturns());
            double scale = dr.factor(now) * (1 - Math.clamp(victim.controlResistance(), 0, 1));
            duration = (int) Math.floor(duration * scale);
            if (duration < MIN_CONTROL_TICKS) return ApplyResult.IMMUNE;
            dr.record(now, drWindowTicks);
        }
        if (duration <= 0) return ApplyResult.INVALID_TARGET;
        if (def.mechanic() == StatusMechanic.SHIELD && potency <= 0) {
            // Derived shield: magnitude × max health per stack applied.
            potency = def.magnitude() * victim.maxHealth() * Math.max(1, stacks);
        }

        Combatant snap = source == null ? null
                : source.isSnapshot() ? source : new SnapshotCombatant(source, dealtMultiplier(source.entity()));
        Holder h = holders.computeIfAbsent(target.getUniqueId(), k -> new Holder(target));
        ActiveEffect existing = h.effects.get(def.id());
        ApplyResult result;
        if (existing == null) {
            h.effects.put(def.id(), new ActiveEffect(def, duration, stacks, potency, snap, skill));
            result = ApplyResult.APPLIED;
            onStart(h, def);
        } else {
            existing.reapply(duration, stacks, potency, snap, skill);
            result = ApplyResult.REFRESHED;
        }
        if (def.mechanic().affectsAttributes()) h.attributesDirty = true;
        if (!def.harmful() && def.mechanic() != StatusMechanic.SHIELD && source != null && source.isPlayer()) {
            gg.resona.combat.event.RpgSupportEvent.fire(gg.resona.combat.event.RpgSupportEvent.Kind.BUFF, source.uuid(),
                    target.getUniqueId(), 0, def.id());
        }
        ActiveEffect active = h.effects.get(def.id());
        if (def.convertAt() > 0 && active != null && active.stacks() >= def.convertAt() && def.convertInto() != null) {
            remove(target, def.id());
            ApplyResult conv = apply(target, def.convertInto(), active.source(), def.convertDurationTicks(), 1, 0, active.skill());
            return conv == ApplyResult.APPLIED || conv == ApplyResult.REFRESHED ? ApplyResult.CONVERTED : conv;
        }
        flushAttributes(h);
        return result;
    }

    private void onStart(Holder h, StatusEffectDef def) {
        LivingEntity e = h.entity;
        if (def.mechanic() == StatusMechanic.FREEZE) {
            e.setFreezeTicks(Math.max(e.getFreezeTicks(), Math.max(0, e.getMaxFreezeTicks() - 1)));
        }
        if (def.mechanic() == StatusMechanic.BLEED) {
            Location l = e.getLocation();
            h.lastX = l.getX();
            h.lastY = l.getY();
            h.lastZ = l.getZ();
            h.hasLast = true;
        }
    }

    public boolean remove(LivingEntity target, String effectId) {
        Holder h = holders.get(target.getUniqueId());
        if (h == null) return false;
        ActiveEffect removed = h.effects.remove(effectId);
        if (removed == null) return false;
        if (removed.def().mechanic().affectsAttributes()) h.attributesDirty = true;
        flushAttributes(h);
        dropIfEmpty(h);
        return true;
    }

    /**
     * Removes {@code count} stacks of an effect (the whole effect when {@code count <= 0} or no more stacks
     * would remain). Returns false when the effect was not active.
     */
    public boolean removeStacks(LivingEntity target, String effectId, int count) {
        Holder h = holders.get(target.getUniqueId());
        ActiveEffect a = h == null ? null : h.effects.get(effectId);
        if (a == null) return false;
        if (count <= 0 || a.stacks() <= count) return remove(target, effectId);
        a.stacks(a.stacks() - count);
        if (a.def().mechanic().affectsAttributes()) {
            h.attributesDirty = true;
            flushAttributes(h);
        }
        return true;
    }

    /** Removes every effect matching {@code filter}; returns the number removed. */
    public int removeIf(LivingEntity target, Predicate<StatusEffectDef> filter) {
        Holder h = holders.get(target.getUniqueId());
        if (h == null) return 0;
        int n = 0;
        Iterator<ActiveEffect> it = h.effects.values().iterator();
        while (it.hasNext()) {
            ActiveEffect a = it.next();
            if (filter.test(a.def())) {
                it.remove();
                if (a.def().mechanic().affectsAttributes()) h.attributesDirty = true;
                n++;
            }
        }
        flushAttributes(h);
        dropIfEmpty(h);
        return n;
    }

    /** Removes harmful, cleansable effects. */
    /** Removes at most {@code max} harmful effects, the ones with the most time left first. */
    public int cleanse(LivingEntity target, int max) {
        List<ActiveEffect> bad = new java.util.ArrayList<>();
        Holder h = holders.get(target.getUniqueId());
        if (h == null) return 0;
        for (ActiveEffect e : h.effects.values()) if (e.def().harmful() && e.def().cleansable()) bad.add(e);
        bad.sort(java.util.Comparator.comparingInt(ActiveEffect::remaining).reversed());
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (ActiveEffect e : bad.subList(0, Math.min(max, bad.size()))) ids.add(e.def().id());
        return ids.isEmpty() ? 0 : removeIf(target, d -> ids.contains(d.id()));
    }

    public int cleanse(LivingEntity target) {
        return removeIf(target, d -> d.harmful() && d.cleansable());
    }

    /** Removes every effect and reverts attribute/AI changes (death, quit, unload, character switch). */
    public void clear(LivingEntity target) {
        Holder h = holders.remove(target.getUniqueId());
        if (h == null) return;
        h.effects.clear();
        h.attributesDirty = true;
        flushAttributes(h);
    }

    /** Clears by UUID when the entity object is no longer reachable. */
    public void forget(UUID uuid) {
        Holder h = holders.remove(uuid);
        if (h != null) {
            h.effects.clear();
            h.attributesDirty = true;
            flushAttributes(h);
        }
        diminishing.remove(uuid);
    }

    private void dropIfEmpty(Holder h) {
        if (h.effects.isEmpty()) holders.remove(h.entity.getUniqueId(), h);
    }

    // ------------------------------------------------------------------ queries

    public boolean has(LivingEntity e, String effectId) {
        Holder h = holders.get(e.getUniqueId());
        return h != null && h.effects.containsKey(effectId);
    }

    public int stacks(LivingEntity e, String effectId) {
        Holder h = holders.get(e.getUniqueId());
        if (h == null) return 0;
        ActiveEffect a = h.effects.get(effectId);
        if (a != null) return a.stacks();
        // stacks that turned into their full form (chill -> freeze) still count as full
        StatusEffectDef def = registry() == null ? null : registry().find(effectId).orElse(null);
        return def != null && def.convertAt() > 0 && def.convertInto() != null && h.effects.containsKey(def.convertInto())
                ? def.convertAt() : 0;
    }

    /** Active effects in application order. Empty list when none. */
    public List<EffectView> getActive(LivingEntity e) {
        Holder h = holders.get(e.getUniqueId());
        if (h == null || h.effects.isEmpty()) return List.of();
        List<EffectView> out = new ArrayList<>(h.effects.size());
        for (ActiveEffect a : h.effects.values()) {
            out.add(new EffectView(a.def(), a.stacks(), Math.max(0, a.remaining()), a.duration(), a.potency()));
        }
        return out;
    }

    private boolean hasMechanic(UUID uuid, StatusMechanic m) {
        Holder h = holders.get(uuid);
        if (h == null) return false;
        for (ActiveEffect a : h.effects.values()) if (a.def().mechanic() == m) return true;
        return false;
    }

    private double sum(UUID uuid, StatusMechanic m) {
        Holder h = holders.get(uuid);
        if (h == null) return 0;
        double s = 0;
        for (ActiveEffect a : h.effects.values()) if (a.def().mechanic() == m) s += a.strength();
        return s;
    }

    public boolean isControlled(LivingEntity e) {
        Holder h = holders.get(e.getUniqueId());
        if (h == null) return false;
        for (ActiveEffect a : h.effects.values()) if (a.def().control()) return true;
        return false;
    }

    /** True while rooted (bind): no walking, jumping or self-propelled movement; attacking and casting still allowed. */
    public boolean isRooted(LivingEntity e) {
        return hasMechanic(e.getUniqueId(), StatusMechanic.ROOT);
    }

    /** False while stunned or frozen: no attacks, no movement. */
    public boolean canAct(LivingEntity e) {
        return !isControlled(e);
    }

    /** False while stunned, frozen or silenced. Skill modules must check this before casting. */
    public boolean canCast(LivingEntity e) {
        return !isControlled(e) && !hasMechanic(e.getUniqueId(), StatusMechanic.SILENCE);
    }

    /** Attacker-side multiplier: (1 + empower) × (1 − weaken), at least 0.1. */
    public double dealtMultiplier(LivingEntity e) {
        if (e == null) return 1;
        UUID u = e.getUniqueId();
        if (!holders.containsKey(u)) return 1;
        return Math.max(0.1, (1 + sum(u, StatusMechanic.EMPOWER)) * (1 - Math.min(0.9, sum(u, StatusMechanic.WEAKEN))));
    }

    /** Defender-side multiplier from shock: 1 + shock. */
    public double takenMultiplier(LivingEntity e) {
        UUID u = e.getUniqueId();
        if (!holders.containsKey(u)) return 1;
        return 1 + sum(u, StatusMechanic.SHOCK);
    }

    /** Armor/resistance multiplier from fortify: 1 + fortify. */
    public double defenseMultiplier(LivingEntity e) {
        UUID u = e.getUniqueId();
        if (!holders.containsKey(u)) return 1;
        return 1 + sum(u, StatusMechanic.FORTIFY);
    }

    /** Consumes shields; returns the damage left after absorption. */
    public double absorb(LivingEntity e, double amount) {
        Holder h = holders.get(e.getUniqueId());
        if (h == null || amount <= 0) return amount;
        double left = amount;
        Iterator<ActiveEffect> it = h.effects.values().iterator();
        while (it.hasNext() && left > 0) {
            ActiveEffect a = it.next();
            if (a.def().mechanic() != StatusMechanic.SHIELD) continue;
            double take = Math.min(a.potency(), left);
            a.potency(a.potency() - take);
            left -= take;
            if (take > 0 && a.source() != null && a.source().isPlayer()) {
                gg.resona.combat.event.RpgSupportEvent.fire(gg.resona.combat.event.RpgSupportEvent.Kind.SHIELD,
                        a.source().uuid(), e.getUniqueId(), take, a.def().id());
            }
            if (a.potency() <= 0) it.remove();
        }
        dropIfEmpty(h);
        return left;
    }

    /** Localized description with {@code <value>}, {@code <stacks>}, {@code <max>}, {@code <seconds>} filled in. */
    public Component describe(EffectView v) {
        StatusEffectDef d = v.def();
        String value = switch (d.mechanic()) {
            case SHIELD -> Formats.integer(v.potency());
            case STUN, FREEZE, SILENCE, ROOT -> "";
            default -> Formats.percent(d.magnitude() * v.stacks());
        };
        return Messages.get(d.descKey(), Text.ph("value", value), Text.ph("stacks", v.stacks()),
                Text.ph("max", d.maxStacks()), Text.ph("seconds", Formats.decimal(v.remainingTicks() / 20.0)));
    }

    // ------------------------------------------------------------------ ticking

    /** Advances every affected entity by one tick. */
    public void tick() {
        now++;
        if (holders.isEmpty()) {
            if (now % 200 == 0) sweepDiminishing();
            return;
        }
        Holder[] batch = holders.values().toArray(new Holder[0]);
        for (Holder h : batch) {
            if (holders.get(h.entity.getUniqueId()) != h) continue;
            if (!h.entity.isValid() || h.entity.isDead()) {
                // Players become invalid while dead; the death handler clears them explicitly.
                clear(h.entity);
                continue;
            }
            tickHolder(h);
        }
        if (now % 200 == 0) sweepDiminishing();
    }

    private void tickHolder(Holder h) {
        ActiveEffect[] list = h.effects.values().toArray(new ActiveEffect[0]);
        for (ActiveEffect a : list) {
            if (h.effects.get(a.def().id()) != a) continue;
            boolean pulse = a.tick();
            if (pulse) pulse(h, a);
            if (holders.get(h.entity.getUniqueId()) != h) return; // died / cleared by a pulse
            if (a.expired() && h.effects.get(a.def().id()) == a) {
                h.effects.remove(a.def().id());
                if (a.def().mechanic().affectsAttributes()) h.attributesDirty = true;
            }
        }
        flushAttributes(h);
        dropIfEmpty(h);
    }

    /**
     * A coil of dust wound twice round the ankles, turning a little each pulse so it reads as a cord being
     * drawn tight. It sits at the feet, so unlike the head mark the holder sees it too when looking down.
     */
    private static void coil(LivingEntity e, StatusEffectDef d) {
        Location base = e.getLocation();
        double r = Math.max(0.45, e.getWidth() * 0.75);
        double phase = (System.currentTimeMillis() % 2000L) / 2000.0 * Math.PI * 2;
        Particle.DustOptions dust = new Particle.DustOptions(d.ringColor(), 0.9f);
        int points = 16;
        for (int i = 0; i < points; i++) {
            double t = i / (double) points;
            double ang = phase + t * Math.PI * 4; // two turns
            Location l = base.clone().add(Math.cos(ang) * r, 0.08 + t * 0.4, Math.sin(ang) * r);
            Particle.DUST.builder().location(l).count(1).data(dust).receivers(PARTICLE_RANGE, true).spawn();
        }
    }

    private void pulse(Holder h, ActiveEffect a) {
        StatusEffectDef d = a.def();
        LivingEntity e = h.entity;
        double seconds = d.tickInterval() / 20.0;
        if (d.particle() != null) {
            Location l = e.getLocation().add(0, d.control() ? e.getHeight() + 0.3 : e.getHeight() * 0.5, 0);
            ParticleBuilder pb = d.particle().builder().location(l).count(d.control() ? 3 : 4)
                    .offset(0.25, d.control() ? 0.05 : 0.3, 0.25).speed(0.01).receivers(PARTICLE_RANGE, true);
            if (e instanceof Player self) {
                // In first person the particles would sit right in front of the camera; the HUD shows the effect instead.
                List<Player> receivers = pb.receivers();
                if (receivers != null && receivers.contains(self)) {
                    List<Player> others = new ArrayList<>(receivers);
                    others.remove(self);
                    pb.receivers(others);
                }
            }
            pb.spawn();
        }
        if (d.ringColor() != null) coil(e, d);
        switch (d.mechanic()) {
            case BURN -> dot(e, a, seconds);
            case BLEED -> {
                Location l = e.getLocation();
                double dx = l.getX() - h.lastX, dy = l.getY() - h.lastY, dz = l.getZ() - h.lastZ;
                boolean moved = !h.hasLast || dx * dx + dy * dy + dz * dz > 0.01;
                h.lastX = l.getX();
                h.lastY = l.getY();
                h.lastZ = l.getZ();
                h.hasLast = true;
                if (moved) dot(e, a, seconds);
            }
            case REGEN -> {
                Combatant target = host.resolve(e);
                if (target == null) return;
                double perSecond = a.potency() > 0 ? a.potency() : d.magnitude() * target.maxHealth();
                host.heal(a.source(), target, perSecond * seconds * a.stacks());
            }
            default -> {
            }
        }
    }

    private void dot(LivingEntity e, ActiveEffect a, double seconds) {
        Combatant target = host.resolve(e);
        if (target == null || target.health() <= 0) return;
        StatusEffectDef d = a.def();
        DamageRequest.Builder b = DamageRequest.builder(a.source(), target).type(DamageType.DOT).element(d.element())
                .canCrit(false).noLifeSteal(true).noThorns(true).skill(a.skill());
        if (a.potency() > 0) {
            b.flat(a.potency() * seconds).coefficient(a.stacks());
        } else if (a.source() != null) {
            b.coefficient(d.magnitude() * seconds * a.stacks());
        } else {
            // Sourceless (admin/environment) DoT: as strong as one applied by a same-level normal mob.
            double weapon = Balance.mobDamage(target.level(), Balance.MobRank.NORMAL, 1);
            b.flat(weapon * d.magnitude() * seconds).coefficient(a.stacks());
        }
        host.deal(b.build());
    }

    private void sweepDiminishing() {
        diminishing.values().removeIf(d -> d.expired(now));
    }

    // ------------------------------------------------------------------ attributes / AI

    private void flushAttributes(Holder h) {
        if (!h.attributesDirty) return;
        h.attributesDirty = false;
        LivingEntity e = h.entity;
        boolean controlled = false, rooted = false;
        double slow = 0, haste = 0;
        for (ActiveEffect a : h.effects.values()) {
            switch (a.def().mechanic()) {
                case STUN, FREEZE -> controlled = true;
                case ROOT -> rooted = true;
                case CHILL -> slow += a.strength();
                case HASTE -> haste += a.strength();
                default -> {
                }
            }
        }
        boolean immobile = controlled || rooted;
        double move = immobile ? -1 : Math.clamp(haste - Math.min(0.9, slow), -0.9, 1.0);
        setModifier(e, Attribute.MOVEMENT_SPEED, MOVE_KEY, move);
        setModifier(e, Attribute.JUMP_STRENGTH, JUMP_KEY, immobile ? -1 : 0);
        if (e instanceof Player) setModifier(e, Attribute.ATTACK_SPEED, ATTACK_KEY, Math.min(1.0, haste));
        if (e instanceof Mob mob) {
            if (controlled && !h.madeUnaware) {
                h.prevAware = mob.isAware();
                h.madeUnaware = true;
                mob.setAware(false);
                if (h.prevAware) mob.getPersistentDataContainer().set(UNAWARE_MARK, PersistentDataType.BYTE, (byte) 1);
            } else if (!controlled && h.madeUnaware) {
                h.madeUnaware = false;
                if (h.prevAware) {
                    mob.setAware(true);
                    mob.getPersistentDataContainer().remove(UNAWARE_MARK);
                }
            }
        }
    }

    private static void setModifier(LivingEntity e, Attribute attr, NamespacedKey key, double value) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier current = inst.getModifier(key);
        if (current != null && Math.abs(current.getAmount() - value) < 1e-9) return;
        if (current != null) inst.removeModifier(key);
        if (value != 0) {
            inst.addTransientModifier(new AttributeModifier(key, value, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        }
    }

    /** Undoes a stun left behind by a crash or chunk unload (called for loaded entities). */
    public static void repairLoaded(LivingEntity e) {
        if (e instanceof Mob mob && mob.getPersistentDataContainer().has(UNAWARE_MARK)) {
            mob.getPersistentDataContainer().remove(UNAWARE_MARK);
            mob.setAware(true);
        }
        for (Attribute a : new Attribute[]{Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH, Attribute.ATTACK_SPEED}) {
            AttributeInstance inst = e.getAttribute(a);
            if (inst == null) continue;
            inst.removeModifier(MOVE_KEY);
            inst.removeModifier(JUMP_KEY);
            inst.removeModifier(ATTACK_KEY);
        }
    }

    // ------------------------------------------------------------------ persistence

    /** Effects marked {@code persist} on the entity, for saving on logout/character switch. */
    public List<Persisted> exportPersistent(LivingEntity e) {
        Holder h = holders.get(e.getUniqueId());
        if (h == null) return List.of();
        List<Persisted> out = new ArrayList<>();
        for (ActiveEffect a : h.effects.values()) {
            if (a.def().persist() && a.remaining() > 0) out.add(new Persisted(a.def().id(), a.remaining(), a.stacks()));
        }
        return out;
    }

    /** Re-applies saved effects without a source (no PvP or DR checks apply to restored state). */
    public void restore(LivingEntity e, List<Persisted> saved) {
        if (saved == null || saved.isEmpty() || registry == null) return;
        Holder h = null;
        for (Persisted p : saved) {
            StatusEffectDef def = registry.find(p.id()).orElse(null);
            if (def == null || !def.persist() || p.remainingTicks() <= 0) continue;
            if (h == null) h = holders.computeIfAbsent(e.getUniqueId(), k -> new Holder(e));
            h.effects.put(def.id(), new ActiveEffect(def, Math.min(p.remainingTicks(), def.maxDurationTicks()), p.stacks(), 0, null, null));
            if (def.mechanic().affectsAttributes()) h.attributesDirty = true;
        }
        if (h != null) flushAttributes(h);
    }

    /** Drops every holder (plugin disable), reverting attribute and AI changes. */
    public void shutdown() {
        for (Holder h : new ArrayList<>(holders.values())) {
            h.effects.clear();
            h.attributesDirty = true;
            if (h.entity.isValid()) flushAttributes(h);
        }
        holders.clear();
        diminishing.clear();
    }

    public int trackedEntities() {
        return holders.size();
    }
}
