package gg.resona.core.action;

import gg.resona.core.service.Services;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Named player actions written as {@code <prefix>:<argument>} (or a bare {@code <prefix>}) in content: NPC dialogue
 * choices, quest rewards, interaction points. Feature modules register a handler per prefix (economy: {@code shop},
 * {@code bank}, {@code mail}, {@code market}); content-owning modules (npc, quest) validate action strings with
 * {@link #isValid(String)} in their content validators and run them with {@link #run(Player, String)}.
 *
 * <p>Obtain with {@link #of(Services)}: the registry is created and published on first use, so it does not matter
 * whether the module registering handlers or the module dispatching actions enables first. Main thread only.
 */
public final class ActionRegistry {

    /** Runs an action for a player. Returns false when the action could not run (unknown target, refused). */
    @FunctionalInterface
    public interface Handler {
        boolean run(Player player, String argument);
    }

    /**
     * A handler that also gets the caller's way back ({@code null} = none): a menu opened from the hub shows a back
     * button that reopens the hub instead of a close button.
     */
    @FunctionalInterface
    public interface BackHandler {
        boolean run(Player player, String argument, Runnable back);
    }

    private record Entry(BackHandler handler, Predicate<String> argumentValid, String description) {
    }

    private final Map<String, Entry> handlers = new ConcurrentHashMap<>();

    /** The shared registry, created and registered as a service on first call. */
    public static synchronized ActionRegistry of(Services services) {
        Optional<ActionRegistry> found = services.find(ActionRegistry.class);
        if (found.isPresent()) return found.get();
        ActionRegistry r = new ActionRegistry();
        services.register(ActionRegistry.class, r);
        return r;
    }

    /**
     * Registers the handler of a prefix (lower_snake_case). {@code argumentValid} checks the part after the colon
     * ({@code ""} for a bare prefix) against current content; it is called by content validators after every load.
     */
    public void register(String prefix, Handler handler, Predicate<String> argumentValid, String description) {
        register(prefix, (BackHandler) (player, argument, back) -> handler.run(player, argument), argumentValid, description);
    }

    /** {@link #register(String, Handler, Predicate, String)} for handlers that can return to the caller. */
    public void register(String prefix, BackHandler handler, Predicate<String> argumentValid, String description) {
        String p = prefix.toLowerCase(Locale.ROOT);
        if (!p.matches("[a-z0-9_]+")) throw new IllegalArgumentException("invalid action prefix '" + prefix + "'");
        Entry prev = handlers.putIfAbsent(p, new Entry(handler, argumentValid, description));
        if (prev != null) throw new IllegalStateException("Action prefix already registered: " + p);
    }

    public void unregister(String prefix) {
        handlers.remove(prefix.toLowerCase(Locale.ROOT));
    }

    /** Splits {@code shop:general} into prefix and argument (argument "" when there is no colon). */
    public static String[] split(String action) {
        String a = action == null ? "" : action.trim();
        int i = a.indexOf(':');
        if (i < 0) return new String[]{a.toLowerCase(Locale.ROOT), ""};
        return new String[]{a.substring(0, i).toLowerCase(Locale.ROOT), a.substring(i + 1).trim()};
    }

    /** Whether a handler exists for the action's prefix and accepts its argument. */
    public boolean isValid(String action) {
        String[] parts = split(action);
        Entry e = handlers.get(parts[0]);
        return e != null && e.argumentValid().test(parts[1]);
    }

    /** Whether some module registered the prefix (used to tell "unknown prefix" from "bad argument"). */
    public boolean hasPrefix(String prefix) {
        return prefix != null && handlers.containsKey(prefix.toLowerCase(Locale.ROOT));
    }

    /** Runs the action. False for unknown prefixes or when the handler refused. */
    public boolean run(Player player, String action) {
        return run(player, action, null);
    }

    /** Runs the action; {@code back} (may be null) reaches handlers registered as {@link BackHandler}. */
    public boolean run(Player player, String action, Runnable back) {
        String[] parts = split(action);
        Entry e = handlers.get(parts[0]);
        return e != null && e.handler().run(player, parts[1], back);
    }

    /** Registered prefixes with their descriptions, sorted ("shop — opens a vendor"). */
    public Set<String> describe() {
        Set<String> out = new TreeSet<>();
        handlers.forEach((k, v) -> out.add(k + " — " + v.description()));
        return out;
    }
}
