package gg.resona.profession.menu;

import gg.resona.ResonaPlugin;
import gg.resona.core.economy.WalletService;
import gg.resona.item.ItemService;
import gg.resona.profession.ContentView;
import gg.resona.profession.ProfessionConfig;
import gg.resona.profession.buff.BuffController;
import gg.resona.profession.craft.CraftController;
import gg.resona.profession.progress.Progress;

import java.util.function.Supplier;

/** Everything the profession menus need. */
public record MenuContext(ResonaPlugin plugin, ItemService items, Progress progress, CraftController craft, BuffController buffs,
                          WalletService wallet, Supplier<ContentView> view, Supplier<ProfessionConfig> config, OpenMenus open) {
}
