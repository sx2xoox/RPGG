package gg.resona.clazz.stance;

import gg.resona.clazz.content.BundledClassContent;
import gg.resona.clazz.model.ClassDef;
import gg.resona.clazz.model.WeaponFamily;
import gg.resona.item.model.WeaponType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwingControllerTest {

    @Test
    void meleeFamiliesSwingAtTheirConfiguredPace() {
        WeaponFamily sword = new WeaponFamily(WeaponType.GREATSWORD, "x", WeaponFamily.BasicAttack.MELEE, null, true, "s", 1.25);
        assertEquals(0.8, SwingController.attacksPerSecond(sword), 1e-9);
        WeaponFamily vanilla = new WeaponFamily(WeaponType.GREATSWORD, "x", WeaponFamily.BasicAttack.MELEE, null, true, "s", 0);
        assertTrue(Double.isNaN(SwingController.attacksPerSecond(vanilla)));
        WeaponFamily bow = new WeaponFamily(WeaponType.BOW, "x", WeaponFamily.BasicAttack.BOW, null, false, "s", 0);
        assertTrue(Double.isNaN(SwingController.attacksPerSecond(bow)));
        assertTrue(Double.isNaN(SwingController.attacksPerSecond(null)));
    }

    @Test
    void everyBundledMeleeFamilySetsASwing() {
        for (ClassDef c : BundledClassContent.get().classes.values()) {
            for (WeaponFamily f : c.weapons().values()) {
                if (f.basic() == WeaponFamily.BasicAttack.MELEE) {
                    assertTrue(f.swing() >= 0.5 && f.swing() <= 1.5, c.id() + " " + f.type().id());
                }
            }
        }
    }
}
