package gg.resona.activity.content;

import gg.resona.activity.model.ActReward;
import gg.resona.activity.model.CommissionDef;
import gg.resona.activity.model.FishSpecies;
import gg.resona.activity.model.MilestoneDef;
import gg.resona.activity.model.RaceDef;
import gg.resona.activity.model.TournamentDef;
import gg.resona.core.content.ContentIssues;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/** Cross references of the activity content. A lookup that answers true/null stands for a module that is not running. */
public final class ActivityValidator {

    public interface Refs {
        boolean zone(String id);

        boolean item(String id);

        boolean title(String id);

        boolean faction(String id);

        boolean poi(String id);

        boolean profession(String id);

        /** Profession of a recipe, null when unknown. */
        @Nullable String recipeProfession(String id);

        /** Profession of a gathering node or fishing table, null when unknown. */
        @Nullable String nodeProfession(String id);

        /** Fish item ids that some fishing table can catch. */
        Set<String> catchableFish();
    }

    private ActivityValidator() {
    }

    public static void validate(Map<String, FishSpecies> fish, Map<String, TournamentDef> tournaments,
                                Map<String, CommissionDef> commissions, Map<String, MilestoneDef> milestones,
                                Map<String, RaceDef> races, Refs r, ContentIssues issues) {
        for (FishSpecies f : fish.values()) {
            if (!r.item(f.id())) issues.error("fish_records:" + f.id(), "unknown item '" + f.id() + "'");
        }
        for (String f : r.catchableFish()) {
            if (!fish.containsKey(f)) issues.warn("fish_records", "fish '" + f + "' has no size table (no length, no records)");
        }
        for (TournamentDef t : tournaments.values()) {
            String w = "tournaments:" + t.id();
            if (!r.zone(t.zone())) issues.error(w + ".zone", "unknown zone '" + t.zone() + "'");
            for (String tb : t.tables()) {
                if (!"fishing".equals(r.nodeProfession(tb))) issues.error(w + ".tables", "'" + tb + "' is not a fishing table");
            }
            reward(w + ".participation", t.participation(), r, issues);
            for (ActReward p : t.places()) reward(w + ".places", p, r, issues);
            if (t.firstWin() != null && !r.item(t.firstWin())) issues.error(w + ".first_win_item", "unknown item '" + t.firstWin() + "'");
            if (t.winTitle() != null && !r.title(t.winTitle())) issues.error(w + ".win_title", "unknown title '" + t.winTitle() + "'");
        }
        for (CommissionDef c : commissions.values()) {
            String w = "commissions:" + c.id();
            if (!r.profession(c.profession())) issues.error(w + ".profession", "unknown profession '" + c.profession() + "'");
            for (String k : c.keys()) {
                switch (c.kind()) {
                    case CRAFT -> {
                        String p = r.recipeProfession(k);
                        if (p == null) issues.error(w + ".keys", "unknown recipe '" + k + "'");
                        else if (!p.equals(c.profession())) issues.error(w + ".keys", "recipe '" + k + "' belongs to " + p);
                    }
                    case GATHER -> {
                        String p = r.nodeProfession(k);
                        if (p == null) issues.error(w + ".keys", "unknown gathering node '" + k + "'");
                        else if (!p.equals(c.profession())) issues.error(w + ".keys", "node '" + k + "' belongs to " + p);
                    }
                    case FISH -> {
                        if (!fish.containsKey(k)) issues.error(w + ".keys", "fish '" + k + "' has no size table");
                    }
                }
            }
            if (c.kind() == CommissionDef.Kind.FISH && c.minLength() > 0) {
                for (String k : c.keys()) {
                    FishSpecies f = fish.get(k);
                    if (f != null && c.minLength() >= f.maxCm()) issues.error(w + ".min_length", "longer than the biggest " + k);
                }
            }
            if (c.faction() != null && !r.faction(c.faction())) issues.error(w + ".faction", "unknown faction '" + c.faction() + "'");
            reward(w + ".rewards", c.rewards(), r, issues);
        }
        for (MilestoneDef m : milestones.values()) {
            String w = "explore_milestones:" + m.id();
            if (!m.region().isEmpty() && !r.zone(m.region())) issues.error(w + ".region", "unknown zone '" + m.region() + "'");
            reward(w + ".rewards", m.rewards(), r, issues);
        }
        for (RaceDef d : races.values()) {
            String w = "races:" + d.id();
            if (!r.zone(d.zone())) issues.error(w + ".zone", "unknown zone '" + d.zone() + "'");
            if (d.start().poi() != null && !r.poi(d.start().poi())) issues.error(w + ".start", "unknown poi '" + d.start().poi() + "'");
            for (RaceDef.Point p : d.checkpoints()) {
                if (p.poi() != null && !r.poi(p.poi())) issues.error(w + ".checkpoints", "unknown poi '" + p.poi() + "'");
            }
            reward(w + ".rewards", d.rewards(), r, issues);
        }
    }

    private static void reward(String w, ActReward a, Refs r, ContentIssues issues) {
        if (a == null) return;
        for (String i : a.items().keySet()) if (!r.item(i)) issues.error(w, "unknown item '" + i + "'");
        for (String t : a.titles()) if (!r.title(t)) issues.error(w, "unknown title '" + t + "'");
        for (String f : a.reputation().keySet()) if (!r.faction(f)) issues.error(w, "unknown faction '" + f + "'");
    }
}
