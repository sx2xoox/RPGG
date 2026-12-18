package gg.resona.ui.character;

import gg.resona.core.util.Formats;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the tooltip lines of the character sheet from a computed {@link StatSheet}. Output is a list of
 * {@link Line}s (lang key + formatted arguments) so the numbers and their explanations are testable without a server;
 * {@code CharacterMenu} turns them into components. Pure.
 */
public final class SheetLines {

    /** Secondary stat groups, one per category well of {@code menu.bg.character}. */
    public enum Group {
        OFFENSE, DEFENSE, RESOURCES, ELEMENTS, UTILITY;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * One tooltip line. {@code STAT}: icon + stat name + {@code value} (args "value"); {@code EFFECT}: indented
     * explanation under the previous stat; {@code NOTE}: summary line after a blank line.
     */
    public record Line(Kind kind, Stat stat, String key, Map<String, String> args) {
        public enum Kind { STAT, EFFECT, NOTE }

        public String arg(String name) {
            return args.get(name);
        }
    }

    /** Inputs of one sheet: final stats, level, class main stat (null = none) and allocated points per primary stat. */
    public record Input(StatSheet sheet, int level, Stat mainStat, Map<Stat, Integer> allocated) {
        public int allocated(Stat s) {
            Integer v = allocated.get(s);
            return v == null ? 0 : v;
        }
    }

    public static final Stat[] PRIMARY = {Stat.STRENGTH, Stat.DEXTERITY, Stat.INTELLIGENCE, Stat.VITALITY, Stat.SPIRIT};

    private static final Stat[] OFFENSE = {Stat.DAMAGE_PERCENT, Stat.PHYSICAL_DAMAGE_PERCENT, Stat.MAGIC_DAMAGE_PERCENT,
            Stat.SKILL_DAMAGE_PERCENT, Stat.ELITE_DAMAGE_PERCENT, Stat.CRIT_CHANCE, Stat.CRIT_DAMAGE, Stat.ATTACK_SPEED_PERCENT,
            Stat.ARMOR_PENETRATION, Stat.LIFE_STEAL};
    private static final Stat[][] ELEMENTS = {
            {Stat.FIRE_DAMAGE_PERCENT, Stat.FIRE_RESISTANCE},
            {Stat.FROST_DAMAGE_PERCENT, Stat.FROST_RESISTANCE},
            {Stat.LIGHTNING_DAMAGE_PERCENT, Stat.LIGHTNING_RESISTANCE},
            {Stat.VOID_DAMAGE_PERCENT, Stat.VOID_RESISTANCE},
            {Stat.HOLY_DAMAGE_PERCENT, Stat.HOLY_RESISTANCE}};
    private static final Stat[] UTILITY = {Stat.MOVE_SPEED_PERCENT, Stat.COOLDOWN_REDUCTION, Stat.HEALING_PERCENT,
            Stat.XP_BONUS, Stat.GOLD_BONUS, Stat.ITEM_FIND};

    private SheetLines() {
    }

    // ------------------------------------------------------------------ formatting

    /** Display value of a stat (no sign; percent stats as "12.5%"). */
    public static String value(Stat stat, double v) {
        return switch (stat.format()) {
            case FLAT -> Formats.integer(v);
            case DECIMAL -> Formats.decimal(v);
            case PERCENT -> Formats.percent(v);
        };
    }

    /** Signed display value ("+12", "-3.5%"). */
    public static String signed(Stat stat, double v) {
        String s = value(stat, Math.abs(v));
        return (v < 0 ? "-" : "+") + s;
    }

    /** Percent with up to two decimals (per-point gains such as 0.05%). */
    static String pct2(double fraction) {
        return Formats.decimal2(fraction * 100.0) + "%";
    }

    private static Map<String, String> args(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    private static Line stat(Stat stat, double v) {
        return new Line(Line.Kind.STAT, stat, "ui.character.line.stat", args("value", value(stat, v)));
    }

    private static Line effect(String key, String... kv) {
        return new Line(Line.Kind.EFFECT, null, "ui.character.fx." + key, args(kv));
    }

    private static Line note(String key, String... kv) {
        return new Line(Line.Kind.NOTE, null, "ui.character.note." + key, args(kv));
    }

    // ------------------------------------------------------------------ groups

    public static List<Line> group(Group g, Input in) {
        return switch (g) {
            case OFFENSE -> offense(in);
            case DEFENSE -> defense(in);
            case RESOURCES -> resources(in);
            case ELEMENTS -> elements(in);
            case UTILITY -> utility(in);
        };
    }

    private static List<Line> offense(Input in) {
        StatSheet s = in.sheet();
        List<Line> out = new ArrayList<>();
        double min = s.get(Stat.WEAPON_DAMAGE_MIN);
        double max = Math.max(min, s.get(Stat.WEAPON_DAMAGE_MAX));
        out.add(new Line(Line.Kind.STAT, Stat.WEAPON_DAMAGE_MIN, "ui.character.line.weapon",
                args("min", Formats.integer(min), "max", Formats.integer(max))));
        for (Stat st : OFFENSE) {
            double v = s.get(st);
            out.add(stat(st, v));
            switch (st) {
                case CRIT_CHANCE -> {
                    double dex = s.get(Stat.DEXTERITY);
                    out.add(effect("crit_chance", "dex", Formats.percent(StatFormulas.dexCrit(dex)),
                            "cap", Formats.percent(StatFormulas.CRIT_CAP)));
                    if (StatFormulas.atCap(v, StatFormulas.CRIT_CAP)) out.add(effect("capped"));
                }
                case CRIT_DAMAGE -> out.add(effect("crit_damage", "base", Formats.percent(1.5)));
                case ATTACK_SPEED_PERCENT -> out.add(effect("attack_speed",
                        "dex", Formats.percent(StatFormulas.dexAttackSpeed(s.get(Stat.DEXTERITY)))));
                case ARMOR_PENETRATION -> {
                    if (v > 0) out.add(effect("penetration", "pct", Formats.percent(Math.min(1, v))));
                }
                case LIFE_STEAL -> {
                    if (v > 0) out.add(effect("life_steal", "pct", Formats.percent(v)));
                }
                default -> {
                }
            }
        }
        double mainStat = in.mainStat() == null ? 0 : s.get(in.mainStat());
        double cc = s.get(Stat.CRIT_CHANCE), cd = s.get(Stat.CRIT_DAMAGE);
        double physical = StatFormulas.expectedDamageFactor(mainStat,
                s.get(Stat.DAMAGE_PERCENT) + s.get(Stat.PHYSICAL_DAMAGE_PERCENT), cc, cd);
        double magic = StatFormulas.expectedDamageFactor(mainStat,
                s.get(Stat.DAMAGE_PERCENT) + s.get(Stat.MAGIC_DAMAGE_PERCENT), cc, cd);
        out.add(note("expected", "physical", Formats.decimal2(physical), "magic", Formats.decimal2(magic)));
        out.add(note("expected_hit", "hit", Formats.integer(StatFormulas.expectedHit(min, max, physical))));
        return out;
    }

    private static List<Line> defense(Input in) {
        StatSheet s = in.sheet();
        int lvl = Math.max(1, in.level());
        List<Line> out = new ArrayList<>();
        double armor = s.get(Stat.ARMOR);
        out.add(stat(Stat.ARMOR, armor));
        out.add(effect("armor_same", "pct", Formats.percent(StatFormulas.armorReduction(armor, lvl))));
        out.add(effect("armor_hard", "gap", String.valueOf(StatFormulas.HARDER_ENEMY_GAP),
                "pct", Formats.percent(StatFormulas.armorReduction(armor, lvl + StatFormulas.HARDER_ENEMY_GAP))));
        out.add(effect("armor_cap", "armor", Formats.integer(Math.ceil(StatFormulas.armorForCap(lvl))),
                "cap", Formats.percent(StatFormulas.MITIGATION_CAP)));
        double dr = s.get(Stat.DAMAGE_REDUCTION);
        out.add(stat(Stat.DAMAGE_REDUCTION, dr));
        out.add(effect("damage_reduction", "cap", Formats.percent(StatFormulas.DAMAGE_REDUCTION_CAP)));
        if (StatFormulas.atCap(dr, StatFormulas.DAMAGE_REDUCTION_CAP)) out.add(effect("capped"));
        double dodge = s.get(Stat.DODGE_CHANCE);
        out.add(stat(Stat.DODGE_CHANCE, dodge));
        out.add(effect("dodge", "cap", Formats.percent(StatFormulas.DODGE_CAP)));
        if (StatFormulas.atCap(dodge, StatFormulas.DODGE_CAP)) out.add(effect("capped"));
        double thorns = s.get(Stat.THORNS);
        out.add(stat(Stat.THORNS, thorns));
        if (thorns > 0) out.add(effect("thorns", "value", Formats.integer(thorns)));
        double ehp = StatFormulas.effectiveHealth(s.get(Stat.MAX_HEALTH), armor, dr, lvl);
        out.add(note("ehp", "ehp", Formats.integer(ehp)));
        return out;
    }

    private static List<Line> resources(Input in) {
        StatSheet s = in.sheet();
        int lvl = Math.max(1, in.level());
        List<Line> out = new ArrayList<>();
        double hp = s.get(Stat.MAX_HEALTH);
        out.add(stat(Stat.MAX_HEALTH, hp));
        double[] parts = StatFormulas.healthParts(hp, lvl, s.get(Stat.VITALITY), s.get(Stat.HEALTH_PERCENT));
        out.add(effect("health_parts", "base", Formats.integer(parts[0]), "vit", Formats.integer(parts[1]),
                "flat", Formats.integer(parts[2])));
        out.add(stat(Stat.HEALTH_PERCENT, s.get(Stat.HEALTH_PERCENT)));
        double regen = s.get(Stat.HEALTH_REGEN);
        out.add(stat(Stat.HEALTH_REGEN, regen));
        out.add(effect("health_regen", "combat", Formats.decimal(StatFormulas.combatRegen(regen))));
        double mp = s.get(Stat.MAX_MANA);
        out.add(stat(Stat.MAX_MANA, mp));
        double base = 100 + 2.0 * lvl;
        double intPart = StatFormulas.intMana(s.get(Stat.INTELLIGENCE));
        double spiPart = StatFormulas.spiMana(s.get(Stat.SPIRIT));
        double flat = mp - base - intPart - spiPart;
        if (Math.abs(flat) < 0.5) flat = 0;
        out.add(effect("mana_parts", "base", Formats.integer(base), "int", Formats.integer(intPart),
                "spi", Formats.integer(spiPart), "flat", Formats.integer(flat)));
        out.add(stat(Stat.MANA_REGEN, s.get(Stat.MANA_REGEN)));
        out.add(effect("mana_regen", "spi", Formats.decimal(StatFormulas.spiManaRegen(s.get(Stat.SPIRIT)))));
        return out;
    }

    private static List<Line> elements(Input in) {
        StatSheet s = in.sheet();
        int lvl = Math.max(1, in.level());
        List<Line> out = new ArrayList<>();
        double shared = s.get(Stat.DAMAGE_PERCENT) + s.get(Stat.MAGIC_DAMAGE_PERCENT);
        for (Stat[] pair : ELEMENTS) {
            double dmg = s.get(pair[0]);
            out.add(stat(pair[0], dmg));
            out.add(effect("element_total", "pct", Formats.percent(shared + dmg)));
        }
        for (Stat[] pair : ELEMENTS) {
            double res = s.get(pair[1]);
            out.add(stat(pair[1], res));
            out.add(effect("resist", "pct", Formats.percent(StatFormulas.resistReduction(res, lvl))));
        }
        return out;
    }

    private static List<Line> utility(Input in) {
        StatSheet s = in.sheet();
        List<Line> out = new ArrayList<>();
        for (Stat st : UTILITY) {
            double v = s.get(st);
            out.add(stat(st, v));
            switch (st) {
                case MOVE_SPEED_PERCENT -> out.add(effect("move_speed", "min", Formats.percent(StatFormulas.MOVE_SPEED_MIN),
                        "max", Formats.percent(StatFormulas.MOVE_SPEED_MAX)));
                case COOLDOWN_REDUCTION -> {
                    out.add(effect("cooldown", "spi", Formats.percent(StatFormulas.spiCooldown(s.get(Stat.SPIRIT))),
                            "cap", Formats.percent(StatFormulas.COOLDOWN_CAP)));
                    if (StatFormulas.atCap(v, StatFormulas.COOLDOWN_CAP)) out.add(effect("capped"));
                }
                case HEALING_PERCENT -> out.add(effect("healing", "spi", Formats.percent(StatFormulas.spiHealing(s.get(Stat.SPIRIT)))));
                default -> {
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ primary stats

    /** Total, level baseline, allocated points and the rest (gear, talents, constellation, buffs). */
    public record Breakdown(double total, int base, int allocated, double other) {
    }

    public static Breakdown breakdown(Stat primary, Input in) {
        double total = in.sheet().get(primary);
        int base = StatFormulas.basePrimary(in.level());
        int alloc = in.allocated(primary);
        double other = total - base - alloc;
        if (Math.abs(other) < 0.5) other = 0;
        return new Breakdown(total, base, alloc, other);
    }

    /** Effect lines of a primary stat at its current total. */
    public static List<Line> primaryEffects(Stat primary, Input in) {
        double v = in.sheet().get(primary);
        List<Line> out = new ArrayList<>();
        if (primary == in.mainStat()) {
            out.add(effect("main_stat", "pct", Formats.percent(StatFormulas.mainStatBonus(v))));
        }
        switch (primary) {
            case DEXTERITY -> {
                out.add(effect("dex_crit", "pct", pct2(StatFormulas.dexCrit(v))));
                out.add(effect("dex_speed", "pct", Formats.percent(StatFormulas.dexAttackSpeed(v))));
            }
            case INTELLIGENCE -> out.add(effect("int_mana", "value", Formats.integer(StatFormulas.intMana(v))));
            case VITALITY -> {
                out.add(effect("vit_health", "value", Formats.integer(StatFormulas.vitHealth(v))));
                out.add(effect("vit_armor", "value", Formats.decimal(StatFormulas.vitArmor(v))));
            }
            case SPIRIT -> {
                out.add(effect("spi_mana", "value", Formats.integer(StatFormulas.spiMana(v))));
                out.add(effect("spi_regen", "value", Formats.decimal2(StatFormulas.spiManaRegen(v))));
                out.add(effect("spi_healing", "pct", Formats.percent(StatFormulas.spiHealing(v))));
                out.add(effect("spi_cooldown", "pct", pct2(StatFormulas.spiCooldown(v))));
            }
            default -> {
            }
        }
        if (out.isEmpty()) out.add(effect("no_effect"));
        return out;
    }

    /** Per-point gain of a primary stat, for the allocation button ("+1 point: ..."). */
    public static List<Line> perPoint(Stat primary, Stat mainStat) {
        List<Line> out = new ArrayList<>();
        if (primary == mainStat) out.add(effect("main_stat", "pct", Formats.percent(StatFormulas.mainStatBonus(1))));
        switch (primary) {
            case DEXTERITY -> {
                out.add(effect("dex_crit", "pct", pct2(StatFormulas.dexCrit(1))));
                out.add(effect("dex_speed", "pct", Formats.percent(StatFormulas.dexAttackSpeed(1))));
            }
            case INTELLIGENCE -> out.add(effect("int_mana", "value", Formats.integer(StatFormulas.intMana(1))));
            case VITALITY -> {
                out.add(effect("vit_health", "value", Formats.integer(StatFormulas.vitHealth(1))));
                out.add(effect("vit_armor", "value", Formats.decimal(StatFormulas.vitArmor(1))));
            }
            case SPIRIT -> {
                out.add(effect("spi_mana", "value", Formats.integer(StatFormulas.spiMana(1))));
                out.add(effect("spi_regen", "value", Formats.decimal2(StatFormulas.spiManaRegen(1))));
                out.add(effect("spi_healing", "pct", Formats.percent(StatFormulas.spiHealing(1))));
                out.add(effect("spi_cooldown", "pct", pct2(StatFormulas.spiCooldown(1))));
            }
            default -> {
            }
        }
        if (out.isEmpty()) out.add(effect("no_effect"));
        return out;
    }
}
