package gg.resona.social;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;

/** Party, guild, chat, trade. (Not yet implemented.) */
public final class SocialModule implements RpgModule {

    @Override
    public String id() {
        return "social";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
    }
}
