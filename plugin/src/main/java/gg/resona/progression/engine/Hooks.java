package gg.resona.progression.engine;

import gg.resona.core.action.ActionRegistry;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.economy.ShopService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.ConditionProvider;
import gg.resona.npc.hook.NpcContext;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Progression;
import gg.resona.progression.achievement.AchievementCategory;
import gg.resona.progression.achievement.AchievementDef;
import gg.resona.progression.reputation.FactionDef;
import gg.resona.progression.season.SeasonDef;
import gg.resona.progression.title.TitleDef;
import gg.resona.progression.ui.AchievementMenu;
import gg.resona.progression.ui.CodexMenu;
import gg.resona.progression.ui.ConstellationMenu;
import gg.resona.progression.ui.ReputationMenu;
import gg.resona.progression.ui.SeasonMenu;
import gg.resona.progression.ui.TitleMenu;
import gg.resona.quest.QuestService;
import gg.resona.quest.api.ReputationHook;
import gg.resona.quest.api.TitleHook;
import gg.resona.social.ChatService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registers the progression module with the others: quest reputation and title hooks, shop reputation gates, chat
 * titles, dialogue conditions ({@code reputation}, {@code achievement}, {@code title}, {@code codex}, {@code season},
 * {@code paragon}) and actions ({@code reputation_shop}, {@code codex}, {@code constellation} ...), and
 * {@code ActionRegistry} prefixes. Content checks read the freshly parsed registries, so they are correct even when the
 * other module validates before this one.
 */
public final class Hooks {

    /** Parsed content registries of this module. */
    public record Registries(ContentRegistry<FactionDef> factions, ContentRegistry<TitleDef> titles,
                             ContentRegistry<AchievementDef> achievements, ContentRegistry<?> codex,
                             ContentRegistry<SeasonDef> seasons) {
    }

    private static final List<String> CONDITIONS = List.of("reputation", "achievement", "title", "codex", "season", "paragon");
    private static final List<String> ACTIONS = List.of("reputation_shop", "codex", "constellation", "achievements", "titles", "reputation", "season");

    private final Progression pg;
    private final Registries reg;
    private @Nullable DialogueService dialogue;
    private @Nullable QuestService quests;
    private @Nullable ShopService shops;
    private @Nullable ChatService chat;
    private boolean actionsRegistered;

    public Hooks(Progression pg, Registries reg) {
        this.pg = pg;
        this.reg = reg;
    }

    public void register() {
        var services = pg.ctx().plugin.services();
        quests = services.find(QuestService.class).orElse(null);
        if (quests != null) {
            quests.setReputationHook(new ReputationHook() {
                @Override
                public void add(PlayerSession session, String faction, int amount, String reason) {
                    pg.reputation().add(session, faction, amount, reason, true);
                }

                @Override
                public boolean knows(String faction) {
                    return reg.factions().contains(faction);
                }
            });
            quests.setTitleHook(new TitleHook() {
                @Override
                public void grant(PlayerSession session, String titleId) {
                    pg.titles().grant(session, titleId);
                }

                @Override
                public boolean knows(String titleId) {
                    return reg.titles().contains(titleId);
                }
            });
        }
        shops = services.find(ShopService.class).orElse(null);
        if (shops != null) {
            shops.setReputationHook(new ShopService.ReputationHook() {
                @Override
                public boolean meets(PlayerSession session, String faction, int rank) {
                    return session.hasCharacter() && pg.reputation().rank(session, faction) >= rank;
                }

                @Override
                public Component factionName(String faction) {
                    FactionDef f = reg.factions().find(faction).orElse(null);
                    return Component.text(f == null ? faction : f.name());
                }
            });
        }
        chat = services.find(ChatService.class).orElse(null);
        pg.titles().bindChat(chat);
        dialogue = pg.ctx().dialogue;
        if (dialogue != null) registerDialogue(dialogue);
        registerActions();
    }

    public void unregister() {
        if (quests != null) {
            quests.setReputationHook(null);
            quests.setTitleHook(null);
        }
        if (shops != null) shops.setReputationHook(null);
        if (dialogue != null) {
            for (String c : CONDITIONS) dialogue.unregisterCondition(c);
            for (String a : ACTIONS) dialogue.unregisterAction(a);
        }
        if (actionsRegistered) {
            ActionRegistry ar = ActionRegistry.of(pg.ctx().plugin.services());
            for (String a : List.of("constellation", "codex", "achievements", "titles", "reputation", "season")) ar.unregister(a);
            actionsRegistered = false;
        }
    }

    // ------------------------------------------------------------------ opening menus

    /** Opens a progression menu by action name and argument. False when the player has no character or the target is unknown. */
    public boolean open(Player p, String what, @Nullable String arg, @Nullable Runnable back) {
        if (pg.ctx().session(p) == null) return false;
        String a = arg == null || arg.isEmpty() ? null : arg;
        switch (what) {
            case "constellation" -> {
                if (a != null && !pg.ctx().content().boardMap().containsKey(a)) return false;
                new ConstellationMenu(p, pg, a, back).open();
            }
            case "codex" -> {
                CodexMenu.Tab tab = CodexMenu.Tab.MONSTERS;
                if (a != null) {
                    try {
                        tab = CodexMenu.Tab.valueOf(a.toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        return false;
                    }
                }
                new CodexMenu(p, pg, tab, back).open();
            }
            case "achievements" -> {
                AchievementCategory c = a == null ? null : AchievementCategory.parse(a);
                if (a != null && c == null) return false;
                new AchievementMenu(p, pg, c, back).open();
            }
            case "titles" -> new TitleMenu(p, pg, back).open();
            case "reputation" -> {
                if (a != null && !pg.ctx().content().factionMap().containsKey(a)) return false;
                new ReputationMenu(p, pg, a, back).open();
            }
            case "season" -> new SeasonMenu(p, pg, back).open();
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean validArg(String what, String a, Registries reg) {
        if (a.isEmpty()) return true;
        return switch (what) {
            case "constellation" -> true; // boards are checked when the menu opens (no registry handle needed)
            case "codex" -> {
                try {
                    CodexMenu.Tab.valueOf(a.toUpperCase(Locale.ROOT));
                    yield true;
                } catch (IllegalArgumentException e) {
                    yield false;
                }
            }
            case "achievements" -> AchievementCategory.parse(a) != null;
            case "reputation" -> reg.factions().contains(a);
            default -> false;
        };
    }

    private void registerActions() {
        ActionRegistry ar = ActionRegistry.of(pg.ctx().plugin.services());
        Map<String, String> desc = Map.of(
                "constellation", "공명 성좌 창 열기 (constellation, constellation:<성좌 id>)",
                "codex", "도감 창 열기 (codex, codex:monsters|items|places|lore)",
                "achievements", "업적 창 열기 (achievements, achievements:<분류>)",
                "titles", "칭호 창 열기 (titles)",
                "reputation", "평판 창 열기 (reputation, reputation:<세력 id>)",
                "season", "시즌 기록 창 열기 (season)");
        for (Map.Entry<String, String> e : desc.entrySet()) {
            String what = e.getKey();
            ar.register(what, (ActionRegistry.BackHandler) (p, arg, back) -> open(p, what, arg, back), arg -> validArg(what, arg, reg), e.getValue());
        }
        actionsRegistered = true;
    }

    // ------------------------------------------------------------------ dialogue

    private void registerDialogue(DialogueService ds) {
        ds.registerAction("reputation_shop", new ActionHook() {
            @Override
            public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                return Hooks.this.open(player, "reputation", args.get("faction"), back);
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                String f = args.get("faction");
                if (f == null || f.isEmpty()) return "reputation_shop needs faction";
                return reg.factions().contains(f) ? null : "unknown faction '" + f + "'";
            }
        });
        for (String what : List.of("codex", "constellation", "achievements", "titles", "reputation", "season")) {
            ds.registerAction(what, new ActionHook() {
                @Override
                public boolean open(Player player, NpcContext context, Map<String, String> args, Runnable back) {
                    String arg = args.getOrDefault("id", args.getOrDefault("value", null));
                    return Hooks.this.open(player, what, arg, back);
                }

                @Override
                public @Nullable String validate(Map<String, String> args) {
                    String arg = args.getOrDefault("id", args.getOrDefault("value", ""));
                    return validArg(what, arg, reg) ? null : "unknown target '" + arg + "' for " + what;
                }
            });
        }

        ds.registerCondition("reputation", new ConditionProvider() {
            @Override
            public boolean test(PlayerSession s, Map<String, String> args) {
                return s.hasCharacter() && pg.reputation().rank(s, args.get("faction")) >= rank(args);
            }

            @Override
            public Component describe(Map<String, String> args) {
                FactionDef f = reg.factions().find(args.get("faction")).orElse(null);
                if (f == null) return null;
                return Messages.get("progression.condition.reputation", Text.ph("faction", f.name()), Text.ph("rank", f.rankName(rank(args))));
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                FactionDef f = reg.factions().find(args.get("faction")).orElse(null);
                if (f == null) return "unknown faction '" + args.get("faction") + "'";
                int r = rank(args);
                return r < 0 || r > f.table().ranks() ? "rank must be 0.." + f.table().ranks() : null;
            }

            private int rank(Map<String, String> args) {
                return parseInt(args.getOrDefault("min", args.getOrDefault("rank", "1")), -1);
            }
        });
        ds.registerCondition("achievement", new ConditionProvider() {
            @Override
            public boolean test(PlayerSession s, Map<String, String> args) {
                AchievementDef d = pg.achievements().def(id(args));
                return d != null && s.hasCharacter() && pg.achievements().tier(s, d) >= tier(args, d);
            }

            @Override
            public Component describe(Map<String, String> args) {
                AchievementDef d = reg.achievements().find(id(args)).orElse(null);
                return d == null ? null : Messages.get("progression.condition.achievement", Text.ph("name", Text.mm(d.name())));
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                AchievementDef d = reg.achievements().find(id(args)).orElse(null);
                if (d == null) return "unknown achievement '" + id(args) + "'";
                int t = tier(args, d);
                return t < 1 || t > d.tiers().size() ? "tier must be 1.." + d.tiers().size() : null;
            }

            private String id(Map<String, String> args) {
                return args.getOrDefault("id", args.get("value"));
            }

            private int tier(Map<String, String> args, AchievementDef d) {
                return parseInt(args.get("tier"), 1);
            }
        });
        ds.registerCondition("title", new ConditionProvider() {
            @Override
            public boolean test(PlayerSession s, Map<String, String> args) {
                return s.hasCharacter() && pg.titles().owns(s, id(args));
            }

            @Override
            public Component describe(Map<String, String> args) {
                TitleDef d = reg.titles().find(id(args)).orElse(null);
                return d == null ? null : Messages.get("progression.condition.title", Text.ph("title", Text.mm(d.name())));
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                return reg.titles().contains(id(args)) ? null : "unknown title '" + id(args) + "'";
            }

            private String id(Map<String, String> args) {
                return args.getOrDefault("id", args.get("value"));
            }
        });
        ds.registerCondition("codex", new ConditionProvider() {
            @Override
            public boolean test(PlayerSession s, Map<String, String> args) {
                if (!s.hasCharacter()) return false;
                String lore = args.getOrDefault("lore", args.get("value"));
                if (lore != null) return pg.codex().loreUnlocked(s, lore);
                String mob = args.get("mob");
                if (mob != null && pg.ctx().mobs != null) {
                    var def = pg.ctx().mobs.def(mob).orElse(null);
                    return def != null && pg.codex().tier(s, def) >= parseInt(args.get("min"), 1);
                }
                return false;
            }

            @Override
            public Component describe(Map<String, String> args) {
                String mob = args.get("mob");
                if (mob != null && pg.ctx().mobs != null) {
                    var def = pg.ctx().mobs.def(mob).orElse(null);
                    if (def != null) return Messages.get("progression.condition.codex_mob", Text.ph("mob", def.name()), Text.ph("tier", parseInt(args.get("min"), 1)));
                }
                return Messages.get("progression.condition.codex_lore");
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                String lore = args.getOrDefault("lore", args.get("value"));
                if (lore != null) {
                    Object entry = reg.codex().find(lore).orElse(null);
                    return entry instanceof gg.resona.progression.codex.CodexEntry ce && ce.lore() != null ? null : "unknown lore '" + lore + "'";
                }
                String mob = args.get("mob");
                if (mob == null) return "codex condition needs lore or mob";
                if (pg.ctx().mobs != null && pg.ctx().mobs.def(mob).isEmpty()) return "unknown mob '" + mob + "'";
                int min = parseInt(args.get("min"), 1);
                return min < 1 || min > 4 ? "min must be 1..4" : null;
            }
        });
        ds.registerCondition("season", new ConditionProvider() {
            @Override
            public boolean test(PlayerSession s, Map<String, String> args) {
                if (!s.hasCharacter()) return false;
                SeasonDef d = pg.seasons().active();
                if (d == null) return false;
                String id = args.get("id");
                if (id != null && !id.equals(d.id())) return false;
                return pg.seasons().tier(s) >= parseInt(args.getOrDefault("tier", args.get("value")), 0);
            }

            @Override
            public Component describe(Map<String, String> args) {
                int tier = parseInt(args.getOrDefault("tier", args.get("value")), 0);
                return tier > 0 ? Messages.get("progression.condition.season_tier", Text.ph("tier", tier)) : Messages.get("progression.condition.season");
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                String id = args.get("id");
                if (id != null && !reg.seasons().contains(id)) return "unknown season '" + id + "'";
                return parseInt(args.getOrDefault("tier", args.getOrDefault("value", "0")), -1) < 0 ? "tier must be a number" : null;
            }
        });
        ds.registerCondition("paragon", new ConditionProvider() {
            @Override
            public boolean test(PlayerSession s, Map<String, String> args) {
                return s.hasCharacter() && pg.paragon().paragon(s) >= min(args);
            }

            @Override
            public Component describe(Map<String, String> args) {
                return Messages.get("progression.condition.paragon", Text.ph("level", min(args)));
            }

            @Override
            public @Nullable String validate(Map<String, String> args) {
                return min(args) < 0 ? "paragon needs min (number)" : null;
            }

            private int min(Map<String, String> args) {
                return parseInt(args.getOrDefault("min", args.get("value")), -1);
            }
        });
    }

    private static int parseInt(@Nullable String raw, int def) {
        if (raw == null) return def;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
