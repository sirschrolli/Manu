package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.architect.PlanScan;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlockEntity;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlockEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Hare;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.registry.Trapping;
import io.github.sirschrolli.kingdomsatwar.trapping.AnimalTrapBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.Prey;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1.3: der ganze Stapel mit Schleichen (so, wie ein Spieler klickt), Ansicht und Grundriss eigener Baupläne richtig herum. */
final class Fix113GameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SNEAK =
            ModGameTests.TEST_FUNCTIONS.register("fix113_sneak_stack", () -> Fix113GameTests::sneakStack);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICTURES =
            ModGameTests.TEST_FUNCTIONS.register("fix113_plan_pictures", () -> Fix113GameTests::planPictures);

    private Fix113GameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SNEAK, PICTURES)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Schleichend mit etwas in der Hand auf einen Block klicken – über denselben Weg wie ein echter Spieler, nicht am Block vorbei. */
    private static ItemStack sneakClick(ServerPlayer player, ServerLevel level, BlockPos pos, Item item, int count) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        player.setShiftKeyDown(false);
        return player.getMainHandItem();
    }

    /** Braukessel und Feldküche nehmen schleichend den ganzen Stapel, die Falle lässt ihren Fang frei; mit einem Stein baut man weiter an den Kessel an. */
    private static void sneakStack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 2.0, 1.5));
        BlockPos at = new BlockPos(2, 2, 4);
        helper.setBlock(at, Brewery.BREW_KETTLE.get().defaultBlockState().setValue(BrewKettleBlock.LEVEL, BrewKettleBlockEntity.PORTIONS));
        BrewKettleBlockEntity kettle = (BrewKettleBlockEntity) helper.getBlockEntity(at, BrewKettleBlockEntity.class);
        ItemStack left = sneakClick(player, level, helper.absolutePos(at), Items.WHEAT, 20);
        helper.assertTrue(left.isEmpty(), "Weizen blieb in der Hand: " + left);
        helper.assertValueEqual(kettle.ingredients().getOrDefault(Items.WHEAT, 0), 20, "Weizen im Kessel");
        left = sneakClick(player, level, helper.absolutePos(at), Items.COBBLESTONE, 5);
        helper.assertTrue(left.getCount() == 4 && helper.getBlockState(at.north()).is(Blocks.COBBLESTONE), "Schleichend lässt sich nicht mehr an den Kessel anbauen: " + left);

        BlockPos hearth = new BlockPos(5, 2, 4);
        helper.setBlock(hearth, Camps.FIELD_KITCHEN.get());
        FieldKitchenBlockEntity kitchen = (FieldKitchenBlockEntity) helper.getBlockEntity(hearth, FieldKitchenBlockEntity.class);
        left = sneakClick(player, level, helper.absolutePos(hearth), Items.BREAD, 16);
        helper.assertTrue(left.isEmpty() && kitchen.stock() == 16 * 5, "Brot in der Feldküche: " + kitchen.stock() + ", in der Hand " + left);

        BlockPos trap = new BlockPos(2, 2, 6);
        helper.setBlock(trap.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(trap, Trapping.ANIMAL_TRAP.get().defaultBlockState().setValue(AnimalTrapBlock.PREY, Prey.FIELD_HARE));
        sneakClick(player, level, helper.absolutePos(trap), Items.STICK, 1);
        helper.assertValueEqual(helper.getBlockState(trap).getValue(AnimalTrapBlock.PREY), Prey.NONE, "Fang in der Falle");
        level.getEntitiesOfClass(Hare.class, new AABB(helper.absolutePos(trap)).inflate(6.0)).forEach(Entity::discard);
        level.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /** Wer vor der Vorderseite (−z) steht, hat die niedrigen x rechts: Dort müssen sie auch in Ansicht und Grundriss stehen. */
    private static void planPictures(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(1, 2, 2));
        BlockPos b = helper.absolutePos(new BlockPos(5, 4, 4));
        for (BlockPos p : BlockPos.betweenClosed(a, b)) {
            boolean corner = p.getX() == a.getX() && p.getZ() == a.getZ();
            level.setBlock(p, (corner ? Blocks.GOLD_BLOCK : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        PlanScan scan = PlanScan.scan(level, a, b, 0, Direction.NORTH, null);
        int gold = MapColor.getColorFromPackedId(MapColor.GOLD.getPackedId(MapColor.Brightness.HIGH));
        PlanScan.Picture front = scan.front(40);
        PlanScan.Picture top = scan.top(40);
        helper.assertTrue(front.width() == 5 && front.height() == 3 && top.width() == 5 && top.height() == 3, "Bildgrößen " + front + " " + top);
        for (int x = 0; x < 5; x++) {
            helper.assertValueEqual(front.argb(x, 2) == gold, x == 4, "Gold in der Ansicht bei " + x);
            helper.assertValueEqual(top.argb(x, 2) == gold, x == 4, "Gold im Grundriss bei " + x);
        }
        helper.succeed();
    }
}
