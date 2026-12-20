package gg.resona.mob.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.core.content.ContentRegistry;
import gg.resona.item.ItemService;
import gg.resona.mob.MobConfig;
import gg.resona.mob.hook.BossBarHook;
import gg.resona.mob.hook.RewardPolicy;
import gg.resona.mob.hook.VariantHook;
import gg.resona.mob.hook.ZoneArea;
import gg.resona.mob.hook.ZoneLookup;
import gg.resona.mob.logic.RingLayout;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.logging.Level;
import java.util.random.RandomGenerator;

/** Shared state of the mob module: services, content, configuration and hooks. Main thread. */
public final class MobRuntime {

    public final ResonaPlugin plugin;
    public final CombatService combat;
    public final ItemService items;
    public final MobRegistry registry = new MobRegistry();
    public final PackModels models = new PackModels();
    public final ContentRegistry<MobDef> mobs;
    public final ContentRegistry<MobAffixDef> affixes;
    public final ContentRegistry<SpawnGroupDef> groups;
    public volatile MobConfig config;
    private volatile ZoneLookup zoneLookup;
    private volatile BossBarHook bossBars;
    private volatile RewardPolicy rewardPolicy;
    private volatile VariantHook variantHook;
    /** Places where leashes are suspended (a moving escort event): mobs fighting there never return home. */
    private volatile java.util.function.Predicate<org.bukkit.Location> leashFree;

    public MobRuntime(ResonaPlugin plugin, CombatService combat, ItemService items, MobConfig config,
                      ContentRegistry<MobDef> mobs, ContentRegistry<MobAffixDef> affixes, ContentRegistry<SpawnGroupDef> groups) {
        this.plugin = plugin;
        this.combat = combat;
        this.items = items;
        this.config = config;
        this.mobs = mobs;
        this.affixes = affixes;
        this.groups = groups;
    }

    public static long now() {
        return Bukkit.getCurrentTick();
    }

    public ZoneLookup zoneLookup() {
        return zoneLookup;
    }

    public void zoneLookup(ZoneLookup lookup) {
        this.zoneLookup = lookup;
    }

    public BossBarHook bossBars() {
        return bossBars;
    }

    public void bossBars(BossBarHook hook) {
        this.bossBars = hook;
    }

    public RewardPolicy rewardPolicy() {
        return rewardPolicy;
    }

    public void rewardPolicy(RewardPolicy policy) {
        this.rewardPolicy = policy;
    }

    public VariantHook variantHook() {
        return variantHook;
    }

    public boolean leashFree(org.bukkit.Location at) {
        var f = leashFree;
        return f != null && at != null && f.test(at);
    }

    public void leashFreeHook(java.util.function.Predicate<org.bukkit.Location> hook) {
        this.leashFree = hook;
    }

    public void variantHook(VariantHook hook) {
        this.variantHook = hook;
    }

    /** Zone id at a location: the zone module's answer, else the configured ring (RPG worlds only). */
    public String zoneAt(Location loc) {
        ZoneLookup z = zoneLookup;
        if (z != null) {
            try {
                String id = z.zoneAt(loc);
                if (id != null) return id;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Zone lookup failed", e);
            }
        }
        if (loc.getWorld() == null || !config.isRpgWorld(loc.getWorld().getName())) return null;
        return config.rings().zoneAt(loc.getX(), loc.getZ());
    }

    /** Suggested monster level at a location from the zone module's level gradient, 0 when unknown. */
    public int levelAt(Location loc) {
        ZoneLookup z = zoneLookup;
        if (z == null) return 0;
        try {
            return Math.max(0, z.levelAt(loc));
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Zone lookup failed", e);
            return 0;
        }
    }

    /** Whether a zone id is known to the zone module or the ring layout. */
    public boolean zoneKnown(String zone) {
        ZoneLookup z = zoneLookup;
        if (z != null) {
            try {
                if (z.area(zone) != null) return true;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Zone lookup failed", e);
            }
        }
        return config.rings().ring(zone) != null;
    }

    /** Spawnable area of a zone in {@code fallbackWorld} (ring layout) unless the zone module provides one. */
    public ZoneArea area(String zone, World fallbackWorld) {
        ZoneLookup z = zoneLookup;
        if (z != null) {
            try {
                ZoneArea a = z.area(zone);
                if (a != null) return a;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Zone lookup failed", e);
            }
        }
        RingLayout layout = config.rings();
        RingLayout.Ring ring = layout.ring(zone);
        if (ring == null || fallbackWorld == null) return null;
        return new ZoneArea() {
            @Override
            public World world() {
                return fallbackWorld;
            }

            @Override
            public boolean contains(double x, double z) {
                return layout.contains(zone, x, z);
            }

            @Override
            public double[] sample(RandomGenerator rng) {
                return layout.sample(ring, rng);
            }
        };
    }
}
