package gg.resona.ui.hub;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HubContentTest {

    private static final Path HUB = Path.of("src/main/resources/content/main_menu/hub.yml");
    /** Bottom bar and pillar medallions of menu.bg.main (default modules/ui.yml). */
    private static final Set<Integer> RESERVED = Set.of(45, 49, 53, 1, 3, 5, 7);
    /** Button seats painted by tools/pack/gen/menus.py layout "main". */
    private static final Set<Integer> SEATS = Set.of(10, 19, 28, 37, 12, 21, 30, 39, 14, 23, 32, 41, 16, 25, 34, 43,
            47, 48, 50, 51);

    private static Map<String, HubEntry> load(String yaml, ContentIssues issues) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(yaml);
        ContentContext ctx = new ContentContext(issues);
        ctx.setFile("main_menu/test.yml");
        HubEntryParser parser = new HubEntryParser(() -> RESERVED, m -> true);
        Map<String, HubEntry> out = new HashMap<>();
        for (String id : y.getKeys(false)) {
            ConfigurationSection s = y.getConfigurationSection(id);
            HubEntry e = parser.parse(id, s, ctx);
            if (e != null) out.put(id, e);
        }
        return out;
    }

    @Test
    void bundledHubParsesAndFillsEverySeat() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, HubEntry> entries = load(Files.readString(HUB, StandardCharsets.UTF_8), issues);
        assertEquals(0, issues.errorCount(), issues.all().toString());
        assertEquals(20, entries.size());
        Set<Integer> slots = new java.util.HashSet<>();
        for (HubEntry e : entries.values()) slots.add(e.slot());
        assertEquals(SEATS, slots);
        assertInstanceOf(HubTarget.Builtin.class, entries.get("character").target());
        assertEquals(HubEntry.Badge.ATTRIBUTE_POINTS, entries.get("character").badge());
        assertEquals(new HubTarget.Action("codex"), entries.get("codex").target());
        assertEquals(new HubTarget.Action("party"), entries.get("party").target());
        assertEquals("social", entries.get("party").requires());
        ContentIssues v = new ContentIssues();
        HubValidator.validate(entries.values(), new HubValidator.Lookups(a -> true, p -> true, k -> true, m -> true,
                m -> true), v);
        assertTrue(v.all().isEmpty(), v.all().toString());
    }

    @Test
    void parserRejectsReservedSlotsAndBadTargets() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, HubEntry> e = load("""
                a: {slot: 45, open: character}
                b: {slot: 20, open: nothing_like_this}
                c: {slot: 22, open: "action:"}
                d: {slot: 24, open: "command: /파티", badge: wrong}
                f: {slot: 26, open: bank, model: "Bad Model"}
                g: {slot: 27, open: mail, requires: "Bad-Id"}
                """, issues);
        assertNull(e.get("a"));
        assertNull(e.get("b"));
        assertNull(e.get("c"));
        assertNotNull(e.get("d"));
        assertEquals(new HubTarget.Command("파티"), e.get("d").target());
        assertNull(e.get("d").badge());
        assertEquals("", e.get("f").model());
        assertNull(e.get("g").requires());
        assertEquals(6, issues.errorCount(), issues.all().toString());
    }

    @Test
    void validatorReportsDuplicatesUnknownActionsAndMissingAssets() throws Exception {
        ContentIssues issues = new ContentIssues();
        Map<String, HubEntry> e = load("""
                one: {slot: 10, open: "action:codex:bad", model: gui/feature/codex}
                two: {slot: 10, open: "action:unknown_module"}
                three: {slot: 11, open: journal, requires: nope}
                """, issues);
        assertEquals(0, issues.errorCount());
        ContentIssues v = new ContentIssues();
        HubValidator.validate(e.values(), new HubValidator.Lookups(
                a -> !a.endsWith(":bad"), p -> p.equals("codex"), k -> false, m -> false, m -> m.equals("social")), v);
        List<ContentIssues.Issue> all = v.all();
        assertTrue(all.stream().anyMatch(i -> i.message().contains("already used")), all.toString());
        assertTrue(all.stream().anyMatch(i -> i.message().contains("rejected")), all.toString());
        assertTrue(all.stream().anyMatch(i -> i.message().contains("not registered")), all.toString());
        assertTrue(all.stream().anyMatch(i -> i.message().contains("unknown module")), all.toString());
        assertTrue(all.stream().anyMatch(i -> i.message().contains("not in the bundled pack")), all.toString());
        assertTrue(all.stream().anyMatch(i -> i.where().endsWith(".name")), all.toString());
        assertEquals(3, v.errorCount(), all.toString());
    }

    @Test
    void targetSyntax() {
        assertEquals(new HubTarget.Builtin(HubTarget.Builtin.Id.BANK_SHARED), HubTarget.parse(" bank_shared "));
        assertEquals(new HubTarget.Action("reputation:wardens"), HubTarget.parse("ACTION:reputation:wardens"));
        assertEquals(new HubTarget.Command("socialsettings"), HubTarget.parse("command:/socialsettings"));
        assertNull(HubTarget.parse("command: / "));
        assertNull(HubTarget.parse("mystery"));
        assertNull(HubTarget.parse(null));
    }
}
