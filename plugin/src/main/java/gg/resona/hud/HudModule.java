package gg.resona.hud;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;

/** HUD rendering: action bar, boss bars, sidebar. (Not yet implemented.) */
public final class HudModule implements RpgModule {

    @Override
    public String id() {
        return "hud";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
    }
}
