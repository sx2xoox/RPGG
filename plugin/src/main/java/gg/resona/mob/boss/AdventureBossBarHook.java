package gg.resona.mob.boss;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.mob.hook.BossBarHook;
import gg.resona.mob.model.BossSpec;
import gg.resona.mob.runtime.MobRuntime;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Default boss health display: one Adventure boss bar per boss, shown to exactly the players the manager passes.
 * The HUD module can replace it with a glyph bar through {@code MobService.bossBarHook}.
 */
public final class AdventureBossBarHook implements BossBarHook {

    private final MobRuntime rt;
    private final Map<UUID, Shown> bars = new HashMap<>();

    private static final class Shown {
        final BossBar bar;
        final Set<UUID> viewers = new HashSet<>();

        Shown(BossBar bar) {
            this.bar = bar;
        }
    }

    public AdventureBossBarHook(MobRuntime rt) {
        this.rt = rt;
    }

    @Override
    public void update(BossState state, Collection<Player> viewers) {
        Shown s = bars.get(state.boss());
        BossBar.Color color = BossBar.Color.RED;
        BossBar.Overlay overlay = BossBar.Overlay.PROGRESS;
        BossSpec spec = rt.mobs.find(state.mobId()).map(d -> d.boss()).orElse(null);
        if (spec != null) {
            color = spec.barColor();
            overlay = spec.barOverlay();
        }
        if (state.enraged()) color = BossBar.Color.RED;
        if (state.invulnerable()) color = BossBar.Color.BLUE;
        Component name = title(state);
        float progress = (float) Math.clamp(state.fraction(), 0, 1);
        if (s == null) {
            s = new Shown(BossBar.bossBar(name, progress, color, overlay));
            bars.put(state.boss(), s);
        } else {
            s.bar.name(name);
            s.bar.progress(progress);
            s.bar.color(color);
            s.bar.overlay(overlay);
        }
        Set<UUID> now = new HashSet<>();
        for (Player p : viewers) {
            now.add(p.getUniqueId());
            if (s.viewers.add(p.getUniqueId())) p.showBossBar(s.bar);
        }
        for (UUID id : s.viewers.toArray(new UUID[0])) {
            if (now.contains(id)) continue;
            s.viewers.remove(id);
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(s.bar);
        }
    }

    private static Component title(BossState s) {
        String key = s.invulnerable() ? "mob.boss.bar_invulnerable" : s.enraged() ? "mob.boss.bar_enraged" : "mob.boss.bar";
        String phase = s.phases() > 1 ? String.valueOf(s.phase() + 1) : "";
        return Messages.get(key, Text.ph("name", s.name()), Text.ph("level", s.level()),
                Text.ph("percent", Math.round(s.fraction() * 1000) / 10.0),
                Text.ph("phase", phase), Text.ph("phases", s.phases()));
    }

    @Override
    public void remove(UUID boss) {
        Shown s = bars.remove(boss);
        if (s == null) return;
        for (UUID id : s.viewers) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.hideBossBar(s.bar);
        }
    }

    @Override
    public void clear() {
        for (UUID id : bars.keySet().toArray(new UUID[0])) remove(id);
    }
}
