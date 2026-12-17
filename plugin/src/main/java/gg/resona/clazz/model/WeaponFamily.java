package gg.resona.clazz.model;

import gg.resona.clazz.skill.Fx;
import gg.resona.combat.Element;
import gg.resona.item.model.WeaponType;

import java.util.List;

/**
 * A weapon family a class may wield and how its basic attack works.
 *
 * @param kitItem    weapon definition granted when a character starts with this family
 * @param basic      MELEE and BOW are handled by vanilla + combat; BOLT is a left-click magic projectile
 * @param bolt       bolt parameters (BOLT only)
 * @param quickCast  right-click may cast skill slot 1 (families without their own right-click use)
 * @param summary    short line describing the play style (character creation)
 */
public record WeaponFamily(WeaponType type, String kitItem, BasicAttack basic, Bolt bolt, boolean quickCast,
                           String summary) {

    public enum BasicAttack { MELEE, BOW, BOLT }

    /**
     * Left-click projectile.
     *
     * @param cooldown seconds at 0% attack speed (divided by 1 + attack speed)
     * @param speed    blocks per tick
     * @param range    blocks
     */
    public record Bolt(double coefficient, Element element, double cooldown, double speed, double range,
                       double hitRadius, Fx.Particle trail, List<Fx.Sound> sounds, Fx.Hit hit) {
    }
}
