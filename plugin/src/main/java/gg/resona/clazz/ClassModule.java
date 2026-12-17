package gg.resona.clazz;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.command.ClassCommand;
import gg.resona.clazz.content.ClassContentValidator;
import gg.resona.clazz.content.ClassParser;
import gg.resona.clazz.content.FxParser;
import gg.resona.clazz.content.SkillParser;
import gg.resona.clazz.data.ClassCharacterData;
import gg.resona.clazz.data.ClassKeys;
import gg.resona.clazz.engine.ActionExecutor;
import gg.resona.clazz.engine.FxPlayer;
import gg.resona.clazz.engine.PackModels;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.engine.SkillProgression;
import gg.resona.clazz.engine.SkillRuntime;
import gg.resona.clazz.engine.TargetFinder;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.select.SelectController;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.stance.StanceController;
import gg.resona.combat.CombatService;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.module.RpgModule;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.item.model.WeaponType;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Classes, skills, Resonance Stance casting, the skill menu and character select / creation.
 * Publishes {@link ClassService} and {@link SkillService}. Depends on the combat and item modules.
 */
public final class ClassModule implements RpgModule, Listener {

    private ResonaPlugin plugin;
    private ContentRegistry<ClassDef> classReg;
    private ContentRegistry<SkillDef> skillReg;
    private ItemService items;
    private CombatService combat;
    private ClassService classes;
    private SkillService skills;
    private SkillEngine engine;
    private SkillRuntime runtime;
    private SelectController select;
    private StanceController stance;
    private BukkitTask task;
    private final java.util.Set<String> warnedClasses = new java.util.HashSet<>();

    @Override
    public String id() {
        return "clazz";
    }

    @Override
    public void enable(ResonaPlugin plugin) {
        this.plugin = plugin;
        YamlConfiguration cfg = plugin.moduleConfig(id());
        items = plugin.services().get(ItemService.class);
        combat = plugin.services().get(CombatService.class);
        try (InputStream pack = plugin.getResource("pack/resona-pack.zip")) {
            PackModels.load(pack, plugin.getLogger());
        } catch (java.io.IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not read bundled resource pack models", ex);
        }

        var soundRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.SOUND_EVENT);
        FxParser fx = new FxParser(key -> {
            NamespacedKey k = NamespacedKey.fromString(key);
            if (k == null) return false;
            // resource-pack sounds are not in the server registry
            return !k.getNamespace().equals("minecraft") || soundRegistry.get(k) != null;
        });
        classReg = plugin.content().register("classes", new ClassParser(fx));
        skillReg = plugin.content().register("skills", new SkillParser(fx));

        runtime = new SkillRuntime();
        TargetFinder targets = new TargetFinder(combat);
        ActionExecutor exec = new ActionExecutor(combat, plugin.sessions(), targets, new FxPlayer(), runtime);
        runtime.bind(exec);
        engine = new SkillEngine(combat, plugin.sessions(), runtime, exec, id -> skillReg.find(id).orElse(null),
                id -> classReg.find(id).orElse(null), engineConfig(cfg));

        classes = new ClassService(plugin, classReg, items);
        skills = new SkillService(plugin, classes, skillReg, engine, targets, progression(cfg), pricing(cfg));
        select = new SelectController(plugin, classes, Math.max(2, cfg.getDouble("select.limbo-radius", 6)));
        classes.wire(engine, select, skills);
        stance = new StanceController(plugin, classes, skills, engine, stanceConfig(cfg));

        plugin.content().validator(issues -> {
            ClassContentValidator.validate(classReg.asMap(), skillReg.asMap(), id -> items.def(id).orElse(null),
                    id -> combat.effects().registry() != null && combat.effects().registry().contains(id),
                    m -> {
                        Material mat = Material.matchMaterial(m);
                        return mat != null && mat.isItem();
                    }, issues);
            engine.contentReloaded();
            warnedClasses.clear();
            for (PlayerSession s : plugin.sessions().all()) {
                if (s.hasCharacter() && !s.isLoading()) skills.ensureValid(s);
            }
        });

        combat.mainStatResolver(s -> classes.mainStat(s.classId()));
        plugin.stats().register((s, acc) -> {
            ClassDef c = classReg.find(s.classId()).orElse(null);
            if (c == null) return;
            for (Map.Entry<Stat, Double> e : c.growth().entrySet()) acc.add(e.getKey(), e.getValue() * s.level());
        });

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(this, plugin);
        pm.registerEvents(select, plugin);
        pm.registerEvents(stance, plugin);

        ClassCommand cmd = new ClassCommand(plugin, classes, skills);
        plugin.commands().register(cmd.admin(), "RESONA 직업·스킬 관리", "rclass");
        plugin.commands().register(cmd.skillsCommand(), "스킬 창 열기", "skills");

        plugin.services().register(ClassService.class, classes);
        plugin.services().register(SkillService.class, skills);

        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);

        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) if (FxPlayer.isSkillDisplay(e)) e.remove();
        }
        // plugin reload with players online: put character-less players back on the select screen
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerSession s = plugin.sessions().get(p);
            if (s != null && !s.hasCharacter() && !s.isLoading()) {
                plugin.profiles().listCharacters(p, list -> select.adopt(p, list));
            }
        }
    }

    private void tick() {
        try {
            engine.tick();
            stance.tick();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "Skill tick failed", ex);
        }
    }

    // ------------------------------------------------------------------ config

    private static SkillEngine.Config engineConfig(YamlConfiguration cfg) {
        return new SkillEngine.Config(
                Math.max(0, cfg.getLong("casting.global-cooldown-ms", 400)),
                Math.clamp(cfg.getDouble("casting.cooldown-reduction-cap", 0.40), 0, 0.9),
                Math.clamp(cfg.getDouble("casting.bolt-min-interval", 0.3), 0.1, 2),
                Math.clamp(cfg.getDouble("casting.range-tolerance", 3), 0, 10),
                Math.clamp(cfg.getInt("casting.feedback-repeat-ticks", 12), 1, 100));
    }

    private static StanceController.Config stanceConfig(YamlConfiguration cfg) {
        return new StanceController.Config(
                // 7 or 8 only: the scroll wheel moves one slot (and 9 wraps to 1), so any other anchor
                // would let scrolling land on keys 1–5 and fire a skill
                Math.clamp(cfg.getInt("stance.anchor-slot", 8), 7, 8) - 1,
                Math.max(0, Math.round(cfg.getDouble("stance.auto-exit-seconds", 6) * 1000)),
                cfg.getBoolean("stance.action-bar", true),
                Math.clamp(cfg.getInt("stance.action-bar-interval", 4), 1, 20));
    }

    private SkillProgression progression(YamlConfiguration cfg) {
        int[] costs = new int[Scaled.MAX_RANK];
        java.util.List<Integer> raw = cfg.getIntegerList("skills.rank-costs");
        for (int i = 0; i < costs.length; i++) {
            costs[i] = raw.isEmpty() ? new int[]{1, 1, 2, 2, 3}[i] : Math.max(0, raw.get(Math.min(i, raw.size() - 1)));
        }
        if (!raw.isEmpty() && raw.size() != Scaled.MAX_RANK) {
            plugin.getLogger().warning("modules/clazz.yml skills.rank-costs should list " + Scaled.MAX_RANK + " values");
        }
        return new SkillProgression(costs, Math.clamp(cfg.getInt("skills.rank-level-step", 8), 0, 30));
    }

    private static SkillService.ResetPricing pricing(YamlConfiguration cfg) {
        return new SkillService.ResetPricing(Math.max(0, cfg.getLong("skills.reset.gold-per-level", 200)),
                Math.clamp(cfg.getInt("skills.reset.max-multiplier", 10), 1, 100));
    }

    @Override
    public void reload(ResonaPlugin plugin) {
        YamlConfiguration cfg = plugin.moduleConfig(id());
        engine.configure(engineConfig(cfg));
        stance.configure(stanceConfig(cfg));
        skills.configure(progression(cfg), pricing(cfg));
        select.configure(Math.max(2, cfg.getDouble("select.limbo-radius", 6)));
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (task != null) task.cancel();
        if (stance != null) stance.clear();
        if (runtime != null) runtime.clear();
        if (select != null) select.shutdown();
        for (Player p : Bukkit.getOnlinePlayers()) SkillEngine.unslow(p);
        HandlerList.unregisterAll(this);
        if (select != null) HandlerList.unregisterAll(select);
        if (stance != null) HandlerList.unregisterAll(stance);
        PackModels.clear();
    }

    // ------------------------------------------------------------------ character lifecycle

    @EventHandler(priority = EventPriority.NORMAL)
    public void onLoad(CharacterLoadEvent e) {
        PlayerSession s = e.session();
        ClassDef c = classes.classOf(s).orElse(null);
        if (c == null) {
            if (warnedClasses.add(s.classId())) {
                plugin.getLogger().warning("Character " + s.character().id() + " has unknown class '" + s.classId() + "'");
            }
            return;
        }
        ClassCharacterData d = s.character().get(ClassKeys.CHARACTER);
        WeaponType pending = select.takePendingWeapon(s.uuid());
        if (!d.kitGranted) {
            WeaponFamily fam = pending != null && c.weapons().containsKey(pending) ? c.weapon(pending) : c.defaultWeapon();
            d.weapon = fam.type().id();
            d.kitGranted = true;
            s.character().data().markDirty();
            grantKit(s, c, fam);
            skills.grantStartingSkills(s, c);
            Messages.send(s.player(), "clazz.select.welcome", Text.ph("class", Text.mm(c.name()).color(Text.color(c.color()))));
        }
        engine.restoreCooldowns(s);
        skills.ensureValid(s);
        plugin.stats().markDirty(s);
    }

    private void grantKit(PlayerSession s, ClassDef c, WeaponFamily fam) {
        Player p = s.player();
        PlayerInventory inv = p.getInventory();
        int anchor = stanceConfig(plugin.moduleConfig(id())).anchorSlot();
        try {
            ItemStack weapon = items.generate(fam.kitItem(), 1, Rarity.COMMON, ThreadLocalRandom.current());
            items.render(weapon, p);
            if (inv.getItem(anchor) == null || inv.getItem(anchor).isEmpty()) inv.setItem(anchor, weapon);
            else items.give(p, weapon);
            inv.setHeldItemSlot(anchor);
            for (ClassDef.KitEntry k : c.kit()) {
                ItemDef def = items.def(k.item()).orElse(null);
                if (def == null) continue;
                ItemStack stack = def.isGear() ? items.generate(def.id(), 1, Rarity.COMMON, ThreadLocalRandom.current())
                        : items.create(def.id(), k.amount());
                if (def.slot() != null && def.slot().isArmor()) {
                    items.render(stack, p);
                    switch (def.slot()) {
                        case HELMET -> { if (empty(inv.getHelmet())) { inv.setHelmet(stack); continue; } }
                        case CHEST -> { if (empty(inv.getChestplate())) { inv.setChestplate(stack); continue; } }
                        case LEGS -> { if (empty(inv.getLeggings())) { inv.setLeggings(stack); continue; } }
                        case BOOTS -> { if (empty(inv.getBoots())) { inv.setBoots(stack); continue; } }
                        default -> {
                        }
                    }
                }
                items.give(p, stack);
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "Starting kit for class " + c.id() + " failed", ex);
        }
        p.updateInventory();
    }

    private static boolean empty(ItemStack it) {
        return it == null || it.isEmpty();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onUnload(CharacterUnloadEvent e) {
        PlayerSession s = e.session();
        if (!s.hasCharacter()) return;
        engine.saveCooldowns(s);
        engine.unload(s);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevelUp(LevelUpEvent e) {
        if (e.paragon()) return;
        PlayerSession s = e.session();
        int gained = (e.newLevel() - e.oldLevel()) * gg.resona.core.balance.Balance.SKILL_POINTS_PER_LEVEL;
        if (gained > 0) {
            Messages.send(s.player(), "clazz.skills.points_gained", Text.ph("points", gained),
                    Text.ph("available", skills.availablePoints(s)));
        }
        plugin.stats().markDirty(s);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) if (FxPlayer.isSkillDisplay(en)) en.remove();
    }

    // ------------------------------------------------------------------ accessors for tests/admin

    public ClassService classes() {
        return classes;
    }

    public SkillService skills() {
        return skills;
    }
}
