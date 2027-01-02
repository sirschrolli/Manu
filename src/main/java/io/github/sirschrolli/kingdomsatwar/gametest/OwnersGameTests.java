package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.ModGameTests.TEST_FUNCTIONS;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Quiver;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Wer jemandem gehört (seit 2.0): Geht der Herr durch ein Tor, läuft ihm daheim niemand zu Koordinaten aus einer anderen Welt nach; und ein Schütze ohne Waffe hält den Server nicht an. */
public final class OwnersGameTests {
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ELSEWHERE = TEST_FUNCTIONS.register("owner_elsewhere", () -> OwnersGameTests::elsewhere);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EMPTY_HAND = TEST_FUNCTIONS.register("empty_hand_shot", () -> OwnersGameTests::emptyHand);

    private OwnersGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, ELSEWHERE, "owner_elsewhere", 400);
        TownGameTests.own(event, EMPTY_HAND, "empty_hand_shot", 40);
    }

    private static void elsewhere(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        ServerPlayer lord = TownGameTests.player(helper, new BlockPos(20, 1, 20));
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.COMMAND);
        Vec3 post = helper.absoluteVec(new Vec3(22.5, 1.0, 20.5));
        soldier.snapTo(post.x, post.y, post.z, 0.0f, 0.0f);
        soldier.setOwner(lord);
        soldier.setMode(SoldierEntity.MODE_FOLLOW, null);
        level.addFreshEntity(soldier);
        Wolf wolf = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
        Vec3 den = helper.absoluteVec(new Vec3(20.5, 1.0, 22.5));
        wolf.snapTo(den.x, den.y, den.z, 0.0f, 0.0f);
        wolf.tame(lord);
        wolf.setOrderedToSit(false);
        level.addFreshEntity(wolf);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(soldier.getOwner() == lord && wolf.getOwner() == lord, "Sie kennen ihren Herrn nicht");
            // drüben steht er ein Stück weiter, auf derselben Höhe – hier wäre dort Boden
            Vec3 there = helper.absoluteVec(new Vec3(38.5, 1.0, 20.5));
            lord.teleportTo(nether, there.x, there.y, there.z, Set.of(), 0.0f, 0.0f, true);
            helper.runAfterDelay(160, () -> {
                helper.assertTrue(lord.level() == nether, "Der Herr ist gar nicht drüben");
                helper.assertTrue(soldier.isAlive() && soldier.position().distanceTo(post) < 4.0, "Der Soldat läuft Koordinaten aus dem Nether nach: " + soldier.position().distanceTo(post) + " weit");
                helper.assertTrue(wolf.isAlive() && wolf.position().distanceTo(there) > 7.0, "Der Hund ist zu den Koordinaten aus dem Nether gesprungen: noch " + wolf.position().distanceTo(there) + " weit");
                soldier.discard();
                wolf.discard();
                TownGameTests.leave(helper, lord);
                helper.succeed();
            });
        });
    }

    private static void emptyHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SoldierEntity archer = ModEntities.SOLDIERS.get(SoldierType.ARCHER).get().create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(Quiver.arrow(archer, new ItemStack(Items.ARROW), 1.0f, ItemStack.EMPTY) != null, "Kein Pfeil");
        helper.assertTrue(Quiver.arrow(archer, new ItemStack(Items.ARROW), 1.0f, new ItemStack(Items.CROSSBOW)) != null, "Kein Bolzen");
        helper.succeed();
    }
}
