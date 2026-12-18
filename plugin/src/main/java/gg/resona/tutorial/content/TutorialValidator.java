package gg.resona.tutorial.content;

import gg.resona.ResonaPlugin;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.text.Messages;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.npc.NpcService;
import gg.resona.quest.QuestService;
import gg.resona.tutorial.TutorialConfig;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.model.TipTrigger;
import gg.resona.tutorial.model.TourStop;
import gg.resona.tutorial.runtime.TutorialArt;
import gg.resona.zone.WaystoneService;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Cross references of the tutorial content and {@code modules/tutorial.yml}: stop NPCs and waystones, the guide, the
 * main quest, the dodge mob and its ability, reward items, icon models and intro scene texts. A reference into a
 * module that is not running is not checked (the plan leaves those objectives out).
 */
public final class TutorialValidator {

    private TutorialValidator() {
    }

    public static void validate(ResonaPlugin plugin, TutorialConfig cfg, Map<String, TourStop> stops, Map<String, TipDef> tips,
                                ContentIssues issues) {
        NpcService npcs = plugin.services().find(NpcService.class).orElse(null);
        WaystoneService waystones = plugin.services().find(WaystoneService.class).orElse(null);
        QuestService quests = plugin.services().find(QuestService.class).orElse(null);
        MobService mobs = plugin.services().find(MobService.class).orElse(null);
        ItemService items = plugin.services().find(ItemService.class).orElse(null);

        for (TourStop s : stops.values()) {
            String where = "tutorial_stops:" + s.id();
            if (s.kind() == ObjectiveKind.TALK && npcs != null && npcs.npc(s.target()).isEmpty()) {
                issues.error(where, "unknown npc '" + s.target() + "'");
            }
            if (s.kind() == ObjectiveKind.WAYSTONE && waystones != null && waystones.waystone(s.target()).isEmpty()) {
                issues.error(where, "unknown waystone '" + s.target() + "'");
            }
            if (s.icon() != null && !TutorialArt.has(s.icon())) issues.warn(where, "item model '" + s.icon() + "' is not in the pack");
        }
        long distinct = stops.values().stream().map(s -> s.kind() + ":" + s.target()).distinct().count();
        if (distinct != stops.size()) issues.error("tutorial_stops", "two stops name the same npc or waystone");

        Set<TipTrigger> covered = EnumSet.noneOf(TipTrigger.class);
        for (TipDef t : tips.values()) {
            covered.add(t.trigger());
            if (t.icon() != null && !TutorialArt.has(t.icon())) issues.warn("tutorial_tips:" + t.id(), "item model '" + t.icon() + "' is not in the pack");
        }
        for (TipTrigger t : TipTrigger.values()) {
            if (!covered.contains(t)) issues.warn("tutorial_tips", "no tip for trigger " + t.name().toLowerCase(java.util.Locale.ROOT));
        }

        String cfgWhere = "tutorial:modules/tutorial.yml";
        if (npcs != null && npcs.npc(cfg.guideNpc()).isEmpty()) issues.error(cfgWhere, "guide-npc '" + cfg.guideNpc() + "' is not an npc");
        if (quests != null && cfg.quest().main() != null && quests.quest(cfg.quest().main()).isEmpty()) {
            issues.error(cfgWhere, "quest.main '" + cfg.quest().main() + "' is not a quest");
        }
        TutorialConfig.Dodge dodge = cfg.training().dodge();
        if (mobs != null && dodge.count() > 0) {
            var def = mobs.def(dodge.mob()).orElse(null);
            if (def == null) issues.error(cfgWhere, "training.dodge.mob '" + dodge.mob() + "' is not a mob");
            else if (def.abilities().stream().noneMatch(a -> a.id().equals(dodge.ability()))) {
                issues.error(cfgWhere, "training.dodge.ability '" + dodge.ability() + "' is not an ability of " + dodge.mob());
            }
        }
        if (items != null) {
            TutorialConfig.Rewards r = cfg.rewards();
            if (cfg.equip() && (r.equipItem() == null || items.def(r.equipItem()).isEmpty())) issues.error(cfgWhere, "rewards.equip.item '" + r.equipItem() + "' is not an item");
            for (TutorialConfig.ItemGrant g : r.completeItems()) {
                if (items.def(g.item()).isEmpty()) issues.error(cfgWhere, "rewards.complete.items '" + g.item() + "' is not an item");
            }
        }
        for (TutorialConfig.Scene sc : cfg.intro().scenes()) {
            if (!Messages.has("tutorial.intro." + sc.id() + ".title")) {
                issues.error(cfgWhere, "intro scene '" + sc.id() + "' has no tutorial.intro." + sc.id() + ".title text");
            }
        }
    }
}
