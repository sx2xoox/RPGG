package gg.resona.dungeon;

import gg.resona.dungeon.api.RiftPartyHook;
import gg.resona.dungeon.api.RiftRunView;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.logic.RiftSeason;
import gg.resona.dungeon.run.RiftManager;
import gg.resona.profile.PlayerSession;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Rift (procedural dungeon) API, published through {@code plugin.services()}. Main thread.
 *
 * <p>Other modules react to clears through {@code RpgActivityEvent} {@code DUNGEON_CLEAR} (key = theme id,
 * amount = tier, context {@code time_seconds}, {@code party_size}, {@code timed}, {@code tier}, {@code rift}).
 */
public final class RiftService {

    private final RiftManager mgr;

    RiftService(RiftManager mgr) {
        this.mgr = mgr;
    }

    /**
     * Replaces the party lookup used by the gate. Without one the social module's {@code PartyService} is used when
     * present (party members, leader opens), else everyone enters alone. Pass null to restore the default.
     */
    public void partyHook(@Nullable RiftPartyHook hook) {
        mgr.partyHook(hook);
    }

    /** The run the player belongs to (preparing, running or finishing). */
    public Optional<RiftRunView> run(Player player) {
        return mgr.view(player);
    }

    public boolean inRift(Player player) {
        return mgr.busy(player);
    }

    public List<RiftRunView> runs() {
        return mgr.views();
    }

    /** Highest tier the character may open. */
    public int keystone(PlayerSession session) {
        return mgr.keystone(session);
    }

    public RiftSeason season() {
        return mgr.season();
    }

    /** This week's modifier ids. */
    public List<String> weeklyModifiers() {
        return mgr.weeklyModifiers();
    }

    /** Opens the gate menu for the player (party and tier selection). */
    public void openGate(Player player) {
        mgr.openGate(player);
    }

    /**
     * Opens a rift directly, bypassing the menu (still checks keystone, party leadership and gate distance).
     *
     * @param themeId theme id, or null for a random theme
     */
    public boolean open(Player opener, @Nullable String themeId, int tier) {
        return mgr.open(opener, themeId, tier, false) == RiftManager.OpenResult.OPENED;
    }

    public List<String> themes() {
        List<String> out = new ArrayList<>();
        for (ThemeDef t : mgr.themes()) out.add(t.id());
        return out;
    }

    public List<String> modifiers() {
        List<String> out = new ArrayList<>();
        for (ModifierDef m : mgr.modifierDefs().values()) out.add(m.id());
        return out;
    }
}
