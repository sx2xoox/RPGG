package gg.resona.item.render;

import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Space;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.model.AffixDef;
import gg.resona.item.model.AffixRoll;
import gg.resona.item.model.ConsumeSpec;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.ItemSetDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.roll.ItemBalance;
import gg.resona.stat.Stat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Builds item names and lore. Layout (sections separated by one blank line, empty sections skipped):
 * <ol>
 *   <li>header: rarity · type · item level</li>
 *   <li>base stats: weapon damage range / armor (with enhancement bonus)</li>
 *   <li>implicit, random and unique affixes with tier marks; sockets</li>
 *   <li>set block: name, pieces (equipped highlighted), bonuses (active highlighted)</li>
 *   <li>description / consumable effects</li>
 *   <li>requirements (red when unmet for the holder)</li>
 *   <li>flavor text (muted, wrapped)</li>
 *   <li>footer: quality, crafter, bind status, sell price</li>
 * </ol>
 * Every string comes from {@code lang/ko_kr/item.yml}; icons are glyphs with text fallbacks.
 */
public final class Tooltips {

    public static final int FLAVOR_WIDTH = 168;

    public record Rendered(Component name, List<Component> lore) {
    }

    private final Function<String, ItemDef> items;
    private final Function<String, AffixDef> affixes;
    private final Function<String, ItemSetDef> sets;

    public Tooltips(Function<String, ItemDef> items, Function<String, AffixDef> affixes, Function<String, ItemSetDef> sets) {
        this.items = items;
        this.affixes = affixes;
        this.sets = sets;
    }

    // ------------------------------------------------------------------ name

    public Component name(ItemDef def, ItemData data) {
        Rarity rarity = data != null ? data.rarityEnum() : (def.rarity() == null ? Rarity.COMMON : def.rarity());
        TextColor color = def.setId() != null ? Palette.SET : rarity.color();
        String base = def.name();
        if (data != null && def.rarity() == null && (rarity == Rarity.UNCOMMON || rarity == Rarity.RARE)) {
            String adj = firstAffixName(data);
            if (adj != null) base = Text.plain(Messages.get("item.tooltip.affixed_name", Text.ph("adj", adj), Text.ph("base", base)));
        }
        Component name = Component.text(base, color);
        if (data != null && data.enhance > 0) {
            name = Messages.item("item.tooltip.name_enhanced", Text.ph("enhance", data.enhance), Text.ph("name", name));
        }
        return Text.noItalic(name);
    }

    /** Name of the first prefix (the natural adjective position), else of the first named affix. */
    private String firstAffixName(ItemData data) {
        String fallback = null;
        for (ItemData.Affix a : data.affixes) {
            AffixDef d = affixes.apply(a.id);
            if (d == null || d.name() == null || d.name().isBlank()) continue;
            if (d.kind() == gg.resona.item.model.AffixKind.PREFIX) return d.name();
            if (fallback == null) fallback = d.name();
        }
        return fallback;
    }

    // ------------------------------------------------------------------ lore

    /** Extra lore section of gear contributed by another module (unique effects, set mechanics). */
    public interface Section {
        List<Component> lines(ItemDef def, ItemData data, TooltipContext ctx);
    }

    private static final List<Section> SECTIONS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addSection(Section s) {
        if (s != null && !SECTIONS.contains(s)) SECTIONS.add(s);
    }

    public static void removeSection(Section s) {
        SECTIONS.remove(s);
    }

    public Rendered render(ItemDef def, ItemData data, TooltipContext ctx) {
        List<List<Component>> sections = new ArrayList<>();
        sections.add(List.of(header(def, data)));
        if (data != null) {
            sections.add(baseStats(def, data));
            List<Component> affixLines = affixLines(data);
            affixLines.addAll(socketLines(data));
            sections.add(affixLines);
            if (def.setId() != null) sections.add(setBlock(def, ctx));
            for (Section x : SECTIONS) {
                try {
                    sections.add(x.lines(def, data, ctx));
                } catch (RuntimeException ignored) {
                    // a broken contributor must not break every tooltip
                }
            }
        }
        sections.add(descriptionLines(def));
        sections.add(requirementLines(def, data, ctx));
        sections.add(flavorLines(def));
        sections.add(footerLines(def, data, ctx));

        List<Component> lore = new ArrayList<>();
        for (List<Component> s : sections) {
            if (s.isEmpty()) continue;
            if (!lore.isEmpty()) lore.add(Component.empty());
            lore.addAll(s);
        }
        return new Rendered(name(def, data), lore);
    }

    private Component header(ItemDef def, ItemData data) {
        Rarity rarity = data != null ? data.rarityEnum() : (def.rarity() == null ? Rarity.COMMON : def.rarity());
        Component rarityLabel = def.setId() != null
                ? Messages.item("item.rarity.set").color(Palette.SET)
                : Messages.item(rarity.langKey()).color(rarity.color());
        Component type = typeLabel(def);
        if (data == null) {
            String key = rarity == Rarity.COMMON ? "item.tooltip.header_plain" : "item.tooltip.header_stack";
            return Messages.item(key, Text.ph("rarity", rarityLabel), Text.ph("type", type));
        }
        return Messages.item("item.tooltip.header", Text.ph("rarity", rarityLabel), Text.ph("type", type),
                Text.ph("ilvl", data.ilvl));
    }

    public static Component typeLabel(ItemDef def) {
        return switch (def.category()) {
            case WEAPON -> Messages.item(def.weaponType().langKey());
            case ARMOR -> Messages.item("item.tooltip.armor_type_slot",
                    Text.ph("type", Messages.item(def.armorType().langKey())), Text.ph("slot", Messages.item(def.slot().langKey())));
            case ACCESSORY -> Messages.item(def.slot().langKey());
            default -> Messages.item(def.category().langKey());
        };
    }

    private List<Component> baseStats(ItemDef def, ItemData data) {
        List<Component> out = new ArrayList<>();
        double mult = gg.resona.core.balance.Balance.enhanceMultiplier(data.enhance);
        TagResolver bonus = Text.ph("bonus", data.enhance > 0
                ? Messages.item("item.tooltip.enhance_bonus", Text.ph("percent", Formats.percent(mult - 1)))
                : Component.empty());
        if (def.weaponType() != null) {
            out.add(Messages.item("item.tooltip.damage", Text.ph("icon", icon("icon.stat.weapon_damage")),
                    Text.ph("min", Formats.integer(ItemBalance.enhanced(data.dmgMin, data.enhance))),
                    Text.ph("max", Formats.integer(ItemBalance.enhanced(data.dmgMax, data.enhance))), bonus));
        }
        if (data.armor > 0) {
            out.add(Messages.item("item.tooltip.armor", Text.ph("icon", icon("icon.stat.armor")),
                    Text.ph("value", Formats.integer(ItemBalance.enhanced(data.armor, data.enhance))), bonus));
        }
        return out;
    }

    private List<Component> affixLines(ItemData data) {
        List<Component> out = new ArrayList<>();
        for (ItemData.Affix a : data.implicits) addAffix(out, a, "item.tooltip.affix_implicit");
        for (ItemData.Affix a : data.uniques) addAffix(out, a, "item.tooltip.affix_unique");
        for (int i = 0; i < data.affixes.size(); i++) {
            addAffix(out, data.affixes.get(i), i == data.reforgeIndex ? "item.tooltip.affix_reforged" : "item.tooltip.affix");
        }
        return out;
    }

    private void addAffix(List<Component> out, ItemData.Affix a, String key) {
        Component line = affixLine(a.toRoll(), key);
        if (line != null) out.add(line);
    }

    /** One random-affix line exactly as the tooltip shows it (null for an unknown affix). Used by the forge menus. */
    public Component affixLine(AffixRoll roll, boolean reforged) {
        return affixLine(roll, reforged ? "item.tooltip.affix_reforged" : "item.tooltip.affix");
    }

    private Component affixLine(AffixRoll roll, String key) {
        AffixDef def = affixes.apply(roll.affixId());
        if (def == null) return null;
        return Messages.item(key, Text.ph("icon", icon("icon.stat." + def.stat().id())),
                Text.ph("value", formatValue(def.stat(), roll.value())),
                Text.ph("stat", Messages.get(def.stat().langKey())),
                Text.ph("tier", tierMark(roll.tier(), def.tiers().size())));
    }

    private Component tierMark(int tier, int maxTier) {
        return Messages.item(tier >= 5 && maxTier >= 5 ? "item.tooltip.tier_top" : "item.tooltip.tier", Text.ph("tier", tier));
    }

    private List<Component> socketLines(ItemData data) {
        List<Component> out = new ArrayList<>();
        for (int i = 0; i < data.sockets; i++) {
            if (i < data.gems.size()) {
                ItemDef gem = items.apply(data.gems.get(i));
                Component gemName = gem == null ? Messages.item("item.tooltip.socket_unknown")
                        : Component.text(gem.name(), gem.rarity() == null ? Palette.TEXT : gem.rarity().color());
                out.add(Messages.item("item.tooltip.socket_filled", Text.ph("icon", icon("icon.ui.socket_filled")),
                        Text.ph("gem", gemName), Text.ph("stats", gem == null ? Component.empty() : statSummary(gem.socketStats()))));
            } else {
                out.add(Messages.item("item.tooltip.socket_empty", Text.ph("icon", icon("icon.ui.socket_empty"))));
            }
        }
        return out;
    }

    private Component statSummary(Map<Stat, Double> stats) {
        Component c = Component.empty();
        boolean first = true;
        for (Map.Entry<Stat, Double> e : stats.entrySet()) {
            if (!first) c = c.append(Component.text(", "));
            c = c.append(Text.mm("<value> <stat>", Text.ph("value", formatValue(e.getKey(), e.getValue())),
                    Text.ph("stat", Messages.get(e.getKey().langKey()))));
            first = false;
        }
        return c;
    }

    private List<Component> setBlock(ItemDef def, TooltipContext ctx) {
        List<Component> out = new ArrayList<>();
        ItemSetDef set = sets.apply(def.setId());
        if (set == null) return out;
        int count = ctx.known() ? ctx.pieces(set.id()) : 0;
        out.add(ctx.known()
                ? Messages.item("item.tooltip.set_header", Text.ph("name", set.name()), Text.ph("count", count), Text.ph("total", set.pieces().size()))
                : Messages.item("item.tooltip.set_header_generic", Text.ph("name", set.name()), Text.ph("total", set.pieces().size())));
        for (String pid : set.pieces()) {
            ItemDef p = items.apply(pid);
            if (p == null) continue;
            boolean on = ctx.known() && ctx.equippedDefs().contains(pid);
            out.add(Messages.item(on ? "item.tooltip.set_piece_on" : "item.tooltip.set_piece_off", Text.ph("name", p.name())));
        }
        for (Map.Entry<Integer, Map<Stat, Double>> b : set.bonuses().entrySet()) {
            boolean active = ctx.known() && count >= b.getKey();
            boolean firstLine = true;
            for (Map.Entry<Stat, Double> s : b.getValue().entrySet()) {
                String key = active ? "item.tooltip.set_bonus_on" : (ctx.known() ? "item.tooltip.set_bonus_off" : "item.tooltip.set_bonus_generic");
                if (!firstLine) key += "_cont";
                out.add(Messages.item(key, Text.ph("pieces", b.getKey()), Text.ph("value", formatValue(s.getKey(), s.getValue())),
                        Text.ph("stat", Messages.get(s.getKey().langKey()))));
                firstLine = false;
            }
        }
        return out;
    }

    private List<Component> descriptionLines(ItemDef def) {
        List<Component> out = new ArrayList<>();
        ConsumeSpec c = def.consume();
        if (c != null) {
            if (c.restoresHealth()) out.add(restoreLine("item.tooltip.consume_health", c.healthFlat(), c.healthPercent()));
            if (c.restoresMana()) out.add(restoreLine("item.tooltip.consume_mana", c.manaFlat(), c.manaPercent()));
            out.add(Messages.item("item.tooltip.consume_cooldown", Text.ph("seconds", Formats.decimal(c.cooldownSeconds()))));
        }
        if (!def.socketStats().isEmpty()) {
            out.add(Messages.item("item.tooltip.gem_effect", Text.ph("stats", statSummary(def.socketStats()))));
        }
        for (String line : TextWrap.wrap(def.description(), FLAVOR_WIDTH)) {
            out.add(Messages.item("item.tooltip.description", Text.ph("text", line)));
        }
        if (c != null) out.add(Messages.item("item.tooltip.consume_hint"));
        if (def.category() == ItemCategory.QUEST) out.add(Messages.item("item.tooltip.quest_item"));
        return out;
    }

    private Component restoreLine(String key, double flat, double percent) {
        Component amount;
        if (flat > 0 && percent > 0) {
            amount = Messages.item("item.tooltip.restore_both", Text.ph("flat", Formats.integer(flat)), Text.ph("percent", Formats.percent(percent)));
        } else if (flat > 0) {
            amount = Messages.item("item.tooltip.restore_flat", Text.ph("flat", Formats.integer(flat)));
        } else {
            amount = Messages.item("item.tooltip.restore_percent", Text.ph("percent", Formats.percent(percent)));
        }
        return Messages.item(key, Text.ph("amount", amount));
    }

    private List<Component> requirementLines(ItemDef def, ItemData data, TooltipContext ctx) {
        List<Component> out = new ArrayList<>();
        int req = data != null ? def.requiredLevel(data.ilvl) : def.baseRequiredLevel();
        boolean showLevel = req > 1;
        boolean showClass = !def.classes().isEmpty();
        if (!showLevel && !showClass) return out;
        Component parts = Component.empty();
        if (showLevel) {
            String key = !ctx.known() || data == null ? "item.tooltip.req_level" : (ctx.level() >= req ? "item.tooltip.req_level_met" : "item.tooltip.req_level_unmet");
            parts = parts.append(Messages.item(key, Text.ph("level", req)));
        }
        if (showClass) {
            if (showLevel) parts = parts.append(Messages.item("item.tooltip.req_separator"));
            Component classes = Component.empty();
            boolean first = true;
            for (String c : def.classes().stream().sorted().toList()) {
                if (!first) classes = classes.append(Messages.item("item.tooltip.req_class_separator"));
                classes = classes.append(Messages.item("item.class." + c));
                first = false;
            }
            String key = !ctx.known() ? "item.tooltip.req_class" : (def.allowsClass(ctx.classId()) ? "item.tooltip.req_class_met" : "item.tooltip.req_class_unmet");
            parts = parts.append(Messages.item(key, Text.ph("classes", classes)));
        }
        out.add(Messages.item("item.tooltip.requirements", Text.ph("parts", parts)));
        return out;
    }

    private List<Component> flavorLines(ItemDef def) {
        List<Component> out = new ArrayList<>();
        for (String line : TextWrap.wrap(def.flavor(), FLAVOR_WIDTH)) {
            out.add(Messages.item("item.tooltip.flavor", Text.ph("text", line)));
        }
        return out;
    }

    private List<Component> footerLines(ItemDef def, ItemData data, TooltipContext ctx) {
        List<Component> out = new ArrayList<>();
        if (data != null && data.locked) out.add(Messages.item("item.tooltip.locked", Text.ph("icon", icon("icon.ui.lock"))));
        if (data != null && data.quality >= 0) {
            out.add(Messages.item("item.tooltip.quality", Text.ph("quality", Messages.item("item.quality.q" + data.quality))));
        }
        if (data != null && data.crafter != null) out.add(Messages.item("item.tooltip.crafter", Text.ph("name", data.crafter)));
        if (data != null) {
            if (data.bound != null) {
                boolean other = ctx.known() && ctx.account() != null && !ctx.account().toString().equals(data.bound);
                out.add(Messages.item(other ? "item.tooltip.bound_other" : "item.tooltip.bound"));
            } else {
                switch (gg.resona.item.model.BindRule.effective(def.bind(), data.rarityEnum())) {
                    case ON_EQUIP -> out.add(Messages.item("item.tooltip.bind_on_equip"));
                    case ON_PICKUP -> out.add(Messages.item("item.tooltip.bind_on_pickup"));
                    default -> {
                    }
                }
            }
        } else if (def.bind() == gg.resona.item.model.BindRule.ON_PICKUP) {
            out.add(Messages.item("item.tooltip.bind_on_pickup"));
        }
        Rarity rarity = data != null ? data.rarityEnum() : (def.rarity() == null ? Rarity.COMMON : def.rarity());
        long sell = ItemBalance.sellValue(def, data != null ? data.ilvl : def.itemLevelMin(), rarity);
        if (sell > 0) {
            out.add(Messages.item(def.stackSize() > 1 ? "item.tooltip.sell_unit" : "item.tooltip.sell",
                    Text.ph("icon", icon("icon.currency.gold")), Text.ph("value", Formats.integer(sell))));
        } else if (def.category() != ItemCategory.QUEST) {
            out.add(Messages.item("item.tooltip.unsellable"));
        }
        return out;
    }

    // ------------------------------------------------------------------ helpers

    /** Glyph followed by a 1px gap, or the lang fallback bullet when the glyph is not in the pack. */
    public static Component icon(String glyph) {
        // has() first: icons arrive with the resource pack; until then the bullet fallback is expected, not a warning
        Glyphs.Glyph g = Glyphs.has(glyph) ? Glyphs.get(glyph) : null;
        if (g != null && g.width() > 0) return Component.empty().append(g.component()).append(Space.of(1));
        return Messages.item("item.tooltip.icon_fallback");
    }

    public static String formatValue(Stat stat, double value) {
        String sign = value < 0 ? "-" : "+";
        double a = Math.abs(value);
        return switch (stat.format()) {
            case FLAT -> sign + Formats.integer(a);
            case DECIMAL -> sign + Formats.decimal(a);
            case PERCENT -> sign + Formats.percent(a);
        };
    }

    /** Requirement check shared by tooltips and equip logic. */
    public static boolean boundToOther(ItemData data, UUID account) {
        return data != null && data.bound != null && account != null && !account.toString().equals(data.bound);
    }
}
