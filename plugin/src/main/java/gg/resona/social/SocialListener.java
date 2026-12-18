package gg.resona.social;

import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.profile.AccountReadyEvent;
import gg.resona.social.chat.ChatChannel;
import gg.resona.social.party.PartyHud;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Bukkit and RESONA events of the social module. */
final class SocialListener implements Listener {

    private final Social social;
    private final PartyHud hud;

    SocialListener(Social social, PartyHud hud) {
        this.social = social;
        this.hud = hud;
    }

    // ------------------------------------------------------------------ sessions

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAccountReady(AccountReadyEvent e) {
        Player p = e.session().player();
        if (p == null || !p.isOnline()) return;
        social.friends().joined(p);
        social.chat().refresh(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        social.parties().onJoin(e.getPlayer());
        social.chat().refresh(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        if (p == null) return;
        social.guilds().characterLoaded(p, e.session());
        hud.characterLoaded(p);
        social.chat().refresh(p);
        social.parties().party(p).ifPresent(party -> social.parties().refresh(party));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCharacterUnload(CharacterUnloadEvent e) {
        Player p = e.session().player();
        if (p == null) return;
        social.trades().interrupt(p, "social.trade.cancelled_left");
        social.guilds().characterUnloaded(p, e.session());
        social.chat().refresh(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        social.trades().quit(p);
        social.parties().onQuit(p);
        hud.quit(p);
        social.friends().quit(p);
        social.chat().forget(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevelUp(LevelUpEvent e) {
        Player p = e.session().player();
        if (p == null) return;
        social.guilds().touch(p);
        social.chat().refresh(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        social.guilds().activity(e);
    }

    // ------------------------------------------------------------------ chat

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        ChatService chat = social.chat();
        String raw = PlainTextComponentSerializer.plainText().serialize(e.message());
        ChatChannel ch = chat.shortcut(raw);
        String text = raw;
        if (ch != null) text = chat.stripShortcut(raw, ch);
        else ch = chat.channel(p);
        List<Player> candidates = new ArrayList<>();
        for (Audience a : e.viewers()) if (a instanceof Player v) candidates.add(v);
        ChatService.Delivery d = chat.prepare(p, ch, text, candidates, false);
        if (d == null) {
            e.setCancelled(true);
            return;
        }
        Set<Player> keep = new HashSet<>(d.viewers());
        boolean console = social.ctx().config().chat().consoleLog();
        e.viewers().removeIf(a -> a instanceof Player v ? !keep.contains(v) : !(console && a instanceof ConsoleCommandSender));
        var line = d.line();
        e.renderer(ChatRenderer.viewerUnaware((source, name, message) -> line));
    }

    // ------------------------------------------------------------------ trade

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !e.getPlayer().isSneaking()) return;
        if (!(e.getRightClicked() instanceof Player target)) return;
        if (org.bukkit.Bukkit.getPlayer(target.getUniqueId()) != target) return;  // NPCs and fake players
        e.setCancelled(true);
        social.trades().interact(e.getPlayer(), target);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && social.trades().trading(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        social.trades().interrupt(e.getPlayer(), "social.trade.cancelled_combat");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (!social.trades().trading(e.getPlayer())) return;
        if (e.getFrom().getWorld() != e.getTo().getWorld() || e.getFrom().distanceSquared(e.getTo()) > 4 * 4) {
            social.trades().interrupt(e.getPlayer(), "social.trade.cancelled_far");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent e) {
        social.trades().interrupt(e.getPlayer(), "social.trade.cancelled_far");
        social.chat().refresh(e.getPlayer());
    }
}
