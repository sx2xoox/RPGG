package gg.resona.hud.dialogue;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The {@code dialogue:} section of {@code modules/hud.yml} (docs/modules/hud_dialogue.md §15.2). Immutable. */
public final class DialogueConfig {

    public final boolean enabled;
    public final int textCps;
    public final int typeIntervalTicks;
    public final int idleTimeoutS;
    public final List<Integer> parkSlots;
    public final MovementLock.Mode lock;
    public final double faceOffset;
    public final boolean faceNpc;
    public final double faceThresholdDeg;
    public final int inputGapTicks;
    public final int clickGapTicks;
    public final int sneakGraceTicks;
    public final int confirmGuardTicks;
    public final int keepaliveTicks;
    public final int chatHoldMax;
    public final double maxDistance;
    public final int reopenCooldownTicks;
    public final String tickSound;
    public final float tickVolume;
    public final float tickPitch;
    /** Logs opens, closes (with the reason) and refusals. */
    public final boolean debug;

    private DialogueConfig(ConfigurationSection c, Consumer<String> warn) {
        enabled = bool(c, "enabled", true);
        textCps = integer(c, "text-cps", 35, 1, 200, warn);
        typeIntervalTicks = integer(c, "type-interval-ticks", 1, 1, 10, warn);
        idleTimeoutS = integer(c, "idle-timeout-s", 180, 10, 3600, warn);
        List<Integer> slots = new ArrayList<>();
        if (c != null && c.isList("park-slots")) {
            for (Object o : c.getList("park-slots", List.of())) {
                if (o instanceof Number n && n.intValue() >= 5 && n.intValue() <= 7 && !slots.contains(n.intValue())) slots.add(n.intValue());
            }
            if (slots.isEmpty()) warn.accept("dialogue.park-slots: only 5, 6 and 7 keep keys 1-4 and the wheel apart; using [6, 5, 7]");
        }
        parkSlots = slots.isEmpty() ? List.of(6, 5, 7) : List.copyOf(slots);
        String l = c == null ? "walk" : c.getString("lock", "walk").toLowerCase(Locale.ROOT);
        lock = switch (l) {
            case "attr" -> MovementLock.Mode.ATTR;
            case "none" -> MovementLock.Mode.NONE;
            case "walk" -> MovementLock.Mode.WALK;
            default -> {
                warn.accept("dialogue.lock: unknown '" + l + "', using walk");
                yield MovementLock.Mode.WALK;
            }
        };
        faceOffset = decimal(c, "face-offset", 0, -3, 3);
        faceNpc = bool(c, "face-npc", true);
        faceThresholdDeg = decimal(c, "face-threshold-deg", 25, 0, 180);
        inputGapTicks = integer(c, "input-gap-ticks", 4, 0, 40, warn);
        clickGapTicks = integer(c, "click-gap-ticks", 8, 0, 40, warn);
        sneakGraceTicks = integer(c, "sneak-grace-ticks", 10, 0, 100, warn);
        confirmGuardTicks = integer(c, "confirm-guard-ticks", 6, 0, 40, warn);
        keepaliveTicks = integer(c, "keepalive-ticks", 5, 1, 50, warn);
        chatHoldMax = integer(c, "chat-hold-max", 50, 0, 500, warn);
        maxDistance = decimal(c, "max-distance", 8, 2, 64);
        reopenCooldownTicks = integer(c, "reopen-cooldown-ticks", 20, 0, 200, warn);
        tickSound = c == null ? "minecraft:ui.button.click" : c.getString("tick-sound", "minecraft:ui.button.click");
        tickVolume = (float) decimal(c, "tick-volume", 0.15, 0, 1);
        tickPitch = (float) decimal(c, "tick-pitch", 1.8, 0.5, 2);
        debug = bool(c, "debug", false);
    }

    public static DialogueConfig load(ConfigurationSection hudYml, Consumer<String> warn) {
        return new DialogueConfig(hudYml == null ? null : hudYml.getConfigurationSection("dialogue"), warn);
    }

    public static DialogueConfig defaults() {
        return new DialogueConfig(null, s -> {
        });
    }

    /** Flow timing for a text speed setting. */
    public DialogueFlow.Timing timing(DialogueSettings.Speed speed) {
        double cps = switch (speed == null ? DialogueSettings.Speed.NORMAL : speed) {
            case SLOW -> 20;
            case NORMAL -> textCps;
            case FAST -> 60;
            case INSTANT -> 0;
        };
        return new DialogueFlow.Timing(cps, typeIntervalTicks, idleTimeoutS * 20, confirmGuardTicks, inputGapTicks,
                clickGapTicks, sneakGraceTicks, 4);
    }

    private static boolean bool(ConfigurationSection c, String k, boolean def) {
        return c == null ? def : c.getBoolean(k, def);
    }

    private static int integer(ConfigurationSection c, String k, int def, int min, int max, Consumer<String> warn) {
        if (c == null || !c.contains(k)) return def;
        int v = c.getInt(k, def);
        if (v < min || v > max) {
            warn.accept("dialogue." + k + ": " + v + " outside " + min + ".." + max);
            return Math.clamp(v, min, max);
        }
        return v;
    }

    private static double decimal(ConfigurationSection c, String k, double def, double min, double max) {
        if (c == null || !c.contains(k)) return def;
        return Math.clamp(c.getDouble(k, def), min, max);
    }
}
