package gg.resona.social;

import gg.resona.social.chat.ChatChannel;
import gg.resona.social.common.SocialPrefs;
import gg.resona.social.guild.GuildNameRules;
import gg.resona.social.guild.GuildPermission;
import gg.resona.social.guild.GuildRank;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every {@code social.*} message the module shows exists in {@code lang/ko_kr/social.yml}; colours come only from the
 * palette, the tone is plain, and only tooltip blocks are YAML lists.
 */
class SocialLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/social");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/social.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(social\\.[a-z0-9_.]+)\"");
    /** Data keys, not messages. */
    private static final Set<String> NOT_MESSAGES = Set.of("social.prefs", "social.character", "social.friends",
            "social.guild.mail.refund", "social.guild.mail.treasury", "social.guild.mail.treasury_out");
    /** Read through Lore.lines (several tooltip lines). */
    private static final Pattern LIST_KEYS = Pattern.compile(".*\\.(help_lore|xp_sources|limit_click|help_master|help_read)$");

    private static YamlConfiguration lang() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        return y;
    }

    private static Set<String> used() throws Exception {
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    String key = m.group(1);
                    if (!key.endsWith(".") && !key.endsWith("_") && !NOT_MESSAGES.contains(key)) used.add(key);
                }
            }
        }
        // keys built from a prefix in code
        for (ChatChannel c : ChatChannel.VALUES) {
            used.add("social.chat.channel." + c.id());
            used.add("social.chat.line." + c.id());
        }
        for (GuildNameRules.Problem p : GuildNameRules.Problem.values()) {
            used.add("social.guild.err.name." + p.name().toLowerCase(Locale.ROOT));
            used.add("social.guild.err.tag." + p.name().toLowerCase(Locale.ROOT));
        }
        for (GuildPermission p : GuildPermission.VALUES) {
            used.add("social.guild.perm." + p.id());
            used.add("social.guild.perm_desc." + p.id());
        }
        for (GuildRank r : GuildRank.VALUES) used.add("social.guild.rank." + r.id());
        for (String k : List.of("create", "join", "leave", "kick", "promote", "demote", "transfer", "motd", "bank_in", "bank_out",
                "gold_in", "gold_out", "goal", "level", "rank_edit", "other")) {
            used.add("social.guild.log.kind." + k);
        }
        for (String g : List.of("hunting", "quest", "rift", "boss", "gathering", "social")) {
            used.add("social.party.goal." + g);
            used.add("social.party.goal_desc." + g);
        }
        for (String s : List.of("party_invites", "guild_invites", "trade_requests", "friend_notify", "party_frames", "global_chat", "trade_chat")) {
            used.add("social.settings." + s);
            used.add("social.settings." + s + "_desc");
        }
        for (SocialPrefs.Whispers w : SocialPrefs.Whispers.values()) used.add("social.settings.whispers_" + w.name().toLowerCase(Locale.ROOT));
        // option(key) tooltips: key + "_lore"
        for (String k : List.of("action.promote", "action.demote", "action.transfer", "action.kick", "action.whisper", "action.party",
                "treasury.deposit", "treasury.withdraw", "manage.invite", "manage.motd", "manage.leave", "manage.disband")) {
            used.add("social.guild." + k + "_lore");
        }
        for (String k : List.of("whisper", "party", "trade", "guild", "remove", "block")) used.add("social.friend.action." + k + "_lore");
        // refund mails: key + ".subject" / ".body"
        for (String k : List.of("refund", "treasury", "treasury_out")) {
            used.add("social.guild.mail." + k + ".subject");
            used.add("social.guild.mail." + k + ".body");
        }
        return used;
    }

    @Test
    void everyUsedKeyExists() throws Exception {
        YamlConfiguration lang = lang();
        Set<String> used = used();
        assertTrue(used.size() > 500, "scan found " + used.size() + " keys");
        List<String> missing = new ArrayList<>();
        for (String key : used) {
            if (!lang.contains(key) || lang.isConfigurationSection(key)) missing.add(key);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void noUnusedKeys() throws Exception {
        YamlConfiguration lang = lang();
        Set<String> used = used();
        List<String> unused = new ArrayList<>();
        for (String key : lang.getKeys(true)) {
            if (lang.isConfigurationSection(key)) continue;
            if (!used.contains(key)) unused.add(key);
        }
        assertEquals(List.of(), unused);
    }

    @Test
    void onlyTooltipBlocksAreLists() throws Exception {
        YamlConfiguration lang = lang();
        List<String> bad = new ArrayList<>();
        for (String key : lang.getKeys(true)) {
            if (lang.isConfigurationSection(key)) continue;
            if (lang.isList(key) != LIST_KEYS.matcher(key).matches()) bad.add(key);
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void placeholdersAreOnesTheCodeSupplies() throws Exception {
        Set<String> supplied = new TreeSet<>(Set.of("prefix", "newline"));
        Pattern ph = Pattern.compile("Text\\.ph\\(\"([a-z_]+)\"");
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = ph.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) supplied.add(m.group(1));
            }
        }
        YamlConfiguration lang = lang();
        Pattern tag = Pattern.compile("<([a-z_]+)>");
        List<String> bad = new ArrayList<>();
        for (String key : lang.getKeys(true)) {
            if (lang.isConfigurationSection(key)) continue;
            List<String> values = lang.isList(key) ? lang.getStringList(key) : List.of(lang.getString(key, ""));
            for (String v : values) {
                Matcher m = tag.matcher(v);
                while (m.find()) if (!supplied.contains(m.group(1))) bad.add(key + " <" + m.group(1) + ">");
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void colorsOnlyComeFromThePaletteAndToneIsPlain() throws Exception {
        YamlConfiguration lang = lang();
        List<String> bad = new ArrayList<>();
        Pattern raw = Pattern.compile("<(#|color|red|green|blue|yellow|gold|gray|white|black|aqua|dark_|light_|§)");
        // every tag is a palette colour, a newline, the prefix or a lower-case placeholder; anything else would print raw
        Pattern tag = Pattern.compile("</?([^<>]*)>");
        Pattern okTag = Pattern.compile("c:[a-z_]+|newline|prefix|[a-z_]+");
        for (String key : lang.getKeys(true)) {
            if (lang.isConfigurationSection(key)) continue;
            List<String> values = lang.isList(key) ? lang.getStringList(key) : List.of(lang.getString(key, ""));
            for (String v : values) {
                if (raw.matcher(v).find() || v.contains("§") || v.contains("&")) bad.add(key);
                if (v.contains("해요") || v.contains("세요")) bad.add(key + " (tone)");
                Matcher m = tag.matcher(v);
                while (m.find()) if (!okTag.matcher(m.group(1)).matches()) bad.add(key + " (tag <" + m.group(1) + ">)");
            }
        }
        assertEquals(List.of(), bad);
    }
}
