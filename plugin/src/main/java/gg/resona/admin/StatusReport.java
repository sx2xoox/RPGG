package gg.resona.admin;

import gg.resona.ResonaPlugin;
import gg.resona.core.perf.TaskTimings;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.dungeon.RiftService;
import gg.resona.mob.MobService;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lines of {@code /rpgadmin status}. Main thread. */
public final class StatusReport {

    private StatusReport() {
    }

    /** Palette for a TPS value. */
    static String tpsPalette(double tps) {
        if (tps >= 19.5) return "success";
        if (tps >= 17) return "warning";
        return "error";
    }

    /** Palette for an average tick time in milliseconds. */
    static String msptPalette(double mspt) {
        if (mspt <= 40) return "success";
        if (mspt <= 50) return "warning";
        return "error";
    }

    static String colored(String palette, String text) {
        return "<c:" + palette + ">" + Text.escape(text) + "</c:" + palette + ">";
    }

    public static List<Component> lines(ResonaPlugin plugin, PerfWatchdog watchdog) {
        List<Component> out = new ArrayList<>();
        double[] tps = Bukkit.getServer().getTPS();
        double mspt = Bukkit.getServer().getAverageTickTime();
        out.add(Messages.get("admin.status.header"));
        out.add(Messages.get("admin.status.tps",
                Text.ph("t1", Text.mm(colored(tpsPalette(tps[0]), fmt(tps[0])))),
                Text.ph("t5", Text.mm(colored(tpsPalette(tps[1]), fmt(tps[1])))),
                Text.ph("t15", Text.mm(colored(tpsPalette(tps[2]), fmt(tps[2])))),
                Text.ph("mspt", Text.mm(colored(msptPalette(mspt), fmt(mspt))))));
        int online = 0, active = 0, loading = 0, combat = 0;
        for (PlayerSession s : plugin.sessions().all()) {
            online++;
            if (s.hasCharacter()) active++;
            if (s.isLoading()) loading++;
            if (s.hasCharacter() && s.inCombat()) combat++;
        }
        out.add(Messages.get("admin.status.sessions", Text.ph("online", online), Text.ph("active", active),
                Text.ph("loading", loading), Text.ph("combat", combat)));
        plugin.services().find(RiftService.class).ifPresent(r -> {
            var runs = r.runs();
            int players = 0;
            for (var run : runs) players += run.members().size();
            out.add(Messages.get("admin.status.instances", Text.ph("count", runs.size()), Text.ph("players", players)));
        });
        plugin.services().find(MobService.class).ifPresent(m -> {
            Map<String, Integer> groups = m.aliveByGroup();
            StringBuilder sb = new StringBuilder();
            groups.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(8)
                    .forEach(e -> sb.append(sb.isEmpty() ? "" : ", ").append(e.getKey()).append(' ').append(e.getValue()));
            out.add(Messages.get("admin.status.mobs", Text.ph("count", m.aliveCount()),
                    Text.ph("groups", sb.isEmpty() ? "-" : sb.toString())));
        });
        int entities = 0, chunks = 0;
        for (World w : Bukkit.getWorlds()) {
            entities += w.getEntityCount();
            chunks += w.getChunkCount();
        }
        out.add(Messages.get("admin.status.world", Text.ph("worlds", Bukkit.getWorlds().size()), Text.ph("chunks", chunks),
                Text.ph("entities", entities)));
        out.add(Messages.get("admin.status.db", Text.ph("dialect", plugin.database().dialect().name()),
                Text.ph("queue", plugin.database().pendingTasks())));
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        out.add(Messages.get("admin.status.memory", Text.ph("used", used), Text.ph("max", rt.maxMemory() / (1024 * 1024))));
        List<TaskTimings.Snapshot> snaps = TaskTimings.snapshots();
        for (int i = 0; i < Math.min(5, snaps.size()); i++) {
            TaskTimings.Snapshot s = snaps.get(i);
            out.add(Messages.get("admin.status.task", Text.ph("task", s.key()), Text.ph("avg", fmt(s.averageMicros())),
                    Text.ph("max", fmt(s.maxMicros())), Text.ph("budget", s.budgetNanos() / 1000),
                    Text.ph("over", s.overruns())));
        }
        if (watchdog != null) {
            List<PerfWatchdog.SlowTick> slow = watchdog.recent();
            out.add(slow.isEmpty() ? Messages.get("admin.status.slow_none")
                    : Messages.get("admin.status.slow", Text.ph("count", slow.size()), Text.ph("ms", fmt(slow.getFirst().millis())),
                    Text.ph("top", slow.getFirst().top())));
        }
        return out;
    }

    static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.1f", v);
    }
}
