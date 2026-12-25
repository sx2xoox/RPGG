package gg.resona.hud.runtime;

import gg.resona.hud.render.BossView;
import gg.resona.mob.hook.BossBarHook;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The mob module's boss presentation hook: boss state goes into each viewer's HUD (boss name plate and health bar
 * on the second top line) instead of a vanilla boss bar. The mob module calls {@link #update} only when a boss's
 * presentation changed, with the complete viewer set.
 */
final class HudBossBars implements BossBarHook {

    private final HudRuntime runtime;
    private final Map<UUID, Set<UUID>> viewers = new HashMap<>();

    HudBossBars(HudRuntime runtime) {
        this.runtime = runtime;
    }

    @Override
    public void update(BossState state, Collection<Player> players) {
        double max = state.maxHealth();
        BossView view = new BossView(state.boss(), state.mobId(), state.name(), state.level(), state.fraction(),
                max > 0 ? Math.clamp(state.shield() / max, 0, 1) : 0, state.phase(), state.phaseMarks(),
                state.enraged(), state.invulnerable(), state.enrageAtMillis());
        Set<UUID> now = new HashSet<>(players.size() * 2);
        for (Player p : players) {
            now.add(p.getUniqueId());
            runtime.bossUpdate(p.getUniqueId(), view);
        }
        Set<UUID> before = viewers.put(state.boss(), now);
        if (before != null) {
            for (UUID v : before) if (!now.contains(v)) runtime.bossRemove(v, state.boss());
        }
    }

    @Override
    public void remove(UUID boss) {
        Set<UUID> before = viewers.remove(boss);
        if (before == null) return;
        for (UUID v : before) runtime.bossRemove(v, boss);
    }

    @Override
    public void clear() {
        for (Map.Entry<UUID, Set<UUID>> e : viewers.entrySet()) {
            for (UUID v : e.getValue()) runtime.bossRemove(v, e.getKey());
        }
        viewers.clear();
    }

    /** A viewer left the server. */
    void forget(UUID viewer) {
        Iterator<Map.Entry<UUID, Set<UUID>>> it = viewers.entrySet().iterator();
        while (it.hasNext()) {
            Set<UUID> set = it.next().getValue();
            set.remove(viewer);
        }
    }

    int bosses() {
        return viewers.size();
    }
}
