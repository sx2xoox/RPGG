package gg.resona.combat.engine;

import gg.resona.combat.Combatant;
import gg.resona.combat.hook.MainStatResolver;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;
import gg.resona.stat.StatSheet;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.LivingEntity;

import java.util.UUID;
import java.util.function.Supplier;

/** Live view of a player's session as a combatant. Cached per session; never outlives the character. */
public final class PlayerCombatant implements Combatant {

    private final PlayerSession session;
    private final Supplier<MainStatResolver> mainStat;

    public PlayerCombatant(PlayerSession session, Supplier<MainStatResolver> mainStat) {
        this.session = session;
        this.mainStat = mainStat;
    }

    public PlayerSession session() {
        return session;
    }

    @Override
    public LivingEntity entity() {
        return session.player();
    }

    @Override
    public UUID uuid() {
        return session.uuid();
    }

    @Override
    public int level() {
        return session.level();
    }

    @Override
    public StatSheet stats() {
        return session.stats();
    }

    @Override
    public double health() {
        return session.health();
    }

    @Override
    public double maxHealth() {
        return session.maxHealth();
    }

    @Override
    public void setHealth(double value) {
        session.setHealth(value);
    }

    @Override
    public boolean isPlayer() {
        return true;
    }

    @Override
    public MobRank rank() {
        return MobRank.NORMAL;
    }

    @Override
    public double mainStatValue() {
        Stat s = Stat.STRENGTH;
        MainStatResolver r = mainStat.get();
        if (r != null) {
            Stat resolved = r.mainStat(session);
            if (resolved != null) s = resolved;
        }
        return session.stat(s);
    }

    @Override
    public double controlResistance() {
        return 0;
    }

    @Override
    public Component displayName() {
        return Component.text(session.player().getName());
    }

    @Override
    public String typeId() {
        return "player";
    }

    @Override
    public boolean isAlive() {
        return session.hasCharacter() && !session.isDead() && session.player().isOnline() && !session.player().isDead();
    }
}
