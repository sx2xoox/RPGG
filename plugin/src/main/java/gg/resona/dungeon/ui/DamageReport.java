package gg.resona.dungeon.ui;

import gg.resona.dungeon.logic.DamageLog;
import net.kyori.adventure.text.Component;

import java.util.Map;
import java.util.UUID;

/**
 * The damage of one finished fight.
 *
 * @param rift true: rooms and guardian can be viewed separately; false: a single boss outside a rift
 */
public record DamageReport(Component title, boolean rift, DamageLog log, Map<UUID, Fighter> fighters) {

    /** @param damageTaken {@code < 0} = not recorded */
    public record Fighter(String name, String classId, double damageTaken, int deaths) {
    }
}
