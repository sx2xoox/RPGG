package gg.resona.duel;

import gg.resona.ResonaPlugin;
import gg.resona.combat.CombatService;
import gg.resona.combat.Combatant;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.ItemBuilder;
import gg.resona.core.util.Keys;
import gg.resona.cosmetic.CosmeticService;
import gg.resona.cosmetic.Kind;
import gg.resona.mob.MobService;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.profile.PlayerSession;
import gg.resona.zone.ZoneService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Duels with the six (docs/modules/region_bosses.md): asked for in conversation, one challenger at a time, fought at the
 * challenger's level inside a rope ring. Nobody dies of it and nothing is lost. Main thread only.
 */
public final class DuelService {
    /** The fire where the six wait for whoever has beaten them all. */
    static final String FIRE = "duel_fire";
    private static final double SEEN = 40, NEAR = 12;
    private static final int COUNT = 3, BACK = 4;

    private static final class Bout {
        final String who;
        final UUID player;
        final Location centre;
        final List<ItemDisplay> ropes = new ArrayList<>();
        LivingId mob;
        int count = COUNT;
        int away;
        /** Seconds until the duelist is back on their spot, once it is over. */
        int back = -1;
        boolean down;

        Bout(String who, UUID player, Location centre) {
            this.who = who;
            this.player = player;
            this.centre = centre;
        }
    }

    private record LivingId(UUID id, Entity entity) {
    }

    private final ResonaPlugin plugin;
    private final MobService mobs;
    private final NpcService npcs;
    private final DialogueService dialogue;
    private final ZoneService zones;
    private final CombatService combat;
    /** By duelist: one challenger at a time. */
    private final Map<String, Bout> bouts = new HashMap<>();
    /** Welcome at the fire: player and how many have spoken. */
    private final Map<UUID, Integer> welcome = new HashMap<>();
    private Boolean gathered;
    private YamlConfiguration lines;

    DuelService(ResonaPlugin plugin, MobService mobs, NpcService npcs, DialogueService dialogue, ZoneService zones, CombatService combat) {
        this.plugin = plugin;
        this.mobs = mobs;
        this.npcs = npcs;
        this.dialogue = dialogue;
        this.zones = zones;
        this.combat = combat;
    }

    void lines(YamlConfiguration y) {
        lines = y;
    }

    // ------------------------------------------------------------------ challenge

    /** Accepted in conversation. False (with a reason told) when it cannot begin now. */
    public boolean challenge(Player p, String who) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isDead() || !DuelRules.SIX.contains(who)) return false;
        Location centre = zones.anchor("duel_" + who + ".center").orElse(null);
        Location at = zones.anchor("duel_" + who + ".challenger").orElse(null);
        if (centre == null || at == null || centre.getWorld() != p.getWorld()
                || DuelRules.outside((p.getX() - centre.getX()) / 2, p.getY() - centre.getY(), (p.getZ() - centre.getZ()) / 2)) {
            return refuse(p, "duel.too_far");
        }
        if (bouts.containsKey(who) || of(p.getUniqueId()) != null) return refuse(p, "duel.busy");
        if (p.isInsideVehicle()) p.leaveVehicle();
        p.closeInventory();
        Bout b = new Bout(who, p.getUniqueId(), centre.clone());
        bouts.put(who, b);
        p.teleport(at);
        ropes(b);
        return true;
    }

    private static boolean refuse(Player p, String key) {
        Messages.send(p, key);
        return false;
    }

    private Bout of(UUID player) {
        for (Bout b : bouts.values()) if (b.back < 0 && b.player.equals(player)) return b;
        return null;
    }

    /** Whether the player stands in a duel right now. */
    public boolean fighting(Player p) {
        return of(p.getUniqueId()) != null;
    }

    // ------------------------------------------------------------------ every second

    void tick() {
        for (Bout b : List.copyOf(bouts.values())) {
            if (b.back >= 0) {
                if (b.back-- == 0) {
                    bouts.remove(b.who);
                    npcs.away(b.who, false);
                }
                continue;
            }
            Player p = Bukkit.getPlayer(b.player);
            PlayerSession s = p == null ? null : plugin.sessions().active(p);
            if (s == null) {
                close(b);
            } else if (s.isDead() || p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) {
                lose(b, p, null);
            } else if (b.mob == null) {
                count(b, p, s);
            } else {
                fight(b, p);
            }
        }
        fire();
    }

    private void count(Bout b, Player p, PlayerSession s) {
        if (left(b, p)) {
            Messages.send(p, "duel.called_off");
            close(b);
            return;
        }
        if (b.count > 0) {
            title(p, Component.text(b.count, net.kyori.adventure.text.format.NamedTextColor.GOLD), 900);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1f);
            b.count--;
            return;
        }
        Location at = zones.anchor("duel_" + b.who + ".duelist").orElse(b.centre);
        npcs.away(b.who, true);
        MobView m = mobs.spawn(b.who, at, s.level(), SpawnOptions.builder().tag("duel:" + b.player).home(b.centre.clone())
                .leash(DuelRules.OUT + 4).noRewards(true).build()).orElse(null);
        if (m == null) {
            plugin.getLogger().warning("[duel] could not spawn " + b.who);
            close(b);
            return;
        }
        combat.effects().clear(p);
        s.setHealth(s.maxHealth());
        s.setMana(s.maxMana());
        b.mob = new LivingId(m.entity().getUniqueId(), m.entity());
        mobs.taunt(m.entity(), p);
        title(p, Messages.get("duel.fight"), 700);
        p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.2f);
    }

    private void fight(Bout b, Player p) {
        if (!b.mob.entity.isValid()) {                                       // gone without falling: unloaded, removed by hand
            Messages.send(p, "duel.called_off");
            restore(p);
            close(b);
            return;
        }
        if (!left(b, p)) {
            b.away = 0;
            mobs.taunt(b.mob.entity, p);
            return;
        }
        if (p.getWorld() != b.centre.getWorld() || ++b.away > DuelRules.GRACE || p.getLocation().distance(b.centre) > 40) {
            lose(b, p, "duel.left");
            return;
        }
        p.sendActionBar(Messages.get("duel.come_back", Text.ph("seconds", DuelRules.GRACE - b.away + 1)));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.8f);
    }

    private static boolean left(Bout b, Player p) {
        Location l = p.getLocation();
        return l.getWorld() != b.centre.getWorld()
                || DuelRules.outside(l.getX() - b.centre.getX(), l.getY() - b.centre.getY(), l.getZ() - b.centre.getZ());
    }

    // ------------------------------------------------------------------ blows

    void onDamage(RpgDamageEvent e) {
        if (bouts.isEmpty()) return;
        Combatant t = e.request().target(), a = e.request().attacker();
        if (t == null) return;
        for (Bout b : bouts.values()) {
            UUID mob = b.mob == null ? null : b.mob.id;
            boolean player = t.uuid().equals(b.player);
            if (b.back >= 0) continue;
            if (mob == null) {                                               // still counting: nobody touches the challenger
                if (player) e.setCancelled(true);
                continue;
            }
            if (!DuelRules.allowed(b.player, mob, a == null ? null : a.uuid(), t.uuid()) || player && b.down) {
                e.setCancelled(true);
                return;
            }
            if (player && e.amount() >= t.health() - 0.5) {
                e.amount(Math.max(0, t.health() - 1));
                b.down = true;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Player p = Bukkit.getPlayer(b.player);
                    if (b.back < 0 && p != null) lose(b, p, null);
                });
            }
        }
    }

    /** Nobody outside the ropes heals the challenger. */
    boolean mayHeal(UUID source, UUID target) {
        return source.equals(target) || of(target) == null;
    }

    void onKill(UUID victim) {
        for (Bout b : List.copyOf(bouts.values())) {
            if (b.back >= 0 || b.mob == null || !b.mob.id.equals(victim)) continue;
            Player p = Bukkit.getPlayer(b.player);
            if (p == null) close(b);
            else win(b, p);
        }
    }

    // ------------------------------------------------------------------ the end of it

    private void win(Bout b, Player p) {
        PlayerSession s = plugin.sessions().active(p);
        over(b);
        if (s == null) return;
        restore(p);
        String key = DuelRules.flag(b.who);
        int before = dialogue.flag(s, key);
        dialogue.setFlag(s, key, before + 1);
        title(p, Messages.get("duel.won"), 1600);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
        later(b, p, "beaten");
        if (before > 0) return;
        plugin.services().find(CosmeticService.class)
                .ifPresent(c -> c.grant(s, Kind.APPEARANCE, "look_" + b.who, true));
        int left = DuelRules.left(k -> dialogue.flag(s, k)).size();
        if (left == 0) Messages.send(p, "duel.all_beaten");
        else Messages.send(p, "duel.left_to_beat", Text.ph("count", left));
    }

    private void lose(Bout b, Player p, String why) {
        over(b);
        restore(p);
        if (why != null) Messages.send(p, why);
        title(p, Messages.get("duel.lost"), 1400);
        p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.8f, 0.8f);
        later(b, p, "won");
    }

    private void later(Bout b, Player p, String line) {
        Component name = npcs.npc(b.who).map(n -> Text.mm(n.name())).orElse(Component.text(b.who));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline()) Messages.send(p, "mob.boss.say", Text.ph("name", name), Text.ph("line", line(b.who, line)));
        }, 30L);
    }

    private Component line(String who, String key) {
        return Text.mm(lines == null ? "" : lines.getString("lines." + who + "." + key, ""));
    }

    private void restore(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isDead()) return;
        combat.effects().clear(p);
        s.setHealth(s.maxHealth());
        s.setMana(s.maxMana());
    }

    /** The ropes come down and the duelist walks back to their spot. */
    private void over(Bout b) {
        b.back = BACK;
        for (ItemDisplay d : b.ropes) d.remove();
        b.ropes.clear();
        if (b.mob != null && b.mob.entity.isValid() && !b.mob.entity.isDead()) mobs.despawn(b.mob.entity);
    }

    private void close(Bout b) {
        over(b);
        b.back = 0;
    }

    void onQuit(Player p) {
        welcome.remove(p.getUniqueId());
        Bout b = of(p.getUniqueId());
        if (b == null) return;
        if (b.mob != null) restore(p);
        close(b);
    }

    void stop() {
        for (Bout b : bouts.values()) {
            Player p = Bukkit.getPlayer(b.player);
            if (b.back < 0 && b.mob != null && p != null) restore(p);
            over(b);
            npcs.away(b.who, false);
        }
        bouts.clear();
    }

    // ------------------------------------------------------------------ ring

    private void ropes(Bout b) {
        World w = b.centre.getWorld();
        for (int i = 0; i < 16; i++) {
            double a = Math.toRadians(22.5 * i), n = Math.toRadians(22.5 * (i + 1));
            double x = Math.cos(a) * DuelRules.ROPE, z = Math.sin(a) * DuelRules.ROPE;
            float turn = (float) -Math.atan2(Math.sin(n) * DuelRules.ROPE - z, Math.cos(n) * DuelRules.ROPE - x);
            b.ropes.add(w.spawn(new Location(w, b.centre.getX() + x, b.centre.getY(), b.centre.getZ() + z), ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
                e.setItemStack(ItemBuilder.of(Material.PAPER).model("mob_body/prop_ring_stake").build());
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setTransformation(new Transformation(new Vector3f(0, 1, 0), new Quaternionf().rotateY(turn), new Vector3f(2, 2, 2), new Quaternionf()));
            }));
        }
        w.playSound(b.centre, Sound.BLOCK_CHAIN_PLACE, 1f, 0.8f);
    }

    // ------------------------------------------------------------------ the fire

    /** The six sit at the fire only while someone who has beaten them all is near it. */
    private void fire() {
        Location c = zones.anchor(FIRE + ".center").orElse(null);
        Player first = null;
        if (c != null) {
            for (Player p : c.getWorld().getPlayers()) {
                double d = p.getLocation().distanceSquared(c);
                PlayerSession s = d > SEEN * SEEN ? null : plugin.sessions().active(p);
                if (s == null || !DuelRules.left(k -> dialogue.flag(s, k)).isEmpty()) continue;
                first = p;
                if (d < NEAR * NEAR && dialogue.flag(s, "duel.fire") == 0) {
                    dialogue.setFlag(s, "duel.fire", 1);
                    welcome.put(p.getUniqueId(), 0);
                }
            }
        }
        boolean want = first != null;
        if (gathered == null || gathered != want) {
            gathered = want;
            for (String id : DuelRules.SIX) npcs.away(id + "_fire", !want);
        }
        welcome.entrySet().removeIf(e -> !greet(Bukkit.getPlayer(e.getKey()), e));
    }

    /** One line every other second, then the title. */
    private boolean greet(Player p, Map.Entry<UUID, Integer> e) {
        if (p == null || !p.isOnline()) return false;
        int n = e.getValue();
        e.setValue(n + 1);
        if (n % 2 == 1) return true;
        if (n / 2 < DuelRules.SIX.size()) {
            String id = DuelRules.SIX.get(n / 2);
            Component name = npcs.npc(id).map(d -> Text.mm(d.name())).orElse(Component.text(id));
            Messages.send(p, "mob.boss.say", Text.ph("name", name), Text.ph("line", line(id, "fire")));
            return true;
        }
        RpgActivityEvent.fire(p, Activity.INTERACT, "duel_fire", 1, Map.of());
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
        return false;
    }

    private static void title(Player p, Component c, int stay) {
        p.showTitle(Title.title(c, Component.empty(), Title.Times.times(Duration.ofMillis(80), Duration.ofMillis(stay), Duration.ofMillis(250))));
    }
}
