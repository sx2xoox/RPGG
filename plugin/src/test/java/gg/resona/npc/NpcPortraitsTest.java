package gg.resona.npc;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.text.Glyphs;
import gg.resona.hud.dialogue.DialogueGlyphs;
import gg.resona.npc.content.DialogueParser;
import gg.resona.npc.content.NpcParser;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.DialogueNode;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.model.NpcKind;
import gg.resona.npc.runtime.NpcPortraits;
import gg.resona.ui.screen.Art;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dialogue portraits (docs/modules/npc_presentation.md §6.3): the fallback order, the {@code mood:} key, and that the
 * bundled pack (glyphs.json written by tools/pack/build.py) has a portrait for every NPC that talks, so no NPC speaker
 * ever shows the hooded {@code screen.portrait.unknown}.
 */
class NpcPortraitsTest {

    static final Path ROOT = Path.of("src/main/resources/content");
    static Map<String, NpcDef> npcs;
    static Map<String, DialogueDef> dialogues;

    @BeforeAll
    static void load() throws Exception {
        try (InputStream in = Files.newInputStream(Path.of("src/main/resources/glyphs.json"))) {
            Glyphs.load(in, Logger.getLogger("test"));
        }
        ContentContext ctx = new ContentContext(new ContentIssues());
        npcs = new LinkedHashMap<>();
        for (Map.Entry<String, ConfigurationSection> e : sections("npcs").entrySet()) {
            NpcDef d = new NpcParser(name -> true).parse(e.getKey(), e.getValue(), ctx);
            if (d != null) npcs.put(e.getKey(), d);
        }
        dialogues = new LinkedHashMap<>();
        for (Map.Entry<String, ConfigurationSection> e : sections("dialogues").entrySet()) {
            DialogueDef d = new DialogueParser().parse(e.getKey(), e.getValue(), ctx);
            if (d != null) dialogues.put(e.getKey(), d);
        }
    }

    private static Map<String, ConfigurationSection> sections(String dir) throws Exception {
        Map<String, ConfigurationSection> out = new LinkedHashMap<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(ROOT.resolve(dir))) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
        for (Path f : files) {
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            for (String id : y.getKeys(false)) {
                ConfigurationSection sec = y.getConfigurationSection(id);
                if (sec != null) out.put(id, sec);
            }
        }
        return out;
    }

    private static NpcDef npc(String id, String portrait, String icon) {
        NpcDef base = npcs.values().iterator().next();
        return new NpcDef(id, id, "", icon, "", null, base.placement(), base.skin(), Map.of(), null, portrait,
                base.pose(), false, base.gestures(), 1.0, base.voice(), false, null);
    }

    @Test
    void fallbackOrderIsMoodThenPortraitThenKind() {
        Set<String> have = Set.of("mira", "mira.worry");
        NpcDef mira = npc("mira", "mira", "icon.ui.npc_guide");
        assertEquals("mira.worry", NpcPortraits.resolve(mira, "worry", have::contains));
        assertEquals("mira", NpcPortraits.resolve(mira, "smile", have::contains));
        assertEquals("mira", NpcPortraits.resolve(mira, null, have::contains));
        NpcDef nobody = npc("newcomer", "newcomer", "icon.ui.npc_merchant");
        assertEquals("generic_merchant", NpcPortraits.resolve(nobody, "smile", have::contains));
        assertEquals("generic_resident", NpcPortraits.resolve(npc("x", "x", null), null, have::contains));
        assertEquals("generic_guard", NpcPortraits.resolve(npc("y", "y", "guard"), null, have::contains));
        assertEquals(NpcPortraits.NARRATOR, NpcPortraits.resolve(null, "smile", have::contains));
    }

    @Test
    void portraitKeyOverridesTheId() {
        Set<String> have = Set.of("shared_face");
        assertEquals("shared_face", NpcPortraits.resolve(npc("twin", "shared_face", null), null, have::contains));
    }

    @Test
    void moodKeyParsesAndUnknownMoodsWarn() throws Exception {
        ContentIssues issues = new ContentIssues();
        ContentContext ctx = new ContentContext(issues);
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                d:
                  start: a
                  nodes:
                    a: {text: "왔구나.", mood: smile, next: b}
                    b: {text: "어쩌지.", mood: grumpy}
                """);
        DialogueDef d = new DialogueParser().parse("d", y.getConfigurationSection("d"), ctx);
        assertEquals("smile", d.nodes().get("a").mood());
        assertNull(d.nodes().get("b").mood());
        assertEquals(1, issues.all().size());
        assertTrue(issues.all().getFirst().message().contains("unknown mood"));
    }

    @Test
    void everyTalkingNpcHasItsOwnPortraitInThePack() {
        List<String> missing = new ArrayList<>();
        for (NpcDef d : npcs.values()) {
            if (d.dialogue() == null) continue;
            String id = NpcPortraits.resolve(d, null);
            if (!id.equals(d.portrait())) missing.add(d.id() + " -> " + id);
        }
        assertEquals(List.of(), missing, "NPCs on the dialogue screen without their own portrait glyph");
    }

    @Test
    void everyPortraitHasItsHudDialogueCopy() {
        // the HUD box (the default dialogue view) draws screen.portrait.<id>@dlg (docs/modules/hud_dialogue.md 5.3);
        // without it every speaker falls back to the no-portrait layout
        List<String> missing = new ArrayList<>();
        int portraits = 0;
        for (String name : Glyphs.names()) {
            if (!name.startsWith("screen.portrait.") || name.contains("@")) continue;
            if (name.equals("screen.portrait.unknown") || name.equals("screen.portrait.frame")) continue;
            portraits++;
            if (!Glyphs.has(name + DialogueGlyphs.PORTRAIT_VARIANT)) missing.add(name);
        }
        assertTrue(portraits > 100, "portraits in glyphs.json: " + portraits);
        assertEquals(List.of(), missing, "portraits without the @dlg variant");
        for (NpcDef d : npcs.values()) {
            if (d.dialogue() == null) continue;
            String id = NpcPortraits.resolve(d, null, x -> Glyphs.has(DialogueGlyphs.portrait(x)));
            assertTrue(Glyphs.has(DialogueGlyphs.portrait(id)), d.id() + " has no HUD portrait");
        }
        assertTrue(Glyphs.has(DialogueGlyphs.portrait(NpcPortraits.NARRATOR)), "narrator@dlg");
        assertTrue(Glyphs.has(DialogueGlyphs.portrait("deckhand")), "deckhand@dlg");
    }

    @Test
    void aFullHelmetHasNoExpressions() {
        // seel's helmet covers the face: mood glyphs would all be the same picture (portraits.py covers_face)
        for (String m : DialogueNode.MOODS) assertTrue(!Glyphs.has(Art.portrait("seel." + m)), "seel." + m);
        assertTrue(Glyphs.has(Art.portrait("seel")));
    }

    @Test
    void genericsNarratorAndRequestedMoodsExist() {
        for (NpcKind k : NpcKind.values()) {
            assertTrue(Glyphs.has(Art.portrait(NpcPortraits.generic(k))), "missing " + NpcPortraits.generic(k));
        }
        assertTrue(Glyphs.has(Art.portrait(NpcPortraits.NARRATOR)));
        // tutorial first dialog speaker (docs/modules/tutorial.md 8.2), not an NPC entity
        assertTrue(Glyphs.has(Art.portrait("deckhand")), "deckhand");
        for (String m : DialogueNode.MOODS) assertTrue(Glyphs.has(Art.portrait("brita." + m)), "brita." + m);
        List<String> missing = new ArrayList<>();
        for (DialogueDef d : dialogues.values()) {
            for (DialogueNode n : d.nodes().values()) {
                if (n.mood() == null) continue;
                String who = n.speaker() != null ? n.speaker() : d.npc();
                NpcDef npc = who == null ? null : npcs.get(who);
                if (npc == null) continue;
                if (!NpcPortraits.resolve(npc, n.mood()).equals(npc.portrait() + "." + n.mood())) {
                    missing.add(d.id() + "." + n.id() + " " + npc.portrait() + "." + n.mood());
                }
            }
        }
        assertEquals(List.of(), missing, "dialogue nodes whose mood has no portrait (run portraits.py --write-decl)");
    }
}
