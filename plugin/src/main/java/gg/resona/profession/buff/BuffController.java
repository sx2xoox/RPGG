package gg.resona.profession.buff;

import gg.resona.ResonaPlugin;
import gg.resona.core.event.CharacterLoadEvent;
import gg.resona.core.event.CharacterUnloadEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.hud.HudService;
import gg.resona.hud.Toast;
import gg.resona.item.ItemService;
import gg.resona.profession.ContentView;
import gg.resona.profession.ProfessionConfig;
import gg.resona.profession.menu.Ui;
import gg.resona.profession.model.BuffDef;
import gg.resona.profession.model.BuffKind;
import gg.resona.profession.progress.ProfessionKeys;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import gg.resona.stat.StatAccumulator;
import gg.resona.stat.StatProvider;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Food and elixir buffs: using a buff item (right-click) applies its timed stats; one food and one elixir at a time
 * ({@link BuffRules}). Time counts down only while the character is online and survives relogs and restarts.
 */
public final class BuffController implements Listener, StatProvider {

    private record Pending(String item, long at) {
    }

    /** One active buff for display. */
    public record ActiveBuff(BuffKind kind, BuffDef def, long remainingMs, long totalMs) {
    }

    private final ResonaPlugin plugin;
    private final Supplier<ProfessionConfig> config;
    private final Supplier<ContentView> view;
    private final ItemService items;
    private final HudService hud;
    private final Map<UUID, EnumMap<BuffKind, Pending>> pending = new HashMap<>();
    private final Map<UUID, Long> lastTick = new HashMap<>();
    private final Map<UUID, Long> lastUse = new HashMap<>();
    private BukkitTask task;

    public BuffController(ResonaPlugin plugin, Supplier<ProfessionConfig> config, Supplier<ContentView> view, ItemService items, HudService hud) {
        this.plugin = plugin;
        this.config = config;
        this.view = view;
        this.items = items;
        this.hud = hud;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) task.cancel();
        long now = System.currentTimeMillis();
        for (PlayerSession s : plugin.sessions().all()) if (s.isOnline() && s.hasCharacter()) count(s, now);
    }

    // ------------------------------------------------------------------ stats

    @Override
    public void contribute(PlayerSession session, StatAccumulator acc) {
        if (!session.hasCharacter()) return;
        BuffData data = session.character().get(ProfessionKeys.BUFFS);
        ContentView v = view.get();
        for (BuffData.Active a : data.active().values()) {
            if (a == null || a.remainingMs <= 0) continue;
            BuffDef def = v.buff(a.item);
            if (def == null) continue;
            for (Map.Entry<Stat, Double> e : def.stats().entrySet()) acc.add(e.getKey(), e.getValue());
        }
    }

    public List<ActiveBuff> active(PlayerSession s) {
        List<ActiveBuff> out = new ArrayList<>();
        if (!s.hasCharacter()) return out;
        ContentView v = view.get();
        for (BuffKind k : BuffKind.values()) {
            BuffData.Active a = s.get(ProfessionKeys.BUFFS).active().get(k.id());
            if (a == null || a.remainingMs <= 0) continue;
            BuffDef def = v.buff(a.item);
            if (def != null) out.add(new ActiveBuff(k, def, a.remainingMs, a.totalMs));
        }
        return out;
    }

    /** Removes every buff of a character (admin). */
    public void clear(PlayerSession s) {
        s.get(ProfessionKeys.BUFFS).active().clear();
        plugin.stats().markDirty(s);
    }

    // ------------------------------------------------------------------ use

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.useItemInHand() == Event.Result.DENY) return;
        ItemStack stack = e.getItem();
        if (stack == null || stack.isEmpty()) return;
        String id = items.defId(stack).orElse(null);
        BuffDef def = view.get().buff(id);
        if (def == null) return;
        Player p = e.getPlayer();
        if (e.getHand() == EquipmentSlot.OFF_HAND && view.get().buff(items.defId(p.getInventory().getItemInMainHand()).orElse(null)) != null) {
            e.setUseItemInHand(Event.Result.DENY);
            return;
        }
        e.setUseItemInHand(Event.Result.DENY);
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK) e.setUseInteractedBlock(Event.Result.DENY);
        long now = System.currentTimeMillis();
        Long last = lastUse.put(p.getUniqueId(), now);
        if (last != null && now - last < 250) return;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || p.isDead()) return;
        use(p, s, e.getHand() == EquipmentSlot.OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND, def, now);
    }

    private void use(Player p, PlayerSession s, EquipmentSlot hand, BuffDef def, long now) {
        BuffData data = s.get(ProfessionKeys.BUFFS);
        BuffData.Active current = data.active().get(def.kind().id());
        if (current != null && current.remainingMs <= 0) current = null;
        EnumMap<BuffKind, Pending> pend = pending.computeIfAbsent(p.getUniqueId(), k -> new EnumMap<>(BuffKind.class));
        Pending pn = pend.get(def.kind());
        BuffRules.Decision d = BuffRules.decide(def.kind(), current == null ? null : current.item, def.id(),
                pn == null ? null : pn.item(), pn == null ? 0 : pn.at(), now);
        if (d == BuffRules.Decision.CONFIRM_REPLACE) {
            pend.put(def.kind(), new Pending(def.id(), now));
            hud.notify(p, Toast.of(Toast.Kind.WARN, Messages.get("profession.buff.confirm_replace",
                            Text.ph("current", Ui.itemName(items, current.item)), Text.ph("item", Ui.itemName(items, def.id())),
                            Text.ph("kind", Messages.get("profession.buff.kind." + def.kind().id()))))
                    .withKey("profession.buff.confirm").withMillis(BuffRules.CONFIRM_MILLIS));
            return;
        }
        // take exactly one of the used item from the hand it was used with
        ItemStack inHand = hand == EquipmentSlot.OFF_HAND ? p.getInventory().getItemInOffHand() : p.getInventory().getItemInMainHand();
        if (inHand.isEmpty() || !def.id().equals(items.defId(inHand).orElse(null))) return;
        inHand.setAmount(inHand.getAmount() - 1);
        if (hand == EquipmentSlot.OFF_HAND) p.getInventory().setItemInOffHand(inHand.getAmount() > 0 ? inHand : null);
        else p.getInventory().setItemInMainHand(inHand.getAmount() > 0 ? inHand : null);
        pend.remove(def.kind());

        BuffData.Active a = new BuffData.Active();
        a.item = def.id();
        a.totalMs = def.seconds() * 1000L;
        a.remainingMs = a.totalMs;
        data.active().put(def.kind().id(), a);
        plugin.stats().markDirty(s);
        lastTick.put(p.getUniqueId(), now);

        String key = switch (d) {
            case REFRESH -> "profession.buff.refreshed";
            case REPLACE -> "profession.buff.replaced";
            default -> "profession.buff.applied";
        };
        hud.notify(p, Toast.of(Toast.Kind.INFO, Messages.get(key, Text.ph("item", Ui.itemName(items, def.id())),
                        Text.ph("time", Formats.duration(def.seconds())), Text.ph("kind", Messages.get("profession.buff.kind." + def.kind().id()))))
                .withKey("profession.buff." + def.kind().id()).withMillis(3000));
        Messages.send(p, "profession.buff.applied_chat", Text.ph("item", Ui.itemName(items, def.id())), Text.ph("stats", statLine(def)),
                Text.ph("time", Formats.duration(def.seconds())));
        org.bukkit.Sound snd = def.kind() == BuffKind.FOOD ? org.bukkit.Sound.ENTITY_GENERIC_EAT : org.bukkit.Sound.ENTITY_GENERIC_DRINK;
        p.playSound(Sound.sound(snd, Sound.Source.PLAYER, 0.8f, 1f));
        p.getWorld().spawnParticle(def.kind() == BuffKind.FOOD ? Particle.HAPPY_VILLAGER : Particle.WITCH,
                p.getLocation().add(0, 1.2, 0), 8, 0.3, 0.4, 0.3, 0);
    }

    /** "피해 증가 +3% · 치명타 피해 +6%". */
    public static Component statLine(BuffDef def) {
        List<Component> parts = new ArrayList<>();
        for (Stat st : Stat.VALUES) {
            Double v = def.stats().get(st);
            if (v == null) continue;
            parts.add(Messages.get("profession.buff.stat", Text.ph("stat", Messages.get(st.langKey())),
                    Text.ph("value", gg.resona.item.render.Tooltips.formatValue(st, v))));
        }
        return Component.join(net.kyori.adventure.text.JoinConfiguration.separator(Messages.get("profession.ui.separator")), parts);
    }

    // ------------------------------------------------------------------ countdown

    private void tick() {
        long now = System.currentTimeMillis();
        for (PlayerSession s : plugin.sessions().all()) {
            if (!s.isOnline() || !s.hasCharacter() || s.isLoading()) continue;
            count(s, now);
        }
    }

    private void count(PlayerSession s, long now) {
        Long prev = lastTick.put(s.uuid(), now);
        if (prev == null) return;
        BuffData data = s.character().get(ProfessionKeys.BUFFS);
        if (data.active().isEmpty()) return;
        long elapsed = Math.min(5000, Math.max(0, now - prev));
        int warn = config.get().buffs().warnSeconds();
        boolean changed = false;
        Iterator<Map.Entry<String, BuffData.Active>> it = data.active().entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, BuffData.Active> e = it.next();
            BuffData.Active a = e.getValue();
            if (a == null || view.get().buff(a.item) == null) {
                it.remove();
                changed = true;
                continue;
            }
            a.remainingMs = BuffRules.tick(a.remainingMs, elapsed);
            if (a.remainingMs <= 0) {
                it.remove();
                changed = true;
                hud.notify(s.player(), Toast.of(Toast.Kind.INFO, Messages.get("profession.buff.expired", Text.ph("item", Ui.itemName(items, a.item))))
                        .withKey("profession.buff." + e.getKey()).withMillis(3000));
            } else if (warn > 0 && !a.warned && a.remainingMs <= warn * 1000L && a.totalMs > warn * 2000L) {
                a.warned = true;
                hud.notify(s.player(), Toast.of(Toast.Kind.WARN, Messages.get("profession.buff.expiring", Text.ph("item", Ui.itemName(items, a.item)),
                        Text.ph("time", Formats.duration((a.remainingMs + 999) / 1000)))).withKey("profession.buff." + e.getKey()).withMillis(3000));
            }
        }
        if (changed) plugin.stats().markDirty(s);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(CharacterLoadEvent e) {
        lastTick.put(e.session().uuid(), System.currentTimeMillis());
        plugin.stats().markDirty(e.session());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUnload(CharacterUnloadEvent e) {
        if (e.session().hasCharacter()) count(e.session(), System.currentTimeMillis());
        lastTick.remove(e.session().uuid());
        pending.remove(e.session().uuid());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        lastTick.remove(e.getPlayer().getUniqueId());
        pending.remove(e.getPlayer().getUniqueId());
        lastUse.remove(e.getPlayer().getUniqueId());
    }
}
