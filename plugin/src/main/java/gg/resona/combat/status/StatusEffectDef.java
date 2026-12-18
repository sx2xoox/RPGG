package gg.resona.combat.status;

import gg.resona.combat.Element;
import gg.resona.core.content.ContentContext;
import gg.resona.core.text.Messages;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

/**
 * Content definition of a status effect ({@code content/status_effects/*.yml}). Display name and
 * description come from lang {@code combat.effect.<id>.name/.desc}; the HUD icon glyph defaults to
 * {@code icon.status.<id>}.
 *
 * @param tickInterval  ticks between pulses (damage, healing, particles)
 * @param durationTicks default duration when the caller passes 0
 * @param maxDurationTicks cap for EXTEND and for every application
 * @param convertAt     when stacks reach this value the effect is replaced by {@code convertInto} (0 = never)
 * @param ringColor     colour of a dust coil wound round the holder's ankles on every pulse ({@code ring: "#rrggbb"}),
 *                      for a hold that should read on the body rather than as a mark over the head; null = none
 */
public record StatusEffectDef(String id, StatusMechanic mechanic, boolean harmful, String icon, int maxStacks,
                              int tickInterval, int durationTicks, int maxDurationTicks, RefreshRule refresh,
                              double magnitude, Element element, boolean cleansable, boolean persist,
                              Particle particle, int convertAt, String convertInto, int convertDurationTicks,
                              Color ringColor) {

    public StatusEffectDef(String id, StatusMechanic mechanic, boolean harmful, String icon, int maxStacks,
                           int tickInterval, int durationTicks, int maxDurationTicks, RefreshRule refresh,
                           double magnitude, Element element, boolean cleansable, boolean persist,
                           Particle particle, int convertAt, String convertInto, int convertDurationTicks) {
        this(id, mechanic, harmful, icon, maxStacks, tickInterval, durationTicks, maxDurationTicks, refresh, magnitude,
                element, cleansable, persist, particle, convertAt, convertInto, convertDurationTicks, null);
    }

    public String nameKey() {
        return "combat.effect." + id + ".name";
    }

    public String descKey() {
        return "combat.effect." + id + ".desc";
    }

    public boolean control() {
        return mechanic.control();
    }

    public static StatusEffectDef parse(String id, ConfigurationSection s, ContentContext ctx) {
        StatusMechanic mech = ctx.enumValue(s, "mechanic", StatusMechanic.class, null);
        if (mech == null) {
            if (!s.contains("mechanic")) ctx.error(s, "mechanic", "required");
            return null;
        }
        boolean harmful = ctx.bool(s, "harmful", mech.harmfulByDefault());
        String icon = ctx.string(s, "icon", "icon.status." + id);
        int maxStacks = ctx.integer(s, "max-stacks", 1);
        if (maxStacks < 1 || maxStacks > 100) {
            ctx.error(s, "max-stacks", "must be within [1, 100]");
            maxStacks = Math.clamp(maxStacks, 1, 100);
        }
        int interval = ctx.integer(s, "tick-interval", 20);
        if (interval < 1 || interval > 200) {
            ctx.error(s, "tick-interval", "must be within [1, 200] ticks");
            interval = Math.clamp(interval, 1, 200);
        }
        int duration = seconds(s, "duration", 5.0, ctx);
        int maxDuration = s.contains("max-duration") ? seconds(s, "max-duration", 5.0, ctx) : Math.max(duration, duration * 3);
        if (maxDuration < duration) {
            ctx.error(s, "max-duration", "must be >= duration");
            maxDuration = duration;
        }
        RefreshRule refresh = ctx.enumValue(s, "refresh", RefreshRule.class, RefreshRule.REFRESH);
        double magnitude = ctx.number(s, "magnitude", 0);
        if (magnitude < 0 || magnitude > 100) {
            ctx.error(s, "magnitude", "must be within [0, 100]");
            magnitude = Math.clamp(magnitude, 0, 100);
        }
        Element element = ctx.enumValue(s, "element", Element.class, Element.PHYSICAL);
        boolean cleansable = ctx.bool(s, "cleansable", true);
        boolean persist = ctx.bool(s, "persist", false);
        Particle particle = null;
        String rawParticle = s.getString("particle");
        if (rawParticle != null) {
            try {
                particle = Particle.valueOf(rawParticle.trim().toUpperCase(Locale.ROOT));
                if (particle.getDataType() != Void.class) {
                    ctx.error(s, "particle", "particle '" + rawParticle + "' needs extra data; use a simple particle");
                    particle = null;
                }
            } catch (IllegalArgumentException e) {
                ctx.error(s, "particle", "unknown particle '" + rawParticle + "'");
            }
        }
        Color ringColor = null;
        String rawRing = s.getString("ring");
        if (rawRing != null) {
            String hex = rawRing.trim();
            if (hex.matches("#[0-9A-Fa-f]{6}")) ringColor = Color.fromRGB(Integer.parseInt(hex.substring(1), 16));
            else ctx.error(s, "ring", "expected a colour like \"#c8873a\", got '" + rawRing + "'");
        }
        int convertAt = 0;
        String convertInto = null;
        int convertDuration = 0;
        ConfigurationSection conv = ctx.section(s, "convert");
        if (conv != null) {
            convertAt = ctx.requireInt(conv, "at", 2, 100);
            convertInto = ctx.requireString(conv, "into");
            convertDuration = seconds(conv, "duration", 0, ctx);
            if (convertAt > maxStacks) ctx.error(conv, "at", "exceeds max-stacks " + maxStacks);
            if (id.equals(convertInto)) ctx.error(conv, "into", "cannot convert into itself");
        }
        if (mech == StatusMechanic.BURN || mech == StatusMechanic.BLEED || mech == StatusMechanic.CHILL
                || mech == StatusMechanic.SHOCK || mech == StatusMechanic.WEAKEN || mech == StatusMechanic.EMPOWER
                || mech == StatusMechanic.HASTE || mech == StatusMechanic.FORTIFY || mech == StatusMechanic.REGEN
                || mech == StatusMechanic.SHIELD) {
            if (magnitude <= 0) ctx.error(s, "magnitude", "mechanic " + mech + " needs a positive magnitude");
        }
        if (!Messages.has("combat.effect." + id + ".name")) {
            ctx.warn(s, "mechanic", "missing lang key combat.effect." + id + ".name");
        }
        return new StatusEffectDef(id, mech, harmful, icon, maxStacks, interval, duration, maxDuration, refresh,
                magnitude, element, cleansable, persist, particle, convertAt, convertInto, convertDuration, ringColor);
    }

    private static int seconds(ConfigurationSection s, String key, double def, ContentContext ctx) {
        double sec = ctx.number(s, key, def);
        if (sec < 0 || sec > 3600) {
            ctx.error(s, key, "seconds must be within [0, 3600]");
            sec = Math.clamp(sec, 0, 3600);
        }
        return (int) Math.round(sec * 20);
    }
}
