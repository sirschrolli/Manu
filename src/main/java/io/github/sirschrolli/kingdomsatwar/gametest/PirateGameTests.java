package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateCaptainEntity;
import io.github.sirschrolli.kingdomsatwar.entity.pirate.PirateEntity;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Piraten (seit 3.1.3): Das Schiff steht vor Anker (trockener Laderaum, Kanonen, Flagge, Kapitän und Mannschaft, beide
 * Truhen zu Fuß zu erreichen), die Bucht am Strand (Schenke, Kapitänshaus, Schaluppe, Ausguck), die Schatzinsel mit dem roten X und
 * der Truhe darunter; die Piraten tragen ihr Entermesser, der Kapitän einen Namen, und wer einen Feind sieht, ruft die anderen.
 */
final class PirateGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHIP =
            ModGameTests.TEST_FUNCTIONS.register("site_pirate_ship", () -> PirateGameTests::ship);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BAY =
            ModGameTests.TEST_FUNCTIONS.register("site_pirate_bay", () -> PirateGameTests::bay);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ISLE =
            ModGameTests.TEST_FUNCTIONS.register("site_treasure_isle", () -> PirateGameTests::isle);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CREW =
            ModGameTests.TEST_FUNCTIONS.register("pirate_crew", () -> PirateGameTests::crew);

    private PirateGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHIP, BAY, ISLE, CREW)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 800, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Becken: Boden und Wände aus Stein, Wasser bis y = −1 (über {@code o}), darüber Luft bis {@code top}. */
    private static void pool(ServerLevel level, BlockPos o, int x0, int z0, int x1, int z1, int depth, int top) {
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean wall = x < x0 || x > x1 || z < z0 || z > z1;
                for (int y = -depth - 1; y <= top; y++) {
                    BlockState state;
                    if (y == -depth - 1 || wall && y < 0) {
                        state = Blocks.STONE.defaultBlockState();
                    } else if (y < 0) {
                        state = Blocks.WATER.defaultBlockState();
                    } else {
                        state = Blocks.AIR.defaultBlockState();
                    }
                    level.setBlock(o.offset(x, y, z), state, 2 | 16);
                }
            }
        }
    }

    private static void build(ServerLevel level, SitePiece piece, BoundingBox all, BlockPos o) {
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(o), o);
    }

    private static int chests(ServerLevel level, BoundingBox all, ResourceKey<LootTable> table) {
        return DeepLairGameTests.countIn(level, all, be -> be instanceof net.minecraft.world.RandomizableContainer c && table.equals(c.getLootTable()));
    }

    /** Hat die Flagge bei {@code pos} das Schwarz mit dem weißen Totenkopf? */
    private static boolean jollyRoger(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BannerBlockEntity banner
                && banner.getPatterns().layers().stream().anyMatch(l -> l.pattern().is(BannerPatterns.SKULL));
    }

    // =====================================================================================
    // Das Piratenschiff
    // =====================================================================================

    private static void ship(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(24, 60, 24));
        BoundingBox all = BoundingBox.fromCorners(o.offset(-12, -14, -22), o.offset(12, 28, 28));
        DeepLairGameTests.clearBox(level, all);
        pool(level, o, -11, -21, 11, 27, 12, 27);
        build(level, SiteSamples.pirateShip(o), all, o);
        List<String> problems = new ArrayList<>();
        if (chests(level, all, ModLootTables.SITE_PIRATE_SHIP_CAPTAIN) != 1 || chests(level, all, ModLootTables.SITE_PIRATE_SHIP) != 1) {
            problems.add("Truhen: Kajüte " + chests(level, all, ModLootTables.SITE_PIRATE_SHIP_CAPTAIN) + ", Laderaum "
                    + chests(level, all, ModLootTables.SITE_PIRATE_SHIP));
        }
        int captains = level.getEntitiesOfClass(PirateCaptainEntity.class, AABB.of(all)).size();
        int pirates = level.getEntitiesOfClass(PirateEntity.class, AABB.of(all), p -> !(p instanceof PirateCaptainEntity)).size();
        if (captains != 1 || pirates != SiteSamples.PIRATE_SHIP_CREW) {
            problems.add("an Bord: Kapitän " + captains + ", Piraten " + pirates);
        }
        // der Laderaum ist trocken
        int wet = 0;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-3, -2, -7), o.offset(3, 1, 11))) {
            if (!level.getFluidState(p).isEmpty()) {
                wet++;
            }
        }
        if (wet > 0) {
            problems.add("Wasser im Laderaum: " + wet);
        }
        // sechs Kanonen (je zwei Blöcke Rohr), das Steuerrad, die Flagge
        int barrels = 0;
        int wheels = 0;
        for (BlockPos p : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
            BlockState st = level.getBlockState(p);
            if (st.is(Blocks.POLISHED_BASALT)) {
                barrels++;
            } else if (st.is(Adventures.WAGON_WHEEL.get())) {
                wheels++;
            }
        }
        if (barrels != 12 || wheels != 1) {
            problems.add("Kanonenrohre " + barrels + ", Steuerräder " + wheels);
        }
        if (!jollyRoger(level, o.offset(SiteSamples.PIRATE_SHIP_FLAG))) {
            problems.add("keine Piratenflagge auf dem Großmast");
        }
        // zu Fuß vom Deck in den Laderaum (vor die Truhe) und in die Kajüte (vor die Truhe des Kapitäns)
        BlockPos deck = o.offset(0, 3, 0);
        int hold = DeepLairGameTests.walk(level, deck, o.offset(SiteSamples.PIRATE_SHIP_HOLD_CHEST).east(), all);
        int cabin = DeepLairGameTests.walk(level, deck, o.offset(SiteSamples.PIRATE_SHIP_CAPTAIN_CHEST).south(), all);
        if (hold < 0 || cabin < 0) {
            problems.add("zu Fuß nicht zu erreichen: Laderaum " + hold + ", Kajüte " + cabin);
        }
        KingdomsAtWar.LOGGER.info("[Test] Piratenschiff: Kapitän {}, Piraten {}, nass {}, Rohre {}, Wege {}/{}", captains, pirates, wet, barrels,
                hold, cabin);
        DeepLairGameTests.clearBox(level, all);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Die Piratenbucht
    // =====================================================================================

    private static void bay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(24, 60, 24));
        BoundingBox all = BoundingBox.fromCorners(o.offset(-23, -10, -21), o.offset(23, 18, 23));
        DeepLairGameTests.clearBox(level, all);
        // hinten Sandstrand (Oberkante y = −1), vorn sechs Blöcke tiefes Wasser
        pool(level, o, -22, 0, 22, 22, 6, 17);
        for (int x = -22; x <= 22; x++) {
            for (int z = -18; z <= -1; z++) {
                for (int y = -7; y <= -1; y++) {
                    level.setBlock(o.offset(x, y, z), (y == -1 ? Blocks.SAND : Blocks.SANDSTONE).defaultBlockState(), 2 | 16);
                }
            }
        }
        build(level, SiteSamples.pirateBay(o), all, o);
        List<String> problems = new ArrayList<>();
        if (chests(level, all, ModLootTables.SITE_PIRATE_BAY) != 1 || chests(level, all, ModLootTables.SITE_PIRATE_BAY_CAPTAIN) != 1) {
            problems.add("Truhen: Schenke " + chests(level, all, ModLootTables.SITE_PIRATE_BAY) + ", Kapitän "
                    + chests(level, all, ModLootTables.SITE_PIRATE_BAY_CAPTAIN));
        }
        int captains = level.getEntitiesOfClass(PirateCaptainEntity.class, AABB.of(all)).size();
        int pirates = level.getEntitiesOfClass(PirateEntity.class, AABB.of(all), p -> !(p instanceof PirateCaptainEntity)).size();
        if (captains != 1 || pirates != SiteSamples.PIRATE_BAY_CREW) {
            problems.add("in der Bucht: Kapitän " + captains + ", Piraten " + pirates);
        }
        // der Mast der Schaluppe, die Leiter im Ausguck, die Flagge darauf
        int mast = 0;
        for (int y = 1; y <= 11; y++) {
            if (level.getBlockState(o.offset(SiteSamples.PIRATE_BAY_SLOOP, y, 11)).is(Blocks.SPRUCE_LOG)) {
                mast++;
            }
        }
        if (!level.getBlockState(o.offset(SiteSamples.PIRATE_BAY_SLOOP, 12, 11)).is(Blocks.SPRUCE_FENCE)) {
            mast = 0;
        }
        int ladder = 0;
        for (int y = 1; y <= SiteSamples.PIRATE_BAY_TOWER_TOP; y++) {
            if (level.getBlockState(o.offset(SiteSamples.PIRATE_BAY_TOWER_X, y, SiteSamples.PIRATE_BAY_TOWER_Z)).is(Blocks.LADDER)) {
                ladder++;
            }
        }
        if (mast < 11 || ladder < SiteSamples.PIRATE_BAY_TOWER_TOP) {
            problems.add("Mast der Schaluppe " + mast + ", Leiter im Ausguck " + ladder);
        }
        if (!jollyRoger(level, o.offset(SiteSamples.PIRATE_BAY_TOWER_X + 1, SiteSamples.PIRATE_BAY_TOWER_TOP + 5, SiteSamples.PIRATE_BAY_TOWER_Z - 1))) {
            problems.add("keine Piratenflagge auf dem Ausguck");
        }
        // vom Ende des Stegs zu Fuß in die Schenke und zum Kapitän
        BlockPos pier = o.offset(0, 1, SiteSamples.PIRATE_BAY_PIER - 1);
        int tavern = DeepLairGameTests.walk(level, pier, o.offset(SiteSamples.PIRATE_BAY_TAVERN_CHEST).south(), all);
        int captain = DeepLairGameTests.walk(level, pier, o.offset(SiteSamples.PIRATE_BAY_CAPTAIN_CHEST).west(), all);
        if (tavern < 0 || captain < 0) {
            problems.add("zu Fuß nicht zu erreichen: Schenke " + tavern + ", Kapitän " + captain);
        }
        KingdomsAtWar.LOGGER.info("[Test] Piratenbucht: Kapitän {}, Piraten {}, Mast {}, Leiter {}, Wege {}/{}", captains, pirates, mast, ladder,
                tavern, captain);
        DeepLairGameTests.clearBox(level, all);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Die Schatzinsel
    // =====================================================================================

    private static void isle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(24, 60, 24));
        BoundingBox all = BoundingBox.fromCorners(o.offset(-18, -12, -16), o.offset(18, 14, 16));
        DeepLairGameTests.clearBox(level, all);
        pool(level, o, -17, -15, 17, 15, 10, 13);
        build(level, SiteSamples.treasureIsle(o), all, o);
        List<String> problems = new ArrayList<>();
        if (chests(level, all, ModLootTables.SITE_TREASURE_ISLE) != 1) {
            problems.add("Schatztruhen: " + chests(level, all, ModLootTables.SITE_TREASURE_ISLE));
        }
        // das X: neun Blöcke roter Sand; die Truhe genau unter seiner Mitte
        int red = 0;
        int markY = Integer.MIN_VALUE;
        BlockPos mark = SiteSamples.TREASURE_ISLE_MARK;
        for (BlockPos p : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
            if (level.getBlockState(p).is(Blocks.RED_SAND)) {
                red++;
                if (p.getX() == o.getX() + mark.getX() && p.getZ() == o.getZ() + mark.getZ()) {
                    markY = p.getY();
                }
            }
        }
        BlockPos chest = new BlockPos(o.getX() + mark.getX(), markY - SiteSamples.TREASURE_ISLE_DEPTH, o.getZ() + mark.getZ());
        if (red != 9 || markY == Integer.MIN_VALUE || !(level.getBlockEntity(chest) instanceof net.minecraft.world.RandomizableContainer)) {
            problems.add("X aus " + red + " Blöcken, Truhe nicht " + SiteSamples.TREASURE_ISLE_DEPTH + " darunter (bei " + chest + ": "
                    + level.getBlockState(chest) + ")");
        }
        // die Insel ragt aus dem Wasser, drei Palmen, zwei Ertrunkene im Seichten
        int logs = 0;
        for (BlockPos p : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
            if (level.getBlockState(p).is(Blocks.JUNGLE_LOG)) {
                logs++;
            }
        }
        if (!level.getBlockState(o.offset(0, 1, 0)).is(Blocks.SAND) || logs < 15) {
            problems.add("Mitte der Insel " + level.getBlockState(o.offset(0, 1, 0)) + ", Palmenholz " + logs);
        }
        int drowned = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, AABB.of(all),
                m -> m.getType() == ModEntities.DROWNED.get()).size();
        if (drowned != 2) {
            problems.add("Ertrunkene: " + drowned);
        }
        KingdomsAtWar.LOGGER.info("[Test] Schatzinsel: X {}, Truhe bei {}, Palmenholz {}, Ertrunkene {}", red, chest, logs, drowned);
        DeepLairGameTests.clearBox(level, all);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Die Mannschaft
    // =====================================================================================

    /** Piraten tragen das Entermesser, der Kapitän einen Namen; wer einen Feind sieht, ruft die anderen dazu. */
    private static void crew(GameTestHelper helper) {
        // ein Feind, den sie sehen: ein Eisengolem (Testspieler gelten immer als Kreativmodus und werden nicht angegriffen)
        var foe = net.minecraft.world.entity.EntityTypes.IRON_GOLEM.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
        foe.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        foe.setNoAi(true);
        helper.getLevel().addFreshEntity(foe);
        PirateCaptainEntity captain = spawn(helper, ModEntities.PIRATE_CAPTAIN.get(), 6, 8);
        PirateEntity a = spawn(helper, ModEntities.PIRATE.get(), 8, 8);
        PirateEntity b = spawn(helper, ModEntities.PIRATE.get(), 10, 8);
        PirateEntity c = spawn(helper, ModEntities.PIRATE.get(), 8, 12);
        List<String> problems = new ArrayList<>();
        for (PirateEntity p : List.of(captain, a, b, c)) {
            if (!p.getMainHandItem().is(Adventures.CUTLASS.get())) {
                problems.add(p.getType() + " ohne Entermesser: " + p.getMainHandItem());
            }
        }
        if (!(captain.getCustomName() != null && captain.getCustomName().getContents() instanceof TranslatableContents name
                && name.getKey().startsWith("entity.kingdomsatwar.pirate_captain.name."))) {
            problems.add("Kapitän ohne Namen: " + captain.getCustomName());
        }
        // ein einfacher Pirat ruft die anderen …
        a.setTarget(foe);
        if (b.getTarget() != foe || c.getTarget() != foe || captain.getTarget() != foe) {
            problems.add("Piraten folgen dem Ruf nicht: " + b.getTarget() + ", " + c.getTarget() + ", " + captain.getTarget());
        }
        // … und der Kapitän ebenso (er hatte den Ruf gerade auch gehört – erst vergessen)
        b.setTarget(null);
        c.setTarget(null);
        captain.setTarget(null);
        captain.setTarget(foe);
        if (b.getTarget() != foe || c.getTarget() != foe) {
            problems.add("der Kapitän ruft seine Leute nicht");
        }
        // einen anderen Piraten nehmen sie sich nicht zum Feind (kein Ruf)
        b.setTarget(null);
        c.setTarget(null);
        a.setTarget(null);
        a.setTarget(b);
        if (c.getTarget() != null) {
            problems.add("ein Streit unter Piraten ruft die Mannschaft");
        }
        for (var e : List.of(captain, a, b, c, foe)) {
            e.discard();
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    private static <T extends PirateEntity> T spawn(GameTestHelper helper, net.minecraft.world.entity.EntityType<T> type, int x, int z) {
        T mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        BlockPos pos = helper.absolutePos(new BlockPos(x, 2, z));
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0f, 0.0f);
        mob.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(pos), EntitySpawnReason.COMMAND, null);
        mob.setNoAi(true);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }
}
