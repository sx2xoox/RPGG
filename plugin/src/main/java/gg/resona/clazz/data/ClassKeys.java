package gg.resona.clazz.data;

import gg.resona.profile.DataKey;

/** Persistent data keys owned by the class module. */
public final class ClassKeys {
    private ClassKeys() {
    }

    public static final DataKey<SkillData> SKILLS = DataKey.character("clazz.skills", SkillData.class, SkillData::new);
    public static final DataKey<ClassCharacterData> CHARACTER =
            DataKey.character("clazz.character", ClassCharacterData.class, ClassCharacterData::new);
    public static final DataKey<TalentData> TALENTS = DataKey.character("clazz.talents", TalentData.class, TalentData::new);
    public static final DataKey<ClassSettings> SETTINGS = DataKey.account("clazz.settings", ClassSettings.class, ClassSettings::new);
}
