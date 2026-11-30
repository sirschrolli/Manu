package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowKnifeGoal;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests von Ritter und Reiter (seit 2.5): die Wurfwaffen (2.5.0) – ein Wurfmesser trifft und bleibt in der Wand stecken, wo man es
 * wieder aufhebt; der Wurfspeer fliegt erst, wenn er ausgeholt ist; die Bola fesselt; Banditen werfen Messer, die man nicht
 * aufheben kann.
 */
final class KnightGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KNIFE =
            ModGameTests.TEST_FUNCTIONS.register("throwing_knife", () -> KnightGameTests::knife);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP =
            ModGameTests.TEST_FUNCTIONS.register("throwing_pickup", () -> KnightGameTests::pickup);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JAVELIN =
            ModGameTests.TEST_FUNCTIONS.register("throwing_javelin", () -> KnightGameTests::javelin);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOLA =
            ModGameTests.TEST_FUNCTIONS.register("throwing_bola", () -> KnightGameTests::bola);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOLA_WALL =
            ModGameTests.TEST_FUNCTIONS.register("throwing_bola_wall", () -> KnightGameTests::bolaWall);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BANDIT =
            ModGameTests.TEST_FUNCTIONS.register("throwing_bandit", () -> KnightGameTests::bandit);

    private KnightGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(KNIFE, PICKUP, JAVELIN, BOLA, BOLA_WALL, BANDIT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Spieler bei {@code pos}, der auf {@code target} schaut (Augenhöhe auf Augenhöhe), mit der Waffe in der Hand. */
    private static ServerPlayer thrower(GameTestHelper helper, BlockPos pos, Vec3 target, ItemStack weapon) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(pos));
        Vec3 look = target.subtract(at.add(0.0, player.getEyeHeight(), 0.0));
        float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
        player.snapTo(at.x, at.y, at.z, yaw, pitch);
        player.setYHeadRot(yaw);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** Nur das eigene Feld (die Felder der anderen Tests liegen gleich daneben). */
    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-2, -1, -2))),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(11, 10, 11))));
    }

    private static void cleanup(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(Entity.class, area(helper), e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    /** Ein Wurfmesser fliegt auf Rechtsklick (eins vom Stapel), trifft einen Zombie, und gleich darauf ruht die Hand kurz. */
    private static void knife(GameTestHelper helper) {
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 7));
        Vec3 aim = zombie.position().add(0.0, 1.0, 0.0);
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(Knights.THROWING_KNIFE.get(), 3));
        float health = zombie.getHealth();
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "Es fliegt nicht genau ein Messer");
        helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "Nach dem Wurf ruht die Hand nicht");
        List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
        helper.assertTrue(thrown.size() == 1 && thrown.getFirst().kind() == ThrowingWeaponItem.Kind.KNIFE && thrown.getFirst().getOwner() == player,
                "Kein Wurfmesser im Flug");
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getHealth() <= health - ThrowingWeaponItem.Kind.KNIFE.damage + 0.01f,
                    "Das Messer trifft nicht (Leben " + zombie.getHealth() + " von " + health + ")");
            remove(helper, player);
            cleanup(helper);
        });
    }

    /** Ein Wurfbeil bleibt in der Wand stecken; wer es geworfen hat, hebt es wieder auf. */
    private static void pickup(GameTestHelper helper) {
        for (int x = 2; x <= 6; x++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(x, y, 7, Blocks.STONE);
            }
        }
        Vec3 aim = helper.absoluteVec(new Vec3(4.5, 2.2, 7.0));
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 3), aim, new ItemStack(Knights.THROWING_AXE.get()));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Das Beil ist noch in der Hand");
        helper.succeedWhen(() -> {
            List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
            helper.assertTrue(thrown.size() == 1 && thrown.getFirst().stuck(), "Das Beil steckt nicht in der Wand");
            ThrownWeaponEntity axe = thrown.getFirst();
            helper.assertTrue(axe.pickup == AbstractArrow.Pickup.ALLOWED, "Das Beil lässt sich nicht aufheben");
            axe.playerTouch(player);
            helper.assertTrue(player.getInventory().countItem(Knights.THROWING_AXE.get()) == 1 && axe.isRemoved(),
                    "Das Beil ist nicht wieder aufgehoben");
            remove(helper, player);
            for (int x = 2; x <= 6; x++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(x, y, 7, Blocks.AIR);
                }
            }
            cleanup(helper);
        });
    }

    /** Der Wurfspeer fliegt nur, wenn er lange genug ausgeholt ist – kurz ausgeholt schwächer, ganz ausgeholt mit voller Kraft. */
    private static void javelin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 aim = helper.absoluteVec(new Vec3(4.5, 3.0, 8.5));
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(Knights.JAVELIN.get(), 3));
        ItemStack javelins = player.getMainHandItem();
        ThrowingWeaponItem item = (ThrowingWeaponItem) javelins.getItem();
        int duration = item.getUseDuration(javelins, player);
        helper.assertFalse(item.releaseUsing(javelins, level, player, duration - (ThrowingWeaponItem.CHARGE_MIN - 3)),
                "Kurz angetippt fliegt der Speer schon");
        helper.assertTrue(javelins.getCount() == 3, "Ein Speer ist fort, ohne zu fliegen");
        helper.assertTrue(item.releaseUsing(javelins, level, player, duration - ThrowingWeaponItem.CHARGE_FULL - 2), "Ganz ausgeholt fliegt der Speer nicht");
        List<ThrownWeaponEntity> thrown = level.getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
        helper.assertTrue(thrown.size() == 1 && thrown.getFirst().kind() == ThrowingWeaponItem.Kind.JAVELIN, "Kein Wurfspeer im Flug");
        double speed = thrown.getFirst().getDeltaMovement().length();
        helper.assertTrue(Math.abs(speed - ThrowingWeaponItem.Kind.JAVELIN.velocity) < 0.25, "Der Speer fliegt nicht mit voller Kraft: " + speed);
        helper.assertTrue(javelins.getCount() == 2, "Es fliegt nicht genau ein Speer");
        remove(helper, player);
        cleanup(helper);
        helper.succeed();
    }

    /**
     * Die Bola fesselt: Der Getroffene kommt kaum vom Fleck (starke Langsamkeit), die Bola hängt um seine Beine – und fällt nach ein
     * paar Sekunden ab (liegt dann am Boden) oder reißt.
     */
    private static void bola(GameTestHelper helper) {
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 6));
        Vec3 aim = zombie.position().add(0.0, 0.9, 0.0);
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 2), aim, new ItemStack(Knights.BOLA.get()));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        ThrownWeaponEntity[] bola = new ThrownWeaponEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> {
                    var slow = zombie.getEffect(MobEffects.SLOWNESS);
                    helper.assertTrue(slow != null && slow.getAmplifier() >= 3, "Die Bola fesselt nicht");
                    List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
                    helper.assertTrue(thrown.size() == 1 && thrown.getFirst().wrapped() == zombie, "Die Bola hängt nicht um die Beine");
                    helper.assertTrue(thrown.getFirst().position().distanceTo(zombie.position()) < 1.0, "Die Bola hängt nicht am Getroffenen");
                    bola[0] = thrown.getFirst();
                })
                .thenWaitUntil(() -> helper.assertTrue(bola[0].isRemoved() || (bola[0].wrapped() == null && bola[0].stuck()),
                        "Die Bola fällt nicht ab"))
                .thenExecute(() -> {
                    helper.assertTrue(bola[0].isRemoved() || bola[0].getY() < zombie.getY() + 0.3, "Die Bola liegt nicht am Boden");
                    remove(helper, player);
                    cleanup(helper);
                })
                .thenSucceed();
    }

    /** An einer Wand bleibt die Bola nicht hängen: Sie prallt ab und liegt dann am Boden. */
    private static void bolaWall(GameTestHelper helper) {
        for (int x = 2; x <= 6; x++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(x, y, 7, Blocks.STONE);
            }
        }
        Vec3 aim = helper.absoluteVec(new Vec3(4.5, 2.6, 7.0));
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 3), aim, new ItemStack(Knights.BOLA.get()));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        double floor = helper.absoluteVec(new Vec3(0.0, 1.0, 0.0)).y;
        helper.succeedWhen(() -> {
            List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
            helper.assertTrue(thrown.size() == 1 && thrown.getFirst().stuck(), "Die Bola liegt nicht still");
            helper.assertTrue(thrown.getFirst().getY() < floor + 0.3, "Die Bola hängt an der Wand (Höhe " + (thrown.getFirst().getY() - floor) + ")");
            remove(helper, player);
            for (int x = 2; x <= 6; x++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(x, y, 7, Blocks.AIR);
                }
            }
            cleanup(helper);
        });
    }

    /** Ein Bandit mit der Axt wirft Messer (er hat den Wurf im Kopf) – und die lassen sich nicht aufheben. */
    private static void bandit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BanditEntity bandit = helper.spawn(ModEntities.BANDIT.get(), new BlockPos(4, 1, 1));
        helper.assertFalse(bandit.isArcher(), "Der Bandit ist ein Bogenschütze");
        helper.assertTrue(bandit.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof ThrowKnifeGoal),
                "Der Bandit wirft keine Messer");
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 8));
        ThrownWeaponEntity knife = ThrowKnifeGoal.throwAt(level, bandit, zombie);
        helper.assertTrue(knife.pickup == AbstractArrow.Pickup.DISALLOWED, "Die Messer der Banditen lassen sich aufheben");
        helper.assertTrue(knife.getDeltaMovement().z > 1.0, "Das Messer fliegt nicht auf das Ziel zu");
        float health = zombie.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getHealth() < health, "Das Messer des Banditen trifft nicht");
            cleanup(helper);
        });
    }
}
