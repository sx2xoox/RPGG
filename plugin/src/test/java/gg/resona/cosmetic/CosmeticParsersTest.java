package gg.resona.cosmetic;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentParser;
import gg.resona.cosmetic.content.DyeParser;
import gg.resona.cosmetic.content.MountParser;
import gg.resona.cosmetic.content.PetParser;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.model.MountDef;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.cosmetic.model.Source;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticParsersTest {

    private static <T> T parse(ContentParser<T> parser, String yaml, ContentIssues issues) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(yaml);
        return parser.parse("x", y.getConfigurationSection("x"), new ContentContext(issues));
    }

    private static List<String> messages(ContentIssues issues) {
        return issues.all().stream().map(i -> i.message()).toList();
    }

    @Test
    void parsesAPet() throws Exception {
        ContentIssues issues = new ContentIssues();
        PetDef p = parse(new PetParser(), """
                x:
                  name: 시험 새
                  description: [한 줄]
                  rarity: rare
                  region: tundra
                  item: pet_x
                  model: pet/x
                  frames: [pet/x, pet/x_b]
                  frame-ticks: 6
                  movement: hover
                  scale: 0.7
                  height: 1.4
                  offset: [0.9, -0.5]
                  speed: 0.5
                  sound: entity.parrot.ambient
                  order: 3
                  sources:
                    - {type: drop, table: zone_tundra_boss}
                    - {type: achievement, id: explore_tundra}
                    - {type: tokens, cost: 30}
                """, issues);
        assertEquals(List.of(), messages(issues));
        assertNotNull(p);
        assertEquals(PetDef.Movement.HOVER, p.movement());
        assertEquals(2, p.frames().size());
        assertEquals(0.9, p.side(), 1e-9);
        assertEquals(30, p.tokenCost());
        Source ach = p.sources().get(1);
        assertEquals(Source.Type.ACHIEVEMENT, ach.type());
        assertEquals(1, ach.number(), "achievement tier defaults to 1");
    }

    @Test
    void rejectsBadPets() throws Exception {
        ContentIssues issues = new ContentIssues();
        parse(new PetParser(), """
                x:
                  name: 아주아주아주아주아주긴이름의펫
                  rarity: common
                  region: moon
                  item: pet_x
                  model: Pet/X
                  frames: [pet/x, pet/x, pet/x, pet/x, pet/x]
                  frame-ticks: 1
                  movement: walk
                  offset: [0.1, 0.1]
                  sources:
                    - {type: tokens, cost: 999}
                    - {type: drop}
                    - {type: bribe}
                """, issues);
        List<String> m = messages(issues);
        assertTrue(m.stream().anyMatch(s -> s.startsWith("name longer")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("unknown region")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("invalid model path")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("frames needs")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("frame-ticks")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("offset must be within")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("token cost")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.contains("source needs 'table'")), m.toString());
        assertTrue(m.stream().anyMatch(s -> s.startsWith("unknown source type")), m.toString());
    }

    @Test
    void parsesAMountAndRefusesPerMountSpeed() throws Exception {
        ContentIssues issues = new ContentIssues();
        MountDef m = parse(new MountParser(), """
                x:
                  name: 시험 말
                  rarity: epic
                  region: any
                  item: mount_x
                  model: mount/x
                  stride: [mount/x_a, mount/x_b]
                  scale: 1.1
                  seat: 1.0
                  sources:
                    - {type: reputation, faction: wildbloom, rank: 6}
                    - {type: season, season: s1_first_frost, tier: 18}
                """, issues);
        assertEquals(List.of(), messages(issues));
        assertEquals(1.1, m.scale(), 1e-9);
        assertEquals(6, m.sources().get(0).number());
        assertEquals(0.26 * 42.16, MountDef.blocksPerSecond(0.26), 1e-9);

        // speed and jump are shared by every mount (GDD 0: one fastest mount would be the only right answer)
        ContentIssues bad = new ContentIssues();
        parse(new MountParser(), """
                x:
                  name: 너무 빠른 말
                  rarity: common
                  region: any
                  item: mount_x
                  model: mount/x
                  stride: [mount/x_a, mount/x_b]
                  speed: 0.3
                  jump: 0.9
                  sources: [{type: starter}]
                """, bad);
        assertTrue(messages(bad).stream().anyMatch(s -> s.startsWith("speed is shared")), messages(bad).toString());
        assertTrue(messages(bad).stream().anyMatch(s -> s.startsWith("jump is shared")), messages(bad).toString());
    }

    @Test
    void parsesADye() throws Exception {
        ContentIssues issues = new ContentIssues();
        DyeDef d = parse(new DyeParser(), """
                x:
                  name: 시험 염료
                  rarity: common
                  region: any
                  family: blue
                  color: "#415a92"
                  ramp: dye_indigo
                  tone: 2
                  item: dye_x
                  sources: [{type: craft, recipe: alch_dye_x}]
                """, issues);
        assertEquals(List.of(), messages(issues));
        assertEquals(0x415a92, d.color());
        assertEquals("#415a92", d.hex());
        assertEquals(DyeDef.Family.BLUE, d.family());

        ContentIssues bad = new ContentIssues();
        parse(new DyeParser(), """
                x:
                  name: 나쁜 염료
                  rarity: common
                  region: any
                  family: blue
                  color: blue
                  ramp: dye_indigo
                  tone: 9
                  item: dye_x
                  sources: [{type: starter}]
                """, bad);
        assertTrue(messages(bad).contains("color must be #rrggbb"), messages(bad).toString());
        assertTrue(messages(bad).contains("tone must be 0..7"), messages(bad).toString());
    }
}
