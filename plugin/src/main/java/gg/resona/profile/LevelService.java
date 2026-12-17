package gg.resona.profile;

import gg.resona.ResonaPlugin;
import gg.resona.core.balance.Balance;
import gg.resona.core.event.Activity;
import gg.resona.core.event.LevelUpEvent;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.stat.Stat;
import gg.resona.stat.StatService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

import java.time.Duration;

/**
 * Character experience, levels and paragon levels. All XP gains go through {@link #grant} so bonus
 * stats, events and HUD updates stay consistent.
 */
public final class LevelService {

    public enum Source { MOB, QUEST, DUNGEON, PROFESSION, EVENT, ADMIN }

    private final ResonaPlugin plugin;
    private final StatService stats;

    public LevelService(ResonaPlugin plugin, StatService stats) {
        this.plugin = plugin;
        this.stats = stats;
    }

    /**
     * Adds XP after applying the character's XP_BONUS stat (except ADMIN source).
     * @return the XP actually granted
     */
    public long grant(PlayerSession s, long baseAmount, Source source) {
        if (!s.hasCharacter() || baseAmount <= 0) return 0;
        double mult = source == Source.ADMIN ? 1 : 1 + s.stat(Stat.XP_BONUS);
        long amount = Math.max(1, Math.round(baseAmount * mult));
        CharacterRecord c = s.character();
        if (c.level() < Balance.MAX_LEVEL) {
            long xp = c.xp() + amount;
            int level = c.level();
            int start = level;
            while (level < Balance.MAX_LEVEL && xp >= Balance.xpToNext(level)) {
                xp -= Balance.xpToNext(level);
                level++;
            }
            if (level >= Balance.MAX_LEVEL) {
                // Overflow at cap flows into paragon.
                c.level(Balance.MAX_LEVEL);
                c.xp(0);
                if (level > start) onLevelUp(s, start, level);
                addParagon(s, xp);
            } else {
                c.level(level);
                c.xp(xp);
                if (level > start) onLevelUp(s, start, level);
            }
        } else {
            addParagon(s, amount);
        }
        return amount;
    }

    private void addParagon(PlayerSession s, long amount) {
        if (amount <= 0) return;
        CharacterRecord c = s.character();
        long xp = c.paragonXp() + amount;
        int p = c.paragon();
        int start = p;
        while (xp >= Balance.paragonXpToNext(p)) {
            xp -= Balance.paragonXpToNext(p);
            p++;
        }
        c.paragon(p);
        c.paragonXp(xp);
        if (p > start) {
            Player player = s.player();
            new LevelUpEvent(s, start, p, true).callEvent();
            RpgActivityEvent.fire(player, Activity.PARAGON_UP, "paragon", p);
            player.showTitle(Title.title(Messages.get("core.paragon_up_title", Text.ph("level", p)),
                    Messages.get("core.paragon_up_subtitle"),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(600))));
            player.playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.PLAYER, 0.8f, 1.3f));
        }
    }

    private void onLevelUp(PlayerSession s, int from, int to) {
        AttributePoints ap = s.character().get(ProfileService.ATTRIBUTES);
        ap.unspent += (to - from) * Balance.STAT_POINTS_PER_LEVEL;
        stats.recompute(s);
        s.setHealth(s.maxHealth());
        s.setMana(s.maxMana());
        Player p = s.player();
        p.showTitle(Title.title(Messages.get("core.level_up_title", Text.ph("level", to)),
                Messages.get("core.level_up_subtitle", Text.ph("points", (to - from) * Balance.STAT_POINTS_PER_LEVEL)),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(600))));
        p.playSound(Sound.sound(org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, Sound.Source.PLAYER, 0.8f, 1.0f));
        p.getWorld().spawnParticle(org.bukkit.Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.4);
        new LevelUpEvent(s, from, to, false).callEvent();
        RpgActivityEvent.fire(p, Activity.LEVEL_UP, s.classId() == null ? "none" : s.classId(), to);
    }

    /** Progress 0..1 toward the next level (or paragon level at cap). */
    public static double progress(CharacterRecord c) {
        if (c.level() >= Balance.MAX_LEVEL) return (double) c.paragonXp() / Balance.paragonXpToNext(c.paragon());
        return (double) c.xp() / Balance.xpToNext(c.level());
    }

    /** Applies a death penalty: lose a fraction of current-level XP, never a level. */
    public void deathPenalty(PlayerSession s, double fraction) {
        CharacterRecord c = s.character();
        if (c.level() >= Balance.MAX_LEVEL) {
            c.paragonXp(Math.max(0, c.paragonXp() - Math.round(Balance.paragonXpToNext(c.paragon()) * fraction)));
        } else {
            c.xp(Math.max(0, c.xp() - Math.round(Balance.xpToNext(c.level()) * fraction)));
        }
    }

    /** Admin/testing: sets level directly, granting the corresponding stat points. */
    public void setLevel(PlayerSession s, int level) {
        int target = Math.clamp(level, 1, Balance.MAX_LEVEL);
        int from = s.level();
        CharacterRecord c = s.character();
        c.level(target);
        c.xp(0);
        AttributePoints ap = c.get(ProfileService.ATTRIBUTES);
        int expectedTotal = (target - 1) * Balance.STAT_POINTS_PER_LEVEL;
        ap.unspent = Math.max(0, expectedTotal - ap.allocated());
        stats.recompute(s);
        if (target > from) new LevelUpEvent(s, from, target, false).callEvent();
    }
}
