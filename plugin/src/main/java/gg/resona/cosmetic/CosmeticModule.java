package gg.resona.cosmetic;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.CastRule;
import gg.resona.clazz.SkillService;
import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentManager;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Messages;
import gg.resona.cosmetic.command.CosmeticCommand;
import gg.resona.cosmetic.companion.MountController;
import gg.resona.cosmetic.companion.PetController;
import gg.resona.cosmetic.content.CosmeticValidator;
import gg.resona.cosmetic.content.DyeParser;
import gg.resona.cosmetic.content.MountParser;
import gg.resona.cosmetic.content.PetParser;
import gg.resona.cosmetic.model.CosmeticDef;
import gg.resona.cosmetic.model.DyeDef;
import gg.resona.cosmetic.model.MountDef;
import gg.resona.cosmetic.model.PetDef;
import gg.resona.cosmetic.ui.CosmeticMenu;
import gg.resona.cosmetic.ui.Screens;
import gg.resona.cosmetic.wardrobe.AppearanceCatalog;
import gg.resona.cosmetic.wardrobe.LookProvider;
import gg.resona.economy.shop.ShopCategory;
import gg.resona.economy.shop.ShopDef;
import gg.resona.economy.shop.ShopEntry;
import gg.resona.item.ItemService;
import gg.resona.item.loot.LootEntry;
import gg.resona.item.loot.LootPool;
import gg.resona.item.loot.LootTable;
import gg.resona.item.model.ItemDef;
import gg.resona.npc.DialogueService;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.DialogueExtension;
import gg.resona.npc.hook.NpcContext;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.achievement.CosmeticCounter;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.season.SeasonDef;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Appearance and collection (외형·수집, GDD §0.8): wardrobe looks, dyes, companion pets, mounts and the collection
 * screen. Everything here is cosmetic: no stats, no pay-to-win. See {@code docs/modules/diversity_cosmetics.md}.
 */
public final class CosmeticModule implements RpgModule {

    private static final List<String> ACTIONS = List.of("collection", "wardrobe", "dyes", "pets", "mounts", "exchange");

    private volatile CosmeticConfig config = CosmeticConfig.defaults();
    private CosmeticService svc;
    private PetController pets;
    private MountController mounts;
    private CosmeticListener listener;
    private Screens screens;
    private @Nullable DialogueService dialogue;
    private @Nullable DialogueExtension extension;
    private @Nullable SkillService skills;
    private @Nullable CastRule castRule;
    private @Nullable ItemService items;
    private boolean actionsRegistered;

    @Override
    public String id() {
        return "cosmetic";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        config = CosmeticConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        svc = new CosmeticService(plugin);
        pets = new PetController(svc, () -> config);
        mounts = new MountController(svc, () -> config);
        screens = new Screens(svc, pets, mounts);

        ContentManager cm = plugin.content();
        ContentRegistry<PetDef> petDefs = cm.register("pets", new PetParser());
        ContentRegistry<MountDef> mountDefs = cm.register("mounts", new MountParser());
        ContentRegistry<DyeDef> dyeDefs = cm.register("dyes", new DyeParser());
        items = plugin.services().find(ItemService.class).orElse(null);
        cm.validator(issues -> {
            List<CosmeticDef> all = new java.util.ArrayList<>();
            all.addAll(petDefs.all());
            all.addAll(mountDefs.all());
            all.addAll(dyeDefs.all());
            CosmeticValidator.validate(all, lookup(cm), issues);
            Map<String, CosmeticDef> byItem = new HashMap<>();
            for (CosmeticDef d : all) byItem.putIfAbsent(d.item(), d);
            AppearanceCatalog catalog = items == null ? AppearanceCatalog.EMPTY : AppearanceCatalog.build(items.defs());
            svc.content(new CosmeticService.Content(new LinkedHashMap<>(petDefs.asMap()), new LinkedHashMap<>(mountDefs.asMap()),
                    new LinkedHashMap<>(dyeDefs.asMap()), byItem, catalog));
        });

        svc.onChange(s -> {
            refreshMenus(s.player());
            plugin.services().find(gg.resona.progression.achievement.AchievementService.class).ifPresent(a -> a.requestStates(s));
        });
        svc.onWardrobe(svc::rerender);

        plugin.services().register(CosmeticService.class, svc);
        plugin.services().register(CosmeticCounter.class, svc::metric);
        if (items != null) items.setLookSource(new LookProvider(svc));

        listener = new CosmeticListener(svc, pets, mounts);
        Bukkit.getPluginManager().registerEvents(listener, plugin);
        pets.start();
        mounts.start();

        skills = plugin.services().find(SkillService.class).orElse(null);
        if (skills != null) {
            castRule = (s, skill) -> {
                // a skill from the saddle puts the rider down first; the cast itself goes ahead on foot
                if (mounts.isMounted(s.player())) mounts.dismount(s.player(), MountController.Reason.SKILL);
                return null;
            };
            skills.addCastRule(castRule);
        }
        registerActions(plugin);
        registerDialogue(plugin);

        CosmeticCommand cmd = new CosmeticCommand(svc, pets, mounts, screens);
        plugin.commands().register(cmd.admin(), "RESONA 외형·수집 관리 (외형·염료·펫·탈것)", "rcos");
        if (config.playerCommands()) {
            plugin.commands().register(cmd.open("수집", "collection"), "수집 창 열기", "collection");
            plugin.commands().register(cmd.open("옷장", "wardrobe"), "옷장 열기", "wardrobe");
            plugin.commands().register(cmd.pet("펫"), "펫 창 열기, 펫 부르기·넣기", "pet");
            plugin.commands().register(cmd.mount("탈것"), "탈것 창 열기, 탈것 타기·내리기", "mount");
        }
    }

    private void refreshMenus(Player p) {
        if (p == null || !p.isOnline()) return;
        var top = p.getOpenInventory().getTopInventory().getHolder();
        if (top instanceof CosmeticMenu m) m.refresh();
    }

    private void registerActions(ResonaPlugin plugin) {
        ActionRegistry ar = ActionRegistry.of(plugin.services());
        Map<String, String> desc = Map.of(
                "collection", "수집 창 열기 (collection)",
                "wardrobe", "옷장 열기 (wardrobe)",
                "dyes", "옷장 염색 칸 열기 (dyes)",
                "pets", "펫 창 열기 (pets)",
                "mounts", "탈것 창 열기 (mounts)",
                "exchange", "꾸밈 증표 교환 창 열기 (exchange)");
        for (String what : ACTIONS) {
            if (ar.hasPrefix(what)) continue;
            ar.register(what, (p, arg) -> screens.open(p, what, null), String::isEmpty, desc.get(what));
        }
        actionsRegistered = true;
    }

    private void registerDialogue(ResonaPlugin plugin) {
        dialogue = plugin.services().find(DialogueService.class).orElse(null);
        if (dialogue == null) return;
        for (String what : List.of("wardrobe", "pets", "mounts", "collection")) {
            dialogue.registerAction(what, new ActionHook() {
                @Override
                public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                    return screens.open(player, what, back);
                }
            });
        }
        extension = (s, ctx) -> {
            Kind k = config.npcServices().get(ctx.npcId());
            if (k == null) return List.of();
            String what = switch (k) {
                case APPEARANCE -> "wardrobe";
                case PET -> "pets";
                case MOUNT -> "mounts";
                case DYE -> "collection";
            };
            return List.of(new DialogueExtension.Choice(Messages.get("cosmetic.npc." + what), List.of(Messages.get("cosmetic.npc." + what + "_tip")),
                    CosmeticMenu.icon("gui/cosmetic/tab_" + (k == Kind.APPEARANCE ? "appearance" : k.id()), org.bukkit.Material.PAPER,
                            Component.empty(), List.of()),
                    p -> screens.open(p, what, null)));
        };
        dialogue.addExtension(extension);
    }

    private CosmeticValidator.Lookup lookup(ContentManager cm) {
        return new CosmeticValidator.Lookup() {
            @SuppressWarnings("unchecked")
            private <T> Map<String, T> reg(String dir) {
                return cm.registry(dir).map(r -> (Map<String, T>) r.asMap()).orElse(null);
            }

            @Override
            public String itemCategory(String item) {
                if (items == null) return "token";
                ItemDef d = items.def(item).orElse(null);
                return d == null ? null : d.category().name().toLowerCase(Locale.ROOT);
            }

            @Override
            public Boolean tableGives(String table, String item) {
                Map<String, LootTable> t = reg("loot_tables");
                if (t == null) return true;
                if (!t.containsKey(table)) return null;
                return gives(t, table, item, new HashSet<>());
            }

            private boolean gives(Map<String, LootTable> t, String table, String item, Set<String> seen) {
                LootTable lt = t.get(table);
                if (lt == null || !seen.add(table)) return false;
                for (LootPool p : lt.pools()) {
                    for (LootEntry e : p.entries()) {
                        if (e instanceof LootEntry.ItemEntry ie && ie.itemId().equals(item)) return true;
                        if (e instanceof LootEntry.TableEntry te && gives(t, te.tableId(), item, seen)) return true;
                    }
                }
                return false;
            }

            @Override
            public Boolean shopSells(String shop, String item) {
                Map<String, ShopDef> s = reg("shops");
                if (s == null) return true;
                ShopDef d = s.get(shop);
                if (d == null) return null;
                for (ShopCategory c : d.categories()) for (ShopEntry e : c.entries()) if (item.equals(e.itemId())) return true;
                return false;
            }

            @Override
            public Boolean recipeMakes(String recipe, String item) {
                Map<String, RecipeDef> r = reg("recipes");
                if (r == null) return true;
                RecipeDef d = r.get(recipe);
                if (d == null) return null;
                return d.output() != null && item.equals(d.output().item());
            }

            @Override
            public Boolean factionGives(String faction, int rank, String item) {
                Map<String, FactionDef> f = reg("factions");
                if (f == null) return true;
                FactionDef d = f.get(faction);
                if (d == null) return null;
                for (FactionDef.ItemReward r : d.rankRewards().getOrDefault(rank, List.of())) if (item.equals(r.item())) return true;
                if (d.shop() != null && !d.shop().isEmpty()) {
                    Boolean sold = shopSells(d.shop(), item);
                    if (Boolean.TRUE.equals(sold)) return true;
                }
                return false;
            }

            @Override
            public Boolean seasonGives(String season, int tier, String item) {
                Map<String, SeasonDef> s = reg("seasons");
                if (s == null) return true;
                SeasonDef d = s.get(season);
                if (d == null) return null;
                for (SeasonDef.Reward r : d.rewards()) {
                    if (r.tier() == tier && r.kind() == SeasonDef.RewardKind.ITEM && item.equals(r.id())) return true;
                }
                return false;
            }

            @Override
            public Integer achievementTiers(String id) {
                Map<String, AchievementDef> a = reg("achievements");
                if (a == null) return 99;
                AchievementDef d = a.get(id);
                return d == null ? null : d.tiers().size();
            }
        };
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        config = CosmeticConfig.load(plugin.moduleConfig(id()), plugin.getLogger());
        if (pets != null) pets.start();
        for (PlayerSession s : plugin.sessions().all()) {
            if (svc.session(s.player()) != null) svc.rerender(s);
        }
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (listener != null) HandlerList.unregisterAll(listener);
        if (pets != null) pets.shutdown();
        if (mounts != null) mounts.shutdown();
        if (items != null) items.setLookSource(null);
        if (skills != null && castRule != null) skills.removeCastRule(castRule);
        if (dialogue != null) {
            for (String a : List.of("wardrobe", "pets", "mounts", "collection")) dialogue.unregisterAction(a);
            if (extension != null) dialogue.removeExtension(extension);
        }
        if (actionsRegistered) {
            ActionRegistry ar = ActionRegistry.of(plugin.services());
            for (String a : ACTIONS) ar.unregister(a);
        }
    }
}
