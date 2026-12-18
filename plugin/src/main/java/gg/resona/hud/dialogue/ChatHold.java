package gg.resona.hud.dialogue;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Iterator;

/**
 * Holds other players' chat for a player who is talking (docs/modules/hud_dialogue.md §10.1): vanilla chat is drawn
 * over the action bar and would cover the box. The line is rendered for that viewer, kept (at most
 * {@code chat-hold-max}, oldest dropped) and sent when the conversation ends. System messages are never held.
 */
final class ChatHold implements Listener {

    private final HudDialogueService service;

    ChatHold(HudDialogueService service) {
        this.service = service;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        HudDialogueService svc = service;
        int max = svc.config().chatHoldMax;
        if (max <= 0) return;
        for (Iterator<Audience> it = e.viewers().iterator(); it.hasNext(); ) {
            Audience a = it.next();
            if (!(a instanceof Player viewer) || viewer.equals(e.getPlayer())) continue;
            DialogueSession s = svc.session(viewer);
            if (s == null || !s.holdChat) continue;
            Component line;
            try {
                line = e.renderer().render(e.getPlayer(), e.getPlayer().displayName(), e.message(), viewer);
            } catch (RuntimeException ex) {
                continue;
            }
            it.remove();
            s.heldChat.add(line);
            if (s.heldCount.incrementAndGet() > max && s.heldChat.poll() != null) {
                s.heldCount.decrementAndGet();
                s.dropped.incrementAndGet();
            }
        }
    }

    /** Sends the held lines (main thread, when the box closes). */
    static void flush(Player p, DialogueSession s) {
        int dropped = s.dropped.getAndSet(0);
        if (dropped > 0) Messages.send(p, "hud.dialogue.chat_skipped", Text.ph("count", dropped));
        Component c;
        while ((c = s.heldChat.poll()) != null) {
            s.heldCount.decrementAndGet();
            p.sendMessage(c);
        }
    }
}
