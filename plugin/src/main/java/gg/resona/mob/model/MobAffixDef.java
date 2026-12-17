package gg.resona.mob.model;

import gg.resona.core.balance.Balance.MobRank;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Elite/champion affix ({@code content/mob_affixes/*.yml}).
 *
 * @param name     nameplate prefix ("광폭한")
 * @param color    palette name of the prefix
 * @param ranks    ranks that may roll it
 * @param weight   roll weight
 * @param params   mechanic parameters (defaults filled in)
 * @param excludes affix ids that cannot appear together with this one
 * @param aura     ambient particles while alive, or null
 */
public record MobAffixDef(String id, String name, AffixMechanic mechanic, String color, Set<MobRank> ranks, double weight,
                          Map<String, Double> params, List<String> excludes, ParticleSpec aura) {

    public MobAffixDef {
        ranks = Set.copyOf(ranks);
        params = Map.copyOf(params);
        excludes = List.copyOf(excludes);
    }

    public double param(String key) {
        Double v = params.get(key);
        return v != null ? v : mechanic.defaults().getOrDefault(key, 0.0);
    }
}
