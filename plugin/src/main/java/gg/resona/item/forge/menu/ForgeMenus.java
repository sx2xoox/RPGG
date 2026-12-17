package gg.resona.item.forge.menu;

import gg.resona.item.forge.ForgeService;
import gg.resona.item.forge.ForgeTab;
import gg.resona.item.forge.Selection;
import gg.resona.ui.menu.Menu;
import org.bukkit.entity.Player;

/** Factory of the four forge stations (6-row menus sharing the {@code menu.bg.forge_*} frame). */
public final class ForgeMenus {
    private ForgeMenus() {
    }

    /** Implemented by every forge menu: lets the service find and refresh open stations. */
    public interface Marker {
        void refreshView();
    }

    public static Menu create(ForgeTab tab, Player player, ForgeService forge, Runnable back, Selection preselect) {
        return switch (tab) {
            case ENHANCE -> new EnhanceMenu(player, forge, back, preselect);
            case GEMS -> new GemMenu(player, forge, back, preselect);
            case REFORGE -> new ReforgeMenu(player, forge, back, preselect);
            case SALVAGE -> new SalvageMenu(player, forge, back, preselect);
        };
    }
}
