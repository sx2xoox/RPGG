package gg.resona.profession.progress;

import gg.resona.profession.buff.BuffData;
import gg.resona.profession.model.Profession;
import gg.resona.profile.DataKey;

/** Character data keys of the module. */
public final class ProfessionKeys {

    /** Levels, XP and chosen mastery perks. */
    public static final DataKey<ProfessionData> DATA = DataKey.character("profession.data", ProfessionData.class, ProfessionData::new);
    /** Active food and elixir buffs (remaining time counts down only while online). */
    public static final DataKey<BuffData> BUFFS = DataKey.character("profession.buffs", BuffData.class, BuffData::new);

    private ProfessionKeys() {
    }

    public static String langName(Profession p) {
        return "profession.name." + p.id();
    }
}
