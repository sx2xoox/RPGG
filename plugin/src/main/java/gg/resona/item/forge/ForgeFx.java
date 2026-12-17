package gg.resona.item.forge;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

import java.time.Duration;

/** Forge sounds, particles and titles. Effects are sent to the acting player (milestones are seen nearby). */
public final class ForgeFx {
    private ForgeFx() {
    }

    /** Enhancement levels whose success is shown to nearby players too. */
    static final int PUBLIC_FROM = 12;

    private static void sound(Player p, org.bukkit.Sound s, float volume, float pitch) {
        p.playSound(Sound.sound(s, Sound.Source.MASTER, volume, pitch));
    }

    private static Location chest(Player p) {
        return p.getLocation().add(0, 1.1, 0);
    }

    /** Hammer blow {@code step} (0-based) of the enhancement build-up. */
    static void enhanceStep(Player p, int step) {
        sound(p, org.bukkit.Sound.BLOCK_ANVIL_USE, 0.55f, 0.75f + 0.15f * step);
        p.spawnParticle(Particle.CRIT, chest(p), 6 + 3 * step, 0.3, 0.3, 0.3, 0.15);
    }

    static void enhanceResult(Player p, EnhanceRules.Outcome outcome, String itemName) {
        Component name = Component.text(itemName);
        switch (outcome.result()) {
            case SUCCESS -> {
                int lv = outcome.level();
                sound(p, org.bukkit.Sound.BLOCK_ANVIL_USE, 0.7f, 1.6f);
                sound(p, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f);
                if (lv >= 10) sound(p, org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.1f);
                else sound(p, org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
                Location at = chest(p);
                if (lv >= PUBLIC_FROM) {
                    p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, at, 60, 0.4, 0.7, 0.4, 0.35);
                    p.getWorld().spawnParticle(Particle.END_ROD, at, 24, 0.5, 0.8, 0.5, 0.05);
                } else {
                    p.spawnParticle(Particle.ENCHANTED_HIT, at, 30, 0.4, 0.5, 0.4, 0.25);
                    p.spawnParticle(Particle.END_ROD, at, 10, 0.35, 0.5, 0.35, 0.03);
                }
                title(p, Messages.get("item.forge.fx.enhance_success_title", Text.ph("level", lv)),
                        Messages.get("item.forge.fx.enhance_success_sub", Text.ph("level", lv), Text.ph("name", name)));
            }
            case FAIL_KEEP -> {
                sound(p, org.bukkit.Sound.BLOCK_ANVIL_LAND, 0.6f, 0.7f);
                p.spawnParticle(Particle.SMOKE, chest(p), 16, 0.3, 0.4, 0.3, 0.02);
                title(p, Messages.get("item.forge.fx.enhance_fail_title"),
                        Messages.get("item.forge.fx.enhance_keep_sub", Text.ph("level", outcome.level()), Text.ph("name", name)));
            }
            case FAIL_PROTECTED -> {
                sound(p, org.bukkit.Sound.BLOCK_ANVIL_LAND, 0.6f, 0.7f);
                sound(p, org.bukkit.Sound.BLOCK_BEACON_DEACTIVATE, 0.7f, 1.3f);
                p.spawnParticle(Particle.SMOKE, chest(p), 16, 0.3, 0.4, 0.3, 0.02);
                p.spawnParticle(Particle.WAX_ON, chest(p), 12, 0.35, 0.45, 0.35, 0.5);
                title(p, Messages.get("item.forge.fx.enhance_fail_title"),
                        Messages.get("item.forge.fx.enhance_protected_sub", Text.ph("level", outcome.level()), Text.ph("name", name)));
            }
            case FAIL_DROP -> {
                sound(p, org.bukkit.Sound.ENTITY_ITEM_BREAK, 0.9f, 0.8f);
                sound(p, org.bukkit.Sound.BLOCK_ANVIL_DESTROY, 0.5f, 0.9f);
                p.spawnParticle(Particle.LARGE_SMOKE, chest(p), 14, 0.3, 0.4, 0.3, 0.02);
                title(p, Messages.get("item.forge.fx.enhance_fail_title"),
                        Messages.get("item.forge.fx.enhance_drop_sub", Text.ph("level", outcome.level()), Text.ph("name", name)));
            }
        }
    }

    /** Short confirmation of a completed forge action (socket, gem, reforge, salvage, lock). */
    static void done(Player p) {
        sound(p, org.bukkit.Sound.BLOCK_SMITHING_TABLE_USE, 0.6f, 1.2f);
        sound(p, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.3f);
        p.spawnParticle(Particle.ENCHANTED_HIT, chest(p), 12, 0.3, 0.4, 0.3, 0.15);
    }

    static void gemCombine(Player p, boolean anySuccess) {
        if (anySuccess) {
            sound(p, org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_PLACE, 0.9f, 1.2f);
            sound(p, org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.5f);
            p.spawnParticle(Particle.WAX_ON, chest(p), 18, 0.35, 0.4, 0.35, 0.6);
        } else {
            sound(p, org.bukkit.Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.9f, 0.8f);
            p.spawnParticle(Particle.SMOKE, chest(p), 12, 0.3, 0.4, 0.3, 0.02);
        }
    }

    static void salvage(Player p) {
        sound(p, org.bukkit.Sound.BLOCK_GRINDSTONE_USE, 0.8f, 0.9f);
        sound(p, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_BREAK, 0.7f, 1.2f);
        p.spawnParticle(Particle.CRIT, chest(p), 20, 0.35, 0.4, 0.35, 0.2);
    }

    public static void deny(Player p) {
        sound(p, org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.6f);
    }

    public static void toggle(Player p) {
        sound(p, org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5f, 1.6f);
    }

    private static void title(Player p, Component main, Component sub) {
        p.showTitle(Title.title(main, sub, Title.Times.times(Duration.ofMillis(120), Duration.ofMillis(1700), Duration.ofMillis(450))));
    }
}
