package gg.resona.hud.runtime;

import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.hud.layout.NumberText;
import gg.resona.item.ItemService;
import gg.resona.item.RpgItemView;
import gg.resona.item.model.Rarity;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/**
 * Pickup notifications: "+ 희귀 롱소드" for gear (rarity word and name in the rarity colour), "+ 메아리 가죽 ×5" for
 * stackables (repeated pickups of the same item within {@code toasts.loot-merge-ms} update one notification), and
 * "+120 골드" for currency picked up from loot.
 */
public final class LootToasts implements Listener {

    private final HudRuntime runtime;

    public LootToasts(HudRuntime runtime) {
        this.runtime = runtime;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!runtime.config().lootToasts || !(e.getEntity() instanceof Player p)) return;
        ItemService items = runtime.items();
        if (items == null) return;
        ItemStack stack = e.getItem().getItemStack();
        int amount = stack.getAmount() - e.getRemaining();
        if (amount <= 0) return;
        Optional<RpgItemView> read = items.read(stack);
        if (read.isEmpty()) return;
        RpgItemView view = read.get();
        Rarity rarity = view.rarity();
        Component name = Component.text(Text.plain(stack.effectiveName()), rarity.color());
        Toast t;
        if (view.isGear()) {
            Component word = Messages.get(rarity.langKey()).color(rarity.color());
            t = Toast.of(Toast.Kind.LOOT, Messages.get("hud.toast.loot_gear", Text.ph("rarity", word), Text.ph("name", name)))
                    .withPriority(priority(rarity));
        } else {
            String key = "loot:" + view.defId();
            long total = runtime.tally(p, key, amount);
            Component text = total > 1
                    ? Messages.get("hud.toast.loot_stack", Text.ph("name", name), Text.ph("amount", NumberText.grouped(total)))
                    : Messages.get("hud.toast.loot", Text.ph("name", name));
            t = Toast.of(Toast.Kind.LOOT, text).withKey(key).withPriority(priority(rarity));
        }
        runtime.notify(p, t);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCurrency(RpgActivityEvent e) {
        if (!runtime.config().currencyToasts || e.activity() != Activity.CURRENCY_EARN) return;
        if (!"loot".equals(e.context("reason", ""))) return;
        Player p = e.player();
        if (p == null || e.amount() <= 0) return;
        String id = e.key();
        String key = "currency:" + id;
        long total = runtime.tally(p, key, e.amount());
        Component currency = Messages.has("currency." + id) ? Messages.get("currency." + id) : Component.text(id);
        String icon = "icon.currency." + id;
        Toast t = Toast.of(Toast.Kind.LOOT, Messages.get("hud.toast.currency", Text.ph("amount", NumberText.grouped(total)),
                        Text.ph("currency", currency)))
                .withKey(key).withPriority(Toast.Priority.LOW);
        if (Glyphs.has(icon)) t = t.withIcon(icon);
        runtime.notify(p, t);
    }

    static Toast.Priority priority(Rarity r) {
        return switch (r) {
            case COMMON, UNCOMMON -> Toast.Priority.LOW;
            case RARE -> Toast.Priority.NORMAL;
            case EPIC -> Toast.Priority.HIGH;
            case LEGENDARY, MYTHIC -> Toast.Priority.CRITICAL;
        };
    }
}
