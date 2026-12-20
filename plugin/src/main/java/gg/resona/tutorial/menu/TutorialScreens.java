package gg.resona.tutorial.menu;

import gg.resona.clazz.ClassService;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.ItemService;
import gg.resona.profile.AttributePoints;
import gg.resona.profile.AttributeService;
import gg.resona.profile.PlayerSession;
import gg.resona.profile.ProfileService;
import gg.resona.quest.QuestService;
import gg.resona.stat.Stat;
import gg.resona.tutorial.data.Status;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.data.TutorialSettings;
import gg.resona.tutorial.logic.TutorialMachine;
import gg.resona.tutorial.logic.TutorialPlan;
import gg.resona.tutorial.model.Objective;
import gg.resona.tutorial.model.ObjectiveKind;
import gg.resona.tutorial.model.StepId;
import gg.resona.tutorial.model.TipDef;
import gg.resona.tutorial.runtime.Buttons;
import gg.resona.tutorial.runtime.TutorialArt;
import gg.resona.tutorial.runtime.TutorialRuntime;
import gg.resona.ui.screen.Art;
import gg.resona.ui.screen.ChoiceScreen;
import gg.resona.ui.screen.ConfirmScreen;
import gg.resona.ui.screen.DialogueScreen;
import gg.resona.ui.screen.Screen;
import gg.resona.ui.screen.ScreenService;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Every tutorial screen (framework screens of the ui package, inventory frame so the player's items stay visible):
 * the first dialog, the skip confirmation, the class welcome, step details, the {@code /튜토리얼} menu, the step and
 * tip lists, and the attribute screen.
 */
public final class TutorialScreens implements TutorialRuntime.Screens {

    private static final Screen.Frame FRAME = Screen.Frame.INVENTORY;
    private static final Stat[] PRIMARY = {Stat.STRENGTH, Stat.DEXTERITY, Stat.INTELLIGENCE, Stat.VITALITY, Stat.SPIRIT};

    private final TutorialRuntime rt;

    public TutorialScreens(TutorialRuntime rt) {
        this.rt = rt;
    }

    private PlayerSession session(Player p) {
        return rt.session(p);
    }

    private void close(Player p) {
        ScreenService s = rt.hooks().screens();
        if (s != null) s.close(p);
    }

    private static void click(Player p) {
        p.playSound(Sound.sound(org.bukkit.Sound.UI_BUTTON_CLICK, Sound.Source.MASTER, 0.4f, 1.3f));
    }

    private static void deny(Player p) {
        p.playSound(Sound.sound(org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, Sound.Source.MASTER, 0.4f, 0.8f));
    }

    private static Component lines(List<Component> parts) {
        return Component.join(JoinConfiguration.newlines(), parts);
    }

    private static List<Component> tip(String key, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... r) {
        return List.of(Messages.get(key, r));
    }

    // ------------------------------------------------------------------ first dialog

    @Override
    public void offer(Player p) {
        PlayerSession s = session(p);
        if (s == null) return;
        boolean veteran = rt.settings(s).veteran;
        // HUD dialogue box over the deck (no NPC entity: anchored where the player stands, camera stays); the chest
        // dialogue screen where the box cannot draw
        gg.resona.hud.dialogue.HudDialogues.present(p, gg.resona.hud.dialogue.Scene.builder()
                .speaker(Messages.get("tutorial.voice.offer.speaker"))
                .place(Messages.get("tutorial.voice.offer.role"))
                .portrait("deckhand")
                .text(Messages.get(veteran ? "tutorial.voice.offer.text_veteran" : "tutorial.voice.offer.text"))
                .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("tutorial.offer.watch"), tip("tutorial.offer.watch_tip"), pl -> {
                    close(pl);
                    rt.begin(pl, true);
                }))
                .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("tutorial.offer.quick"), tip("tutorial.offer.quick_tip"), pl -> {
                    close(pl);
                    rt.begin(pl, false);
                }))
                .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("tutorial.offer.skip"), tip("tutorial.offer.skip_tip"),
                        pl -> skipConfirm(pl, () -> offer(pl))))
                .onClose(pl -> pl.sendMessage(Messages.get("tutorial.chat.postponed",
                        Text.ph("button", Buttons.of("tutorial.button.menu", "tutorial.button.menu_hover", Buttons.COMMAND)))))
                .build());
    }

    /** Skip confirmation; {@code back} = the screen to return to (null closes). */
    public void skipConfirm(Player p, Runnable back) {
        PlayerSession s = session(p);
        if (s == null) return;
        boolean rewards = !rt.config().rewards().onSkip().isEmpty();
        Consumer<Player> confirm = pl -> {
            close(pl);
            rt.skip(pl);
        };
        Consumer<Player> cancel = pl -> {
            if (back != null) back.run();
            else close(pl);
        };
        // HUD yes/no (cancel preselected); the chest confirm screen where the box cannot draw. The note is the skip
        // choice's description: as a third body line it pushed the question off the page the choices are on
        gg.resona.hud.dialogue.HudDialogues.present(p, gg.resona.hud.dialogue.Scene.builder()
                .speaker(Messages.get("tutorial.skip.title"))
                .text(Messages.get("tutorial.skip.heading").append(Component.newline())
                        .append(Messages.get(rewards ? "tutorial.skip.body" : "tutorial.skip.body_no_rewards")))
                .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("tutorial.skip.confirm"), confirm).withDanger(true)
                        .withDescription(Messages.get("tutorial.skip.note")))
                .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("tutorial.skip.cancel"), cancel))
                .initial(1)
                .build(), () -> ConfirmScreen.builder(p).frame(FRAME)
                .title(Messages.get("tutorial.skip.title"))
                .icon(TutorialArt.icon(Material.BARRIER, Messages.get("tutorial.skip.title"), List.of(), "gui/tutorial/skip", "gui/cancel"))
                .heading(Messages.get("tutorial.skip.heading"))
                .body(Messages.get(rewards ? "tutorial.skip.body" : "tutorial.skip.body_no_rewards"))
                .note(Messages.get("tutorial.skip.note"))
                .confirm(Messages.get("tutorial.skip.confirm"), Art.Style.DANGER, confirm)
                .cancel(Messages.get("tutorial.skip.cancel"), cancel)
                .build().show());
    }

    // ------------------------------------------------------------------ class welcome

    @Override
    public void classWelcome(Player p) {
        PlayerSession s = session(p);
        ClassService classes = rt.hooks().classes();
        ClassDef c = s == null || classes == null ? null : classes.classOf(s).orElse(null);
        if (c == null) {
            rt.complete(p, "class_welcome");
            return;
        }
        Component name = Text.mm(Text.escape(c.name())).color(Text.color(c.color()));
        List<Component> weapons = new ArrayList<>();
        for (WeaponFamily f : c.weapons().values()) weapons.add(Messages.get(f.type().langKey()));
        Component weaponList = Component.join(JoinConfiguration.separator(Messages.get("tutorial.class.weapon_sep")), weapons);
        Component body = Messages.get("tutorial.class.body", Text.ph("description", Text.mm(String.join(" ", c.description()))),
                Text.ph("role", Text.mm(Text.escape(c.role()))), Text.ph("difficulty", "★".repeat(Math.clamp(c.difficulty(), 1, 5))));
        Component note = Messages.get("tutorial.class.note", Text.ph("stat", Messages.get(c.mainStat().langKey())), Text.ph("weapons", weaponList));
        Consumer<Player> done = pl -> {
            close(pl);
            rt.complete(pl, "class_welcome");
        };
        ConfirmScreen.Builder b = ConfirmScreen.builder(p).frame(FRAME)
                .title(Messages.get("tutorial.class.title"))
                .heading(Messages.get("tutorial.class.heading", Text.ph("class", name), Text.ph("epithet", Text.mm(Text.escape(c.epithet())))))
                .body(body)
                .note(note)
                .confirm(Messages.get("tutorial.class.confirm"), Art.Style.PRIMARY, done)
                .cancel(Messages.get("tutorial.class.close"), done);
        String crest = TutorialArt.glyph(Art.crest(c.id(), Art.CrestAt.MEDAL));
        if (crest != null) b.medallion(crest, false, List.of(name));
        else b.icon(TutorialArt.icon(Material.NETHER_STAR, name, List.of(), c.buttonModel()));
        b.build().show();
    }

    // ------------------------------------------------------------------ step detail

    @Override
    public void stepDetail(Player p) {
        stepDetail(p, null);
    }

    /** Step detail; {@code back} (may be null) is the caller's way back, kept through the menu. */
    public void stepDetail(Player p, Runnable back) {
        PlayerSession s = session(p);
        if (s == null) return;
        TutorialData d = rt.peek(s);
        TutorialMachine m = rt.machine();
        DialogueScreen.Builder b = DialogueScreen.builder(p).frame(FRAME);
        if (d.status() != Status.ACTIVE || d.step == null) {
            boolean none = d.status() == Status.NONE;
            b.speaker(Messages.get("tutorial.menu.title"))
                    .text(Messages.get(none ? "tutorial.detail.not_started" : d.status() == Status.SKIPPED ? "tutorial.detail.skipped" : "tutorial.detail.completed"));
            if (none) {
                b.response(DialogueScreen.Response.of(Messages.get("tutorial.detail.start"), pl -> offer(pl)));
            }
            b.response(DialogueScreen.Response.of(Messages.get("tutorial.detail.menu"), pl -> menu(pl, back)));
            if (back != null) b.onClose(pl -> menu(pl, back));
            b.build().show();
            return;
        }
        List<Component> text = new ArrayList<>();
        text.add(Messages.get("tutorial.step." + d.step.id() + ".text"));
        text.add(Component.empty());
        for (Objective o : m.objectives(d)) text.add(rt.text().checklist(s, m, d, o));
        List<Component> notes = rt.text().stopNotes(m.current(d).orElse(null));
        if (!notes.isEmpty()) {
            text.add(Component.empty());
            text.addAll(notes);
        }
        b.speaker(Messages.get(d.step.langKey()))
                .role(Messages.get("tutorial.detail.role", Text.ph("pos", m.plan().position(d.step)), Text.ph("total", m.plan().size())))
                .text(lines(text));
        List<DialogueScreen.Response> extra = new ArrayList<>();
        switch (d.step) {
            case INTRO -> extra.add(DialogueScreen.Response.of(Messages.get("tutorial.detail.play_intro"), pl -> {
                close(pl);
                rt.playIntro(pl);
            }));
            case CLASS -> extra.add(DialogueScreen.Response.of(Messages.get("tutorial.detail.class"), this::classWelcome));
            case GROWTH -> {
                if (pending(d, ObjectiveKind.ATTRIBUTES)) {
                    extra.add(DialogueScreen.Response.of(Messages.get("tutorial.detail.attributes"), pl -> attributes(pl, () -> stepDetail(pl, back))));
                }
                if (pending(d, ObjectiveKind.EQUIP) && rt.hooks().items() != null) {
                    extra.add(DialogueScreen.Response.of(Messages.get("tutorial.detail.equipment"), this::openEquipment));
                }
            }
            case QUEST -> {
                Objective q = m.pending(d).stream().filter(o -> o.kind() == ObjectiveKind.QUEST_ACCEPT).findFirst().orElse(null);
                if (q != null && rt.hooks().npcs() == null && rt.hooks().quests() != null) {
                    extra.add(DialogueScreen.Response.of(Messages.get("tutorial.detail.accept_quest"), pl -> {
                        QuestService quests = rt.hooks().quests();
                        if (quests != null && quests.accept(pl, q.target()).ok()) click(pl);
                        else deny(pl);
                        stepDetail(pl, back);
                    }));
                }
            }
            default -> {
            }
        }
        for (DialogueScreen.Response r : extra) b.response(r);
        b.response(DialogueScreen.Response.of(Messages.get("tutorial.detail.menu"), pl -> menu(pl, back)));
        b.response(DialogueScreen.Response.of(Messages.get("tutorial.detail.close"), this::close));
        if (back != null) b.onClose(pl -> menu(pl, back));
        b.build().show();
    }

    private boolean pending(TutorialData d, ObjectiveKind kind) {
        return rt.machine().pending(d).stream().anyMatch(o -> o.kind() == kind);
    }

    /** Equipment window for the growth step (the ui module owns the general entry point). */
    public void openEquipment(Player p) {
        PlayerSession s = session(p);
        ItemService items = rt.hooks().items();
        if (s == null || items == null) return;
        TutorialData d = rt.peek(s);
        if (d.status() != Status.ACTIVE || d.step != StepId.GROWTH || !pending(d, ObjectiveKind.EQUIP)) {
            deny(p);
            Messages.send(p, "tutorial.cmd.equipment_unavailable");
            return;
        }
        close(p);
        items.openEquipment(p);
    }

    // ------------------------------------------------------------------ main menu

    public void menu(Player p) {
        menu(p, null);
    }

    /** Main menu; {@code back} (may be null) is where the back button / Escape returns (hub, NPC dialogue). */
    public void menu(Player p, Runnable back) {
        PlayerSession s = session(p);
        if (s == null) return;
        TutorialData d = rt.peek(s);
        TutorialSettings set = rt.settings(s);
        TutorialMachine m = rt.machine();
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        switch (d.status()) {
            case NONE -> opts.add(option("gui/tutorial/start", "gui/quest/available", Material.WRITABLE_BOOK,
                    Messages.get("tutorial.menu.start"), null, tip("tutorial.menu.start_tip"), this::offer));
            case ACTIVE -> opts.add(option("gui/tutorial/" + d.step.id(), "gui/quest/progress", Material.COMPASS,
                    Messages.get("tutorial.menu.current"), Messages.get(d.step.langKey()), tip("tutorial.menu.current_tip"), pl -> stepDetail(pl, back)));
            default -> opts.add(option("gui/tutorial/done", "gui/quest/completed", Material.BOOK,
                    Messages.get("tutorial.menu.finished"), Messages.get(d.status() == Status.SKIPPED ? "tutorial.menu.state_skipped" : "tutorial.menu.state_completed"),
                    tip("tutorial.menu.finished_tip"), pl -> stepDetail(pl, back)));
        }
        opts.add(option("gui/tutorial/steps", "gui/quest/tutorial", Material.MAP, Messages.get("tutorial.menu.steps"),
                Messages.get("tutorial.menu.steps_value", Text.ph("total", m.plan().size())), tip("tutorial.menu.steps_tip"), pl -> steps(pl, back)));
        long seen = rt.allTips().stream().filter(t -> d.tips.contains(t.id())).count();
        opts.add(option("gui/tutorial/tip", "gui/info", Material.PAPER, Messages.get("tutorial.menu.tips"),
                Messages.get("tutorial.menu.count", Text.ph("count", seen), Text.ph("total", rt.allTips().size())), tip("tutorial.menu.tips_tip"),
                pl -> tips(pl, back)));
        opts.add(toggle(set.tips, Messages.get("tutorial.menu.tips_toggle"), tip("tutorial.menu.tips_toggle_tip"), pl -> {
            PlayerSession now = session(pl);
            if (now != null) rt.saveSettings(now, x -> x.tips = !x.tips);
            click(pl);
            menu(pl, back);
        }));
        opts.add(toggle(set.guidance, Messages.get("tutorial.menu.guidance_toggle"), tip("tutorial.menu.guidance_toggle_tip"), pl -> {
            PlayerSession now = session(pl);
            if (now != null) rt.saveSettings(now, x -> x.guidance = !x.guidance);
            click(pl);
            menu(pl, back);
        }));
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        if (rt.hooks().attributes() != null) {
            opts.add(option("gui/tutorial/attributes", "gui/feature/character", Material.EXPERIENCE_BOTTLE, Messages.get("tutorial.menu.attributes"),
                    Messages.get("tutorial.menu.points", Text.ph("points", ap.unspent)), tip("tutorial.menu.attributes_tip"),
                    pl -> attributes(pl, () -> menu(pl, back))));
        }
        if (!d.status().finished()) {
            opts.add(option("gui/tutorial/skip", "gui/cancel", Material.BARRIER, Messages.get("tutorial.menu.skip"), null,
                    tip("tutorial.menu.skip_tip"), pl -> skipConfirm(pl, () -> menu(pl, back))));
        }
        new ChoiceScreen(p, FRAME, Messages.get("tutorial.menu.title"), menuIntro(s, d), opts,
                back == null ? null : pl -> back.run()).show();
    }

    private Component menuIntro(PlayerSession s, TutorialData d) {
        return switch (d.status()) {
            case NONE -> Messages.get("tutorial.menu.intro_none");
            case ACTIVE -> Messages.get("tutorial.menu.intro_active", Text.ph("pos", rt.machine().plan().position(d.step)),
                    Text.ph("total", rt.machine().plan().size()), Text.ph("step", Messages.get(d.step.langKey())));
            case COMPLETED -> Messages.get("tutorial.menu.intro_completed");
            case SKIPPED -> Messages.get("tutorial.menu.intro_skipped");
        };
    }

    private static ChoiceScreen.Option option(String model, String fallback, Material mat, Component label, Component value,
                                              List<Component> tooltip, Consumer<Player> pick) {
        return new ChoiceScreen.Option(TutorialArt.icon(mat, label, tooltip, model, fallback), label, value, tooltip, pick);
    }

    private static ChoiceScreen.Option toggle(boolean on, Component label, List<Component> tooltip, Consumer<Player> pick) {
        ItemStack icon = TutorialArt.icon(on ? Material.LIME_DYE : Material.GRAY_DYE, label, tooltip, on ? "gui/toggle_on" : "gui/toggle_off");
        return new ChoiceScreen.Option(icon, label, Messages.get(on ? "tutorial.menu.on" : "tutorial.menu.off"), tooltip, pick);
    }

    // ------------------------------------------------------------------ step list

    public void steps(Player p) {
        steps(p, null);
    }

    /** Step list; {@code back} is the menu's own way back, preserved when returning to the menu. */
    public void steps(Player p, Runnable back) {
        PlayerSession s = session(p);
        if (s == null) return;
        TutorialData d = rt.peek(s);
        TutorialMachine m = rt.machine();
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        for (TutorialPlan.Step step : m.plan().steps()) {
            String state = stepState(d, step.id());
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Messages.get("tutorial.step." + step.id().id() + ".hint"));
            opts.add(option("gui/tutorial/" + step.id().id(), state.equals("done") ? "gui/quest/completed" : state.equals("current")
                            ? "gui/quest/progress" : "gui/quest/tutorial", Material.MAP,
                    Messages.get("tutorial.list.step", Text.ph("pos", m.plan().position(step.id())), Text.ph("step", Messages.get(step.id().langKey()))),
                    Messages.get("tutorial.list.state." + state), tooltip, pl -> stepInfo(pl, step.id(), back)));
        }
        new ChoiceScreen(p, FRAME, Messages.get("tutorial.list.title"), Messages.get("tutorial.list.intro"), opts, pl -> menu(pl, back)).show();
    }

    /** done, current, todo, skipped. */
    private String stepState(TutorialData d, StepId step) {
        return switch (d.status()) {
            case COMPLETED -> "done";
            case SKIPPED -> "skipped";
            case NONE -> "todo";
            case ACTIVE -> d.step == null ? "todo" : step.compareTo(d.step) < 0 ? "done" : step == d.step ? "current" : "todo";
        };
    }

    private void stepInfo(Player p, StepId step, Runnable back) {
        PlayerSession s = session(p);
        if (s == null) return;
        TutorialData d = rt.peek(s);
        TutorialMachine m = rt.machine();
        if (d.status() == Status.ACTIVE && d.step == step) {
            stepDetail(p, back);
            return;
        }
        List<Component> text = new ArrayList<>();
        text.add(Messages.get("tutorial.step." + step.id() + ".text"));
        boolean done = stepState(d, step).equals("done");
        TutorialPlan.Step planned = m.plan().step(step).orElse(null);
        if (planned != null) {
            text.add(Component.empty());
            for (Objective o : planned.objectives()) {
                Component line = rt.text().objective(s, m, d, o);
                text.add(Messages.get(done ? "tutorial.check.done" : "tutorial.check.open", Text.ph("text", line)));
            }
        }
        DialogueScreen.builder(p).frame(FRAME)
                .speaker(Messages.get(step.langKey()))
                .role(Messages.get("tutorial.list.state." + stepState(d, step)))
                .text(lines(text))
                .response(DialogueScreen.Response.of(Messages.get("tutorial.detail.back"), pl -> steps(pl, back)))
                .onClose(pl -> steps(pl, back))
                .build().show();
    }

    // ------------------------------------------------------------------ tips

    public void tips(Player p) {
        tips(p, null);
    }

    /** Tip list; {@code back} is the menu's own way back, preserved when returning to the menu. */
    public void tips(Player p, Runnable back) {
        PlayerSession s = session(p);
        if (s == null) return;
        TutorialData d = rt.peek(s);
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        for (TipDef t : rt.allTips()) {
            boolean seen = d.tips.contains(t.id());
            if (seen) {
                opts.add(option(t.icon() == null ? "gui/tutorial/tip" : t.icon(), "gui/info", Material.PAPER, Text.mm(t.title()), null,
                        List.of(Text.mm(t.toast())), pl -> tipDetail(pl, t, pl2 -> tips(pl2, back))));
            } else {
                opts.add(option("gui/tutorial/tip_locked", "gui/slot_locked", Material.GRAY_DYE, Messages.get("tutorial.tips.locked"), null,
                        tip("tutorial.tips.trigger." + t.trigger().name().toLowerCase(java.util.Locale.ROOT)), TutorialScreens::deny));
            }
        }
        new ChoiceScreen(p, FRAME, Messages.get("tutorial.tips.title"), Messages.get("tutorial.tips.intro"), opts, pl -> menu(pl, back)).show();
    }

    public void tipDetail(Player p, TipDef t, Consumer<Player> back) {
        List<Component> text = new ArrayList<>();
        for (String l : t.lines()) text.add(Text.mm(l));
        DialogueScreen.Builder b = DialogueScreen.builder(p).frame(FRAME)
                .speaker(Text.mm(t.title()))
                .role(Messages.get("tutorial.tips.role"))
                .text(lines(text));
        if (back != null) {
            b.response(DialogueScreen.Response.of(Messages.get("tutorial.detail.back"), back));
            b.onClose(back);
        } else {
            b.response(DialogueScreen.Response.of(Messages.get("tutorial.detail.close"), this::close));
        }
        b.build().show();
    }

    // ------------------------------------------------------------------ attributes

    /** Spends attribute points one at a time ({@link AttributeService#allocate} checks the balance). */
    public void attributes(Player p, Runnable back) {
        PlayerSession s = session(p);
        AttributeService attrs = rt.hooks().attributes();
        if (s == null || attrs == null) return;
        AttributePoints ap = s.character().peek(ProfileService.ATTRIBUTES);
        ClassService classes = rt.hooks().classes();
        Stat main = classes == null || s.classId() == null ? null : classes.mainStat(s.classId());
        List<ChoiceScreen.Option> opts = new ArrayList<>();
        for (Stat st : PRIMARY) {
            int spent = allocated(ap, st);
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Messages.get("tutorial.attributes.desc." + st.id()));
            if (st == main) tooltip.add(Messages.get("tutorial.attributes.main_note"));
            tooltip.add(Messages.get(ap.unspent > 0 ? "tutorial.attributes.click" : "tutorial.attributes.no_points",
                    Text.ph("points", ap.unspent)));
            Component label = Messages.get(st == main ? "tutorial.attributes.label_main" : "tutorial.attributes.label",
                    Text.ph("stat", Messages.get(st.langKey())));
            Component value = Messages.get("tutorial.attributes.value", Text.ph("value", (int) Math.round(s.stat(st))), Text.ph("spent", spent));
            opts.add(option("gui/stat/" + st.id(), "gui/feature/character", Material.EXPERIENCE_BOTTLE, label, value, tooltip, pl -> {
                PlayerSession now = session(pl);
                AttributeService a = rt.hooks().attributes();
                if (now == null || a == null || !a.allocate(now, st, 1)) {
                    deny(pl);
                    Messages.send(pl, "tutorial.attributes.none_left");
                } else {
                    pl.playSound(Sound.sound(org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, Sound.Source.MASTER, 0.5f, 1.4f));
                }
                attributes(pl, back);
            }));
        }
        Component title = Messages.get("tutorial.attributes.title", Text.ph("points", ap.unspent));
        new ChoiceScreen(p, FRAME, title, Messages.get("tutorial.attributes.intro"), opts, back == null ? null : pl -> back.run()).show();
    }

    private static int allocated(AttributePoints ap, Stat st) {
        return switch (st) {
            case STRENGTH -> ap.strength;
            case DEXTERITY -> ap.dexterity;
            case INTELLIGENCE -> ap.intelligence;
            case VITALITY -> ap.vitality;
            case SPIRIT -> ap.spirit;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ guide NPC

    /** The guide's line about the current step (choice added to the guide NPC's greeting). */
    public void guideTalk(Player p) {
        PlayerSession s = session(p);
        if (s == null) return;
        TutorialData d = rt.peek(s);
        if (d.status() != Status.ACTIVE || d.step == null) return;
        var npcs = rt.hooks().npcs();
        var def = npcs == null ? null : npcs.npc(rt.config().guideNpc()).orElse(null);
        gg.resona.hud.dialogue.Scene.Builder b = gg.resona.hud.dialogue.Scene.builder()
                .speaker(def == null ? Messages.get("tutorial.voice.guide.speaker") : Text.mm(Text.escape(def.name())))
                .place(def == null ? null : Text.mm(Text.escape(def.role())))
                .portrait(def == null || def.portrait() == null ? rt.config().guideNpc() : def.portrait())
                .text(Messages.get("tutorial.voice.guide." + d.step.id()))
                .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("tutorial.voice.guide.ok"), this::close))
                .choice(gg.resona.hud.dialogue.Scene.Choice.of(Messages.get("tutorial.voice.guide.detail"), this::stepDetail));
        // inside the guide's conversation the box keeps its anchor; opened on its own it follows the guide
        if (!gg.resona.hud.dialogue.HudDialogues.talking(p) && npcs != null) {
            var e = npcs.entity(rt.config().guideNpc());
            if (e != null && e.isValid()) b.anchor(e, false);
        }
        gg.resona.hud.dialogue.HudDialogues.present(p, b.build());
    }
}
