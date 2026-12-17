package gg.resona.clazz;

import org.bukkit.entity.Player;

/**
 * Extra friendship between players for skills (party, guild). Players a caster cannot harm are already
 * allies; a rule also turns PvP-enabled players into allies (heals and buffs reach them, damage does not).
 * Register through {@link SkillService#addAllyRule(AllyRule)}. Main thread, must be cheap.
 */
@FunctionalInterface
public interface AllyRule {
    boolean allied(Player caster, Player other);
}
