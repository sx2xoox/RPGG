package gg.resona.social.common;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.regex.Pattern;

/** Online player lookup by name for player commands (no selectors). */
public final class Names {

    public static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private Names() {
    }

    /** Exact (case-insensitive) online player, hidden-from-sender players excluded. */
    public static Player online(String name, Player viewer) {
        if (name == null || !VALID.matcher(name).matches()) return null;
        Player p = Bukkit.getPlayerExact(name);
        if (p == null) return null;
        if (viewer != null && !viewer.canSee(p)) return null;
        return p;
    }

    /** Suggests online player names the sender can see, excluding the sender. */
    public static SuggestionProvider<CommandSourceStack> onlinePlayers() {
        return (ctx, b) -> {
            String rem = b.getRemainingLowerCase();
            Player self = ctx.getSource().getSender() instanceof Player p ? p : null;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.equals(self) || (self != null && !self.canSee(p))) continue;
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(rem)) b.suggest(p.getName());
            }
            return b.buildFuture();
        };
    }
}
