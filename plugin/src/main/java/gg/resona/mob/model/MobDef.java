package gg.resona.mob.model;

import gg.resona.combat.Element;
import gg.resona.core.balance.Balance.MobRank;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;
import java.util.Map;

/**
 * A custom mob definition ({@code content/mobs/*.yml}). Immutable; live mobs keep the instance they spawned with,
 * so a content reload never changes a mob mid-fight. {@code body} is the original display body (null = vanilla body,
 * docs/modules/mob_bodies.md).
 */
public record MobDef(
        String id, String name, EntityType entity, LevelRange level, MobRank rank,
        double hpMult, double damageMult, double defenseMult, double speedMult, double scale,
        double aggroRange, double leashRange, double knockbackResist,
        AttackStyle attack, Element attackElement, double attackRange, int attackInterval, String attackModel,
        Map<Element, Double> resist, Element weakness,
        Map<EquipmentSlot, EquipSpec> equipment,
        List<AbilityDef> abilities, BossSpec boss,
        LootSpec loot, long xp, LevelRange gold,
        String codex, String color, String icon, List<String> lore,
        String mount, List<String> passengers,
        SoundSpec ambient, SoundSpec hurt, SoundSpec death,
        ParticleSpec spawnParticles, ParticleSpec aura,
        int affixCount, List<String> affixes,
        boolean nameplate, boolean baby, boolean silent, int clearance, List<String> tags,
        gg.resona.mob.body.BodySpec body, Gait move) {

    public MobDef {
        resist = Map.copyOf(resist);
        equipment = Map.copyOf(equipment);
        abilities = List.copyOf(abilities);
        lore = List.copyOf(lore);
        passengers = List.copyOf(passengers);
        affixes = List.copyOf(affixes);
        tags = List.copyOf(tags);
    }

    /** Scale of the carrier entity: the drawn body keeps {@code scale}, the hit box may be cut smaller or larger. */
    public double carrierScale() {
        return body == null ? scale : scale * body.box();
    }

    public boolean isBoss() {
        return rank == MobRank.BOSS || rank == MobRank.WORLD_BOSS;
    }

    /** Resistance multiplier for an element (1 = unchanged). */
    public double resist(Element e) {
        return resist.getOrDefault(e, 1.0);
    }

    /** True when the definition overrides at least one sound (the entity is then silenced). */
    public boolean customSounds() {
        return ambient != null || hurt != null || death != null;
    }
}
