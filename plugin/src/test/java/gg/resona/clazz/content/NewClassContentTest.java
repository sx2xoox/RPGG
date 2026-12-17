package gg.resona.clazz.content;

import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.clazz.skill.Delivery;
import gg.resona.clazz.skill.Selector;
import gg.resona.clazz.skill.SkillAction;
import gg.resona.clazz.skill.SkillDef;
import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import gg.resona.item.model.WeaponType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lasher (whip / chain sickle) and dancer (war fan / twin fans) content and the syntax they need. */
class NewClassContentTest {

    @Test
    void lasherFamiliesUseSwingWithTipAndCombo() {
        ClassDef c = BundledClassContent.get().classes.get("lasher");
        WeaponFamily whip = c.weapon(WeaponType.WHIP);
        assertEquals(WeaponFamily.BasicAttack.SWING, whip.basic());
        assertEquals(WeaponFamily.Swing.Shape.LINE, whip.swingAttack().shape());
        assertEquals(6.5, whip.swingAttack().reach(), 1e-9);
        assertEquals(1, whip.swingAttack().maxTargets());
        assertNotNull(whip.swingAttack().tip());
        assertTrue(whip.quickCast());
        WeaponFamily sickle = c.weapon(WeaponType.CHAIN_SICKLE);
        assertEquals(WeaponFamily.Swing.Shape.CONE, sickle.swingAttack().shape());
        assertEquals(3, sickle.swingAttack().combo().every());
        SkillAction.Knockback pull = assertInstanceOf(SkillAction.Knockback.class, sickle.swingAttack().combo().actions().getFirst());
        assertTrue(pull.pull() && pull.fromCaster());
        assertFalse(pull.players(), "the basic-attack pull never drags players");
    }

    @Test
    void dancerFamiliesWarFanComboBoltAndReturningTwinFans() {
        ClassDef c = BundledClassContent.get().classes.get("dancer");
        WeaponFamily fan = c.weapon(WeaponType.WAR_FAN);
        assertEquals(WeaponFamily.BasicAttack.SWING, fan.basic());
        assertEquals(2, fan.swingAttack().combo().bolt().pierce());
        WeaponFamily twin = c.weapon(WeaponType.TWIN_FANS);
        assertEquals(WeaponFamily.BasicAttack.BOLT, twin.basic());
        assertEquals(-1, twin.bolt().pierce());
        assertTrue(twin.bolt().returns());
        assertNotNull(twin.bolt().display());
    }

    @Test
    void weaponVariantsResolvePerFamily() {
        var skills = BundledClassContent.get().skills;
        for (String id : List.of("air_crack", "binding_lash", "snapback", "lash_flurry", "hook_and_reel")) {
            SkillDef s = skills.get(id);
            assertTrue(s.variants().containsKey(WeaponType.CHAIN_SICKLE), id);
            SkillDef v = s.forFamily(WeaponType.CHAIN_SICKLE);
            assertEquals(s.id(), v.id());
            assertFalse(v.hasVariants());
            assertSame(s, s.forFamily(WeaponType.WHIP));
            assertSame(s, s.forFamily(null));
        }
        SkillDef snap = skills.get("snapback").forFamily(WeaponType.CHAIN_SICKLE);
        assertEquals(SkillDef.Aim.ENEMY, snap.aim());
        Delivery.Dash d = assertInstanceOf(Delivery.Dash.class, snap.delivery());
        assertTrue(d.toTarget());
        assertEquals(1.5, d.stopShort(), 1e-9);
        SkillDef wind = skills.get("wind_blade").forFamily(WeaponType.TWIN_FANS);
        Delivery.Projectile p = assertInstanceOf(Delivery.Projectile.class, wind.delivery());
        assertTrue(p.returns());
        assertEquals(2, p.count());
        SkillDef north = skills.get("north_wind").forFamily(WeaponType.TWIN_FANS);
        assertFalse(((Delivery.Projectile) north.delivery()).detonateActions().isEmpty());
        SkillDef deflect = skills.get("deflect");
        assertEquals(14, deflect.forFamily(WeaponType.TWIN_FANS).cooldown().at(1), 1e-9);
        assertEquals(10, deflect.cooldown().at(1), 1e-9);
    }

    @Test
    void conditionsStacksAndGuardParse() {
        var skills = BundledClassContent.get().skills;
        SkillDef wind = skills.get("wind_blade");
        SkillAction.When first = assertInstanceOf(SkillAction.When.class, wind.onCast().get(0));
        assertInstanceOf(SkillAction.RemoveStatus.class, first.action());
        assertEquals(new SkillAction.Condition.PreviousSkill(true), first.condition());
        SkillAction.When second = assertInstanceOf(SkillAction.When.class, wind.onCast().get(1));
        assertEquals(new SkillAction.Condition.PreviousSkill(false), second.condition());

        SkillAction.ScaleByStacks finale = assertInstanceOf(SkillAction.ScaleByStacks.class, skills.get("grand_finale").actions().getFirst());
        assertEquals("tempo", finale.effect());
        assertTrue(finale.ofCaster());
        assertEquals(5, finale.max());

        SkillAction.Guard guard = assertInstanceOf(SkillAction.Guard.class, skills.get("deflect").actions().getFirst());
        assertEquals(0.8, guard.reduction(), 1e-9);
        assertEquals(1, guard.maxCounters());
        assertFalse(guard.counter().isEmpty());

        SkillAction.When bound = assertInstanceOf(SkillAction.When.class, skills.get("shatter_echo").actions().get(1));
        SkillAction.Condition.HasStatus hs = assertInstanceOf(SkillAction.Condition.HasStatus.class, bound.condition());
        assertEquals("bind", hs.effect());
        assertFalse(hs.ofCaster());
        SkillAction.When knock = assertInstanceOf(SkillAction.When.class, skills.get("shatter_echo").actions().get(2));
        assertTrue(assertInstanceOf(SkillAction.Knockback.class, knock.action()).fromCaster());

        SkillAction.Damage tip = assertInstanceOf(SkillAction.Damage.class, skills.get("air_crack").actions().get(1));
        assertEquals(6, tip.selector().offset(), 1e-9);
        assertEquals(Selector.Shape.CIRCLE, tip.selector().shape());

        SkillAction.RestoreMana mana = (SkillAction.RestoreMana) skills.get("gale_verse").actions().stream()
                .filter(a -> a instanceof SkillAction.RestoreMana).findFirst().orElseThrow();
        assertEquals(Selector.Target.PRIMARY, mana.selector().target(), "gale verse restores the ally's mana");
        // with no ally under the crosshair the primary is the caster: no self mana refund, no self empower
        assertFalse(mana.selector().includeSelf(), "gale verse must not refund the caster's own mana");
        SkillAction.When empower = (SkillAction.When) skills.get("gale_verse").actions().stream()
                .filter(a -> a instanceof SkillAction.When w && w.action() instanceof SkillAction.Status st && st.effect().equals("empower"))
                .findFirst().orElseThrow();
        assertFalse(((SkillAction.Status) empower.action()).selector().includeSelf());
        // other ally-aimed primaries keep the self fallback (heals on self when no ally is aimed)
        SkillAction.Status selfHaste = (SkillAction.Status) skills.get("gale_verse").actions().get(1);
        assertTrue(selfHaste.selector().includeSelf());
    }

    @Test
    void parserRejectsBadVariantsAndConditions() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("x.class", "lasher");
        y.set("x.name", "x");
        y.set("x.description", List.of("x"));
        y.set("x.level", 1);
        y.set("x.actions", List.of(java.util.Map.of("type", "damage", "target", "primary",
                "when", java.util.Map.of("previous_skill", "maybe"))));
        y.set("x.by_weapon.spoon.actions", List.of(java.util.Map.of("type", "damage")));
        y.set("x.by_weapon.whip.description", List.of("y"));
        y.createSection("x.by_weapon.whip.delivery", java.util.Map.of("type", "dash", "to_target", true));
        ContentIssues issues = new ContentIssues();
        new SkillParser(new FxParser(k -> true)).parse("x", y.getConfigurationSection("x"), new ContentContext(issues));
        List<String> msgs = issues.all().stream().map(Object::toString).toList();
        assertTrue(msgs.stream().anyMatch(m -> m.contains("same or different")), msgs.toString());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("unknown weapon type 'spoon'")), msgs.toString());
        assertTrue(msgs.stream().anyMatch(m -> m.contains("to_target needs aim: enemy")), msgs.toString());
    }

    @Test
    void tempoAndBindEffectsExist() {
        var effects = BundledClassContent.get().effects;
        assertEquals(gg.resona.combat.status.StatusMechanic.ROOT, effects.get("bind").mechanic());
        assertEquals(5, effects.get("tempo").maxStacks());
        assertFalse(effects.get("tempo").harmful());
    }
}
