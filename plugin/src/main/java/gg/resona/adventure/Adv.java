package gg.resona.adventure;

import gg.resona.ResonaPlugin;
import gg.resona.adventure.data.AdventureAccount;
import gg.resona.adventure.data.AdventureData;
import gg.resona.adventure.model.PuzzleDef;
import gg.resona.adventure.model.TreasureMapDef;
import gg.resona.adventure.model.VariantDef;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.combat.CombatService;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.economy.WalletService;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.mob.MobService;
import gg.resona.profile.DataKey;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import gg.resona.zone.model.ZoneDef;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/** Shared context of the adventure subsystems: content, config and the services of other modules. Main thread. */
public final class Adv {

    public static final DataKey<AdventureData> DATA = DataKey.character("adventure.progress", AdventureData.class, AdventureData::new);
    public static final DataKey<AdventureAccount> ACCOUNT = DataKey.account("adventure.account", AdventureAccount.class, AdventureAccount::new);

    public final ResonaPlugin plugin;
    public volatile AdventureConfig config;
    public final ContentRegistry<WorldEventDef> events;
    public final ContentRegistry<TreasureMapDef> maps;
    public final ContentRegistry<PuzzleDef> puzzles;
    public final ContentRegistry<VariantDef> variants;

    Adv(ResonaPlugin plugin, AdventureConfig config, ContentRegistry<WorldEventDef> events,
        ContentRegistry<TreasureMapDef> maps, ContentRegistry<PuzzleDef> puzzles, ContentRegistry<VariantDef> variants) {
        this.plugin = plugin;
        this.config = config;
        this.events = events;
        this.maps = maps;
        this.puzzles = puzzles;
        this.variants = variants;
    }

    public HudService hud() {
        return plugin.services().get(HudService.class);
    }

    public MobService mobs() {
        return plugin.services().get(MobService.class);
    }

    public ItemService items() {
        return plugin.services().get(ItemService.class);
    }

    public ZoneService zones() {
        return plugin.services().get(ZoneService.class);
    }

    public CombatService combat() {
        return plugin.services().get(CombatService.class);
    }

    public WalletService wallet() {
        return plugin.services().get(WalletService.class);
    }

    public <T> Optional<T> find(Class<T> type) {
        return plugin.services().find(type);
    }

    public @Nullable PlayerSession session(Player p) {
        return p == null ? null : plugin.sessions().active(p);
    }

    public AdventureData data(PlayerSession s) {
        return s.get(DATA);
    }

    public AdventureAccount account(PlayerSession s) {
        return s.get(ACCOUNT);
    }

    /** Zone module id at a location, or null. */
    public @Nullable String zoneId(Location at) {
        ZoneDef z = zones().zoneAt(at);
        return z == null ? null : z.id();
    }

    public int levelAt(Location at) {
        return Math.max(1, zones().levelAt(at));
    }

    public long grantXp(PlayerSession s, long amount) {
        return amount <= 0 ? 0 : plugin.levels().grant(s, amount, LevelService.Source.EVENT);
    }

    public void toast(Player p, Toast.Kind kind, Component text, String key) {
        hud().notify(p, Toast.of(kind, text).withKey(key).withPriority(Toast.Priority.HIGH).withMillis(5000));
    }

    public static void activity(Player p, String key, Map<String, String> context) {
        RpgActivityEvent.fire(p, Activity.INTERACT, key, 1, context);
    }
}
