package gg.resona.client;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Players who joined with the RESONA client mod and the names of their skill keys. */
public final class ClientLinks {

    public static final int SKILLS = 5;
    /** Shown for a key without its own label art. */
    public static final String OTHER = "\u2022";
    /** Key names the HUD can draw ({@code hud.skill.key_<lower case>}). */
    public static final List<String> LABELS = labels();

    private static final Map<UUID, String[]> KEYS = new ConcurrentHashMap<>();

    private ClientLinks() {
    }

    private static List<String> labels() {
        List<String> out = new ArrayList<>();
        for (char c = 'A'; c <= 'Z'; c++) out.add(String.valueOf(c));
        for (char c = '0'; c <= '9'; c++) out.add(String.valueOf(c));
        for (int i = 3; i <= 5; i++) out.add("M" + i);
        return List.copyOf(out);
    }

    /** Names of the five skill keys, or null for a player without the mod. */
    public static String @Nullable [] skillKeys(UUID player) {
        return KEYS.get(player);
    }

    public static boolean linked(UUID player) {
        return KEYS.containsKey(player);
    }

    /** Only known names pass: they come from the client and end up in menus. */
    static void put(UUID player, String[] keys) {
        String[] clean = new String[SKILLS];
        for (int i = 0; i < SKILLS; i++) clean[i] = LABELS.contains(keys[i]) ? keys[i] : OTHER;
        KEYS.put(player, clean);
    }

    static void remove(UUID player) {
        KEYS.remove(player);
    }

    static void clear() {
        KEYS.clear();
    }
}
