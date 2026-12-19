package gg.resona.cosmetic.wardrobe;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.data.WardrobeData;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.item.RpgItemView;
import gg.resona.item.render.ItemModels;
import gg.resona.item.render.Look;
import gg.resona.item.render.LookSource;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Wardrobe looks of a wearer's equipped items, handed to the item renderer through {@link LookSource}. Runs whenever
 * the equipment tooltip context is built; it also reports the equipped gear so unowned looks it teaches are granted
 * on the next tick ({@link CosmeticService#noteEquipped}). Nothing else here marks data dirty.
 */
public final class LookProvider implements LookSource {

    static final WardrobeLogic.Pack PACK = new WardrobeLogic.Pack() {
        @Override
        public String classModel(String model, String classId) {
            return ItemModels.classModel(model, classId);
        }

        @Override
        public String classAsset(String asset, String classId) {
            return ItemModels.classAsset(asset, classId);
        }

        @Override
        public boolean isHeadModel(String model) {
            return ItemModels.isHeadModel(model);
        }
    };

    private final CosmeticService service;

    public LookProvider(CosmeticService service) {
        this.service = service;
    }

    @Override
    public Map<String, Look> looks(PlayerSession s, List<RpgItemView> equipped) {
        if (!s.hasCharacter()) return Map.of();
        service.noteEquipped(s, equipped); // wearing (and, for binding gear, binding) is what teaches a look
        WardrobeData w = service.wardrobe(s);
        if (w.looks.isEmpty() && w.dyes.isEmpty()) return Map.of();
        AppearanceCatalog catalog = service.appearances();
        Map<String, Look> out = new HashMap<>();
        for (RpgItemView v : equipped) {
            String uid = v.uid().orElse(null);
            if (uid == null) continue;
            WardrobeLogic.Resolved r = WardrobeLogic.resolve(v.def(), s.classId(), w, catalog,
                    a -> service.ownsAppearance(s, a), id -> {
                        DyeDef d = service.dye(id);
                        return d == null || !service.owns(s, gg.resona.cosmetic.Kind.DYE, id) ? null : d.color();
                    }, PACK);
            if (r == null) continue;
            if (r.model() != null && !ItemModels.usable(r.model())) continue; // pack without the look: keep the real item
            out.put(uid, new Look(r.model(), r.asset(), r.hideAsset(), r.color(), note(r)));
        }
        return out;
    }

    private Component note(WardrobeLogic.Resolved r) {
        Component look = r.hidden() ? Messages.get("cosmetic.wardrobe.note.hidden")
                : r.appearance() != null ? Messages.get("cosmetic.wardrobe.note.look", Text.ph("name", r.appearance().name())) : null;
        DyeDef dye = service.dye(r.dye());
        Component dyed = dye == null ? null : Messages.get("cosmetic.wardrobe.note.dye", Text.ph("name", dye.name()));
        if (look != null && dyed != null) return Text.noItalic(Messages.get("cosmetic.wardrobe.note.both", Text.ph("look", look), Text.ph("dye", dyed)));
        return Text.noItalic(look != null ? look : dyed);
    }
}
