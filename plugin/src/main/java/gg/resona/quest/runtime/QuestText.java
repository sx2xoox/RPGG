package gg.resona.quest.runtime;

import gg.resona.core.economy.Currency;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.npc.NpcService;
import gg.resona.npc.model.NpcDef;
import gg.resona.profile.PlayerSession;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.logic.Progression;
import gg.resona.quest.logic.QuestRules;
import gg.resona.quest.logic.RewardPlan;
import gg.resona.quest.model.Objective;
import gg.resona.quest.model.QuestDef;
import gg.resona.quest.model.QuestType;
import gg.resona.quest.model.RewardItem;
import gg.resona.quest.model.Stage;
import gg.resona.core.balance.Balance;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Player-facing text of quests: names, objective lines, requirements, rewards. All from {@code lang/ko_kr/quest.yml}. */
public final class QuestText {

    private final QuestEngine engine;

    public QuestText(QuestEngine engine) {
        this.engine = engine;
    }

    public static String typeKey(QuestType t) {
        return switch (t) {
            case MAIN -> "main";
            case TUTORIAL -> "tutorial";
            case SIDE -> "side";
            case DAILY_BOUNTY -> "daily";
            case WEEKLY_BOUNTY -> "weekly";
        };
    }

    /** Title in the colour of its kind. */
    public Component name(QuestDef d) {
        return Messages.get("quest.name." + typeKey(d.type()), Text.ph("title", Text.mm(d.title())));
    }

    public Component plainTitle(QuestDef d) {
        return Text.mm(d.title());
    }

    /**
     * Sidebar tracker header line of a quest: kind symbol, label and colour together (main = gold star glyph and a
     * bold [메인] label), so the main quest reads as main outside the journal too.
     */
    public Component trackerLine(QuestDef d) {
        Component icon = d.type().mainStory() && Glyphs.has("icon.ui.star")
                ? Component.textOfChildren(Glyphs.of("icon.ui.star"), Component.space()) : Component.empty();
        return Messages.get("quest.tracker." + typeKey(d.type()), Text.ph("icon", icon), Text.ph("title", plainTitle(d)));
    }

    /** "메인 1장" / "사이드" / "일일 의뢰" */
    public Component kind(QuestDef d) {
        if (d.type() == QuestType.MAIN && d.chapter() > 0) return Messages.get("quest.kind.main_chapter", Text.ph("chapter", d.chapter()));
        return Messages.get("quest.kind." + typeKey(d.type()));
    }

    public Component npc(@Nullable String id) {
        if (id == null) return Messages.get("quest.npc.none");
        NpcService npcs = engine.deps().npcs();
        NpcDef n = npcs == null ? null : npcs.npc(id).orElse(null);
        return n == null ? Text.mm(Text.escape(id)) : Text.mm(n.name());
    }

    /** "갈대피리 마을 · 브리타" style location hint of an NPC. */
    public Component npcWhere(@Nullable String id) {
        if (id == null) return Messages.get("quest.npc.none");
        NpcService npcs = engine.deps().npcs();
        NpcDef n = npcs == null ? null : npcs.npc(id).orElse(null);
        if (n == null) return npc(id);
        String place = !n.place().isBlank() ? n.place() : n.role();
        if (place.isBlank()) return Text.mm(n.name());
        return Messages.get("quest.npc.where", Text.ph("name", Text.mm(n.name())), Text.ph("place", Text.mm(place)));
    }

    // ------------------------------------------------------------------ objectives

    /** One objective line: done / open / waiting for an earlier one (ordered stages). */
    public Component objective(Stage st, ActiveQuest a, int i) {
        Objective o = st.objectives().get(i);
        int value = a == null ? 0 : a.get(i);
        boolean done = value >= o.count();
        boolean open = a != null && Progression.open(st, a, i);
        Component text = Text.mm(o.text());
        if (done) return Messages.get("quest.objective.done", Text.ph("text", text), Text.ph("check", Glyphs.of("icon.ui.check")));
        String key = !open && st.ordered() ? "quest.objective.waiting" : o.count() > 1 ? "quest.objective.count" : "quest.objective.single";
        return Messages.get(key, Text.ph("text", text), Text.ph("value", Formats.integer(value)), Text.ph("count", Formats.integer(o.count())));
    }

    /** Objective lines of the current stage (all, in order). */
    public List<Component> objectives(QuestDef d, @Nullable ActiveQuest a) {
        Stage st = a == null ? d.stage(0) : Progression.stage(d, a);
        List<Component> out = new ArrayList<>();
        for (int i = 0; i < st.objectives().size(); i++) out.add(objective(st, a, i));
        return out;
    }

    /** Toast after progress: "메아리 들쥐 처치 3/8". */
    public Component progressToast(Objective o, int value) {
        Component text = Text.mm(o.text());
        if (value >= o.count()) return Messages.get("quest.toast.objective_done", Text.ph("text", text));
        return Messages.get("quest.toast.objective", Text.ph("text", text), Text.ph("value", Formats.integer(value)),
                Text.ph("count", Formats.integer(o.count())));
    }

    // ------------------------------------------------------------------ state

    public Component block(QuestRules.Block b, QuestDef d) {
        return Messages.get("quest.block." + b.name().toLowerCase(Locale.ROOT),
                Text.ph("level", d.requires().level()), Text.ph("max", d.requires().maxLevel()),
                Text.ph("title", plainTitle(d)), Text.ph("limit", engine.config().maxActive()));
    }

    public Component accept(QuestEngine.AcceptResult r, QuestDef d) {
        return Messages.get("quest.accept." + r.name().toLowerCase(Locale.ROOT), Text.ph("title", plainTitle(d)),
                Text.ph("level", d.requires().level()), Text.ph("limit", engine.config().maxActive()));
    }

    public Component turnIn(QuestEngine.TurnInResult r, QuestDef d) {
        return Messages.get("quest.turnin." + r.name().toLowerCase(Locale.ROOT), Text.ph("title", plainTitle(d)),
                Text.ph("npc", npc(d.turnIn())));
    }

    public Component timeLeft(long millis) {
        return Messages.get("quest.time_left", Text.ph("time", Formats.duration(Math.max(0, millis / 1000))));
    }

    // ------------------------------------------------------------------ rewards

    /** Reward lines for tooltips and the completion message (XP and gold at the level they are paid at). */
    public List<Component> rewards(PlayerSession s, QuestDef d, @Nullable ActiveQuest a, boolean includeItems) {
        List<Component> out = new ArrayList<>();
        RewardPlan.Payout p = RewardPlan.payout(d.rewards(), engine.payoutLevel(d, a), Balance::xpToNext);
        if (p.xp() > 0) out.add(Messages.get("quest.reward.xp", Text.ph("amount", Formats.integer(p.xp()))));
        if (p.gold() > 0) out.add(currency(Currency.GOLD, p.gold()));
        if (p.tokens() > 0) out.add(currency(Currency.BOUNTY_TOKEN, p.tokens()));
        if (includeItems) {
            for (RewardItem r : d.rewards().items()) out.add(item(r));
            if (!d.rewards().choice().isEmpty()) {
                out.add(Messages.get("quest.reward.choice", Text.ph("count", engine.choices(s, d).size())));
            }
        }
        for (Map.Entry<String, Integer> e : d.rewards().reputation().entrySet()) out.add(reputation(e.getKey(), e.getValue()));
        for (String t : d.rewards().titles()) out.add(Messages.get("quest.reward.title", Text.ph("title", titleName(t))));
        return out;
    }

    public Component currency(Currency c, long amount) {
        return Messages.get("quest.reward.currency", Text.ph("icon", Glyphs.of("icon.currency." + c.id())),
                Text.ph("amount", Formats.integer(amount)), Text.ph("currency", Messages.get("currency." + c.id())));
    }

    public Component item(RewardItem r) {
        ItemService items = engine.deps().items();
        ItemDef def = items == null ? null : items.def(r.item()).orElse(null);
        Component name = def == null ? Text.mm(Text.escape(r.item())) : Text.mm(def.name());
        if (r.amount() > 1) return Messages.get("quest.reward.item_amount", Text.ph("item", name), Text.ph("amount", r.amount()));
        return Messages.get("quest.reward.item", Text.ph("item", name));
    }

    public Component reputation(String faction, int amount) {
        return Messages.get(amount >= 0 ? "quest.reward.reputation" : "quest.reward.reputation_loss",
                Text.ph("faction", factionName(faction)), Text.ph("amount", Formats.integer(Math.abs(amount))));
    }

    public static Component factionName(String id) {
        String key = "quest.faction." + id;
        return Messages.has(key) ? Messages.get(key) : Text.mm(Text.escape(id));
    }

    public static Component titleName(String id) {
        String key = "quest.title_name." + id;
        return Messages.has(key) ? Messages.get(key) : Text.mm(Text.escape(id));
    }

    /** Lore paragraphs wrapped to the tooltip width. */
    public static List<Component> wrapLore(List<String> paragraphs, String lineKey, int width) {
        List<Component> out = new ArrayList<>();
        for (String p : paragraphs) {
            for (String line : gg.resona.item.render.TextWrap.wrap(Text.plain(Text.mm(p)), width)) {
                out.add(Messages.item(lineKey, Text.ph("text", line)));
            }
        }
        return out;
    }
}
