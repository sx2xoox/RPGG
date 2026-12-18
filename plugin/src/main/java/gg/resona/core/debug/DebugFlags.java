package gg.resona.core.debug;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Named runtime debug switches toggled with {@code /rpgadmin debug <flag>}. A flag is on while at least one
 * subscriber listens: an online admin (by UUID) or the console ({@link #CONSOLE}). Modules register their flags
 * during enable and check {@link #enabled(String)} before producing debug output, then deliver it to
 * {@link #subscribers(String)}. Flags never change gameplay; they only add diagnostics. Thread-safe.
 */
public final class DebugFlags {

    /** Subscriber id of the server console. */
    public static final UUID CONSOLE = new UUID(0L, 0L);

    private static final Map<String, String> DESCRIPTIONS = new ConcurrentHashMap<>();
    private static final Map<String, Set<UUID>> SUBSCRIBERS = new ConcurrentHashMap<>();

    private DebugFlags() {
    }

    /** Declares a flag ({@code lower_snake_case}, optionally dotted: {@code mob.ai}) with a short description. */
    public static void register(String id, String description) {
        if (!id.matches("[a-z0-9_]+(\\.[a-z0-9_]+)*")) throw new IllegalArgumentException("invalid debug flag '" + id + "'");
        DESCRIPTIONS.put(id, description);
        SUBSCRIBERS.computeIfAbsent(id, k -> ConcurrentHashMap.newKeySet());
    }

    public static boolean exists(String id) {
        return DESCRIPTIONS.containsKey(id);
    }

    /** Registered flags and descriptions, sorted by id. */
    public static Map<String, String> all() {
        return new TreeMap<>(DESCRIPTIONS);
    }

    public static boolean enabled(String id) {
        Set<UUID> s = SUBSCRIBERS.get(id);
        return s != null && !s.isEmpty();
    }

    /** Toggles one subscriber. Returns the new state for that subscriber (false for unknown flags). */
    public static boolean toggle(String id, UUID subscriber) {
        Set<UUID> s = SUBSCRIBERS.get(id);
        if (s == null) return false;
        if (s.remove(subscriber)) return false;
        s.add(subscriber);
        return true;
    }

    public static void set(String id, UUID subscriber, boolean on) {
        Set<UUID> s = SUBSCRIBERS.get(id);
        if (s == null) return;
        if (on) s.add(subscriber);
        else s.remove(subscriber);
    }

    public static boolean subscribed(String id, UUID subscriber) {
        Set<UUID> s = SUBSCRIBERS.get(id);
        return s != null && s.contains(subscriber);
    }

    public static Set<UUID> subscribers(String id) {
        Set<UUID> s = SUBSCRIBERS.get(id);
        return s == null ? Set.of() : Set.copyOf(s);
    }

    /** Removes a subscriber from every flag (admin logged out). */
    public static void unsubscribeAll(UUID subscriber) {
        for (Set<UUID> s : SUBSCRIBERS.values()) s.remove(subscriber);
    }

    /** Unregisters a module's flag (module disable). */
    public static void unregister(String id) {
        DESCRIPTIONS.remove(id);
        SUBSCRIBERS.remove(id);
    }
}
