package gg.resona.adventure.event;

import gg.resona.adventure.Adv;
import gg.resona.adventure.model.EventParams;
import gg.resona.adventure.model.WorldEventDef;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.mob.MobView;
import gg.resona.mob.SpawnOptions;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

import java.util.UUID;

/**
 * 희귀 괴물 출현: one named champion shows up somewhere in the zone for a limited time. The compass follows it. It
 * drops its own loot like any mob; the event adds the shared reward for everyone who fought it. If nobody brings it
 * down in time it wanders off.
 */
final class RareMonsterEvent extends ActiveEvent {

    private final EventParams.RareMonster p;
    private UUID rare;
    private Component name = Component.empty();
    private boolean killed;

    RareMonsterEvent(Adv adv, EventDirector director, WorldEventDef def, Location center, String zone, long now) {
        super(adv, director, def, center, zone, now);
        this.p = def.params(EventParams.RareMonster.class);
    }

    @Override
    public boolean start() {
        int lvl = Math.max(1, level + 2);
        SpawnOptions opt = SpawnOptions.builder().tag(tag).zone(adv.mobs().zoneAt(center)).home(center).leash(40)
                .rank(MobRank.CHAMPION).build();
        MobView v = adv.mobs().spawn(p.mob(), center, lvl, opt).orElse(null);
        if (v == null) return false;
        rare = v.entity().getUniqueId();
        mobs.add(rare);
        name = Text.mm(v.name());
        center.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, center.clone().add(0, 1, 0), 40, 0.6, 1, 0.6, 0.03);
        return true;
    }

    @Override
    public Component title() {
        return Messages.get("adventure.event.type.rare_monster_named", Text.ph("name", name));
    }

    @Override
    protected Entity markerEntity() {
        return rare == null ? null : Bukkit.getEntity(rare);
    }

    @Override
    public Location markerLocation() {
        Entity e = markerEntity();
        return e != null && e.isValid() ? e.getLocation() : center.clone();
    }

    @Override
    public Component status() {
        Entity e = markerEntity();
        if (e instanceof LivingEntity le && le.isValid()) {
            double max = le.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
            return Messages.get("adventure.event.status.rare_monster", Text.ph("hp", (int) Math.ceil(le.getHealth() * 100 / Math.max(1, max))));
        }
        return Messages.get("adventure.event.status.rare_monster_gone");
    }

    @Override
    public void onMobGone(UUID mob, boolean wasKilled, long now) {
        super.onMobGone(mob, wasKilled, now);
        if (mob.equals(rare) && wasKilled) killed = true;
    }

    @Override
    public void tick(long now) {
        if (killed) {
            finish(true, "adventure.event.end.success.rare_monster");
            return;
        }
        Entity e = markerEntity();
        if (e == null || !e.isValid() || (e instanceof LivingEntity le && le.isDead())) {
            // unloaded or removed without a kill: it got away
            finish(false, "adventure.event.end.timeout.rare_monster");
            return;
        }
        e.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, e.getLocation().add(0, 0.2, 0), 3, 0.4, 0.05, 0.4, 0.005);
    }
}
