package gg.resona.dungeon;

import gg.resona.ResonaPlugin;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.content.ContentIssues;
import gg.resona.dungeon.build.BuildPlan;
import gg.resona.dungeon.build.RiftBuilder;
import gg.resona.dungeon.content.ModifierDef;
import gg.resona.dungeon.content.ModifierEffect;
import gg.resona.dungeon.content.ThemeDef;
import gg.resona.dungeon.layout.LayoutGenerator;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.mob.model.MobDef;
import gg.resona.zone.ZoneService;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.EntityType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Cross-reference checks of rift content against mobs, affixes, zones, loot tables and the block registry. */
final class RiftValidator {

    /** Mobs that teleport, phase through walls or outgrow the rooms leave sealed rooms; rifts never spawn them. */
    static final Set<EntityType> FORBIDDEN = Set.of(EntityType.ENDERMAN, EntityType.PHANTOM, EntityType.VEX, EntityType.SHULKER,
            EntityType.GHAST, EntityType.HAPPY_GHAST, EntityType.ENDER_DRAGON, EntityType.WITHER);

    private RiftValidator() {
    }

    static void validate(ResonaPlugin plugin, Map<String, ThemeDef> themes, Map<String, ModifierDef> modifiers,
                         RiftConfig config, ContentIssues issues) {
        MobService mobs = plugin.services().find(MobService.class).orElse(null);
        ZoneService zones = plugin.services().find(ZoneService.class).orElse(null);
        ItemService items = plugin.services().find(ItemService.class).orElse(null);

        if (themes.isEmpty()) issues.error("rifts", "no rift themes: the gate cannot open");
        for (ThemeDef t : themes.values()) {
            String w = "rifts/" + t.id();
            if (mobs != null) {
                for (String id : t.normals()) mob(mobs, id, w + ".mobs.normal", null, issues);
                for (String id : t.elites()) mob(mobs, id, w + ".mobs.elite", null, issues);
                for (String id : t.guardians().keySet()) mob(mobs, id, w + ".mobs.guardians", MobRank.BOSS, issues);
            }
            if (zones != null && zones.zone(t.zone()).isEmpty()) issues.error(w + ".zone", "unknown zone '" + t.zone() + "'");
            if (t.ambient() != null) {
                try {
                    Particle p = Particle.valueOf(t.ambient());
                    if (p.getDataType() != Void.class) issues.error(w + ".ambient", "particle " + t.ambient() + " needs data; pick a plain particle");
                } catch (IllegalArgumentException e) {
                    issues.error(w + ".ambient", "unknown particle '" + t.ambient() + "'");
                }
            }
            blocks(t, config, w, issues);
        }

        for (ModifierDef m : modifiers.values()) {
            String w = "rift_modifiers/" + m.id();
            for (ModifierEffect.MobAffix a : m.effects(ModifierEffect.MobAffix.class)) {
                if (mobs != null && mobs.affix(a.affix()).isEmpty()) issues.error(w + ".effects", "unknown mob affix '" + a.affix() + "'");
            }
            Material fb = Material.matchMaterial(m.fallback());
            if (fb == null || !fb.isItem() || fb.isAir()) issues.warn(w + ".fallback", "not an item: '" + m.fallback() + "', paper is used");
            for (String ex : m.excludes()) {
                if (!modifiers.containsKey(ex)) issues.warn(w + ".excludes", "unknown modifier '" + ex + "'");
            }
        }
        for (String forced : config.forcedModifiers()) {
            if (!modifiers.containsKey(forced)) issues.error("modules/dungeon.yml modifiers.force", "unknown modifier '" + forced + "'");
        }
        if (modifiers.size() < config.modifierCount()) {
            issues.warn("rift_modifiers", modifiers.size() + " modifiers for " + config.modifierCount() + " weekly picks");
        }

        if (items != null) {
            Map<String, String> tables = new LinkedHashMap<>();
            tables.put("guardian", config.guardianTable());
            tables.put("overtime", config.overtimeTable());
            tables.put("normal", config.normalTable());
            tables.put("elite", config.eliteTable());
            tables.put("treasure", config.treasureTable());
            tables.put("puzzle", config.puzzleTable());
            for (Map.Entry<String, String> e : tables.entrySet()) {
                if (!items.hasLootTable(e.getValue())) {
                    issues.error("modules/dungeon.yml rewards.tables." + e.getKey(), "unknown loot table '" + e.getValue() + "'");
                }
            }
        }
    }

    private static void mob(MobService mobs, String id, String where, MobRank rank, ContentIssues issues) {
        MobDef d = mobs.def(id).orElse(null);
        if (d == null) {
            issues.error(where, "unknown mob '" + id + "'");
            return;
        }
        if (FORBIDDEN.contains(d.entity())) issues.error(where, "mob '" + id + "' (" + d.entity() + ") teleports or phases out of sealed rooms");
        if (rank != null && d.rank() != rank) issues.warn(where, "guardian '" + id + "' is rank " + d.rank() + ", expected " + rank);
    }

    /** Builds the theme once and checks every block string the builder can emit for it. */
    private static void blocks(ThemeDef t, RiftConfig config, String where, ContentIssues issues) {
        try {
            for (long seed : new long[]{1, 2}) {
                RiftLayout layout = LayoutGenerator.generate(seed, config.layout());
                BuildPlan plan = new BuildPlan();
                RiftBuilder.build(layout, t.style(), plan);
                plan.seal();
                for (String block : plan.palette()) {
                    try {
                        Bukkit.createBlockData(block);
                    } catch (IllegalArgumentException e) {
                        issues.error(where + ".style", "invalid block state '" + block + "'");
                    }
                }
            }
            // states placed at runtime (seals, levers, chest)
            for (String block : List.of(RiftBuilder.lever(gg.resona.dungeon.layout.Side.NORTH, true),
                    RiftBuilder.chest(t.style(), gg.resona.dungeon.layout.Side.EAST),
                    RiftBuilder.seal(t.style(), gg.resona.dungeon.content.StyleRole.SEAL, true),
                    RiftBuilder.seal(t.style(), gg.resona.dungeon.content.StyleRole.BOSS_SEAL, false))) {
                try {
                    Bukkit.createBlockData(block);
                } catch (IllegalArgumentException e) {
                    issues.error(where + ".style", "invalid block state '" + block + "'");
                }
            }
        } catch (RuntimeException e) {
            issues.error(where, "layout or build failed: " + e);
        }
    }
}
