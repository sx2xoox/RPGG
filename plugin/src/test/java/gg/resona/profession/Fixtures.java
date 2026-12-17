package gg.resona.profession;

import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.PerkDef;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.Yield;
import gg.resona.profession.progress.Mastery;
import gg.resona.profession.progress.ProfessionData;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Small hand-made definitions for the pure-logic tests. */
final class Fixtures {

    private Fixtures() {
    }

    static NodeDef node(String id, double density, boolean exposed, List<Yield> yields) {
        return new NodeDef(id, "rustwood", Profession.MINING, 1, 1, Set.of(Material.STONE), Material.COPPER_ORE,
                NodeDef.Depleted.REAL, null, density, exposed, -64, 320, 60, 3, 30, yields, true);
    }

    static NodeDef node(String id, double density) {
        return node(id, density, false, List.of(new Yield(List.of("copper_ore"), 1, 1, 1, false)));
    }

    /** Mastery of {@code p} at {@code level} with one perk of {@code effect}/{@code value} chosen at milestone 25. */
    static Mastery mastery(Profession p, int level, PerkEffect effect, double value) {
        Map<Integer, List<PerkDef>> perks = new HashMap<>();
        for (int m : ProfessionDef.MILESTONES) perks.put(m, new ArrayList<>());
        perks.get(25).add(new PerkDef("test_perk", p, 25, "test", List.of(), effect, value));
        ProfessionDef def = new ProfessionDef(p, p.id(), List.of(), "profession/" + p.id(), Material.BOOK, Set.of(), perks, 0xFFFFFF);
        ProfessionData.Entry e = new ProfessionData.Entry();
        e.level = level;
        e.perks.put("25", "test_perk");
        return Mastery.of(def, e);
    }
}
