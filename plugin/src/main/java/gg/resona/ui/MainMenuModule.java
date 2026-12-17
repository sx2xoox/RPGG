package gg.resona.ui;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;

/** Main menu, character sheet, settings. (Not yet implemented.) */
public final class MainMenuModule implements RpgModule {

    @Override
    public String id() {
        return "ui";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
    }
}
