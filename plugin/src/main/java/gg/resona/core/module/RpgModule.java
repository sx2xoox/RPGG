package gg.resona.core.module;

import gg.resona.ResonaPlugin;

/**
 * A self-contained feature module. Modules are enabled in the order declared in
 * {@link gg.resona.Modules} and disabled in reverse order.
 *
 * <p>Contract:
 * <ul>
 *   <li>{@link #enable} registers listeners, commands, services and content loaders.
 *       Services other modules depend on must be published via
 *       {@code plugin.services().register(...)} during enable.</li>
 *   <li>{@link #reload} re-reads content/config. Runtime state (sessions, instances) must survive.</li>
 *   <li>{@link #disable} must flush state synchronously; the server is stopping.</li>
 * </ul>
 */
public interface RpgModule {

    /** Stable id, lower_snake_case. Used for config sections, DB migrations and logging. */
    String id();

    void enable(ResonaPlugin plugin) throws Exception;

    default void reload(ResonaPlugin plugin) throws Exception {
    }

    default void disable(ResonaPlugin plugin) {
    }
}
