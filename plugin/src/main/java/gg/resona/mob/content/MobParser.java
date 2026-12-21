package gg.resona.mob.content;

import gg.resona.combat.Element;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import gg.resona.mob.model.AbilityDef;
import gg.resona.mob.model.AttackStyle;
import gg.resona.mob.model.BossPhase;
import gg.resona.mob.model.BossSpec;
import gg.resona.mob.model.EquipSpec;
import gg.resona.mob.model.LevelRange;
import gg.resona.mob.model.LootSpec;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SoundSpec;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Parses {@code content/mobs/*.yml}. Cross references are checked by {@link MobContentValidator}. */
public final class MobParser implements ContentParser<MobDef> {

    private static final Map<String, EquipmentSlot> SLOTS = Map.of(
            "main_hand", EquipmentSlot.HAND, "off_hand", EquipmentSlot.OFF_HAND, "head", EquipmentSlot.HEAD,
            "chest", EquipmentSlot.CHEST, "legs", EquipmentSlot.LEGS, "feet", EquipmentSlot.FEET,
            "body", EquipmentSlot.BODY);

    private final Predicate<String> materialExists;

    /** @param materialExists whether a vanilla item material id exists (e.g. {@code Material.matchMaterial}) */
    public MobParser(Predicate<String> materialExists) {
        this.materialExists = materialExists;
    }

    @Override
    public MobDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        EntityType type = entityType(ctx, s);
        MobRank rank = ctx.enumValue(s, "rank", MobRank.class, MobRank.NORMAL);
        LevelRange level = Fields.range(ctx, s, "level", null, 1, 200);
        if (level == null) {
            ctx.error(s, "level", "required level (integer or [min, max]) missing");
            level = LevelRange.of(1);
        }
        double hp = Fields.num(ctx, s, "hp", 1, 0.05, 100);
        double damage = Fields.num(ctx, s, "damage", 1, 0, 50);
        double defense = Fields.num(ctx, s, "defense", 1, 0, 50);
        double speed = Fields.num(ctx, s, "speed", 1, 0, 4);
        double scale = Fields.num(ctx, s, "scale", 1, 0.2, 8);
        double aggro = Fields.num(ctx, s, "aggro", rank.ordinal() >= MobRank.BOSS.ordinal() ? 20 : 12, 0, 64);
        double leash = Fields.num(ctx, s, "leash", rank.ordinal() >= MobRank.BOSS.ordinal() ? 48 : 32, 8, 256);
        double kbResist = Fields.num(ctx, s, "knockback_resist", switch (rank) {
            case NORMAL -> 0.0;
            case ELITE -> 0.3;
            case CHAMPION -> 0.5;
            case BOSS, WORLD_BOSS -> 1.0;
        }, 0, 1);
        AttackStyle attack = AttackStyle.MELEE;
        Element attackElement = Element.PHYSICAL;
        double attackRange = 0;
        int attackInterval = 20;
        String attackModel = null;
        if (s.isString("attack")) {
            attack = ctx.enumValue(s, "attack", AttackStyle.class, AttackStyle.MELEE);
        } else if (s.contains("attack")) {
            ConfigurationSection a = ctx.section(s, "attack");
            if (a != null) {
                attack = ctx.enumValue(a, "style", AttackStyle.class, AttackStyle.MELEE);
                attackElement = Fields.element(ctx, a, "element", Element.PHYSICAL);
                attackRange = Fields.num(ctx, a, "range", 0, 0, 32);
                attackInterval = Fields.ticks(ctx, a, "interval", attack == AttackStyle.MELEE ? 1.0 : 2.0, 0.25, 10);
                attackModel = Fields.lowerId(a.getString("model"));
            }
        }
        if (attackRange <= 0) attackRange = attack == AttackStyle.MELEE ? 0 : attack == AttackStyle.CASTER ? 10 : 14;
        if (attack != AttackStyle.MELEE && !s.isConfigurationSection("attack")) attackInterval = 40; // 2 s between ranged/caster basic attacks

        Map<Element, Double> resist = new EnumMap<>(Element.class);
        ConfigurationSection rs = ctx.section(s, "resist");
        if (rs != null) {
            for (String k : rs.getKeys(false)) {
                Element e = Fields.elementName(ctx, rs, k, k);
                if (e != null) resist.put(e, Fields.num(ctx, rs, k, 1, 0, 10));
            }
        }
        Element weakness = s.contains("weakness") ? Fields.element(ctx, s, "weakness", null) : null;

        Map<EquipmentSlot, EquipSpec> equipment = new EnumMap<>(EquipmentSlot.class);
        ConfigurationSection eq = ctx.section(s, "equipment");
        if (eq != null) {
            for (String k : eq.getKeys(false)) {
                EquipmentSlot slot = SLOTS.get(k.toLowerCase(Locale.ROOT));
                if (slot == null) {
                    ctx.error(eq, k, "unknown equipment slot (main_hand, off_hand, head, chest, legs, feet, body)");
                    continue;
                }
                EquipSpec spec = equip(ctx, eq, k);
                if (spec != null && spec.asset() != null && (slot == EquipmentSlot.HEAD || slot.isHand())) {
                    ctx.error(eq.getConfigurationSection(k), "asset", "asset (worn layers) only on chest, legs, feet and body; heads use a 3D model");
                    spec = new EquipSpec(spec.material(), spec.model(), spec.item(), spec.dye());
                }
                if (spec != null) equipment.put(slot, spec);
            }
        }

        String prefix = "";
        List<AbilityDef> abilities = AbilityParser.parseList(ctx, s, "abilities", prefix);
        BossSpec boss = null;
        if (s.contains("boss")) {
            if (rank.ordinal() < MobRank.BOSS.ordinal()) ctx.error(s, "boss", "boss section requires rank boss or world_boss");
            ConfigurationSection b = ctx.section(s, "boss");
            if (b != null) boss = boss(ctx, b);
        } else if (rank.ordinal() >= MobRank.BOSS.ordinal()) {
            ctx.error(s, "boss", "bosses need a boss section (arena, phases)");
        }
        Set<String> abilityIds = new HashSet<>();
        for (AbilityDef a : abilities) if (!abilityIds.add(a.id())) ctx.error(s, "abilities", "duplicate ability id '" + a.id() + "'");
        if (boss != null) {
            for (BossPhase p : boss.phases()) {
                for (AbilityDef a : p.abilities()) {
                    if (!abilityIds.add(a.id())) ctx.error(s, "boss.phases", "duplicate ability id '" + a.id() + "'");
                }
            }
        }

        LootSpec loot = loot(ctx, s, rank);
        long xp = -1;
        if (s.contains("xp") && !"auto".equalsIgnoreCase(s.getString("xp"))) {
            xp = (long) Fields.num(ctx, s, "xp", 0, 0, 1e12);
        }
        LevelRange gold = Fields.range(ctx, s, "gold", null, 0, 1_000_000);
        String codex = Fields.lowerId(s.getString("codex", "beast"));
        String color = Fields.lowerId(s.getString("color"));
        if (color != null && !PaletteNames.has(color)) {
            ctx.error(s, "color", "unknown palette color '" + color + "'");
            color = null;
        }
        String icon = Fields.lowerId(s.getString("icon"));
        List<String> lore = ctx.strings(s, "lore");
        String mount = Fields.lowerId(s.getString("mount"));
        List<String> passengers = ctx.strings(s, "passengers").stream().map(Fields::lowerId).toList();
        if (passengers.size() > 2) ctx.error(s, "passengers", "at most 2 passengers");
        ConfigurationSection snd = ctx.section(s, "sounds");
        var ambient = snd == null ? null : Fields.sound(ctx, snd, "ambient");
        var hurt = snd == null ? null : Fields.sound(ctx, snd, "hurt");
        var death = snd == null ? null : Fields.sound(ctx, snd, "death");
        // Stale extracted content (copyDefaults never overwrites) may predate the sounds section.
        // Fill themed defaults in code so a jar swap alone fixes mob voice; the silenced base
        // entity (piglin brute, zombie villager, zombie...) must never be heard.
        if (!ctx.bool(s, "silent", false)) {
            SoundSpec[] dflt = defaultSounds(type);
            if (ambient == null) ambient = dflt[0];
            if (hurt == null) hurt = dflt[1];
            if (death == null) death = dflt[2];
        }
        var spawnParticles = Fields.particle(ctx, s, "spawn_particles", 16);
        var aura = Fields.particle(ctx, s, "aura", 2);
        int affixCount = (int) Fields.num(ctx, s, "affix_count", -1, -1, 4);
        List<String> affixes = ctx.strings(s, "affixes").stream().map(Fields::lowerId).toList();
        boolean nameplate = ctx.bool(s, "nameplate", true);
        boolean baby = ctx.bool(s, "baby", false);
        int size = (int) Fields.num(ctx, s, "size", 0, 0, 12);
        boolean silent = ctx.bool(s, "silent", false);
        int clearance = (int) Fields.num(ctx, s, "clearance", Math.min(6, Math.max(1, Math.ceil(2 * scale))), 1, 8);
        List<String> tags = ctx.strings(s, "tags");
        gg.resona.mob.body.BodySpec body = BodyParser.parse(ctx, s, type);

        if (type != null && rank.ordinal() >= MobRank.BOSS.ordinal() && !nameplate) {
            ctx.warn(s, "nameplate", "bosses normally show a nameplate");
        }
        return new MobDef(id, name, type == null ? EntityType.ZOMBIE : type, level, rank, hp, damage, defense, speed, scale,
                aggro, leash, kbResist, attack, attackElement, attackRange, attackInterval, attackModel, resist, weakness,
                equipment, abilities, boss, loot, xp, gold, codex, color, icon, lore, mount, passengers, ambient, hurt, death,
                spawnParticles, aura, affixCount, affixes, nameplate, baby, size, silent, clearance, tags, body);
    }


    /** Themed voice by base body family, pitch-shifted so the vanilla base is not identifiable. */
    private static SoundSpec[] defaultSounds(EntityType type) {
        String[] keys = switch (type == null ? EntityType.ZOMBIE : type) {
            case SPIDER, CAVE_SPIDER -> new String[]{"entity.spider.ambient", "entity.spider.hurt", "entity.spider.death"};
            case SLIME -> new String[]{"entity.slime.squish", "entity.slime.hurt", "entity.slime.death"};
            case MAGMA_CUBE -> new String[]{"entity.magma_cube.squish", "entity.magma_cube.hurt", "entity.magma_cube.death"};
            case WOLF -> new String[]{"entity.wolf.ambient", "entity.wolf.hurt", "entity.wolf.death"};
            case GOAT -> new String[]{"entity.goat.ambient", "entity.goat.hurt", "entity.goat.death"};
            case FROG -> new String[]{"entity.frog.ambient", "entity.frog.hurt", "entity.frog.death"};
            case POLAR_BEAR -> new String[]{"entity.polar_bear.warning", "entity.polar_bear.hurt", "entity.polar_bear.death"};
            case HOGLIN, ZOGLIN -> new String[]{"entity.hoglin.ambient", "entity.hoglin.hurt", "entity.hoglin.death"};
            case PHANTOM -> new String[]{"entity.phantom.ambient", "entity.phantom.hurt", "entity.phantom.death"};
            case VEX -> new String[]{"entity.vex.ambient", "entity.vex.hurt", "entity.vex.death"};
            case ALLAY -> new String[]{"entity.allay.ambient_without_item", "entity.allay.hurt", "entity.allay.death"};
            case SILVERFISH, ENDERMITE -> new String[]{"entity.silverfish.ambient", "entity.silverfish.hurt", "entity.silverfish.death"};
            case ENDERMAN -> new String[]{"entity.enderman.ambient", "entity.enderman.hurt", "entity.enderman.death"};
            case BLAZE -> new String[]{"entity.blaze.ambient", "entity.blaze.hurt", "block.bell.resonate"};
            case IRON_GOLEM -> new String[]{"entity.iron_golem.hurt", "entity.iron_golem.hurt", "entity.iron_golem.death"};
            case PARROT -> new String[]{"entity.bat.ambient", "entity.bat.hurt", "entity.bat.death"};
            case BREEZE -> new String[]{"entity.breeze.idle_air", "entity.breeze.hurt", "entity.breeze.death"};
            case PILLAGER -> new String[]{"entity.pillager.ambient", "entity.pillager.hurt", "entity.pillager.death"};
            case ZOMBIE_VILLAGER -> new String[]{"entity.evoker.ambient", "entity.evoker.hurt", "entity.evoker.death"};
            default -> new String[]{"entity.vindicator.ambient", "entity.vindicator.hurt", "entity.vindicator.death"};
        };
        SoundSpec[] out = new SoundSpec[3];
        for (int i = 0; i < 3; i++) out[i] = new SoundSpec(Key.key(keys[i]), 1f, 0.85f);
        return out;
    }

    private static EntityType entityType(ContentContext ctx, ConfigurationSection s) {
        String raw = ctx.requireString(s, "entity");
        if (raw.isEmpty()) return null;
        try {
            EntityType t = EntityType.valueOf(raw.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", ""));
            Class<?> c = t.getEntityClass();
            if (c == null || !Mob.class.isAssignableFrom(c)) {
                ctx.error(s, "entity", "'" + raw + "' is not a mob entity type");
                return null;
            }
            if (t == EntityType.ENDER_DRAGON || t == EntityType.WITHER) {
                ctx.error(s, "entity", "'" + raw + "' has hard-coded boss logic and cannot be used");
                return null;
            }
            return t;
        } catch (IllegalArgumentException e) {
            ctx.error(s, "entity", "unknown entity type '" + raw + "'");
            return null;
        }
    }

    private EquipSpec equip(ContentContext ctx, ConfigurationSection eq, String key) {
        if (eq.isString(key)) {
            String mat = Fields.lowerId(eq.getString(key));
            if (!materialExists.test(mat)) {
                ctx.error(eq, key, "unknown item material '" + mat + "'");
                return null;
            }
            return new EquipSpec(mat, null, null, -1);
        }
        ConfigurationSection c = ctx.section(eq, key);
        if (c == null) return null;
        String item = Fields.lowerId(c.getString("item"));
        String model = Fields.lowerId(c.getString("model"));
        String material = Fields.lowerId(c.getString("material"));
        String asset = Fields.lowerId(c.getString("asset"));
        if (asset != null && !asset.matches("[a-z0-9_]+")) {
            ctx.error(c, "asset", "invalid equipment asset id '" + asset + "' ([a-z0-9_])");
            asset = null;
        }
        if (asset != null && item != null) {
            ctx.error(c, "asset", "asset needs a material carrier, not an item");
            asset = null;
        }
        if (item != null && (model != null || material != null)) {
            ctx.error(c, "item", "use either item or material/model");
            return null;
        }
        if (item == null && material == null) {
            ctx.error(c, "material", "material required (carrier for the model)");
            return null;
        }
        if (material != null && !materialExists.test(material)) {
            ctx.error(c, "material", "unknown item material '" + material + "'");
            return null;
        }
        if (model != null && !model.matches("[a-z0-9_./-]+")) {
            ctx.error(c, "model", "invalid model path '" + model + "'");
            model = null;
        }
        int dye = -1;
        String rawDye = c.getString("dye");
        if (rawDye != null) {
            String hex = rawDye.trim().startsWith("#") ? rawDye.trim().substring(1) : rawDye.trim();
            try {
                dye = Integer.parseInt(hex, 16) & 0xFFFFFF;
                if (hex.length() != 6) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                ctx.error(c, "dye", "expected #rrggbb");
                dye = -1;
            }
        }
        return new EquipSpec(material, model, item, dye, asset);
    }

    private static LootSpec loot(ContentContext ctx, ConfigurationSection s, MobRank rank) {
        if (!s.contains("loot")) return LootSpec.NONE;
        Map<MobRank, String> map = new EnumMap<>(MobRank.class);
        if (s.isString("loot")) {
            map.put(rank, Fields.lowerId(s.getString("loot")));
        } else {
            ConfigurationSection l = ctx.section(s, "loot");
            if (l != null) {
                for (String k : l.getKeys(false)) {
                    try {
                        map.put(MobRank.valueOf(k.toUpperCase(Locale.ROOT)), Fields.lowerId(l.getString(k)));
                    } catch (IllegalArgumentException e) {
                        ctx.error(l, k, "unknown rank (normal, elite, champion, boss, world_boss)");
                    }
                }
            }
        }
        return new LootSpec(map);
    }

    private static BossSpec boss(ContentContext ctx, ConfigurationSection b) {
        double arena = Fields.num(ctx, b, "arena", 36, 8, 160);
        int reset = (int) Fields.num(ctx, b, "reset", 10, 3, 120);
        int enrage = (int) Fields.num(ctx, b, "enrage", 300, 0, 3600);
        double enrageDamage = Fields.num(ctx, b, "enrage_damage", 1.5, 0, 20);
        double lootShare = Fields.num(ctx, b, "loot_share", 0.05, 0, 0.5);
        BossBar.Color color = BossBar.Color.RED;
        BossBar.Overlay overlay = BossBar.Overlay.PROGRESS;
        ConfigurationSection bar = ctx.section(b, "bar");
        if (bar != null) {
            color = ctx.enumValue(bar, "color", BossBar.Color.class, BossBar.Color.RED);
            overlay = ctx.enumValue(bar, "overlay", BossBar.Overlay.class, BossBar.Overlay.PROGRESS);
            if (color == BossBar.Color.WHITE) {
                ctx.error(bar, "color", "white boss bars are reserved for the HUD (transparent)");
                color = BossBar.Color.RED;
            }
        }
        List<BossPhase> phases = new ArrayList<>();
        int i = 0;
        double last = 1.01;
        for (ConfigurationSection p : ctx.sectionList(b, "phases")) {
            double at = Fields.num(ctx, p, "at", i == 0 ? 1.0 : 0.5, 0.01, 1);
            if (i == 0 && at < 1.0) {
                ctx.error(p, "at", "the first phase must start at 1.0");
                at = 1.0;
            }
            if (at >= last) ctx.error(p, "at", "phase thresholds must decrease");
            last = at;
            List<AbilityDef> abilities = AbilityParser.parseList(ctx, p, "abilities", "p" + (i + 1) + "_");
            String say = p.getString("say", "");
            int transition = Fields.ticks(ctx, p, "transition", i == 0 ? 0 : 1.5, 0, 10);
            double dmg = Fields.num(ctx, p, "damage_bonus", 0, 0, 5);
            double spd = Fields.num(ctx, p, "speed_bonus", 0, 0, 2);
            double bob = p.contains("bob") ? Fields.num(ctx, p, "bob", 0, 0, 1) : Double.NaN;
            phases.add(new BossPhase(at, abilities, say, transition, dmg, spd, frames(ctx, p), bob));
            i++;
        }
        if (phases.isEmpty()) phases.add(new BossPhase(1.0, List.of(), "", 0, 0, 0));
        return new BossSpec(arena, reset, enrage, enrageDamage, lootShare, color, overlay, phases, b.getString("intro", ""));
    }

    /** {@code frames:} of a boss phase: a list, one entry per body part ({@code ~} = unchanged). */
    private static List<gg.resona.mob.body.BodySpec.Frames> frames(ContentContext ctx, ConfigurationSection p) {
        List<gg.resona.mob.body.BodySpec.Frames> out = new ArrayList<>();
        if (!p.contains("frames")) return out;
        List<?> raw = p.getList("frames");
        if (raw == null) {
            ctx.error(p, "frames", "frames must be a list, one entry per body part");
            return out;
        }
        for (Object o : raw) {
            if (o == null) {
                out.add(null);
                continue;
            }
            if (!(o instanceof java.util.Map<?, ?> m)) {
                ctx.error(p, "frames", "a frames entry is a map {model, walk, attack, cast} or ~");
                out.add(null);
                continue;
            }
            for (Object k : m.keySet()) {
                if (!List.of("model", "walk", "attack", "cast").contains(String.valueOf(k))) {
                    ctx.error(p, "frames", "unknown frames key '" + k + "'");
                }
            }
            List<String> walk = new ArrayList<>();
            if (m.get("walk") instanceof List<?> wl) for (Object w : wl) walk.add(String.valueOf(w));
            out.add(new gg.resona.mob.body.BodySpec.Frames(str(m.get("model")), walk, str(m.get("attack")), str(m.get("cast"))));
        }
        return out;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}
