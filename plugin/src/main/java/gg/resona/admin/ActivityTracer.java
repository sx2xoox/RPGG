package gg.resona.admin;

import gg.resona.core.debug.DebugFlags;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Set;
import java.util.UUID;

/**
 * {@code activity} debug flag: echoes every {@link RpgActivityEvent} (the hook quests, achievements, codex and
 * seasons listen to) to the admins subscribed to the flag. Costs nothing while nobody is subscribed.
 */
public final class ActivityTracer implements Listener {

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        Set<UUID> subs = DebugFlags.subscribers(AdminModule.FLAG_ACTIVITY);
        if (subs.isEmpty()) return;
        Component line = Messages.get("admin.debug.activity", Text.ph("player", e.player().getName()),
                Text.ph("activity", e.activity().name().toLowerCase(java.util.Locale.ROOT)), Text.ph("key", e.key()),
                Text.ph("amount", e.amount()), Text.ph("context", e.context().isEmpty() ? "" : e.context().toString()));
        for (UUID u : subs) {
            if (u.equals(DebugFlags.CONSOLE)) {
                Bukkit.getConsoleSender().sendMessage(line);
            } else {
                Player p = Bukkit.getPlayer(u);
                if (p != null) p.sendMessage(line);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        DebugFlags.unsubscribeAll(e.getPlayer().getUniqueId());
    }
}
