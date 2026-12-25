package gg.resona;

import gg.resona.core.module.RpgModule;

import java.util.List;

/**
 * Module enable order. A module may only use services of modules listed before it during
 * {@code enable}; at runtime (event handlers) any service may be looked up with
 * {@code plugin.services().find(...)}.
 */
final class Modules {
    private Modules() {
    }

    static List<RpgModule> create() {
        return List.of(
                new gg.resona.pack.PackModule(),
                new gg.resona.hud.HudModule(),
                new gg.resona.item.ItemModule(),
                new gg.resona.combat.CombatModule(),
                new gg.resona.mob.MobModule(),
                new gg.resona.zone.ZoneModule(),
                new gg.resona.clazz.ClassModule(),
                new gg.resona.economy.EconomyModule(),
                new gg.resona.npc.NpcModule(),
                new gg.resona.quest.QuestModule(),
                new gg.resona.profession.ProfessionModule(),
                new gg.resona.social.SocialModule(),
                new gg.resona.dungeon.DungeonModule(),
                new gg.resona.builds.BuildsModule(),
                new gg.resona.progression.ProgressionModule(),
                new gg.resona.adventure.AdventureModule(),
                new gg.resona.cosmetic.CosmeticModule(),
                new gg.resona.activity.ActivityModule(),
                new gg.resona.duel.DuelModule(),
                new gg.resona.finale.FinaleModule(),
                new gg.resona.tutorial.TutorialModule(),
                new gg.resona.ui.MainMenuModule(),
                new gg.resona.client.ClientModule(),
                new gg.resona.admin.AdminModule()
        );
    }
}
