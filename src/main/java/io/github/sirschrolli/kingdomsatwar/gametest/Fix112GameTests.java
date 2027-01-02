package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.magic.StaffMastery;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1.2: Wer mitgekämpft hat, bekommt seine Erfahrung, auch wenn eine Wache den letzten Schlag setzt. */
final class Fix112GameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUARDS =
            ModGameTests.TEST_FUNCTIONS.register("fix112_guard_kill", () -> Fix112GameTests::guardKill);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LONG_FIGHT =
            ModGameTests.TEST_FUNCTIONS.register("fix112_long_fight", () -> Fix112GameTests::longFight);

    private Fix112GameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(GUARDS, LONG_FIGHT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 240, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void hurt(ServerLevel level, Mob victim, DamageSource source, float amount) {
        victim.damageCooldownTime = 0;
        victim.hurtServer(level, source, amount);
    }

    private static int gained(ServerPlayer player, int before) {
        return HeroLevel.of(player).experience() - before;
    }

    /**
     * Ein Spieler trifft, die Wache eines anderen setzt den letzten Schlag: Er bekommt die volle Heldenerfahrung, ihr Herr das Viertel, wer nur
     * zusieht nichts. Ebenso, wenn der Gegner danach verbrennt. Was /kill holt, bringt nichts. Der Zauberstab lernt mit.
     */
    private static void guardKill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer fighter = VampireGameTests.survivor(helper, new Vec3(2.5, 2.0, 2.5));
        ServerPlayer lord = VampireGameTests.survivor(helper, new Vec3(3.5, 2.0, 2.5));
        ServerPlayer onlooker = VampireGameTests.survivor(helper, new Vec3(4.5, 2.0, 2.5));
        SoldierEntity guard = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(6, 2, 2));
        try {
            guard.setOwner(lord);
            guard.setNoAi(true);
            for (ServerPlayer player : List.of(fighter, lord, onlooker)) {
                HeroLevel.set(player, HeroLevel.Hero.NONE);
            }
            Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 6, 2, 6);
            int full = HeroLevel.killExperience(husk);
            int share = Math.round(full * HeroLevel.FOLLOWER_SHARE);
            hurt(level, husk, level.damageSources().playerAttack(fighter), 1.0f);
            hurt(level, husk, level.damageSources().mobAttack(guard), 1000.0f);
            helper.assertTrue(!husk.isAlive(), "Der Wüstenzombie lebt noch");
            helper.assertValueEqual(gained(fighter, 0), full, "Heldenerfahrung dessen, der mitgekämpft hat");
            helper.assertValueEqual(gained(lord, 0), share, "Anteil des Herrn der Wache");
            helper.assertValueEqual(gained(onlooker, 0), 0, "Heldenerfahrung dessen, der nur zusah");

            // zwei Spieler schlagen, einer setzt den letzten Schlag: beide die volle
            Mob second = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 6, 2, 5);
            hurt(level, second, level.damageSources().playerAttack(onlooker), 1.0f);
            hurt(level, second, level.damageSources().playerAttack(fighter), 1000.0f);
            helper.assertValueEqual(gained(fighter, full), full, "Heldenerfahrung für den letzten Schlag");
            helper.assertValueEqual(gained(onlooker, 0), full, "Heldenerfahrung für den ersten Schlag");

            // getroffen, dann verbrannt; und was /kill holt, bringt nichts
            Mob third = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 6, 2, 4);
            hurt(level, third, level.damageSources().playerAttack(fighter), 1.0f);
            hurt(level, third, level.damageSources().onFire(), 1000.0f);
            helper.assertValueEqual(gained(fighter, 2 * full), full, "Heldenerfahrung, wenn der Gegner danach verbrennt");
            Mob fourth = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 6, 2, 3);
            hurt(level, fourth, level.damageSources().playerAttack(fighter), 1.0f);
            hurt(level, fourth, level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertValueEqual(gained(fighter, 3 * full), 0, "Heldenerfahrung für /kill");

            // der Zauberstab: Treffer und Tod, auch wenn die Wache zuschlägt; erschlägt er ihn selbst mit etwas anderem, lernt der Stab nichts daraus
            ItemStack staff = new ItemStack(ModItems.AETHERIT_STAFF.get());
            fighter.getInventory().setItem(fighter.getInventory().getSelectedSlot(), staff);
            Mob fifth = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 5, 2, 6);
            hurt(level, fifth, level.damageSources().indirectMagic(fighter, fighter), 1.0f);
            hurt(level, fifth, level.damageSources().mobAttack(guard), 1000.0f);
            int learned = StaffMastery.HIT_XP + StaffMastery.KILL_XP;
            helper.assertValueEqual(StaffMastery.xp(staff), learned, "Erfahrung des Stabs, wenn die Wache den letzten Schlag setzt");
            Mob sixth = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 5, 2, 5);
            hurt(level, sixth, level.damageSources().mobAttack(guard), 1000.0f);
            helper.assertValueEqual(StaffMastery.xp(staff), learned, "Erfahrung des Stabs für einen fremden Sieg");
        } finally {
            guard.discard();
            for (ServerPlayer player : List.of(fighter, lord, onlooker)) {
                level.getServer().getPlayerList().remove(player);
            }
        }
        helper.succeed();
    }

    private static int orbs(ServerLevel level, Mob near) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, near.getBoundingBox().inflate(1.5)).size();
    }

    /**
     * Ein langer Kampf: Sechs Sekunden nach seinem Treffer fällt der Gegner durch die Wache. Minecraft rechnet ihn da nicht mehr an, wir schon:
     * Heldenerfahrung und Erfahrungskugeln. Wen nur die Wache traf, der lässt wie immer keine fallen.
     */
    private static void longFight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer fighter = VampireGameTests.survivor(helper, new Vec3(2.5, 2.0, 2.5));
        SoldierEntity guard = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(6, 2, 2));
        guard.setNoAi(true);
        Mob husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 6, 2, 6);
        hurt(level, husk, level.damageSources().playerAttack(fighter), 1.0f);
        helper.runAfterDelay(120, () -> {
            try {
                helper.assertTrue(husk.isAlive(), "Der Wüstenzombie lebt nicht mehr");
                Mob stranger = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 2, 6);
                hurt(level, stranger, level.damageSources().mobAttack(guard), 1000.0f);
                helper.assertValueEqual(orbs(level, stranger), 0, "Erfahrungskugeln, wenn nur die Wache kämpfte");
                int before = HeroLevel.of(fighter).experience();
                hurt(level, husk, level.damageSources().mobAttack(guard), 1000.0f);
                helper.assertTrue(!husk.isAlive(), "Der Wüstenzombie lebt noch");
                helper.assertTrue(gained(fighter, before) >= HeroLevel.killExperience(husk), "keine Heldenerfahrung nach einem langen Kampf");
                helper.assertTrue(husk.getLastHurtByPlayer() == fighter, "Der Sieg gilt nicht dem, der zuletzt traf");
                helper.assertTrue(orbs(level, husk) > 0, "keine Erfahrungskugeln nach einem langen Kampf");
            } finally {
                guard.discard();
                level.getServer().getPlayerList().remove(fighter);
            }
            helper.succeed();
        });
    }
}
