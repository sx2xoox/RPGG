package gg.resona.tutorial.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillService;
import gg.resona.combat.CombatService;
import gg.resona.core.economy.WalletService;
import gg.resona.hud.HudService;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.profile.AttributeService;
import gg.resona.quest.QuestService;
import gg.resona.tutorial.model.Feature;
import gg.resona.ui.screen.ScreenService;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;

/** Optional services of other modules, looked up on use (a missing module = null). */
public final class Hooks {

    private final ResonaPlugin plugin;

    public Hooks(ResonaPlugin plugin) {
        this.plugin = plugin;
    }

    public ResonaPlugin plugin() {
        return plugin;
    }

    private <T> T find(Class<T> type) {
        return plugin.services().find(type).orElse(null);
    }

    public HudService hud() {
        return find(HudService.class);
    }

    public NpcService npcs() {
        return find(NpcService.class);
    }

    public DialogueService dialogues() {
        return find(DialogueService.class);
    }

    public ZoneService zones() {
        return find(ZoneService.class);
    }

    public WaystoneService waystones() {
        return find(WaystoneService.class);
    }

    public CombatService combat() {
        return find(CombatService.class);
    }

    public ClassService classes() {
        return find(ClassService.class);
    }

    public SkillService skills() {
        return find(SkillService.class);
    }

    public MobService mobs() {
        return find(MobService.class);
    }

    public ItemService items() {
        return find(ItemService.class);
    }

    public QuestService quests() {
        return find(QuestService.class);
    }

    public WalletService wallet() {
        return find(WalletService.class);
    }

    public AttributeService attributes() {
        return find(AttributeService.class);
    }

    public ScreenService screens() {
        return find(ScreenService.class);
    }

    public boolean has(Feature f) {
        return switch (f) {
            case NPC -> npcs() != null && dialogues() != null;
            case ZONE -> zones() != null;
            case WAYSTONE -> waystones() != null;
            case COMBAT -> combat() != null;
            case CLASS -> classes() != null && skills() != null;
            case MOB -> mobs() != null;
            case ITEM -> items() != null;
            case QUEST -> quests() != null;
        };
    }
}
