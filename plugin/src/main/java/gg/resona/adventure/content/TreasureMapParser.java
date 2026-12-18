package gg.resona.adventure.content;

import gg.resona.adventure.model.SiteRef;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/** {@code content/treasure_maps/*.yml} (docs/modules/diversity_world.md §3). */
public final class TreasureMapParser implements ContentParser<TreasureMapDef> {

    @Override
    public TreasureMapDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String item = ctx.requireString(s, "item");
        String zone = ctx.requireString(s, "zone");
        String loot = ctx.requireString(s, "loot");
        double[] lv = Read.numbers(s, "level", ctx);
        int lmin = 1, lmax = 100;
        if (lv != null && lv.length == 2) {
            lmin = (int) lv[0];
            lmax = (int) lv[1];
        } else {
            ctx.error(s, "level", "expected [min, max]");
        }
        List<TreasureMapDef.DigSite> sites = new ArrayList<>();
        int random = 0;
        int i = 0;
        for (ConfigurationSection c : ctx.sectionList(s, "sites")) {
            if (c.contains("random")) {
                random += Math.max(0, c.getInt("random"));
                continue;
            }
            SiteRef ref = Read.site(c, ctx);
            if (ref != null) sites.add(new TreasureMapDef.DigSite(c.getString("id", id + "_" + i), ref, c.getString("hint")));
            i++;
        }
        if (sites.isEmpty() && random == 0) ctx.error(s, "sites", "a map needs at least one dig site");
        TreasureMapDef.Guardians guardians = TreasureMapDef.Guardians.NONE;
        ConfigurationSection g = ctx.section(s, "guardians");
        if (g != null) {
            guardians = new TreasureMapDef.Guardians(Math.clamp(ctx.number(g, "chance", 0), 0, 1),
                    ctx.strings(g, "mobs"), Math.clamp(ctx.integer(g, "count", 2), 1, 6));
        }
        TreasureMapDef.Chain chain = TreasureMapDef.Chain.NONE;
        ConfigurationSection ch = ctx.section(s, "chain");
        if (ch != null) chain = new TreasureMapDef.Chain(Math.clamp(ctx.number(ch, "chance", 0), 0, 1), ctx.strings(ch, "hidden"));
        return new TreasureMapDef(id, item, zone, lmin, lmax, loot, sites, random, guardians, chain);
    }
}
