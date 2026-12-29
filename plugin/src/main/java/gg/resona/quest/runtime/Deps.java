package gg.resona.quest.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.core.economy.WalletService;
import gg.resona.hud.HudService;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.profession.ProfessionService;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import org.jetbrains.annotations.Nullable;

/**
 * Services of other modules, looked up on use (each is null when its module is disabled). Every caller handles
 * the null case: the quest module keeps working with whatever is installed.
 */
public final class Deps {

    private final ResonaPlugin plugin;

    public Deps(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    public ResonaPlugin plugin() {
        return plugin;
    }

    private <T> @Nullable T find(Class<T> type) {
        return plugin.services().find(type).orElse(null);
    }

    public @Nullable NpcService npcs() {
        return find(NpcService.class);
    }

    public @Nullable DialogueService dialogues() {
        return find(DialogueService.class);
    }

    public @Nullable HudService hud() {
        return find(HudService.class);
    }

    public @Nullable ItemService items() {
        return find(ItemService.class);
    }

    public @Nullable WalletService wallet() {
        return find(WalletService.class);
    }

    public @Nullable ZoneService zones() {
        return find(ZoneService.class);
    }

    public @Nullable WaystoneService waystones() {
        return find(WaystoneService.class);
    }

    public @Nullable ClassService classes() {
        return find(ClassService.class);
    }

    public @Nullable SkillService skills() {
        return find(SkillService.class);
    }

    public @Nullable ProfessionService professions() {
        return find(ProfessionService.class);
    }

    public @Nullable MobService mobs() {
        return find(MobService.class);
    }
}
