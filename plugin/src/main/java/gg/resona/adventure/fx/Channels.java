package gg.resona.adventure.fx;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Short hold-still actions (harvesting a shard, digging a treasure). A channel breaks when the player moves more than
 * 1.5 blocks, takes damage, logs out or leaves the target's range. Progress shows on the action bar. Main thread.
 */
public final class Channels {

    public interface Done {
        void run(Player p);
    }

    private record Channel(String target, Location from, Location targetAt, double range, long start, long millis,
                           Component label, Done done) {
    }

    private final Map<UUID, Channel> running = new HashMap<>();

    /** False when the player is already channelling. */
    public boolean start(Player p, String target, Location targetAt, double range, long millis, Component label, Done done) {
        if (running.containsKey(p.getUniqueId())) return false;
        running.put(p.getUniqueId(), new Channel(target, p.getLocation(), targetAt.clone(), range, System.currentTimeMillis(),
                millis, label, done));
        return true;
    }

    public boolean busy(Player p) {
        return running.containsKey(p.getUniqueId());
    }

    /** Whether anyone is channelling {@code target}. */
    public boolean targeted(String target) {
        for (Channel c : running.values()) if (c.target.equals(target)) return true;
        return false;
    }

    public void cancel(Player p, boolean tell) {
        Channel c = running.remove(p.getUniqueId());
        if (c != null && tell && p.isOnline()) p.sendActionBar(Messages.get("adventure.channel.broken"));
    }

    /** Drops every channel on {@code target} (it vanished). */
    public void cancelTarget(String target) {
        running.values().removeIf(c -> c.target.equals(target));
    }

    public void clear() {
        running.clear();
    }

    /** Every few ticks. */
    public void tick(long now) {
        for (Iterator<Map.Entry<UUID, Channel>> it = running.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Channel c = e.getValue();
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null || p.isDead() || p.getWorld() != c.from.getWorld()
                    || p.getLocation().distanceSquared(c.from) > 1.5 * 1.5
                    || p.getLocation().distanceSquared(c.targetAt) > c.range * c.range) {
                it.remove();
                if (p != null && p.isOnline()) p.sendActionBar(Messages.get("adventure.channel.broken"));
                continue;
            }
            double f = (now - c.start) / (double) c.millis;
            if (f >= 1) {
                it.remove();
                p.sendActionBar(Component.empty());
                c.done.run(p);
                continue;
            }
            p.sendActionBar(Messages.get("adventure.channel.progress", Text.ph("label", c.label), Text.ph("bar", bar(f))));
        }
    }

    static Component bar(double f) {
        int n = 14;
        int filled = (int) Math.round(Math.clamp(f, 0, 1) * n);
        return Text.mm("<c:secondary>" + "|".repeat(filled) + "</c:secondary><c:dark>" + "|".repeat(n - filled) + "</c:dark>");
    }
}
