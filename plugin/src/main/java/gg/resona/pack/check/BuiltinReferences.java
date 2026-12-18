package gg.resona.pack.check;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.SkillService;
import gg.resona.core.text.Glyphs;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.EquipSpec;
import gg.resona.mob.model.MobDef;
import gg.resona.npc.model.Equipment;
import gg.resona.npc.model.NpcDef;
import gg.resona.pack.PackService;
import gg.resona.clazz.skill.SkillDef;

import java.util.ArrayList;
import java.util.List;

/**
 * Reference providers for {@code /rpgpack check} built from the public content of other modules: item models,
 * equipment assets and tooltip styles (items), skill icons (skills), NPC-worn models and role glyphs (npcs),
 * mob-worn models, projectile models and nameplate glyphs (mobs), the
 * fonts {@code glyphs.json} points into, and glyph names code asked for at runtime that the glyph table lacks.
 * Each provider reads the live registries when the check runs, so a content reload is reflected immediately.
 */
public final class BuiltinReferences {

    private BuiltinReferences() {
    }

    public static void register(ResonaPlugin plugin, PackService pack) {
        pack.addReferenceSource("items", () -> items(plugin));
        pack.addReferenceSource("skills", () -> skills(plugin));
        pack.addReferenceSource("npcs", () -> npcs(plugin));
        pack.addReferenceSource("mobs", () -> mobs(plugin));
        pack.addReferenceSource("glyph_fonts", BuiltinReferences::glyphFonts);
        pack.addReferenceSource("runtime_glyphs", BuiltinReferences::runtimeGlyphs);
    }

    static List<PackReference> items(ResonaPlugin plugin) {
        List<PackReference> out = new ArrayList<>();
        plugin.content().registry("items").ifPresent(reg -> {
            boolean any = false;
            for (Object o : reg.all()) {
                if (!(o instanceof ItemDef d)) continue;
                any = true;
                String origin = "items:" + d.id();
                if (d.model() != null && !d.model().isBlank()) out.add(PackReference.model(d.model(), origin));
                if (d.equipmentAsset() != null && !d.equipmentAsset().isBlank()) {
                    out.add(new PackReference(PackReference.Kind.EQUIPMENT, d.equipmentAsset(), origin));
                }
            }
            if (any) {
                // ItemStacks render every item with tooltip_style resona:<rarity> (set pieces: resona:set)
                for (Rarity r : Rarity.values()) out.add(new PackReference(PackReference.Kind.TOOLTIP_STYLE, r.id(), "rarity:" + r.id()));
                out.add(new PackReference(PackReference.Kind.TOOLTIP_STYLE, "set", "rarity:set"));
            }
        });
        return out;
    }

    static List<PackReference> skills(ResonaPlugin plugin) {
        List<PackReference> out = new ArrayList<>();
        plugin.services().find(SkillService.class).ifPresent(skills -> {
            for (SkillDef d : skills.all()) {
                if (d.icon() != null && !d.icon().isBlank()) out.add(PackReference.model(d.icon(), "skills:" + d.id()));
            }
        });
        return out;
    }

    static List<PackReference> npcs(ResonaPlugin plugin) {
        List<PackReference> out = new ArrayList<>();
        plugin.content().registry("npcs").ifPresent(reg -> {
            for (Object o : reg.all()) {
                if (!(o instanceof NpcDef d)) continue;
                String origin = "npcs:" + d.id();
                for (var e : d.equipment().entrySet()) {
                    Equipment eq = e.getValue();
                    if (eq.kind() == Equipment.Kind.MODEL && eq.value() != null && !eq.value().isBlank()) {
                        out.add(PackReference.model(eq.value(), origin + "." + e.getKey().name().toLowerCase(java.util.Locale.ROOT)));
                    }
                }
                if (d.roleIcon() != null && !d.roleIcon().isBlank()) {
                    out.add(new PackReference(PackReference.Kind.GLYPH, d.roleIcon(), origin + ".icon"));
                }
            }
        });
        return out;
    }

    static List<PackReference> mobs(ResonaPlugin plugin) {
        List<PackReference> out = new ArrayList<>();
        plugin.content().registry("mobs").ifPresent(reg -> {
            for (Object o : reg.all()) {
                if (!(o instanceof MobDef d)) continue;
                String origin = "mobs:" + d.id();
                for (var e : d.equipment().entrySet()) {
                    EquipSpec eq = e.getValue();
                    if (eq != null && eq.model() != null && !eq.model().isBlank()) {
                        out.add(PackReference.model(eq.model(), origin + "." + e.getKey().name().toLowerCase(java.util.Locale.ROOT)));
                    }
                }
                if (d.attackModel() != null && !d.attackModel().isBlank()) {
                    out.add(PackReference.model(d.attackModel(), origin + ".attack"));
                }
                for (AbilityDef a : d.abilities()) {
                    if (a.model() != null && !a.model().isBlank()) out.add(PackReference.model(a.model(), origin + "." + a.id()));
                }
                if (d.icon() != null && !d.icon().isBlank()) {
                    out.add(new PackReference(PackReference.Kind.GLYPH, d.icon(), origin + ".icon"));
                }
            }
        });
        return out;
    }

    static List<PackReference> glyphFonts() {
        List<PackReference> out = new ArrayList<>();
        for (String name : Glyphs.names()) {
            out.add(new PackReference(PackReference.Kind.FONT, Glyphs.get(name).font().asString(), "glyphs.json:" + name));
        }
        return out;
    }

    static List<PackReference> runtimeGlyphs() {
        List<PackReference> out = new ArrayList<>();
        for (String name : Glyphs.missing()) out.add(new PackReference(PackReference.Kind.GLYPH, name, "runtime"));
        return out;
    }
}
