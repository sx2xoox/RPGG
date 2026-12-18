package gg.resona.clazz.stance;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.SkillBarState;
import gg.resona.clazz.SkillService;
import gg.resona.clazz.data.ClassSettings;
import gg.resona.clazz.engine.CasterState;
import gg.resona.clazz.engine.SkillEngine;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Resonance Stance input: F toggles the stance while a class weapon is in the main hand; in stance the
 * hotbar keys 1–5 cast the equipped skills instead of switching slots. Also handles right-click quick
 * cast and the staff-family left-click bolt, and draws the action-bar skill bar when no HUD does.
 *
 * <p>Keys are read from {@link PlayerItemHeldEvent}: the client only reports a key when it selects a
 * different slot, so on entering the stance the weapon is moved to the anchor slot (default 8th) and
 * keys 1–5 always arrive as changes. The cancelled change keeps the weapon selected.
 */
public final class StanceController implements Listener {

    /** Tunables from {@code modules/clazz.yml} → {@code stance}. */
    public record Config(int anchorSlot, long autoExitMillis, boolean actionBar, int actionBarInterval) {
    }

    private final ResonaPlugin plugin;
    private final ClassService classes;
    private final SkillService skills;
    private final SkillEngine engine;
    private final Set<UUID> inStance = new HashSet<>();
    private Config config;
    private long tick;

    public StanceController(ResonaPlugin plugin, ClassService classes, SkillService skills, SkillEngine engine, Config config) {
        this.plugin = plugin;
        this.classes = classes;
        this.skills = skills;
        this.engine = engine;
        this.config = config;
    }

    public void configure(Config config) {
        this.config = config;
    }

    // ------------------------------------------------------------------ stance

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s == null || s.isLoading()) return;
        CasterState st = engine.state(s);
        if (st.inStance()) {
            e.setCancelled(true);
            exit(s, true);
            return;
        }
        if (classes.heldFamily(s) == null) return;
        e.setCancelled(true);
        enter(s);
    }

    /** Enters the stance (moves the class weapon to the anchor slot). Returns false without a class weapon. */
    public boolean enter(PlayerSession s) {
        Player p = s.player();
        if (classes.heldFamily(s) == null) return false;
        PlayerInventory inv = p.getInventory();
        int held = inv.getHeldItemSlot();
        int anchor = config.anchorSlot();
        if (held != anchor) {
            ItemStack weapon = inv.getItem(held);
            ItemStack other = inv.getItem(anchor);
            inv.setItem(anchor, weapon);
            inv.setItem(held, other);
            inv.setHeldItemSlot(anchor);
        }
        CasterState st = engine.state(s);
        st.stance(true);
        inStance.add(s.uuid());
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 1.0f, 1.25f));
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_BEACON_POWER_SELECT, Sound.Source.PLAYER, 0.25f, 1.8f));
        if (!skills.hudProvidesSkillBar()) {
            p.sendActionBar(render(s));
        }
        return true;
    }

    public void exit(PlayerSession s, boolean sound) {
        CasterState st = s.attachment(CasterState.KEY);
        inStance.remove(s.uuid());
        if (st == null || !st.inStance()) return;
        st.stance(false);
        Player p = s.player();
        if (sound) p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 0.8f, 0.7f));
        if (!skills.hudProvidesSkillBar()) p.sendActionBar(Component.empty());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        if (!inStance.contains(e.getPlayer().getUniqueId())) return;
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s == null) return;
        e.setCancelled(true);
        int slot = e.getNewSlot();
        if (slot < 0 || slot >= 5) return;
        engine.state(s).markActivity();
        skills.cast(s, slot);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        PlayerSession s = plugin.sessions().get(e.getPlayer());
        if (s != null) exit(s, false);
    }

    @EventHandler
    public void onUnload(CharacterUnloadEvent e) {
        exit(e.session(), false);
    }

    // ------------------------------------------------------------------ quick cast & bolt

    @EventHandler(priority = EventPriority.LOW)
    @SuppressWarnings("deprecation") // Material#isInteractable: good enough to keep doors and chests usable
    public void onInteract(PlayerInteractEvent e) {
        if (gg.resona.hud.dialogue.HudDialogues.talking(e.getPlayer())) return; // the HUD dialogue box takes clicks
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        Player p = e.getPlayer();
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isLoading()) return;
        if (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK) {
            WeaponFamily f = classes.heldFamily(s);
            if (f == null) return;
            CasterState st = engine.state(s);
            // every left click is stance input, vanilla melee families (greatsword, sword & shield, daggers) included:
            // the auto-exit must not fire while the player is swinging at something
            st.markActivity();
            if (f.basic() != WeaponFamily.BasicAttack.BOLT && f.basic() != WeaponFamily.BasicAttack.SWING) return;
            // dropping an item also swings the arm; ignore that swing
            if (Bukkit.getCurrentTick() - st.lastDrop() <= 2) return;
            ClassDef c = classes.classOf(s).orElse(null);
            if (c == null) return;
            if (a == Action.LEFT_CLICK_BLOCK) e.setCancelled(true);
            basicAttack(s, c, f);
            return;
        }
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        ClassSettings settings = skills.settings(s);
        if (!settings.quickCast) return;
        WeaponFamily f = classes.heldFamily(s);
        if (f == null || !f.quickCast()) return;
        if (a == Action.RIGHT_CLICK_BLOCK) {
            Block b = e.getClickedBlock();
            if (b != null && b.getType().isInteractable() && !p.isSneaking()) return;
        }
        CasterState st = engine.state(s);
        if (Bukkit.getCurrentTick() - st.lastQuickCast() < 4) return;
        st.markQuickCast(Bukkit.getCurrentTick());
        e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        if (a == Action.RIGHT_CLICK_BLOCK) e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        st.markActivity();
        skills.cast(s, 0);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAttack(PrePlayerAttackEntityEvent e) {
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s == null) return;
        WeaponFamily f = classes.heldFamily(s);
        if (f == null) return;
        engine.state(s).markActivity(); // a vanilla melee hit is stance input too (see onInteract)
        if (f.basic() != WeaponFamily.BasicAttack.BOLT && f.basic() != WeaponFamily.BasicAttack.SWING) return;
        e.setCancelled(true);
        ClassDef c = classes.classOf(s).orElse(null);
        if (c != null) basicAttack(s, c, f);
    }

    /** Left-click basic attack of bolt and swing families (vanilla melee is cancelled for both). */
    private void basicAttack(PlayerSession s, ClassDef c, WeaponFamily f) {
        if (f.basic() == WeaponFamily.BasicAttack.SWING) engine.swing(s, c, f);
        else engine.bolt(s, c, f);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDrop(PlayerDropItemEvent e) {
        PlayerSession s = plugin.sessions().active(e.getPlayer());
        if (s != null) engine.state(s).markDrop(Bukkit.getCurrentTick());
    }

    // ------------------------------------------------------------------ tick

    public void tick() {
        tick++;
        if (inStance.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (var it = inStance.iterator(); it.hasNext(); ) {
            UUID id = it.next();
            PlayerSession s = plugin.sessions().get(id);
            if (s == null || !s.hasCharacter()) {
                it.remove();
                continue;
            }
            CasterState st = engine.state(s);
            Player p = s.player();
            boolean leave = !st.inStance()
                    || p.getInventory().getHeldItemSlot() != config.anchorSlot()
                    || (tick % 10 == 0 && classes.heldFamily(s) == null);
            if (!leave && config.autoExitMillis() > 0 && skills.settings(s).autoExitStance && st.cast() == null
                    && !s.inCombat() && now - st.lastActivity() > config.autoExitMillis()) {
                leave = true;
            }
            if (leave) {
                it.remove();
                if (st.inStance()) {
                    st.stance(false);
                    p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 0.8f, 0.7f));
                    if (!skills.hudProvidesSkillBar()) p.sendActionBar(Component.empty());
                }
                continue;
            }
            if (config.actionBar() && !skills.hudProvidesSkillBar() && tick % config.actionBarInterval() == 0) {
                p.sendActionBar(render(s));
            }
        }
    }

    public boolean inStance(UUID id) {
        return inStance.contains(id);
    }

    public void clear() {
        for (UUID id : Set.copyOf(inStance)) {
            PlayerSession s = plugin.sessions().get(id);
            if (s != null) exit(s, false);
        }
        inStance.clear();
    }

    // ------------------------------------------------------------------ action bar fallback

    /** Compact action-bar skill bar: key, name, and cooldown seconds / mana state per slot, or the cast bar. */
    Component render(PlayerSession s) {
        SkillBarState b = skills.getSkillBarState(s);
        if (b == null) return Component.empty();
        if (b.feedbackKey() != null) {
            return Messages.get(b.feedbackKey());
        }
        if (b.cast() != null) {
            int filled = (int) Math.round(b.cast().progress() * 12);
            String bar = "▮".repeat(filled) + "▯".repeat(12 - filled);
            return Messages.get(b.cast().channel() ? "clazz.bar.channel" : "clazz.bar.casting",
                    Text.ph("name", b.cast().name()), Text.ph("bar", bar));
        }
        Component out = Component.empty();
        boolean first = true;
        for (SkillBarState.Slot slot : b.slots()) {
            if (!first) out = out.append(Messages.get("clazz.bar.separator"));
            first = false;
            TagResolver key = Text.ph("key", slot.index() + 1);
            String state;
            if (slot.empty()) state = "empty";
            else if (!b.canCast()) state = "silenced";
            else if (slot.levelLocked()) state = "locked";
            else if (slot.active()) state = "active";
            else if (slot.cooldownRemaining() > b.gcdRemaining()) state = "cooldown";
            else if (slot.cooldownRemaining() > 0) state = "gcd";
            else if (!slot.enoughMana()) state = "no_mana";
            else state = "ready";
            String name = slot.empty() ? "" : shortName(slot.name());
            out = out.append(Messages.get("clazz.bar.slot." + state, key, Text.ph("name", name),
                    Text.ph("time", Formats.decimal(Math.ceil(slot.cooldownRemaining() / 100.0) / 10.0))));
        }
        return out;
    }

    private static String shortName(String name) {
        return name.length() <= 6 ? name : name.substring(0, 5) + "…";
    }
}
