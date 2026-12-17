package gg.resona.clazz.stance;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.util.Keys;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.SessionRegistry;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Melee swing cadence. Item attributes are stripped by the item module, so every weapon would swing at the
 * player default of 4 per second and melee would out-damage bows and staves several times over. While a
 * melee class weapon is held this adds a transient base modifier so a full charge takes the family's
 * {@code swing} seconds (attack speed stats and haste still multiply on top). Checked every 5 ticks per
 * online player and on hotbar changes; the modifier only changes when the held family does.
 */
public final class SwingController implements Listener {

    private static final NamespacedKey KEY = Keys.of("clazz_swing");
    private static final double EPS = 1e-6;

    private final org.bukkit.plugin.Plugin plugin;
    private final ClassService classes;
    private final SessionRegistry sessions;
    /** Player → applied modifier amount (absent = none). */
    private final Map<UUID, Double> applied = new HashMap<>();
    private int counter;

    public SwingController(org.bukkit.plugin.Plugin plugin, ClassService classes, SessionRegistry sessions) {
        this.plugin = plugin;
        this.classes = classes;
        this.sessions = sessions;
    }

    /** Desired attacks per second for a held family (NaN = vanilla). Pure. */
    public static double attacksPerSecond(WeaponFamily f) {
        if (f == null || f.basic() != WeaponFamily.BasicAttack.MELEE || !(f.swing() > 0)) return Double.NaN;
        return 1.0 / f.swing();
    }

    public void tick() {
        if (++counter % 5 != 0) return;
        for (PlayerSession s : sessions.all()) update(s);
    }

    public void update(PlayerSession s) {
        Player p = s.player();
        if (!p.isOnline()) return;
        WeaponFamily f = s.hasCharacter() && !s.isLoading() ? classes.heldFamily(s) : null;
        double aps = attacksPerSecond(f);
        AttributeInstance inst = p.getAttribute(Attribute.ATTACK_SPEED);
        if (inst == null) return;
        Double current = applied.get(p.getUniqueId());
        if (Double.isNaN(aps)) {
            if (current != null) {
                inst.removeModifier(KEY);
                applied.remove(p.getUniqueId());
            }
            return;
        }
        double amount = aps - inst.getBaseValue();
        if (current != null && Math.abs(current - amount) < EPS && inst.getModifier(KEY) != null) return;
        inst.removeModifier(KEY);
        inst.addTransientModifier(new AttributeModifier(KEY, amount, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        applied.put(p.getUniqueId(), amount);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        // the new slot is selected after the event; look one tick later
        Bukkit.getScheduler().runTask(plugin, () -> {
            PlayerSession s = sessions.get(p);
            if (s != null) update(s);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        AttributeInstance inst = e.getPlayer().getAttribute(Attribute.ATTACK_SPEED);
        if (inst != null) inst.removeModifier(KEY);
        applied.remove(e.getPlayer().getUniqueId());
    }

    /** Module disable: remove every modifier. */
    public void clear() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            AttributeInstance inst = p.getAttribute(Attribute.ATTACK_SPEED);
            if (inst != null) inst.removeModifier(KEY);
        }
        applied.clear();
    }
}
