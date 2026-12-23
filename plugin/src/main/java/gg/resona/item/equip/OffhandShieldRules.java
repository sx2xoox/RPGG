package gg.resona.item.equip;

import org.bukkit.GameMode;

import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure rules of the off-hand shield display ({@link OffhandShieldDisplay}): which display model a wielder shows and
 * who gets it. A main-hand item model {@code resona:<m>} shows {@code resona:<m>_offhand} in the off-hand when the
 * resource pack has that model (the sword-and-shield weapons, the twin fans and the daggers, docs/ART.md "검과 방패 보조손 방패") and the real
 * off-hand is empty - a real off-hand item always wins.
 */
public final class OffhandShieldRules {

    /** Suffix of the display-only off-hand model of a main-hand model. */
    public static final String SUFFIX = "_offhand";

    private OffhandShieldRules() {
    }

    /** What the display-only off-hand item is. */
    public enum Kind { SHIELD, FAN, DAGGER }

    private static final Set<String> FANS = Set.of("weapon/snowfall_duet_offhand", "weapon/rat_fire_fans_offhand");
    private static final Set<String> DAGGERS = Set.of("weapon/fishmonger_knives_offhand", "weapon/crow_beaks_offhand");

    /** The second fan or dagger of a pair, otherwise a shield. */
    public static Kind kind(String offhandModel) {
        if (offhandModel.startsWith("weapon/twin_fans_") || FANS.contains(offhandModel)) return Kind.FAN;
        if (offhandModel.startsWith("weapon/daggers_") || DAGGERS.contains(offhandModel)) return Kind.DAGGER;
        return Kind.SHIELD;
    }

    /**
     * Display model for the off-hand, or null.
     *
     * @param mainModel    {@code resona:} item model of the main-hand stack without the namespace, null when the stack
     *                     has none (or another namespace)
     * @param offhandEmpty whether the real off-hand slot is empty
     * @param packHas      whether the bundled resource pack has a {@code resona:} item model
     */
    public static String displayModel(String mainModel, boolean offhandEmpty, Predicate<String> packHas) {
        if (!offhandEmpty || mainModel == null || mainModel.isEmpty() || mainModel.endsWith(SUFFIX)) return null;
        String m = mainModel + SUFFIX;
        return packHas.test(m) ? m : null;
    }

    /**
     * Whether the wielder's own client gets the display (F5 and first person). Never in creative: the creative
     * inventory sends whole stacks back to the server, which could turn the display into a real item. Spectators and
     * dead players draw no hands.
     */
    public static boolean showToSelf(GameMode mode, boolean dead) {
        return !dead && mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR;
    }
}
