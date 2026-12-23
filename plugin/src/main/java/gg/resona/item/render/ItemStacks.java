package gg.resona.item.render;

import gg.resona.item.model.ArmorType;
import gg.resona.item.model.ConsumeSpec;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.Equippable;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import io.papermc.paper.datacomponent.item.UseCooldown;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Set;

/** Applies the data components of a custom item. Vanilla attributes, durability and tooltip noise are removed. */
public final class ItemStacks {
    private ItemStacks() {
    }

    private static final Set<DataComponentType> HIDDEN = Set.of(
            DataComponentTypes.ATTRIBUTE_MODIFIERS, DataComponentTypes.ENCHANTMENTS, DataComponentTypes.STORED_ENCHANTMENTS,
            DataComponentTypes.UNBREAKABLE, DataComponentTypes.DYED_COLOR, DataComponentTypes.TRIM,
            DataComponentTypes.POTION_CONTENTS, DataComponentTypes.BANNER_PATTERNS, DataComponentTypes.BASE_COLOR,
            DataComponentTypes.CAN_BREAK, DataComponentTypes.CAN_PLACE_ON);

    public static Material material(ItemDef def) {
        Material m = Material.matchMaterial(def.material());
        return m == null ? Material.PAPER : m;
    }

    /** Cooldown group of whips: their item models play the strike off it (gg.resona.clazz.engine.WhipMotion). */
    public static final Key WHIP_GROUP = Key.key("resona", "whip_strike");

    public static ItemStack base(ItemDef def, int amount) {
        return ItemStack.of(material(def), Math.clamp(amount, 1, def.stackSize()));
    }

    public static void apply(ItemStack s, ItemDef def, Rarity rarity, int enhance, Component name, List<Component> lore) {
        apply(s, def, rarity, enhance, name, lore, null);
    }

    /**
     * Item model of a stack rendered for a holder of class {@code classId} (null = generic): armor uses the
     * pack's {@code <model>__<class>} variant when there is one.
     */
    public static String model(ItemDef def, String classId) {
        if (def.slot() == null || !def.slot().isArmor()) return def.model();
        return ItemModels.classModel(def.model(), classId);
    }

    /**
     * Equipment asset of an armor stack rendered for a holder of class {@code classId}: the pack's
     * {@code <asset>__<class>} variant when there is one; null for a 3D head item (no asset: the client then
     * draws the helmet's item model on the head instead of an armor texture).
     */
    public static String equipmentAsset(ItemDef def, String classId) {
        if (def.equipmentAsset() == null) return null;
        if (def.slot() == EquipSlot.HELMET && ItemModels.isHeadModel(model(def, classId))) return null;
        return ItemModels.classAsset(def.equipmentAsset(), classId);
    }

    /** As {@link #apply(ItemStack, ItemDef, Rarity, int, Component, List)}; {@code holderClass} picks class variants. */
    public static void apply(ItemStack s, ItemDef def, Rarity rarity, int enhance, Component name, List<Component> lore,
                             String holderClass) {
        s.unsetData(DataComponentTypes.CUSTOM_NAME);
        s.setData(DataComponentTypes.ITEM_NAME, name);
        s.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
        String model = model(def, holderClass);
        if (ItemModels.usable(model)) s.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", model));
        else s.resetData(DataComponentTypes.ITEM_MODEL); // carrier's vanilla model until the pack ships one (unset would leave no model at all)
        s.setData(DataComponentTypes.TOOLTIP_STYLE, Key.key("resona", def.setId() != null ? "set" : rarity.id()));
        s.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hiddenComponents(HIDDEN).build());
        s.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes().build());
        s.setData(DataComponentTypes.MAX_STACK_SIZE, def.stackSize());
        s.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, def.glint() || rarity == Rarity.MYTHIC || enhance >= 10);
        s.unsetData(DataComponentTypes.ENCHANTMENTS);
        s.unsetData(DataComponentTypes.ENCHANTABLE);
        s.unsetData(DataComponentTypes.REPAIRABLE);
        s.unsetData(DataComponentTypes.TOOL);
        s.unsetData(DataComponentTypes.MAX_DAMAGE);
        s.unsetData(DataComponentTypes.DAMAGE);
        s.unsetData(DataComponentTypes.FOOD);
        s.unsetData(DataComponentTypes.USE_REMAINDER);
        s.unsetData(DataComponentTypes.POTION_CONTENTS);
        s.unsetData(DataComponentTypes.DEATH_PROTECTION);
        s.unsetData(DataComponentTypes.GLIDER);

        if (def.slot() != null && def.slot().isArmor() && def.equipmentAsset() != null) {
            String asset = equipmentAsset(def, holderClass);
            Equippable.Builder eq = Equippable.equippable(bukkitSlot(def.slot()));
            if (asset != null) eq.assetId(Key.key("resona", asset));
            s.setData(DataComponentTypes.EQUIPPABLE, eq
                    .equipSound(equipSound(def.armorType()))
                    .dispensable(false)
                    .damageOnHurt(false)
                    .swappable(true)
                    .build());
        } else {
            s.unsetData(DataComponentTypes.EQUIPPABLE);
        }

        ConsumeSpec c = def.consume();
        if (c != null) {
            s.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                    .consumeSeconds((float) c.useSeconds())
                    .animation(ItemUseAnimation.DRINK)
                    .sound(Sound.ENTITY_GENERIC_DRINK)
                    .hasConsumeParticles(false)
                    .build());
            s.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown((float) c.cooldownSeconds())
                    .cooldownGroup(cooldownGroup(c)).build());
        } else {
            s.unsetData(DataComponentTypes.CONSUMABLE);
            if (def.weaponType() == gg.resona.item.model.WeaponType.WHIP) {
                s.setData(DataComponentTypes.USE_COOLDOWN, UseCooldown.useCooldown(0.35f).cooldownGroup(WHIP_GROUP).build());
            } else {
                s.unsetData(DataComponentTypes.USE_COOLDOWN);
            }
        }
    }

    /**
     * Applies a cosmetic look (wardrobe) over an already rendered gear stack, or clears a previous dye when
     * {@code look} is null. Only visuals change: model, equipment asset and dye colour.
     */
    public static void applyLook(ItemStack s, ItemDef def, Look look) {
        if (look == null) {
            s.unsetData(DataComponentTypes.DYED_COLOR);
            return;
        }
        if (look.model() != null && ItemModels.usable(look.model()))
            s.setData(DataComponentTypes.ITEM_MODEL, Key.key("resona", look.model()));
        boolean armor = def.slot() != null && def.slot().isArmor() && def.equipmentAsset() != null;
        if (armor && (look.asset() != null || look.hideAsset())) {
            Equippable.Builder eq = Equippable.equippable(bukkitSlot(def.slot()));
            if (!look.hideAsset()) eq.assetId(Key.key("resona", look.asset()));
            s.setData(DataComponentTypes.EQUIPPABLE, eq
                    .equipSound(equipSound(def.armorType()))
                    .dispensable(false)
                    .damageOnHurt(false)
                    .swappable(true)
                    .build());
        }
        if (look.dye() != null) s.setData(DataComponentTypes.DYED_COLOR,
                io.papermc.paper.datacomponent.item.DyedItemColor.dyedItemColor(org.bukkit.Color.fromRGB(look.dye() & 0xFFFFFF)));
        else s.unsetData(DataComponentTypes.DYED_COLOR);
    }

    public static Key cooldownGroup(ConsumeSpec c) {
        return Key.key("resona", "cooldown/" + c.group());
    }

    public static org.bukkit.inventory.EquipmentSlot bukkitSlot(EquipSlot slot) {
        return switch (slot) {
            case HELMET -> org.bukkit.inventory.EquipmentSlot.HEAD;
            case CHEST -> org.bukkit.inventory.EquipmentSlot.CHEST;
            case LEGS -> org.bukkit.inventory.EquipmentSlot.LEGS;
            case BOOTS -> org.bukkit.inventory.EquipmentSlot.FEET;
            default -> org.bukkit.inventory.EquipmentSlot.HAND;
        };
    }

    private static Sound equipSound(ArmorType type) {
        if (type == null) return Sound.ITEM_ARMOR_EQUIP_GENERIC;
        return switch (type) {
            case HEAVY -> Sound.ITEM_ARMOR_EQUIP_IRON;
            case LIGHT -> Sound.ITEM_ARMOR_EQUIP_LEATHER;
            case ROBE -> Sound.ITEM_ARMOR_EQUIP_GENERIC;
        };
    }
}
