package gg.resona.dungeon;

import gg.resona.core.content.ContentIssues;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ModifierEffect;
import gg.resona.dungeon.content.StyleRole;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.content.ThemeStyle;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundledContentTest {

    @Test
    void parsesWithoutErrors() {
        BundledRiftContent c = BundledRiftContent.get();
        List<String> errors = new ArrayList<>();
        for (ContentIssues.Issue i : c.issues.all()) errors.add(i.toString());
        assertEquals(List.of(), errors);
        assertEquals(7, c.themes.size());
        assertTrue(c.modifiers.size() >= 5);
    }

    @Test
    void requiredModifiersExist() {
        Map<String, ModifierDef> m = BundledRiftContent.get().modifiers;
        assertEquals("화염 지대", m.get("fire_zones").name());
        assertEquals("분열", m.get("splitting").name());
        assertEquals("강철 피부", m.get("iron_skin").name());
        assertEquals("가속", m.get("haste").name());
        assertEquals("저주받은 회복", m.get("cursed_healing").name());
        assertEquals(1, m.get("fire_zones").effects(ModifierEffect.FireZones.class).size());
        assertEquals("splitting", m.get("splitting").effects(ModifierEffect.MobAffix.class).getFirst().affix());
        assertTrue(m.get("iron_skin").effects(ModifierEffect.MobDamageTaken.class).getFirst().multiplier() < 1);
        assertTrue(m.get("haste").effects(ModifierEffect.MobSpeed.class).getFirst().bonus() > 0);
        assertTrue(m.get("cursed_healing").effects(ModifierEffect.PlayerHealing.class).getFirst().multiplier() < 1);
    }

    @Test
    void oneThemePerZoneAndKnownZones() {
        Set<String> zones = BundledRiftContent.sections("zones").keySet();
        Set<String> used = new HashSet<>();
        for (ThemeDef t : BundledRiftContent.get().themes.values()) {
            assertTrue(zones.contains(t.zone()), t.id() + " zone " + t.zone());
            assertTrue(used.add(t.zone()), "two themes for zone " + t.zone());
        }
    }

    @Test
    void mobPoolsReferenceGroundMobs() {
        Map<String, ConfigurationSection> mobs = BundledRiftContent.sections("mobs");
        Set<EntityType> forbidden = Set.of(EntityType.ENDERMAN, EntityType.PHANTOM, EntityType.VEX, EntityType.SHULKER, EntityType.GHAST,
                EntityType.HAPPY_GHAST, EntityType.ENDER_DRAGON, EntityType.WITHER);
        for (ThemeDef t : BundledRiftContent.get().themes.values()) {
            List<String> all = new ArrayList<>(t.normals());
            all.addAll(t.elites());
            all.addAll(t.guardians().keySet());
            for (String id : all) {
                ConfigurationSection m = mobs.get(id);
                assertTrue(m != null, t.id() + ": unknown mob " + id);
                EntityType e = EntityType.valueOf(m.getString("entity", "zombie").toUpperCase(Locale.ROOT));
                assertTrue(!forbidden.contains(e), t.id() + ": " + id + " is a " + e);
            }
            for (String g : t.guardians().keySet()) {
                assertEquals("boss", mobs.get(g).getString("rank"), t.id() + ": guardian " + g + " is not a boss");
            }
            for (String id : t.normals()) {
                String rank = mobs.get(id).getString("rank", "normal");
                assertTrue(rank.equals("normal"), t.id() + ": normal pool has " + id + " (" + rank + ")");
            }
            assertTrue(t.normals().size() >= 3 && !t.elites().isEmpty() && !t.guardians().isEmpty());
        }
    }

    /** Each theme leads with its own rift guardian (content/mobs/12_rift_guardians.yml) and every guardian is used. */
    @Test
    void everyThemeHasItsOwnRiftGuardian() {
        Map<String, ConfigurationSection> mobs = BundledRiftContent.sections("mobs");
        Set<String> guardians = new HashSet<>();
        for (Map.Entry<String, ConfigurationSection> e : mobs.entrySet()) {
            if (e.getValue().getStringList("tags").contains("rift_guardian")) guardians.add(e.getKey());
        }
        assertTrue(guardians.size() >= 8, "rift guardians " + guardians);
        Set<String> used = new HashSet<>();
        Set<String> leads = new HashSet<>();
        for (ThemeDef t : BundledRiftContent.get().themes.values()) {
            String lead = null;
            int best = -1;
            for (Map.Entry<String, Integer> g : t.guardians().entrySet()) {
                if (g.getValue() > best) { best = g.getValue(); lead = g.getKey(); }
                if (guardians.contains(g.getKey())) used.add(g.getKey());
            }
            assertTrue(guardians.contains(lead), t.id() + " leads with " + lead);
            assertTrue(leads.add(lead), "two themes lead with " + lead);
        }
        assertEquals(guardians, used, "unused rift guardians");
    }

    @Test
    void affixesAndParticlesExist() {
        Set<String> affixes = BundledRiftContent.sections("mob_affixes").keySet();
        for (ModifierDef m : BundledRiftContent.get().modifiers.values()) {
            for (ModifierEffect.MobAffix a : m.effects(ModifierEffect.MobAffix.class)) {
                assertTrue(affixes.contains(a.affix()), m.id() + ": affix " + a.affix());
            }
            Material fb = Material.matchMaterial(m.fallback());
            assertTrue(fb != null && !fb.isLegacy(), m.id() + " fallback " + m.fallback());
            for (String ex : m.excludes()) assertTrue(BundledRiftContent.get().modifiers.containsKey(ex), m.id() + " excludes " + ex);
        }
        for (ThemeDef t : BundledRiftContent.get().themes.values()) {
            if (t.ambient() == null) continue;
            Particle p = Particle.valueOf(t.ambient());
            assertTrue(p.name().equals(t.ambient()), t.id() + " ambient particle");
        }
    }

    @Test
    void stylesUseRealBlocks() {
        for (ThemeDef t : BundledRiftContent.get().themes.values()) {
            ThemeStyle s = t.style();
            for (StyleRole r : StyleRole.values()) {
                if (r.required) assertTrue(s.has(r), t.id() + " misses " + r.key());
                for (ThemeStyle.Entry e : s.entries(r)) {
                    Material m = Material.matchMaterial(ThemeStyle.baseName(e.block()));
                    assertTrue(m != null && BundledRiftContent.isBlock(m.name()), t.id() + "." + r.key() + ": " + e.block());
                }
            }
            assertEquals(4, s.entries(StyleRole.PUZZLE).size(), t.id() + " puzzle colours");
        }
    }
}
