package gg.resona.clazz.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** A class skill went off: mana paid, cooldown started. Notification only. Main thread. */
public final class SkillCastEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final String skill;

    public SkillCastEvent(Player player, String skill) {
        this.player = player;
        this.skill = skill;
    }

    public Player player() {
        return player;
    }

    public String skill() {
        return skill;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
