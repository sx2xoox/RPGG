package gg.resona.npc.runtime;

import gg.resona.ResonaPlugin;
import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.core.content.ContentRegistry;
import gg.resona.core.event.Activity;
import gg.resona.core.event.RpgActivityEvent;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.npc.NpcConfig;
import gg.resona.npc.data.NpcCharacterData;
import gg.resona.npc.hook.ActionHook;
import gg.resona.npc.hook.DialogueExtension;
import gg.resona.npc.hook.NpcContext;
import gg.resona.npc.hook.QuestActionHook;
import gg.resona.npc.logic.CommandWhitelist;
import gg.resona.npc.logic.Conditions;
import gg.resona.npc.logic.Flags;
import gg.resona.npc.model.Action;
import gg.resona.npc.model.Choice;
import gg.resona.npc.model.Condition;
import gg.resona.npc.model.DialogueDef;
import gg.resona.npc.model.DialogueNode;
import gg.resona.npc.model.NpcDef;
import gg.resona.profile.DataKey;
import gg.resona.profile.PlayerSession;
import gg.resona.hud.dialogue.HudDialogues;
import gg.resona.hud.dialogue.Scene;
import gg.resona.ui.screen.Art;
import gg.resona.zone.WaystoneService;
import gg.resona.zone.ZoneService;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;

/**
 * Runs conversations: picks the start node, shows nodes as {@link Scene}s (HUD dialogue box, or the chest dialogue
 * screen when the HUD cannot draw, see {@link HudDialogues#present}), re-validates every click
 * against the live session (same conversation, same node object, same character, still near the NPC, condition
 * still true), runs actions and moves through the graph. Main thread only.
 */
public final class DialogueRunner {

    public static final DataKey<NpcCharacterData> DATA = DataKey.character("npc.flags", NpcCharacterData.class, NpcCharacterData::new);

    /** One open conversation. */
    static final class Session {
        final UUID player;
        final long character;
        final String npc;
        final String dialogue;
        final boolean metBefore;
        /** The NPC entity the player clicked (null for conversations opened by code). */
        final UUID entity;
        String node;
        /** The node object last rendered; a click on a node from older content is refused. */
        DialogueNode rendered;
        boolean ended;

        Session(UUID player, long character, String npc, String dialogue, boolean metBefore, UUID entity) {
            this.player = player;
            this.character = character;
            this.npc = npc;
            this.dialogue = dialogue;
            this.metBefore = metBefore;
            this.entity = entity;
        }
    }

    private final ResonaPlugin plugin;
    private final ContentRegistry<NpcDef> npcs;
    private final ContentRegistry<DialogueDef> dialogues;
    private final Hooks hooks;
    private final NpcRuntime runtime;
    private final Supplier<NpcConfig> config;
    private final RuntimeFacts.Services services;
    private final Requirements requirements;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public DialogueRunner(ResonaPlugin plugin, ContentRegistry<NpcDef> npcs, ContentRegistry<DialogueDef> dialogues, Hooks hooks,
                          NpcRuntime runtime, Supplier<NpcConfig> config) {
        this.plugin = plugin;
        this.npcs = npcs;
        this.dialogues = dialogues;
        this.hooks = hooks;
        this.runtime = runtime;
        this.config = config;
        this.services = new RuntimeFacts.Services() {
            @Override
            public ClassService classes() {
                return plugin.services().find(ClassService.class).orElse(null);
            }

            @Override
            public ItemService items() {
                return plugin.services().find(ItemService.class).orElse(null);
            }

            @Override
            public gg.resona.core.economy.WalletService wallet() {
                return plugin.services().find(gg.resona.core.economy.WalletService.class).orElse(null);
            }

            @Override
            public ZoneService zones() {
                return plugin.services().find(ZoneService.class).orElse(null);
            }
        };
        this.requirements = new Requirements(services, hooks);
    }

    RuntimeFacts.Services services() {
        return services;
    }

    // ------------------------------------------------------------------ start / end

    /**
     * Starts a conversation. {@code dialogueId} null = the NPC's own dialogue; {@code node} null = the first start
     * entry whose condition holds. {@code entity} is the clicked mannequin (distance checks), null when opened by code.
     */
    public boolean start(Player p, String npcId, String dialogueId, String node, Entity entity) {
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.isDead()) return false;
        NpcDef npc = npcs.find(npcId).orElse(null);
        if (npc == null) return false;
        String did = dialogueId != null ? dialogueId : npc.dialogue();
        DialogueDef d = did == null ? null : dialogues.find(did).orElse(null);
        if (d == null) return false;
        NpcCharacterData data = s.character().get(DATA);
        boolean metBefore = data.met.contains(npcId);
        Session ses = new Session(p.getUniqueId(), s.character().id(), npcId, d.id(), metBefore, entity == null ? null : entity.getUniqueId());
        String first = node;
        if (first == null) {
            RuntimeFacts f = facts(s, ses);
            for (DialogueDef.Entry e : d.entries()) {
                if (Conditions.test(e.condition(), f)) {
                    first = e.node();
                    break;
                }
            }
        }
        if (first == null || !d.nodes().containsKey(first)) return false;
        Session old = sessions.put(p.getUniqueId(), ses);
        if (old != null) old.ended = true;
        data.met.add(npcId);
        if (entity != null) {
            runtime.face(npcId, p);
            runtime.nod(npcId);
        }
        RpgActivityEvent.fire(p, Activity.TALK, npcId, 1, Map.of("dialogue", d.id()));
        enter(p, s, ses, d, first);
        return true;
    }

    /** Ends the player's conversation (quit, character switch, screen closed). */
    public void end(UUID player) {
        Session s = sessions.remove(player);
        if (s != null) {
            s.ended = true;
            closeBox(s);
        }
    }

    private void end(Session ses) {
        ses.ended = true;
        sessions.remove(ses.player, ses);
        closeBox(ses);
    }

    /** The HUD box showing this conversation goes with it (a scene of another owner stays). */
    private void closeBox(Session ses) {
        Player p = plugin.getServer().getPlayer(ses.player);
        if (p != null) HudDialogues.closeOwned(p, ses, "end");
    }

    /**
     * True while the player is in a conversation: a HUD dialogue box is open (it has no inventory view), or a chest
     * dialogue / a menu opened from it with a way back is up. A conversation whose menu was closed without going back
     * no longer counts once no inventory view is open.
     */
    public boolean talking(Player p) {
        if (HudDialogues.talking(p)) return true;
        Session ses = sessions.get(p.getUniqueId());
        return ses != null && !ses.ended
                && p.getOpenInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING;
    }

    // ------------------------------------------------------------------ nodes

    private RuntimeFacts facts(PlayerSession s, Session ses) {
        return new RuntimeFacts(s, s.character().peek(DATA), services, hooks, ses.npc, ses.metBefore);
    }

    /** Shows a node after running its entry actions. */
    private void enter(Player p, PlayerSession s, Session ses, DialogueDef d, String nodeId) {
        for (int hops = 0; hops < MAX_BRANCH_HOPS; hops++) {
            DialogueNode node = d.nodes().get(nodeId);
            if (node == null) {
                end(ses);
                return;
            }
            ses.node = nodeId;
            NpcContext ctx = new NpcContext(ses.npc, d.id(), nodeId);
            for (Action a : node.onEnter()) {
                if (!run(p, s, ses, ctx, a)) break;
            }
            if (ses.ended || !p.isOnline()) return;
            if (!node.router()) {
                render(p, s, ses, d, node);
                return;
            }
            String target = null;
            RuntimeFacts f = facts(s, ses);
            for (DialogueDef.Entry e : node.branch()) {
                if (Conditions.test(e.condition(), f)) {
                    target = e.node();
                    break;
                }
            }
            if (target == null) {
                end(ses);
                return;
            }
            nodeId = target;
        }
        plugin.getLogger().warning("[npc] dialogue " + d.id() + ": more than " + MAX_BRANCH_HOPS + " branch hops (loop?) at " + nodeId);
        end(ses);
    }

    /** Branch nodes chained in a row before one must show something. */
    private static final int MAX_BRANCH_HOPS = 16;

    /** Draws the current node again without running its entry actions (locked click, back from a menu). */
    private void rerender(Player p, Session ses) {
        PlayerSession s = valid(p, ses);
        if (s == null) return;
        DialogueDef d = dialogues.find(ses.dialogue).orElse(null);
        DialogueNode node = d == null ? null : d.nodes().get(ses.node);
        if (node == null) {
            Messages.send(p, "npc.dialogue.changed");
            end(ses);
            return;
        }
        render(p, s, ses, d, node);
    }

    private void render(Player p, PlayerSession s, Session ses, DialogueDef d, DialogueNode node) {
        ses.rendered = node;
        NpcDef owner = npcs.find(ses.npc).orElse(null);
        NpcDef speaker = node.speaker() != null ? npcs.find(node.speaker()).orElse(owner)
                : d.npc() != null ? npcs.find(d.npc()).orElse(owner) : owner;
        if (speaker == null) {
            end(ses);
            return;
        }
        TagResolver[] ph = placeholders(p, s, speaker);
        Scene.Builder b = Scene.builder()
                .speaker(Text.mm(speaker.name()))
                .portrait(speaker, node.mood())
                .text(Text.mm(node.text(), ph))
                .owner(ses)
                .onClose(pl -> end(ses))
                .onRefuse(pl -> end(ses))
                .onResume(pl -> {
                    if (valid(pl, ses) != null) rerender(pl, ses);
                });
        Component right = header(speaker);
        if (right != null) b.place(right);
        anchor(b, ses);

        RuntimeFacts f = facts(s, ses);
        List<Scene.Choice> choices = new ArrayList<>();
        for (int i = 0; i < node.choices().size(); i++) {
            Scene.Choice c = choice(p, ses, d, node, i, f, ph);
            if (c != null) choices.add(c);
        }
        if (node.extensions()) extensions(p, s, ses, d, node, choices);
        if (node.choices().isEmpty() && node.next() != null) {
            String next = node.next();
            if (choices.isEmpty()) b.onNext(pl -> advance(pl, ses, node, next));
            else choices.addFirst(Scene.Choice.of(Messages.get("npc.dialogue.next"), pl -> advance(pl, ses, node, next)));
        }
        b.choices(choices);
        HudDialogues.present(p, b.build());
    }

    /** Distance checks and the camera turn follow the clicked NPC; a conversation opened by code follows the NPC entity. */
    private void anchor(Scene.Builder b, Session ses) {
        Entity clicked = ses.entity == null ? null : plugin.getServer().getEntity(ses.entity);
        if (clicked != null && clicked.isValid()) {
            b.anchor(clicked, true);
            return;
        }
        Entity e = runtime.entity(ses.npc);
        if (e != null && e.isValid()) b.anchor(e, false);
    }

    private static Component header(NpcDef npc) {
        String txt = !npc.place().isBlank() ? npc.place() : npc.role();
        if (txt.isBlank()) return null;
        return Messages.get("npc.dialogue.place", Text.ph("place", Text.mm(txt)));
    }

    private TagResolver[] placeholders(Player p, PlayerSession s, NpcDef speaker) {
        ClassService cs = services.classes();
        String cls = s.classId() == null ? "" : cs == null ? s.classId() : cs.find(s.classId()).map(ClassDef::name).orElse(s.classId());
        return new TagResolver[]{Text.ph("player", p.getName()), Text.ph("class", cls), Text.ph("npc", Text.mm(speaker.name()))};
    }

    private Scene.Choice choice(Player p, Session ses, DialogueDef d, DialogueNode node, int index, RuntimeFacts f,
                                TagResolver[] ph) {
        Choice c = node.choices().get(index);
        boolean ok = Conditions.test(c.condition(), f);
        if (!ok && !c.showLocked()) return null;
        Component label = Text.mm(c.text(), ph);
        List<Component> tip = new ArrayList<>();
        for (String t : c.tooltip()) tip.add(Text.item(t, ph));
        Component blocked = ok ? unavailable(p, c) : null;
        if (ok && blocked == null) {
            return Scene.Choice.of(label, tip, pl -> pick(pl, ses, node, index));
        }
        List<Component> why = blocked != null ? List.of(blocked) : requirements.lines(Conditions.unmet(c.condition(), f));
        List<Component> reasons = new ArrayList<>(tip);
        reasons.addAll(why);
        Component lockedLabel = Messages.get("npc.dialogue.locked", Text.ph("label", Text.plain(label)));
        ItemStack icon = Art.icon("gui/slot_locked", lockedLabel, reasons);
        return new Scene.Choice(lockedLabel, reasons, why.isEmpty() ? null : why.getFirst(), true, false, icon, pl -> {
            pl.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.8f));
            rerender(pl, ses);
        });
    }

    /** Why a choice whose condition holds still cannot run (feature not installed or refusing), or null. */
    private Component unavailable(Player p, Choice c) {
        for (Action a : c.actions()) {
            if (a instanceof Action.Open o) {
                ActionHook h = hooks.action(o.target());
                if (h == null) return Messages.item("npc.req.unavailable");
                Component why = h.unavailable(p, o.args());
                if (why != null) return Text.noItalic(why).colorIfAbsent(gg.resona.core.text.Palette.MUTED);
            } else if ((a instanceof Action.QuestAccept || a instanceof Action.QuestTurnIn) && hooks.quest() == null) {
                return Messages.item("npc.req.unavailable");
            }
        }
        return null;
    }

    /** Extra choices shown above the NPC's own ones: three rows are visible before "다른 용건". */
    private static final int EXTENSIONS_FIRST = 2;

    /**
     * Extra choices of other modules (quests). All of them are listed: the HUD box pages past four rows ("다른 용건"),
     * the chest screen moves the rest to a choice screen.
     */
    private void extensions(Player p, PlayerSession s, Session ses, DialogueDef d, DialogueNode node,
                            List<Scene.Choice> choices) {
        List<DialogueExtension.Choice> extra = new ArrayList<>();
        NpcContext ctx = new NpcContext(ses.npc, d.id(), node.id());
        for (DialogueExtension e : hooks.extensions()) {
            try {
                extra.addAll(e.choices(s, ctx));
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "[npc] dialogue extension failed", ex);
            }
        }
        // quests come first (hand-ins, scenes ...), but at most two before the NPC's own topics (shop, talk)
        int at = 0;
        for (DialogueExtension.Choice c : extra) {
            choices.add(at < EXTENSIONS_FIRST ? at++ : choices.size(), Scene.Choice.of(c.label(), c.tooltip(), pl -> runExtra(pl, ses, node, c)).withIcon(c.icon()));
        }
    }

    private void runExtra(Player p, Session ses, DialogueNode node, DialogueExtension.Choice c) {
        if (!clickValid(p, ses, node)) return;
        end(ses);
        try {
            c.onPick().accept(p);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "[npc] extension choice failed", ex);
        }
    }

    // ------------------------------------------------------------------ clicks

    /** The live character session when the conversation is still the player's current one, else null (and ends it). */
    private PlayerSession valid(Player p, Session ses) {
        if (ses.ended || sessions.get(p.getUniqueId()) != ses || !p.isOnline()) return null;
        PlayerSession s = plugin.sessions().active(p);
        if (s == null || s.character().id() != ses.character || s.isDead()) {
            end(ses);
            return null;
        }
        if (ses.entity != null) {
            Entity e = plugin.getServer().getEntity(ses.entity);
            Entity cur = runtime.entity(ses.npc);
            Entity npcEntity = e != null && e.isValid() ? e : cur;
            double max = config.get().maxDistance();
            if (npcEntity == null || !npcEntity.getWorld().equals(p.getWorld())
                    || npcEntity.getLocation().distanceSquared(p.getLocation()) > max * max) {
                Messages.send(p, "npc.dialogue.too_far");
                end(ses);
                return null;
            }
        }
        return s;
    }

    /** A click belongs to the node that is on screen (not to a node of reloaded content or a later step). */
    private boolean clickValid(Player p, Session ses, DialogueNode node) {
        if (valid(p, ses) == null) return false;
        if (ses.rendered != node) {
            rerender(p, ses);
            return false;
        }
        return true;
    }

    private void advance(Player p, Session ses, DialogueNode node, String next) {
        if (!clickValid(p, ses, node)) return;
        PlayerSession s = plugin.sessions().active(p);
        DialogueDef d = dialogues.find(ses.dialogue).orElse(null);
        if (d == null || s == null) {
            end(ses);
            return;
        }
        enter(p, s, ses, d, next);
    }

    private void pick(Player p, Session ses, DialogueNode node, int index) {
        if (!clickValid(p, ses, node)) return;
        PlayerSession s = plugin.sessions().active(p);
        DialogueDef d = dialogues.find(ses.dialogue).orElse(null);
        if (d == null || s == null) {
            end(ses);
            return;
        }
        Choice c = node.choices().get(index);
        if (!Conditions.test(c.condition(), facts(s, ses)) || unavailable(p, c) != null) {
            p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.5f, 0.8f));
            rerender(p, ses);
            return;
        }
        NpcContext ctx = new NpcContext(ses.npc, d.id(), node.id());
        Action leaving = null;
        for (Action a : c.actions()) {
            if (a.leaves()) {
                leaving = a;
                continue;
            }
            if (!run(p, s, ses, ctx, a)) {
                if (!ses.ended) rerender(p, ses);
                return;
            }
        }
        if (leaving != null) {
            leave(p, s, ses, ctx, leaving);
            return;
        }
        if (c.next() != null) enter(p, s, ses, d, c.next());
        else end(ses);
    }

    // ------------------------------------------------------------------ actions

    /** Runs a staying action. False stops the chain (the player was told why). */
    private boolean run(Player p, PlayerSession s, Session ses, NpcContext ctx, Action a) {
        try {
            switch (a) {
                case Action.SetFlag f -> Flags.apply(s.character().get(DATA), f);
                case Action.AddFlag f -> Flags.apply(s.character().get(DATA), f);
                case Action.ClearFlag f -> Flags.apply(s.character().get(DATA), f);
                case Action.GiveItem g -> give(p, s, g);
                case Action.QuestAccept q -> {
                    QuestActionHook h = hooks.quest();
                    if (h == null || !h.accept(s, q.quest(), ses.npc)) return false;
                }
                case Action.QuestTurnIn q -> {
                    QuestActionHook h = hooks.quest();
                    if (h == null || !h.turnIn(s, q.quest(), ses.npc)) return false;
                }
                case Action.Command c -> command(p, ses, c);
                case Action.Sound snd -> {
                    if (Key.parseable(snd.key())) {
                        p.playSound(Sound.sound(Key.key(snd.key()), Sound.Source.MASTER, 0.8f, snd.pitch()));
                    }
                }
                default -> {
                }
            }
            return true;
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "[npc] action " + a + " failed in " + ctx, ex);
            Messages.send(p, "npc.dialogue.error");
            end(ses);
            return false;
        }
    }

    private void give(Player p, PlayerSession s, Action.GiveItem g) {
        ItemService is = services.items();
        if (is == null || is.def(g.item()).isEmpty()) {
            plugin.getLogger().warning("[npc] give_item: item '" + g.item() + "' unavailable");
            Messages.send(p, "npc.give.unavailable");
            return;
        }
        NpcCharacterData data = s.character().get(DATA);
        if (!Flags.claim(data, g.once())) {
            Messages.send(p, "npc.give.already");
            return;
        }
        boolean gear = is.def(g.item()).get().isGear();
        List<ItemStack> stacks = new ArrayList<>();
        if (gear) {
            for (int i = 0; i < g.amount(); i++) stacks.add(is.create(g.item(), 1));
        } else {
            stacks.add(is.create(g.item(), g.amount()));
        }
        Component name = stacks.getFirst().effectiveName();
        is.give(p, stacks.toArray(ItemStack[]::new));
        s.character().data().markDirty();
        Messages.send(p, "npc.give.received", Text.ph("item", name), Text.ph("amount", g.amount()));
        p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_ITEM_PICKUP, Sound.Source.PLAYER, 0.6f, 1.2f));
        RpgActivityEvent.fire(p, Activity.COLLECT, g.item(), g.amount(), Map.of("source", "npc"));
    }

    private void command(Player p, Session ses, Action.Command c) {
        CommandWhitelist wl = config.get().commands();
        if (!wl.allows(c.command())) {
            plugin.getLogger().warning("[npc] refused command not in whitelist: " + c.command());
            return;
        }
        String cmd = CommandWhitelist.fill(c.command(), p.getName());
        if (cmd == null) return;
        plugin.getLogger().info("[npc] " + ses.npc + " -> " + cmd);
        plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), cmd);
    }

    /** Opens a feature or moves the player; the conversation stays resumable through {@code back}. */
    private void leave(Player p, PlayerSession s, Session ses, NpcContext ctx, Action a) {
        switch (a) {
            case Action.Open o -> {
                ActionHook h = hooks.action(o.target());
                if (h == null) {
                    Messages.send(p, "npc.dialogue.unavailable");
                    rerender(p, ses);
                    return;
                }
                Runnable back = () -> plugin.sync(() -> {
                    if (valid(p, ses) != null) rerender(p, ses);
                });
                // the HUD box waits (lock and held slot released) while the feature screen is up; back resumes it,
                // a registry target ends the conversation below and the box goes with it
                HudDialogues.pause(p);
                boolean opened;
                try {
                    opened = h.open(p, ctx, o.args(), back);
                } catch (RuntimeException ex) {
                    plugin.getLogger().log(Level.SEVERE, "[npc] open " + o.target() + " failed", ex);
                    Messages.send(p, "npc.dialogue.error");
                    end(ses);
                    return;
                }
                if (!opened) rerender(p, ses);
                // registry targets (shop, bank, mail, market) have no way back: the conversation is over
                else if (h instanceof RegistryAction) end(ses);
            }
            case Action.Teleport t -> {
                if (s.inCombat()) {
                    Messages.send(p, "npc.teleport.combat");
                    rerender(p, ses);
                    return;
                }
                Location to = target(t);
                if (to == null) {
                    Messages.send(p, "npc.teleport.unavailable");
                    rerender(p, ses);
                    return;
                }
                end(ses);
                plugin.services().get(gg.resona.ui.screen.ScreenService.class).close(p);
                p.teleportAsync(to, PlayerTeleportEvent.TeleportCause.PLUGIN).thenAccept(ok -> plugin.sync(() -> {
                    if (ok && p.isOnline()) p.playSound(Sound.sound(org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, Sound.Source.PLAYER, 0.5f, 1.4f));
                }));
            }
            default -> end(ses);
        }
    }

    private Location target(Action.Teleport t) {
        if (t.anchor() != null) {
            ZoneService z = services.zones();
            return z == null ? null : z.anchor(t.anchor()).orElse(null);
        }
        WaystoneService w = plugin.services().find(WaystoneService.class).orElse(null);
        return w == null ? null : w.arrival(t.waystone()).orElse(null);
    }
}
