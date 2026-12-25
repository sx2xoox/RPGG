package gg.resona.item.guard;

import gg.resona.ResonaPlugin;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Palette;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.ConsumeSpec;
import gg.resona.item.model.ItemDef;
import gg.resona.item.render.ItemStacks;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Potion use. Items carry the vanilla {@code consumable} (drink animation) and {@code use_cooldown} (cooldown
 * sweep) components; this listener validates level, the server-side cooldown and whether anything would be
 * restored, then heals through {@link PlayerSession}. Cancelled uses do not consume the item.
 */
public final class ConsumableListener implements Listener {

    private static final PlayerSession.Attachment<Cooldowns> COOLDOWNS =
            new PlayerSession.Attachment<>("item.consume_cooldowns", Cooldowns.class);

    static final class Cooldowns {
        final Map<String, Long> readyAt = new HashMap<>();
    }

    private final ResonaPlugin plugin;
    private final ItemService items;

    public ConsumableListener(ResonaPlugin plugin, ItemService items) {
        this.plugin = plugin;
        this.items = items;
    }

    /** Refuses at the start of the drink so the animation does not play for a use that would be cancelled. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onStartUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getItem() == null || e.useItemInHand() == Event.Result.DENY) return;
        Optional<RpgItemView> ov = items.read(e.getItem());
        if (ov.isEmpty() || ov.get().def().consume() == null) return;
        Refusal r = refusal(e.getPlayer(), ov.get().def(), ov.get().def().consume());
        if (r != null) {
            e.setUseItemInHand(Event.Result.DENY);
            deny(e.getPlayer(), r.key(), r.resolvers());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        Optional<RpgItemView> ov = items.read(e.getItem());
        if (ov.isEmpty()) {
            if (items.isCustom(e.getItem())) e.setCancelled(true);
            return;
        }
        ItemDef def = ov.get().def();
        ConsumeSpec c = def.consume();
        if (c == null) {
            e.setCancelled(true);
            return;
        }
        Player p = e.getPlayer();
        Refusal r = refusal(p, def, c);
        if (r != null) {
            e.setCancelled(true);
            if (r.key() != null) deny(p, r.key(), r.resolvers());
            return;
        }
        PlayerSession s = plugin.sessions().active(p);
        double heal = c.restoresHealth() ? c.healthFlat() + c.healthPercent() * s.maxHealth() : 0;
        double mana = c.restoresMana() ? c.manaFlat() + c.manaPercent() * s.maxMana() : 0;
        if (heal > 0) s.setHealth(s.health() + heal);
        if (mana > 0) s.setMana(s.mana() + mana);
        long now = System.currentTimeMillis();
        s.attachment(COOLDOWNS, Cooldowns::new).readyAt.put(c.group(), now + Math.round(c.cooldownSeconds() * 1000));
        p.setCooldown(ItemStacks.cooldownGroup(c), (int) Math.ceil(c.cooldownSeconds() * 20));
        Color color = Color.fromRGB((heal > 0 ? Palette.HP : Palette.MP).value());
        p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1.0, 0), 14, 0.35, 0.5, 0.35, 0,
                new Particle.DustOptions(color, 1.0f));
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.PLAYER, 0.6f, heal > 0 ? 1.4f : 1.8f));
    }

    private record Refusal(String key, TagResolver... resolvers) {
    }

    /** Why the potion cannot be used now, or null if it can. A null key refuses silently. */
    private Refusal refusal(Player p, ItemDef def, ConsumeSpec c) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isDead()) return new Refusal(null);
        String ban = items.potionBan(p);
        if (ban != null) return new Refusal(ban);
        if (s.level() < def.baseRequiredLevel()) {
            return new Refusal("item.msg.deny_level", Text.ph("level", def.baseRequiredLevel()));
        }
        Cooldowns cd = s.attachment(COOLDOWNS, Cooldowns::new);
        long now = System.currentTimeMillis();
        Long ready = cd.readyAt.get(c.group());
        if (ready != null && now < ready) {
            return new Refusal("item.msg.potion_cooldown", Text.ph("seconds", Formats.decimal((ready - now) / 1000.0)));
        }
        boolean healUseful = c.restoresHealth() && s.health() < s.maxHealth() - 0.5;
        boolean manaUseful = c.restoresMana() && s.mana() < s.maxMana() - 0.5;
        if (!healUseful && !manaUseful) {
            return new Refusal(c.restoresHealth() ? "item.msg.potion_full_health" : "item.msg.potion_full_mana");
        }
        return null;
    }

    private void deny(Player p, String key, TagResolver... r) {
        if (key == null) return;
        p.sendActionBar(Messages.get(key, r));
        p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_VILLAGER_NO, Sound.Source.PLAYER, 0.4f, 1.3f));
    }
}
