package gg.resona.npc.logic;

import gg.resona.npc.hook.QuestState;
import gg.resona.npc.model.Condition;

import java.util.ArrayList;
import java.util.List;

/** Pure evaluation of {@link Condition} trees. */
public final class Conditions {

    private Conditions() {
    }

    public static boolean test(Condition c, Facts f) {
        return switch (c) {
            case Condition.All a -> {
                for (Condition t : a.terms()) if (!test(t, f)) yield false;
                yield true;
            }
            case Condition.Any a -> {
                for (Condition t : a.terms()) if (test(t, f)) yield true;
                yield false;
            }
            case Condition.Not n -> !test(n.term(), f);
            case Condition.Level l -> f.level() >= l.min() && f.level() <= l.max();
            case Condition.ClassIs k -> f.classId() != null && k.classes().contains(f.classId());
            case Condition.SpecIs s -> s.specs().contains(f.spec() == null ? "none" : f.spec());
            case Condition.Flag fl -> {
                int v = f.flag(fl.key());
                yield v >= fl.min() && v <= fl.max();
            }
            case Condition.Met m -> f.met(m.npc());
            case Condition.Item i -> f.itemCount(i.item()) >= i.amount();
            case Condition.Currency cur -> f.balance(cur.currency()) >= cur.amount();
            case Condition.Discovered d -> f.discovered(d.zone());
            case Condition.Quest q -> {
                QuestState st = f.quest(q.quest());
                yield st != null && q.states().contains(st);
            }
            case Condition.Custom cu -> Boolean.TRUE.equals(f.custom(cu.type(), cu.args()));
        };
    }

    /**
     * The leaf requirements that keep {@code c} from holding, for a locked choice tooltip. For {@code all} the failing
     * terms (recursively); any other failing node is reported as itself. Empty when the condition holds.
     */
    public static List<Condition> unmet(Condition c, Facts f) {
        List<Condition> out = new ArrayList<>();
        collect(c, f, out);
        return out;
    }

    private static void collect(Condition c, Facts f, List<Condition> out) {
        if (test(c, f)) return;
        if (c instanceof Condition.All a) {
            for (Condition t : a.terms()) collect(t, f, out);
        } else {
            out.add(c);
        }
    }
}
