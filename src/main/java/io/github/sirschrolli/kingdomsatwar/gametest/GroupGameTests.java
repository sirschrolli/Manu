package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.army.Recruitment;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.group.Combos;
import io.github.sirschrolli.kingdomsatwar.group.Downed;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.group.TroopLoans;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.quest.Quest;
import io.github.sirschrolli.kingdomsatwar.quest.QuestTemplate;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Gemeinsam spielen (seit 1.0 Beta 17): Gruppen gründen, verlassen und speichern, Frieden untereinander, geteilte Erfahrung und Aufträge,
 * Aufhelfen, Kombo-Schläge und verliehene Truppen – mit zwei und drei Spielern auf dem Testserver.
 */
final class GroupGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        test("group_members", GroupGameTests::members);
        test("group_peace", GroupGameTests::peace);
        test("group_share", GroupGameTests::share);
        test("group_troops", GroupGameTests::troops);
        test("downed_help", GroupGameTests::help);
        test("downed_late", GroupGameTests::late);
        test("downed_alone", GroupGameTests::alone);
        test("combo_strikes", GroupGameTests::combo);
    }

    private GroupGameTests() {}

    private static void test(String name, Consumer<GameTestHelper> function) {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register(name, () -> function));
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.getKey(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, double x, double z) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new EmbeddedChannel[1], 0);
        player.getInventory().clearContent();
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            Groups.leave(player);
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static void join(GameTestHelper helper, ServerPlayer host, ServerPlayer guest) {
        Groups.Result invited = Groups.invite(host, guest);
        helper.assertTrue(invited.success(), "Einladung scheitert: " + invited.message().getString());
        Groups.Result accepted = Groups.accept(guest, host.getUUID());
        helper.assertTrue(accepted.success(), "Beitritt scheitert: " + accepted.message().getString());
    }

    private static void strike(ServerLevel level, LivingEntity victim, ServerPlayer player, float amount) {
        victim.hurtServer(level, level.damageSources().playerAttack(player), amount);
    }

    // =====================================================================================
    // Die Gruppe
    // =====================================================================================

    /** Einladen, annehmen, ablehnen, entfernen, Führung weitergeben, verlassen; zu zweit reicht es, allein löst sie sich auf; Speichern. */
    private static void members(GameTestHelper helper) {
        ServerPlayer a = player(helper, "gruppe-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "gruppe-b", 5.5, 3.5);
        ServerPlayer c = player(helper, "gruppe-c", 7.5, 3.5);
        try {
            helper.assertTrue(!Groups.invite(a, a).success(), "Man kann sich selbst einladen");
            helper.assertTrue(!Groups.accept(b, a.getUUID()).success(), "Beitritt ohne Einladung");
            helper.assertTrue(Groups.invite(a, b).success() && Groups.decline(b, a.getUUID()).success(), "Ablehnen geht nicht");
            helper.assertTrue(!Groups.accept(b, a.getUUID()).success(), "Eine abgelehnte Einladung gilt noch");
            join(helper, a, b);
            helper.assertTrue(Groups.together(a.getUUID(), b.getUUID()) && Groups.together(a, b), "a und b gehören nicht zusammen");
            helper.assertFalse(Groups.together(a, a), "Einer allein ist keine Gruppe");
            helper.assertFalse(Groups.together(a, c), "c gehört schon dazu");
            join(helper, b, c);   // auch ein Mitglied darf einladen
            helper.assertValueEqual(Groups.partyOf(c).members().size(), 3, "Mitglieder");
            helper.assertTrue(Groups.partyOf(c).leader().equals(a.getUUID()), "a führt nicht an");
            helper.assertValueEqual(Groups.mates(b).size(), 2, "Freunde von b");
            helper.assertFalse(Groups.kick(b, c.getUUID()).success(), "b darf entfernen, ohne Anführer zu sein");
            helper.assertTrue(Groups.lead(a, b.getUUID()).success() && Groups.partyOf(a).leader().equals(b.getUUID()), "Führung nicht weitergegeben");

            // speichern und laden
            Groups groups = Groups.of(helper.getLevel().getServer());
            var tag = Groups.CODEC.encodeStart(NbtOps.INSTANCE, groups).getOrThrow();
            Groups copy = Groups.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
            helper.assertTrue(copy.party(a.getUUID()) != null && copy.party(a.getUUID()).members().size() == 3
                    && copy.party(a.getUUID()).leader().equals(b.getUUID()), "Die Gruppe übersteht das Speichern nicht");

            helper.assertTrue(Groups.kick(b, c.getUUID()).success() && Groups.partyOf(c) == null, "c ist noch dabei");
            helper.assertTrue(Groups.leave(b).success(), "b kann nicht gehen");
            helper.assertTrue(Groups.partyOf(a) == null && Groups.partyOf(b) == null, "Eine Gruppe aus einem Spieler bleibt bestehen");
            helper.assertFalse(Groups.together(a, b), "Nach dem Gehen noch Verbündete");
        } finally {
            remove(helper, a, b, c);
        }
        helper.succeed();
    }

    /** Freunde und ihre Soldaten verletzen einander nicht; ohne Gruppe schon. */
    private static void peace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer a = player(helper, "frieden-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "frieden-b", 5.5, 3.5);
        SoldierEntity soldier = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(6, 1, 6));
        soldier.recruitBy(b);
        try {
            float before = soldier.getHealth();
            strike(level, soldier, a, 4.0f);
            helper.assertTrue(soldier.getHealth() < before, "Ohne Gruppe trifft a den Soldaten von b nicht – der Test prüft nichts");
            soldier.setHealth(soldier.getMaxHealth());
            soldier.damageCooldownTime = 0;
            join(helper, a, b);
            strike(level, soldier, a, 4.0f);
            helper.assertTrue(soldier.getHealth() == soldier.getMaxHealth(), "a verletzt den Soldaten seines Freundes");
            strike(level, b, a, 4.0f);
            helper.assertTrue(b.getHealth() == b.getMaxHealth(), "a verletzt seinen Freund");
            helper.assertTrue(soldier.isAlliedTo(a) && a.isAlliedTo(soldier) && a.isAlliedTo(b), "Freunde gelten nicht als Verbündete");
            helper.assertFalse(soldier.canAttack(a), "Der Soldat würde den Freund seines Herrn angreifen");
        } finally {
            soldier.discard();
            remove(helper, a, b);
        }
        helper.succeed();
    }

    /** Wer dabeisteht, bekommt Heldenerfahrung ab, und die Jagd zählt für beide; ein Auftrag lässt sich teilen. */
    private static void share(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer a = player(helper, "teilen-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "teilen-b", 5.5, 3.5);
        try {
            join(helper, a, b);
            Quest hunt = new Quest(QuestTemplate.NIGHT_WATCH.id(), 5, 0, 10, 10, 1, ItemStack.EMPTY);
            helper.assertTrue(Quests.take(a, hunt) && Quests.take(b, hunt), "Auftrag nicht angenommen");
            helper.assertFalse(Quests.take(b, hunt), "Derselbe Auftrag zweimal");
            int before = HeroLevel.of(b).experience();
            Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 6));
            strike(level, zombie, a, 1000.0f);
            helper.assertTrue(!zombie.isAlive(), "Der Zombie lebt noch");
            helper.assertTrue(HeroLevel.of(b).experience() > before, "b bekommt keine Erfahrung");
            helper.assertValueEqual(Quests.of(a).active().getFirst().progress(), 1, "Jagd von a");
            helper.assertValueEqual(Quests.of(b).active().getFirst().progress(), 1, "Jagd von b");
            // beide schlagen zu (seit 1.1.2 zählt der Sieg beiden selbst): jede Jagd eins weiter, die Erfahrung einmal ganz, nicht noch die Hälfte dazu
            int earned = HeroLevel.of(b).experience();
            Mob another = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(5, 1, 6));
            strike(level, another, b, 1.0f);
            another.damageCooldownTime = 0;
            strike(level, another, a, 1000.0f);
            helper.assertValueEqual(HeroLevel.of(b).experience() - earned, HeroLevel.killExperience(another), "Heldenerfahrung für den gemeinsamen Kampf");
            helper.assertValueEqual(Quests.of(a).active().getFirst().progress(), 2, "Jagd von a nach dem gemeinsamen Kampf");
            helper.assertValueEqual(Quests.of(b).active().getFirst().progress(), 2, "Jagd von b nach dem gemeinsamen Kampf");
        } finally {
            remove(helper, a, b);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Truppen verleihen
    // =====================================================================================

    /** Zwei von drei Soldaten verliehen: Sie hören auf den Freund, zählen aber beim Herrn; zurückgerufen und beim Verlassen kehren sie heim. */
    private static void troops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer a = player(helper, "truppen-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "truppen-b", 5.5, 3.5);
        List<SoldierEntity> soldiers = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SoldierEntity soldier = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(2 + 2 * i, 1, 6));
            soldier.recruitIntoField(a);
            soldiers.add(soldier);
        }
        try {
            List<Integer> two = new ArrayList<>();
            for (SoldierType type : SoldierType.values()) {
                two.add(type == SoldierType.SWORDSMAN ? 2 : 0);
            }
            helper.assertFalse(TroopLoans.lend(a, b.getUUID(), two).success(), "Ohne Gruppe verliehen");
            join(helper, a, b);
            Groups.Result lent = TroopLoans.lend(a, b.getUUID(), two);
            helper.assertTrue(lent.success(), "Nicht verliehen: " + lent.message().getString());
            helper.assertValueEqual((int) soldiers.stream().filter(soldier -> soldier.isOwnedBy(b)).count(), 2, "Soldaten bei b");
            helper.assertValueEqual(Recruitment.armySize(level, a.getUUID()), 3, "Heer von a");
            helper.assertValueEqual(Recruitment.armySize(level, b.getUUID()), 0, "Heer von b");
            helper.assertTrue(TroopLoans.recall(a, b.getUUID()).success(), "Nicht zurückgerufen");
            helper.assertTrue(soldiers.stream().allMatch(soldier -> soldier.isOwnedBy(a)), "Nicht alle kehren zurück");
            helper.assertFalse(TroopLoans.recall(a, b.getUUID()).success(), "Zweimal zurückgerufen");
            // noch einmal verliehen; geht der Freund, kehren sie von selbst heim
            helper.assertTrue(TroopLoans.lend(a, b.getUUID(), two).success(), "Beim zweiten Mal nicht verliehen");
            Groups.leave(b);
            helper.assertTrue(soldiers.stream().allMatch(soldier -> soldier.isOwnedBy(a)), "Nach dem Ende der Gruppe dienen sie noch b");
            helper.assertValueEqual(Recruitment.armySize(level, a.getUUID()), 3, "Heer von a am Ende");
        } finally {
            soldiers.forEach(SoldierEntity::discard);
            remove(helper, a, b);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Aufhelfen
    // =====================================================================================

    private static void kill(GameTestHelper helper, ServerPlayer victim, Mob killer) {
        victim.damageCooldownTime = 0;
        Downed.trial(() -> victim.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(killer), 1000.0f));
    }

    /** Gefallen, unverwundbar, von Feinden in Ruhe gelassen – und nach drei Sekunden Hilfe steht er wieder. */
    private static void help(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer a = player(helper, "helfen-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "helfen-b", 5.0, 3.5);
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(3, 1, 7));
        zombie.setTarget(a);
        kill(helper, a, zombie);
        helper.assertTrue(a.isAlive() && Downed.is(a), "a liegt nicht am Boden (Leben " + a.getHealth() + ")");
        helper.assertTrue(a.getForcedPose() == Pose.SWIMMING, "a steht noch");
        helper.assertTrue(zombie.getTarget() == null, "Der Zombie lässt nicht von ihm ab");
        zombie.setTarget(a);
        helper.assertTrue(zombie.getTarget() == null, "Der Zombie nimmt ihn wieder ins Visier");
        a.damageCooldownTime = 0;
        a.hurtServer(level, level.damageSources().mobAttack(zombie), 1000.0f);
        a.heal(10.0f);
        helper.assertTrue(a.isAlive() && a.getHealth() == 1.0f, "Am Boden trifft ihn noch etwas oder er heilt: " + a.getHealth());
        helper.assertTrue(a.getAttributeValue(Attributes.JUMP_STRENGTH) == 0.0, "Am Boden kann er springen");
        int[] ticks = new int[1];
        helper.onEachTick(() -> {
            if (!Downed.is(a)) {
                return;
            }
            if (ticks[0]++ % 4 == 0) {
                Downed.touch(b, a);
            }
            a.doTick();
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(Downed.is(a), "a liegt noch am Boden");
            helper.assertTrue(a.isAlive() && a.getHealth() >= 6.0f, "a steht nicht richtig auf: " + a.getHealth());
            helper.assertTrue(a.getForcedPose() == null && a.getAttributeValue(Attributes.JUMP_STRENGTH) > 0.0, "a kriecht noch");
            helper.assertTrue(ticks[0] >= Downed.HELP && ticks[0] <= Downed.HELP + 10, "Es dauerte " + ticks[0] + " Ticks");
            zombie.discard();
            remove(helper, a, b);
        });
    }

    /** Hilft niemand, stirbt er, wenn die Zeit um ist – und nur einmal. */
    private static void late(GameTestHelper helper) {
        ServerPlayer a = player(helper, "spaet-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "spaet-b", 7.5, 7.5);
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(3, 1, 7));
        kill(helper, a, zombie);
        helper.assertTrue(Downed.is(a) && a.isAlive(), "a liegt nicht am Boden");
        Downed.hurry(a, 20);
        helper.onEachTick(() -> {
            if (Downed.is(a)) {
                a.doTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(Downed.is(a), "a liegt noch am Boden");
            helper.assertTrue(a.isDeadOrDying(), "a lebt noch: " + a.getHealth());
            zombie.discard();
            remove(helper, a, b);
        });
    }

    /** Ist niemand da, der helfen könnte, oder ist es ein Tod, gegen den nichts hilft, stirbt man wie immer. */
    private static void alone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer a = player(helper, "allein-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "allein-b", 5.5, 3.5);
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(3, 1, 7));
        try {
            helper.assertFalse(Downed.catchable(a, level.damageSources().fellOutOfWorld()), "Im Nichts fängt ihn jemand auf");
            helper.assertFalse(Downed.catchable(a, level.damageSources().playerAttack(b)), "Im Zweikampf gegen einen Fremden bleibt er am Leben");
            helper.assertTrue(Downed.catchable(a, level.damageSources().mobAttack(zombie)), "Ein Zombie zählt nicht");
            join(helper, a, b);
            helper.assertTrue(Downed.helpers(a).contains(b), "b könnte helfen");
            // liegen beide am Boden, hilft keiner mehr
            kill(helper, b, zombie);
            helper.assertTrue(Downed.is(b), "b liegt nicht am Boden");
            helper.assertFalse(Downed.helpers(a).contains(b), "Wer selbst am Boden liegt, hilft niemandem");
            // ein /kill gilt immer
            b.kill(level);
            helper.assertTrue(b.isDeadOrDying(), "b übersteht /kill");
        } finally {
            zombie.discard();
            remove(helper, a, b);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Kombo-Schläge
    // =====================================================================================

    /** Abwechselnde Hiebe zählen (auch gleich nacheinander) und werden stärker; der achte entlädt die Kombo; einer allein baut keine auf. */
    private static void combo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer a = player(helper, "kombo-a", 3.5, 3.5);
        ServerPlayer b = player(helper, "kombo-b", 5.5, 3.5);
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 6));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        zombie.setHealth(1000.0f);
        float[] lost = new float[Combos.BURST + 1];
        ServerPlayer[] turn = {a, b};
        for (int hit = 1; hit <= Combos.BURST; hit++) {
            int number = hit;
            helper.runAfterDelay(5L * hit, () -> {
                float before = zombie.getHealth();
                strike(level, zombie, turn[number % 2], 10.0f);
                lost[number] = before - zombie.getHealth();
                if (number < Combos.BURST) {
                    helper.assertValueEqual(Combos.count(zombie), number, "Hiebe der Kombo");
                }
            });
        }
        helper.runAfterDelay(5L * Combos.BURST + 5L, () -> {
            // (Monster sind etwas zäher als ihr Rüstungswert sagt: Aus 10 werden 9)
            helper.assertTrue(lost[1] > 7.0f && lost[1] <= 10.0f, "Der erste Hieb ist schon verstärkt: " + lost[1]);
            helper.assertTrue(lost[2] > lost[1] && lost[7] > lost[2] + 1.0f, "Die Kombo wächst nicht: " + java.util.Arrays.toString(lost));
            helper.assertTrue(lost[8] > lost[7] + 2.0f, "Der achte Hieb entlädt sie nicht: " + java.util.Arrays.toString(lost));
            helper.assertValueEqual(Combos.count(zombie), 0, "Hiebe nach der Entladung");
            // einer allein
            for (int i = 0; i < 4; i++) {
                zombie.damageCooldownTime = 0;
                strike(level, zombie, a, 10.0f);
            }
            helper.assertValueEqual(Combos.count(zombie), 1, "Einer allein baut eine Kombo auf");
            zombie.discard();
            remove(helper, a, b);
            helper.succeed();
        });
    }
}
