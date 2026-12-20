package gg.resona.item;

import gg.resona.profile.PlayerSession;
import org.bukkit.inventory.ItemStack;

/**
 * Which hotbar slot counts as the held weapon while the selection is parked elsewhere.
 *
 * <p>Resonance Stance (clazz module) parks the hotbar selection on an empty slot outside the skill
 * keys 1–5 so every number key reaches the server as a slot change — the client sends no packet for
 * re-selecting the already-selected slot, so with the selection on the weapon slot its own number
 * could never cast. The weapon itself never moves: it stays in the slot the player put it in, and
 * this holder records that slot so weapon readers (class family, equipment stats, off-hand shield
 * display) keep reading the weapon instead of the empty parked slot. A per-viewer equipment packet
 * shows the weapon in the hand meanwhile; nothing is created server-side.
 *
 * <p>Set on stance entry, cleared on stance exit (which also restores the selection to the weapon
 * slot). Main thread only, session-scoped, never persisted.
 */
public final class HeldWeapon {

    private static final PlayerSession.Attachment<HeldWeapon> KEY =
            new PlayerSession.Attachment<>("item.held_weapon", HeldWeapon.class);

    /** Hotbar index of the weapon while parked; -1 when the main hand is the weapon as usual. */
    private int slot = -1;

    private HeldWeapon() {
    }

    /** Records {@code weaponSlot} as the held weapon while the selection sits on a parked slot. */
    public static void park(PlayerSession s, int weaponSlot) {
        s.attachment(KEY, HeldWeapon::new).slot = weaponSlot;
    }

    /** Back to normal: the main hand is the held weapon. */
    public static void clear(PlayerSession s) {
        HeldWeapon h = s.attachment(KEY);
        if (h != null) h.slot = -1;
    }

    /** Whether the selection is parked and the weapon is read from its own slot. */
    public static boolean parked(PlayerSession s) {
        return slot(s) >= 0;
    }

    /** Weapon hotbar index while parked, or -1. */
    public static int slot(PlayerSession s) {
        if (s == null) return -1;
        HeldWeapon h = s.attachment(KEY);
        return h == null ? -1 : h.slot;
    }

    /** The held weapon stack: the parked weapon slot's item, else the main hand. May be empty. */
    public static ItemStack stack(PlayerSession s) {
        int slot = slot(s);
        return slot >= 0 ? s.player().getInventory().getItem(slot)
                : s.player().getInventory().getItemInMainHand();
    }
}
