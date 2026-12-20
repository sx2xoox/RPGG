package gg.resona.profile;

import gg.resona.clazz.data.ClassCharacterData;
import gg.resona.clazz.data.ClassKeys;
import gg.resona.clazz.data.ClassSettings;
import gg.resona.clazz.data.TalentData;
import gg.resona.core.economy.Currency;
import gg.resona.core.economy.WalletData;
import gg.resona.core.economy.WalletService;
import gg.resona.data.Dialect;
import gg.resona.item.equip.EquipmentData;
import gg.resona.item.equip.EquipmentManager;
import gg.resona.quest.data.ActiveQuest;
import gg.resona.quest.data.CompletedQuest;
import gg.resona.quest.data.QuestData;
import gg.resona.quest.runtime.QuestEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * E2E persistence check (HANDOFF §7-1): a character/account written through the real repository and
 * document encoding survives a "restart" (connection closed, fresh repository, reload) with class,
 * specialization, talents, equipment, wallet, quest progress, inventory snapshot and account state
 * intact. Sections owned by modules that never decoded them must round-trip verbatim.
 */
class ProfilePersistenceTest {

    @TempDir
    Path dir;

    private Connection open() throws Exception {
        Class.forName("org.sqlite.JDBC");
        return DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("resona.db"));
    }

    private static void migrate(Connection c) throws Exception {
        try (Statement st = c.createStatement()) {
            for (String step : ProfileRepository.MIGRATIONS) {
                for (String stmt : Dialect.SQLITE.expand(step).split(";\\s*\\n")) {
                    if (!stmt.isBlank()) st.execute(stmt);
                }
            }
        }
    }

    private static ProfileRepository.CharacterSnapshot snapshot(CharacterRecord r) {
        return new ProfileRepository.CharacterSnapshot(r.id(), r.classId(), r.level(), r.xp(), r.paragon(),
                r.paragonXp(), r.playtimeSeconds(), r.version(), r.data().encode());
    }

    @Test
    void characterAndAccountSurviveRestart() throws Exception {
        UUID uuid = UUID.randomUUID();
        long characterId;
        // ---- first boot: create, play, save
        try (Connection c = open()) {
            migrate(c);
            ProfileRepository repo = new ProfileRepository(Dialect.SQLITE);
            Account account = repo.loadOrCreateAccount(c, uuid, "E2E", 3);
            CharacterRecord rec = repo.createCharacter(c, uuid, 0, "vanguard");
            characterId = rec.id();

            rec.level(37);
            rec.xp(123_456);
            rec.addPlaytime(7_200);

            ClassCharacterData clazz = rec.get(ClassKeys.CHARACTER);
            clazz.weapon = "greatsword";
            clazz.kitGranted = true;
            clazz.spec = "titan";
            clazz.specChosenAt = 1_700_000_000_000L;

            TalentData talents = rec.get(ClassKeys.TALENTS);
            talents.ranks.put("vanguard_core_1", 3);
            talents.ranks.put("titan_wall", 5);
            talents.bonusPoints = 2;
            talents.resets = 1;

            EquipmentData equipment = rec.get(EquipmentManager.DATA);
            EquipmentData.Stored ring = new EquipmentData.Stored();
            ring.item = "aGVsbG8td29ybGQ="; // opaque base64 item payload, as stored in production
            ring.uid = "uid-ring-1";
            ring.def = "ring_fields";
            equipment.slots.put("ring_1", ring);

            WalletData wallet = rec.get(WalletService.WALLET);
            wallet.balances.put(Currency.GOLD, 98_765L);
            wallet.balances.put(Currency.SHARD, 42L);
            wallet.earned.put(Currency.GOLD, 150_000L);

            QuestData quests = rec.get(QuestEngine.DATA);
            ActiveQuest active = new ActiveQuest("ch1_02_granary", 2, 1_700_000_100_000L, 2);
            active.set(0, 5);
            active.set(1, 2);
            quests.active.put(active.quest, active);
            quests.completed.put("ch1_01_letter", new CompletedQuest(1_700_000_050_000L));
            quests.completed.put("tut_first_day", new CompletedQuest(1_700_000_040_000L));
            quests.tracked.add("ch1_02_granary");

            VanillaState vanilla = rec.get(ProfileService.VANILLA);
            vanilla.inventory = "aW52ZW50b3J5LXNuYXBzaG90";
            vanilla.world = "resona";
            vanilla.x = 84.5;
            vanilla.y = 64.0;
            vanilla.z = -312.5;
            vanilla.yaw = 90f;
            vanilla.heldSlot = 3;
            vanilla.healthFraction = 0.5;
            vanilla.manaFraction = 0.25;
            vanilla.hasLocation = true;

            // a section no loaded module owns must be preserved verbatim across saves
            rec.data().set(DataKey.character("future.module", FutureSection.class, FutureSection::new),
                    new FutureSection());

            assertTrue(repo.saveCharacter(c, snapshot(rec)), "character save accepted");

            account.activeSlot(0);
            account.unlockedSlots(4);
            ClassSettings settings = account.get(ClassKeys.SETTINGS);
            settings.quickCast = true;
            settings.autoExitStance = false;
            repo.saveAccount(c, account, account.data().encode());
        }

        // ---- restart: fresh connection + repository, reload exactly like pre-login does
        try (Connection c = open()) {
            ProfileRepository repo = new ProfileRepository(Dialect.SQLITE);
            Account account = repo.loadOrCreateAccount(c, uuid, "E2E", 3);
            assertEquals(0, account.activeSlot(), "active slot restored");
            assertEquals(4, account.unlockedSlots(), "unlocked slots restored");
            ClassSettings settings = account.get(ClassKeys.SETTINGS);
            assertTrue(settings.quickCast, "account settings restored");
            assertFalse(settings.autoExitStance, "account settings restored");

            List<CharacterSummary> list = repo.listCharacters(c, uuid);
            assertEquals(1, list.size());
            assertEquals(characterId, list.getFirst().id());
            assertEquals("vanguard", list.getFirst().classId());
            assertEquals(37, list.getFirst().level());

            CharacterRecord rec = repo.loadCharacter(c, uuid, account.activeSlot());
            assertNotNull(rec);
            assertEquals("vanguard", rec.classId(), "class restored");
            assertEquals(37, rec.level());
            assertEquals(123_456, rec.xp());
            assertEquals(7_200, rec.playtimeSeconds());

            ClassCharacterData clazz = rec.peek(ClassKeys.CHARACTER);
            assertEquals("greatsword", clazz.weapon, "weapon family restored");
            assertTrue(clazz.kitGranted);
            assertEquals("titan", clazz.spec, "specialization restored");
            assertEquals(1_700_000_000_000L, clazz.specChosenAt);

            TalentData talents = rec.peek(ClassKeys.TALENTS);
            assertEquals(3, talents.rank("vanguard_core_1"), "talent ranks restored");
            assertEquals(5, talents.rank("titan_wall"));
            assertEquals(2, talents.bonusPoints);
            assertEquals(1, talents.resets);

            EquipmentData equipment = rec.peek(EquipmentManager.DATA);
            EquipmentData.Stored ring = equipment.slots.get("ring_1");
            assertNotNull(ring, "accessory equipment restored");
            assertEquals("uid-ring-1", ring.uid);
            assertEquals("ring_fields", ring.def);
            assertEquals("aGVsbG8td29ybGQ=", ring.item);

            WalletData wallet = rec.peek(WalletService.WALLET);
            assertEquals(98_765L, wallet.balances.get(Currency.GOLD), "gold restored");
            assertEquals(42L, wallet.balances.get(Currency.SHARD), "shards restored");
            assertEquals(150_000L, wallet.earned.get(Currency.GOLD));

            QuestData quests = rec.peek(QuestEngine.DATA);
            ActiveQuest active = quests.active.get("ch1_02_granary");
            assertNotNull(active, "active quest restored");
            assertEquals(5, active.get(0), "quest objective progress restored");
            assertEquals(2, active.get(1));
            assertEquals(1, quests.completed.get("ch1_01_letter").count, "completed quest restored");
            assertEquals(List.of("ch1_02_granary"), quests.tracked);

            VanillaState vanilla = rec.peek(ProfileService.VANILLA);
            assertEquals("aW52ZW50b3J5LXNuYXBzaG90", vanilla.inventory, "inventory snapshot restored");
            assertEquals("resona", vanilla.world);
            assertEquals(84.5, vanilla.x);
            assertEquals(-312.5, vanilla.z);
            assertEquals(3, vanilla.heldSlot);
            assertEquals(0.5, vanilla.healthFraction);
            assertTrue(vanilla.hasLocation);

            assertTrue(rec.data().sectionIds().contains("future.module"),
                    "unknown module section preserved: " + rec.data().sectionIds());

            // a stale writer (old version) must be rejected, not overwrite the restored state
            ProfileRepository.CharacterSnapshot stale = new ProfileRepository.CharacterSnapshot(
                    rec.id(), "seeker", 1, 0, 0, 0, 0, rec.version() - 1, "{}");
            assertFalse(repo.saveCharacter(c, stale), "stale-version save rejected");
            CharacterRecord again = repo.loadCharacter(c, uuid, 0);
            assertEquals("vanguard", again.classId(), "rejected save did not overwrite");
            assertEquals(37, again.level());
        }
    }

    public static final class FutureSection {
        public String note = "keep-me";
        public int value = 7;
    }
}
