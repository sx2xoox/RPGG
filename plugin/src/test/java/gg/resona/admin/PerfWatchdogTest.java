package gg.resona.admin;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PerfWatchdogTest {

    private static StackTraceElement frame(String cls) {
        return new StackTraceElement(cls, "run", "X.java", 1);
    }

    @Test
    void classToModule() {
        assertEquals("mob", PerfWatchdog.moduleOfClass("gg.resona.mob.ai.Brain"));
        assertEquals("core", PerfWatchdog.moduleOfClass("gg.resona.ResonaPlugin"));
        assertEquals("core", PerfWatchdog.moduleOfClass("gg.resona.stat.StatService"));
        assertEquals("core", PerfWatchdog.moduleOfClass("gg.resona.profile.ProfileService"));
        assertEquals("core", PerfWatchdog.moduleOfClass("gg.resona.core.text.Text"));
        assertEquals("ui", PerfWatchdog.moduleOfClass("gg.resona.ui.hub.HubMenu"));
        assertEquals("core", PerfWatchdog.moduleOfClass("gg.resona.ui.menu.MenuService"));
        assertNull(PerfWatchdog.moduleOfClass("net.minecraft.server.MinecraftServer"));
        assertNull(PerfWatchdog.moduleOfClass(null));
    }

    @Test
    void stackAttributionUsesInnermostPluginFrame() {
        StackTraceElement[] st = {
                frame("java.util.HashMap"),
                frame("gg.resona.core.perf.TaskTimings"),
                frame("gg.resona.quest.engine.Tracker"),
                frame("gg.resona.core.module.Scheduler"),
                frame("net.minecraft.server.MinecraftServer")};
        assertEquals("quest", PerfWatchdog.moduleOf(st));
        assertEquals("server", PerfWatchdog.moduleOf(new StackTraceElement[]{frame("net.minecraft.world.level.Level")}));
        assertEquals("server", PerfWatchdog.moduleOf(new StackTraceElement[]{frame("gg.resona.admin.PerfWatchdog")}));
        // a core helper called by a module is charged to the module
        assertEquals("mob", PerfWatchdog.moduleOf(new StackTraceElement[]{
                frame("gg.resona.core.text.Text"), frame("gg.resona.stat.StatService"), frame("gg.resona.mob.spawn.Spawner"),
                frame("gg.resona.core.perf.TaskTimings")}));
        // only core code: core
        assertEquals("core", PerfWatchdog.moduleOf(new StackTraceElement[]{
                frame("gg.resona.core.ResourceTicker"), frame("gg.resona.core.perf.TaskTimings"), frame("org.bukkit.Scheduler")}));
    }

    @Test
    void slowTickTopModule() {
        assertEquals("mob", new PerfWatchdog.SlowTick(1, 80, Map.of("mob", 9, "server", 3), 0).top());
        assertEquals("unknown", new PerfWatchdog.SlowTick(1, 80, Map.of(), 0).top());
    }

    @Test
    void statusPalettes() {
        assertEquals("success", StatusReport.tpsPalette(20));
        assertEquals("warning", StatusReport.tpsPalette(18));
        assertEquals("error", StatusReport.tpsPalette(12));
        assertEquals("success", StatusReport.msptPalette(12));
        assertEquals("warning", StatusReport.msptPalette(45));
        assertEquals("error", StatusReport.msptPalette(70));
    }
}
