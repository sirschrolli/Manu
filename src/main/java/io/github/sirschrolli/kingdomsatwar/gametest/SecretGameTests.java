package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretMechanisms;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretStepBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretSwitchBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.StepStoneBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Secrets;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Geheimgänge (seit 3.2.3): Das Drehregal geht nicht mit der Hand auf, wohl aber mit dem Kerzenleuchter und mit Redstone – und dann
 * steht es als Tafel an der Seite. Aneinanderstoßende Geheimsteine öffnen sich gemeinsam (Redstone an einem genügt), ein einzelner
 * für sich; der Fackelhalter öffnet alle im Umkreis und schließt sie beim nächsten Zug. Vier Stufensteine schräg in einer Wand fahren
 * auf das lockere Buch hin Stufe für Stufe heraus, jede steigt zur nächsten hin an; ein abgebauter Stein nimmt seine Stufe mit, und
 * der nächste Zug holt die übrigen zurück. Ein Wandleuchter ohne Wand fällt, ein Schalter ohne Mechanismus rührt nichts.
 */
final class SecretGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHELF =
            ModGameTests.TEST_FUNCTIONS.register("secret_shelf", () -> SecretGameTests::shelf);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STONES =
            ModGameTests.TEST_FUNCTIONS.register("secret_stones", () -> SecretGameTests::stones);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STEPS =
            ModGameTests.TEST_FUNCTIONS.register("secret_steps", () -> SecretGameTests::steps);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SWITCHES =
            ModGameTests.TEST_FUNCTIONS.register("secret_switches", () -> SecretGameTests::switches);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALCHEMIST =
            ModGameTests.TEST_FUNCTIONS.register("secret_alchemist", () -> SecretGameTests::alchemist);

    private SecretGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHELF, STONES, STEPS, SWITCHES, ALCHEMIST)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Wandleuchter an einer Wand: der Leuchter bei {@code pos}, die Wand südlich dahinter. */
    private static BlockPos sconce(GameTestHelper helper, BlockPos pos, Block sconce) {
        helper.setBlock(pos.south(), Blocks.STONE_BRICKS);
        helper.setBlock(pos, sconce.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        return helper.absolutePos(pos);
    }

    private static SecretMechanisms.Result pull(GameTestHelper helper, BlockPos absolute) {
        ServerLevel level = helper.getLevel();
        return SecretSwitchBlock.pull(level, absolute, level.getBlockState(absolute), null);
    }

    private static boolean full(GameTestHelper helper, BlockPos absolute) {
        ServerLevel level = helper.getLevel();
        return Block.isShapeFullBlock(level.getBlockState(absolute).getCollisionShape(level, absolute));
    }

    private static boolean open(GameTestHelper helper, BlockPos absolute) {
        BlockState state = helper.getLevel().getBlockState(absolute);
        return state.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.secret.SecretMechanism mechanism && mechanism.opened(state);
    }

    // =====================================================================================
    // Drehregal
    // =====================================================================================

    private static void shelf(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lower = new BlockPos(4, 1, 4);
        BlockState base = Secrets.SECRET_SHELF.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        helper.setBlock(lower, base.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(lower.above(), base.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos a = helper.absolutePos(lower);
        BlockPos b = a.above();
        BlockPos sconce = sconce(helper, new BlockPos(7, 2, 3), Secrets.CANDLE_SCONCE.get());
        helper.assertTrue(full(helper, a) && full(helper, b), "Das Drehregal ist geschlossen kein voller Block");
        // mit der Hand rührt es sich nicht
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        level.getBlockState(a).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(a), Direction.NORTH, a, false));
        helper.assertFalse(open(helper, a), "Das Drehregal geht mit der Hand auf");
        // der Kerzenleuchter dreht es zur Seite: eine Tafel an der Westseite (nach Osten gedreht, Angel links)
        helper.assertValueEqual(pull(helper, sconce), SecretMechanisms.Result.OPENED, "Zug am Kerzenleuchter");
        helper.assertTrue(open(helper, a) && level.getBlockState(b).getValue(DoorBlock.OPEN), "Das Drehregal geht nicht (ganz) auf");
        VoxelShape shape = level.getBlockState(a).getCollisionShape(level, a);
        helper.assertTrue(!shape.isEmpty() && shape.bounds().maxX <= 0.26, "Das gedrehte Regal steht nicht als Tafel an der Seite: " + shape.bounds());
        helper.assertTrue(level.getBlockState(sconce).getValue(SecretSwitchBlock.PULLED), "Der Kerzenleuchter neigt sich nicht");
        helper.runAfterDelay(SecretSwitchBlock.PULL_TICKS + 2, () -> {
            helper.assertFalse(level.getBlockState(sconce).getValue(SecretSwitchBlock.PULLED), "Der Kerzenleuchter schnappt nicht zurück");
            helper.assertValueEqual(pull(helper, sconce), SecretMechanisms.Result.CLOSED, "zweiter Zug am Kerzenleuchter");
            helper.assertTrue(!open(helper, a) && full(helper, a) && full(helper, b), "Das Drehregal schließt sich nicht wieder");
            // Redstone öffnet es auch – und schließt es wieder
            helper.setBlock(lower.west(), Blocks.REDSTONE_BLOCK);
            helper.assertTrue(open(helper, a), "Redstone öffnet das Drehregal nicht");
            helper.setBlock(lower.west(), Blocks.AIR);
            helper.assertFalse(open(helper, a), "Ohne Redstone schließt sich das Drehregal nicht");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Geheimsteine
    // =====================================================================================

    private static void stones(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // eine Geheimtür drei breit, zwei hoch (in zwei Mauerwerken gemischt) und abseits ein einzelner Stein
        for (int x = 3; x <= 5; x++) {
            for (int y = 1; y <= 2; y++) {
                helper.setBlock(new BlockPos(x, y, 4), (y == 1 ? Secrets.SECRET_STONE_BRICKS : Secrets.SECRET_MOSSY_STONE_BRICKS).get());
            }
        }
        helper.setBlock(new BlockPos(1, 1, 7), Secrets.SECRET_BRICKS.get());
        BlockPos door = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos alone = helper.absolutePos(new BlockPos(1, 1, 7));
        helper.assertValueEqual(SecretStoneBlock.group(level, door).size(), 6, "Steine im Gefüge");
        helper.assertTrue(full(helper, door), "Ein geschlossener Geheimstein ist kein voller Block");
        // Redstone an einem Stein öffnet das ganze Gefüge, nicht aber den einzelnen
        helper.setBlock(new BlockPos(6, 1, 4), Blocks.REDSTONE_BLOCK);
        for (int x = 3; x <= 5; x++) {
            for (int y = 1; y <= 2; y++) {
                BlockPos p = helper.absolutePos(new BlockPos(x, y, 4));
                helper.assertTrue(open(helper, p), "Redstone öffnet nicht das ganze Gefüge (" + x + "/" + y + ")");
                helper.assertTrue(level.getBlockState(p).getCollisionShape(level, p).isEmpty(), "Ein offener Geheimstein hält noch auf");
            }
        }
        helper.assertFalse(open(helper, alone), "Redstone öffnet auch den einzelnen Stein");
        helper.setBlock(new BlockPos(6, 1, 4), Blocks.AIR);
        helper.assertFalse(open(helper, door), "Ohne Redstone schließt sich das Gefüge nicht");
        // der Fackelhalter öffnet alles im Umkreis – der nächste Zug schließt alles
        BlockPos sconce = sconce(helper, new BlockPos(7, 2, 1), Secrets.TORCH_SCONCE.get());
        helper.assertValueEqual(pull(helper, sconce), SecretMechanisms.Result.OPENED, "Zug am Fackelhalter");
        helper.assertTrue(open(helper, door) && open(helper, alone), "Der Fackelhalter öffnet nicht alle Geheimsteine im Umkreis");
        helper.runAfterDelay(SecretSwitchBlock.PULL_TICKS + 2, () -> {
            helper.assertValueEqual(pull(helper, sconce), SecretMechanisms.Result.CLOSED, "zweiter Zug am Fackelhalter");
            helper.assertTrue(!open(helper, door) && !open(helper, alone) && full(helper, door), "Die Geheimsteine schließen sich nicht");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Stufensteine
    // =====================================================================================

    private static void steps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // eine Wand bei z = 5, darin vier Stufensteine schräg nach Osten ansteigend, die Stufen kommen nach Norden heraus
        for (int x = 1; x <= 7; x++) {
            for (int y = 1; y <= 5; y++) {
                helper.setBlock(new BlockPos(x, y, 5), Blocks.STONE_BRICKS);
            }
        }
        BlockState stone = Secrets.STEP_STONE.get().defaultBlockState().setValue(StepStoneBlock.FACING, Direction.NORTH);
        int[][] stones = {{2, 1}, {3, 2}, {4, 3}, {5, 4}};
        for (int[] s : stones) {
            helper.setBlock(new BlockPos(s[0], s[1], 5), stone);
        }
        helper.assertValueEqual(StepStoneBlock.chain(level, helper.absolutePos(new BlockPos(2, 1, 5))).size(), 4, "Steine der Treppe");
        BlockPos book = helper.absolutePos(new BlockPos(7, 1, 2));
        helper.setBlock(new BlockPos(7, 1, 2), Secrets.LOOSE_BOOK.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
        helper.assertValueEqual(pull(helper, book), SecretMechanisms.Result.OPENED, "Zug am lockeren Buch");
        // Stufe für Stufe: kurz nach dem Zug steht die unterste, die oberste noch nicht
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(2, 1, 4))).getBlock() instanceof SecretStepBlock,
                    "Die unterste Stufe fährt nicht heraus");
            helper.assertFalse(level.getBlockState(helper.absolutePos(new BlockPos(5, 4, 4))).getBlock() instanceof SecretStepBlock,
                    "Alle Stufen fahren auf einmal heraus");
        });
        helper.runAfterDelay(4 * StepStoneBlock.DELAY + 4, () -> {
            for (int[] s : stones) {
                BlockState step = level.getBlockState(helper.absolutePos(new BlockPos(s[0], s[1], 4)));
                helper.assertTrue(step.getBlock() instanceof SecretStepBlock, "Stufe bei " + s[0] + "/" + s[1] + " fehlt: " + step);
                helper.assertValueEqual(step.getValue(StairBlock.FACING), Direction.EAST, "Steigrichtung der Stufe bei " + s[0] + "/" + s[1]);
            }
            // ein abgebauter Stufenstein nimmt seine Stufe mit
            level.destroyBlock(helper.absolutePos(new BlockPos(5, 4, 5)), false);
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(5, 4, 4))).isAir(), "Die Stufe bleibt ohne ihren Stein");
            helper.runAfterDelay(SecretSwitchBlock.PULL_TICKS, () -> {
                helper.assertValueEqual(pull(helper, book), SecretMechanisms.Result.CLOSED, "zweiter Zug am lockeren Buch");
                helper.runAfterDelay(4 * StepStoneBlock.DELAY + 4, () -> {
                    for (int[] s : stones) {
                        helper.assertFalse(level.getBlockState(helper.absolutePos(new BlockPos(s[0], s[1], 4))).getBlock() instanceof SecretStepBlock,
                                "Die Stufe bei " + s[0] + "/" + s[1] + " fährt nicht zurück");
                    }
                    helper.succeed();
                });
            });
        });
    }

    // =====================================================================================
    // Das geheime Labor des Alchemistenturms
    // =====================================================================================

    /**
     * Im Labor des Alchemistenturms steht ein Regal mit einem lockeren Buch; zieht man daran, gehen zwei Bodenplatten auf, und die
     * Treppe fährt aus der Wand des Schachts – jede Stufe mit Platz für den Kopf darüber –, hinab in das Gewölbe mit der Truhe.
     */
    private static void alchemist(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var wonder = io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders.all().stream()
                .filter(w -> w.kind() == io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.ALCHEMIST_TOWER).findFirst().orElseThrow();
        BlockPos o = new BlockPos(56000, 140, 56000);
        var piece = io.github.sirschrolli.kingdomsatwar.worldgen.site.WonderGround.build(level, wonder, o);
        // (seit 1.0 Beta 11) die Begehbarkeitsprüfung der Bauwerke kennt den Geheimgang: Truhe und Braustand im Gewölbe gelten als erreichbar
        net.minecraft.world.level.levelgen.structure.BoundingBox box = piece.getBoundingBox();
        List<String> unreachable = WalkAudit.check(level, box, p -> p.subtract(o).toShortString()).stream().map(WalkAudit.Finding::text)
                .filter(text -> text.contains("nicht erreichbar")).toList();
        if (!unreachable.isEmpty()) {
            java.util.Set<BlockPos> reached = WalkAudit.reached(level, box, List.of(o.offset(1, 0, -1)));
            StringBuilder path = new StringBuilder();
            for (BlockPos p : List.of(o.offset(1, 0, -1), o.offset(1, -1, -2), o.offset(1, -2, -2), o.offset(1, -2, -3), o.offset(1, -3, -3),
                    o.offset(1, -3, -4), o.offset(1, -4, -4), o.offset(1, -4, -5), o.offset(1, -5, -5), o.offset(1, -5, -6), o.offset(1, -5, -7),
                    o.offset(2, -5, -9))) {
                path.append(p.subtract(o).toShortString()).append(reached.contains(p) ? " ja · " : " nein · ");
            }
            helper.fail("Begehbarkeit im Alchemistenturm: " + unreachable + " – Weg hinab: " + path + "Kasten " + box);
            return;
        }
        // (die Stufen folgen geplanten Ticks: die gibt es nur in Chunks, die ticken – so weit draußen hält sie nur das Festhalten wach)
        List<long[]> forced = new java.util.ArrayList<>();
        for (int cx = (o.getX() - 3) >> 4; cx <= (o.getX() + 5) >> 4; cx++) {
            for (int cz = (o.getZ() - 12) >> 4; cz <= (o.getZ() + 1) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                forced.add(new long[] {cx, cz});
            }
        }
        BlockPos book = o.offset(-1, 1, -3);
        helper.assertTrue(level.getBlockState(book).is(Secrets.LOOSE_BOOK.get())
                && level.getBlockState(book).getValue(HorizontalDirectionalBlock.FACING) == Direction.SOUTH, "kein lockeres Buch im Labor: "
                + level.getBlockState(book));
        BlockPos[] hatch = {o.offset(1, -1, -2), o.offset(1, -1, -3)};
        for (BlockPos p : hatch) {
            helper.assertTrue(level.getBlockState(p).getBlock() instanceof SecretStoneBlock && full(helper, p), "keine geschlossene Bodenplatte bei "
                    + p.subtract(o).toShortString());
        }
        BlockPos chest = o.offset(3, -5, -10);
        helper.assertTrue(level.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity vault
                && io.github.sirschrolli.kingdomsatwar.loot.ModLootTables.SECRET_CACHE.equals(vault.getLootTable()), "keine Truhe im Gewölbe");
        helper.assertValueEqual(SecretSwitchBlock.pull(level, book, level.getBlockState(book), null), SecretMechanisms.Result.OPENED,
                "Zug am lockeren Buch");
        for (BlockPos p : hatch) {
            helper.assertTrue(level.getBlockState(p).getCollisionShape(level, p).isEmpty(), "Die Bodenplatte geht nicht auf");
        }
        helper.runAfterDelay(4 * StepStoneBlock.DELAY + 4, () -> {
            for (int i = 0; i < 4; i++) {
                // (seit 1.0 Beta 11 beginnt die Treppe gleich unter der ersten Platte)
                BlockPos step = o.offset(1, -2 - i, -2 - i);
                BlockState state = level.getBlockState(step);
                helper.assertTrue(state.getBlock() instanceof SecretStepBlock && state.getValue(StairBlock.FACING) == Direction.SOUTH,
                        "Stufe " + (i + 1) + " fehlt oder steigt falsch: " + state);
                for (int h = 1; h <= 2; h++) {
                    BlockPos head = step.above(h);
                    helper.assertTrue(level.getBlockState(head).getCollisionShape(level, head).isEmpty(), "über Stufe " + (i + 1) + " stößt man an");
                }
            }
            // unten: Boden unter den Füßen, Platz darüber
            BlockPos floor = o.offset(1, -5, -7);
            helper.assertTrue(level.getBlockState(floor).isAir() && level.getBlockState(floor.above()).isAir()
                    && !level.getBlockState(floor.below()).getCollisionShape(level, floor.below()).isEmpty(), "unten kein Platz im Gewölbe");
            for (var entity : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(o).inflate(24),
                    e -> !(e instanceof Player))) {
                entity.discard();
            }
            for (long[] c : forced) {
                level.setChunkForced((int) c[0], (int) c[1], false);
            }
            helper.succeed();
        });
    }

    // =====================================================================================
    // Schalter
    // =====================================================================================

    private static void switches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // ohne Mechanismus in der Nähe rührt ein Schalter nichts – neigt sich aber
        BlockPos candle = sconce(helper, new BlockPos(2, 2, 2), Secrets.CANDLE_SCONCE.get());
        helper.assertValueEqual(pull(helper, candle), SecretMechanisms.Result.NOTHING, "Zug ohne Mechanismus");
        helper.assertTrue(level.getBlockState(candle).getValue(SecretSwitchBlock.PULLED), "Der Kerzenleuchter neigt sich nicht");
        // ein Wandleuchter fällt, wenn die Wand fort ist
        BlockPos torch = sconce(helper, new BlockPos(6, 2, 2), Secrets.TORCH_SCONCE.get());
        helper.assertTrue(level.getBlockState(torch).is(Secrets.TORCH_SCONCE.get()), "Der Fackelhalter hängt nicht an der Wand");
        helper.setBlock(new BlockPos(6, 2, 3), Blocks.AIR);
        helper.assertFalse(level.getBlockState(torch).is(Secrets.TORCH_SCONCE.get()), "Der Fackelhalter hängt ohne Wand in der Luft");
        // die Schalter leuchten (die Wandleuchter) bzw. sehen aus wie ein Regal (das Buch)
        helper.assertTrue(level.getBlockState(candle).getLightEmission() >= 10, "Der Kerzenleuchter leuchtet nicht");
        helper.assertTrue(Secrets.LOOSE_BOOK.get().defaultBlockState().getSoundType() == Blocks.BOOKSHELF.defaultBlockState().getSoundType(),
                "Das lockere Buch klingt nicht wie ein Regal");
        // nichts davon lässt sich mit dem Kolben verschieben (die Mechanismen)
        for (var block : List.of(Secrets.SECRET_SHELF.get(), Secrets.SECRET_STONE_BRICKS.get(), Secrets.STEP_STONE.get())) {
            helper.assertTrue(block.defaultBlockState().getPistonPushReaction() == net.minecraft.world.level.material.PushReaction.IMMOVEABLE,
                    block + " lässt sich verschieben");
        }
        helper.runAfterDelay(SecretSwitchBlock.PULL_TICKS + 2, () -> {
            helper.assertFalse(level.getBlockState(candle).getValue(SecretSwitchBlock.PULLED), "Der Kerzenleuchter schnappt nicht zurück");
            for (var entity : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12))) {
                entity.discard();
            }
            helper.succeed();
        });
    }
}
