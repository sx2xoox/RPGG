package gg.resona.mob.display;

import gg.resona.combat.status.EffectView;
import gg.resona.combat.status.StatusMechanic;
import gg.resona.core.balance.Balance.MobRank;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Space;
import gg.resona.core.text.Text;
import gg.resona.core.util.Keys;
import gg.resona.mob.logic.BarLayout;
import gg.resona.mob.logic.GlyphLine;
import gg.resona.mob.model.MobAffixDef;
import gg.resona.mob.runtime.ActiveMob;
import gg.resona.mob.runtime.MobRuntime;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Mob nameplates: a non-persistent {@link TextDisplay} riding each mob. Lines (top to bottom): affix prefixes,
 * rank badge + level + name, health bar (hud.mob.* glyphs, text fallback), status icons. Text is rebuilt only when
 * its signature changes; dirty plates are flushed once per tick.
 */
public final class Nameplates {

    public static final NamespacedKey PLATE = Keys.of("mob_plate");
    private static final int BAR_X0 = 3;
    private static final int BAR_W = 40;
    private static final int MAX_STATUS_ICONS = 6;

    private final MobRuntime rt;

    public Nameplates(MobRuntime rt) {
        this.rt = rt;
    }

    public static boolean isPlate(Entity e) {
        return e instanceof TextDisplay && e.getPersistentDataContainer().has(PLATE, PersistentDataType.BYTE);
    }

    /**
     * Distance (blocks) the fill layer sits in front of the frame layer, toward the camera. Overlapping glyphs inside
     * one text display are coplanar and z-fight (the opaque frame interior randomly hides the fill), so the bar is
     * drawn as two billboarded displays: frame and text behind, fill runs in front.
     */
    static final float FILL_DEPTH = 0.015f;

    /** Spawns the plate (and its fill layer) and mounts them on the mob. */
    public void create(ActiveMob m) {
        if (!m.def.nameplate()) return;
        float height = rt.config.nameplateHeight() + m.plateLift;
        TextDisplay d = spawnLayer(m, height, 0, true);
        if (d == null) return;
        m.plate = d;
        if (Glyphs.has(frameGlyph(m.rank)) && Glyphs.has("hud.mob.hostile_1")) {
            m.plateFill = spawnLayer(m, height, FILL_DEPTH, false);
        }
        m.plateDirty = true;
        m.plateSig = "";
    }

    private TextDisplay spawnLayer(ActiveMob m, float height, float depth, boolean shadow) {
        Location at = m.entity.getLocation();
        float range = (float) (rt.config.nameplateRange() / 64.0);
        TextDisplay d = at.getWorld().spawn(at, TextDisplay.class, t -> {
            t.setPersistent(false);
            t.getPersistentDataContainer().set(PLATE, PersistentDataType.BYTE, (byte) 1);
            t.getPersistentDataContainer().set(Keys.TRANSIENT, PersistentDataType.BYTE, (byte) 1);
            t.setBillboard(Display.Billboard.CENTER);
            t.setAlignment(TextDisplay.TextAlignment.CENTER);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setDefaultBackground(false);
            t.setShadowed(shadow);
            t.setSeeThrough(false);
            t.setLineWidth(240);
            t.setViewRange(range);
            t.setBrightness(new Display.Brightness(15, 15));
            t.setTransformation(new Transformation(new Vector3f(0, height, depth), new AxisAngle4f(),
                    new Vector3f(1, 1, 1), new AxisAngle4f()));
            t.text(Component.empty());
        });
        if (!m.entity.addPassenger(d)) {
            d.remove();
            return null;
        }
        return d;
    }

    /**
     * Another mob now rides {@code m}: lifts m's plate above the rider's (text grows upward from the anchor, a full
     * plate is at most four lines ≈ 1 block). The plate stays the first passenger, so vanilla never hands control
     * of the carrier to the rider: both keep their own brains.
     */
    public static void stackUnder(ActiveMob m, ActiveMob rider, float baseHeight) {
        m.plateLift = (float) rider.entity.getHeight() + 1.1f;
        for (TextDisplay d : new TextDisplay[]{m.plate, m.plateFill}) {
            if (d == null || !d.isValid()) continue;
            Transformation t = d.getTransformation();
            d.setTransformation(new Transformation(new Vector3f(0, baseHeight + m.plateLift, t.getTranslation().z()),
                    t.getLeftRotation(), t.getScale(), t.getRightRotation()));
        }
    }

    public void remove(ActiveMob m) {
        if (m.plate != null) {
            if (m.plate.isValid()) m.plate.remove();
            m.plate = null;
        }
        if (m.plateFill != null) {
            if (m.plateFill.isValid()) m.plateFill.remove();
            m.plateFill = null;
        }
    }

    /** Marks plates whose status effects may have changed (engaged mobs, called on the AI cadence). */
    public void touch(ActiveMob m) {
        m.plateDirty = true;
    }

    /** Flushes dirty plates and expires damage trails. Called every tick. */
    public void tick(Iterable<ActiveMob> mobs, long now) {
        for (ActiveMob m : mobs) {
            if (m.trailUntil != 0) {
                if (now >= m.trailUntil) {
                    m.trailUntil = 0;
                    m.trailFraction = 0;
                    m.plateDirty = true;
                }
            }
            if (!m.plateDirty) continue;
            m.plateDirty = false;
            render(m, now);
        }
    }

    private void render(ActiveMob m, long now) {
        TextDisplay d = m.plate;
        if (d == null || !d.isValid()) return;
        List<EffectView> effects = rt.combat.getActive(m.entity);
        double shield = 0;
        StringBuilder statusSig = new StringBuilder();
        List<EffectView> shown = new ArrayList<>();
        for (EffectView v : effects) {
            if (v.def().mechanic() == StatusMechanic.SHIELD) shield += v.potency();
            if (shown.size() < MAX_STATUS_ICONS && Glyphs.has(v.icon())) {
                shown.add(v);
                statusSig.append(v.id()).append(v.stacks()).append(',');
            }
        }
        double frac = m.hpFraction();
        int hpPx = GlyphLine.barPixels(frac, BAR_W);
        int trailPx = m.trailUntil != 0 ? GlyphLine.barPixels(m.trailFraction, BAR_W) : 0;
        int shieldPx = Math.min(BAR_W - hpPx, GlyphLine.barPixels(shield / m.maxHealth(), BAR_W));
        boolean invuln = m.isInvulnerable(now);
        boolean enraged = m.enraged || (m.boss != null && m.boss.hardEnraged);
        String sig = hpPx + "/" + trailPx + "/" + shieldPx + "/" + invuln + "/" + enraged + "/" + m.evading + "/" + statusSig
                + (hpPx == 0 || !Glyphs.has("hud.mob.frame") ? "/" + Math.round(frac * 1000) : "");
        if (sig.equals(m.plateSig)) return;
        m.plateSig = sig;

        List<Component> lines = new ArrayList<>(4);
        TextDisplay fill = m.plateFill != null && m.plateFill.isValid() ? m.plateFill : null;
        if (!m.affixes.isEmpty()) lines.add(affixLine(m));
        lines.add(nameLine(m, enraged));
        int barIndex = lines.size();
        lines.add(fill != null ? frameLine(m.rank) : textBar(frac, invuln));
        if (!shown.isEmpty()) lines.add(statusLine(shown));
        d.text(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), lines));
        if (fill != null) {
            // Same line count as the frame layer (invisible spacers) so the bar row lines up whichever way the
            // client anchors multi-line text.
            List<Component> fl = new ArrayList<>(lines.size());
            for (int i = 0; i < lines.size(); i++) fl.add(i == barIndex ? fillLine(m.rank, hpPx, trailPx, shieldPx, invuln) : Space.of(1));
            fill.text(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), fl));
        }
    }

    private static Component affixLine(ActiveMob m) {
        TextComponent.Builder b = Component.text();
        String sep = Messages.raw("mob.plate.affix_separator");
        for (int i = 0; i < m.affixes.size(); i++) {
            MobAffixDef a = m.affixes.get(i);
            if (i > 0) b.append(Text.mm(sep));
            b.append(Text.mm("<c:" + a.color() + ">" + Text.escape(a.name()) + "</c:" + a.color() + ">"));
        }
        return b.build();
    }

    private static Component nameLine(ActiveMob m, boolean enraged) {
        String icon = m.def.icon() != null ? m.def.icon() : rankIcon(m.rank);
        Component badge = icon != null && Glyphs.has(icon) ? Glyphs.of(icon).append(Space.of(2)) : Component.empty();
        String key = m.evading ? "mob.plate.name_evading" : enraged ? "mob.plate.name_enraged" : "mob.plate.name";
        return Messages.get(key, Text.ph("badge", badge), Text.ph("level", m.level), Text.ph("name", m.displayName()));
    }

    static String rankIcon(MobRank rank) {
        return switch (rank) {
            case NORMAL -> null;
            case ELITE -> "icon.mob.rank_elite";
            case CHAMPION -> "icon.mob.rank_champion";
            case BOSS -> "icon.mob.rank_boss";
            case WORLD_BOSS -> "icon.mob.rank_world_boss";
        };
    }

    private static String frameGlyph(MobRank rank) {
        return switch (rank) {
            case NORMAL -> "hud.mob.frame";
            case ELITE, CHAMPION -> "hud.mob.frame_elite";
            case BOSS, WORLD_BOSS -> "hud.mob.frame_rare";
        };
    }

    /** Frame layer of the bar: the frame glyph alone. */
    private static Component frameLine(MobRank rank) {
        return Glyphs.of(frameGlyph(rank));
    }

    /** Fill layer of the bar: non-overlapping health, shield and trail runs over the frame's interior. */
    private static Component fillLine(MobRank rank, int hpPx, int trailPx, int shieldPx, boolean invuln) {
        int total = Glyphs.get(frameGlyph(rank)).width();
        TextComponent.Builder b = Component.text();
        for (GlyphLine.Op op : BarLayout.fill(n -> Glyphs.get(n).width(), total, BAR_X0, BAR_W, hpPx, trailPx, shieldPx,
                invuln, Glyphs.has("hud.mob.trail_1"), Glyphs.has("hud.mob.shield_1"))) {
            b.append(op.glyph() == null ? Space.of(op.shift()) : Glyphs.of(op.glyph()));
        }
        return b.build();
    }

    private static Component textBar(double frac, boolean invuln) {
        int cells = 12;
        int lit = GlyphLine.barPixels(frac, cells);
        String color = invuln ? "shard" : "hp";
        return Messages.get("mob.plate.text_bar",
                Text.ph("filled", Text.mm("<c:" + color + ">" + "|".repeat(lit) + "</c:" + color + ">")),
                Text.ph("empty", Text.mm("<c:dim>" + "|".repeat(cells - lit) + "</c:dim>")),
                Text.ph("percent", Math.round(frac * 100)));
    }

    private static Component statusLine(List<EffectView> shown) {
        TextComponent.Builder b = Component.text();
        for (int i = 0; i < shown.size(); i++) {
            if (i > 0) b.append(Space.of(1));
            b.append(Glyphs.of(shown.get(i).icon()));
        }
        return b.build();
    }
}
