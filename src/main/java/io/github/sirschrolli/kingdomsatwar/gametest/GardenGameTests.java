package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.garden.RoseArchBlock;
import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.registry.Gardens;
import java.util.ArrayList;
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
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Gärten und Statuen (seit 3.2.1): Statuen stehen auf dem Sockel und fallen als Ganzes (eine Statue zurück), der Rosenbogen lässt
 * zwischen seinen Pfosten hindurch, Formschnitt steht auch auf einem Trampelpfad; was davon Baustoff kostet. Dazu die drei Gärten
 * nebeneinander: Nach einer Weile steht noch alles, die Hecken welken nicht, und das Wasser des Löwenbrunnens bleibt im Becken.
 */
final class GardenGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DECOR =
            ModGameTests.TEST_FUNCTIONS.register("garden_decor", () -> GardenGameTests::decor);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GARDENS =
            ModGameTests.TEST_FUNCTIONS.register("garden_build", () -> GardenGameTests::gardens);

    private GardenGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(DECOR.getId(), new FunctionGameTestInstance(DECOR.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        event.registerTest(GARDENS.getId(), new FunctionGameTestInstance(GARDENS.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Statuen, Rosenbogen, Formschnitt
    // =====================================================================================

    private static void decor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        int g = TownGameTests.ground(helper);
        List<String> problems = new ArrayList<>();

        // vier Statuen auf vier Sockeln, gesetzt wie von Hand (die obere Hälfte kommt von selbst)
        for (int k = 0; k < Gardens.STATUES.size(); k++) {
            TallDecorBlock statue = Gardens.STATUES.get(k).get();
            BlockPos pedestal = helper.absolutePos(new BlockPos(6 + 3 * k, g, 8));
            level.setBlock(pedestal, Gardens.STATUE_PEDESTAL.get().defaultBlockState(), Block.UPDATE_ALL);
            BlockPos lower = pedestal.above();
            BlockState state = statue.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
            if (!state.canSurvive(level, lower)) {
                problems.add(name(statue) + " hat auf dem Sockel keinen Halt");
            }
            level.setBlock(lower, state, Block.UPDATE_ALL);
            statue.setPlacedBy(level, lower, state, null, new ItemStack(statue));
            BlockState upper = level.getBlockState(lower.above());
            if (!upper.is(statue) || upper.getValue(TallDecorBlock.HALF) != DoubleBlockHalf.UPPER
                    || upper.getValue(HorizontalDirectionalBlock.FACING) != Direction.SOUTH) {
                problems.add(name(statue) + ": obere Hälfte fehlt oder schaut falsch (" + upper + ")");
            }
            if (Material.of(state) != Material.STONE) {
                problems.add(name(statue) + " kostet keinen Stein");
            }
        }
        if (Material.of(Gardens.STATUE_PEDESTAL.get().defaultBlockState()) != Material.STONE) {
            problems.add("Sockel kostet keinen Stein");
        }
        // der Ritter: die obere Hälfte abschlagen – die ganze Statue fällt, genau eine kommt zurück
        BlockPos knight = helper.absolutePos(new BlockPos(6, g + 1, 8));
        level.destroyBlock(knight.above(), true);
        if (!level.getBlockState(knight).isAir()) {
            problems.add("Ritter: untere Hälfte steht noch ohne die obere");
        }
        // der König: den Sockel darunter abbauen – die Statue fällt mit
        BlockPos king = helper.absolutePos(new BlockPos(9, g + 1, 8));
        level.destroyBlock(king.below(), true);
        if (!level.getBlockState(king).isAir() || !level.getBlockState(king.above()).isAir()) {
            problems.add("König: steht noch ohne Sockel");
        }
        // gedreht wie in einem Bauplan
        BlockState turned = Gardens.LION_STATUE.get().defaultBlockState().rotate(Rotation.CLOCKWISE_90);
        if (turned.getValue(HorizontalDirectionalBlock.FACING) != Direction.EAST) {
            problems.add("Löwe dreht sich nicht mit dem Bauplan");
        }

        // der Rosenbogen: drei Teile, zwischen den Pfosten kommt man hindurch, an den Pfosten nicht
        RoseArchBlock arch = Gardens.ROSE_ARCH.get();
        BlockPos foot = helper.absolutePos(new BlockPos(24, g, 8));
        BlockState archState = arch.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        level.setBlock(foot, archState, Block.UPDATE_ALL);
        arch.setPlacedBy(level, foot, archState, null, new ItemStack(arch));
        for (RoseArchBlock.Part part : RoseArchBlock.Part.values()) {
            BlockState s = level.getBlockState(foot.above(part.height()));
            if (!s.is(arch) || s.getValue(RoseArchBlock.PART) != part) {
                problems.add("Rosenbogen: Teil " + part + " fehlt (" + s + ")");
            }
        }
        double cx = foot.getX() + 0.5;
        double cz = foot.getZ() + 0.5;
        if (!level.noCollision(new AABB(cx - 0.3, foot.getY() + 0.01, cz - 0.3, cx + 0.3, foot.getY() + 1.8, cz + 0.3))) {
            problems.add("Rosenbogen: zwischen den Pfosten ist kein Durchgang");
        }
        if (level.noCollision(new AABB(foot.getX() + 0.02, foot.getY() + 0.2, cz - 0.1, foot.getX() + 0.08, foot.getY() + 1.6, cz + 0.1))) {
            problems.add("Rosenbogen: der Pfosten hält nicht auf");
        }
        if (Material.of(archState) != null) {
            problems.add("Rosenbogen kostet Baustoff");
        }
        level.destroyBlock(foot.above(), true);
        for (RoseArchBlock.Part part : RoseArchBlock.Part.values()) {
            if (!level.getBlockState(foot.above(part.height())).isAir()) {
                problems.add("Rosenbogen: Teil " + part + " steht noch, nachdem die Mitte fiel");
            }
        }

        // Formschnitt: die Kugel steht auf einem Trampelpfad und fällt, wenn er verschwindet; die hohen haben zwei Hälften
        BlockPos path = helper.absolutePos(new BlockPos(30, g - 1, 8));
        level.setBlock(path, Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_ALL);
        BlockState ball = Gardens.TOPIARY_BALL.get().defaultBlockState();
        if (!ball.canSurvive(level, path.above())) {
            problems.add("Formschnittkugel hat auf dem Trampelpfad keinen Halt");
        }
        level.setBlock(path.above(), ball, Block.UPDATE_ALL);
        if (Material.of(ball) != null) {
            problems.add("Formschnitt kostet Baustoff");
        }
        level.setBlock(path, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (!level.getBlockState(path.above()).isAir()) {
            problems.add("Formschnittkugel schwebt ohne Grund");
        }
        for (int k = 0; k < 2; k++) {
            TallDecorBlock topiary = k == 0 ? Gardens.TOPIARY_CONE.get() : Gardens.TOPIARY_TIERS.get();
            BlockPos at = helper.absolutePos(new BlockPos(34 + 3 * k, g, 8));
            BlockState s = topiary.defaultBlockState();
            level.setBlock(at, s, Block.UPDATE_ALL);
            topiary.setPlacedBy(level, at, s, null, new ItemStack(topiary));
            if (!level.getBlockState(at.above()).is(topiary)) {
                problems.add(name(topiary) + ": obere Hälfte fehlt");
            }
        }

        // was herausgefallen ist: je ein Ritter, ein König und sein Sockel, ein Rosenbogen und eine Formschnittkugel
        helper.runAfterDelay(5, () -> {
            AABB area = new AABB(Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, g - 3, 0))),
                    Vec3.atCenterOf(helper.absolutePos(new BlockPos(47, g + 6, 47))));
            expectDrop(problems, level, area, Gardens.KNIGHT_STATUE.get().asItem(), 1);
            expectDrop(problems, level, area, Gardens.KING_STATUE.get().asItem(), 1);
            expectDrop(problems, level, area, Gardens.STATUE_PEDESTAL.get().asItem(), 1);
            expectDrop(problems, level, area, Gardens.ROSE_ARCH.get().asItem(), 1);
            expectDrop(problems, level, area, Gardens.TOPIARY_BALL.get().asItem(), 1);
            level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
            TownGameTests.clearArea(helper);
            helper.assertTrue(problems.isEmpty(), problems.size() + " Fehler: " + String.join(" ¦ ", problems));
            helper.succeed();
        });
    }

    private static void expectDrop(List<String> problems, ServerLevel level, AABB area, Item item, int count) {
        int found = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (e.getItem().is(item)) {
                found += e.getItem().getCount();
            }
        }
        if (found != count) {
            problems.add(item.getName(new ItemStack(item)).getString() + ": " + found + " statt " + count + " herausgefallen");
        }
    }

    private static String name(Block block) {
        return block.getName().getString();
    }

    // =====================================================================================
    // Die drei Gärten
    // =====================================================================================

    private static void gardens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BuildingType[] types = {BuildingType.HERB_GARDEN, BuildingType.ROSE_GARDEN, BuildingType.HEDGE_GARDEN, BuildingType.MEMORIAL};
        int[][] spots = {{9, 9}, {32, 9}, {12, 32}, {34, 32}};
        BlockPos[] origins = new BlockPos[types.length];
        for (int i = 0; i < types.length; i++) {
            Blueprint plan = types[i].blueprint();
            origins[i] = TownGameTests.originFor(helper, plan, spots[i][0], spots[i][1]);
            plan.placeAll(level, origins[i], Rotation.NONE);
        }
        // eine Weile warten: Wasser fließt, Pflanzen und Laub bekommen ihre Ticks
        helper.runAfterDelay(120, () -> {
            List<String> problems = new ArrayList<>();
            for (int i = 0; i < types.length; i++) {
                Blueprint plan = types[i].blueprint();
                List<String> off = plan.deviations(level, origins[i], Rotation.NONE, 4);
                if (!off.isEmpty()) {
                    problems.add(types[i].id() + ": nach einer Weile unvollständig – " + String.join(", ", off));
                }
            }
            // das Wasser des Löwenbrunnens: nur im Becken (innen 3 × 3, eine Lage hoch), der Löwe auf seinem Sockel in der Mitte
            BlockPos rose = origins[1];
            BoundingBox box = types[1].blueprint().worldBounds(rose, Rotation.NONE).inflatedBy(2);
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), rose.getY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getFluidState(pos).is(FluidTags.WATER)) {
                    int dx = pos.getX() - rose.getX();
                    int dz = pos.getZ() - rose.getZ();
                    if (Math.abs(dx) > 1 || Math.abs(dz) > 1 || pos.getY() != rose.getY()) {
                        problems.add("Wasser außerhalb des Beckens bei " + helper.relativePos(pos));
                        break;
                    }
                }
            }
            if (!level.getBlockState(rose.above()).is(Gardens.LION_STATUE.get()) || !level.getBlockState(rose).is(Gardens.STATUE_PEDESTAL.get())) {
                problems.add("der Löwe steht nicht auf seinem Sockel im Brunnen");
            }
            // die Hecken stehen noch (sie welken nicht)
            if (!level.getBlockState(rose.offset(6, 0, 0)).is(Blocks.AZALEA_LEAVES)
                    || !level.getBlockState(origins[2].offset(-7, 1, 3)).is(Blocks.AZALEA_LEAVES)) {
                problems.add("eine Hecke ist verschwunden");
            }
            TownGameTests.clearArea(helper);
            helper.assertTrue(problems.isEmpty(), problems.size() + " Fehler: " + String.join(" ¦ ", problems));
            helper.succeed();
        });
    }
}
