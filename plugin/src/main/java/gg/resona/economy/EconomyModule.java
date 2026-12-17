package gg.resona.economy;

import gg.resona.ResonaPlugin;
import gg.resona.core.module.RpgModule;

/** Wallet, vendors, bank, mail, market. (Not yet implemented.) */
public final class EconomyModule implements RpgModule {

    @Override
    public String id() {
        return "economy";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
    }
}
