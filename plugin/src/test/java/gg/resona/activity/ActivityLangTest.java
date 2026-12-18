package gg.resona.activity;

import gg.resona.activity.arena.ArenaService;
import gg.resona.activity.logic.FishSize;
import gg.resona.activity.menu.ActivityMenu;
import gg.resona.activity.model.CommissionDef;
import gg.resona.activity.model.MilestoneDef;
import gg.resona.activity.model.RaceDef;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every {@code activity.*} message the module shows exists in {@code lang/ko_kr/activity.yml}, including the keys
 * built from enum ids and reason codes; colors only come from the palette and system text keeps the UI tone.
 */
class ActivityLangTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/activity");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/activity.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(activity\\.[a-z0-9_]+(?:\\.[a-z0-9_]+)*)\"");
    /** Literal "activity.*" strings that are data keys or toast slots, not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("activity.progress", "activity.account", "activity.fish",
            "activity.tournament", "activity.commission", "activity.explore", "activity.race", "activity.arena");

    private static YamlConfiguration lang() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        return y;
    }

    @Test
    void everyUsedKeyExists() throws Exception {
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!NOT_MESSAGES.contains(m.group(1))) used.add(m.group(1));
            }
        }
        for (FishSize.Grade g : FishSize.Grade.values()) {
            used.add("activity.fish.size." + g.id());
            used.add("activity.fish.size." + g.id() + "_best");
        }
        for (RaceDef.Mode m : RaceDef.Mode.values()) used.add("activity.race.mode." + m.id());
        for (String r : List.of("speed", "time", "left", "flight", "vehicle", "false_start", "teleport", "server", "quit")) {
            used.add("activity.race.fail." + r);
        }
        for (int i = 0; i <= 3; i++) {
            used.add("activity.race.finish_m" + i);
            used.add("activity.race.medal." + i);
            used.add("activity.arena.rank." + i);
        }
        for (ArenaService.Mode m : ArenaService.Mode.values()) {
            used.add("activity.arena.mode." + m.id);
            used.add("activity.menu.arena.about." + m.id);
        }
        for (String r : List.of("queued", "in_match", "level", "combat", "dead", "instance")) used.add("activity.arena.refuse." + r);
        for (String r : List.of("win", "loss", "draw")) used.add("activity.arena.result." + r);
        for (ActivityMenu.Tab t : ActivityMenu.Tab.values()) {
            used.add("activity.menu.title." + t.id());
            used.add("activity.menu.tab." + t.id());
            used.add("activity.menu.tab_help." + t.id());
        }
        for (String s : List.of("commission", "tournament", "race", "arena", "explore")) used.add("activity.menu.source." + s);
        for (CommissionDef.Kind k : CommissionDef.Kind.values()) used.add("activity.menu.commission.goal." + k.id());
        for (MilestoneDef.Kind k : MilestoneDef.Kind.values()) used.add("activity.menu.explore.kind." + k.id());

        YamlConfiguration lang = lang();
        List<String> missing = new ArrayList<>();
        for (String key : used) {
            if (key.endsWith(".") || key.matches(".*\\.finish_m$")) continue;
            if (!lang.isString(key) && !lang.isList(key)) missing.add(key);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void colorsOnlyComeFromThePaletteAndToneIsUi() throws Exception {
        YamlConfiguration lang = lang();
        List<String> bad = new ArrayList<>();
        Pattern raw = Pattern.compile("<(#|color|red|green|blue|yellow|gold>|gray|white|black|aqua|dark_|light_)");
        Pattern palette = Pattern.compile("<c:([a-z]+)>");
        Set<String> known = Set.of("muted", "dim", "text", "error", "primary", "warning", "success", "accent", "gold",
                "secondary", "info", "dark", "xp");
        for (String key : lang.getKeys(true)) {
            if (!lang.isString(key)) continue;
            String v = lang.getString(key);
            if (raw.matcher(v).find() || v.contains("§") || v.contains("&")) bad.add(key);
            if (v.contains("해요") || v.contains("세요") || v.contains("—")) bad.add(key + " (tone)");
            Matcher m = palette.matcher(v);
            while (m.find()) if (!known.contains(m.group(1))) bad.add(key + " (palette " + m.group(1) + ")");
        }
        assertEquals(List.of(), bad);
    }
}
