package gg.resona.adventure.variant;

import gg.resona.adventure.Adv;
import gg.resona.adventure.data.AdventureAccount;
import gg.resona.adventure.data.AdventureData;
import gg.resona.adventure.logic.VariantRules;
import gg.resona.adventure.model.VariantDef;
import gg.resona.combat.Contributions;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.hud.Toast;
import gg.resona.mob.MobView;
import gg.resona.mob.hook.VariantHook;
import gg.resona.mob.model.MobDef;
import gg.resona.mob.model.SpawnGroupDef;
import gg.resona.profile.PlayerSession;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Monster variants: at a natural spawn of a base mob, a variant may take its place (own definition: name, look, drops,
 * codex entry). One variant per spawn group at a time and a cooldown per group keep them rare; kills are logged on the
 * account and reported as {@code INTERACT variant:<id>} for achievements.
 */
public final class VariantService implements VariantHook {

    private static final String TEAM_PREFIX = "resona_adv_";

    private final Adv adv;
    private Map<String, List<VariantDef>> byBase = Map.of();
    private final Map<String, Long> lastInGroup = new HashMap<>();
    private final Map<String, Set<UUID>> aliveInGroup = new HashMap<>();
    private long lastServerAnnounce;

    public VariantService(Adv adv) {
        this.adv = adv;
        reload();
    }

    public void reload() {
        Map<String, List<VariantDef>> m = new HashMap<>();
        for (VariantDef v : adv.variants.all()) m.computeIfAbsent(v.base(), k -> new ArrayList<>()).add(v);
        byBase = m;
    }

    public List<VariantDef> of(String base) {
        return byBase.getOrDefault(base, List.of());
    }

    @Override
    public MobDef substitute(MobDef base, SpawnGroupDef group, RandomGenerator rng) {
        List<VariantDef> vs = byBase.get(base.id());
        if (vs == null || vs.isEmpty()) return base;
        long now = System.currentTimeMillis();
        Set<UUID> alive = aliveInGroup.computeIfAbsent(group.id(), k -> new HashSet<>());
        alive.removeIf(id -> {
            Entity e = Bukkit.getEntity(id);
            return e == null || !e.isValid() || (e instanceof LivingEntity le && le.isDead());
        });
        if (!VariantRules.allowed(alive.size(), lastInGroup.getOrDefault(group.id(), 0L),
                adv.config.variantGroupCooldown() * 1000L, now)) return base;
        for (VariantDef v : vs) {
            if (!VariantRules.roll(v.chance(), adv.config.variantChanceMultiplier(), rng.nextDouble())) continue;
            MobDef d = adv.mobs().def(v.id()).orElse(null);
            if (d != null) {
                lastInGroup.put(group.id(), now);
                return d;
            }
        }
        return base;
    }

    @Override
    public void spawned(MobView mob, MobDef base) {
        VariantDef v = adv.variants.find(mob.mobId()).orElse(null);
        if (v == null) return;
        LivingEntity e = mob.entity();
        if (mob.group() != null) aliveInGroup.computeIfAbsent(mob.group(), k -> new HashSet<>()).add(e.getUniqueId());
        look(e, v);
        announce(mob, v);
    }

    /** Outlines the variant's own body in its colour (also used by the admin spawn command). */
    public void look(LivingEntity e, VariantDef v) {
        NamedTextColor c = v.glow() == null ? null : NamedTextColor.NAMES.value(v.glow());
        if (c != null) adv.mobs().glow(e, org.bukkit.Color.fromRGB(c.value()));
    }

    /** Removes the glow teams older versions left in scoreboard.dat (variants glow through their own body now). */
    public static void clearTeams() {
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Team t : Set.copyOf(main.getTeams())) if (t.getName().startsWith(TEAM_PREFIX)) t.unregister();
    }

    private void announce(MobView mob, VariantDef v) {
        Location at = mob.entity().getLocation();
        switch (v.announce()) {
            case LOCAL -> {
                for (Player p : at.getWorld().getNearbyPlayers(at, 48)) {
                    adv.toast(p, Toast.Kind.WARN, Messages.get("adventure.variant.nearby", Text.ph("name", Text.mm(mob.name()))), "adv:var");
                }
            }
            case SERVER -> {
                long now = System.currentTimeMillis();
                if (now - lastServerAnnounce < adv.config.variantServerCooldown() * 1000L) {
                    for (Player p : at.getWorld().getNearbyPlayers(at, 48)) {
                        adv.toast(p, Toast.Kind.WARN, Messages.get("adventure.variant.nearby", Text.ph("name", Text.mm(mob.name()))), "adv:var");
                    }
                    return;
                }
                lastServerAnnounce = now;
                String zone = adv.zoneId(at);
                var zn = zone == null ? net.kyori.adventure.text.Component.empty()
                        : adv.zones().zone(zone).map(z -> adv.zones().displayName(z)).orElse(net.kyori.adventure.text.Component.empty());
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (adv.session(p) != null) Messages.send(p, "adventure.variant.server", Text.ph("name", Text.mm(mob.name())), Text.ph("zone", zn));
                }
            }
            default -> {
            }
        }
    }

    /**
     * A custom mob died with credit: logs variants (account) and rares (character) for every eligible fighter, plus
     * {@code extra} (the event's eligible players and nearby party members, so support play logs the kill too).
     */
    public void onKill(MobView victim, Contributions contributions, Player killer, Set<UUID> extra) {
        boolean variant = adv.variants.contains(victim.mobId());
        MobDef def = adv.mobs().def(victim.mobId()).orElse(null);
        boolean rare = def != null && def.tags().contains("rare");
        if (!variant && !rare) return;
        Set<UUID> who = new HashSet<>(contributions.eligible(0.10));
        if (killer != null) who.add(killer.getUniqueId());
        if (extra != null) who.addAll(extra);
        for (UUID id : who) {
            Player p = Bukkit.getPlayer(id);
            PlayerSession s = adv.session(p);
            if (s == null) continue;
            Map<String, String> ctx = new HashMap<>();
            ctx.put("zone", String.valueOf(victim.zone()));
            if (variant) {
                VariantDef v = adv.variants.get(victim.mobId());
                AdventureAccount a = adv.account(s);
                boolean first = a.variants.putIfAbsent(v.id(), System.currentTimeMillis()) == null;
                a.variantKills.merge(v.id(), 1, Integer::sum);
                ctx.put("kind", v.kind().name().toLowerCase(Locale.ROOT));
                ctx.put("base", v.base());
                ctx.put("announce", v.announce().name().toLowerCase(Locale.ROOT));
                if (first) {
                    adv.toast(p, Toast.Kind.ACHIEVE, Messages.get("adventure.variant.first_kill", Text.ph("name", Text.mm(victim.name()))), "adv:var");
                }
                Adv.activity(p, "variant:" + v.id(), ctx);
                Adv.activity(p, "variant_" + ctx.get("kind") + ":" + v.id(), ctx);
            }
            if (rare) {
                AdventureData d = adv.data(s);
                d.rares.add(victim.mobId());
                Adv.activity(p, "rare:" + victim.mobId(), ctx);
            }
        }
    }

    public int variantsAlive() {
        int n = 0;
        for (Set<UUID> s : aliveInGroup.values()) n += s.size();
        return n;
    }
}
