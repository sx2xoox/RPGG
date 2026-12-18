package gg.resona.mob.hook;

import gg.resona.mob.MobView;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;

import java.util.random.RandomGenerator;

/**
 * Lets another module (adventure: monster variants, docs/modules/diversity_world.md §5) replace a naturally spawned
 * mob with a variant definition. Called on the main thread by the spawn director only (never for admin, rift, boss or
 * event spawns), once per spawn attempt, after the weighted pick.
 */
public interface VariantHook {

    /**
     * @param base  the definition the group picked
     * @param group the spawn group
     * @param rng   the director's random source
     * @return the definition to spawn instead, or {@code base} (null is treated as {@code base})
     */
    MobDef substitute(MobDef base, SpawnGroupDef group, RandomGenerator rng);

    /** Called after a substituted mob entered the world (glow, vanilla sub-variant, announcement). */
    default void spawned(MobView mob, MobDef base) {
    }
}
