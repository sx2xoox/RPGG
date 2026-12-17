package gg.resona.combat.engine;

import gg.resona.combat.Combatant;
import gg.resona.combat.CombatStats;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;

import java.util.Locale;
import java.util.UUID;

/**
 * Default combatant for vanilla mobs no module claims. Stats come from the BALANCE mob formulas at
 * the zone level (or 1). The vanilla health bar mirrors the RPG pool fraction, which also lets the
 * pool be reconstructed after a chunk reload.
 */
public final class VanillaCombatant implements Combatant {

    private final LivingEntity entity;
    private final int level;
    private final StatSheet stats;
    private final String typeId;
    private double health;

    public VanillaCombatant(LivingEntity entity, int level) {
        this.entity = entity;
        this.level = Math.max(1, level);
        this.stats = CombatStats.mobSheet(this.level, MobRank.NORMAL, 1, 1, 1);
        this.typeId = "vanilla:" + entity.getType().getKey().getKey().toLowerCase(Locale.ROOT);
        double vMax = vanillaMax();
        double frac = vMax > 0 ? Math.clamp(entity.getHealth() / vMax, 0, 1) : 1;
        this.health = maxHealth() * (frac <= 0 ? 1 : frac);
    }

    private double vanillaMax() {
        AttributeInstance a = entity.getAttribute(Attribute.MAX_HEALTH);
        return a == null ? 20 : a.getValue();
    }

    @Override
    public LivingEntity entity() {
        return entity;
    }

    @Override
    public UUID uuid() {
        return entity.getUniqueId();
    }

    @Override
    public int level() {
        return level;
    }

    @Override
    public StatSheet stats() {
        return stats;
    }

    @Override
    public double health() {
        return health;
    }

    @Override
    public double maxHealth() {
        return Math.max(1, stats.get(Stat.MAX_HEALTH));
    }

    @Override
    public void setHealth(double value) {
        health = Math.clamp(Double.isFinite(value) ? value : 0, 0, maxHealth());
        if (health > 0 && entity.isValid() && !entity.isDead()) {
            double vMax = vanillaMax();
            double target = Math.clamp(health / maxHealth() * vMax, Math.min(0.5, vMax), vMax);
            if (Math.abs(entity.getHealth() - target) > 0.01) entity.setHealth(target);
        }
    }

    @Override
    public boolean isPlayer() {
        return false;
    }

    @Override
    public MobRank rank() {
        return MobRank.NORMAL;
    }

    @Override
    public String typeId() {
        return typeId;
    }
}
