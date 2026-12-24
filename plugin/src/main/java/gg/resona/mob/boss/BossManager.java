package gg.resona.mob.boss;

import gg.resona.combat.status.EffectView;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.mob.ability.Telegraphs;
import gg.resona.mob.hook.BossBarHook;
import gg.resona.mob.logic.WorldBossMath;
import gg.resona.mob.model.BossPhase;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobEngine;
import gg.resona.mob.runtime.MobRuntime;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Boss behaviour: health phases, hard enrage timer, arena occupancy and reset, world boss participant scaling and
 * lifetime, and the boss bar feed. Bars update every 4 ticks when their state changed; the rest runs once a second.
 */
public final class BossManager {

    private static final NamespacedKey PHASE_SPEED = Keys.of("mob_phase_speed");

    private final MobEngine engine;
    private final MobRuntime rt;
    private final Set<ActiveMob> bosses = new LinkedHashSet<>();
    private final BossBarHook fallback;

    public BossManager(MobEngine engine) {
        this.engine = engine;
        this.rt = engine.rt;
        this.fallback = new AdventureBossBarHook(rt);
    }

    private BossBarHook bars() {
        BossBarHook h = rt.bossBars();
        return h != null ? h : fallback;
    }

    public void init(ActiveMob m, long now) {
        BossState b = new BossState(m.def.boss(), m.rank == gg.resona.core.balance.Balance.MobRank.WORLD_BOSS);
        b.lastOccupiedTick = now;
        if (b.worldBoss) b.expiresAtMillis = System.currentTimeMillis() + rt.config.worldBoss().lifetimeMinutes() * 60_000L;
        m.boss = b;
        b.rule = gg.resona.mob.rule.RuleBook.of(engine, m);
        bosses.add(m);
        if (!b.spec.intro().isEmpty()) {
            for (Player p : viewers(m)) say(p, m, b.spec.intro());
        }
    }

    public Set<ActiveMob> all() {
        return bosses;
    }

    // ------------------------------------------------------------------ events

    public void onEngage(ActiveMob m, long now) {
        if (m.boss == null) return;
        if (m.boss.fightStart < 0) {
            m.boss.fightStart = now;
            if (m.boss.rule != null) m.boss.rule.start(now);
        }
        m.boss.lastOccupiedTick = now;
    }

    /** Health changed by damage: phase transitions. */
    public void onDamaged(ActiveMob m, long now) {
        BossState b = m.boss;
        if (b == null || !m.isAlive()) return;
        int idx = b.phases.update(m.hpFraction());
        if (idx < 0) return;
        enterPhase(m, idx, now);
    }

    private void enterPhase(ActiveMob m, int idx, long now) {
        BossState b = m.boss;
        BossPhase phase = b.spec.phases().get(idx);
        engine.abilities.cancel(m, false);
        engine.abilities.rebuild(m, now, true);
        engine.blows.clear(m.uuid);
        if (b.rule != null) b.rule.phase(idx);
        m.invulnerableUntil = Math.max(m.invulnerableUntil, now + phase.transition());
        if (phase.damageBonus() != 0) m.dealtBonus.put("phase", phase.damageBonus());
        else m.dealtBonus.remove("phase");
        AttributeInstance speed = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(PHASE_SPEED);
            if (phase.speedBonus() != 0) {
                speed.addTransientModifier(new AttributeModifier(PHASE_SPEED, phase.speedBonus(), AttributeModifier.Operation.ADD_SCALAR));
            }
        }
        m.plateDirty = true;
        Location at = m.entity.getLocation();
        Telegraphs.impact(at, 0, 4, m.def.attackElement());
        Telegraphs.puff(Particle.SONIC_BOOM, at.clone().add(0, m.entity.getHeight() / 2, 0), 1, 0, 0);
        for (Player p : viewers(m)) {
            p.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 1.2f);
            if (!phase.say().isEmpty()) say(p, m, phase.say());
        }
    }

    /** Whether the boss's rule moves it right now ({@link gg.resona.mob.rule.Rule#drives}). */
    public static boolean driven(ActiveMob m) {
        return m.boss != null && m.boss.rule != null && m.boss.rule.drives();
    }

    /** Every tick: the rules of the bosses that are fighting. */
    public void rules(long now) {
        for (ActiveMob m : bosses.toArray(new ActiveMob[0])) {
            BossState b = m.boss;
            if (b != null && b.rule != null && b.fightStart >= 0 && m.isAlive() && !m.evading) b.rule.run(now);
        }
    }

    /** Runs a signature attack; returns the ticks the boss stands still. */
    public int signature(ActiveMob m, gg.resona.mob.model.AbilityDef a, Player target, long now) {
        return m.boss == null || m.boss.rule == null ? 0 : m.boss.rule.cast(a.script(), a, target);
    }

    /** A player hurt a body that a boss sent out. */
    public void onLimb(ActiveMob limb, Player by, double amount) {
        if (!(amount > 0)) return;
        for (ActiveMob m : bosses) {
            if (m.uuid.equals(limb.options.summoner()) && m.boss != null && m.boss.rule != null && m.isAlive()) {
                m.boss.rule.hurt(limb, by.getUniqueId(), amount);
                return;
            }
        }
    }

    /** The rule's say in a blow to its boss. */
    public double taken(ActiveMob m, Player by) {
        return m.boss == null || m.boss.rule == null ? 1 : Math.max(0.1, m.boss.rule.taken(by));
    }

    public void onStruck(ActiveMob m, Player by, double amount) {
        if (m.boss != null && m.boss.rule != null && m.isAlive()) m.boss.rule.struck(by, amount);
    }

    /** A player used a skill: the rules of the fights around them hear of it. */
    public void onSkill(Player p) {
        for (ActiveMob m : bosses) {
            BossState b = m.boss;
            if (b != null && b.rule != null && b.fightStart >= 0 && m.isAlive() && m.home.getWorld() == p.getWorld()) b.rule.skill(p);
        }
    }

    private void endRule(ActiveMob m) {
        engine.blows.clear(m.uuid);
        engine.props.clear(m.uuid);
        if (m.boss != null && m.boss.rule != null) m.boss.rule.end();
    }

    /** A boss line: speech by default, narration (no speaker) when the content line starts with {@code *}. */
    private static void say(Player p, ActiveMob m, String line) {
        if (line.startsWith("*")) {
            Messages.send(p, "mob.boss.narrate", Text.ph("name", m.displayName()), Text.ph("line", line.substring(1).strip()));
            return;
        }
        Messages.send(p, "mob.boss.say", Text.ph("name", m.displayName()), Text.ph("line", line));
    }

    /** Leash/arena reset: phases, enrage and the fight timer start over. */
    public void reset(ActiveMob m) {
        BossState b = m.boss;
        if (b == null) return;
        boolean wasFighting = b.fightStart >= 0;
        endRule(m);
        b.fightStart = -1;
        b.hardEnraged = false;
        b.phases.reset();
        m.dealtBonus.remove("phase");
        m.dealtBonus.remove("hard_enrage");
        AttributeInstance speed = m.entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(PHASE_SPEED);
        engine.abilities.rebuild(m, MobRuntime.now());
        m.plateDirty = true;
        if (wasFighting) {
            for (Player p : viewers(m)) Messages.send(p, "mob.boss.reset", Text.ph("name", m.displayName()));
        }
    }

    public void shieldChanged(ActiveMob m) {
        if (m.boss != null) m.boss.lastBarSig = "";
    }

    public void shieldBroken(ActiveMob m) {
        m.plateDirty = true;
        if (m.boss == null) return;
        m.boss.lastBarSig = "";
        Location at = m.entity.getLocation().add(0, m.entity.getHeight() / 2, 0);
        at.getWorld().playSound(at, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        Telegraphs.puff(Particle.END_ROD, at, 30, 0.6, 0.15);
        for (Player p : viewers(m)) Messages.send(p, "mob.boss.shield_broken", Text.ph("name", m.displayName()));
    }

    public void onDeath(ActiveMob m) {
        remove(m);
    }

    public void remove(ActiveMob m) {
        if (!bosses.remove(m)) return;
        endRule(m);
        try {
            bars().remove(m.uuid);
        } catch (Exception ex) {
            rt.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Boss bar hook failed", ex);
        }
    }

    public void clear() {
        bosses.clear();
        fallback.clear();
        BossBarHook h = rt.bossBars();
        if (h != null) {
            try {
                h.clear();
            } catch (Exception ex) {
                rt.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Boss bar hook failed", ex);
            }
        }
    }

    /** The bar hook changed: hide everything the old one showed. */
    public void hookChanged(BossBarHook old) {
        (old != null ? old : fallback).clear();
        for (ActiveMob m : bosses) if (m.boss != null) m.boss.lastBarSig = "";
    }

    // ------------------------------------------------------------------ tick

    public void tick(long now) {
        if (bosses.isEmpty()) return;
        boolean second = now % 20 == 0;
        for (ActiveMob m : bosses.toArray(new ActiveMob[0])) {
            if (m.removed || !m.entity.isValid()) {
                remove(m);
                continue;
            }
            BossState b = m.boss;
            List<Player> viewers = viewers(m);
            if (second) second(m, b, viewers, now);
            if (m.removed) continue;
            updateBar(m, b, viewers);
        }
    }

    private void second(ActiveMob m, BossState b, List<Player> viewers, long now) {
        Location home = m.home;
        double arena = b.spec.arenaRadius();
        for (Player p : viewers) {
            // Horizontal distance, matching the brain's arena leash: fighting on a ledge above or below the
            // anchor still counts as occupying the arena.
            Location pl = p.getLocation();
            double dx = pl.getX() - home.getX(), dz = pl.getZ() - home.getZ();
            if (engine.validTarget(p) && pl.getWorld() == home.getWorld() && dx * dx + dz * dz <= arena * arena) {
                b.lastOccupiedTick = now;
                break;
            }
        }
        if (b.fightStart >= 0) {
            if (now - b.lastOccupiedTick > b.spec.resetSeconds() * 20L && !m.evading) {
                engine.brain.startEvade(m, now);
                return;
            }
            if (b.spec.enrageSeconds() > 0 && !b.hardEnraged && now - b.fightStart >= b.spec.enrageSeconds() * 20L) {
                b.hardEnraged = true;
                m.dealtBonus.put("hard_enrage", b.spec.enrageDamage());
                m.plateDirty = true;
                Location at = m.entity.getLocation();
                Telegraphs.puff(Particle.ANGRY_VILLAGER, at.clone().add(0, m.entity.getHeight(), 0), 12, 0.6, 0);
                for (Player p : viewers) {
                    p.playSound(at, Sound.ENTITY_WITHER_AMBIENT, 0.8f, 0.7f);
                    Messages.send(p, "mob.boss.enraged", Text.ph("name", m.displayName()));
                }
            }
        }
        if (b.worldBoss) {
            var wb = rt.config.worldBoss();
            Set<UUID> participants = new HashSet<>(rt.combat.contributions(m.entity).damage().keySet());
            double r2 = wb.participationRadius() * wb.participationRadius();
            for (Player p : m.entity.getWorld().getNearbyPlayers(m.entity.getLocation(), wb.participationRadius())) {
                if (engine.validTarget(p) && p.getLocation().distanceSquared(m.entity.getLocation()) <= r2) participants.add(p.getUniqueId());
            }
            double scale = WorldBossMath.healthScale(participants.size(), wb.healthPerPlayer(), wb.maxHealthScale());
            if (scale > m.healthScale() + 1e-6) m.healthScale(scale);
            if (System.currentTimeMillis() >= b.expiresAtMillis) {
                Component name = m.displayName();
                engine.despawn(m);
                for (Player p : rt.plugin.getServer().getOnlinePlayers()) Messages.send(p, "mob.worldboss.expired", Text.ph("name", name));
            }
        }
    }

    private void updateBar(ActiveMob m, BossState b, List<Player> viewers) {
        double shield = 0;
        for (EffectView v : rt.combat.getActive(m.entity)) {
            if (v.def().mechanic() == StatusMechanic.SHIELD) shield += v.potency();
        }
        boolean invuln = m.isInvulnerable(MobRuntime.now());
        boolean enraged = b.hardEnraged || m.enraged;
        StringBuilder sig = new StringBuilder();
        sig.append(Math.round(m.hpFraction() * 1000)).append('/').append(Math.round(shield)).append('/')
                .append(b.phase()).append('/').append(enraged).append('/').append(invuln).append('/')
                .append(Math.round(m.maxHealth()));
        for (Player p : viewers) sig.append(',').append(p.getUniqueId().getLeastSignificantBits());
        String s = sig.toString();
        if (s.equals(b.lastBarSig)) return;
        b.lastBarSig = s;
        double[] marks = new double[Math.max(0, b.spec.phases().size() - 1)];
        for (int i = 1; i < b.spec.phases().size(); i++) marks[i - 1] = b.spec.phases().get(i).at();
        long enrageAt = b.fightStart >= 0 && b.spec.enrageSeconds() > 0 && !b.hardEnraged
                ? System.currentTimeMillis() + (b.spec.enrageSeconds() * 20L - (MobRuntime.now() - b.fightStart)) * 50L : 0;
        var state = new BossBarHook.BossState(m.uuid, m.def.id(), m.displayName(), m.level, m.health(), m.maxHealth(),
                shield, b.phase(), Math.max(1, b.spec.phases().size()), marks, enraged, invuln, enrageAt);
        try {
            bars().update(state, viewers);
        } catch (Exception ex) {
            rt.plugin.getLogger().log(java.util.logging.Level.SEVERE, "Boss bar hook failed", ex);
        }
    }

    /** Players who see the bar: in the same world within the arena (world bosses: participation radius). */
    public List<Player> viewers(ActiveMob m) {
        BossState b = m.boss;
        double r = b == null ? 32 : b.worldBoss ? Math.max(b.spec.arenaRadius() + 16, rt.config.worldBoss().participationRadius())
                : b.spec.arenaRadius() + 16;
        Location at = m.entity.getLocation();
        List<Player> out = new ArrayList<>();
        for (Player p : at.getWorld().getNearbyPlayers(at, r)) {
            if (p.getGameMode() != org.bukkit.GameMode.SPECTATOR) out.add(p);
        }
        return out;
    }
}
