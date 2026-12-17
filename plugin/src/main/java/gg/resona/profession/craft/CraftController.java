package gg.resona.profession.craft;

import gg.resona.ResonaPlugin;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.core.balance.Balance;
import gg.resona.core.event.Activity;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.item.model.AffixKind;
import gg.resona.item.model.ItemDef;
import gg.resona.item.model.Rarity;
import gg.resona.profession.ContentView;
import gg.resona.profession.ProfessionConfig;
import gg.resona.profession.menu.Ui;
import gg.resona.profession.model.Ingredient;
import gg.resona.profession.model.PerkEffect;
import gg.resona.profession.model.Profession;
import gg.resona.profession.model.RecipeDef;
import gg.resona.profession.model.RecipeOutput;
import gg.resona.profession.progress.Mastery;
import gg.resona.profession.progress.Progress;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Crafting queues. Each unit takes the recipe time; its ingredients are checked and taken only when the unit
 * finishes, in the same tick as the output is given, so cancelling never refunds or duplicates anything.
 * Moving, taking damage, leaving the station, dying, quitting or switching characters cancels the rest.
 */
public final class CraftController implements Listener {

    /** Where a queue was started: a station block, or an NPC (the player's position). */
    public record Station(Location location, Profession profession) {
    }

    public enum Refusal { OK, LEVEL, MISSING, QUEUE_FULL, OTHER_STATION, NO_CHARACTER, QUANTITY, IN_COMBAT, NO_OUTPUT }

    /** A queue line: {@code remaining} of {@code total} units still to make. */
    public static final class Job {
        final RecipeDef recipe;
        final int total;
        int remaining;

        Job(RecipeDef recipe, int total) {
            this.recipe = recipe;
            this.total = total;
            this.remaining = total;
        }

        public RecipeDef recipe() {
            return recipe;
        }

        public int total() {
            return total;
        }

        public int remaining() {
            return remaining;
        }
    }

    /** Read-only view of a player's queue for menus. */
    public record QueueView(Profession profession, List<Job> jobs, double unitProgress) {
    }

    private final class Queue {
        final Player player;
        final long character;
        final Station station;
        final Location start;
        final Deque<Job> jobs = new ArrayDeque<>();
        int unitTicks;
        int done;

        Queue(Player player, long character, Station station) {
            this.player = player;
            this.character = character;
            this.station = station;
            this.start = player.getLocation();
        }
    }

    private final ResonaPlugin plugin;
    private final Supplier<ProfessionConfig> config;
    private final Supplier<ContentView> view;
    private final ItemService items;
    private final HudService hud;
    private final Progress progress;
    private final Map<UUID, Queue> queues = new HashMap<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private BukkitTask task;

    public CraftController(ResonaPlugin plugin, Supplier<ProfessionConfig> config, Supplier<ContentView> view, ItemService items,
                           HudService hud, Progress progress) {
        this.plugin = plugin;
        this.config = config;
        this.view = view;
        this.items = items;
        this.hud = hud;
        this.progress = progress;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) task.cancel();
        for (Queue q : new ArrayList<>(queues.values())) cancel(q, null);
    }

    // ------------------------------------------------------------------ queries

    public QueueView queue(Player p) {
        Queue q = queues.get(p.getUniqueId());
        if (q == null || q.jobs.isEmpty()) return null;
        double f = q.unitTicks <= 0 ? 0 : Math.min(1, q.done / (double) q.unitTicks);
        return new QueueView(q.station.profession(), List.copyOf(q.jobs), f);
    }

    public boolean crafting(Player p) {
        return queues.containsKey(p.getUniqueId());
    }

    /** Units of {@code recipe} the inventory covers on top of what the queue already needs. */
    public int craftable(Player p, RecipeDef recipe) {
        Map<String, Integer> have = Inventories.counts(p, items);
        Queue q = queues.get(p.getUniqueId());
        if (q != null) {
            for (Job j : q.jobs) for (Ingredient i : j.recipe.ingredients()) have.merge(i.item(), -i.amount() * j.remaining, Integer::sum);
        }
        int max = Integer.MAX_VALUE;
        for (Ingredient i : recipe.ingredients()) max = Math.min(max, Math.max(0, have.getOrDefault(i.item(), 0)) / i.amount());
        return max == Integer.MAX_VALUE ? 0 : max;
    }

    /** Called whenever a queue changes or ticks a unit (menus refresh themselves). */
    public void onChange(Runnable r) {
        listeners.add(r);
    }

    // ------------------------------------------------------------------ enqueue / cancel

    public Refusal enqueue(Player p, Station station, RecipeDef recipe, int amount) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null) return Refusal.NO_CHARACTER;
        ProfessionConfig.Craft c = config.get().craft();
        if (amount < 1 || amount > c.maxQuantity()) return Refusal.QUANTITY;
        if (progress.level(s, recipe.profession()) < recipe.level()) return Refusal.LEVEL;
        String out = outputId(recipe, s);
        if (out == null || items.def(out).isEmpty()) return Refusal.NO_OUTPUT;
        if (s.inCombat()) return Refusal.IN_COMBAT;
        Queue q = queues.get(p.getUniqueId());
        if (q != null && (q.station.profession() != station.profession()
                || q.station.location().getWorld() != station.location().getWorld()
                || q.station.location().distanceSquared(station.location()) > 1)) {
            return Refusal.OTHER_STATION;
        }
        if (q != null && q.jobs.size() >= c.queueSize()) return Refusal.QUEUE_FULL;
        if (craftable(p, recipe) < amount) return Refusal.MISSING;
        boolean fresh = q == null;
        if (fresh) {
            q = new Queue(p, s.character().id(), station);
            queues.put(p.getUniqueId(), q);
        }
        q.jobs.addLast(new Job(recipe, amount));
        if (fresh) beginUnit(q, s);
        changed();
        return Refusal.OK;
    }

    /** Removes the queue line at {@code index}; the unit in progress of line 0 is lost (nothing was taken yet). */
    public void removeJob(Player p, int index) {
        Queue q = queues.get(p.getUniqueId());
        if (q == null || index < 0 || index >= q.jobs.size()) return;
        List<Job> list = new ArrayList<>(q.jobs);
        list.remove(index);
        q.jobs.clear();
        q.jobs.addAll(list);
        if (q.jobs.isEmpty()) {
            cancel(q, "profession.craft.cancel.manual");
            return;
        }
        if (index == 0) {
            PlayerSession s = plugin.sessions().active(p);
            if (s != null) beginUnit(q, s);
        }
        changed();
    }

    public void cancelAll(Player p, String reasonKey) {
        Queue q = queues.get(p.getUniqueId());
        if (q != null) cancel(q, reasonKey);
    }

    private void cancel(Queue q, String reasonKey) {
        queues.remove(q.player.getUniqueId(), q);
        q.jobs.clear();
        if (reasonKey != null && q.player.isOnline()) {
            hud.notify(q.player, Toast.of(Toast.Kind.WARN, Messages.get(reasonKey)).withKey("profession.craft").withMillis(2000));
        }
        changed();
    }

    private void changed() {
        for (Runnable r : listeners) r.run();
    }

    // ------------------------------------------------------------------ ticking

    private void beginUnit(Queue q, PlayerSession s) {
        Job j = q.jobs.peekFirst();
        if (j == null) return;
        Mastery m = progress.mastery(s, j.recipe.profession());
        q.unitTicks = Math.max(5, (int) Math.round(j.recipe.seconds() * 20 * (1 - m.get(PerkEffect.CRAFT_SPEED, 0.6))));
        q.done = 0;
    }

    private void tick() {
        if (queues.isEmpty()) return;
        for (Queue q : new ArrayList<>(queues.values())) step(q);
    }

    private void step(Queue q) {
        Player p = q.player;
        PlayerSession s = plugin.sessions().active(p);
        if (!p.isOnline() || s == null || s.character().id() != q.character || p.isDead()) {
            cancel(q, null);
            return;
        }
        ProfessionConfig.Craft c = config.get().craft();
        Location now = p.getLocation();
        if (now.getWorld() != q.start.getWorld() || now.distanceSquared(q.start) > c.moveTolerance() * c.moveTolerance()) {
            cancel(q, "profession.craft.cancel.moved");
            return;
        }
        if (now.distanceSquared(q.station.location()) > c.stationRange() * c.stationRange()) {
            cancel(q, "profession.craft.cancel.far");
            return;
        }
        Job j = q.jobs.peekFirst();
        if (j == null) {
            cancel(q, null);
            return;
        }
        q.done++;
        if (q.done % 4 == 0) show(q, j);
        if (q.done % 10 == 0) fx(q, j);
        if (q.done < q.unitTicks) return;

        if (!craftOne(p, s, j.recipe, q)) return; // cancelled inside
        j.remaining--;
        if (j.remaining <= 0) q.jobs.pollFirst();
        if (q.jobs.isEmpty()) {
            queues.remove(p.getUniqueId(), q);
            hud.notify(p, Toast.of(Toast.Kind.LEVEL, Messages.get("profession.craft.finished")).withKey("profession.craft").withMillis(2000));
            p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, Sound.Source.PLAYER, 0.6f, 1.4f));
        } else {
            beginUnit(q, s);
        }
        changed();
    }

    private void show(Queue q, Job j) {
        double f = Math.min(1, q.done / (double) q.unitTicks);
        int index = j.total - j.remaining + 1;
        hud.notify(q.player, Toast.of(Toast.Kind.INFO, Messages.get("profession.craft.progress",
                        Text.ph("item", outputName(j.recipe, q.player)), Text.ph("index", index), Text.ph("total", j.total),
                        Text.ph("bar", Ui.bar(f, 10)), Text.ph("percent", Math.round(f * 100) + "%")))
                .withKey("profession.craft").withMillis(700));
    }

    private void fx(Queue q, Job j) {
        Location at = q.station.location().clone().add(0.5, 1.0, 0.5);
        org.bukkit.Sound snd = switch (j.recipe.profession()) {
            case SMITHING -> org.bukkit.Sound.BLOCK_ANVIL_USE;
            case ALCHEMY -> org.bukkit.Sound.BLOCK_BREWING_STAND_BREW;
            case COOKING -> org.bukkit.Sound.BLOCK_CAMPFIRE_CRACKLE;
            default -> org.bukkit.Sound.BLOCK_GRINDSTONE_USE;
        };
        at.getWorld().playSound(at, snd, j.recipe.profession() == Profession.SMITHING ? 0.25f : 0.6f, 1.1f);
        Particle part = switch (j.recipe.profession()) {
            case SMITHING -> Particle.CRIT;
            case ALCHEMY -> Particle.WITCH;
            case COOKING -> Particle.SMOKE;
            default -> Particle.ENCHANTED_HIT;
        };
        at.getWorld().spawnParticle(part, at, 6, 0.2, 0.15, 0.2, 0.01);
        q.player.swingMainHand();
    }

    /** Makes one unit. Returns false when the queue was cancelled. */
    private boolean craftOne(Player p, PlayerSession s, RecipeDef r, Queue q) {
        if (progress.level(s, r.profession()) < r.level()) {
            cancel(q, "profession.craft.cancel.level");
            return false;
        }
        String outId = outputId(r, s);
        if (outId == null || items.def(outId).isEmpty()) {
            // never take ingredients for an output that cannot be made (unknown class family, removed item)
            plugin.getLogger().warning("Profession: recipe " + r.id() + " has no output for " + p.getName() + " (" + outId + ")");
            cancel(q, "profession.craft.cancel.no_output");
            return false;
        }
        for (Ingredient i : r.ingredients()) {
            if (Inventories.count(p, items, i.item()) < i.amount()) {
                cancel(q, "profession.craft.cancel.missing");
                return false;
            }
        }
        RandomGenerator rng = ThreadLocalRandom.current();
        Mastery m = progress.mastery(s, r.profession());
        boolean save = rng.nextDouble() < m.get(PerkEffect.MATERIAL_SAVE, 1);
        for (Ingredient i : r.ingredients()) {
            int take = save ? (i.amount() + 1) / 2 : i.amount();
            if (Inventories.remove(p, items, i.item(), take) != take) {
                // cannot happen after the count above in the same tick; stop rather than hand out a free item
                plugin.getLogger().warning("Profession: ingredient removal mismatch for " + p.getName() + " recipe " + r.id());
                cancel(q, "profession.craft.cancel.missing");
                return false;
            }
        }
        int level = progress.level(s, r.profession());
        double margin = level - r.level() + 100 * m.get(PerkEffect.QUALITY_BONUS, 1);
        int quality = QualityRoller.roll(margin, m.get(PerkEffect.MASTERWORK, 1), rng);
        List<ItemStack> out = produce(p, s, r, quality, m, rng);
        if (!out.isEmpty()) items.give(p, out.toArray(ItemStack[]::new));
        items.inventoryChanged(p);

        long xp = progress.award(s, r.profession(), r.xp(), r.level());
        // character XP is capped at the character's own level: a high crafting level never power-levels a fresh character
        int ref = Math.max(1, Math.min(r.level(), s.level()));
        long charXp = Math.round(Balance.mobXp(ref, Balance.MobRank.NORMAL) * config.get().craft().characterXp()
                * Balance.levelDiffXpFactor(ref, s.level()));
        if (charXp > 0) plugin.levels().grant(s, charXp, LevelService.Source.PROFESSION);

        boolean gear = !out.isEmpty() && items.read(out.getFirst()).map(v -> v.isGear()).orElse(false);
        Component name = out.isEmpty() ? outputName(r, p) : stackName(out.getFirst());
        int count = out.stream().mapToInt(ItemStack::getAmount).sum();
        String key = gear ? "profession.craft.made_gear" : (save ? "profession.craft.made_saved" : "profession.craft.made");
        hud.notify(p, Toast.of(quality >= QualityRoller.MASTERWORK ? Toast.Kind.ACHIEVE : Toast.Kind.LOOT, Messages.get(key,
                        Text.ph("item", name), Text.ph("count", count), Text.ph("quality", Messages.get("item.quality.q" + quality)),
                        Text.ph("xp", xp)))
                .withKey("profession.craft.done").withMillis(2500));
        if (quality >= QualityRoller.MASTERWORK) {
            p.playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.PLAYER, 0.5f, 1.3f));
            Messages.send(p, "profession.craft.masterwork_chat", Text.ph("item", name));
        }

        RpgActivityEvent.fire(p, Activity.CRAFT, r.id(), 1, Map.of("profession", r.profession().id(), "quality", String.valueOf(quality)));
        for (ItemStack st : out) items.defId(st).ifPresent(id -> RpgActivityEvent.fire(p, Activity.COLLECT, id, st.getAmount()));
        return true;
    }

    /** Builds the output stacks of one unit. */
    private List<ItemStack> produce(Player p, PlayerSession s, RecipeDef r, int quality, Mastery m, RandomGenerator rng) {
        RecipeOutput o = r.output();
        String defId = outputId(r, s);
        ItemDef def = defId == null ? null : items.def(defId).orElse(null);
        if (def == null) return List.of();
        if (def.isGear()) {
            int lo = o.levelMin() > 0 ? o.levelMin() : def.itemLevelMin();
            int hi = o.levelMax() > 0 ? o.levelMax() : def.itemLevelMax();
            int ilvl = Math.max(lo, Math.min(hi, s.level()));
            ilvl = def.clampItemLevel(Math.min(hi, ilvl + QualityRoller.itemLevelBonus(quality)));
            ItemStack gear = items.generate(defId, ilvl, rarity(quality), rng);
            String crafter = p.getName();
            items.edit(gear, p, mi -> {
                mi.quality(quality);
                mi.crafter(crafter);
                if (quality >= QualityRoller.MASTERWORK) {
                    AffixKind first = rng.nextBoolean() ? AffixKind.PREFIX : AffixKind.SUFFIX;
                    if (!mi.addRandomAffix(first, rng)) mi.addRandomAffix(first == AffixKind.PREFIX ? AffixKind.SUFFIX : AffixKind.PREFIX, rng);
                }
            });
            return List.of(gear);
        }
        int amount = o.amount() + QualityRoller.bonusUnits(quality, o.amount(), rng)
                + (rng.nextDouble() < m.get(PerkEffect.BONUS_OUTPUT, 1) ? 1 : 0);
        List<ItemStack> out = new ArrayList<>();
        int left = amount;
        while (left > 0) {
            ItemStack st = items.create(defId, left);
            if (st.getAmount() <= 0) break;
            left -= st.getAmount();
            out.add(st);
        }
        return out;
    }

    /** Rarity of crafted gear per quality. */
    public static Rarity rarity(int quality) {
        return switch (quality) {
            case QualityRoller.POOR -> Rarity.COMMON;
            case QualityRoller.NORMAL -> Rarity.UNCOMMON;
            case QualityRoller.STURDY, QualityRoller.FINE -> Rarity.RARE;
            default -> Rarity.EPIC;
        };
    }

    /** Output definition id for the crafter (class-resolved gear), or null. */
    public String outputId(RecipeDef r, PlayerSession s) {
        RecipeOutput o = r.output();
        if (!o.classGear()) return o.item();
        return GearResolver.defId(s == null ? null : s.classId(), o.gear(), o.band());
    }

    /** Name of a made stack in its (rolled) rarity colour. */
    private Component stackName(ItemStack st) {
        return items.read(st).map(v -> {
            String tag = v.rarity() == null ? "text" : v.rarity().paletteTag();
            return Text.mm("<c:" + tag + ">" + Text.escape(v.def().name()) + "</c:" + tag + ">");
        }).orElseGet(() -> Component.text(st.getType().name()));
    }

    /** Display name of a recipe's output for a player. */
    public Component outputName(RecipeDef r, Player p) {
        if (r.name() != null) return Text.mm(r.name());
        PlayerSession s = plugin.sessions().active(p);
        String id = outputId(r, s);
        return id == null ? Text.mm(Text.escape(r.id())) : Ui.itemName(items, id);
    }

    // ------------------------------------------------------------------ cancel triggers

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRpgDamage(RpgPostDamageEvent e) {
        if (!e.result().applied()) return;
        if (e.result().request().target().entity() instanceof Player p) cancelAll(p, "profession.craft.cancel.damage");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && e.getFinalDamage() > 0) cancelAll(p, "profession.craft.cancel.damage");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        cancelAll(e.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent e) {
        cancelAll(e.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        cancelAll(e.getPlayer(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(CharacterUnloadEvent e) {
        cancelAll(e.session().player(), null);
    }
}
