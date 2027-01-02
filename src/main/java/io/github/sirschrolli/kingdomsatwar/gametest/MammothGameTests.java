package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mammoth.Mammoth;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das Mammut (3.4.4): Gesattelt trägt es zwei Reiter hintereinander, mit einer Truhe Packtaschen für 15 Stapel. Sein Ansturm trampelt
 * Feinde nieder – nie Spieler –, und wer mit einem einzigen Ansturm drei Feinde niedertrampelt, bekommt den Erfolg „Ansturm!“. Greift
 * jemand ein wildes Mammut an, stürmt die ganze Herde auf ihn los (nur die wilden Großen, nicht die zahmen, nicht die Kälber). Es friert
 * nicht und sinkt im Pulverschnee nicht ein.
 */
final class MammothGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RIDE =
            ModGameTests.TEST_FUNCTIONS.register("mammoth_ride", () -> MammothGameTests::ride);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STAMPEDE =
            ModGameTests.TEST_FUNCTIONS.register("mammoth_stampede", () -> MammothGameTests::stampede);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HERD =
            ModGameTests.TEST_FUNCTIONS.register("mammoth_herd", () -> MammothGameTests::herd);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COLD =
            ModGameTests.TEST_FUNCTIONS.register("mammoth_cold", () -> MammothGameTests::cold);

    private MammothGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(RIDE, STAMPEDE, HERD, COLD)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at, float yaw) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0f, true);
        player.setHealth(player.getMaxHealth());
        player.getInventory().clearContent();
        player.level().getChunkSource().move(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static Mammoth mammoth(GameTestHelper helper, Vec3 rel, float yaw) {
        ServerLevel level = helper.getLevel();
        Mammoth mammoth = Legends.MAMMOTH.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(rel);
        mammoth.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mammoth.setYHeadRot(yaw);
        mammoth.setYBodyRot(yaw);
        mammoth.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.SPAWN_ITEM_USE, null);
        level.addFreshEntity(mammoth);
        return mammoth;
    }

    /** Gezähmt und gesattelt. */
    private static Mammoth tame(GameTestHelper helper, Vec3 rel, float yaw) {
        Mammoth mammoth = mammoth(helper, rel, yaw);
        mammoth.setTamed(true);
        mammoth.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        return mammoth;
    }

    private static Zombie zombie(GameTestHelper helper, Vec3 rel) {
        Zombie zombie = helper.spawn(ModEntities.ZOMBIE.get(), rel);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        return zombie;
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /** Gesattelt trägt es zwei Reiter (der zweite hinter dem ersten), mehr nicht; ohne Sattel nur einen. Die Truhe gibt 15 Plätze. */
    private static void ride(GameTestHelper helper) {
        Mammoth mammoth = tame(helper, new Vec3(4.5, 1, 4.5), 0.0f);
        Mammoth bare = mammoth(helper, new Vec3(4.5, 1, 1.5), 0.0f);
        bare.setTamed(true);
        ServerPlayer first = player(helper, "test-mammoth-1", helper.absoluteVec(new Vec3(2.5, 1, 4.5)), 0.0f);
        ServerPlayer second = player(helper, "test-mammoth-2", helper.absoluteVec(new Vec3(6.5, 1, 4.5)), 0.0f);
        ServerPlayer third = player(helper, "test-mammoth-3", helper.absoluteVec(new Vec3(4.5, 1, 7.5)), 0.0f);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            // aufsitzen wie ein Spieler: mit leerer Hand auf das Mammut klicken
            mammoth.interact(first, InteractionHand.MAIN_HAND, first.position());
            helper.assertTrue(first.getVehicle() == mammoth, "Der erste Reiter kommt nicht hinauf");
            mammoth.interact(second, InteractionHand.MAIN_HAND, second.position());
            helper.assertTrue(second.getVehicle() == mammoth, "Der zweite Reiter kommt nicht hinauf");
            mammoth.interact(third, InteractionHand.MAIN_HAND, third.position());
            helper.assertTrue(third.getVehicle() == null, "Auch ein dritter Reiter findet Platz");
            helper.assertTrue(!third.startRiding(mammoth, false, false), "Auch ein dritter Reiter findet Platz");
            helper.assertTrue(mammoth.getPassengers().size() == 2, "Es trägt nicht zwei Reiter: " + mammoth.getPassengers().size());
            helper.assertTrue(mammoth.getControllingPassenger() == first, "Der erste Reiter lenkt nicht");
        }).thenIdle(2).thenExecute(() -> {
            // es schaut nach Süden (+z): der zweite sitzt weiter nördlich als der erste, und beide oben auf dem Rücken
            helper.assertTrue(second.getZ() < first.getZ() - 0.4, "Der zweite Reiter sitzt nicht hinter dem ersten: " + first.getZ() + " / "
                    + second.getZ());
            helper.assertTrue(first.getY() > mammoth.getY() + 2.0, "Der Reiter sitzt nicht oben auf dem Rücken: " + (first.getY() - mammoth.getY()));
            third.stopRiding();
            helper.assertTrue(third.startRiding(bare, false, false), "Auf das ungesattelte kommt keiner hinauf");
            helper.assertTrue(!first.startRiding(bare, false, false), "Ohne Sattel trägt es zwei");
            helper.assertTrue(mammoth.getInventorySize() == 0, "Ohne Truhe hat es Platz: " + mammoth.getInventorySize());
            // die Truhe anlegen wie ein Spieler: Dann gibt es 15 Plätze (500 … 514), aber keinen sechzehnten
            var chest = mammoth.getSlot(499);
            helper.assertTrue(chest != null && chest.set(new ItemStack(Items.CHEST)), "Es nimmt keine Truhe");
            helper.assertTrue(mammoth.getInventorySize() == 15, "Die Packtaschen fassen nicht 15 Stapel: " + mammoth.getInventorySize());
            var last = mammoth.getSlot(514);
            helper.assertTrue(last != null && last.set(new ItemStack(Items.IRON_INGOT, 64)), "Der fünfzehnte Platz fehlt");
            helper.assertTrue(mammoth.getSlot(515) == null, "Es gibt einen sechzehnten Platz");
            for (ServerPlayer player : List.of(first, second, third)) {
                player.stopRiding();
                leave(player);
            }
            mammoth.discard();
            bare.discard();
        }).thenSucceed();
    }

    /**
     * Der Ansturm trampelt Zombies nieder, aber keinen Spieler, der im Weg steht – und mit einem Spieler im Sattel bringen drei
     * niedergetrampelte Zombies den Erfolg „Ansturm!“.
     */
    private static void stampede(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // erst ohne Reiter: ein Zombie und ein Spieler vor ihm
        Mammoth mammoth = tame(helper, new Vec3(2.5, 1, 1.5), 0.0f);
        mammoth.setNoAi(true);
        Zombie zombie = zombie(helper, new Vec3(2.0, 1, 3.6));
        ServerPlayer bystander = player(helper, "test-mammoth-bystander", helper.absoluteVec(new Vec3(3.2, 1, 3.6)), 180.0f);
        // dann mit Reiter: drei Zombies vor ihm
        Mammoth ridden = tame(helper, new Vec3(6.5, 1, 1.5), 0.0f);
        ServerPlayer rider = player(helper, "test-mammoth-rider", helper.absoluteVec(new Vec3(8.5, 1, 1.5)), 0.0f);
        List<Zombie> horde = List.of(zombie(helper, new Vec3(5.5, 1, 3.5)), zombie(helper, new Vec3(6.5, 1, 3.9)),
                zombie(helper, new Vec3(7.5, 1, 3.5)));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(rider.startRiding(ridden, false, false), "Der Reiter kommt nicht hinauf");
            mammoth.stampede(1.0f);
            ridden.stampede(1.0f);
            helper.assertTrue(mammoth.isCharging(), "Es senkt die Stoßzähne nicht");
        }).thenWaitUntil(() -> {
            helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "Der Zombie wird nicht niedergetrampelt");
            for (Zombie z : horde) {
                helper.assertTrue(z.getHealth() < z.getMaxHealth(), "Nicht alle drei Zombies werden niedergetrampelt");
            }
        }).thenExecute(() -> {
            helper.assertTrue(bystander.getHealth() == bystander.getMaxHealth(), "Es trampelt einen Spieler nieder");
            helper.assertTrue(rider.getHealth() == rider.getMaxHealth(), "Es trampelt seinen Reiter nieder");
            AdvancementHolder stampede = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/mammoth_stampede"));
            helper.assertTrue(stampede != null && rider.getAdvancements().getOrStartProgress(stampede).isDone(), "Kein Erfolg „Ansturm!“");
        }).thenWaitUntil(() -> helper.assertTrue(!mammoth.isCharging(), "Der Ansturm hört nicht auf")).thenExecute(() -> {
            rider.stopRiding();
            leave(rider);
            leave(bystander);
            mammoth.discard();
            ridden.discard();
        }).thenSucceed();
    }

    /** Wer ein wildes Mammut angreift, den greift die Herde an und trampelt ihn nieder; das zahme und das Kalb bleiben ruhig. */
    private static void herd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mammoth hit = mammoth(helper, new Vec3(1.5, 1, 1.5), 0.0f);
        Mammoth friend = mammoth(helper, new Vec3(7.5, 1, 1.5), 0.0f);
        Mammoth tamed = mammoth(helper, new Vec3(7.5, 1, 7.5), 0.0f);
        tamed.setTamed(true);
        Mammoth calf = mammoth(helper, new Vec3(1.5, 1, 7.5), 0.0f);
        calf.setAge(-24000);
        ServerPlayer player = player(helper, "test-mammoth-hunter", helper.absoluteVec(new Vec3(4.5, 1, 4.5)), 0.0f);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            hit.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
        }).thenWaitUntil(() -> {
            helper.assertTrue(hit.getTarget() == player, "Das angegriffene Mammut wehrt sich nicht");
            helper.assertTrue(friend.getTarget() == player, "Die Herde hilft nicht");
        }).thenExecute(() -> {
            helper.assertTrue(tamed.getTarget() == null, "Auch das zahme Mammut greift an");
            helper.assertTrue(calf.getTarget() == null, "Auch das Kalb greift an");
        }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < player.getMaxHealth() - 4.0f, "Die Herde trampelt den Angreifer nicht nieder"))
                .thenExecute(() -> {
                    leave(player);
                    for (Mammoth mammoth : List.of(hit, friend, tamed, calf)) {
                        mammoth.discard();
                    }
                }).thenSucceed();
    }

    /** Die Kälte kann ihm nichts: Es steht auf Pulverschnee, ohne einzusinken, und friert nicht. */
    private static void cold(GameTestHelper helper) {
        for (int x = 2; x <= 7; x++) {
            for (int z = 2; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.POWDER_SNOW);
            }
        }
        Mammoth mammoth = mammoth(helper, new Vec3(4.5, 2, 4.5), 0.0f);
        mammoth.setNoAi(true);
        helper.assertTrue(!mammoth.canFreeze(), "Es kann frieren");
        helper.startSequence().thenIdle(40).thenExecute(() -> {
            helper.assertTrue(mammoth.getY() >= helper.absoluteVec(new Vec3(0, 2, 0)).y - 0.05, "Es sinkt im Pulverschnee ein: " + mammoth.getY());
            helper.assertTrue(mammoth.getTicksFrozen() == 0, "Es friert im Schnee");
            mammoth.discard();
        }).thenSucceed();
    }
}
