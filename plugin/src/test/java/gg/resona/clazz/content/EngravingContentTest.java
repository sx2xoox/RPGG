package gg.resona.clazz.content;

import gg.resona.clazz.build.EngravingApplier;
import gg.resona.clazz.build.EngravingDef;
import gg.resona.clazz.build.EngravingValidator;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.core.content.ContentManager;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bundled engravings parse, validate, and cover every skill with 3-4 choices (docs/modules/diversity_builds.md §1). */
class EngravingContentTest {

    static Map<String, EngravingDef> load(ContentIssues issues) throws Exception {
        ContentContext ctx = new ContentContext(issues);
        EngravingParser parser = new EngravingParser(new SkillParser(new FxParser(k -> true)));
        Map<String, EngravingDef> out = new LinkedHashMap<>();
        List<Path> files;
        try (Stream<Path> s = Files.walk(BundledClassContent.ROOT.resolve("engravings"))) {
            files = s.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
        for (Path f : files) {
            ctx.setFile("engravings/" + f.getFileName());
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString(Files.readString(f, StandardCharsets.UTF_8));
            for (String id : y.getKeys(false)) {
                if (!ContentManager.ID_PATTERN.matcher(id).matches()) issues.error("engravings:" + id, "invalid id");
                if (out.containsKey(id)) issues.error("engravings:" + id, "duplicate id");
                ConfigurationSection sec = y.getConfigurationSection(id);
                if (sec != null) out.put(id, parser.parse(id, sec, ctx));
            }
        }
        return out;
    }

    @Test
    void bundledEngravingsAreValid() throws Exception {
        BundledClassContent c = BundledClassContent.get();
        ContentIssues issues = new ContentIssues();
        Map<String, EngravingDef> all = load(issues);
        EngravingValidator.validate(all, c.skills, c.effects::containsKey, issues);
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList(), "engraving content issues");
    }

    @Test
    void everySkillHasThreeOrFourChoicesOfMixedKinds() throws Exception {
        BundledClassContent c = BundledClassContent.get();
        Map<String, EngravingDef> all = load(new ContentIssues());
        Map<String, List<EngravingDef>> bySkill = new HashMap<>();
        for (EngravingDef e : all.values()) if (!e.hidden()) bySkill.computeIfAbsent(e.skill(), k -> new ArrayList<>()).add(e);
        List<String> bad = new ArrayList<>();
        for (SkillDef s : c.skills.values()) {
            List<EngravingDef> list = bySkill.getOrDefault(s.id(), List.of());
            boolean ultimate = s.tags().contains("ultimate");
            int min = ultimate ? 2 : 3;
            if (list.size() < min || list.size() > EngravingDef.MAX_PER_SKILL) bad.add(s.id() + "=" + list.size());
            if (list.stream().map(EngravingDef::kind).distinct().count() < 2) bad.add(s.id() + " has one kind only");
            if (list.stream().noneMatch(e -> e.tier() == 1) && !ultimate) bad.add(s.id() + " has no tier 1 engraving");
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void everyEngravingChangesTheSkill() throws Exception {
        BundledClassContent c = BundledClassContent.get();
        for (EngravingDef e : load(new ContentIssues()).values()) {
            SkillDef base = c.skills.get(e.skill());
            SkillDef out = EngravingApplier.apply(base, e, d -> d.description());
            assertTrue(!out.equals(base), e.id() + " leaves " + base.id() + " unchanged");
            assertTrue(out.description().size() > base.description().size(), e.id() + " adds its description lines");
        }
    }

    /** A dagger skill takes the dagger wording and changes; the bow keeps its own. */
    @Test
    void engravingsFollowTheHeldWeapon() throws Exception {
        EngravingDef e = load(new ContentIssues()).get("piercing_shot_frost");
        EngravingDef blades = e.forFamily(gg.resona.item.model.WeaponType.DAGGERS);
        assertTrue(e != blades);
        assertEquals(e.id(), blades.id());
        assertEquals(e, e.forFamily(gg.resona.item.model.WeaponType.BOW));
        SkillDef dive = gg.resona.clazz.build.EngravingApplier.apply(BundledClassContent.get().skills.get("piercing_shot").forFamily(gg.resona.item.model.WeaponType.DAGGERS), blades, null);
        var dash = (gg.resona.clazz.skill.Delivery.Dash) dive.delivery();
        assertTrue(dash.pathActions().stream().anyMatch(a -> a instanceof gg.resona.clazz.skill.SkillAction.Status s && s.effect().equals("chill")),
                "everyone passed on the way is chilled");
    }
}
