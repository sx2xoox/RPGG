package gg.resona.tutorial.runtime;

import gg.resona.core.balance.Balance;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.core.util.Formats;
import gg.resona.item.ItemService;
import gg.resona.item.model.ItemDef;
import gg.resona.profile.LevelService;
import gg.resona.profile.PlayerSession;
import gg.resona.tutorial.TutorialConfig;
import gg.resona.tutorial.data.TutorialData;
import gg.resona.tutorial.data.TutorialSettings;
import gg.resona.tutorial.logic.RewardSchedule;
import gg.resona.tutorial.model.RewardKey;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/**
 * Grants due rewards exactly once: a reward is claimed in the ledger first and released again only when its grant
 * could not run (a module missing), so a later load retries it and nothing is ever paid twice.
 */
final class Rewards {

    private final Hooks hooks;
    private TutorialConfig cfg;

    Rewards(Hooks hooks, TutorialConfig cfg) {
        this.hooks = hooks;
        this.cfg = cfg;
    }

    void config(TutorialConfig cfg) {
        this.cfg = cfg;
    }

    /** Grants every due, unclaimed reward and tells the player what they received. */
    void claimDue(PlayerSession s, TutorialData d) {
        List<RewardKey> pending = RewardSchedule.pending(d, cfg.rewards().onSkip());
        if (pending.isEmpty()) return;
        List<Component> lines = new ArrayList<>();
        withheld = false;
        for (RewardKey k : pending) {
            if (!RewardSchedule.claim(d, k)) continue;
            boolean ok;
            try {
                ok = grant(s, d, k, lines);
            } catch (RuntimeException ex) {
                hooks.plugin().getLogger().log(Level.SEVERE, "Tutorial reward " + k.id() + " failed for character " + s.character().id(), ex);
                ok = false;
            }
            if (!ok) RewardSchedule.release(d, k);
        }
        s.character().data().markDirty();
        Player p = s.player();
        if (withheld) Messages.send(p, "tutorial.reward.account_limit");
        if (lines.isEmpty()) return;
        Messages.send(p, "tutorial.reward.head");
        for (Component l : lines) p.sendMessage(Messages.get("tutorial.reward.line", Text.ph("reward", l)));
    }

    /** Set when a gold or item reward was kept back by the account cap during the current claim pass. */
    private boolean withheld;

    private boolean grant(PlayerSession s, TutorialData d, RewardKey k, List<Component> lines) {
        TutorialConfig.Rewards r = cfg.rewards();
        return switch (k) {
            case STARTER -> r.starterGold() <= 0 || !paidAllowed(s) || gold(s, r.starterGold(), "tutorial:starter", lines);
            case TRAINING -> trainingXp(s, r.trainingToLevel(), lines);
            case EQUIP -> r.equipItem() == null || !paidAllowed(s) || equip(s, d, lines);
            case COMPLETE -> {
                // both parts or neither: a released claim is retried and must not pay the gold twice
                if (r.completeGold() > 0 && hooks.wallet() == null) yield false;
                if (!r.completeItems().isEmpty() && hooks.items() == null) yield false;
                if ((r.completeGold() > 0 || !r.completeItems().isEmpty()) && !paidAllowed(s)) yield true;
                // items first: a deposit cannot fail half-way, a give could throw before anything is paid
                yield items(s, r.completeItems(), lines) && gold(s, r.completeGold(), "tutorial:complete", lines);
            }
        };
    }

    /**
     * Account cap ({@code rewards.account-characters}): false = this character gets no tutorial gold or items, the
     * reward counts as claimed and the player is told once.
     */
    private boolean paidAllowed(PlayerSession s) {
        TutorialSettings set = s.account().get(TutorialRuntime.SETTINGS);
        if (set.paidCharacters == null) set.paidCharacters = new java.util.HashSet<>();
        if (RewardSchedule.accountAllows(set.paidCharacters, s.character().id(), cfg.rewards().accountCharacters())) return true;
        withheld = true;
        return false;
    }

    private boolean gold(PlayerSession s, long amount, String reason, List<Component> lines) {
        if (amount <= 0) return true;
        WalletService w = hooks.wallet();
        if (w == null) return false;
        w.deposit(s, Currency.GOLD, amount, reason);
        lines.add(Messages.get("tutorial.reward.gold", Text.ph("amount", Formats.integer(amount))));
        return true;
    }

    /** Experience up to the start of {@code toLevel}; nothing when the character is already there. */
    private boolean trainingXp(PlayerSession s, int toLevel, List<Component> lines) {
        if (toLevel <= 1 || s.level() >= toLevel) return true;
        LevelService levels = hooks.plugin().levels();
        long need = -s.character().xp();
        for (int l = s.level(); l < toLevel && l < Balance.MAX_LEVEL; l++) need += Balance.xpToNext(l);
        if (need <= 0) return true;
        long got = levels.grant(s, need, LevelService.Source.EVENT);
        if (got > 0) lines.add(Messages.get("tutorial.reward.xp", Text.ph("amount", Formats.integer(got))));
        return true;
    }

    private boolean equip(PlayerSession s, TutorialData d, List<Component> lines) {
        TutorialConfig.Rewards r = cfg.rewards();
        if (r.equipItem() == null) return true;
        ItemService items = hooks.items();
        if (items == null) return false;
        ItemDef def = items.def(r.equipItem()).orElse(null);
        if (def == null) return false;
        Player p = s.player();
        ItemStack stack = items.generate(def.id(), r.equipItemLevel(), r.equipRarity(), ThreadLocalRandom.current());
        if (r.equipBind()) items.edit(stack, p, m -> m.bind(s.account().uuid()));
        d.equipUid = items.uid(stack).orElse(null);
        items.give(p, stack);
        lines.add(Messages.get("tutorial.reward.item", Text.ph("item", Text.mm(Text.escape(def.name())).color(r.equipRarity().color())),
                Text.ph("amount", 1)));
        return true;
    }

    private boolean items(PlayerSession s, List<TutorialConfig.ItemGrant> grants, List<Component> lines) {
        if (grants.isEmpty()) return true;
        ItemService items = hooks.items();
        if (items == null) return false;
        List<ItemStack> stacks = new ArrayList<>();
        List<Component> names = new ArrayList<>();
        for (TutorialConfig.ItemGrant g : grants) {
            ItemDef def = items.def(g.item()).orElse(null);
            if (def == null) continue;
            stacks.add(items.create(def.id(), g.amount()));
            names.add(Messages.get("tutorial.reward.item", Text.ph("item", Text.mm(Text.escape(def.name()))), Text.ph("amount", g.amount())));
        }
        if (stacks.isEmpty()) return true;
        items.give(s.player(), stacks.toArray(ItemStack[]::new));
        lines.addAll(names);
        return true;
    }
}
