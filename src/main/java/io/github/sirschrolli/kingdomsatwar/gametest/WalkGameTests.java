package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Begehbarkeit ({@link WalkAudit}) an einem kleinen Haus mit zwei Stockwerken: Tür, Truhe unten, gerade Treppe aus
 * vier Stufen durch eine Öffnung im Boden (drei Blöcke lang: beim Schritt auf die nächste Stufe ist der Kopf noch über der
 * vorigen), Fass oben. So gebaut, ist alles erreichbar und die Treppe begehbar. Dann je ein
 * Fehler: die Tür zugemauert, ein Brett über der Treppe (Kopf stößt an), ein Fass vor der ersten Stufe, Steinblöcke statt
 * Stufen (oben kommt man nur mit Springen hin).
 */
final class WalkGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Wo das Haus steht (Ecke im Testbereich). */
    private static final int OX = 16;
    private static final int OZ = 16;

    private enum Flaw { NONE, CLOSED, LOW, BLOCKED, BLOCKS }

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("walk_house", () -> WalkGameTests::house));
    }

    private WalkGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void house(GameTestHelper helper) {
        List<String> none = audit(helper, Flaw.NONE);
        helper.assertTrue(none.isEmpty(), "Das Haus ohne Fehler hat Funde: " + none);

        List<String> closed = audit(helper, Flaw.CLOSED);
        helper.assertTrue(has(closed, "chest nicht erreichbar") && has(closed, "barrel nicht erreichbar"),
                "Zugemauert: Truhe und Fass sollten unerreichbar sein: " + closed);

        List<String> low = audit(helper, Flaw.LOW);
        helper.assertTrue(has(low, "Treppe nicht begehbar") && has(low, "Kopf stößt") && has(low, "barrel nicht erreichbar"),
                "Brett über der Treppe: sie sollte nicht begehbar sein: " + low);

        List<String> blocked = audit(helper, Flaw.BLOCKED);
        helper.assertTrue(has(blocked, "Treppe unten zugestellt von barrel") && !has(blocked, "nicht erreichbar"),
                "Fass vor der Treppe: zugestellt, aber oben erreichbar (von der Seite): " + blocked);

        List<String> blocks = audit(helper, Flaw.BLOCKS);
        helper.assertTrue(has(blocks, "barrel nur mit Springen erreichbar") && !has(blocks, "chest"),
                "Steinblöcke statt Stufen: oben nur mit Springen: " + blocks);
        TownGameTests.clearArea(helper);
        helper.succeed();
    }

    private static boolean has(List<String> findings, String text) {
        return findings.stream().anyMatch(f -> f.contains(text));
    }

    /** Baut das Haus mit dem Fehler und prüft es. */
    private static List<String> audit(GameTestHelper helper, Flaw flaw) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int g = TownGameTests.ground(helper);
        BlockPos o = helper.absolutePos(new BlockPos(OX, g, OZ));
        // Mauern 0..6, Dach 7 (Außenmaß x, z 4..11)
        for (int x = 4; x <= 11; x++) {
            for (int z = 4; z <= 11; z++) {
                boolean wall = x == 4 || x == 11 || z == 4 || z == 11;
                for (int y = 0; y <= 7; y++) {
                    if (wall || y == 7) {
                        set(level, o, x, y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
                // das obere Stockwerk (Dielen auf y = 3), mit Öffnung über der Treppe
                // (über drei Stufen: auf dem Übergang zur nächsten Stufe ragt der Kopf noch über die vorige)
                if (!wall && !(x == 5 && z >= 7 && z <= 9)) {
                    set(level, o, x, 3, z, Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
        }
        // die Tür in der Südwand
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        if (flaw == Flaw.CLOSED) {
            set(level, o, 7, 0, 11, Blocks.STONE_BRICKS.defaultBlockState());
            set(level, o, 7, 1, 11, Blocks.STONE_BRICKS.defaultBlockState());
        } else {
            set(level, o, 7, 0, 11, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(level, o, 7, 1, 11, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
        // die Treppe an der Westwand, nach Norden hinauf: vier Stufen, die letzte in der Dielenlage
        for (int k = 0; k < 4; k++) {
            BlockState step = flaw == Flaw.BLOCKS ? Blocks.STONE_BRICKS.defaultBlockState()
                    : Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
            set(level, o, 5, k, 9 - k, step);
        }
        if (flaw == Flaw.LOW) {
            set(level, o, 5, 3, 8, Blocks.OAK_PLANKS.defaultBlockState());
        }
        if (flaw == Flaw.BLOCKED) {
            set(level, o, 5, 0, 10, Blocks.BARREL.defaultBlockState());
        }
        set(level, o, 5, 0, 5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        set(level, o, 10, 4, 5, Blocks.BARREL.defaultBlockState());
        // (leere Truhen und Fässer wären Zierrat – in diese kommt Brot)
        for (BlockPos p : new BlockPos[] {o.offset(5, 0, 5), o.offset(10, 4, 5)}) {
            if (level.getBlockEntity(p) instanceof net.minecraft.world.Container container) {
                container.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD));
            }
        }
        BoundingBox box = new BoundingBox(o.getX() + 4, o.getY(), o.getZ() + 4, o.getX() + 11, o.getY() + 7, o.getZ() + 11);
        List<String> out = new ArrayList<>();
        for (WalkAudit.Finding f : WalkAudit.check(level, box, pos -> {
            BlockPos l = pos.subtract(o);
            return "(" + l.getX() + ", " + l.getY() + ", " + l.getZ() + ")";
        })) {
            out.add(f.text());
        }
        KingdomsAtWar.LOGGER.info("[Begehbarkeit] Haus {}: {}", flaw, out);
        return out;
    }

    private static void set(ServerLevel level, BlockPos o, int x, int y, int z, BlockState state) {
        level.setBlock(o.offset(x, y, z), state, FLAGS);
    }
}
