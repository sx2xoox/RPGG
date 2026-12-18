package gg.resona.progression.paragon;

import gg.resona.combat.Combatant;
import gg.resona.combat.DamageRequest;
import gg.resona.combat.DamageResult;
import gg.resona.combat.DamageType;
import gg.resona.combat.Element;
import gg.resona.combat.event.CombatKillEvent;
import gg.resona.combat.event.RpgDamageEvent;
import gg.resona.combat.event.RpgPostDamageEvent;
import gg.resona.profile.PlayerSession;
import gg.resona.progression.Ctx;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.Map;

/**
 * Combat side of the keystones. Multipliers apply to damage dealt by a player with a lit keystone (all lit keystones
 * multiply). Hunt flow keeps its stacks in a session attachment: a kill adds a stack and refreshes the timer, one hit
 * taking at least {@code break_fraction} of max health clears them.
 */
public final class KeystoneListener implements Listener {

    private static final PlayerSession.Attachment<Hunt> HUNT = new PlayerSession.Attachment<>("progression.hunt", Hunt.class);

    static final class Hunt {
        int stacks;
        long until;
    }

    private final Ctx ctx;
    private final ParagonService paragon;

    public KeystoneListener(Ctx ctx, ParagonService paragon) {
        this.ctx = ctx;
        this.paragon = paragon;
    }

    private PlayerSession session(Combatant c) {
        if (c == null || !c.isPlayer() || !(c.entity() instanceof Player p)) return null;
        return ctx.session(p);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDamage(RpgDamageEvent e) {
        DamageRequest r = e.request();
        PlayerSession s = session(r.attacker());
        if (s == null) return;
        Map<Keystone, NodeDef> keys = paragon.keystones(s);
        if (keys.isEmpty()) return;
        DamageType type = r.type();
        if (type == DamageType.TRUE || type == DamageType.ENVIRONMENT || type == DamageType.THORNS) return;
        double mult = 1;
        for (Map.Entry<Keystone, NodeDef> k : keys.entrySet()) {
            NodeDef n = k.getValue();
            mult *= switch (k.getKey()) {
                case FIRST_STRIKE -> {
                    Combatant t = r.target();
                    double max = t.maxHealth();
                    yield KeystoneMath.direct(type) && max > 0
                            ? KeystoneMath.firstStrike(t.health() / max, n.param("threshold"), n.param("bonus"), n.param("penalty")) : 1;
                }
                case BULWARK -> KeystoneMath.direct(type)
                        ? KeystoneMath.bulwark(s.stat(gg.resona.stat.Stat.ARMOR), n.param("armor_per_percent"), n.param("cap")) : 1;
                case LINGERING -> KeystoneMath.lingering(type, n.param("bonus"), n.param("penalty"));
                case SINGLE_NOTE -> {
                    Element dom = KeystoneMath.dominant(s::stat);
                    yield KeystoneMath.singleNote(r.element(), dom, n.param("bonus"), n.param("penalty"));
                }
                case HUNT_FLOW -> {
                    Hunt h = s.attachment(HUNT);
                    yield h == null || h.until < System.currentTimeMillis() ? 1 : KeystoneMath.huntFlow(h.stacks, n.param("per"));
                }
                case EMPTY_VESSEL -> {
                    double max = s.maxMana();
                    yield max > 0 ? KeystoneMath.emptyVessel(type, s.mana() / max, n.param("threshold"), n.param("bonus"), n.param("penalty")) : 1;
                }
            };
        }
        if (mult != 1) e.amount(Math.max(0, e.amount() * mult));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(CombatKillEvent e) {
        Player killer = e.killer();
        if (killer == null) return;
        PlayerSession s = ctx.session(killer);
        if (s == null) return;
        NodeDef n = paragon.keystones(s).get(Keystone.HUNT_FLOW);
        if (n == null) return;
        Hunt h = s.attachment(HUNT, Hunt::new);
        long now = System.currentTimeMillis();
        if (h.until < now) h.stacks = 0;
        h.stacks = Math.min((int) n.param("stacks"), h.stacks + 1);
        h.until = now + (long) (n.param("seconds") * 1000);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHurt(RpgPostDamageEvent e) {
        DamageResult res = e.result();
        if (!res.applied()) return;
        PlayerSession s = session(res.request().target());
        if (s == null) return;
        Hunt h = s.attachment(HUNT);
        if (h == null || h.stacks == 0) return;
        NodeDef n = paragon.keystones(s).get(Keystone.HUNT_FLOW);
        double max = s.maxHealth();
        if (n == null || max <= 0) return;
        if (res.amount() + res.absorbed() >= n.param("break_fraction") * max) {
            h.stacks = 0;
            h.until = 0;
        }
    }

    /** Current hunt-flow stacks (0 when expired). */
    public int huntStacks(PlayerSession s) {
        Hunt h = s.attachment(HUNT);
        return h == null || h.until < System.currentTimeMillis() ? 0 : h.stacks;
    }
}
