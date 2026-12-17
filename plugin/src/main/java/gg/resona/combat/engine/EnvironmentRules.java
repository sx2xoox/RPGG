package gg.resona.combat.engine;

import gg.resona.core.balance.Balance.MobRank;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Converts vanilla environmental damage into a fraction of the RPG max health so falls, fire and
 * lava stay as dangerous at level 90 as at level 1. Vanilla damage is measured against the vanilla
 * 20-point player scale: {@code fraction = vanillaDamage / 20 × factor}. Pure and unit-tested.
 */
public final class EnvironmentRules {

    /** How a cause is handled. */
    public enum Mode {
        /** Percent of max HP. */
        PERCENT,
        /** Percent of max HP but never below 1 HP (poison). */
        NON_LETHAL,
        /** Instantly lethal (void). */
        KILL,
        /** Vanilla damage is discarded entirely. */
        IGNORE
    }

    public record Rule(Mode mode, double factor) {
    }

    public record Result(double amount, boolean kill, boolean nonLethal) {
        public static final Result NONE = new Result(0, false, false);
    }

    private final Map<DamageCause, Rule> rules = new EnumMap<>(DamageCause.class);
    private final Map<MobRank, Double> rankFactor = new EnumMap<>(MobRank.class);
    private Rule fallback = new Rule(Mode.PERCENT, 1.0);

    public EnvironmentRules() {
        defaults();
    }

    private void defaults() {
        rules.clear();
        put(DamageCause.FALL, Mode.PERCENT, 0.8);
        put(DamageCause.FIRE, Mode.PERCENT, 0.6);
        put(DamageCause.FIRE_TICK, Mode.PERCENT, 0.6);
        put(DamageCause.LAVA, Mode.PERCENT, 0.5);
        put(DamageCause.DROWNING, Mode.PERCENT, 0.5);
        put(DamageCause.SUFFOCATION, Mode.PERCENT, 1.0);
        put(DamageCause.CONTACT, Mode.PERCENT, 0.5);
        put(DamageCause.FREEZE, Mode.PERCENT, 0.5);
        put(DamageCause.CRAMMING, Mode.PERCENT, 0.5);
        put(DamageCause.FLY_INTO_WALL, Mode.PERCENT, 1.0);
        put(DamageCause.FALLING_BLOCK, Mode.PERCENT, 0.8);
        put(DamageCause.LIGHTNING, Mode.PERCENT, 0.5);
        put(DamageCause.BLOCK_EXPLOSION, Mode.PERCENT, 0.6);
        put(DamageCause.ENTITY_EXPLOSION, Mode.PERCENT, 0.6);
        put(DamageCause.MAGIC, Mode.PERCENT, 0.8);
        put(DamageCause.WORLD_BORDER, Mode.PERCENT, 1.0);
        put(DamageCause.POISON, Mode.NON_LETHAL, 0.6);
        put(DamageCause.WITHER, Mode.PERCENT, 0.6);
        put(DamageCause.VOID, Mode.KILL, 1.0);
        put(DamageCause.STARVATION, Mode.IGNORE, 0);
        put(DamageCause.THORNS, Mode.IGNORE, 0);
        put(DamageCause.MELTING, Mode.PERCENT, 1.0);
        put(DamageCause.DRYOUT, Mode.PERCENT, 1.0);
        rankFactor.put(MobRank.NORMAL, 1.0);
        rankFactor.put(MobRank.ELITE, 0.5);
        rankFactor.put(MobRank.CHAMPION, 0.25);
        rankFactor.put(MobRank.BOSS, 0.0);
        rankFactor.put(MobRank.WORLD_BOSS, 0.0);
    }

    private void put(DamageCause c, Mode m, double f) {
        rules.put(c, new Rule(m, f));
    }

    /**
     * Applies overrides from config: {@code causes: {fall: {mode: percent, factor: 0.8}}},
     * {@code rank-factor: {elite: 0.5}}, {@code default-factor}. Invalid entries are reported via
     * {@code warn} and skipped.
     */
    public void load(ConfigurationSection sec, Consumer<String> warn) {
        defaults();
        if (sec == null) return;
        fallback = new Rule(Mode.PERCENT, Math.max(0, sec.getDouble("default-factor", 1.0)));
        ConfigurationSection causes = sec.getConfigurationSection("causes");
        if (causes != null) {
            for (String key : causes.getKeys(false)) {
                DamageCause cause;
                try {
                    cause = DamageCause.valueOf(key.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    warn.accept("environment.causes." + key + ": unknown damage cause");
                    continue;
                }
                ConfigurationSection c = causes.getConfigurationSection(key);
                if (c == null) {
                    warn.accept("environment.causes." + key + ": expected a section");
                    continue;
                }
                Mode mode;
                try {
                    mode = Mode.valueOf(c.getString("mode", "percent").toUpperCase(Locale.ROOT).replace('-', '_'));
                } catch (IllegalArgumentException e) {
                    warn.accept("environment.causes." + key + ".mode: unknown mode");
                    continue;
                }
                rules.put(cause, new Rule(mode, Math.max(0, c.getDouble("factor", 1.0))));
            }
        }
        ConfigurationSection ranks = sec.getConfigurationSection("rank-factor");
        if (ranks != null) {
            for (String key : ranks.getKeys(false)) {
                try {
                    rankFactor.put(MobRank.valueOf(key.toUpperCase(Locale.ROOT)), Math.clamp(ranks.getDouble(key), 0, 10));
                } catch (IllegalArgumentException e) {
                    warn.accept("environment.rank-factor." + key + ": unknown rank");
                }
            }
        }
    }

    public Rule rule(DamageCause cause) {
        return rules.getOrDefault(cause, fallback);
    }

    /**
     * @param vanillaDamage the event's raw damage on the vanilla scale
     * @param maxHealth     victim RPG max health
     * @param player        players ignore rank factors
     */
    public Result convert(DamageCause cause, double vanillaDamage, double maxHealth, boolean player, MobRank rank) {
        Rule r = rule(cause);
        if (r.mode() == Mode.IGNORE) return Result.NONE;
        if (r.mode() == Mode.KILL) return new Result(maxHealth, true, false);
        if (!Double.isFinite(vanillaDamage) || vanillaDamage <= 0) return Result.NONE;
        double rankMult = player ? 1.0 : rankFactor.getOrDefault(rank, 1.0);
        double fraction = Math.min(1.0, vanillaDamage / 20.0 * r.factor());
        double amount = fraction * maxHealth * rankMult;
        if (amount <= 0) return Result.NONE;
        return new Result(amount, false, r.mode() == Mode.NON_LETHAL);
    }
}
