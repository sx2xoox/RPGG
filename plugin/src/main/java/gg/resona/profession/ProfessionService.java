package gg.resona.profession;

import gg.resona.profession.buff.BuffController;
import gg.resona.profession.craft.CraftController;
import gg.resona.profession.gather.GatherController;
import gg.resona.profession.menu.CraftingMenu;
import gg.resona.profession.menu.MasteryMenu;
import gg.resona.profession.menu.MenuContext;
import gg.resona.profession.menu.ProfessionMenu;
import gg.resona.profession.model.NodeDef;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.ProfessionDef;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profession.progress.Mastery;
import gg.resona.profession.progress.ProfessionData;
import gg.resona.profession.progress.ProfessionKeys;
import gg.resona.profession.progress.Progress;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Public API of the profession module: levels, mastery, recipes, buffs and the menus.
 * All methods are main-thread only.
 */
public final class ProfessionService {

    public static final DataKey<ProfessionData> DATA = ProfessionKeys.DATA;

    private final Supplier<ContentView> view;
    private final Progress progress;
    private final GatherController gather;
    private final CraftController craft;
    private final BuffController buffs;
    private final MenuContext menus;

    ProfessionService(Supplier<ContentView> view, Progress progress, GatherController gather, CraftController craft,
                      BuffController buffs, MenuContext menus) {
        this.view = view;
        this.progress = progress;
        this.gather = gather;
        this.craft = craft;
        this.buffs = buffs;
        this.menus = menus;
    }

    // ------------------------------------------------------------------ content

    public Optional<ProfessionDef> profession(Profession p) {
        return Optional.ofNullable(view.get().profession(p));
    }

    public List<RecipeDef> recipes(Profession p) {
        return view.get().recipes(p);
    }

    public Optional<RecipeDef> recipe(String id) {
        return Optional.ofNullable(view.get().recipe(id));
    }

    public Optional<NodeDef> node(String id) {
        return Optional.ofNullable(view.get().node(id));
    }

    /** The gathering node at a block (promoted nodes once their chunk is indexed), if any. */
    public Optional<NodeDef> nodeAt(Block block) {
        return Optional.ofNullable(gather.identify(block));
    }

    // ------------------------------------------------------------------ progress

    public int level(PlayerSession s, Profession p) {
        return progress.level(s, p);
    }

    /** Current XP towards the next level. */
    public long xp(PlayerSession s, Profession p) {
        return s.hasCharacter() ? progress.data(s).entry(p).xp : 0;
    }

    /** Summed effects of the chosen (and still reached) mastery perks. */
    public Mastery mastery(PlayerSession s, Profession p) {
        return progress.mastery(s, p);
    }

    /**
     * Grants profession XP for content of {@code contentLevel} (gray-out and the XP perk apply), e.g. quest rewards.
     * Returns the XP granted.
     */
    public long grantXp(PlayerSession s, Profession p, long amount, int contentLevel) {
        return progress.award(s, p, amount, contentLevel);
    }

    public void setLevel(PlayerSession s, Profession p, int level) {
        progress.setLevel(s, p, level);
    }

    // ------------------------------------------------------------------ buffs

    public List<BuffController.ActiveBuff> activeBuffs(PlayerSession s) {
        return buffs.active(s);
    }

    // ------------------------------------------------------------------ activity state

    public boolean busy(Player p) {
        return gather.gathering(p) || craft.crafting(p);
    }

    // ------------------------------------------------------------------ menus

    /** Overview of all eight professions. {@code back} null = close button. */
    public boolean openOverview(Player p, Runnable back) {
        if (menus.plugin().sessions().active(p) == null) return false;
        new ProfessionMenu(menus, p, back).open();
        return true;
    }

    /**
     * Crafting menu of a crafting profession. With a {@code station} location (block or NPC position) the player
     * can craft while staying near it; without one the menu is a read-only recipe book.
     */
    public boolean openCrafting(Player p, Profession profession, Location station, Runnable back) {
        if (!profession.crafting() || menus.plugin().sessions().active(p) == null) return false;
        new CraftingMenu(menus, p, profession, station, back).show();
        return true;
    }

    public boolean openMastery(Player p, Profession profession, Runnable back) {
        if (menus.plugin().sessions().active(p) == null) return false;
        new MasteryMenu(menus, p, profession, back).open();
        return true;
    }
}
