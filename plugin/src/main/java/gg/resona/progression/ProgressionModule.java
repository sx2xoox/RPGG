package gg.resona.progression;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;

/** Paragon, codex, achievements, titles, reputation, season. (Not yet implemented.) */
public final class ProgressionModule implements RpgModule {

    @Override
    public String id() {
        return "progression";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
    }
}
