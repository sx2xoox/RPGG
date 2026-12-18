package gg.resona.activity.content;

import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.TournamentDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentParser;
import org.bukkit.configuration.ConfigurationSection;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** {@code content/tournaments/*.yml} (docs/modules/diversity_activities.md §2). */
public final class TournamentParser implements ContentParser<TournamentDef> {

    @Override
    public TournamentDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        String name = ctx.requireString(s, "name");
        String zone = ctx.requireString(s, "zone");
        List<LocalTime> times = new ArrayList<>();
        for (String t : ctx.strings(s, "times")) {
            try {
                times.add(LocalTime.parse(t.length() == 4 ? "0" + t : t));
            } catch (Exception e) {
                ctx.error(s, "times", "bad time '" + t + "' (HH:mm)");
            }
        }
        if (times.isEmpty()) ctx.error(s, "times", "a tournament needs at least one start time");
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (String d : ctx.strings(s, "days")) {
            try {
                days.add(DayOfWeek.valueOf(d.trim().toUpperCase(Locale.ROOT)));
            } catch (Exception e) {
                ctx.error(s, "days", "bad day '" + d + "'");
            }
        }
        if (days.isEmpty()) days = EnumSet.allOf(DayOfWeek.class);
        int warn = ctx.integer(s, "warn_seconds", 180);
        int dur = ctx.integer(s, "duration_seconds", 720);
        if (dur < 60 || dur > 3600) ctx.error(s, "duration_seconds", "duration out of range [60, 3600]");
        List<ActReward> places = new ArrayList<>();
        for (String k : List.of("first", "second", "third")) places.add(RewardParse.parse(ctx.section(s, "places"), k, ctx));
        return new TournamentDef(id, name, zone, new LinkedHashSet<>(ctx.strings(s, "tables")), times, days,
                Math.clamp(warn, 0, 1800), Math.clamp(dur, 60, 3600), Math.max(1, ctx.integer(s, "min_catches", 3)),
                RewardParse.parse(s, "participation", ctx), places, s.getString("first_win_item"), s.getString("win_title"),
                ctx.strings(s, "description"));
    }
}
