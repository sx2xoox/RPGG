package gg.resona.stat;

import java.util.Locale;

/**
 * All character statistics. Percent-type stats store fractions (0.05 = 5%).
 * Display names live in lang: {@code stat.<id>}; icons in glyph {@code icon.stat.<id>}.
 */
public enum Stat {
    // Primary
    STRENGTH(Category.PRIMARY, Format.FLAT),
    DEXTERITY(Category.PRIMARY, Format.FLAT),
    INTELLIGENCE(Category.PRIMARY, Format.FLAT),
    VITALITY(Category.PRIMARY, Format.FLAT),
    SPIRIT(Category.PRIMARY, Format.FLAT),

    // Resources
    MAX_HEALTH(Category.RESOURCE, Format.FLAT),
    HEALTH_PERCENT(Category.RESOURCE, Format.PERCENT),
    HEALTH_REGEN(Category.RESOURCE, Format.DECIMAL),
    MAX_MANA(Category.RESOURCE, Format.FLAT),
    MANA_REGEN(Category.RESOURCE, Format.DECIMAL),

    // Offense
    WEAPON_DAMAGE_MIN(Category.OFFENSE, Format.FLAT),
    WEAPON_DAMAGE_MAX(Category.OFFENSE, Format.FLAT),
    DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    /** Bonus on every hit made with the weapon, whatever its element. */
    WEAPON_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    FIRE_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    FROST_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    LIGHTNING_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    VOID_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    HOLY_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    SKILL_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    ELITE_DAMAGE_PERCENT(Category.OFFENSE, Format.PERCENT),
    CRIT_CHANCE(Category.OFFENSE, Format.PERCENT),
    CRIT_DAMAGE(Category.OFFENSE, Format.PERCENT),
    ATTACK_SPEED_PERCENT(Category.OFFENSE, Format.PERCENT),
    ARMOR_PENETRATION(Category.OFFENSE, Format.PERCENT),
    LIFE_STEAL(Category.OFFENSE, Format.PERCENT),

    // Defense
    ARMOR(Category.DEFENSE, Format.FLAT),
    FIRE_RESISTANCE(Category.DEFENSE, Format.FLAT),
    FROST_RESISTANCE(Category.DEFENSE, Format.FLAT),
    LIGHTNING_RESISTANCE(Category.DEFENSE, Format.FLAT),
    VOID_RESISTANCE(Category.DEFENSE, Format.FLAT),
    HOLY_RESISTANCE(Category.DEFENSE, Format.FLAT),
    DAMAGE_REDUCTION(Category.DEFENSE, Format.PERCENT),
    DODGE_CHANCE(Category.DEFENSE, Format.PERCENT),
    THORNS(Category.DEFENSE, Format.FLAT),

    // Utility
    MOVE_SPEED_PERCENT(Category.UTILITY, Format.PERCENT),
    COOLDOWN_REDUCTION(Category.UTILITY, Format.PERCENT),
    HEALING_PERCENT(Category.UTILITY, Format.PERCENT),
    XP_BONUS(Category.UTILITY, Format.PERCENT),
    GOLD_BONUS(Category.UTILITY, Format.PERCENT),
    ITEM_FIND(Category.UTILITY, Format.PERCENT);

    public enum Category { PRIMARY, RESOURCE, OFFENSE, DEFENSE, UTILITY }

    public enum Format { FLAT, DECIMAL, PERCENT }

    private final Category category;
    private final Format format;
    private final String id;

    Stat(Category category, Format format) {
        this.category = category;
        this.format = format;
        this.id = name().toLowerCase(Locale.ROOT);
    }

    public Category category() {
        return category;
    }

    public Format format() {
        return format;
    }

    /** lower_snake_case id used in content files, lang keys and glyph names. */
    public String id() {
        return id;
    }

    public String langKey() {
        return "stat." + id;
    }

    public static Stat parse(String raw) {
        return valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
    }

    public static final Stat[] VALUES = values();
}
