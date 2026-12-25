package gg.resona.mob.content;

import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.content.ContentIssues;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.AbilityType;
import gg.resona.mob.model.BossPhase;
import gg.resona.mob.model.EquipSpec;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import net.kyori.adventure.key.Key;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cross-reference validation of mob content (pure; lookups are injected). */
public final class MobContentValidator {
    private MobContentValidator() {
    }

    /** Lookups into other content types and registries. */
    public interface Refs {
        boolean lootTable(String id);

        boolean item(String id);

        boolean effect(String id);

        /** Zone id known to the zone module or the fallback ring layout. */
        boolean zone(String id);

        boolean sound(Key key);

        boolean biome(String key);

        boolean world(String name);
    }

    public static void validate(Map<String, MobDef> mobs, Map<String, MobAffixDef> affixes,
                                Map<String, SpawnGroupDef> groups, Refs refs, ContentIssues issues) {
        for (MobDef m : mobs.values()) validateMob(m, mobs, affixes, refs, issues);
        for (MobAffixDef a : affixes.values()) {
            for (String ex : a.excludes()) {
                if (!affixes.containsKey(ex)) issues.error("mob_affixes:" + a.id() + ".excludes", "unknown affix '" + ex + "'");
            }
        }
        for (SpawnGroupDef g : groups.values()) validateGroup(g, mobs, refs, issues);
    }

    /** Checks the world boss schedule of {@code modules/mob.yml} against the loaded mob definitions. */
    public static void validateWorldBosses(List<String> scheduled, Map<String, MobDef> mobs, ContentIssues issues) {
        for (String id : scheduled) {
            MobDef m = mobs.get(id);
            if (m == null) {
                issues.error("modules/mob.yml:world-boss.bosses", "unknown mob '" + id + "'");
            } else if (m.rank() != MobRank.WORLD_BOSS) {
                issues.error("modules/mob.yml:world-boss.bosses", "mob '" + id + "' is not rank world_boss");
            }
        }
    }

    private static void validateMob(MobDef m, Map<String, MobDef> mobs, Map<String, MobAffixDef> affixes, Refs refs,
                                    ContentIssues issues) {
        String w = "mobs:" + m.id();
        for (MobRank r : MobRank.values()) {
            String t = m.loot().tables().get(r);
            if (t != null && !refs.lootTable(t)) issues.error(w + ".loot", "unknown loot table '" + t + "'");
        }
        if (m.loot().isEmpty() && m.rank() != MobRank.NORMAL && !m.tags().contains("duelist") && !gg.resona.mob.rule.RuleBook.bodies().contains(m.id())) {
            issues.warn(w + ".loot", "rank " + m.rank().name().toLowerCase() + " without a loot table drops nothing");
        }
        for (var e : m.equipment().entrySet()) {
            EquipSpec spec = e.getValue();
            if (spec.item() != null && !refs.item(spec.item())) {
                issues.error(w + ".equipment." + e.getKey().name().toLowerCase(), "unknown item '" + spec.item() + "'");
            }
        }
        for (String a : m.affixes()) {
            if (!affixes.containsKey(a)) issues.error(w + ".affixes", "unknown mob affix '" + a + "'");
        }
        if (!m.affixes().isEmpty() && m.rank() == MobRank.NORMAL) issues.warn(w + ".affixes", "normal mobs ignore fixed affixes");
        if (m.mount() != null) {
            MobDef mount = mobs.get(m.mount());
            if (mount == null) issues.error(w + ".mount", "unknown mob '" + m.mount() + "'");
            else if (mount.mount() != null || !mount.passengers().isEmpty() || mount.id().equals(m.id())) {
                issues.error(w + ".mount", "mount '" + m.mount() + "' must not have its own mount or passengers");
            }
        }
        for (String p : m.passengers()) {
            MobDef pd = mobs.get(p);
            if (pd == null) issues.error(w + ".passengers", "unknown mob '" + p + "'");
            else if (pd.mount() != null || !pd.passengers().isEmpty() || pd.id().equals(m.id())) {
                issues.error(w + ".passengers", "passenger '" + p + "' must not have its own mount or passengers");
            }
        }
        if (!m.silent() && (m.ambient() == null || m.hurt() == null || m.death() == null)) {
            issues.error(w + ".sounds", "every mob needs ambient/hurt/death sounds (or silent: true); "
                    + "the base entity is silenced and has no vanilla fallback");
        }
        for (var snd : new Object[]{m.ambient(), m.hurt(), m.death()}) {
            if (!(snd instanceof gg.resona.mob.model.SoundSpec ss)) continue;
            if (isVanillaMobVoice(ss.key())) {
                issues.error(w + ".sounds", "'" + ss.key().asString() + "' is a vanilla mob voice; mobs speak only "
                        + "with custom resona:mob.<family>.<event> sounds (tools/pack/gen/mob_sounds.py)");
            } else if (!refs.sound(ss.key())) {
                issues.error(w + ".sounds", "unknown sound '" + ss.key().asString() + "'");
            }
        }
        List<AbilityDef> all = new ArrayList<>(m.abilities());
        if (m.boss() != null) for (BossPhase p : m.boss().phases()) all.addAll(p.abilities());
        for (AbilityDef a : all) {
            String aw = w + ".abilities." + a.id();
            if (a.effect() != null && !refs.effect(a.effect().id())) {
                issues.error(aw + ".effect", "unknown status effect '" + a.effect().id() + "'");
            }
            if (a.summon() != null) {
                MobDef s = mobs.get(a.summon());
                if (s == null) issues.error(aw + ".summon", "unknown mob '" + a.summon() + "'");
                else if (s.isBoss()) issues.error(aw + ".summon", "bosses cannot be summoned");
                else if (s.id().equals(m.id()) && a.type() == AbilityType.SUMMON) {
                    issues.warn(aw + ".summon", "summoning itself; omit summon to create echoes instead");
                }
            }
            if ((a.type() == AbilityType.SUMMON || a.type() == AbilityType.SHIELD_PHASE) && a.summon() == null && m.isBoss()) {
                issues.error(aw + ".summon", "bosses must name the mob they summon (echo copies of a boss are not allowed)");
            }
        }
    }

    private static void validateGroup(SpawnGroupDef g, Map<String, MobDef> mobs, Refs refs, ContentIssues issues) {
        String w = "spawn_groups:" + g.id();
        if (g.zone() != null && !refs.zone(g.zone())) issues.error(w + ".zone", "unknown zone '" + g.zone() + "'");
        if (g.world() != null && !refs.world(g.world())) issues.warn(w + ".world", "world '" + g.world() + "' is not loaded");
        int bosses = 0;
        for (String id : g.mobs().keySet()) {
            MobDef m = mobs.get(id);
            if (m == null) {
                issues.error(w + ".mobs", "unknown mob '" + id + "'");
                continue;
            }
            if (m.rank() == MobRank.WORLD_BOSS) issues.error(w + ".mobs", "world boss '" + id + "' is spawned by the world boss schedule, not a group");
            if (m.isBoss()) bosses++;
        }
        if (bosses > 0 && g.anchors().isEmpty()) issues.error(w + ".anchors", "boss spawn groups need an arena anchor");
        if (bosses > 0 && g.maxAlive() > g.anchors().size()) {
            issues.warn(w + ".max_alive", "more bosses than anchors; several bosses may share an arena");
        }
        for (String b : g.biomes()) if (!refs.biome(b)) issues.error(w + ".biomes", "unknown biome '" + b + "'");
        if (g.perPlayer() > g.maxAlive()) issues.warn(w + ".per_player", "per_player exceeds max_alive and is capped by it");
    }

    /** A vanilla creature sound ({@code minecraft:entity.*}): custom mobs must never sound like vanilla mobs. */
    public static boolean isVanillaMobVoice(net.kyori.adventure.key.Key key) {
        return net.kyori.adventure.key.Key.MINECRAFT_NAMESPACE.equals(key.namespace()) && key.value().startsWith("entity.");
    }
}
