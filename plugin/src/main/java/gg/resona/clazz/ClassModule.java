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
import gg.resona.clazz.model.BasicGrowth;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.SpecDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.select.SelectController;
import gg.resona.clazz.spec.SpecFlow;
import gg.resona.clazz.stance.SwingController;
import gg.resona.clazz.talent.TalentCombatListener;
import gg.resona.clazz.talent.TalentGraph;
import gg.resona.clazz.talent.TalentNode;
import gg.resona.clazz.talent.TalentParser;
import gg.resona.clazz.talent.TalentService;
import gg.resona.clazz.skill.Scaled;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.stance.StanceController;
import gg.resona.combat.CombatService;
import gg.resona.core.balance.Balance;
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

    /**
     * Starting kit gear (weapon + armor): item level 2, uncommon. A fresh character leaves the tutorial at
     * level 2 and meets level 3–4 monsters at the fields drop point; the old item-level-1 common kit needed
     * 9–13 basic attacks per bandit (docs/BALANCE.md target: 3–6). Level 3–4 drops still beat this kit, so
     * the first loot upgrades survive. Verified by {@code EarlyGameBalanceTest}.
     */
    public static final int STARTER_KIT_ITEM_LEVEL = 2;
    public static final Rarity STARTER_KIT_RARITY = Rarity.UNCOMMON;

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
    private ContentRegistry<TalentNode> talentReg;
    private TalentService talents;
    private TalentCombatListener talentListener;
    private ContentRegistry<gg.resona.clazz.build.EngravingDef> engraveReg;
    private gg.resona.clazz.build.EngravingService builds;
    private gg.resona.clazz.build.MasteryTracker mastery;
    private SwingController swing;
    private BukkitTask task;
    private long ticks;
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
        SkillParser skillParser = new SkillParser(fx);
        skillReg = plugin.content().register("skills", skillParser);
        talentReg = plugin.content().register("talents", new TalentParser());
        engraveReg = plugin.content().register("engravings", new gg.resona.clazz.content.EngravingParser(skillParser));

        runtime = new SkillRuntime();
        TargetFinder targets = new TargetFinder(combat);
        ActionExecutor exec = new ActionExecutor(combat, plugin.sessions(), targets, new FxPlayer(), runtime);
        runtime.bind(exec);
        // Class taunts go through the mob module: custom mobs are re-engaged on their brain (MobService.taunt),
        // plain mobs fall back to the vanilla target.
        runtime.taunter((mob, caster) -> {
            var mobs = plugin.services().find(gg.resona.mob.MobService.class).orElse(null);
            if (mobs != null) return mobs.taunt(mob, caster);
            if (mob.getTarget() != caster) mob.setTarget(caster);
            return true;
        });
        engine = new SkillEngine(combat, plugin.sessions(), runtime, exec, id -> skillReg.find(id).orElse(null),
                id -> classReg.find(id).orElse(null), engineConfig(cfg));

        classes = new ClassService(plugin, classReg, items);
        skills = new SkillService(plugin, classes, skillReg, engine, targets, progression(cfg), pricing(cfg));
        select = new SelectController(plugin, classes, Math.max(2, cfg.getDouble("select.limbo-radius", 6)));
        classes.wire(engine, select, skills);
        stance = new StanceController(plugin, classes, skills, engine, stanceConfig(cfg));
        talents = new TalentService(plugin, talentReg, classes, engine, talentRules(cfg), talentPricing(cfg));
        engine.modifiers(talents.skillModifiers());
        builds = new gg.resona.clazz.build.EngravingService(plugin, engraveReg, id -> skillReg.find(id).orElse(null), classes, items);
        builds.wire(engine);
        builds.configure(buildConfig(cfg));
        engine.overlay(builds);
        engine.specs(s -> {
            String spec = classes.specialization(s);
            return spec == null ? null : classes.classOf(s).map(c -> c.specs().get(spec)).orElse(null);
        });
        skills.builds(builds);
        mastery = new gg.resona.clazz.build.MasteryTracker(builds, plugin.sessions());
        SpecFlow specFlow = new SpecFlow(plugin, classes, skills);
        classes.wireTalents(talents, specPricing(cfg), specFlow::open);
        talentListener = new TalentCombatListener(talents, plugin.sessions(), combat, engine, id -> skillReg.find(id).orElse(null));
        swing = new SwingController(plugin, classes, plugin.sessions());

        plugin.content().validator(issues -> {
            ClassContentValidator.validate(classReg.asMap(), skillReg.asMap(), id -> items.def(id).orElse(null),
                    id -> combat.effects().registry() != null && combat.effects().registry().contains(id),
                    m -> {
                        Material mat = Material.matchMaterial(m);
                        return mat != null && mat.isItem();
                    }, issues);
            ClassContentValidator.validateTalents(classReg.asMap(), skillReg.asMap(), talentReg.all(),
                    id -> combat.effects().registry() != null && combat.effects().registry().contains(id),
                    talents.rules(), issues);
            gg.resona.clazz.build.EngravingValidator.validate(engraveReg.asMap(), skillReg.asMap(),
                    id -> combat.effects().registry() != null && combat.effects().registry().contains(id), issues);
            builds.contentReloaded(skillReg.all(), classReg.all());
            engine.contentReloaded();
            talents.contentReloaded();
            warnedClasses.clear();
            for (PlayerSession s : plugin.sessions().all()) {
                if (s.hasCharacter() && !s.isLoading()) {
                    skills.ensureValid(s);
                    talents.ensureValid(s);
                    plugin.stats().markDirty(s);
                }
            }
        });

        combat.basicElement(engine::attribute);
        combat.mainStatResolver(s -> classes.mainStat(s.classId()));
        plugin.stats().register((s, acc) -> {
            ClassDef c = classReg.find(s.classId()).orElse(null);
            if (c == null) return;
            for (Map.Entry<Stat, Double> e : c.growth().entrySet()) acc.add(e.getKey(), e.getValue() * s.level());
        });
        plugin.stats().register(talents::contribute);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(this, plugin);
        pm.registerEvents(select, plugin);
        pm.registerEvents(stance, plugin);
        pm.registerEvents(talentListener, plugin);
        pm.registerEvents(new gg.resona.clazz.build.AttributeListener(plugin, combat, talents, engine), plugin);
        pm.registerEvents(swing, plugin);
        pm.registerEvents(mastery, plugin);
        pm.registerEvents(new gg.resona.clazz.engine.GuardListener(plugin.sessions(), engine.executor()), plugin);

        ClassCommand cmd = new ClassCommand(plugin, classes, skills, talents, this::simulator,
                (c, level) -> gg.resona.clazz.balance.DpsSimulator.Gear.rare(level,
                        items.affix("prefix_" + c.mainStat().id()).orElse(null)));
        plugin.commands().register(cmd.admin(), "RESONA 직업·스킬 관리", "rclass");
        plugin.commands().register(cmd.skillsCommand(), "스킬 창 열기", "skills");
        plugin.commands().register(cmd.talentsCommand(), "특성 창 열기", "talents");
        plugin.commands().register(cmd.specCommand(), "전직 선택 창 열기", "spec");
        plugin.commands().register(new gg.resona.clazz.build.BuildCommand(plugin, skills, builds).admin(), "RESONA 각인·교차 관리", "rbuild");
        plugin.commands().register(new gg.resona.clazz.build.BuildCommand(plugin, skills, builds).attributeCommand(), "공명 속성 창 열기", "resonance");

        plugin.services().register(ClassService.class, classes);
        plugin.services().register(SkillService.class, skills);
        plugin.services().register(TalentService.class, talents);
        plugin.services().register(gg.resona.clazz.build.EngravingService.class, builds);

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
            swing.tick();
            if (++ticks % 200 == 0) {
                talents.marks().sweep(System.currentTimeMillis());
                mastery.sweep(System.currentTimeMillis());
            }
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

    /** {@code engravings.*} and {@code crossing.*} of modules/clazz.yml (docs/modules/diversity_builds.md). */
    private static gg.resona.clazz.build.EngravingService.Config buildConfig(YamlConfiguration cfg) {
        var d = gg.resona.clazz.build.EngravingService.Config.DEFAULT;
        java.util.List<gg.resona.clazz.build.EngravingService.Tier> tiers = new java.util.ArrayList<>();
        for (int t = 1; t <= 4; t++) {
            var def = d.tier(t);
            String base = "engravings.tiers." + t + ".";
            java.util.Map<String, Integer> items = new java.util.LinkedHashMap<>();
            var sec = cfg.getConfigurationSection(base + "items");
            if (sec != null) for (String k : sec.getKeys(false)) items.put(k, Math.max(0, sec.getInt(k)));
            tiers.add(new gg.resona.clazz.build.EngravingService.Tier(
                    Math.clamp(cfg.getInt(base + "rank", def.rank()), 1, Scaled.MAX_RANK),
                    Math.max(0, cfg.getInt(base + "mastery", def.mastery())),
                    sec == null ? def.items() : java.util.Map.copyOf(items),
                    Math.max(0, cfg.getLong(base + "gold", def.gold()))));
        }
        var lim = new gg.resona.clazz.build.CrossRules.Limits(
                Math.clamp(cfg.getInt("crossing.unlock-level", d.cross().unlockLevel()), 1, Balance.MAX_LEVEL),
                Math.clamp(cfg.getDouble("crossing.power", d.cross().power()), 0.1, 1.0),
                Math.clamp(cfg.getDouble("crossing.cooldown", d.cross().cooldown()), 1.0, 3.0),
                Math.max(0, cfg.getLong("crossing.swap-gold-per-level", d.cross().swapGoldPerLevel())),
                Math.clamp(cfg.getDouble("crossing.min-cooldown", d.cross().minCooldown()), 0, 30));
        return new gg.resona.clazz.build.EngravingService.Config(java.util.List.copyOf(tiers),
                Math.max(0, cfg.getLong("engravings.swap-gold-base", d.swapGoldBase())),
                Math.max(0, cfg.getLong("engravings.swap-gold-per-level", d.swapGoldPerLevel())),
                Math.clamp(cfg.getDouble("engravings.shrine-radius", d.shrineRadius()), 2, 32),
                lim, Math.clamp(cfg.getInt("engravings.mastery-level-gap", d.masteryLevelGap()), 0, 100),
                Math.clamp(cfg.getInt("attribute.unlock-level", d.attributeLevel()), 1, Balance.MAX_LEVEL),
                Math.max(0, cfg.getLong("attribute.swap-gold-per-level", d.attributeGoldPerLevel())));
    }

    private static StanceController.Config stanceConfig(YamlConfiguration cfg) {
        return new StanceController.Config(
                Math.max(0, Math.round(cfg.getDouble("stance.auto-exit-seconds", 6) * 1000)),
                cfg.getBoolean("stance.action-bar", true),
                Math.clamp(cfg.getInt("stance.action-bar-interval", 4), 1, 20));
    }

    /**
     * Hotbar slot the starting weapon is handed over in ({@code stance.anchor-slot}). The stance itself
     * never moves the weapon any more; this only decides where a new character first finds it, and
     * 7/8 keep the plain 1–5 skill keys (a weapon in 1–5 shifts that skill to key 6).
     */
    private static int starterWeaponSlot(YamlConfiguration cfg) {
        return Math.clamp(cfg.getInt("stance.anchor-slot", 8), 7, 8) - 1;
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

    /** Talent point rules ({@code talents.*}); malformed tier lists fall back to the defaults with a warning. */
    private TalentGraph.Rules talentRules(YamlConfiguration cfg) {
        TalentGraph.Rules d = TalentGraph.Rules.DEFAULT;
        int[] classTiers = tierList(cfg, "talents.class-tier-points", d.classTierPoints());
        int[] specTiers = tierList(cfg, "talents.spec-tier-points", d.specTierPoints());
        return new TalentGraph.Rules(Math.clamp(cfg.getInt("talents.start-level", d.startLevel()), 1, Balance.MAX_LEVEL),
                Math.clamp(cfg.getInt("talents.points-per-level", d.pointsPerLevel()), 0, 5), classTiers, specTiers);
    }

    private int[] tierList(YamlConfiguration cfg, String path, int[] fallback) {
        java.util.List<Integer> raw = cfg.getIntegerList(path);
        if (raw.isEmpty()) return fallback;
        boolean ok = raw.size() == fallback.length;
        for (int i = 0; ok && i < raw.size(); i++) {
            if (raw.get(i) < 0 || (i > 0 && raw.get(i) < raw.get(i - 1))) ok = false;
        }
        if (!ok) {
            plugin.getLogger().warning("modules/clazz.yml " + path + " needs " + fallback.length
                    + " non-decreasing values; using defaults");
            return fallback;
        }
        int[] out = new int[raw.size()];
        for (int i = 0; i < out.length; i++) out[i] = raw.get(i);
        return out;
    }

    private static TalentService.ResetPricing talentPricing(YamlConfiguration cfg) {
        return new TalentService.ResetPricing(Math.max(0, cfg.getLong("talents.reset.gold-per-level", 150)),
                Math.clamp(cfg.getInt("talents.reset.max-multiplier", 10), 1, 100));
    }

    private static ClassService.SpecPricing specPricing(YamlConfiguration cfg) {
        return new ClassService.SpecPricing(Math.max(0, cfg.getLong("spec.change.gold-per-level", 300)),
                Math.clamp(cfg.getInt("spec.change.max-multiplier", 5), 1, 100));
    }

    /** Balance simulator over the live content (admin command). */
    private gg.resona.clazz.balance.DpsSimulator simulator() {
        Map<String, gg.resona.combat.status.StatusEffectDef> statuses = new java.util.HashMap<>();
        if (combat.effects().registry() != null) statuses.putAll(combat.effects().registry().asMap());
        Map<String, TalentNode> nodes = new java.util.HashMap<>();
        for (TalentNode n : talentReg.all()) nodes.put(n.id(), n);
        return new gg.resona.clazz.balance.DpsSimulator(skillReg.asMap(), nodes, statuses);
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
        talents.configure(talentRules(cfg), talentPricing(cfg));
        classes.configureSpec(specPricing(cfg));
        for (PlayerSession s : plugin.sessions().all()) {
            if (s.hasCharacter() && !s.isLoading()) talents.ensureValid(s);
        }
    }

    @Override
    public void disable(ResonaPlugin plugin) {
        if (task != null) task.cancel();
        if (stance != null) stance.clear();
        if (swing != null) swing.clear();
        if (talents != null) talents.marks().clear();
        if (runtime != null) runtime.clear();
        if (select != null) select.shutdown();
        for (Player p : Bukkit.getOnlinePlayers()) SkillEngine.unslow(p);
        HandlerList.unregisterAll(this);
        if (select != null) HandlerList.unregisterAll(select);
        if (stance != null) HandlerList.unregisterAll(stance);
        if (talentListener != null) HandlerList.unregisterAll(talentListener);
        if (swing != null) HandlerList.unregisterAll(swing);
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
            Messages.send(s.player(), gg.resona.client.ClientLinks.linked(s.uuid())
                    ? "clazz.select.welcome" : "clazz.select.welcome_vanilla", Text.ph("class", Text.mm(c.name()).color(Text.color(c.color()))));
        }
        engine.restoreCooldowns(s);
        skills.ensureValid(s);
        talents.ensureValid(s);
        plugin.stats().markDirty(s);
    }

    private void grantKit(PlayerSession s, ClassDef c, WeaponFamily fam) {
        Player p = s.player();
        PlayerInventory inv = p.getInventory();
        int anchor = starterWeaponSlot(plugin.moduleConfig(id()));
        try {
            ItemStack weapon = items.generate(fam.kitItem(), STARTER_KIT_ITEM_LEVEL, STARTER_KIT_RARITY,
                    ThreadLocalRandom.current());
            items.render(weapon, p);
            if (inv.getItem(anchor) == null || inv.getItem(anchor).isEmpty()) inv.setItem(anchor, weapon);
            else items.give(p, weapon);
            inv.setHeldItemSlot(anchor);
            for (ClassDef.KitEntry k : c.kit()) {
                ItemDef def = items.def(k.item()).orElse(null);
                if (def == null) continue;
                ItemStack stack = def.isGear() ? items.generate(def.id(), STARTER_KIT_ITEM_LEVEL, STARTER_KIT_RARITY,
                        ThreadLocalRandom.current())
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
        talents.unload(s);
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
        TalentGraph.Rules rules = talents.rules();
        int talentGained = TalentGraph.earned(rules, e.newLevel(), 0) - TalentGraph.earned(rules, e.oldLevel(), 0);
        if (talentGained > 0) {
            Messages.send(s.player(), "clazz.talents.points_gained", Text.ph("points", talentGained),
                    Text.ph("available", talents.available(s)));
        }
        if (e.oldLevel() < ClassDef.SPEC_LEVEL && e.newLevel() >= ClassDef.SPEC_LEVEL && classes.specialization(s) == null) {
            Messages.send(s.player(), "clazz.spec.unlocked");
        }
        ClassDef c = classes.classOf(s).orElse(null);
        String specId = classes.specialization(s);
        SpecDef spec = c == null || specId == null ? null : c.specs().get(specId);
        BasicGrowth.Tier grown = BasicGrowth.of(spec, e.newLevel());
        if (grown.step() > BasicGrowth.of(spec, e.oldLevel()).step()) {
            Messages.send(s.player(), "clazz.spec.basic_grown", Text.ph("step", grown.step()),
                    Text.ph("damage", Math.round(grown.damage() * 100) + "%"), Text.ph("name", spec.basic().name()));
        }
        if (c != null && c.ultimate() != null && e.oldLevel() < ClassDef.ULTIMATE_LEVEL && e.newLevel() >= ClassDef.ULTIMATE_LEVEL) {
            skillReg.find(c.ultimate()).ifPresent(u -> Messages.send(s.player(), "clazz.skills.ultimate_unlocked",
                    Text.ph("skill", Text.mm(u.name()))));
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

    public TalentService talents() {
        return talents;
    }
}
