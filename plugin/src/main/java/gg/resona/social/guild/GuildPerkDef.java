package gg.resona.social.guild;

import gg.resona.stat.Stat;

import java.util.Map;

/**
 * A guild level perk ({@code content/guild_perks/*.yml}): from {@code level} on, every member gets {@code stats},
 * the guild gets {@code bankTabs} extra bank tabs and {@code memberSlots} extra member slots.
 */
public record GuildPerkDef(String id, String name, String description, String icon, int level, Map<Stat, Double> stats,
                           int bankTabs, int memberSlots) {
}
