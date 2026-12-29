package gg.resona.combat.engine;

import gg.resona.combat.Combatant;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.stat.StatSheet;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

import java.util.UUID;

/**
 * Frozen attacker state used for projectiles in flight and damage over time: stats, level, main stat
 * and attacker-side multipliers as they were at launch/application. Swapping gear after shooting
 * therefore cannot change the arrow's damage, and the source logging out does not stop a burn.
 * Health operations are no-ops.
 */
public final class SnapshotCombatant implements Combatant {

    private final UUID uuid;
    private final boolean player;
    private final int level;
    private final StatSheet stats;
    private final double mainStat;
    private final double maxHealth;
    private final double dealtMultiplier;
    private final MobRank rank;
    private final Component name;
    private final String typeId;

    public SnapshotCombatant(Combatant source, double dealtMultiplier) {
        this.uuid = source.uuid();
        this.player = source.isPlayer();
        this.level = source.level();
        this.stats = source.stats().copy();
        this.mainStat = source.mainStatValue();
        this.maxHealth = source.maxHealth();
        this.dealtMultiplier = dealtMultiplier;
        this.rank = source.rank();
        this.name = source.displayName();
        this.typeId = source.typeId();
    }

    public double dealtMultiplier() {
        return dealtMultiplier;
    }

    /** The live entity if it is still loaded and valid, otherwise null. */
    @Override
    public LivingEntity entity() {
        Entity e = player ? Bukkit.getPlayer(uuid) : Bukkit.getEntity(uuid);
        return e instanceof LivingEntity le && le.isValid() ? le : null;
    }

    @Override
    public UUID uuid() {
        return uuid;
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
        return maxHealth; // reads as unhurt
    }

    @Override
    public double maxHealth() {
        return maxHealth;
    }

    @Override
    public void setHealth(double value) {
    }

    @Override
    public boolean isPlayer() {
        return player;
    }

    @Override
    public MobRank rank() {
        return rank;
    }

    @Override
    public double mainStatValue() {
        return mainStat;
    }

    @Override
    public Component displayName() {
        return name;
    }

    @Override
    public String typeId() {
        return typeId;
    }

    @Override
    public boolean isSnapshot() {
        return true;
    }

    @Override
    public boolean isAlive() {
        return true;
    }
}
