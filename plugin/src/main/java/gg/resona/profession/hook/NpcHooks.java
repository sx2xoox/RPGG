package gg.resona.profession.hook;

import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.npc.DialogueService;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.hook.NpcContext;
import gg.resona.profession.ProfessionService;
import gg.resona.profession.menu.Ui;
import gg.resona.profession.model.Profession;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * NPC integration: {@code open: profession} (overview) or {@code open: profession, profession: smithing} (crafting at
 * the NPC), and the condition {@code custom: {type: profession, id: mining, min: 10}}.
 */
public final class NpcHooks {

    private NpcHooks() {
    }

    public static void register(DialogueService dialogue, ProfessionService service) {
        dialogue.registerAction("profession", new ActionHook() {
            @Override
            public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                String raw = args.get("profession");
                if (raw == null || raw.isBlank()) return service.openOverview(player, back);
                Profession p = Profession.parse(raw);
                if (p == null) return false;
                if (p.crafting()) return service.openCrafting(player, p, player.getLocation(), back);
                return service.openMastery(player, p, back);
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                String raw = args.get("profession");
                if (raw == null || raw.isBlank()) return null;
                return Profession.parse(raw) == null ? "unknown profession '" + raw + "'" : null;
            }
        });
        dialogue.registerCondition("profession", new ConditionProvider() {
            @Override
            public boolean test(PlayerSession session, Map<String, String> args) {
                Profession p = Profession.parse(args.get("id"));
                if (p == null || !session.hasCharacter()) return false;
                return service.level(session, p) >= min(args);
            }

            @Override
            public @Nullable Component describe(Map<String, String> args) {
                Profession p = Profession.parse(args.get("id"));
                if (p == null) return null;
                return Messages.get("profession.condition", Text.ph("profession", Ui.profession(p)), Text.ph("level", min(args)));
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                if (Profession.parse(args.get("id")) == null) return "profession condition needs id: <profession>";
                try {
                    int m = Integer.parseInt(args.getOrDefault("min", "1").trim());
                    return m < 1 || m > 100 ? "min must be 1..100" : null;
                } catch (NumberFormatException e) {
                    return "min must be a number";
                }
            }
        });
    }

    public static void unregister(DialogueService dialogue) {
        dialogue.unregisterAction("profession");
        dialogue.unregisterCondition("profession");
    }

    private static int min(Map<String, String> args) {
        try {
            return Integer.parseInt(args.getOrDefault("min", "1").trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
