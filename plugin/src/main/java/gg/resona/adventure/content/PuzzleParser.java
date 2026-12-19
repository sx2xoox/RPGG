package gg.resona.adventure.content;

import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.PuzzleType;
import gg.resona.adventure.model.SiteRef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** {@code content/puzzles/*.yml} (docs/modules/diversity_world.md §4). */
public final class PuzzleParser implements ContentParser<PuzzleDef> {

    static final Set<String> ROLES = Set.of("bell", "listen", "plate", "clue", "emitter", "mirror", "target", "blocker");

    @Override
    public PuzzleDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        PuzzleType type = ctx.enumValue(s, "type", PuzzleType.class, null);
        if (type == null) {
            ctx.error(s, "type", "required: bell_sequence | light_beam | pressure_plates");
            return null;
        }
        String name = ctx.requireString(s, "name");
        String zone = ctx.requireString(s, "zone");
        SiteRef site = Read.site(s, "site", ctx);
        if (site == null) site = SiteRef.marker();
        List<PuzzleDef.Element> els = new ArrayList<>();
        for (ConfigurationSection e : ctx.sectionList(s, "elements")) {
            String role = e.getString("role", "");
            if (!ROLES.contains(role)) {
                ctx.error(e, "role", "unknown role '" + role + "'");
                continue;
            }
            double[] at = Read.xyz(e, "at", ctx);
            if (at == null) {
                ctx.error(e, "at", "required [x, z] or [x, y, z]");
                continue;
            }
            els.add(new PuzzleDef.Element(role, at[0], at[1], at[2], e.getInt("value", 0)));
        }
        List<Integer> solution = s.getIntegerList("solution");
        ConfigurationSection r = ctx.section(s, "rewards");
        PuzzleDef.Rewards rewards = r == null ? new PuzzleDef.Rewards(0, null, null)
                : new PuzzleDef.Rewards(ctx.number(r, "xp", 0), r.getString("first"), r.getString("daily"));
        return new PuzzleDef(id, type, name, zone, site, els, solution, s.getString("lore"), s.getString("hidden"),
                rewards, ctx.strings(s, "hint"), riddles(s, ctx));
    }

    /** {@code riddles: [[line, ...], ...]}: other wordings of the same clue, one read per day (§4.4). */
    static List<List<String>> riddles(ConfigurationSection s, ContentContext ctx) {
        List<List<String>> out = new ArrayList<>();
        if (!s.contains("riddles")) return out;
        for (Object o : s.getList("riddles", List.of())) {
            if (!(o instanceof List<?> l)) {
                ctx.error(s, "riddles", "expected a list of line lists");
                continue;
            }
            List<String> lines = new ArrayList<>();
            for (Object x : l) if (x != null) lines.add(String.valueOf(x));
            out.add(lines);
        }
        return out;
    }
}
