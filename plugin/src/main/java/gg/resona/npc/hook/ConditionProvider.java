package gg.resona.npc.hook;

import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A dialogue condition type owned by another module (e.g. {@code reputation: {faction: glass, min: 3}}),
 * registered with {@code DialogueService.registerCondition(type, provider)}. The YAML value of the condition is
 * passed as flat string arguments: a scalar becomes {@code {"value": ...}}, a map its entries.
 *
 * <p>Conditions whose type has no provider (module disabled) evaluate to false.
 */
public interface ConditionProvider {

    boolean test(PlayerSession session, Map<String, String> args);

    /** Short requirement text for locked choices ("평판 3단계 필요"), null to show nothing. */
    default @Nullable Component describe(Map<String, String> args) {
        return null;
    }

    /** Content check: null when the arguments are valid, otherwise the problem. */
    default @Nullable String validate(Map<String, String> args) {
        return null;
    }
}
