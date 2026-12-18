package gg.resona.cosmetic;

import gg.resona.cosmetic.companion.MountController;
import gg.resona.cosmetic.companion.PetController;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.model.PetDef;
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

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every {@code cosmetic.*} key the module uses exists in {@code lang/ko_kr/cosmetic.yml}, including the keys built
 * from enums and content (kinds, refusals, dismount reasons, regions, dye families); palette colours only; no 해요체.
 */
class CosmeticLangKeysTest {

    private static final Path SOURCES = Path.of("src/main/java/gg/resona/cosmetic");
    private static final Path LANG = Path.of("src/main/resources/lang/ko_kr/cosmetic.yml");
    private static final Pattern LITERAL = Pattern.compile("\"(cosmetic\\.[a-z0-9_.]+)\"");
    /** Ids that are data keys, not lang keys. */
    private static final Set<String> NOT_LANG = Set.of("cosmetic.collection", "cosmetic.wardrobe", "cosmetic.companion");

    @Test
    void everyKeyExistsAndColoursArePalette() throws Exception {
        YamlConfiguration lang = new YamlConfiguration();
        lang.loadFromString(Files.readString(LANG, StandardCharsets.UTF_8));
        Set<String> used = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) if (!m.group(1).endsWith(".") && !NOT_LANG.contains(m.group(1))) used.add(m.group(1));
            }
        }
        assertTrue(used.size() > 120, "scan found " + used.size());
        for (Kind k : Kind.values()) {
            used.add("cosmetic.kind." + k.id());
            used.add("cosmetic.grant." + k.id());
            used.add("cosmetic.unlock.learned." + k.id());
            used.add("cosmetic.collection.lore." + k.id());
        }
        for (PetController.Result r : PetController.Result.values()) {
            if (r != PetController.Result.OK) used.add("cosmetic.pet.refuse." + r.name().toLowerCase(Locale.ROOT));
        }
        for (PetDef.Movement m : PetDef.Movement.values()) used.add("cosmetic.pet.move." + m.name().toLowerCase(Locale.ROOT));
        for (MountController.Refusal r : MountController.Refusal.values()) used.add("cosmetic.mount.refuse." + r.name().toLowerCase(Locale.ROOT));
        for (MountController.Reason r : MountController.Reason.values()) used.add("cosmetic.mount.down." + r.id());
        for (CosmeticService.Exchange e : CosmeticService.Exchange.values()) {
            if (e != CosmeticService.Exchange.OK) used.add("cosmetic.exchange." + e.id());
        }
        for (DyeDef.Family f : DyeDef.Family.values()) used.add("cosmetic.dye_family." + f.id());
        for (String r : List.of("fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "harbor", "any")) {
            used.add("cosmetic.region." + r);
        }
        for (String r : List.of("normal", "elite", "boss")) used.add("cosmetic.source.rank." + r);
        for (String n : List.of("wardrobe", "pets", "mounts", "collection")) {
            used.add("cosmetic.npc." + n);
            used.add("cosmetic.npc." + n + "_tip");
        }
        for (String shop : CosmeticConfig.defaults().npcShops().values()) {
            used.add("cosmetic.npc.shop." + shop);
            used.add("cosmetic.npc.shop." + shop + "_tip");
        }
        List<String> missing = new ArrayList<>();
        for (String k : used) if (!lang.contains(k) || lang.isConfigurationSection(k)) missing.add(k);
        assertTrue(missing.isEmpty(), "missing: " + missing);

        Pattern forbidden = Pattern.compile("<#|<color|<gradient|&[0-9a-fk-or]|§");
        List<String> bad = new ArrayList<>();
        for (String k : lang.getKeys(true)) {
            if (lang.isConfigurationSection(k)) continue;
            String v = lang.getString(k, "");
            if (forbidden.matcher(v).find() || v.contains("해요") || v.contains("세요")) bad.add(k);
        }
        assertTrue(bad.isEmpty(), bad.toString());
    }
}
