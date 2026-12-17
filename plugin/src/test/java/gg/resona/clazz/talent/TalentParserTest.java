package gg.resona.clazz.talent;

import gg.resona.core.content.ContentContext;
import gg.resona.core.content.ContentIssues;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TalentParserTest {

    private static TalentNode parse(String yaml, ContentIssues issues) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(yaml);
        return new TalentParser().parse("t", y.getConfigurationSection("t"), new ContentContext(issues));
    }

    @Test
    void parsesEveryEffectType() throws Exception {
        ContentIssues issues = new ContentIssues();
        TalentNode n = parse("""
                t:
                  class: seeker
                  name: 시험
                  category: mastery
                  tier: 3
                  column: 2
                  max_rank: 3
                  requires: {a: 2}
                  effects:
                    - {type: stat, stat: dexterity, per_rank: 5}
                    - {type: skill_power, skills: [piercing_shot], per_rank: 0.05}
                    - {type: cooldown, tags: [trap], per_rank: 0.04}
                    - {type: cost, per_rank: 0.03}
                    - {type: damage, kinds: [dot], elements: [fire], area: true, when: {target_status: burn, target_stacks: 2}, per_rank: 0.04}
                    - {type: crit_damage, when: {min_distance: 10}, per_rank: 0.1}
                    - {type: damage_taken, when: {self_health_below: 0.4}, per_rank: 0.05}
                    - type: trigger
                      event: kill
                      chance_per_rank: 0.1
                      cooldown: 2
                      when: {marked_by: hunters_mark}
                      outcome: {type: refund, skills: [hunters_mark], per_rank: 1}
                """, issues);
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList());
        assertNotNull(n);
        assertEquals(8, n.effects().size());
        assertEquals(2, n.requires().get("a"));
        TalentEffect.Damage d = assertInstanceOf(TalentEffect.Damage.class, n.effects().get(4));
        assertEquals(2, d.when().targetStacks());
        assertEquals(Boolean.TRUE, d.filter().area());
        TalentEffect.Trigger t = assertInstanceOf(TalentEffect.Trigger.class, n.effects().get(7));
        assertEquals(TalentEffect.On.KILL, t.on());
        assertEquals(6, t.when().markSeconds(), 1e-9, "marked_by defaults to a 6 second window");
        assertEquals(0.3, t.chanceAt(3), 1e-9);
    }

    @Test
    void reportsBadEffects() throws Exception {
        ContentIssues issues = new ContentIssues();
        parse("""
                t:
                  class: seeker
                  name: 시험
                  tier: 11
                  column: 1
                  max_rank: 2
                  effects:
                    - {type: wobble, per_rank: 1}
                    - {type: damage, per_rank: 0}
                    - {type: damage, when: {target_health: 0.5}, per_rank: 0.1}
                    - {type: cooldown, per_rank: 0.9}
                    - type: trigger
                      on: crit
                      outcome: {type: mana, per_rank: 2}
                """, issues);
        String all = issues.all().toString();
        assertTrue(all.contains("tier"), all);
        assertTrue(all.contains("unknown talent effect 'wobble'"), all);
        assertTrue(all.contains("outside") && all.contains("or zero"), all);
        assertTrue(all.contains("unknown condition 'target_health'"), all);
        assertTrue(all.contains("use event:"), all);
    }

    @Test
    void synergiesHaveOneRankAndTheirOwnCategory() throws Exception {
        ContentIssues issues = new ContentIssues();
        TalentNode n = parse("""
                t:
                  class: vanguard
                  synergy: true
                  name: 시너지
                  tier: 1
                  column: 0
                  skills: [charge_slash, leap_slam]
                  effects:
                    - {type: damage, skills: [leap_slam], per_rank: 0.25}
                """, issues);
        assertEquals(List.of(), issues.all().stream().map(Object::toString).toList());
        assertEquals("synergy", n.category());
        assertEquals(1, n.maxRank());
        assertEquals(List.of("charge_slash", "leap_slam"), n.skills());
        assertEquals("gui/talent_synergy_locked", n.icon("locked"));
        assertEquals("gui/talent_synergy", n.icon("learned"));
    }
}
