package gg.resona.admin;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReloadFailuresTest {

    @Test
    void collectsModulesWhoseReloadThrew() {
        AdminCommand.ReloadFailures f = new AdminCommand.ReloadFailures();
        f.publish(new LogRecord(Level.SEVERE, "Module 'quest' failed to reload"));
        f.publish(new LogRecord(Level.SEVERE, "Module 'quest' failed to reload"));
        f.publish(new LogRecord(Level.WARNING, "Module 'mob' failed to reload"));
        f.publish(new LogRecord(Level.SEVERE, "items:sword.model: unknown model"));
        f.publish(new LogRecord(Level.SEVERE, "Module 'hud' failed to reload"));
        f.publish(null);
        assertEquals(List.of("quest", "hud"), f.modules);
    }
}
