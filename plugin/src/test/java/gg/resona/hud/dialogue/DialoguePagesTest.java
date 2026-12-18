package gg.resona.hud.dialogue;

import gg.resona.ui.screen.text.FontMetrics;
import gg.resona.ui.screen.text.Span;
import gg.resona.ui.screen.text.TextLayout;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Measured Korean wrapping into 3-line pages, typewriter cuts, and every NPC line of the content at box width. */
class DialoguePagesTest {

    private static final FontMetrics.Face BODY = FontMetrics.bundled().body();

    private static List<Span> text(String s) {
        return List.of(Span.of(s, NamedTextColor.WHITE));
    }

    @Test
    void wrapsByMeasuredWidthIntoThreeLinePages() {
        String s = "배에서 막 내렸어요? 얼굴이 하얗네. 첫 배는 다들 그래요. 바닥이 안 흔들려서 오히려 어지럽죠. "
                + "나는 미라예요. 저 등대 불 지키는 사람. 이백 년 동안 한 번도 안 꺼진 불이에요. …뭐예요, 그 눈은.";
        List<List<TextLayout.Line>> pages = DialoguePages.paginate(text(s), BODY, DialogueLayout.BODY_W);
        assertTrue(pages.size() >= 2, "pages " + pages.size());
        StringBuilder all = new StringBuilder();
        for (List<TextLayout.Line> page : pages) {
            assertTrue(page.size() <= DialogueLayout.LINES_PER_PAGE);
            for (TextLayout.Line l : page) {
                assertTrue(l.width() <= DialogueLayout.BODY_W, l.plain() + " " + l.width());
                assertEquals(BODY.width(l.plain()), l.width(), "width is measured: " + l.plain());
                all.append(l.plain()).append(' ');
            }
        }
        // nothing lost (spaces aside)
        assertEquals(s.replace(" ", ""), all.toString().replace(" ", ""));
    }

    @Test
    void emptyTextIsOneEmptyPageAndBlankLinesAreTrimmed() {
        assertEquals(List.of(List.of()), DialoguePages.paginate(text(""), BODY, DialogueLayout.BODY_W));
        List<List<TextLayout.Line>> p = DialoguePages.paginate(text("\n\n가\n\n"), BODY, DialogueLayout.BODY_W);
        assertEquals(1, p.size());
        assertEquals("가", p.getFirst().getFirst().plain());
        assertEquals(1, p.getFirst().size());
    }

    @Test
    void typewriterCutKeepsStylesAndCounts() {
        List<Span> spans = List.of(Span.of("안녕 ", NamedTextColor.WHITE), Span.of("여행자", NamedTextColor.GOLD));
        List<TextLayout.Line> page = DialoguePages.paginate(spans, BODY, DialogueLayout.BODY_W).getFirst();
        assertEquals(6, DialoguePages.length(page));
        assertEquals('여', DialoguePages.codePointAt(page, 3));
        assertEquals(-1, DialoguePages.codePointAt(page, 6));
        List<TextLayout.Line> cut = DialoguePages.cut(page, 4, BODY);
        assertEquals("안녕 여", cut.getFirst().plain());
        assertEquals(BODY.width("안녕 여"), cut.getFirst().width());
        assertEquals(NamedTextColor.GOLD, cut.getFirst().spans().getLast().color());
        assertTrue(DialoguePages.cut(page, 0, BODY).isEmpty());
    }

    /** Every NPC line in content/dialogues, at the portrait layout width: lines fit, pages hold 3 lines. */
    @Test
    void everyNpcLineFitsTheBox() throws Exception {
        Map<Integer, Integer> histogram = new TreeMap<>();
        List<String> texts = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/content/dialogues"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
                for (String d : y.getKeys(false)) {
                    ConfigurationSection nodes = y.getConfigurationSection(d + ".nodes");
                    if (nodes == null) continue;
                    for (String n : nodes.getKeys(false)) {
                        String t = nodes.getString(n + ".text");
                        if (t != null && !t.isBlank()) texts.add(t);
                    }
                }
            }
        }
        assertTrue(texts.size() > 50, "found " + texts.size() + " lines");
        int worst = 0;
        for (String t : texts) {
            String plain = t.replaceAll("<newline>|<br>", "\n").replaceAll("<[^>]+>", "");
            List<List<TextLayout.Line>> pages = DialoguePages.paginate(text(plain), BODY, DialogueLayout.BODY_W);
            assertFalse(pages.isEmpty());
            for (List<TextLayout.Line> page : pages) {
                assertTrue(page.size() <= 3);
                for (TextLayout.Line l : page) assertTrue(l.width() <= DialogueLayout.BODY_W, l.plain());
            }
            histogram.merge(pages.size(), 1, Integer::sum);
            worst = Math.max(worst, pages.size());
        }
        System.out.println("[hud dialogue] " + texts.size() + " NPC lines, pages per line at width "
                + DialogueLayout.BODY_W + ": " + histogram);
        assertTrue(worst <= 4, "a line needs " + worst + " pages: " + histogram);
    }
}
