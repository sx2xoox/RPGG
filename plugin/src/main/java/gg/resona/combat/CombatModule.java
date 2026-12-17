package gg.resona.combat;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;

/** Damage engine, status effects, death, indicators. (Not yet implemented.) */
public final class CombatModule implements RpgModule {

    @Override
    public String id() {
        return "combat";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
    }
}
