package gg.resona.profession.craft;

import gg.resona.ResonaPlugin;
import gg.resona.profession.ContentView;
import gg.resona.profession.ProfessionConfig;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Station blocks (anvil, brewing stand, campfire ...) inside the configured zone types open the profession's
 * crafting menu instead of their vanilla screen.
 */
public final class StationListener implements Listener {

    public interface Opener {
        void open(Player player, Profession profession, Location station);
    }

    private final ResonaPlugin plugin;
    private final Supplier<ProfessionConfig> config;
    private final Supplier<ContentView> view;
    private final ZoneService zones;
    private final Opener opener;
    private final Map<UUID, Long> last = new HashMap<>();

    public StationListener(ResonaPlugin plugin, Supplier<ProfessionConfig> config, Supplier<ContentView> view, ZoneService zones, Opener opener) {
        this.plugin = plugin;
        this.config = config;
        this.view = view;
        this.zones = zones;
        this.opener = opener;
    }

    /** The profession whose station {@code b} is, when it works at its location; else null. */
    public Profession stationAt(Block b) {
        Profession p = professionOf(b.getType());
        if (p == null || !zones.isRpgWorld(b.getWorld())) return null;
        ZoneDef z = zones.zoneAt(b.getLocation().add(0.5, 0.5, 0.5));
        if (z == null || !config.get().craft().zoneTypes().contains(z.type())) return null;
        return p;
    }

    private Profession professionOf(Material m) {
        ContentView v = view.get();
        for (Profession p : Profession.VALUES) {
            if (!p.crafting()) continue;
            ProfessionDef d = v.profession(p);
            if (d != null && d.stations().contains(m)) return p;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        if (gg.resona.hud.dialogue.HudDialogues.talking(e.getPlayer())) return; // the HUD dialogue box takes clicks
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        Profession p = stationAt(b);
        if (p == null) return;
        Player player = e.getPlayer();
        if (player.isSneaking() && player.hasPermission("resona.zone.bypass") && player.getGameMode() == org.bukkit.GameMode.CREATIVE) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        long now = System.currentTimeMillis();
        Long prev = last.put(player.getUniqueId(), now);
        if (prev != null && now - prev < 300) return;
        if (plugin.sessions().active(player) == null) return;
        opener.open(player, p, b.getLocation());
    }

    public void forget(UUID player) {
        last.remove(player);
    }
}
