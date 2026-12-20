package gg.resona.clazz.engine;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.clazz.talent.TalentDescriber;
import gg.resona.clazz.talent.TalentModifiers;
import gg.resona.clazz.talent.TalentNode;
import gg.resona.clazz.talent.TalentService;
import gg.resona.core.text.Messages;
import gg.resona.core.text.Text;
import gg.resona.item.model.WeaponType;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rendered tooltip text of the bundled skills and talents (plain text, real lang files): what a player reads
 * must match what the actions do. Covers the lasher/dancer level-30+ kit (docs/modules/clazz_new_classes_advanced.md)
 * and the generic describer rules it exposed.
 */
class SkillTooltipTextTest {

    private static final SkillDescriber.EffectNames NAMES = e -> Messages.has("combat.effect." + e + ".name")
            ? Text.plain(Messages.get("combat.effect." + e + ".name")) : "?" + e;
    /** "5% → 5%": an arrow between two equal values. */
    private static final Pattern FLAT_ARROW = Pattern.compile("(?<![\\d.])([+-]?[\\d.,]+(?:%|초)?) → \\1(?![\\d.%])");

    @BeforeAll
    static void loadLang() throws Exception {
        Map<String, String> map = new HashMap<>();
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/lang/ko_kr"))) {
            for (Path p : files.filter(x -> x.toString().endsWith(".yml")).sorted().toList()) {
                YamlConfiguration y = new YamlConfiguration();
                y.load(p.toFile());
                for (String k : y.getKeys(true)) {
                    if (!y.isConfigurationSection(k)) map.put(k, y.isList(k) ? String.join("<newline>", y.getStringList(k)) : y.getString(k));
                }
            }
        }
        Field f = Messages.class.getDeclaredField("strings");
        f.setAccessible(true);
        f.set(null, Map.copyOf(map));
        // other test classes may have touched Messages before the lang files were loaded
        Field missing = Messages.class.getDeclaredField("missing");
        missing.setAccessible(true);
        ((java.util.Set<?>) missing.get(null)).clear();
    }

    private static List<String> effects(SkillDef s, int rank) {
        List<String> out = new ArrayList<>();
        for (Component c : SkillDescriber.effects(s, rank, true, NAMES)) out.add(Text.plain(c));
        return out;
    }

    private static List<SkillDef> forms(SkillDef s) {
        List<SkillDef> out = new ArrayList<>(List.of(s));
        out.addAll(s.variants().values());
        return out;
    }

    @Test
    void everySkillTooltipRendersAndNeverShowsAnArrowBetweenEqualValues() {
        for (SkillDef base : BundledClassContent.get().skills.values()) {
            for (SkillDef s : forms(base)) {
                for (int r = 1; r <= 4; r++) {
                    List<String> lines = new ArrayList<>(effects(s, r));
                    for (Component c : SkillDescriber.header(s, r, true, 1000, 1000)) lines.add(Text.plain(c));
                    for (String l : lines) {
                        Matcher m = FLAT_ARROW.matcher(l);
                        assertFalse(m.find(), s.id() + " rank " + r + ": " + l);
                    }
                }
            }
        }
        assertEquals(java.util.Set.of(), Messages.missing(), "lang keys missing for tooltips");
    }

    @Test
    void repeatedHitsInSuccessiveDelaysShareOneBlockThatNamesEveryTime() {
        // the flurry is four hits (now, 0.2 s, 0.4 s, 0.6 s): the three delayed hits are one block whose header
        // lists every time, not the same wrapped hit line three times; the tempo spend after the last hit stays
        SkillDef flurry = BundledClassContent.get().skills.get("gale_flurry");
        for (SkillDef s : forms(flurry)) {
            List<String> lines = effects(s, 3);
            assertEquals(2, lines.stream().filter(l -> l.contains("물리 피해")).count(), String.join("\n", lines));
            assertTrue(lines.contains("0.2 · 0.4 · 0.6초 뒤 발동"), String.join("\n", lines));
            assertTrue(lines.stream().anyMatch(l -> l.contains("└") && l.contains("박자 해제")), String.join("\n", lines));
        }
    }

    @Test
    void conditionalTipHitSitsUnderTheSharedTipHeader() {
        List<String> lines = effects(BundledClassContent.get().skills.get("finisher"), 3);
        // the tip circle reads as the distance band the description names (4.5~7.5칸), not its centre
        assertEquals(1, lines.stream().filter(l -> l.contains("4.5~7.5칸 앞에서")).count(), String.join("\n", lines));
        assertTrue(lines.stream().noneMatch(l -> l.startsWith("감전 대상") && l.contains("앞에서")), String.join("\n", lines));
        assertTrue(lines.stream().anyMatch(l -> l.contains("└") && l.contains("감전 대상") && l.contains("번개 피해")), String.join("\n", lines));
    }

    @Test
    void smallPercentagesKeepTheirRankStep() {
        // rhythm cheer: 4% + 0.4% per rank of max mana; whole-percent rounding showed "5% → 5%"
        List<String> lines = effects(BundledClassContent.get().skills.get("rhythm_cheer"), 3);
        assertTrue(lines.contains("공명력 회복 최대 공명력의 4.8% → 5.2%"), String.join("\n", lines));
    }

    @Test
    void talentReductionsCarryTheSignOnBothValuesAndAreaScopeReadsPlainly() {
        var c = BundledClassContent.get();
        TalentDescriber td = new TalentDescriber(id -> Component.text(c.skills.get(id).name()), e -> Component.text(NAMES.name(e)));
        assertEquals("디딤새 재사용 대기 -10% → -20%", talent(td, c.talents.get("dnc_light_step")));
        assertEquals("모든 스킬 공명력 소모 -5% → -10%", talent(td, c.talents.get("lsh_thrift")));
        assertEquals("받는 피해 -3% → -6%", talent(td, c.talents.get("lsh_wary_step")));
        assertEquals("광역 공격 피해 +4% → +8%", talent(td, c.talents.get("lsh_wide_crack")));
        assertEquals("결박 상태인 적일 때 · 광역 공격 피해 +5% → +10%", talent(td, c.talents.get("bnd_tied_herd")));
        // distances read in 칸 like the skill tooltips
        assertEquals("4.5칸 이상 떨어진 적일 때 · 모든 공격 피해 +2% → +4%", talent(td, c.talents.get("lsh_far_end")));
        assertEquals(java.util.Set.of(), Messages.missing());
    }

    private static String talent(TalentDescriber td, TalentNode n) {
        return Text.plain(td.describe(n.effects(), 1, n.maxRank(), true).getFirst());
    }

    /** The hand-written lines critics flagged: they must say what the numbers do (north_wind knockback 0.5, guard 50%). */
    @Test
    void knockbackAndGuardWordingMatchTheirNumbers() {
        var skills = BundledClassContent.get().skills;
        // 철선 삭풍: a 0.5 push (a far push leaves the 3.8-block fan reach), so "멀리" would be wrong
        SkillDef wind = skills.get("north_wind");
        String windText = String.join("\n", wind.description());
        assertTrue(windText.contains("조금 뒤로 밀려난다"), windText);
        assertFalse(windText.contains("멀리"), windText);
        assertTrue(wind.actions().stream().anyMatch(a -> a instanceof SkillAction.Knockback k && Math.abs(k.strength() - 0.5) < 1e-9),
                "north_wind knockback strength must stay 0.5 while the text says 조금");

        // 울림 방패(검과 방패): the guard halves damage, worded "받는 피해가 절반으로 줄어든다"
        SkillDef guard = skills.get("resonant_guard");
        SkillDef swordShield = guard.variants().get(WeaponType.SWORD_SHIELD);
        assertNotNull(swordShield, "resonant_guard needs its sword_shield variant");
        String guardText = String.join("\n", swordShield.description());
        assertTrue(guardText.contains("받는 피해가 절반으로 줄어든다"), guardText);
        assertFalse(guardText.contains("절반으로 준다"), "stiff wording the critic flagged");
        assertTrue(swordShield.actions().stream().anyMatch(a -> a instanceof SkillAction.Guard g && Math.abs(g.reduction() - 0.5) < 1e-9),
                "resonant_guard sword_shield reduction must stay 0.5 while the text says 절반");
    }

    @Test
    void changingSpecDropsTheOldSpecTreeAndPassive() {
        var c = BundledClassContent.get();
        ClassDef lasher = c.classes.get("lasher");
        Map<String, TalentNode> nodes = new HashMap<>();
        for (TalentNode n : c.talents.values()) if (n.classId().equals("lasher")) nodes.put(n.id(), n);
        Map<String, Integer> ranks = Map.of("lsh_steady_wrist", 5, "bnd_chain_lore", 3, "thl_thunder_lore", 3);
        SkillDef cinch = c.skills.get("cinch");
        SkillDef lash = c.skills.get("lightning_lash");

        TalentModifiers binder = TalentModifiers.compile(TalentService.entries(lasher, "binder", ranks, List.of(), nodes));
        // spec talent +18% on top of the spec passive: binder chain skills +35%, thunderlash crack skills +10%
        assertEquals(1.53, binder.power(cinch.id(), cinch.tags()), 1e-9);
        assertEquals(1.0, binder.power(lash.id(), lash.tags()), 1e-9);

        TalentModifiers thunder = TalentModifiers.compile(TalentService.entries(lasher, "thunderlash", ranks, List.of(), nodes));
        assertEquals(1.0, thunder.power(cinch.id(), cinch.tags()), 1e-9);
        assertEquals(1.28, thunder.power(lash.id(), lash.tags()), 1e-9);

        TalentModifiers none = TalentModifiers.compile(TalentService.entries(lasher, null, ranks, List.of(), nodes));
        assertEquals(1.0, none.power(cinch.id(), cinch.tags()), 1e-9);
        assertEquals(1.0, none.power(lash.id(), lash.tags()), 1e-9);
    }
    /** Lines of the skill-menu tooltip of a skill (title, tag line, description, header, effects, footer), wrapped like the menu. */
    static List<String> menuTooltip(SkillDef s, int rank, boolean byWeapon) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(s.name() + " 1/5"));
        String tag = s.tags().contains("ultimate") ? "궁극기" : s.spec() != null ? "전직 · 게일댄서" : null;
        if (byWeapon) tag = tag == null ? "든 무기 계열에 따라 동작이 바뀐다" : tag + " · 든 무기에 따라 바뀐다";
        if (tag != null) lore.add(Component.text(tag));
        lore.add(Component.empty());
        for (String line : s.description()) lore.addAll(gg.resona.core.text.LoreWrap.wrap(Text.item("<c:muted>" + line + "</c:muted>"), gg.resona.core.text.LoreWrap.WIDTH, false));
        lore.add(Component.empty());
        List<Component> body = new ArrayList<>(SkillDescriber.header(s, rank, true, (long) (s.cooldown().at(rank) * 1000), (long) (s.cooldown().at(rank + 1) * 1000)));
        body.addAll(SkillDescriber.effects(s, rank, true, NAMES));
        lore.addAll(gg.resona.core.text.LoreWrap.wrapAll(body));
        lore.add(Component.empty());
        lore.add(Component.text("순위 2 · 레벨 58 필요"));
        lore.add(Component.text("좌클릭 · 들어 올리기 → 아래 스킬 칸 클릭"));
        List<String> out = new ArrayList<>();
        for (Component c : lore) out.add(Text.plain(c));
        return out;
    }

    /**
     * 22 lines plus the two engraving lines of a learned skill (CrossSlot) is what a tooltip at GUI scale 4 on a 1080p
     * screen (270 GUI px tall) shows with a margin; the old 24 + 2 touched the bottom edge in game.
     */
    @Test
    void everySkillTooltipFitsTheScreenAtRankOne() {
        List<String> tooTall = new ArrayList<>();
        for (SkillDef base : BundledClassContent.get().skills.values()) {
            for (SkillDef s : forms(base)) {
                List<String> tip = menuTooltip(s, 1, base.hasVariants());
                if (tip.size() > 22) tooTall.add(s.id() + " " + tip.size() + "\n" + String.join("\n", tip));
            }
        }
        assertTrue(tooTall.isEmpty(), "tooltips over 22 lines: " + tooTall);
    }
}
