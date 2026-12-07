package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraps;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.temple.BoulderTrapBlock;
import io.github.sirschrolli.kingdomsatwar.temple.BrittleTileBlock;
import io.github.sirschrolli.kingdomsatwar.temple.DartWallBlock;
import io.github.sirschrolli.kingdomsatwar.temple.Glyph;
import io.github.sirschrolli.kingdomsatwar.temple.IdolBlock;
import io.github.sirschrolli.kingdomsatwar.temple.PendulumBlock;
import io.github.sirschrolli.kingdomsatwar.temple.RollingBoulderEntity;
import io.github.sirschrolli.kingdomsatwar.temple.SymbolStoneBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TempleDoorBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TempleTraps;
import io.github.sirschrolli.kingdomsatwar.temple.TrapPlateBlock;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.TrapTemple;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Fallentempels (3.3.0): Die Fallenplatte löst Pfeilwände aus, die Bröckelplatte bricht unter einem weg, das Pendelbeil trifft,
 * wer darunter steht, der rollende Felsen fällt aus seiner Falle, rollt, trifft und zerschellt an der Wand, die Rätseltür sinkt, wenn
 * die Symbolsteine stimmen. Der ganze Tempel: Idol, Tore, Fallen, Steine, Truhen, ein Weg vom Tor bis vor die Rätseltür – und wer das
 * Idol nimmt, hinter dem schließt sich die Rätseltür, Nische und Fluchttor gehen auf, der Felsen rollt nach Norden.
 */
final class TempleGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATE =
            ModGameTests.TEST_FUNCTIONS.register("temple_plate", () -> TempleGameTests::plate);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BRITTLE =
            ModGameTests.TEST_FUNCTIONS.register("temple_brittle", () -> TempleGameTests::brittle);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PENDULUM =
            ModGameTests.TEST_FUNCTIONS.register("temple_pendulum", () -> TempleGameTests::pendulum);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PUZZLE =
            ModGameTests.TEST_FUNCTIONS.register("temple_puzzle", () -> TempleGameTests::puzzle);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOULDER =
            ModGameTests.TEST_FUNCTIONS.register("temple_boulder", () -> TempleGameTests::boulder);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE =
            ModGameTests.TEST_FUNCTIONS.register("temple_site", () -> TempleGameTests::site);

    private TempleGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(PLATE, PENDULUM, PUZZLE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        // (die Bröckelplatte liegt erst nach zehn Sekunden wieder da)
        event.registerTest(BRITTLE.getId(), new FunctionGameTestInstance(BRITTLE.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, 320, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        event.registerTest(BOULDER.getId(), new FunctionGameTestInstance(BOULDER.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        event.registerTest(SITE.getId(), new FunctionGameTestInstance(SITE.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 900, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    /** Ein Boden aus Stein (y = 0), darüber frei. */
    private static void floor(GameTestHelper helper, int x0, int z0, int x1, int z1, int height) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= height; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    /** Wer auf die Fallenplatte tritt, drückt sie hinab: Die Pfeilwand schießt Pfeile, die man nicht aufheben kann. */
    private static void plate(GameTestHelper helper) {
        floor(helper, 0, 0, 8, 8, 5);
        BlockPos plate = new BlockPos(4, 0, 4);
        helper.setBlock(plate, TempleGear.TRAP_PLATE.get().defaultBlockState());
        helper.setBlock(new BlockPos(1, 1, 4), TempleGear.DART_WALL.get().defaultBlockState().setValue(DartWallBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(8, 1, 4), Blocks.STONE);
        helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(4, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertBlockProperty(plate, TrapPlateBlock.PRESSED, true);
            List<Arrow> darts = helper.getLevel().getEntitiesOfClass(Arrow.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(10.0),
                    a -> a.entityTags().contains(DungeonTraps.TRAP_ARROW));
            helper.assertTrue(darts.size() >= 2, "Die Pfeilwand hat nicht geschossen (" + darts.size() + " Pfeile)");
        });
    }

    /** Die Bröckelplatte knirscht, bricht weg (wer darauf stand, fällt) und liegt nach einer Weile wieder da. */
    private static void brittle(GameTestHelper helper) {
        floor(helper, 0, 0, 8, 8, 5);
        BlockPos tile = new BlockPos(4, 2, 4);
        helper.setBlock(tile, TempleGear.BRITTLE_TILE.get().defaultBlockState());
        // ein Rüstungsständer: er fällt (ein Wesen ohne Willen bliebe in der Luft hängen)
        net.minecraft.world.entity.decoration.ArmorStand husk = helper.spawn(EntityTypes.ARMOR_STAND, new BlockPos(4, 3, 4));
        helper.runAfterDelay(30, () -> {
            helper.assertBlockProperty(tile, BrittleTileBlock.STAGE, BrittleTileBlock.Stage.FALLEN);
            helper.assertTrue(husk.getY() < helper.absolutePos(tile).getY(), "Der Rüstungsständer ist nicht gefallen");
            ServerLevel level = helper.getLevel();
            BlockPos abs = helper.absolutePos(tile);
            helper.assertTrue(level.getBlockState(abs).getCollisionShape(level, abs).isEmpty(), "Die gebrochene Platte hält noch");
            husk.discard();
            helper.succeedWhen(() -> helper.assertBlockProperty(tile, BrittleTileBlock.STAGE, BrittleTileBlock.Stage.INTACT));
        });
    }

    /** Das Pendelbeil schwingt quer und trifft, wer unter ihm steht. */
    private static void pendulum(GameTestHelper helper) {
        floor(helper, 0, 0, 8, 8, 4);
        helper.setBlock(new BlockPos(4, 5, 4), TempleGear.PENDULUM.get().defaultBlockState().setValue(PendulumBlock.AXIS, Direction.Axis.X)
                .setValue(PendulumBlock.LENGTH, 3));
        helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(4, 1, 4));
        helper.succeedWhen(() -> helper.assertTrue(hurtIn(helper, new BlockPos(0, 0, 0), new BlockPos(8, 5, 8)), "Das Pendelbeil hat nicht getroffen"));
    }

    /**
     * Ist im Kasten (relativ) ein Wesen verletzt? (Nicht über die Rückgabe von {@code spawn}: Die Mod setzt an die Stelle manches
     * Wesens aus dem Spiel ihr eigenes – getroffen wird dann dieses.)
     */
    private static boolean hurtIn(GameTestHelper helper, BlockPos from, BlockPos to) {
        AABB box = AABB.of(BoundingBox.fromCorners(helper.absolutePos(from), helper.absolutePos(to))).inflate(3.0);
        return !helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                e -> !(e instanceof Player) && (e.getHealth() < e.getMaxHealth() || !e.isAlive())).isEmpty();
    }

    /** Drei Symbolsteine bei einer Rätseltür: Erst wenn alle ihr Zeichen zeigen, sinkt die Tür in den Boden und gibt den Weg frei. */
    private static void puzzle(GameTestHelper helper) {
        floor(helper, 0, 0, 8, 8, 5);
        ServerLevel level = helper.getLevel();
        TempleTraps.reset();
        for (int column = 0; column < 3; column++) {
            for (int row = 0; row < 4; row++) {
                // die Vorderseite nach Norden: von vorn gesehen ist links Osten (Spalte 0 bei x = 5)
                helper.setBlock(new BlockPos(5 - column, 1 + row, 6), TempleGear.TEMPLE_DOOR.get().piece(Direction.NORTH, column, row,
                        TempleDoorBlock.Lock.PUZZLE));
            }
        }
        Glyph[] targets = {Glyph.SUN, Glyph.EYE, Glyph.SCARAB};
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 3; i++) {
            BlockPos stone = new BlockPos(2 + i, 2, 2);
            // jeder zeigt zuerst das Zeichen vor seinem gesuchten
            Glyph before = Glyph.values()[Math.floorMod(targets[i].ordinal() - 1, Glyph.values().length)];
            helper.setBlock(stone, TempleGear.SYMBOL_STONE.get().with(Direction.SOUTH, before, targets[i], false));
        }
        // zwei gedreht: noch zu
        for (int i = 0; i < 2; i++) {
            use(level, helper.absolutePos(new BlockPos(2 + i, 2, 2)), player);
        }
        helper.runAfterDelay(30, () -> {
            helper.assertBlockProperty(new BlockPos(4, 1, 6), TempleDoorBlock.STAGE, 0);
            use(level, helper.absolutePos(new BlockPos(4, 2, 2)), player);
            helper.succeedWhen(() -> {
                for (int row = 0; row < 4; row++) {
                    BlockPos p = helper.absolutePos(new BlockPos(4, 1 + row, 6));
                    BlockState state = level.getBlockState(p);
                    helper.assertTrue(state.getValue(TempleDoorBlock.STAGE) == TempleDoorBlock.ROWS, "Die Tür ist nicht ganz offen: " + state);
                    helper.assertTrue(state.getCollisionShape(level, p).isEmpty(), "Die offene Tür versperrt noch den Weg");
                }
            });
        });
    }

    private static void use(ServerLevel level, BlockPos pos, Player player) {
        level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
    }

    /** Die Felsenfalle in der Decke: Redstone löst sie aus, der Felsen fällt, rollt den Gang hinab, trifft und zerschellt an der Wand. */
    private static void boulder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 9; x <= 15; x++) {
            for (int z = 1; z <= 32; z++) {
                for (int y = 1; y <= 7; y++) {
                    boolean wall = x == 9 || x == 15 || z == 1 || z == 32;
                    helper.setBlock(new BlockPos(x, y, z), y == 1 || wall && y <= 6 ? Blocks.STONE : Blocks.AIR);
                }
                helper.setBlock(new BlockPos(x, 6, z), Blocks.STONE);
            }
        }
        BlockPos trap = new BlockPos(12, 6, 4);
        helper.setBlock(trap, TempleGear.BOULDER_TRAP.get().defaultBlockState().setValue(BoulderTrapBlock.FACING, Direction.SOUTH));
        helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(12, 2, 14));
        helper.setBlock(trap.above(), Blocks.REDSTONE_BLOCK);
        boolean[] seen = {false};
        boolean[] hit = {false};
        AABB around = AABB.of(BoundingBox.fromCorners(helper.absolutePos(new BlockPos(9, 1, 1)), helper.absolutePos(new BlockPos(15, 7, 32))));
        helper.onEachTick(() -> {
            if (!level.getEntitiesOfClass(RollingBoulderEntity.class, around).isEmpty()) {
                seen[0] = true;
            }
            if (hurtIn(helper, new BlockPos(9, 1, 1), new BlockPos(15, 7, 32))) {
                hit[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0], "Kein Felsen ist gefallen");
            helper.assertTrue(hit[0], "Der Felsen hat den Dorfbewohner nicht getroffen");
            helper.assertTrue(level.getEntitiesOfClass(RollingBoulderEntity.class, around).isEmpty(), "Der Felsen ist nicht zerschellt");
            helper.assertBlockProperty(trap, BoulderTrapBlock.CHARGE, BoulderTrapBlock.Charge.EMPTY);
        });
    }

    /**
     * Der ganze Fallentempel (hoch über dem Testfeld gebaut): Idol, Tore, Fallen, Steine und Truhen am rechten Platz, ein Weg vom Tor bis
     * vor die Rätseltür. Dann die Lösung eingestellt – die Tür sinkt –, das Idol genommen: Die Rätseltür schließt sich wieder, Nische und
     * Fluchttor öffnen sich, ein Felsen rollt nach Norden.
     */
    private static void site(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TempleTraps.reset();
        BlockPos o = helper.absolutePos(new BlockPos(24, 60, 24));
        BoundingBox all = BoundingBox.fromCorners(o.offset(-30, -17, -38), o.offset(31, 24, 41));
        // der Tempel reicht weit über das Testfeld hinaus: dort sollen Felsen und Tore auch ticken
        List<long[]> forced = new ArrayList<>();
        for (int cx = all.minX() >> 4; cx <= all.maxX() >> 4; cx++) {
            for (int cz = all.minZ() >> 4; cz <= all.maxZ() >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
            }
        }
        DeepLairGameTests.clearBox(level, all);
        for (BlockPos pos : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), o.getY() - 1, all.maxZ())) {
            level.setBlock(pos, pos.getY() == o.getY() - 1 ? Blocks.SAND.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState(), 2 | 16);
        }
        SitePiece piece = SiteSamples.trapTemple(o);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(o), o);
        List<String> problems = new ArrayList<>();
        BlockState idol = level.getBlockState(o.offset(TrapTemple.IDOL));
        if (!idol.is(TempleGear.GOLDEN_IDOL.get()) || !idol.getValue(IdolBlock.ARMED)) {
            problems.add("kein geweihtes Idol auf dem Altar: " + idol);
        }
        Glyph[] solution = TrapTemple.solution(o);
        for (int i = 0; i < 3; i++) {
            BlockState hint = level.getBlockState(o.offset(TrapTemple.HINTS[i]));
            if (!hint.is(TempleGear.SYMBOL_STONE.get()) || !hint.getValue(SymbolStoneBlock.FIXED) || hint.getValue(SymbolStoneBlock.GLYPH) != solution[i]) {
                problems.add("Zeichen " + i + " über dem Treppenbogen: " + hint);
            }
            BlockState stone = level.getBlockState(o.offset(TrapTemple.STONES[i]));
            if (!stone.is(TempleGear.SYMBOL_STONE.get()) || stone.getValue(SymbolStoneBlock.FIXED) || stone.getValue(SymbolStoneBlock.TARGET) != solution[i]) {
                problems.add("Symbolstein " + i + " im Vorraum: " + stone);
            }
        }
        if (TempleTraps.solved(level, o.offset(TrapTemple.PUZZLE_DOOR))) {
            problems.add("das Rätsel ist schon gelöst");
        }
        int[] counts = new int[6];
        for (BlockPos pos : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DartWallBlock) {
                counts[0]++;
            } else if (state.getBlock() instanceof TrapPlateBlock) {
                counts[1]++;
            } else if (state.getBlock() instanceof BrittleTileBlock) {
                counts[2]++;
            } else if (state.getBlock() instanceof PendulumBlock) {
                counts[3]++;
            } else if (state.getBlock() instanceof TempleDoorBlock) {
                counts[4]++;
            } else if (state.getBlock() instanceof BoulderTrapBlock) {
                counts[5]++;
            }
        }
        if (counts[0] != 8 || counts[1] != 4 || counts[2] != 15 || counts[3] != 4 || counts[4] != 36 || counts[5] != 1) {
            problems.add("Fallen: Pfeilwände " + counts[0] + ", Platten " + counts[1] + ", Bröckelplatten " + counts[2] + ", Pendel " + counts[3]
                    + ", Torstücke " + counts[4] + ", Felsenfallen " + counts[5]);
        }
        int chests = DeepLairGameTests.countIn(level, all, be -> be instanceof RandomizableContainer c && ModLootTables.SITE_TRAP_TEMPLE.equals(c.getLootTable()));
        if (chests != 3) {
            problems.add("Truhen der Schatzkammer: " + chests);
        }
        int steps = DeepLairGameTests.walk(level, o.offset(0, 0, -25), o.offset(10, TrapTemple.W, 24), all);
        if (steps < 0) {
            problems.add("kein Weg vom Tor bis vor die Rätseltür");
        }
        int escape = DeepLairGameTests.walk(level, o.offset(15, TrapTemple.W, 20), o.offset(15, TrapTemple.W, -12), all);
        if (escape < 0) {
            problems.add("der Fluchtgang ist versperrt");
        }
        KingdomsAtWar.LOGGER.info("[Test] Fallentempel: Fallen {}/{}/{}/{}/{}/{}, Truhen {}, Weg {} Schritte, Fluchtgang {}", counts[0], counts[1],
                counts[2], counts[3], counts[4], counts[5], chests, steps, escape);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        // die Lösung einstellen
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 3; i++) {
            BlockPos p = o.offset(TrapTemple.STONES[i]);
            while (level.getBlockState(p).getValue(SymbolStoneBlock.GLYPH) != solution[i]) {
                use(level, p, player);
            }
        }
        BlockPos puzzle = o.offset(TrapTemple.PUZZLE_DOOR);
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(level.getBlockState(puzzle).getValue(TempleDoorBlock.STAGE) == TempleDoorBlock.ROWS, "Die Rätseltür ist nicht offen");
            BlockPos at = o.offset(TrapTemple.IDOL);
            level.getBlockState(at).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            helper.assertTrue(level.getBlockState(at).isAir(), "Das Idol steht noch auf dem Altar");
            helper.assertTrue(player.getInventory().contains(new net.minecraft.world.item.ItemStack(TempleGear.GOLDEN_IDOL.get())),
                    "Wer das Idol nimmt, hat es nicht");
            double[] startZ = {Double.NaN};
            AABB inside = AABB.of(all);
            helper.succeedWhen(() -> {
                helper.assertTrue(level.getBlockState(puzzle).getValue(TempleDoorBlock.STAGE) == 0, "Die Rätseltür hat sich nicht geschlossen");
                helper.assertTrue(level.getBlockState(o.offset(TrapTemple.NICHE_DOOR)).getValue(TempleDoorBlock.STAGE) == TempleDoorBlock.ROWS,
                        "Die Nische ist nicht offen");
                helper.assertTrue(level.getBlockState(o.offset(TrapTemple.EXIT_DOOR)).getValue(TempleDoorBlock.STAGE) == TempleDoorBlock.ROWS,
                        "Das Fluchttor ist nicht offen");
                List<RollingBoulderEntity> boulders = level.getEntitiesOfClass(RollingBoulderEntity.class, inside);
                helper.assertTrue(!boulders.isEmpty(), "Kein Felsen rollt");
                RollingBoulderEntity boulder = boulders.getFirst();
                if (Double.isNaN(startZ[0])) {
                    startZ[0] = boulder.getZ();
                }
                helper.assertTrue(boulder.getZ() < startZ[0] - 8.0, "Der Felsen rollt nicht nach Norden");
                boulder.discard();
                for (long[] c : forced) {
                    level.setChunkForced((int) c[0], (int) c[1], false);
                }
            });
        });
    }
}
