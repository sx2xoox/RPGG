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
import gg.resona.item.HeldWeapon;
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
    private gg.resona.clazz.talent.TalentService talents;
    private SpecPricing specPricing = new SpecPricing(300, 5);

    /** Result of choosing or changing a specialization. */
    public enum SpecResult { OK, UNKNOWN, LEVEL, SAME, IN_COMBAT, NOT_ENOUGH_GOLD, NO_CHARACTER }

    /** Spec change pricing from {@code modules/clazz.yml} → {@code spec.change}. The first choice is free. */
    public record SpecPricing(long goldPerLevel, int maxMultiplier) {
    }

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
        engine.familyResolver(s -> {
            WeaponFamily f = heldFamily(s);
            return f != null ? f.type() : chosenWeapon(s);
        });
    }

    /** Opens the specialization screen; {@code back} (may be null) is where its back button / Escape returns. */
    @FunctionalInterface
    public interface SpecScreen {
        void open(Player player, boolean change, Runnable back);
    }

    /** Wiring of the talent system (after {@link #wire}). */
    public void wireTalents(gg.resona.clazz.talent.TalentService talents, SpecPricing pricing,
                            SpecScreen specScreen) {
        this.talents = talents;
        this.specPricing = pricing;
        this.specScreen = specScreen;
    }

    public void configureSpec(SpecPricing pricing) {
        this.specPricing = pricing;
    }

    private SpecScreen specScreen;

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

    /**
     * Family of the held weapon, or null. In stance the selection may be parked on an empty slot
     * while the weapon stays in its own slot; {@link HeldWeapon} points at the real weapon then.
     */
    public WeaponFamily heldFamily(PlayerSession s) {
        return s == null || !s.hasCharacter() ? null : family(s, HeldWeapon.stack(s));
    }

    /**
     * Why Resonance Stance cannot be entered with the held item, as a lang key; null when the held item is
     * not a weapon at all (plain hand swap stays silent) or stance entry would succeed.
     */
    public String stanceBlockKey(PlayerSession s) {
        if (s == null || !s.hasCharacter()) return null;
        ClassDef c = classOf(s).orElse(null);
        if (c == null) return null;
        RpgItemView v = items.read(s.player().getInventory().getItemInMainHand()).orElse(null);
        if (v == null || v.def().category() != ItemCategory.WEAPON || v.def().weaponType() == null) return null;
        if (c.weapon(v.def().weaponType()) == null) return "clazz.stance.wrong_weapon";
        return switch (items.canUse(s.player(), v)) {
            case LEVEL -> "clazz.stance.level";
            case BOUND_OTHER -> "clazz.stance.bound_other";
            case CLASS -> "clazz.stance.wrong_weapon";
            default -> null;
        };
    }

    /** Required level of the held weapon, for the stance level feedback. */
    public int heldWeaponRequiredLevel(PlayerSession s) {
        return items.read(s.player().getInventory().getItemInMainHand())
                .map(RpgItemView::requiredLevel).orElse(1);
    }

    /** Specialization id or null. */
    public String specialization(PlayerSession s) {
        return s.hasCharacter() ? characterData(s).spec : null;
    }

    /**
     * Sets the specialization without cost or checks beyond class and level (admin tool, quests). The old
     * specialization's skills and talent ranks are refunded. Returns false when the class has no such spec
     * or the level is too low.
     */
    public boolean setSpecialization(PlayerSession s, String specId) {
        ClassDef c = classOf(s).orElse(null);
        if (c == null || (specId != null && !c.specs().containsKey(specId))) return false;
        if (specId != null && s.level() < ClassDef.SPEC_LEVEL) return false;
        ClassCharacterData d = characterData(s);
        String old = d.spec;
        if (old != null && !old.equals(specId)) skills.forgetSpecSkills(s, old);
        d.spec = specId;
        d.specChosenAt = specId == null ? 0 : System.currentTimeMillis();
        s.character().data().markDirty();
        skills.ensureValid(s);
        if (talents != null) talents.ensureValid(s);
        plugin.stats().markDirty(s);
        return true;
    }

    /** Gold the character pays to change specialization now (0 for the first choice). */
    public long specChangeCost(PlayerSession s) {
        if (specialization(s) == null) return 0;
        int changes = gg.resona.clazz.talent.TalentService.data(s).specChanges;
        return Math.max(0, specPricing.goldPerLevel()) * Math.max(1, s.level())
                * Math.min(Math.max(1, specPricing.maxMultiplier()), changes + 1);
    }

    /**
     * Player-facing specialization choice: free the first time, then paid in gold ({@link #specChangeCost}).
     * Refused in combat. The old specialization's skills and talent points are refunded.
     */
    public SpecResult chooseSpecialization(PlayerSession s, String specId) {
        if (s == null || !s.hasCharacter() || s.isLoading()) return SpecResult.NO_CHARACTER;
        ClassDef c = classOf(s).orElse(null);
        if (c == null || specId == null || !c.specs().containsKey(specId)) return SpecResult.UNKNOWN;
        if (s.level() < ClassDef.SPEC_LEVEL) return SpecResult.LEVEL;
        String old = specialization(s);
        if (specId.equals(old)) return SpecResult.SAME;
        if (s.inCombat()) return SpecResult.IN_COMBAT;
        long cost = specChangeCost(s);
        if (cost > 0) {
            gg.resona.core.economy.WalletService wallet = plugin.services().find(gg.resona.core.economy.WalletService.class).orElse(null);
            if (wallet == null || !wallet.withdraw(s, gg.resona.core.economy.Currency.GOLD, cost, "spec_change")) {
                return SpecResult.NOT_ENOUGH_GOLD;
            }
        }
        if (old != null) {
            gg.resona.clazz.talent.TalentService.data(s).specChanges++;
            s.character().data().markDirty();
        }
        setSpecialization(s, specId);
        gg.resona.core.event.RpgActivityEvent.fire(s.player(), gg.resona.core.event.Activity.SPEC_CHOOSE, specId, 1,
                java.util.Map.of("class", c.id(), "change", Boolean.toString(old != null)));
        return SpecResult.OK;
    }

    /** Opens the talent tree of the active character. Returns false without a character. */
    public boolean openTalentMenu(Player p, Runnable back) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || talents == null || skills == null) return false;
        if (classOf(s).isEmpty()) return false;
        new gg.resona.clazz.menu.TalentMenu(p, s, talents, this, skills, back, null).open();
        return true;
    }

    /** Talent system, null until the module wired it. */
    public gg.resona.clazz.talent.TalentService talents() {
        return talents;
    }

    /**
     * Opens the specialization comparison screen for a first choice (level 30+, no spec yet). Players who
     * already chose are told to visit a class trainer. Returns true when the screen opened.
     */
    public boolean openSpecSelect(Player p) {
        return openSpecSelect(p, null);
    }

    /** {@link #openSpecSelect(Player)} with a way back (talent menu, hub); null = the back button just closes. */
    public boolean openSpecSelect(Player p, Runnable back) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || specScreen == null) return false;
        if (s.level() < ClassDef.SPEC_LEVEL) {
            Messages.send(p, "clazz.spec.need_level", gg.resona.core.text.Text.ph("level", ClassDef.SPEC_LEVEL));
            return false;
        }
        if (specialization(s) != null) {
            Messages.send(p, "clazz.spec.visit_trainer");
            return false;
        }
        specScreen.open(p, false, back);
        return true;
    }

    /**
     * Opens the specialization screen in change mode (class trainer NPCs call this). Works for the first
     * choice too; changes cost gold. Returns true when the screen opened.
     */
    public boolean openSpecChange(Player p) {
        return openSpecChange(p, null);
    }

    /** {@link #openSpecChange(Player)} with a way back (trainer dialogue); null = the back button just closes. */
    public boolean openSpecChange(Player p, Runnable back) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || specScreen == null) return false;
        if (s.level() < ClassDef.SPEC_LEVEL) {
            Messages.send(p, "clazz.spec.need_level", gg.resona.core.text.Text.ph("level", ClassDef.SPEC_LEVEL));
            return false;
        }
        specScreen.open(p, true, back);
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
        if (talents != null) talents.wipe(s);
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
