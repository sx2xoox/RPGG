package gg.resona.clazz.model;

import gg.resona.item.model.ArmorType;
import gg.resona.item.model.WeaponType;
import gg.resona.stat.Stat;

import java.util.List;
import java.util.Map;

/**
 * Content definition of a playable class ({@code content/classes/*.yml}). Immutable.
 *
 * @param epithet        short tagline under the name
 * @param role           role summary line (character creation)
 * @param difficulty     1..3
 * @param color          palette name used for the class accent
 * @param mainStat       damage stat (combat {@code MainStatResolver})
 * @param secondaryStat  second stat shown at creation, also grown per level
 * @param growth         extra primary stats per character level (StatProvider)
 * @param weapons        weapon families in preference order (first = default kit weapon)
 * @param kit            items granted with every new character (besides the chosen weapon)
 * @param skills         base skills in unlock order
 * @param startingSkills skills granted at rank 1 for free and equipped on creation
 * @param specs          specializations unlocked at {@link #SPEC_LEVEL}
 * @param ultimate       class ultimate skill id (level {@link #ULTIMATE_LEVEL}), null when the class has none
 */
public record ClassDef(
        String id,
        String name,
        String epithet,
        List<String> description,
        String role,
        int difficulty,
        String color,
        Stat mainStat,
        Stat secondaryStat,
        Map<Stat, Double> growth,
        ArmorType armor,
        Map<WeaponType, WeaponFamily> weapons,
        List<KitEntry> kit,
        List<String> skills,
        List<String> startingSkills,
        Map<String, SpecDef> specs,
        String ultimate
) {
    public static final int SPEC_LEVEL = 30;
    public static final int ULTIMATE_LEVEL = 50;

    /** Inline emblem glyph (9×9). */
    public String inlineIcon() {
        return "icon.class." + id;
    }

    /** Large emblem glyph (16×16). */
    public String emblemIcon() {
        return "icon.class." + id + ".emblem";
    }

    /** GUI button item model. */
    public String buttonModel() {
        return "gui/class/" + id;
    }

    public WeaponFamily defaultWeapon() {
        return weapons.values().iterator().next();
    }

    public WeaponFamily weapon(WeaponType type) {
        return type == null ? null : weapons.get(type);
    }

    /** One item of the starting kit. */
    public record KitEntry(String item, int amount) {
    }
}
