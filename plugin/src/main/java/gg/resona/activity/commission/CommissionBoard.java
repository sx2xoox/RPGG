package gg.resona.activity.commission;

import gg.resona.activity.Act;
import gg.resona.activity.ActivityConfig;
import gg.resona.activity.fx.Fx;
import gg.resona.core.text.Messages;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The commission board in the harbour square ({@code commissions.board} in {@code modules/activity.yml}): a 3D notice
 * board with a click box, standing while a player is within 48 blocks. Right-click opens the commissions tab.
 */
public final class CommissionBoard {

    public static final String OWNER = "board";
    private final Act act;
    private final List<Entity> parts = new ArrayList<>();

    public CommissionBoard(Act act) {
        this.act = act;
    }

    public @Nullable Location location() {
        ActivityConfig.BoardSpot b = act.config.board();
        if (b == null) return null;
        World w = b.world() == null || b.world().isBlank() ? act.plugin.mainWorld() : act.plugin.getServer().getWorld(b.world());
        if (w == null) return null;
        double y = b.y();
        if (Double.isNaN(y)) {
            int bx = (int) Math.floor(b.x()), bz = (int) Math.floor(b.z());
            if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return null;
            y = w.getHighestBlockYAt(bx, bz, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;
        }
        return new Location(w, b.x(), y, b.z(), b.yaw(), 0);
    }

    public void tick() {
        ActivityConfig.BoardSpot b = act.config.board();
        World w = b == null ? null : (b.world() == null || b.world().isBlank() ? act.plugin.mainWorld() : act.plugin.getServer().getWorld(b.world()));
        boolean near = false;
        if (w != null) {
            for (Player p : w.getPlayers()) {
                double dx = p.getX() - b.x(), dz = p.getZ() - b.z();
                if (dx * dx + dz * dz <= 48 * 48) {
                    near = true;
                    break;
                }
            }
        }
        boolean valid = !parts.isEmpty() && parts.stream().allMatch(Entity::isValid);
        if (near && !valid) {
            clear();
            Location at = location();
            if (at == null) return;
            parts.add(Fx.item(act.plugin, at.clone().add(0, 1.25, 0), Fx.model("activity/commission_board", Material.OAK_SIGN), 2.5f,
                    at.getYaw(), OWNER, null));
            parts.add(Fx.hitbox(at.clone(), 2.4f, 2.6f, OWNER));
            parts.add(Fx.text(at.clone().add(0, 3.0, 0), Messages.get("activity.commission.board_label"), 1.0f, OWNER));
        } else if (!near && valid) {
            clear();
        }
    }

    public void clear() {
        parts.forEach(Fx::remove);
        parts.clear();
    }
}
