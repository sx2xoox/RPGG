package gg.resona.npc.logic;

import java.util.List;
import java.util.Locale;

/**
 * Console commands a dialogue may run ({@code command:} action). An entry allows a command whose leading words
 * equal the entry's words ({@code "rpgzone unlock"} allows {@code rpgzone unlock <player> fields_wayside}).
 * Placeholders other than {@code <player>} are refused so content cannot smuggle text into a console command.
 */
public final class CommandWhitelist {

    private final List<List<String>> entries;

    public CommandWhitelist(List<String> entries) {
        this.entries = entries.stream().map(CommandWhitelist::words).filter(w -> !w.isEmpty()).toList();
    }

    static List<String> words(String s) {
        String t = s == null ? "" : s.strip();
        if (t.startsWith("/")) t = t.substring(1);
        if (t.isEmpty()) return List.of();
        return List.of(t.toLowerCase(Locale.ROOT).split("\\s+"));
    }

    public boolean allows(String command) {
        if (command == null || command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0) return false;
        String rest = command.replace("<player>", "");
        if (rest.indexOf('<') >= 0 || rest.indexOf('>') >= 0) return false;
        List<String> w = words(command);
        for (List<String> e : entries) {
            if (w.size() >= e.size() && w.subList(0, e.size()).equals(e)) return true;
        }
        return false;
    }

    /** Fills {@code <player>}. Player names are [A-Za-z0-9_]; anything else is refused (null). */
    public static String fill(String command, String playerName) {
        if (!playerName.matches("[A-Za-z0-9_]{1,16}")) return null;
        String c = command.strip();
        if (c.startsWith("/")) c = c.substring(1);
        return c.replace("<player>", playerName);
    }
}
