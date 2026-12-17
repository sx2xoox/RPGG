package gg.resona.clazz.select;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.text.Messages;
import gg.resona.item.model.WeaponType;
import gg.resona.profile.AccountReadyEvent;
import gg.resona.profile.CharacterSummary;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Character selection: keeps players without a character in a quiet limbo (invisible, held near the
 * limbo point, no chat), shows the selection menu and drives the creation and deletion screens.
 * Main thread only except {@link #inLimbo} (read by the async chat listener).
 */
public final class SelectController implements Listener {

    /** What the player is looking at while in limbo. */
    enum Screen { MENU, SCREEN, LOADING }

    /** Per-player selection state. */
    static final class Flow {
        List<CharacterSummary> characters = List.of();
        int selected = -1;
        Screen screen = Screen.MENU;
        /** Incremented whenever the selection menu is (re)opened or the flow ends. */
        int token;
        long lastChatWarn;
    }

    private final ResonaPlugin plugin;
    private final ClassService classes;
    private final Set<UUID> limbo = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Flow> flows = new HashMap<>();
    /** Weapon chosen at creation, consumed by the starting kit. */
    private final Map<UUID, WeaponType> pendingWeapon = new HashMap<>();
    private final CharacterScreens screens;
    private double radius;

    public SelectController(ResonaPlugin plugin, ClassService classes, double radius) {
        this.plugin = plugin;
        this.classes = classes;
        this.radius = radius;
        this.screens = new CharacterScreens(this);
        plugin.commands().register(SelectCommand.node(classes), "RESONA 캐릭터 선택으로 보내기 (관리자)", "rselect");
    }

    public void configure(double radius) {
        this.radius = radius;
    }

    public boolean inLimbo(UUID id) {
        return limbo.contains(id);
    }

    Flow flow(Player p) {
        return flows.computeIfAbsent(p.getUniqueId(), k -> new Flow());
    }

    ResonaPlugin plugin() {
        return plugin;
    }

    ClassService classes() {
        return classes;
    }

    /** Weapon picked during creation for this player (removed when read). */
    public WeaponType takePendingWeapon(UUID id) {
        return pendingWeapon.remove(id);
    }

    void pendingWeapon(UUID id, WeaponType type) {
        if (type == null) pendingWeapon.remove(id);
        else pendingWeapon.put(id, type);
    }

    // ------------------------------------------------------------------ entering / leaving limbo

    @EventHandler(priority = EventPriority.NORMAL)
    public void onAccountReady(AccountReadyEvent e) {
        if (!e.needsCharacter()) return;
        adopt(e.session().player(), e.characters());
    }

    /** Puts a character-less player into limbo and shows the selection menu. */
    public void adopt(Player p, List<CharacterSummary> characters) {
        if (!p.isOnline()) return;
        limbo.add(p.getUniqueId());
        p.setInvisible(true);
        p.setCollidable(false);
        Flow f = flow(p);
        f.characters = List.copyOf(characters);
        f.selected = defaultSelection(f.characters);
        f.screen = Screen.MENU;
        f.token++;
        // after the limbo teleport settles
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && inLimbo(p.getUniqueId()) && flow(p).screen == Screen.MENU) openMenu(p);
        }, 5L);
    }

    private static int defaultSelection(List<CharacterSummary> list) {
        CharacterSummary best = null;
        for (CharacterSummary c : list) if (best == null || c.lastPlayed() > best.lastPlayed()) best = c;
        return best == null ? -1 : best.slot();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLoad(CharacterLoadEvent e) {
        Player p = e.session().player();
        if (!limbo.remove(p.getUniqueId())) return;
        Flow f = flows.remove(p.getUniqueId());
        if (f != null) f.token++;
        p.setInvisible(false);
        p.setCollidable(true);
        screens.close(p);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        limbo.remove(id);
        flows.remove(id);
        pendingWeapon.remove(id);
    }

    // ------------------------------------------------------------------ screens

    /** Opens (or re-opens) the selection menu. */
    public void openMenu(Player p) {
        if (!inLimbo(p.getUniqueId())) return;
        Flow f = flow(p);
        f.screen = Screen.MENU;
        f.token++;
        new CharacterSelectScreen(p, this, f).show();
    }

    /** Re-reads the character list, then reopens the menu. */
    void refreshAndOpen(Player p) {
        Flow f = flow(p);
        f.screen = Screen.LOADING;
        plugin.profiles().listCharacters(p, list -> {
            if (!inLimbo(p.getUniqueId())) return;
            f.characters = List.copyOf(list);
            if (list.stream().noneMatch(c -> c.slot() == f.selected)) f.selected = defaultSelection(f.characters);
            openMenu(p);
        });
    }

    /**
     * The selection screen was closed by the player (Escape) or by the server (teleport...): there is
     * nothing behind it, so it comes back unless a creation/deletion screen or loading took over.
     */
    void selectClosed(Player p) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline() || !inLimbo(p.getUniqueId())) return;
            Flow f = flow(p);
            if (f.screen != Screen.MENU) return;
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof CharacterSelectScreen) return;
            openMenu(p);
        }, 2L);
    }

    void startCreation(Player p, int slot) {
        screens.list(p, slot, 0);
    }

    void startDeletion(Player p, CharacterSummary c) {
        screens.deleteConfirm(p, c);
    }

    void play(Player p, int slot) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null || s.isLoading()) return;
        Flow f = flow(p);
        f.screen = Screen.LOADING;
        screens.close(p);
        Messages.send(p, "clazz.select.loading");
        plugin.profiles().selectCharacter(p, slot, ok -> {
            if (!ok && p.isOnline()) {
                Messages.send(p, "clazz.select.load_failed");
                limbo.add(p.getUniqueId());
                p.setInvisible(true);
                refreshAndOpen(p);
            }
        });
    }

    void create(Player p, int slot, String classId, WeaponType weapon) {
        PlayerSession s = plugin.sessions().get(p);
        if (s == null || s.isLoading()) return;
        Flow f = flow(p);
        f.screen = Screen.LOADING;
        pendingWeapon(p.getUniqueId(), weapon);
        Messages.send(p, "clazz.select.creating");
        plugin.profiles().createCharacter(p, slot, classId, rec -> {
            if (rec == null && p.isOnline()) {
                pendingWeapon.remove(p.getUniqueId());
                Messages.send(p, "clazz.select.create_failed");
                refreshAndOpen(p);
            }
        });
    }

    // ------------------------------------------------------------------ limbo rules

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!inLimbo(e.getPlayer().getUniqueId()) || !e.hasChangedPosition()) return;
        Location home = plugin.limboLocation();
        Location to = e.getTo();
        if (!to.getWorld().equals(home.getWorld()) || to.distanceSquared(home) > radius * radius) {
            Location back = home.clone();
            back.setYaw(to.getYaw());
            back.setPitch(to.getPitch());
            e.setTo(back);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        if (!inLimbo(p.getUniqueId())) return;
        e.setCancelled(true);
        plugin.sync(() -> {
            Flow f = flows.get(p.getUniqueId());
            long now = System.currentTimeMillis();
            if (f != null && now - f.lastChatWarn > 5000) {
                f.lastChatWarn = now;
                Messages.send(p, "clazz.select.no_chat");
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        if (inLimbo(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (inLimbo(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (inLimbo(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (inLimbo(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && inLimbo(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && inLimbo(p.getUniqueId())) e.setCancelled(true);
    }

    /** Restores visibility of everyone still in limbo (module disable). */
    public void shutdown() {
        for (UUID id : Set.copyOf(limbo)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            screens.close(p);
            p.setInvisible(false);
            p.setCollidable(true);
        }
        flows.clear();
    }
}
