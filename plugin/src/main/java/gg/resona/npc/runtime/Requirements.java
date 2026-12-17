package gg.resona.npc.runtime;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.model.Condition;
import gg.resona.zone.ZoneService;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Tooltip lines for the unmet requirements of a locked choice. */
final class Requirements {

    private final RuntimeFacts.Services services;
    private final Hooks hooks;

    Requirements(RuntimeFacts.Services services, Hooks hooks) {
        this.services = services;
        this.hooks = hooks;
    }

    List<Component> lines(List<Condition> unmet) {
        Set<String> seen = new LinkedHashSet<>();
        List<Component> out = new ArrayList<>();
        for (Condition c : unmet) {
            Component line = describe(c);
            String key = Text.plain(line);
            if (seen.add(key)) out.add(line);
        }
        return out;
    }

    private Component describe(Condition c) {
        return switch (c) {
            case Condition.Level l -> l.max() == Integer.MAX_VALUE
                    ? Messages.item("npc.req.level", Text.ph("min", l.min()))
                    : Messages.item("npc.req.level_range", Text.ph("min", l.min()), Text.ph("max", l.max()));
            case Condition.ClassIs k -> Messages.item("npc.req.class", Text.ph("classes", String.join(", ", classNames(k.classes()))));
            case Condition.SpecIs s -> s.specs().equals(Set.of("none"))
                    ? Messages.item("npc.req.no_spec")
                    : Messages.item("npc.req.spec", Text.ph("specs", String.join(", ", specNames(s.specs()))));
            case Condition.Item i -> Messages.item("npc.req.item", Text.ph("item", itemName(i.item())), Text.ph("amount", i.amount()));
            case Condition.Currency cur -> Messages.item("npc.req.currency", Text.ph("amount", gg.resona.core.util.Formats.integer(cur.amount())),
                    Text.ph("currency", Messages.get("currency." + cur.currency().id())));
            case Condition.Discovered d -> Messages.item("npc.req.discovered", Text.ph("zone", zoneName(d.zone())));
            case Condition.Quest q -> Messages.item("npc.req.quest");
            case Condition.Custom cu -> {
                ConditionProvider p = hooks.condition(cu.type());
                Component d = p == null ? null : p.describe(cu.args());
                yield d != null ? Text.noItalic(d).colorIfAbsent(gg.resona.core.text.Palette.MUTED) : Messages.item("npc.req.other");
            }
            default -> Messages.item("npc.req.other");
        };
    }

    private List<String> classNames(Set<String> ids) {
        ClassService cs = services.classes();
        List<String> out = new ArrayList<>();
        for (String id : ids) out.add(cs == null ? id : cs.find(id).map(ClassDef::name).orElse(id));
        return out;
    }

    private List<String> specNames(Set<String> ids) {
        ClassService cs = services.classes();
        List<String> out = new ArrayList<>();
        for (String id : ids) {
            String name = id;
            if (cs != null) {
                for (ClassDef c : cs.playable()) {
                    if (c.specs().containsKey(id)) name = c.specs().get(id).name();
                }
            }
            out.add(name);
        }
        return out;
    }

    private String itemName(String id) {
        ItemService is = services.items();
        return is == null ? id : is.def(id).map(d -> Text.plain(Text.mm(d.name()))).orElse(id);
    }

    private String zoneName(String id) {
        ZoneService z = services.zones();
        return z == null ? id : z.zone(id).map(d -> Text.plain(Text.mm(d.name()))).orElse(id);
    }
}
