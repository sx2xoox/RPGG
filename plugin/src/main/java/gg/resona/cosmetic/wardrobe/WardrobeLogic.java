package gg.resona.cosmetic.wardrobe;

import gg.resona.cosmetic.data.WardrobeData;
import gg.resona.item.model.EquipSlot;
import gg.resona.item.model.ItemDef;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.function.Function;
import java.util.function.Predicate;

/** Pure resolution of what an equipped item looks like for its wearer (no Bukkit). */
public final class WardrobeLogic {

    /** Model used for "hidden helmet": an item definition that draws nothing on the head. */
    public static final String HIDDEN_HELMET_MODEL = "cosmetic/hidden_helmet";

    /**
     * Resolved look. Null fields keep the item's own value.
     *
     * @param appearance the chosen look (null = own look or hidden helmet)
     * @param dye        dye id applied (null = none)
     */
    public record Resolved(@Nullable String model, @Nullable String asset, boolean hideAsset, @Nullable Integer color,
                           @Nullable Appearance appearance, boolean hidden, @Nullable String dye) {
    }

    /** Pack lookups for class variants and 3D head models (kept out so tests need no pack). */
    public interface Pack {
        String classModel(String model, String classId);

        String classAsset(String asset, String classId);

        boolean isHeadModel(String model);
    }

    private WardrobeLogic() {
    }

    /**
     * @param owns     whether the wearer owns an appearance (any of its items collected)
     * @param dyeColor dye id to colour (null when unknown)
     * @return the look to apply, or null to render the item unchanged
     */
    public static @Nullable Resolved resolve(ItemDef def, String classId, WardrobeData w, AppearanceCatalog catalog,
                                             Predicate<Appearance> owns, Function<String, Integer> dyeColor, Pack pack) {
        String kind = Kinds.of(def);
        if (kind == null) return null;
        String choice = w.looks.get(kind);
        Appearance app = null;
        boolean hidden = false;
        if (WardrobeData.HIDDEN.equals(choice) && def.slot() == EquipSlot.HELMET) {
            hidden = true;
        } else if (choice != null) {
            Appearance a = catalog.get(choice);
            if (a != null && Kinds.fits(a.kind(), kind) && owns.test(a) && !a.items().contains(def.id())) app = a;
        }
        String model = null;
        String asset = null;
        boolean hide = false;
        if (hidden) {
            model = HIDDEN_HELMET_MODEL;
            hide = true;
        } else if (app != null) {
            boolean armor = def.slot() != null && def.slot().isArmor();
            model = armor ? pack.classModel(app.model(), classId) : app.model();
            if (armor) {
                if (def.slot() == EquipSlot.HELMET && (app.kind().equals(Kinds.ANY_HELMET) || pack.isHeadModel(model))) hide = true;
                else asset = app.asset() == null ? null : pack.classAsset(app.asset(), classId);
            }
        }
        Integer color = null;
        String dye = null;
        if (!hidden && def.slot() != null && def.slot().isArmor()) {
            boolean headItem = hide || (app == null && def.slot() == EquipSlot.HELMET
                    && pack.isHeadModel(pack.classModel(def.model(), classId)));
            String d = w.dyes.get(Kinds.slotKey(def.slot()));
            if (d != null && !headItem) {
                color = dyeColor.apply(d);
                if (color != null) dye = d;
            }
        }
        if (model == null && asset == null && !hide && color == null) return null;
        return new Resolved(model, asset, hide, color, app, hidden, dye);
    }

    /** Whether a wardrobe choice still points at something valid (used to clean stale choices). */
    public static boolean validChoice(String kind, String choice, AppearanceCatalog catalog) {
        if (WardrobeData.HIDDEN.equals(choice)) return kind.startsWith("helmet:");
        Appearance a = catalog.get(choice);
        return a != null && Kinds.fits(a.kind(), kind);
    }

    /** Number of appearances owned among {@code all}. */
    public static int owned(Collection<Appearance> all, Predicate<Appearance> owns) {
        int n = 0;
        for (Appearance a : all) if (owns.test(a)) n++;
        return n;
    }
}
