package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.end.EndMossBlock;
import io.github.sirschrolli.kingdomsatwar.end.EndRealms;
import io.github.sirschrolli.kingdomsatwar.end.feature.EnderTreeFeature;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der End-Biome (2.0): Die Biome und ihre Features sind da und vertragen sich; die Gebiete verteilen sich wie gedacht;
 * ein Schirmbaum und ein junger Baum wachsen auf Endstein (mit Laub, das nicht verwelkt); der Setzling wächst im Dunkeln;
 * zugedecktes Moos wird wieder Endstein; aus Enderholz werden Bretter.
 */
final class EndRealmGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("end_biomes", () -> EndRealmGameTests::biomes));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("end_themes", () -> EndRealmGameTests::themes));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("end_trees", () -> EndRealmGameTests::trees));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("end_blocks", () -> EndRealmGameTests::blocks));
    }

    private EndRealmGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void biomes(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        List<Holder<Biome>> end = new ArrayList<>();
        for (var key : List.of(net.minecraft.world.level.biome.Biomes.THE_END, net.minecraft.world.level.biome.Biomes.END_HIGHLANDS,
                net.minecraft.world.level.biome.Biomes.END_MIDLANDS, net.minecraft.world.level.biome.Biomes.END_BARRENS,
                net.minecraft.world.level.biome.Biomes.SMALL_END_ISLANDS)) {
            end.add(biomes.getOrThrow(key));
        }
        for (var key : EndRealms.ALL) {
            var biome = biomes.get(key);
            helper.assertTrue(biome.isPresent(), "Biom fehlt: " + key.identifier());
            helper.assertTrue(biome.get().is(BiomeTags.IS_END), key.identifier() + " gehört nicht zum Ende");
            end.add(biome.get());
        }
        try {
            net.minecraft.world.level.biome.FeatureSorter.buildFeaturesPerStep(end, holder -> holder.value().getGenerationSettings().features(), true);
        } catch (RuntimeException e) {
            helper.fail("Die Features der End-Biome widersprechen sich: " + e.getMessage());
            return;
        }
        var placed = helper.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        for (var key : EndRealms.placedKeys()) {
            helper.assertTrue(placed.get(key).isPresent(), "Feature fehlt: " + key.identifier());
        }
        // die Biomquelle des Endes von Minecraft kennt die eigenen Biome (Mixin); die Testwelt selbst hat nur die Hauptinsel
        var source = net.minecraft.world.level.biome.TheEndBiomeSource.create(biomes);
        var possible = source.possibleBiomes();
        for (var key : EndRealms.ALL) {
            helper.assertTrue(possible.stream().anyMatch(h -> h.is(key)), "Die Biomquelle des Endes kennt " + key.identifier() + " nicht ("
                    + possible.stream().map(h -> h.unwrapKey().map(k -> k.identifier().toString()).orElse("?")).toList() + ", Besitzer "
                    + EndRealms.debugOwner(possible.iterator().next()) + ")");
        }
        helper.succeed();
    }

    private static void themes(GameTestHelper helper) {
        Map<EndRealms.Theme, Integer> counts = new EnumMap<>(EndRealms.Theme.class);
        long salt = 0x1234_5678_9ABCL;
        int samples = 0;
        for (int x = -20_000; x <= 20_000; x += 337) {
            for (int z = -20_000; z <= 20_000; z += 337) {
                counts.merge(EndRealms.theme(salt, x, z), 1, Integer::sum);
                samples++;
            }
        }
        for (EndRealms.Theme theme : EndRealms.Theme.values()) {
            double share = counts.getOrDefault(theme, 0) / (double) samples;
            // seit 2.0: Minecraft 10 %, Quarz- und Pilzland je 15 %, Enderland 35 %, Chorusland 25 %
            helper.assertTrue(share > 0.05 && share < 0.6, "Anteil von " + theme + ": " + share);
        }
        // gleich bleibend und je Ort eindeutig
        helper.assertTrue(EndRealms.theme(salt, 5000, -7000) == EndRealms.theme(salt, 5000, -7000), "Die Gebiete sind nicht fest");
        helper.succeed();
    }

    private static void pad(ServerLevel level, BlockPos center, int radius, BlockState ground) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                level.setBlock(center.offset(dx, -1, dz), ground, 2);
                for (int dy = 0; dy < 18; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static int count(ServerLevel level, BlockPos center, int radius, net.minecraft.world.level.block.Block block, boolean checkLeaves) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 17, radius))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(block)) {
                n++;
                if (checkLeaves && state.getValue(LeavesBlock.DISTANCE) > 6) {
                    return -1;
                }
            }
        }
        return n;
    }

    private static void trees(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // hoch über der Arena: ein Endsteinboden, darauf ein Schirmbaum
        BlockPos center = helper.absolutePos(new BlockPos(4, 30, 4));
        pad(level, center, 6, Blocks.END_STONE.defaultBlockState());
        boolean large = new EnderTreeFeature(EnderTreeFeature.Kind.LARGE).place(level, level.getChunkSource().getGenerator(),
                RandomSource.create(42), center);
        int logs = count(level, center, 6, EndBlocks.ENDERWOOD_LOG.get(), false);
        int leaves = count(level, center, 6, EndBlocks.ENDERWOOD_LEAVES.get(), true);
        helper.assertTrue(large && logs >= 10 && leaves >= 40, "Schirmbaum: gesetzt " + large + ", " + logs + " Holz, " + leaves + " Laub");
        // ein junger Baum aus dem Setzling, auf Endermoos, ohne Licht
        BlockPos other = helper.absolutePos(new BlockPos(4, 52, 4));
        pad(level, other, 3, EndBlocks.ENDER_MOSS.get().defaultBlockState());
        level.setBlock(other, EndBlocks.ENDERWOOD_SAPLING.get().defaultBlockState(), 3);
        for (int i = 0; i < 2 && level.getBlockState(other).is(EndBlocks.ENDERWOOD_SAPLING.get()); i++) {
            EndBlocks.ENDERWOOD_SAPLING.get().advanceTree(level, other, level.getBlockState(other), RandomSource.create(7 + i));
        }
        helper.assertTrue(level.getBlockState(other).is(EndBlocks.ENDERWOOD_LOG.get()), "Der Setzling ist nicht gewachsen: "
                + level.getBlockState(other));
        helper.assertTrue(count(level, other, 6, EndBlocks.ENDERWOOD_LEAVES.get(), true) > 0, "Der junge Baum hat kein (haltbares) Laub");
        // aufräumen
        for (BlockPos c : List.of(center, other)) {
            for (BlockPos pos : BlockPos.betweenClosed(c.offset(-7, -2, -7), c.offset(7, 18, 7))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        helper.succeed();
    }

    private static void blocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // zugedecktes Moos wird zu Endstein
        BlockPos moss = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(moss, EndBlocks.ENDER_MOSS.get().defaultBlockState(), 3);
        helper.assertTrue(EndMossBlock.canStay(level.getBlockState(moss), level, moss), "Freies Moos stirbt ab");
        level.setBlock(moss.above(), Blocks.STONE.defaultBlockState(), 3);
        level.getBlockState(moss).randomTick(level, moss, RandomSource.create(1));
        helper.assertTrue(level.getBlockState(moss).is(Blocks.END_STONE), "Zugedecktes Moos bleibt Moos");
        // Pflanzen wurzeln auf Moos und Endstein, nicht auf Sand
        BlockPos ground = helper.absolutePos(new BlockPos(5, 1, 5));
        level.setBlock(ground, EndBlocks.CHORUS_MOSS.get().defaultBlockState(), 3);
        helper.assertTrue(EndBlocks.ENDER_BELL.get().defaultBlockState().canSurvive(level, ground.above()), "Die Enderglocke wächst nicht auf Chorusmoos");
        level.setBlock(ground, Blocks.SAND.defaultBlockState(), 3);
        helper.assertFalse(EndBlocks.ENDER_FERN.get().defaultBlockState().canSurvive(level, ground.above()), "Der Enderfarn wächst auf Sand");
        // Bretter aus Enderholz
        CraftingInput input = CraftingInput.of(1, 1, List.of(new ItemStack(EndBlocks.ENDERWOOD_LOG.get())));
        ItemStack planks = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(planks.is(EndBlocks.ENDERWOOD_PLANKS.base().get().asItem()) && planks.getCount() == 4, "Bretter: " + planks);
        // Entrinden mit der Axt (Zuordnung)
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.event.ModLogStripping.stripped().get(EndBlocks.ENDERWOOD_LOG.get())
                == EndBlocks.STRIPPED_ENDERWOOD_LOG.get(), "Enderholz lässt sich nicht entrinden");
        helper.succeed();
    }
}
