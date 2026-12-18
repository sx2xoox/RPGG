package gg.resona.builds;

import gg.resona.builds.model.UniqueEffectDef;
import gg.resona.core.text.LoreWrap;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.model.ItemData;
import gg.resona.item.model.ItemDef;
import gg.resona.item.render.TooltipContext;
import gg.resona.item.render.Tooltips;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;

/** Tooltip section: the item's unique effect, and the mechanic of its set's piece bonus. */
final class UniqueTooltips implements Tooltips.Section {

    private final UniqueEngine engine;

    UniqueTooltips(UniqueEngine engine) {
        this.engine = engine;
    }

    @Override
    public List<Component> lines(ItemDef def, ItemData data, TooltipContext ctx) {
        List<Component> out = new ArrayList<>();
        UniqueEffectDef u = engine.ofItem(def.id());
        if (u != null) {
            out.add(Messages.item(u.skillPatch() != null ? "builds.tooltip.head_mythic" : u.qualityScaled()
                    ? "builds.tooltip.head_masterwork" : "builds.tooltip.head", Text.ph("name", Text.mm(u.name()))));
            for (String line : u.description()) out.addAll(LoreWrap.wrap(Text.item("<c:text>" + line + "</c:text>"), LoreWrap.WIDTH, false));
            if (u.qualityScaled() && data != null) {
                out.add(Messages.item("builds.tooltip.quality", Text.ph("percent", Math.round((0.8 + 0.05 * Math.clamp(data.quality, 0, 4)) * 100))));
            }
            out.add(axes(u));
        }
        if (def.setId() != null) {
            for (UniqueEffectDef s : engine.ofSet(def.setId())) {
                boolean on = ctx.known() && ctx.pieces(def.setId()) >= s.setPieces();
                out.add(Messages.item(on ? "builds.tooltip.set_on" : "builds.tooltip.set_off", Text.ph("pieces", s.setPieces()),
                        Text.ph("name", Text.mm(s.name()))));
                for (String line : s.description()) out.addAll(LoreWrap.wrap(Text.item((on ? "<c:text>" : "<c:dim>") + line
                        + (on ? "</c:text>" : "</c:dim>")), LoreWrap.WIDTH, false));
            }
        }
        return out;
    }

    private static Component axes(UniqueEffectDef u) {
        StringBuilder sb = new StringBuilder();
        for (String a : u.axes()) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append(Messages.raw("builds.axis." + a));
        }
        return Messages.item("builds.tooltip.axes", Text.ph("axes", sb.toString()));
    }
}
