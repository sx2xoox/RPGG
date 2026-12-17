package gg.resona.clazz;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.content.ClassContentValidator;
import gg.resona.clazz.data.ClassCharacterData;
import gg.resona.clazz.data.ClassKeys;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.select.SelectController;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.ItemCategory;
import gg.resona.item.model.WeaponType;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Playable classes, the active character's class/weapon/specialization and character-select entry
 * points. Main thread only. Published by the class module.
 */
public final class ClassService {

    private final ResonaPlugin plugin;
    private final ContentRegistry<ClassDef> registry;
    private final ItemService items;
    private SkillEngine engine;
    private SelectController select;
    private SkillService skills;

    public ClassService(ResonaPlugin plugin, ContentRegistry<ClassDef> registry, ItemService items) {
        this.plugin = plugin;
        this.registry = registry;
        this.items = items;
    }

    /** Wiring done by the module after every part exists. */
    public void wire(SkillEngine engine, SelectController select, SkillService skills) {
        this.engine = engine;
        this.select = select;
        this.skills = skills;
    }

    // ------------------------------------------------------------------ definitions

    public Optional<ClassDef> find(String id) {
        return id == null ? Optional.empty() : registry.find(id);
    }

    /** Classes offered at character creation, in design order. */
    public List<ClassDef> playable() {
        List<ClassDef> out = new ArrayList<>();
        for (String id : ClassContentValidator.REQUIRED_CLASSES) registry.find(id).ifPresent(out::add);
        return out;
    }

    /** Main stat of a class (STRENGTH when unknown). */
    public Stat mainStat(String classId) {
        return find(classId).map(ClassDef::mainStat).orElse(Stat.STRENGTH);
    }

    // ------------------------------------------------------------------ character

    public Optional<ClassDef> classOf(PlayerSession s) {
        return s != null && s.hasCharacter() ? find(s.classId()) : Optional.empty();
    }

    public ClassCharacterData characterData(PlayerSession s) {
        return s.character().get(ClassKeys.CHARACTER);
    }

    /** Weapon family chosen at creation (class default when unknown). */
    public WeaponType chosenWeapon(PlayerSession s) {
        ClassDef c = classOf(s).orElse(null);
        if (c == null) return null;
        String raw = characterData(s).weapon;
        if (raw != null) {
            for (WeaponType t : c.weapons().keySet()) if (t.id().equals(raw)) return t;
        }
        return c.defaultWeapon().type();
    }

    /**
     * The class weapon family of an item, when it is a usable weapon of the character's class; else null.
     */
    public WeaponFamily family(PlayerSession s, ItemStack stack) {
        ClassDef c = classOf(s).orElse(null);
        if (c == null || stack == null || stack.isEmpty()) return null;
        RpgItemView v = items.read(stack).orElse(null);
        if (v == null || v.def().category() != ItemCategory.WEAPON || v.def().weaponType() == null) return null;
        WeaponFamily f = c.weapon(v.def().weaponType());
        if (f == null) return null;
        if (!items.canUse(s.player(), v).ok()) return null;
        return f;
    }

    /** Family of the weapon in the main hand, or null. */
    public WeaponFamily heldFamily(PlayerSession s) {
        return s == null || !s.hasCharacter() ? null : family(s, s.player().getInventory().getItemInMainHand());
    }

    /** Specialization id or null. */
    public String specialization(PlayerSession s) {
        return s.hasCharacter() ? characterData(s).spec : null;
    }

    /**
     * Sets the specialization (used by the specialization system once the level-30 trial is done).
     * Returns false when the class has no such spec or the level is too low.
     */
    public boolean setSpecialization(PlayerSession s, String specId) {
        ClassDef c = classOf(s).orElse(null);
        if (c == null || (specId != null && !c.specs().containsKey(specId))) return false;
        if (specId != null && s.level() < ClassDef.SPEC_LEVEL) return false;
        ClassCharacterData d = characterData(s);
        d.spec = specId;
        d.specChosenAt = specId == null ? 0 : System.currentTimeMillis();
        s.character().data().markDirty();
        skills.ensureValid(s);
        return true;
    }

    /**
     * Changes the active character's class (admin tool). Skills are wiped and the new class's starting
     * skills granted; items are left alone.
     */
    public boolean setClass(PlayerSession s, String classId) {
        ClassDef c = find(classId).orElse(null);
        if (c == null || !s.hasCharacter()) return false;
        engine.unload(s);
        s.character().classId(c.id());
        ClassCharacterData d = characterData(s);
        d.weapon = c.defaultWeapon().type().id();
        d.spec = null;
        d.specChosenAt = 0;
        skills.wipe(s);
        skills.grantStartingSkills(s, c);
        s.character().data().markDirty();
        plugin.stats().markDirty(s);
        return true;
    }

    // ------------------------------------------------------------------ character select

    /** True while the player is in the character-select limbo. */
    public boolean inCharacterSelect(Player p) {
        return select.inLimbo(p.getUniqueId());
    }

    /**
     * Saves the active character and returns the player to character selection. Refused (with a
     * message) in combat or while loading.
     */
    public boolean returnToCharacterSelect(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isLoading()) return false;
        if (s.inCombat()) {
            Messages.send(p, "clazz.select.return_in_combat");
            return false;
        }
        engine.unload(s);
        plugin.profiles().returnToSelection(p);
        return true;
    }
}
