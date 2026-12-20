package gg.resona.finale.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.finale.logic.EndingScript;
import gg.resona.finale.model.EndingDef;
import gg.resona.hud.dialogue.HudDialogues;
import gg.resona.hud.dialogue.Scene;
import gg.resona.item.ItemService;
import gg.resona.npc.DialogueService;
import gg.resona.npc.NpcService;
import gg.resona.npc.hook.DialogueExtension;
import gg.resona.npc.hook.NpcContext;
import gg.resona.npc.model.NpcDef;
import gg.resona.npc.runtime.NpcPortraits;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Plays the ending ({@code content/endings/velkar.yml}) in the HUD dialogue box after the final quest completes:
 * beats filtered by the player's quest flags, one question (how Seel records Velkar), a page of the people met on the
 * way, a closing card with what remains after the story. The first time through sets {@code quest.ending.seen}, the
 * path flag, hands over Velkar's ring and fires {@code ending:*} INTERACT keys the achievements listen for. Seel retells
 * it on request. Main thread.
 */
public final class EndingDirector implements Listener, DialogueExtension {

    public static final String ENDING = "velkar";
    public static final String QUEST = "ch7_08_velkar";
    public static final String SEEN = "quest.ending.seen";
    public static final String PATH = "quest.ending.path";
    public static final String RING = "quest.ending.ring";
    public static final String RING_ITEM = "loose_ring";
    static final String TELLER = "seel";
    static final int CREDITS_PER_PAGE = 8, CREDITS_PAGES = 4;

    private enum Step {BEAT, CHOICE, REPLY, CREDITS, CARD}

    private static final class Run {
        final boolean replay;
        int beat;
        int line;
        Step step = Step.BEAT;
        List<EndingDef.Line> replyLines = List.of();
        List<List<String>> credits = List.of();
        int page;

        Run(boolean replay) {
            this.replay = replay;
        }
    }

    private final ResonaPlugin plugin;
    private final Supplier<Map<String, EndingDef>> endings;
    private final Map<UUID, Long> pending = new HashMap<>();
    private final Map<UUID, Run> runs = new HashMap<>();
    private BukkitTask task;
    private long tick;

    public EndingDirector(ResonaPlugin plugin, Supplier<Map<String, EndingDef>> endings) {
        this.plugin = plugin;
        this.endings = endings;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        for (UUID id : new ArrayList<>(runs.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) HudDialogues.closeOwned(p, this, "finale");
        }
        runs.clear();
    }

    private <T> T svc(Class<T> type) {
        return plugin.services().find(type).orElse(null);
    }

    private @Nullable EndingDef def() {
        return endings.get().get(ENDING);
    }

    private ToIntFunction<String> flags(PlayerSession s) {
        DialogueService d = svc(DialogueService.class);
        return k -> d == null ? 0 : d.flag(s, k);
    }

    // ------------------------------------------------------------------ triggers

    private void tick() {
        tick += 20;
        if (pending.isEmpty()) return;
        for (Map.Entry<UUID, Long> e : new ArrayList<>(pending.entrySet())) {
            if (e.getValue() > tick) continue;
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null) {
                pending.remove(e.getKey());
                continue;
            }
            PlayerSession s = plugin.sessions().active(p);
            if (s == null || s.isDead() || s.inCombat() || HudDialogues.talking(p)) {
                e.setValue(tick + 60);
                continue;
            }
            pending.remove(e.getKey());
            play(p, false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onActivity(RpgActivityEvent e) {
        if (e.activity() != Activity.QUEST_COMPLETE || !QUEST.equals(e.key())) return;
        pending.put(e.player().getUniqueId(), tick + 100);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            PlayerSession s = plugin.sessions().active(p);
            if (s == null || !p.isOnline()) return;
            ToIntFunction<String> f = flags(s);
            if (f.applyAsInt(VelkarEncounter.DONE_FLAG) >= 1 && f.applyAsInt(SEEN) == 0) {
                pending.put(p.getUniqueId(), tick + 100);
            }
        }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pending.remove(e.getPlayer().getUniqueId());
        runs.remove(e.getPlayer().getUniqueId());
    }

    /** Seel offers the retelling once the story is over. */
    @Override
    public List<Choice> choices(PlayerSession session, NpcContext context) {
        if (!TELLER.equals(context.npcId())) return List.of();
        if (flags(session).applyAsInt(VelkarEncounter.DONE_FLAG) < 1) return List.of();
        return List.of(new Choice(Messages.get("finale.ending.retell"), List.of(Messages.get("finale.ending.retell_tip")),
                null, p -> play(p, flags(session).applyAsInt(SEEN) >= 1)));
    }

    // ------------------------------------------------------------------ playback

    /** Starts the ending from the top. {@code replay}: no rewards, no flags but the recorded answer. */
    public boolean play(Player p, boolean replay) {
        EndingDef d = def();
        PlayerSession s = plugin.sessions().active(p);
        if (d == null || s == null) return false;
        Run r = new Run(replay);
        r.beat = EndingScript.next(d, 0, flags(s));
        runs.put(p.getUniqueId(), r);
        p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.6f, 0.6f);
        show(p);
        return true;
    }

    /** Sets everything up to show the next page of the player's run. */
    private void show(Player p) {
        Run r = runs.get(p.getUniqueId());
        EndingDef d = def();
        PlayerSession s = plugin.sessions().active(p);
        if (r == null || d == null || s == null) {
            runs.remove(p.getUniqueId());
            return;
        }
        switch (r.step) {
            case BEAT -> {
                if (r.beat < 0 || r.beat >= d.beats().size()) {
                    toCredits(p, r, d, s);
                    return;
                }
                EndingDef.Beat b = d.beats().get(r.beat);
                if (r.line < b.lines().size()) {
                    page(p, d, b.lines().get(r.line), b.place(), pl -> {
                        r.line++;
                        show(pl);
                    });
                } else if (b.choice() != null) {
                    r.step = Step.CHOICE;
                    show(p);
                } else {
                    nextBeat(p, r, d, s);
                }
            }
            case CHOICE -> {
                EndingDef.Beat b = d.beats().get(r.beat);
                EndingDef.Choice c = b.choice();
                Scene.Builder sb = speaker(d, c.speaker(), b.place()).text(Text.mm(c.prompt(), Text.ph("player", p.getName())));
                for (EndingDef.Option o : c.options()) {
                    sb.choice(Scene.Choice.of(Text.mm(o.label()), pl -> {
                        DialogueService ds = svc(DialogueService.class);
                        PlayerSession ps = plugin.sessions().active(pl);
                        if (ds != null && ps != null) ds.setFlag(ps, c.flag(), o.value());
                        r.replyLines = o.reply();
                        r.line = 0;
                        r.step = Step.REPLY;
                        show(pl);
                    }));
                }
                present(p, sb);
            }
            case REPLY -> {
                EndingDef.Beat b = d.beats().get(r.beat);
                if (r.line < r.replyLines.size()) {
                    page(p, d, r.replyLines.get(r.line), b.place(), pl -> {
                        r.line++;
                        show(pl);
                    });
                } else {
                    nextBeat(p, r, d, s);
                }
            }
            case CREDITS -> {
                if (r.page >= r.credits.size()) {
                    r.step = Step.CARD;
                    show(p);
                    return;
                }
                Component names = Component.empty();
                List<String> list = r.credits.get(r.page);
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) names = names.append(Messages.get("finale.ending.credits_sep"));
                    names = names.append(Text.mm(list.get(i)));
                }
                Scene.Builder sb = narrator(Messages.get("finale.ending.credits_place"))
                        .text(Messages.get("finale.ending.credits", Text.ph("names", names)));
                sb.onNext(pl -> {
                    r.page++;
                    show(pl);
                });
                present(p, sb);
            }
            case CARD -> {
                Scene.Builder sb = narrator(null)
                        .text(Messages.get("finale.ending.after"))
                        .card(new Scene.Card("main", Messages.get("finale.ending.card_title"),
                                Messages.get("finale.ending.card_line"), Messages.get("finale.ending.card_after")));
                sb.onNext(pl -> finish(pl, r));
                present(p, sb);
            }
        }
    }

    private void nextBeat(Player p, Run r, EndingDef d, PlayerSession s) {
        r.beat = EndingScript.next(d, r.beat + 1, flags(s));
        r.line = 0;
        r.step = Step.BEAT;
        show(p);
    }

    private void toCredits(Player p, Run r, EndingDef d, PlayerSession s) {
        r.credits = credits(d, s);
        r.page = 0;
        r.step = r.credits.isEmpty() ? Step.CARD : Step.CREDITS;
        show(p);
    }

    /** The people this player met, speakers of the ending first, a handful per page. */
    List<List<String>> credits(EndingDef d, PlayerSession s) {
        NpcService npcs = svc(NpcService.class);
        DialogueService ds = svc(DialogueService.class);
        if (npcs == null || ds == null) return List.of();
        Set<String> order = new LinkedHashSet<>();
        for (EndingDef.Beat b : d.beats()) {
            for (EndingDef.Line l : b.lines()) if (l.speaker() != null) order.add(l.speaker());
        }
        List<NpcDef> rest = new ArrayList<>(npcs.npcs());
        rest.sort((a, b) -> a.id().compareTo(b.id()));
        for (NpcDef n : rest) order.add(n.id());
        List<String> names = new ArrayList<>();
        for (String id : order) {
            NpcDef n = npcs.npc(id).orElse(null);
            if (n == null || !ds.hasMet(s, id) || n.name().isBlank()) continue;
            names.add(n.name());
        }
        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < names.size() && pages.size() < CREDITS_PAGES; i += CREDITS_PER_PAGE) {
            pages.add(List.copyOf(names.subList(i, Math.min(names.size(), i + CREDITS_PER_PAGE))));
        }
        return pages;
    }

    private void page(Player p, EndingDef d, EndingDef.Line line, @Nullable String place,
                      java.util.function.Consumer<Player> next) {
        Scene.Builder sb = speaker(d, line.speaker(), place).text(Text.mm(line.text(), Text.ph("player", p.getName())));
        sb.onNext(next);
        present(p, sb);
    }

    private Scene.Builder speaker(EndingDef d, @Nullable String id, @Nullable String place) {
        Component where = place == null ? null : Text.mm(place);
        if (id == null) return narrator(where);
        NpcService npcs = svc(NpcService.class);
        NpcDef n = npcs == null ? null : npcs.npc(id).orElse(null);
        if (n != null) return Scene.builder().speaker(Text.mm(n.name())).portrait(n, null).place(where).owner(this);
        String voice = d.voices().get(id);
        return Scene.builder().speaker(Text.mm(voice == null ? id : voice)).portrait(NpcPortraits.NARRATOR)
                .place(where).owner(this);
    }

    private Scene.Builder narrator(@Nullable Component place) {
        return Scene.builder().speaker(Messages.get("finale.ending.narrator")).portrait(NpcPortraits.NARRATOR)
                .place(place).owner(this);
    }

    private void present(Player p, Scene.Builder sb) {
        sb.onClose(pl -> {
            runs.remove(pl.getUniqueId());
            Messages.send(pl, "finale.ending.closed");
        });
        sb.onRefuse(pl -> {
            runs.remove(pl.getUniqueId());
            pending.put(pl.getUniqueId(), tick + 100);
        });
        HudDialogues.present(p, sb.build());
    }

    private void finish(Player p, Run r) {
        runs.remove(p.getUniqueId());
        p.showTitle(Title.title(Messages.get("finale.ending.title"), Messages.get("finale.ending.subtitle"),
                Title.Times.times(Duration.ofMillis(1500), Duration.ofSeconds(4), Duration.ofMillis(2000))));
        p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 0.7f);
        PlayerSession s = plugin.sessions().active(p);
        DialogueService ds = svc(DialogueService.class);
        if (s == null || ds == null) return;
        int toll = ds.flag(s, "quest.ch7.toll");
        if (!r.replay && ds.flag(s, SEEN) == 0) {
            ds.setFlag(s, SEEN, 1);
            ds.setFlag(s, PATH, Math.max(1, toll));
        }
        if (ds.flag(s, RING) == 0) {
            ItemService items = svc(ItemService.class);
            if (items != null) {
                items.give(p, items.generate(RING_ITEM, 100, null, ThreadLocalRandom.current()));
                ds.setFlag(s, RING, 1);
                Messages.send(p, "finale.ending.ring");
            }
        }
        RpgActivityEvent.fire(p, Activity.INTERACT, "ending:seen", 1);
        String path = switch (toll) {
            case 2 -> "self";
            case 3 -> "wind";
            default -> "seel";
        };
        RpgActivityEvent.fire(p, Activity.INTERACT, "ending:" + path, 1);
        int record = ds.flag(s, "quest.ending.record");
        if (record > 0) RpgActivityEvent.fire(p, Activity.INTERACT, "ending:record_" + record, 1);
    }

    // ------------------------------------------------------------------ admin

    /** Queues the ending for {@code p} as if the quest had just completed. */
    public void queue(Player p) {
        pending.put(p.getUniqueId(), tick + 20);
    }

    /** Clears the ending flags so it plays again with rewards (testing). */
    public void reset(Player p) {
        PlayerSession s = plugin.sessions().active(p);
        DialogueService ds = svc(DialogueService.class);
        if (s == null || ds == null) return;
        ds.setFlag(s, SEEN, 0);
        ds.setFlag(s, PATH, 0);
        ds.setFlag(s, RING, 0);
        ds.setFlag(s, "quest.ending.record", 0);
    }
}
