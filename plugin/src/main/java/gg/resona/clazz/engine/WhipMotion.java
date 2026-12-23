package gg.resona.clazz.engine;

import gg.resona.clazz.skill.Fx;
import gg.resona.item.HeldWeapon;
import gg.resona.item.render.ItemStacks;
import gg.resona.profile.PlayerSession;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.UseCooldown;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Lets a held whip lash out: the coiled thong is thrown back, rolls forward, cracks at full reach and is drawn in
 * again, seven poses (docs/ART.md "채찍 휘두르기").
 *
 * <p>The wielder's client plays the poses itself off a short item cooldown in the whips' own cooldown group
 * ({@code minecraft:cooldown} in the item definition), so the inventory is never touched. Cooldowns of others are not
 * known to a client: viewers get the pose by equipment packet ({@code custom_model_data} string {@code strike_<n>}).
 * Main thread only.
 */
final class WhipMotion {

    /** Poses in the pack ({@code strike_fp} / {@code strike_tp}) and the length of a plain strike in ticks. */
    static final int POSES = 7;
    /** Share of the strike after which the whip is at full reach; the pack's pose thresholds use the same one. */
    private static final double REACH = 2 / 7.0;
    /** Poses sent to viewers, by tick; the rest would only add packets. */
    private static final int[] SENT = {0, 3, 4, 6};
    private static final double[] SENT_AT = {0, REACH, 0.5, 0.8};

    private record Strike(int number, int start, int ticks) {
    }

    private final FxPlayer fx;
    /** Each wielder's latest strike: a newer one replaces the older one's remaining poses. */
    private final Map<Player, Strike> strikes = new WeakHashMap<>();

    WhipMotion(FxPlayer fx) {
        this.fx = fx;
    }

    /** How long the whip is on its way for a drawing: a cord drawn slower is lashed slower, a line that holds on longer. */
    static int ticks(Fx.Book b) {
        if (b.name().startsWith("lash")) return POSES * b.hold();
        return b.name().equals("chain") ? 10 : POSES;
    }

    /** Ticks from now until the whip's tip arrives, 0 when it is not on its way out: hits flash when it lands. */
    int landing(Player p) {
        Strike k = strikes.get(p);
        return k == null ? 0 : Math.max(0, k.start + reach(k.ticks) - Bukkit.getCurrentTick());
    }

    static int reach(int ticks) {
        return (int) Math.round(ticks * REACH);
    }

    /** Plays a strike of {@code ticks} when {@code s} holds a whip; does nothing for other weapons. */
    void strike(PlayerSession s, int ticks) {
        if (s == null) return;
        Player p = s.player();
        ItemStack held = HeldWeapon.stack(s);
        if (!isWhip(held)) return;
        Strike last = strikes.get(p);
        int now = Bukkit.getCurrentTick();
        if (last != null && last.start == now) return;            // one cast, one lash
        p.setCooldown(ItemStacks.WHIP_GROUP, ticks);
        int number = last == null ? 1 : last.number + 1;
        strikes.put(p, new Strike(number, now, ticks));
        UUID world = p.getWorld().getUID();
        for (int i = 0; i < SENT.length; i++) {
            int pose = SENT[i];
            if (pose == 0) show(s, 0);
            else fx.later((int) Math.round(ticks * SENT_AT[i]), () -> {
                if (current(p, number, world)) show(s, pose);
            });
        }
        fx.later(ticks, () -> {
            if (!current(p, number, world)) return;
            ItemStack real = HeldWeapon.stack(s);
            for (Player v : p.getTrackedBy()) v.sendEquipmentChange(p, EquipmentSlot.HAND, real == null ? ItemStack.empty() : real);
        });
    }

    private boolean current(Player p, int number, UUID world) {
        return p.isOnline() && !p.isDead() && p.getWorld().getUID().equals(world)
                && strikes.get(p) != null && strikes.get(p).number == number;
    }

    private void show(PlayerSession s, int pose) {
        Player p = s.player();
        ItemStack held = HeldWeapon.stack(s);
        if (!isWhip(held) || p.getTrackedBy().isEmpty()) return;
        ItemStack posed = held.clone();
        posed.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addString("strike_" + pose).build());
        for (Player v : p.getTrackedBy()) v.sendEquipmentChange(p, EquipmentSlot.HAND, posed);
    }

    private static boolean isWhip(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        UseCooldown c = stack.getData(DataComponentTypes.USE_COOLDOWN);
        return c != null && ItemStacks.WHIP_GROUP.equals(c.cooldownGroup());
    }
}
