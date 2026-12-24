package gg.resona.clazz.build;

import gg.resona.combat.Element;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which colours of an attack turn when its element changes.
 *
 * @param whole the attack's own accents turn too, not only what is painted as an element
 * @param kept  the one accent that does not, or null
 * @param as    what the kept accent is drawn in
 */
public record Paint(boolean whole, String kept, String as) {

    /** An engraving: only what is painted as an element changes, the skill's own accents stay. */
    public static final Paint ELEMENTS = new Paint(false, null, null);
    /** Everything turns. */
    public static final Paint ALL = new Paint(true, null, null);

    private static final Set<String> ELEMENT_COLORS = Set.of("physical", "fire", "frost", "lightning", "void", "holy");

    /** Accents of skill content; dust, smoke and stone (dim, shade, muted, common) are nobody's and stay. */
    private static final Set<String> ACCENTS = Set.of("legendary", "mythic", "gold", "hp", "mp", "uncommon", "rare", "set",
            "accent", "venom", "primary", "secondary", "warning");

    /** Reds and oranges: beside anything but fire they look like a second element. */
    private static final Set<String> HOT = Set.of("hp", "warning", "legendary");

    /**
     * A skill turned to {@code el}, from how often it uses each colour: the main one turns and the runner-up stays,
     * so two skills of one attribute still differ. A single-coloured skill turns as a whole. Another element's colour
     * is never kept (silver and holy gold are metal, not a claim), and a hot one becomes gold, or silver beside yellow.
     */
    public static Paint of(Map<String, Integer> used, Element el) {
        List<String> order = used.keySet().stream().filter(c -> ACCENTS.contains(c) || ELEMENT_COLORS.contains(c))
                .sorted((a, b) -> used.get(a).equals(used.get(b)) ? a.compareTo(b) : used.get(b) - used.get(a)).toList();
        for (String c : order.subList(Math.min(1, order.size()), order.size())) {
            if (c.equals(el.id()) || ELEMENT_COLORS.contains(c) && !c.equals("physical") && !c.equals("holy")) continue;
            boolean yellow = el == Element.LIGHTNING || el == Element.HOLY;
            boolean clash = HOT.contains(c) && el != Element.FIRE || yellow && (c.equals("gold") || c.equals("holy") || c.equals("primary"));
            return new Paint(true, c, !clash ? c : yellow ? "physical" : "gold");
        }
        return ALL;
    }

    /** What {@code color} is drawn in after the change; the same name if it stays. */
    String turn(String color, Element el) {
        if (color == null) return null;
        if (color.equals(kept)) return as;
        return ELEMENT_COLORS.contains(color) || whole && ACCENTS.contains(color) ? el.id() : color;
    }
}
