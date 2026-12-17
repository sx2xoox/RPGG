package gg.resona.item.content;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentParser;
import gg.resona.item.model.ArmorType;
import gg.resona.item.model.BindRule;
import gg.resona.item.model.ConsumeSpec;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.model.WeaponType;
import gg.resona.stat.Stat;
import org.bukkit.configuration.ConfigurationSection;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Parses {@code content/items/*.yml}. See docs/modules/item.md for the format. */
public final class ItemDefParser implements ContentParser<ItemDef> {

    private static final Set<String> CLASSES = Set.of("vanguard", "seeker", "arcanist", "cantor", "lasher", "dancer");

    private final Predicate<String> materialExists;

    /** @param materialExists returns true if the namespaced material id names an obtainable item */
    public ItemDefParser(Predicate<String> materialExists) {
        this.materialExists = materialExists;
    }

    @Override
    public ItemDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        ItemCategory category = ctx.enumValue(s, "category", ItemCategory.class, null);
        if (category == null) {
            ctx.error(s, "category", "required");
            return null;
        }
        boolean gear = category.isGear();

        WeaponType weaponType = ctx.enumValue(s, "weapon_type", WeaponType.class, null);
        ArmorType armorType = ctx.enumValue(s, "armor_type", ArmorType.class, null);
        EquipSlot slot = ctx.enumValue(s, "slot", EquipSlot.class, null);
        switch (category) {
            case WEAPON -> {
                if (weaponType == null) ctx.error(s, "weapon_type", "required for weapons");
                if (slot == null) slot = EquipSlot.MAIN_HAND;
                if (slot != EquipSlot.MAIN_HAND) ctx.error(s, "slot", "weapons use main_hand");
            }
            case ARMOR -> {
                if (armorType == null) ctx.error(s, "armor_type", "required for armor");
                if (slot == null || !slot.isArmor()) {
                    ctx.error(s, "slot", "armor needs helmet, chest, legs or boots");
                    return null;
                }
            }
            case ACCESSORY -> {
                if (slot != EquipSlot.RING && slot != EquipSlot.AMULET) {
                    ctx.error(s, "slot", "accessories need ring or amulet");
                    return null;
                }
            }
            case RELIC -> {
                if (slot == null) slot = EquipSlot.RELIC;
                if (slot != EquipSlot.RELIC) ctx.error(s, "slot", "relics use the relic slot");
            }
            default -> {
                if (slot != null) ctx.error(s, "slot", "only gear has a slot");
                slot = null;
            }
        }
        if (weaponType != null && category != ItemCategory.WEAPON) ctx.error(s, "weapon_type", "only weapons have a weapon type");
        if (armorType != null && category != ItemCategory.ARMOR) ctx.error(s, "armor_type", "only armor has an armor type");

        Set<String> classes = new LinkedHashSet<>();
        for (String c : ctx.strings(s, "classes")) {
            String cl = Parse.lower(c);
            if (!CLASSES.contains(cl)) ctx.error(s, "classes", "unknown class '" + c + "'");
            else classes.add(cl);
        }
        if (classes.isEmpty()) {
            if (weaponType != null) classes.add(weaponType.classId());
            if (armorType != null) classes.addAll(armorType.classes());
        } else {
            if (weaponType != null && !classes.contains(weaponType.classId())) {
                ctx.warn(s, "classes", "does not include the weapon type's class " + weaponType.classId());
            }
        }

        int[] ilvl = Parse.range(ctx, s, "item_level", 1, 1, 1, ItemDef.MAX_ITEM_LEVEL);
        int requiredLevel;
        if (!s.contains("required_level") || "auto".equalsIgnoreCase(String.valueOf(s.get("required_level")))) {
            requiredLevel = gear ? ItemDef.AUTO_LEVEL : 1;
        } else {
            requiredLevel = ctx.requireInt(s, "required_level", 1, 100);
        }

        Rarity rarity = null;
        String rawRarity = s.getString("rarity");
        if (rawRarity != null && !"rolled".equalsIgnoreCase(rawRarity)) {
            rarity = ctx.enumValue(s, "rarity", Rarity.class, null);
        }
        if (!gear && rarity == null) rarity = Rarity.COMMON;
        Rarity minRarity = ctx.enumValue(s, "min_rarity", Rarity.class, null);
        if (minRarity != null && rarity != null) ctx.warn(s, "min_rarity", "ignored: rarity is fixed");

        String material = Parse.lower(ctx.requireString(s, "material"));
        if (!material.isEmpty() && !material.contains(":")) material = "minecraft:" + material;
        if (!material.isEmpty() && !materialExists.test(material)) ctx.error(s, "material", "unknown item material '" + material + "'");
        if (weaponType == WeaponType.BOW && !"minecraft:bow".equals(material)) {
            ctx.error(s, "material", "bows must use minecraft:bow so they can shoot");
        }
        if (category == ItemCategory.AMMO && !"minecraft:arrow".equals(material)) {
            ctx.error(s, "material", "ammo must use minecraft:arrow so bows can draw it");
        }

        String model = ctx.string(s, "model", category.id() + "/" + id);
        if (model.contains(":")) model = model.substring(model.indexOf(':') + 1);
        if (!ContentManager.ID_PATTERN.matcher(model.replace('/', '.')).matches()) {
            ctx.error(s, "model", "invalid model path '" + model + "'");
        }

        int stack = gear ? 1 : ctx.integer(s, "stack", category == ItemCategory.CONSUMABLE ? 16 : 64);
        if (gear && s.contains("stack") && ctx.integer(s, "stack", 1) != 1) ctx.error(s, "stack", "gear never stacks");
        if (stack < 1 || stack > 99) {
            ctx.error(s, "stack", "must be 1..99");
            stack = Math.clamp(stack, 1, 99);
        }
        long sell = Math.max(0, ctx.integer(s, "sell_value", 0));

        String setId = s.getString("set");
        if (setId != null && !gear) ctx.error(s, "set", "only gear can belong to a set");

        List<String> implicits = ctx.strings(s, "implicits");
        List<String> uniques = ctx.strings(s, "unique_affixes");
        if (!gear && (!implicits.isEmpty() || !uniques.isEmpty())) ctx.error(s, "implicits", "only gear has affixes");

        BindRule bind = ctx.enumValue(s, "bind", BindRule.class, BindRule.NONE);
        Set<String> tags = new LinkedHashSet<>();
        for (String t : ctx.strings(s, "tags")) tags.add(Parse.lower(t));

        boolean randomDrop = ctx.bool(s, "random_drop", false);
        if (randomDrop && !gear) ctx.error(s, "random_drop", "only gear can be a random drop base");
        if (randomDrop && rarity != null) ctx.warn(s, "random_drop", "random base with a fixed rarity");
        double dropWeight = ctx.number(s, "drop_weight", 10);

        String asset = s.getString("equipment_asset");
        if (category == ItemCategory.ARMOR) {
            if (asset == null || asset.isBlank()) ctx.error(s, "equipment_asset", "required for armor");
            else if (!ContentManager.ID_PATTERN.matcher(asset).matches()) ctx.error(s, "equipment_asset", "invalid asset id");
        } else if (asset != null) {
            ctx.error(s, "equipment_asset", "only armor renders an equipment asset");
            asset = null;
        }

        int maxSockets = gear ? ctx.integer(s, "max_sockets", slot.defaultMaxSockets()) : 0;
        if (maxSockets < 0 || maxSockets > 3) {
            ctx.error(s, "max_sockets", "must be 0..3");
            maxSockets = Math.clamp(maxSockets, 0, 3);
        }

        ConsumeSpec consume = null;
        ConfigurationSection cs = ctx.section(s, "consume");
        if (category == ItemCategory.CONSUMABLE) {
            if (cs == null) ctx.error(s, "consume", "required for consumables");
            else consume = consume(cs, ctx);
        } else if (cs != null) {
            ctx.error(s, "consume", "only consumables can be used");
        }

        Map<Stat, Double> socketStats = Parse.stats(ctx, s, "socket_stats");
        if (!socketStats.isEmpty() && category != ItemCategory.GEM) ctx.error(s, "socket_stats", "only gems can be socketed");

        return new ItemDef(id, name, List.copyOf(Parse.lines(ctx, s, "description")), List.copyOf(Parse.lines(ctx, s, "flavor")),
                category, slot, weaponType, armorType, Set.copyOf(classes), requiredLevel, ilvl[0], ilvl[1], rarity, minRarity,
                material, model, stack, sell, setId, List.copyOf(implicits), List.copyOf(uniques), bind, Set.copyOf(tags),
                randomDrop, dropWeight, asset, maxSockets, consume, Map.copyOf(socketStats), ctx.bool(s, "glint", false));
    }

    private static ConsumeSpec consume(ConfigurationSection cs, ContentContext ctx) {
        double hf = ctx.number(cs, "health_flat", 0), hp = ctx.number(cs, "health_percent", 0);
        double mf = ctx.number(cs, "mana_flat", 0), mp = ctx.number(cs, "mana_percent", 0);
        if (hf < 0 || hp < 0 || mf < 0 || mp < 0 || hp > 1 || mp > 1) ctx.error(cs, "health_flat", "invalid restore values");
        if (hf + hp + mf + mp <= 0) ctx.error(cs, "health_flat", "consumable restores nothing");
        double cd = ctx.number(cs, "cooldown", 10);
        if (cd < 0.5) ctx.error(cs, "cooldown", "cooldown must be at least 0.5s");
        String group = Parse.lower(ctx.string(cs, "group", hf + hp > 0 ? "health_potion" : "mana_potion"));
        if (!ContentManager.ID_PATTERN.matcher(group).matches()) ctx.error(cs, "group", "invalid cooldown group");
        double use = ctx.number(cs, "use_time", 0.6);
        if (use < 0.05 || use > 5) ctx.error(cs, "use_time", "use_time must be 0.05..5 seconds");
        return new ConsumeSpec(hf, hp, mf, mp, cd, group, Math.clamp(use, 0.05, 5));
    }
}
