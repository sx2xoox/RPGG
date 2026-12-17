package gg.resona.combat.hook;

import gg.resona.profile.PlayerSession;
import gg.resona.stat.Stat;

/** Supplies the primary stat used for the damage multiplier (class module). Default: STRENGTH. */
@FunctionalInterface
public interface MainStatResolver {
    Stat mainStat(PlayerSession session);
}
