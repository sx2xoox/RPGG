package gg.resona.clazz.skill;

import java.util.List;
import java.util.Set;

/**
 * Content definition of an active skill ({@code content/skills/*.yml}). Immutable.
 *
 * @param classId     owning class
 * @param spec        specialization id for spec-only skills, null for base skills
 * @param description hand-written mechanic text (MiniMessage lines); numbers are generated from actions
 * @param icon        item model of the skill icon (default {@code skill/<id>})
 * @param level       character level required for rank 1
 * @param rankStep    extra levels required per rank above 1 (0 = module default)
 * @param cost        mana per cast
 * @param cooldown    seconds
 * @param castTime    seconds before the skill fires (0 = instant)
 * @param castSlow    movement speed reduction while casting (0..0.9)
 * @param aim         how the skill acquires its target
 * @param range       targeting range for ENEMY/ALLY/GROUND aims (blocks)
 * @param onCast      actions run at the caster when the skill fires (sounds, flourish)
 * @param actions     actions run at the delivery's impact
 * @param variants    {@code by_weapon} overrides per weapon family (variants themselves have none)
 */
public record SkillDef(
        String id,
        String classId,
        String spec,
        String name,
        List<String> description,
        String icon,
        String material,
        int level,
        int rankStep,
        Scaled cost,
        Scaled cooldown,
        Scaled castTime,
        double castSlow,
        Aim aim,
        double range,
        Delivery delivery,
        List<SkillAction> onCast,
        List<SkillAction> actions,
        Set<String> tags,
        java.util.Map<gg.resona.item.model.WeaponType, SkillDef> variants
) {

    public SkillDef(String id, String classId, String spec, String name, List<String> description, String icon,
                    String material, int level, int rankStep, Scaled cost, Scaled cooldown, Scaled castTime,
                    double castSlow, Aim aim, double range, Delivery delivery, List<SkillAction> onCast,
                    List<SkillAction> actions, Set<String> tags) {
        this(id, classId, spec, name, description, icon, material, level, rankStep, cost, cooldown, castTime, castSlow,
                aim, range, delivery, onCast, actions, tags, java.util.Map.of());
    }

    /**
     * The definition used while wielding {@code family}: its {@code by_weapon} variant (same id,
     * level and tags), or this definition when there is none. Cooldowns are tracked per skill id.
     */
    public SkillDef forFamily(gg.resona.item.model.WeaponType family) {
        if (family == null || variants == null || variants.isEmpty()) return this;
        SkillDef v = variants.get(family);
        return v == null ? this : v;
    }

    /** The same skill delivered another way with other impact actions (a flanking step that found no target). */
    public SkillDef delivered(Delivery d, List<SkillAction> impact) {
        return new SkillDef(id, classId, spec, name, description, icon, material, level, rankStep, cost, cooldown, castTime,
                castSlow, aim, range, d, onCast, impact, tags, java.util.Map.of());
    }

    public boolean hasVariants() {
        return variants != null && !variants.isEmpty();
    }

    /** Target acquisition. */
    public enum Aim {
        /** No target: fires along the caster's look direction (projectiles, cones, self buffs). */
        DIRECTION,
        /** Requires an enemy under the crosshair within range and line of sight. */
        ENEMY,
        /** Ally under the crosshair, or the caster if none. */
        ALLY,
        /** A ground point under the crosshair (or at max range). */
        GROUND,
        /** Centred on the caster. */
        SELF
    }

    public boolean isBase() {
        return spec == null;
    }

    public boolean isChannel() {
        return delivery instanceof Delivery.Channel;
    }
}
