package gg.resona.cosmetic.ui;

import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.cosmetic.companion.MountController;
import gg.resona.cosmetic.companion.PetController;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/** Opens the cosmetic screens (single entry point for commands, actions, dialogue and other menus). */
public final class Screens {

    private final CosmeticService svc;
    private final PetController pets;
    private final MountController mounts;

    public Screens(CosmeticService svc, PetController pets, MountController mounts) {
        this.svc = svc;
        this.pets = pets;
        this.mounts = mounts;
    }

    private boolean ready(Player p) {
        var s = svc.session(p);
        if (s == null) return false;
        svc.noteCarried(s);              // gear that arrived without a pickup (commands, mail, trade) counts before the counts render
        return true;
    }

    public boolean collection(Player p, @Nullable Runnable back) {
        if (!ready(p)) return false;
        new CollectionMenu(p, svc, this, back).open();
        return true;
    }

    public boolean wardrobe(Player p, @Nullable Runnable back) {
        if (!ready(p)) return false;
        new WardrobeMenu(p, svc, back, false).open();
        return true;
    }

    public boolean wardrobeDyes(Player p, @Nullable Runnable back) {
        if (!ready(p)) return false;
        new WardrobeMenu(p, svc, back, true).open();
        return true;
    }

    public boolean pets(Player p, @Nullable Runnable back) {
        if (!ready(p)) return false;
        new CompanionMenu(p, svc, pets, mounts, this, Kind.PET, back).open();
        return true;
    }

    public boolean mounts(Player p, @Nullable Runnable back) {
        if (!ready(p)) return false;
        new CompanionMenu(p, svc, pets, mounts, this, Kind.MOUNT, back).open();
        return true;
    }

    public boolean exchange(Player p, @Nullable Runnable back) {
        if (!ready(p)) return false;
        new ExchangeMenu(p, svc, back).open();
        return true;
    }

    /** Opens by action name ({@code collection}, {@code wardrobe}, {@code dyes}, {@code pets}, {@code mounts}, {@code exchange}). */
    public boolean open(Player p, String what, @Nullable Runnable back) {
        return switch (what) {
            case "collection" -> collection(p, back);
            case "wardrobe" -> wardrobe(p, back);
            case "dyes" -> wardrobeDyes(p, back);
            case "pets" -> pets(p, back);
            case "mounts" -> mounts(p, back);
            case "exchange" -> exchange(p, back);
            default -> false;
        };
    }
}
