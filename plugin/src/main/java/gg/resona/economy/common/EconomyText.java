package gg.resona.economy.common;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import net.kyori.adventure.text.Component;

import java.util.Locale;

/** Small text helpers shared by the economy menus. */
public final class EconomyText {

    private EconomyText() {
    }

    /** Display name of a class id (falls back to the id). */
    public static String className(String classId) {
        ResonaPlugin p = ResonaPlugin.get();
        if (p != null) {
            var cs = p.services().find(ClassService.class);
            if (cs.isPresent()) {
                var def = cs.get().find(classId);
                if (def.isPresent()) return def.get().name();
            }
        }
        return classId;
    }

    /** Faction name from {@code economy.faction.<id>} or the id. */
    public static Component factionName(String faction) {
        String key = "economy.faction." + faction;
        return Messages.has(key) ? Messages.get(key) : Component.text(faction);
    }

    /**
     * Parses a positive count typed by a player: digits with optional thousands separators ("1,200"), or with the
     * suffixes k/만 (thousand / ten thousand) for large amounts ("15k", "3만"). Null when not a number or too large.
     */
    public static Long parseAmount(String raw) {
        if (raw == null) return null;
        String t = raw.trim().replace(",", "").replace("_", "").replace(" ", "").toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return null;
        long mult = 1;
        if (t.endsWith("k")) {
            mult = 1_000;
            t = t.substring(0, t.length() - 1);
        } else if (t.endsWith("만")) {
            mult = 10_000;
            t = t.substring(0, t.length() - 1);
        } else if (t.endsWith("억")) {
            mult = 100_000_000;
            t = t.substring(0, t.length() - 1);
        }
        if (t.isEmpty() || t.length() > 15 || !t.chars().allMatch(Character::isDigit)) return null;
        try {
            return Math.multiplyExact(Long.parseLong(t), mult);
        } catch (ArithmeticException | NumberFormatException e) {
            return null;
        }
    }

    /** {@link #parseAmount} limited to int. */
    public static Integer parseCount(String raw) {
        Long v = parseAmount(raw);
        return v == null || v > Integer.MAX_VALUE ? null : v.intValue();
    }

    /** Escaped player-typed text for MiniMessage placeholders. */
    public static String safe(String raw) {
        return Text.escape(raw == null ? "" : raw);
    }

    /** Coarse duration for UI ("3일 4시간", "12분"): seconds are dropped above one minute. */
    public static String span(long millis) {
        long secs = Math.max(0, millis / 1000);
        if (secs >= 60) secs -= secs % 60;
        return gg.resona.core.util.Formats.duration(secs);
    }
}
