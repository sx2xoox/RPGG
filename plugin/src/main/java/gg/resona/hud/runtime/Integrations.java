package gg.resona.hud.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.combat.CombatService;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.zone.ZoneService;

/**
 * Services of modules the HUD reads. The HUD enables before them (module order), so they are looked up once the
 * server has finished enabling ({@link #bind}); each may stay null when its module is disabled by config, and every
 * HUD part that needs one simply does not show.
 */
final class Integrations {

    CombatService combat;
    SkillService skills;
    ClassService classes;
    ZoneService zones;
    MobService mobs;
    ItemService items;
    boolean bound;

    void bind(ResonaPlugin plugin) {
        var s = plugin.services();
        combat = s.find(CombatService.class).orElse(null);
        skills = s.find(SkillService.class).orElse(null);
        classes = s.find(ClassService.class).orElse(null);
        zones = s.find(ZoneService.class).orElse(null);
        mobs = s.find(MobService.class).orElse(null);
        items = s.find(ItemService.class).orElse(null);
        bound = true;
    }

    void clear() {
        combat = null;
        skills = null;
        classes = null;
        zones = null;
        mobs = null;
        items = null;
        bound = false;
    }
}
