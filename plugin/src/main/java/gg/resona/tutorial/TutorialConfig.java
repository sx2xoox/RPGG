package gg.resona.tutorial;

import gg.resona.item.model.Rarity;
import gg.resona.tutorial.logic.PlanSpec;
import gg.resona.tutorial.logic.ReminderPolicy;
import gg.resona.tutorial.model.RewardKey;
import org.bukkit.Particle;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/** Settings from {@code modules/tutorial.yml}. Cross references (items, quest, mob, anchors) are checked by the content validator. */
public record TutorialConfig(
        boolean autoOffer,
        int maxOffers,
        String guideNpc,
        String startAnchor,
        int startDelayTicks,
        Intro intro,
        Trail trail,
        Training training,
        boolean attributes,
        boolean equip,
        Quest quest,
        Rewards rewards,
        ReminderPolicy reminders,
        int tipDelayTicks,
        long tipToastMillis) {

    /** One intro scene: titles {@code tutorial.intro.<id>.title/subtitle}, camera on an anchor. */
    public record Scene(String id, String look, double lookHeight, String panFrom, int ticks) {
    }

    public record Intro(List<Scene> scenes, int minTicksBeforeSkip) {
    }

    public record Trail(Particle particle, int intervalTicks, double spacing, double length, double minDistance) {
    }

    public record Dodge(int count, String mob, String ability, int level, double hpScale, double damageScale, double leash,
                        double[] offset, int maxActive) {
    }

    public record Training(String zone, String anchor, int dummyHits, boolean maintainDummies, String dummyPrefix,
                           int dummyLevel, int dummyCheckSeconds, boolean stance, List<Integer> skillSlots, Dodge dodge) {
    }

    public record Quest(String main, Set<String> departTypes, String departAnchor) {
    }

    public record ItemGrant(String item, int amount) {
    }

    public record Rewards(long starterGold, int trainingToLevel, String equipItem, Rarity equipRarity, int equipItemLevel,
                          boolean equipBind, long completeGold, List<ItemGrant> completeItems, Set<RewardKey> onSkip,
                          int accountCharacters) {
    }

    public PlanSpec planSpec() {
        return new PlanSpec(!intro.scenes().isEmpty(), training.dummyHits(), training.stance(), training.skillSlots(),
                training.dodge().count(), attributes, equip, quest.main(), !quest.departTypes().isEmpty());
    }

    public static TutorialConfig load(YamlConfiguration y, Logger log) {
        List<Scene> scenes = new ArrayList<>();
        for (Map<?, ?> m : y.getMapList("intro.scenes")) {
            String id = str(m.get("id"), "");
            if (!id.matches("[a-z0-9_]+")) {
                log.warning("modules/tutorial.yml intro.scenes: scene without a valid id skipped");
                continue;
            }
            scenes.add(new Scene(id, str(m.get("look"), ""), num(m.get("look-height"), 0), str(m.get("pan-from"), ""),
                    (int) Math.clamp(num(m.get("ticks"), 100), 40, 400)));
        }
        Intro intro = new Intro(scenes, Math.max(0, y.getInt("intro.min-ticks-before-skip", 20)));

        Particle particle = Particle.END_ROD;
        String pn = y.getString("guide.trail.particle", "end_rod");
        try {
            Particle p = Particle.valueOf(pn.trim().toUpperCase(Locale.ROOT));
            if (p.getDataType() == Void.class) particle = p;
            else log.warning("modules/tutorial.yml guide.trail.particle '" + pn + "' needs data; using end_rod");
        } catch (IllegalArgumentException e) {
            log.warning("modules/tutorial.yml guide.trail.particle '" + pn + "' unknown; using end_rod");
        }
        Trail trail = new Trail(particle, Math.max(2, y.getInt("guide.trail.interval-ticks", 10)),
                Math.clamp(y.getDouble("guide.trail.spacing", 1.5), 0.5, 4), Math.clamp(y.getDouble("guide.trail.length", 12), 2, 32),
                Math.max(1, y.getDouble("guide.trail.min-distance", 5)));

        List<Double> off = y.getDoubleList("training.dodge.offset");
        double[] offset = off.size() == 3 ? new double[]{off.get(0), off.get(1), off.get(2)} : new double[]{0, 0, 5};
        Dodge dodge = new Dodge(Math.clamp(y.getInt("training.dodge.count", 1), 0, 5), y.getString("training.dodge.mob", ""),
                y.getString("training.dodge.ability", ""), Math.clamp(y.getInt("training.dodge.level", 1), 1, 200),
                Math.clamp(y.getDouble("training.dodge.hp-scale", 4), 0.1, 50), Math.clamp(y.getDouble("training.dodge.damage-scale", 0.05), 0, 2),
                Math.clamp(y.getDouble("training.dodge.leash", 10), 4, 48), offset, Math.clamp(y.getInt("training.dodge.max-active", 6), 0, 64));
        List<Integer> slots = new ArrayList<>();
        for (int s : y.getIntegerList("training.skills")) if (s >= 1 && s <= 5 && !slots.contains(s)) slots.add(s);
        Training training = new Training(y.getString("training.zone", ""), y.getString("training.anchor", ""),
                Math.clamp(y.getInt("training.dummy-hits", 5), 0, 50), y.getBoolean("training.dummies.maintain", true),
                y.getString("training.dummies.anchor-prefix", "training_dummy_"), Math.clamp(y.getInt("training.dummies.level", 1), 1, 200),
                Math.max(5, y.getInt("training.dummies.check-seconds", 30)), y.getBoolean("training.stance", true), slots, dodge);

        Set<String> types = new java.util.LinkedHashSet<>();
        for (String t : y.getStringList("quest.depart-types")) types.add(t.trim().toLowerCase(Locale.ROOT));
        String main = y.getString("quest.main", "");
        Quest quest = new Quest(main == null || main.isBlank() ? null : main.trim(), Set.copyOf(types), y.getString("quest.depart-anchor", ""));

        Rarity rarity = Rarity.UNCOMMON;
        String rn = y.getString("rewards.equip.rarity", "uncommon");
        try {
            rarity = Rarity.valueOf(rn.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warning("modules/tutorial.yml rewards.equip.rarity '" + rn + "' unknown; using uncommon");
        }
        List<ItemGrant> items = new ArrayList<>();
        for (Map<?, ?> m : y.getMapList("rewards.complete.items")) {
            String id = str(m.get("item"), "");
            if (!id.isEmpty()) items.add(new ItemGrant(id, (int) Math.clamp(num(m.get("amount"), 1), 1, 64)));
        }
        Set<RewardKey> onSkip = EnumSet.noneOf(RewardKey.class);
        for (RewardKey k : RewardKey.values()) {
            if (y.getBoolean("rewards." + k.id() + ".on-skip", k != RewardKey.COMPLETE)) onSkip.add(k);
        }
        String equipItem = y.getString("rewards.equip.item", "");
        Rewards rewards = new Rewards(Math.max(0, y.getLong("rewards.starter.gold", 40)),
                Math.clamp(y.getInt("rewards.training.to-level", 2), 0, 10), equipItem == null || equipItem.isBlank() ? null : equipItem,
                rarity, Math.clamp(y.getInt("rewards.equip.item-level", 1), 1, 200), y.getBoolean("rewards.equip.bind", true),
                Math.max(0, y.getLong("rewards.complete.gold", 120)), List.copyOf(items), Set.copyOf(onSkip),
                Math.clamp(y.getInt("rewards.account-characters", 8), 0, 1000));

        ReminderPolicy reminders = new ReminderPolicy(Math.max(0, y.getLong("reminders.idle-seconds", 150)) * 1000,
                Math.max(10, y.getLong("reminders.gap-seconds", 120)) * 1000, Math.max(0, y.getInt("reminders.max-per-step", 3)));

        return new TutorialConfig(y.getBoolean("auto-offer", true), Math.clamp(y.getInt("max-offers", 2), 1, 10),
                y.getString("guide-npc", "mira"),
                y.getString("start-anchor", ""), Math.clamp(y.getInt("start-delay-ticks", 40), 1, 400), intro, trail, training,
                y.getBoolean("growth.attributes", true), y.getBoolean("growth.equip", true), quest, rewards, reminders,
                Math.clamp(y.getInt("tips.delay-ticks", 30), 0, 400), Math.clamp(y.getLong("tips.toast-ms", 6000), 1000, 20000));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o).trim();
    }

    private static double num(Object o, double def) {
        return o instanceof Number n ? n.doubleValue() : def;
    }
}
