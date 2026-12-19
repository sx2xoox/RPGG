package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.fx.Displays;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.economy.ShopService;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Camel;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Llama;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Mule;
import org.bukkit.entity.Player;
import gg.resona.adventure.fx.EventPlate;
import gg.resona.ui.world.PlateStyle;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 떠돌이 상인: a travelling trader with a pack animal stops for a while. Right-click opens their shop. No combat and no
 * participation reward; meeting each trader is tracked for the journal and secret achievements. When they leave, any
 * open shop window of theirs closes.
 */
final class MerchantEvent extends ActiveEvent {

    /** Plate bottom above the mannequin's passenger point (NPC plate height 0.22 + band lift). */
    private static final float PLATE_BASE = 0.45f;

    private final EventParams.Merchant p;
    private EventPlate plate;
    private Mannequin npc;
    private Interaction hitbox;
    private AbstractHorse animal;
    private final Set<UUID> viewers = new HashSet<>();
    private final Map<UUID, Long> lastLine = new HashMap<>();

    MerchantEvent(Adv adv, EventDirector director, WorldEventDef def, Location center, String zone, long now) {
        super(adv, director, def, center, zone, now);
        this.p = def.params(EventParams.Merchant.class);
    }

    @Override
    public boolean start() {
        if (adv.find(ShopService.class).map(s -> !s.validTarget(p.shop())).orElse(true)) return false;
        Location at = center.clone();
        at.setYaw((float) ThreadLocalRandom.current().nextDouble(360));
        npc = keep(Displays.mannequin(at, p.skin(), p.fallbackSkin(), p.slim(), owner()));
        npc.customName(Text.mm(p.name()));
        npc.setCustomNameVisible(false);
        hitbox = keep(Displays.hitbox(at, 0.8f, 2.0f, owner()));
        // the same gold-trim plate and distance bands as a town merchant (docs/modules/npc_presentation.md §4)
        plate = EventPlate.spawn(adv.plugin, npc, owner(), new EventPlate.Spec(Text.mm(p.name()), PlateStyle.GOLD_5,
                Messages.get("adventure.event.merchant.role"), "plate.gem.merchant", "merchant", "plate.icon.merchant@role"),
                Messages.get("adventure.event.merchant.role"), PLATE_BASE);
        double yaw = Math.toRadians(at.getYaw() + 90);
        Location side = ground(at.getWorld(), at.getX() + Math.cos(yaw) * 2.2, at.getZ() + Math.sin(yaw) * 2.2);
        if (side == null) side = at.clone().add(2, 0, 0);
        side.setYaw(at.getYaw());
        Class<? extends AbstractHorse> type = switch (p.pack()) {
            case "mule" -> Mule.class;
            case "camel" -> Camel.class;
            case "none" -> null;
            default -> Llama.class;
        };
        if (type != null) {
            animal = keep(side.getWorld().spawn(side, type, a -> {
                Displays.own(a, owner());
                a.setAI(false);
                a.setInvulnerable(true);
                a.setSilent(true);
                a.setTamed(true);
                if (a instanceof Llama l) {
                    l.setCarryingChest(true);
                    l.getInventory().setDecor(new org.bukkit.inventory.ItemStack(org.bukkit.Material.BROWN_CARPET));
                } else if (a instanceof Mule m) {
                    m.setCarryingChest(true);
                }
            }));
        }
        center.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, at.clone().add(0, 1, 0), 12, 0.5, 0.8, 0.5, 0);
        return true;
    }

    @Override
    public Component title() {
        return Text.mm(p.name());
    }

    @Override
    public Component status() {
        return Messages.get("adventure.event.status.merchant", Text.ph("minutes", Math.max(1, secondsLeft(System.currentTimeMillis()) / 60)));
    }

    @Override
    public void tick(long now) {
        if (npc == null || !npc.isValid()) {
            finish(false, null);
            return;
        }
        // turn toward the nearest player in conversation range
        Player near = null;
        double best = 36;
        for (Player pl : npc.getWorld().getNearbyPlayers(npc.getLocation(), 6)) {
            double d = pl.getLocation().distanceSquared(npc.getLocation());
            if (d < best) {
                best = d;
                near = pl;
            }
        }
        if (near != null) {
            Location l = npc.getLocation();
            double dx = near.getX() - l.getX(), dz = near.getZ() - l.getZ();
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            npc.setRotation(yaw, 0);
            npc.setBodyYaw(yaw);
        }
        if (secondsLeft(now) == 60) say(48, "adventure.event.merchant.leaving_soon", Text.ph("name", Text.mm(p.name())));
    }

    @Override
    public boolean onInteract(Player pl, Entity e, long now) {
        if (!e.equals(hitbox) && !e.equals(npc) && !e.equals(animal)) return false;
        PlayerSession s = adv.session(pl);
        if (s == null) return true;
        Long last = lastLine.get(pl.getUniqueId());
        if (!p.lines().isEmpty() && (last == null || now - last > 20_000)) {
            lastLine.put(pl.getUniqueId(), now);
            String line = p.lines().get(ThreadLocalRandom.current().nextInt(p.lines().size()));
            Messages.send(pl, "adventure.event.merchant.says", Text.ph("name", Text.mm(p.name())), Text.ph("line", Text.mm(line)));
        }
        // meeting is logged for the journal; the secret achievement counts trades (AdventureListener, SHOP_BUY)
        adv.data(s).merchants.add(p.id());
        pl.playSound(Sound.sound(org.bukkit.Sound.ENTITY_WANDERING_TRADER_YES, Sound.Source.NEUTRAL, 0.8f, 1f));
        adv.find(ShopService.class).ifPresent(shop -> {
            if (shop.open(pl, p.shop())) viewers.add(pl.getUniqueId());
        });
        return true;
    }

    @Override
    protected void onCleanup() {
        if (plate != null) plate.remove();
        plate = null;
        for (UUID id : viewers) {
            Player pl = Bukkit.getPlayer(id);
            if (pl == null) continue;
            var top = pl.getOpenInventory().getTopInventory();
            if (top.getHolder(false) != null && top.getHolder(false).getClass().getSimpleName().equals("ShopMenu")) {
                pl.closeInventory();
                Messages.send(pl, "adventure.event.merchant.left", Text.ph("name", Text.mm(p.name())));
            }
        }
        viewers.clear();
    }
}
