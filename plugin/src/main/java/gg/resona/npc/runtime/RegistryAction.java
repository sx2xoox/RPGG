package gg.resona.npc.runtime;

import gg.resona.core.action.ActionRegistry;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.NpcContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Runs {@code open: <prefix>} through the shared {@link ActionRegistry} (economy registers {@code shop}, {@code bank},
 * {@code mail}, {@code market} there). Dialogue arguments become the registry argument:
 * {@code {open: shop, id: outfitter}} → {@code shop:outfitter}, {@code {open: bank, shared: true}} → {@code bank:shared},
 * {@code {open: x, arg: y}} → {@code x:y}, no arguments → {@code x}.
 */
public record RegistryAction(ActionRegistry registry, String prefix) implements ActionHook {

    @Override
    public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
        String a = actionString(prefix, args);
        return a != null && registry.run(player, a, back);
    }

    @Override
    public @Nullable String validate(Map<String, String> args) {
        String a = actionString(prefix, args);
        if (a == null) return "'" + prefix + "' takes one argument (" + String.join(", ", args.keySet()) + " given); use arg: <value>";
        return registry.isValid(a) ? null : "'" + prefix + "' does not accept '" + ActionRegistry.split(a)[1] + "'";
    }

    /** The registry action string, null when the arguments cannot be mapped to one. */
    public static @Nullable String actionString(String prefix, Map<String, String> args) {
        String arg;
        if (args.isEmpty()) {
            arg = "";
        } else if (args.containsKey("arg")) {
            if (args.size() != 1) return null;
            arg = args.get("arg");
        } else if (args.size() == 1) {
            Map.Entry<String, String> e = args.entrySet().iterator().next();
            if ("true".equalsIgnoreCase(e.getValue())) arg = e.getKey();
            else if ("false".equalsIgnoreCase(e.getValue())) arg = "";
            else arg = e.getValue();
        } else {
            return null;
        }
        arg = arg == null ? "" : arg.trim();
        return arg.isEmpty() ? prefix : prefix + ":" + arg;
    }
}
