package gg.resona.stat;

import gg.resona.ResonaPlugin;
import gg.resona.core.balance.Balance;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;

/**
 * Computes {@link StatSheet}s from registered providers and applies the parts that map onto vanilla
 * attributes (movement speed, attack speed). Recomputation is batched once per tick.
 */
public final class StatService {

    private static final org.bukkit.NamespacedKey SPEED_KEY = gg.resona.core.util.Keys.of("stat_move_speed");
    private static final org.bukkit.NamespacedKey ATTACK_SPEED_KEY = gg.resona.core.util.Keys.of("stat_attack_speed");

    private final ResonaPlugin plugin;
    private final SessionRegistry sessions;
    private final List<StatProvider> providers = new CopyOnWriteArrayList<>();
    private final Set<PlayerSession> dirty = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    public StatService(ResonaPlugin plugin, SessionRegistry sessions) {
        this.plugin = plugin;
        this.sessions = sessions;
    }

    public void register(StatProvider provider) {
        providers.add(provider);
    }

    public void markDirty(PlayerSession session) {
        dirty.add(session);
    }

    public void markAllDirty() {
        sessions.all().forEach(dirty::add);
    }

    /** Called every tick by the core scheduler. */
    public void flush() {
        if (dirty.isEmpty()) return;
        PlayerSession[] batch = dirty.toArray(new PlayerSession[0]);
        dirty.clear();
        for (PlayerSession s : batch) {
            if (s.isOnline() && s.hasCharacter()) recompute(s);
        }
    }

    /** Recomputes immediately. Prefer {@link #markDirty}. */
    public void recompute(PlayerSession s) {
        StatAccumulator acc = new StatAccumulator();
        for (StatProvider p : providers) {
            try {
                p.contribute(s, acc);
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Stat provider failed: " + p.getClass().getName(), e);
            }
        }
        StatSheet sheet = finish(s.level(), acc);
        double oldMaxHp = s.stats().get(Stat.MAX_HEALTH);
        double oldMaxMp = s.stats().get(Stat.MAX_MANA);
        s.stats().copyFrom(sheet);
        // Keep the same health/mana fraction when maxima change (prevents swap-gear heal exploits:
        // the fraction, not absolute value, is preserved).
        double maxHp = sheet.get(Stat.MAX_HEALTH);
        double maxMp = sheet.get(Stat.MAX_MANA);
        if (oldMaxHp > 0) s.setHealth(s.health() / oldMaxHp * maxHp);
        else s.setHealth(maxHp);
        if (oldMaxMp > 0) s.setMana(s.mana() / oldMaxMp * maxMp);
        else s.setMana(maxMp);
        applyVanilla(s);
    }

    /** Turns raw accumulated contributions into final stats. Pure; unit-tested. */
    public static StatSheet finish(int level, StatAccumulator acc) {
        StatSheet out = new StatSheet();
        for (Stat st : Stat.VALUES) {
            double flat = acc.flat(st);
            double inc = acc.increase(st);
            out.set(st, st.format() == Stat.Format.PERCENT ? flat + inc : flat * (1 + inc));
        }
        double str = out.get(Stat.STRENGTH), dex = out.get(Stat.DEXTERITY), intel = out.get(Stat.INTELLIGENCE);
        double vit = out.get(Stat.VITALITY), spi = out.get(Stat.SPIRIT);

        out.set(Stat.MAX_HEALTH, Balance.baseMaxHealth(level, vit, out.get(Stat.MAX_HEALTH), out.get(Stat.HEALTH_PERCENT)));
        out.set(Stat.MAX_MANA, Balance.baseMaxMana(level, intel, spi, out.get(Stat.MAX_MANA)));
        out.set(Stat.MANA_REGEN, Balance.manaRegen(spi, out.get(Stat.MANA_REGEN)));
        out.set(Stat.HEALTH_REGEN, out.get(Stat.HEALTH_REGEN) + out.get(Stat.MAX_HEALTH) * 0.01);
        out.set(Stat.CRIT_CHANCE, Balance.critChance(dex, out.get(Stat.CRIT_CHANCE)));
        out.set(Stat.CRIT_DAMAGE, Balance.critDamage(out.get(Stat.CRIT_DAMAGE)));
        out.set(Stat.ATTACK_SPEED_PERCENT, out.get(Stat.ATTACK_SPEED_PERCENT) + 0.001 * dex);
        out.set(Stat.ARMOR, out.get(Stat.ARMOR) + 0.5 * vit);
        out.set(Stat.COOLDOWN_REDUCTION, Balance.cooldownReduction(spi, out.get(Stat.COOLDOWN_REDUCTION)));
        out.set(Stat.HEALING_PERCENT, out.get(Stat.HEALING_PERCENT) + Balance.HEALING_PER_SPIRIT * spi);
        out.set(Stat.DODGE_CHANCE, Math.min(0.5, out.get(Stat.DODGE_CHANCE)));
        out.set(Stat.DAMAGE_REDUCTION, Math.min(0.6, out.get(Stat.DAMAGE_REDUCTION)));
        out.set(Stat.MOVE_SPEED_PERCENT, Math.clamp(out.get(Stat.MOVE_SPEED_PERCENT), -0.8, 1.0));
        if (out.get(Stat.WEAPON_DAMAGE_MAX) < out.get(Stat.WEAPON_DAMAGE_MIN)) {
            out.set(Stat.WEAPON_DAMAGE_MAX, out.get(Stat.WEAPON_DAMAGE_MIN));
        }
        // Unarmed baseline so a naked character can still fight.
        if (out.get(Stat.WEAPON_DAMAGE_MAX) <= 0) {
            out.set(Stat.WEAPON_DAMAGE_MIN, 3 + level);
            out.set(Stat.WEAPON_DAMAGE_MAX, 5 + level * 1.5);
        }
        out.set(Stat.STRENGTH, str);
        return out;
    }

    private void applyVanilla(PlayerSession s) {
        Player p = s.player();
        AttributeInstance speed = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SPEED_KEY);
            double v = s.stats().get(Stat.MOVE_SPEED_PERCENT);
            if (v != 0) {
                speed.addTransientModifier(new AttributeModifier(SPEED_KEY, v,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
            }
        }
        // Attack speed drives the vanilla attack charge, which scales melee damage in the combat module.
        AttributeInstance attack = p.getAttribute(Attribute.ATTACK_SPEED);
        if (attack != null) {
            attack.removeModifier(ATTACK_SPEED_KEY);
            double v = Math.clamp(s.stats().get(Stat.ATTACK_SPEED_PERCENT), -0.5, 1.0);
            if (v != 0) {
                attack.addTransientModifier(new AttributeModifier(ATTACK_SPEED_KEY, v,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
            }
        }
    }
}
