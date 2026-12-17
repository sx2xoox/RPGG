package gg.resona.admin;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;

/** Admin, debug and validation commands. (Not yet implemented.) */
public final class AdminModule implements RpgModule {

    @Override
    public String id() {
        return "admin";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
    }
}
