package gg.resona.ui;

import gg.resona.ui.character.SheetLines;
import gg.resona.ui.hub.HubEntry;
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

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every {@code ui.*} key the ui module (excluding the screen, world and core menu packages) uses exists in
 * {@code lang/ko_kr/ui_menu.yml}; strings use palette colours only and the 명사형/평서형 tone.
 */
class UiLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/ui");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/ui_menu.yml");
    private static final Path HUB = Path.of("src/main/resources/content/main_menu/hub.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(ui\\.(?:common|hub|character|settings|tab|join|motd)\\.[a-z0-9_.]+)\"");
    private static final Set<String> SKIP = Set.of("screen", "world", "menu");

    private static YamlConfiguration lang() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        return y;
    }

    @Test
    void everyUsedKeyExists() throws Exception {
        YamlConfiguration lang = lang();
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String pkg = SOURCES.relativize(f).getName(0).toString();
                if (SKIP.contains(pkg)) continue;
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!m.group(1).endsWith(".")) used.add(m.group(1));
            }
        }
        // keys built from a prefix in code
        YamlConfiguration hub = new YamlConfiguration();
        hub.loadFromString(Files.readString(HUB, StandardCharsets.UTF_8));
        for (String id : hub.getKeys(false)) {
            used.add("ui.hub.entry." + id + ".name");
            used.add("ui.hub.entry." + id + ".lore");
        }
        for (HubEntry.Badge b : HubEntry.Badge.values()) used.add("ui.hub.badge." + b.id());
        for (MainMenuService.Unavailable u : MainMenuService.Unavailable.values()) {
            if (u == MainMenuService.Unavailable.NONE || u == MainMenuService.Unavailable.HIDDEN) continue;
            used.add("ui.hub.lore." + u.name().toLowerCase(java.util.Locale.ROOT));
            used.add("ui.hub.unavailable." + u.name().toLowerCase(java.util.Locale.ROOT));
        }
        for (String c : List.of("growth", "renown", "adventure", "company")) used.add("ui.hub.column." + c + ".name");
        for (String k : List.of("select", "settings")) {
            used.add("ui.hub." + k + ".name");
            used.add("ui.hub." + k + ".lore");
        }
        for (SheetLines.Group g : SheetLines.Group.values()) used.add("ui.character.group." + g.id());
        for (String s : List.of("damage_numbers", "low_health", "compact_hud", "tracker", "hud_scale", "text_hud",
                "tutorial_tips", "tutorial_guidance", "chat_channel", "party_invites", "trade_requests", "social_more",
                "ui_volume", "welcome", "menu_key", "join_notices", "dialogue_speed", "dialogue_mode",
                "dialogue_hold_chat", "dialogue_mouse_hints", "dialogue_tick_sound")) {
            used.add("ui.settings.entry." + s + ".name");
            used.add("ui.settings.entry." + s + ".lore");
        }
        for (String s : List.of("toggle", "cycle", "open")) used.add("ui.settings.hint." + s);
        for (String s : List.of("normal", "compact")) used.add("ui.settings.value.scale." + s);
        for (gg.resona.hud.dialogue.DialogueSettings.Speed v : gg.resona.hud.dialogue.DialogueSettings.Speed.values()) {
            used.add("ui.settings.value.dialogue_speed." + v.name().toLowerCase(java.util.Locale.ROOT));
        }
        for (gg.resona.hud.dialogue.DialogueSettings.Mode v : gg.resona.hud.dialogue.DialogueSettings.Mode.values()) {
            used.add("ui.settings.value.dialogue_mode." + v.name().toLowerCase(java.util.Locale.ROOT));
        }
        for (String u : List.of("moments", "minutes", "hours", "days", "months", "long")) used.add("ui.join.ago." + u);
        for (String k : List.of("stat", "weapon")) used.add("ui.character.line." + k);
        for (String fx : List.of("crit_chance", "capped", "crit_damage", "attack_speed", "penetration", "life_steal",
                "armor_same", "armor_hard", "armor_cap", "damage_reduction", "dodge", "thorns", "health_parts",
                "health_regen", "mana_parts", "mana_regen", "element_total", "resist", "move_speed", "cooldown", "healing",
                "main_stat", "dex_crit", "dex_speed", "int_mana", "vit_health", "vit_armor", "spi_mana", "spi_regen",
                "spi_healing", "spi_cooldown", "no_effect")) used.add("ui.character.fx." + fx);
        for (String n : List.of("expected", "expected_hit", "ehp")) used.add("ui.character.note." + n);
        assertTrue(used.size() > 150, "scan found " + used.size() + " keys");
        List<String> missing = new ArrayList<>();
        for (String key : used) if (!lang.contains(key)) missing.add(key);
        assertTrue(missing.isEmpty(), "missing lang keys: " + missing);
    }

    @Test
    void sheetLineKeysProducedByCodeExist() throws Exception {
        YamlConfiguration lang = lang();
        gg.resona.stat.StatSheet s = new gg.resona.stat.StatSheet();
        for (gg.resona.stat.Stat st : gg.resona.stat.Stat.VALUES) s.set(st, 0.9);
        java.util.Map<gg.resona.stat.Stat, Integer> alloc = new java.util.EnumMap<>(gg.resona.stat.Stat.class);
        List<String> missing = new ArrayList<>();
        for (gg.resona.stat.Stat main : new gg.resona.stat.Stat[]{null, gg.resona.stat.Stat.STRENGTH}) {
            SheetLines.Input in = new SheetLines.Input(s, 50, main, alloc);
            List<SheetLines.Line> lines = new ArrayList<>();
            for (SheetLines.Group g : SheetLines.Group.values()) lines.addAll(SheetLines.group(g, in));
            for (gg.resona.stat.Stat p : SheetLines.PRIMARY) {
                lines.addAll(SheetLines.primaryEffects(p, in));
                lines.addAll(SheetLines.perPoint(p, main));
            }
            for (SheetLines.Line l : lines) if (!lang.contains(l.key())) missing.add(l.key());
        }
        assertTrue(missing.isEmpty(), "missing: " + missing);
    }

    @Test
    void paletteColoursAndToneOnly() throws Exception {
        YamlConfiguration lang = lang();
        List<String> bad = new ArrayList<>();
        Pattern forbidden = Pattern.compile("<#|<color|<gradient|&[0-9a-fk-or]|§|<(red|green|blue|yellow|gold|gray|aqua|white|black)>");
        for (String k : lang.getKeys(true)) {
            if (lang.isConfigurationSection(k)) continue;
            String v = lang.isList(k) ? String.join("\n", lang.getStringList(k)) : lang.getString(k, "");
            if (forbidden.matcher(v).find()) bad.add(k + " (colour)");
            if (v.contains("해요") || v.contains("세요")) bad.add(k + " (tone)");
        }
        assertTrue(bad.isEmpty(), bad.toString());
    }
}
