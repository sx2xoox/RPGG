package gg.resona.mob.affix;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.core.util.Keys;
import gg.resona.mob.ability.Hazards;
import gg.resona.mob.ability.Strike;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.model.AffixMechanic;
import gg.resona.mob.model.EffectSpec;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobFactory;
import gg.resona.mob.runtime.MobRuntime;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Elite/champion affix behaviours. Passive ones (berserk, iron skin) are applied at spawn; periodic ones run from
 * the brain while the mob is fighting; reactive ones hook the damage events; splitting acts on death.
 */
public final class AffixEngine {

    private static final NamespacedKey BERSERK_SPEED = Keys.of("mob_affix_berserk");
    private static final String SUMMON_KEY = "affix_summoner";

    private final MobEngine engine;
    private final MobRuntime rt;

    public AffixEngine(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
    }

    public void init(ActiveMob m, long now) {
        for (int i = 0; i < m.affixes.size(); i++) {
            MobAffixDef a = m.affixes.get(i);
            switch (a.mechanic()) {
                case BERSERK -> {
                    m.dealtBonus.put("affix_berserk", a.param("damage"));
                    AttributeInstance speed = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
                    if (speed != null && a.param("speed") > 0) {
                        speed.addTransientModifier(new AttributeModifier(BERSERK_SPEED, a.param("speed"),
                                AttributeModifier.Operation.ADD_SCALAR));
                    }
                }
                case IRON_SKIN -> m.takenMult *= 1 - Math.clamp(a.param("reduction"), 0, 0.9);
                case SUMMONER, TELEPORTING, SHIELDING -> m.affixTimers[i] = now + 60;
                default -> {
                }
            }
        }
    }

    /** Periodic mechanics; called by the brain every think while the mob has a target. */
    public void tick(ActiveMob m, Player target, long now) {
        if (m.affixes.isEmpty()) return;
        for (int i = 0; i < m.affixes.size(); i++) {
            MobAffixDef a = m.affixes.get(i);
            switch (a.mechanic()) {
                case FROST_AURA -> {
                    if (now < m.affixTimers[i]) break;
                    m.affixTimers[i] = now + Math.max(5, Math.round(a.param("interval") * 20));
                    frostAura(m, a);
                }
                case SUMMONER -> {
                    if (now < m.affixTimers[i]) break;
                    m.affixTimers[i] = now + Math.max(20, Math.round(a.param("cooldown") * 20));
                    summon(m, a, target);
                }
                case TELEPORTING -> {
                    if (now < m.affixTimers[i] || target == null) break;
                    double d2 = target.getLocation().distanceSquared(m.entity.getLocation());
                    double range = a.param("range");
                    if (d2 < 16 || d2 > range * range) break;
                    if (blink(m, target)) m.affixTimers[i] = now + Math.max(20, Math.round(a.param("cooldown") * 20));
                }
                case FIRE_TRAIL -> trail(m, a, now);
                case SHIELDING -> {
                    if (now < m.affixTimers[i]) break;
                    if (rt.combat.hasEffect(m.entity, "shield")) break;
                    m.affixTimers[i] = now + Math.max(20, Math.round(a.param("cooldown") * 20));
                    if (rt.combat.effects().registry() != null && rt.combat.effects().registry().contains("shield")) {
                        rt.combat.applyEffect(m.entity, "shield", m, 160, 1, m.maxHealth() * a.param("percent"), null);
                        m.plateDirty = true;
                        Location at = m.entity.getLocation().add(0, m.entity.getHeight() / 2, 0);
                        at.getWorld().playSound(at, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1f, 1.2f);
                        Telegraphs.puff(Particle.ENCHANTED_HIT, at, 16, 0.5, 0.1);
                    }
                }
                default -> {
                }
            }
        }
    }

    /** Ambient affix particles (any awake mob). */
    public void aura(ActiveMob m, long now) {
        if (m.affixes.isEmpty() || (now / 5) % 2 != 0) return;
        Location at = null;
        for (MobAffixDef a : m.affixes) {
            if (a.aura() == null) continue;
            if (at == null) at = m.entity.getLocation().add(0, m.entity.getHeight() / 2, 0);
            MobFactory.spawnFx(a.aura(), at);
        }
    }

    private void frostAura(ActiveMob m, MobAffixDef a) {
        double r = a.param("radius");
        Location at = m.entity.getLocation();
        EffectSpec chill = effect("chill", 60);
        Strike s = new Strike(m, DamageType.SKILL, Element.FROST, a.param("coefficient"), "mob:affix." + a.id(),
                chill, 0, true);
        for (Player p : at.getWorld().getNearbyPlayers(at, r)) {
            if (engine.validTarget(p)) s.apply(rt, p, null);
        }
        if (!gg.resona.mob.ability.Omens.pulse(at, r, Element.FROST)) Telegraphs.circle(at, r, 0, Element.FROST);
        Telegraphs.puff(Particle.SNOWFLAKE, at.clone().add(0, 0.5, 0), (int) (r * 3), r * 0.5, 0.01);
    }

    private void summon(ActiveMob m, MobAffixDef a, Player target) {
        int max = (int) a.param("max");
        int room = max - m.summonCount(SUMMON_KEY);
        int n = Math.min((int) a.param("count"), room);
        if (n <= 0) return;
        Location at = m.entity.getLocation();
        var rng = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) {
            double ang = rng.nextDouble() * Math.PI * 2;
            Location spot = engine.safeSpot(at, at.getX() + Math.cos(ang) * 2.5, at.getZ() + Math.sin(ang) * 2.5);
            ActiveMob s = engine.spawnMinion(m, null, spot != null ? spot : at, SUMMON_KEY);
            if (s == null) continue;
            Telegraphs.puff(Particle.PORTAL, s.entity.getLocation().add(0, 1, 0), 20, 0.3, 0.4);
            if (target != null) engine.brain.engage(s, target);
        }
        at.getWorld().playSound(at, Sound.ENTITY_EVOKER_PREPARE_SUMMON, 0.8f, 1.2f);
    }

    private boolean blink(ActiveMob m, Player t) {
        Location tl = t.getLocation();
        var rng = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 4; attempt++) {
            double ang = rng.nextDouble() * Math.PI * 2;
            Location spot = engine.safeSpot(tl, tl.getX() + Math.cos(ang) * 2.5, tl.getZ() + Math.sin(ang) * 2.5);
            if (spot == null || Math.abs(spot.getY() - tl.getY()) > 2.5) continue;
            Location from = m.entity.getLocation();
            spot.setDirection(tl.toVector().subtract(spot.toVector()));
            Telegraphs.puff(Particle.PORTAL, from.clone().add(0, 1, 0), 24, 0.4, 0.5);
            engine.teleport(m, spot);
            Telegraphs.puff(Particle.REVERSE_PORTAL, spot.clone().add(0, 1, 0), 24, 0.4, 0.1);
            spot.getWorld().playSound(spot, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.3f);
            return true;
        }
        return false;
    }

    private void trail(ActiveMob m, MobAffixDef a, long now) {
        Location at = m.entity.getLocation();
        if (!m.entity.isOnGround()) return;
        if (!Double.isNaN(m.lastTrailX)) {
            double dx = at.getX() - m.lastTrailX, dz = at.getZ() - m.lastTrailZ;
            if (dx * dx + dz * dz < 1.6 * 1.6) return;
        }
        m.lastTrailX = at.getX();
        m.lastTrailZ = at.getZ();
        Strike s = new Strike(m, DamageType.SKILL, Element.FIRE, a.param("coefficient"), "mob:affix." + a.id(),
                effect("burn", 0), 0, true);
        engine.hazards.place(s, at, new Hazards.Spec(a.param("radius"), 1.5, (int) Math.round(a.param("duration") * 20),
                10, Particle.FLAME), now);
    }

    /** Effect spec when the effect exists in the combat registry, else null. */
    private EffectSpec effect(String id, int ticks) {
        var reg = rt.combat.effects().registry();
        return reg != null && reg.contains(id) ? new EffectSpec(id, ticks, 1, 1.0) : null;
    }

    // ------------------------------------------------------------------ reactive

    /** The mob took damage from a player. */
    public void onDamaged(ActiveMob m, Player attacker, DamageResult r, long now) {
        if (m.affixes.isEmpty() || attacker == null) return;
        DamageType type = r.request().type();
        if (type != DamageType.MELEE && type != DamageType.PROJECTILE && type != DamageType.SKILL) return;
        double dealt = r.amount() + r.absorbed();
        if (dealt <= 0) return;
        for (MobAffixDef a : m.affixes) {
            if (a.mechanic() != AffixMechanic.REFLECT) continue;
            if (now - m.lastReflectTick < 4) return;
            m.lastReflectTick = now;
            Combatant pc = rt.combat.resolve(attacker);
            if (pc == null) return;
            rt.combat.deal(DamageRequest.builder(m, pc).type(DamageType.THORNS).flat(dealt * a.param("percent"))
                    .noThorns(true).noLifeSteal(true).skill("mob:affix." + a.id()).build());
            Telegraphs.puff(Particle.ENCHANTED_HIT, attacker.getLocation().add(0, 1, 0), 6, 0.3, 0.1);
            return;
        }
    }

    /** The mob damaged a player. */
    public void onDealt(ActiveMob m, DamageResult r) {
        if (m.affixes.isEmpty() || !m.isAlive()) return;
        double dealt = r.amount() + r.absorbed();
        if (dealt <= 0) return;
        for (MobAffixDef a : m.affixes) {
            if (a.mechanic() != AffixMechanic.VAMPIRIC) continue;
            m.setHealth(m.health() + dealt * a.param("leech"));
            Telegraphs.puff(Particle.DAMAGE_INDICATOR, m.entity.getLocation().add(0, m.entity.getHeight(), 0), 3, 0.2, 0);
        }
    }

    /** Splitting: lesser copies appear a tick after death and go for the killer. */
    public void onDeath(ActiveMob m, Player killer, Location at) {
        for (MobAffixDef a : m.affixes) {
            if (a.mechanic() != AffixMechanic.SPLITTING) continue;
            int count = (int) Math.round(a.param("count"));
            double hp = a.param("hp"), scale = a.param("scale");
            Location where = at.clone();
            Bukkit.getScheduler().runTask(rt.plugin, () -> {
                var rng = ThreadLocalRandom.current();
                for (int i = 0; i < count; i++) {
                    double ang = Math.PI * 2 * i / Math.max(1, count) + rng.nextDouble() * 0.6;
                    Location spot = engine.safeSpot(where, where.getX() + Math.cos(ang) * 1.2, where.getZ() + Math.sin(ang) * 1.2);
                    ActiveMob s = engine.spawnMinion(m, null, spot != null ? spot : where, null, hp, scale);
                    if (s == null) continue;
                    s.entity.setVelocity(new Vector(Math.cos(ang) * 0.3, 0.35, Math.sin(ang) * 0.3));
                    if (killer != null && engine.validTarget(killer)) engine.brain.engage(s, killer);
                }
                where.getWorld().playSound(where, Sound.ENTITY_SLIME_SQUISH, 1f, 0.6f);
            });
            return;
        }
    }
}
