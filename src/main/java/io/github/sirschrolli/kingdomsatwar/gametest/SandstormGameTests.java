package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.world.sandstorm.DuneShift;
import io.github.sirschrolli.kingdomsatwar.world.sandstorm.Sandstorm;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DuneRuin;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Sandstürme und wandernde Dünen (3.3.8): Jede Bauweise der Dünenruine entsteht mit genau einer Truhe und ein paar Krügen; eine Düne
 * aus Flugsand deckt sie zu (nichts schwebt, die Truhe bleibt), und wenn die Düne weiterzieht, liegt die Ruine wieder genau so da wie
 * zuvor. Nach einem Sturm wechseln die Ruinen um die Spieler – aber wo jemand steht, weht keine Düne hin. Im Sturm spüren die Wesen nur
 * ein Viertel so weit und verlieren die Spur, was weiter weg ist; Wächter mit viel Leben nicht, und danach ist alles wie vorher.
 */
final class SandstormGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RUINS =
            ModGameTests.TEST_FUNCTIONS.register("dune_ruins", () -> SandstormGameTests::ruins);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHIFT =
            ModGameTests.TEST_FUNCTIONS.register("dune_shift", () -> SandstormGameTests::shift);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOST =
            ModGameTests.TEST_FUNCTIONS.register("sandstorm_lost", () -> SandstormGameTests::lost);

    private SandstormGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(RUINS, SHIFT, LOST)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Stück Wüste fern der anderen Tests: Sandstein, obenauf Sand (y = origin.y - 1), darüber Luft; die Chunks bleiben geladen. */
    private static List<long[]> desert(ServerLevel level, BlockPos origin, int reach) {
        List<long[]> forced = new ArrayList<>();
        for (int cx = (origin.getX() - reach) >> 4; cx <= (origin.getX() + reach) >> 4; cx++) {
            for (int cz = (origin.getZ() - reach) >> 4; cz <= (origin.getZ() + reach) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -14; dy <= 16; dy++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState state = dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.SAND.defaultBlockState()
                            : Blocks.SANDSTONE.defaultBlockState();
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, state, 2 | 16);
                }
            }
        }
        return forced;
    }

    private static void release(ServerLevel level, List<long[]> forced) {
        for (long[] c : forced) {
            level.setChunkForced((int) c[0], (int) c[1], false);
        }
    }

    /** Baut die Ruine wie die Weltgenerierung (alle Chunks auf einmal, in voller Höhe). */
    private static SitePiece build(ServerLevel level, BlockPos origin, int variant, boolean covered) {
        SitePiece piece = DuneRuin.piece(origin, Rotation.NONE, 0x3308L + variant * 7919L, variant, covered);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(origin), origin);
        return piece;
    }

    private static int count(ServerLevel level, BoundingBox box, Block block) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(pos).is(block)) {
                n++;
            }
        }
        return n;
    }

    private static boolean plant(BlockState state) {
        return state.is(Blocks.DEAD_BUSH) || state.is(Blocks.SHORT_DRY_GRASS) || state.is(Blocks.TALL_DRY_GRASS) || state.is(Blocks.CACTUS)
                || state.is(Blocks.CACTUS_FLOWER);
    }

    /** Alles Feste der Ruine (ohne Pflanzen, die mit jeder Düne kommen und gehen, und ohne Flugsand). */
    private static Map<BlockPos, BlockState> snapshot(ServerLevel level, BoundingBox box) {
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !plant(state) && !state.is(TempleGear.DRIFT_SAND.get())) {
                blocks.put(pos.immutable(), state);
            }
        }
        return blocks;
    }

    /** Flugsand über Luft – außer in der untersten Lage über dem Platz, die Öffnungen (Treppe, Brunnen) zudeckt. */
    private static int floating(ServerLevel level, BoundingBox box, int base) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (pos.getY() > base && level.getBlockState(pos).is(TempleGear.DRIFT_SAND.get()) && level.getBlockState(pos.below()).isAir()) {
                n++;
            }
        }
        return n;
    }

    private static int containers(ServerLevel level, BoundingBox box, net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot) {
        return DeepLairGameTests.countIn(level, box, be -> be instanceof RandomizableContainer c && loot.equals(c.getLootTable()));
    }

    // =====================================================================================
    // Die Ruinen und ihre Dünen
    // =====================================================================================

    private static void ruins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<long[]> forced = new ArrayList<>();
        Block drift = TempleGear.DRIFT_SAND.get();
        String[] names = {"Säulenhalle", "Gehöft", "Obelisk", "Zisterne"};
        for (int variant = 0; variant < DuneRuin.VARIANTS; variant++) {
            BlockPos o = new BlockPos(72_000 + variant * 48, 120, 72_000);
            forced.addAll(desert(level, o, DuneRuin.REACH + 2));
            SitePiece piece = build(level, o, variant, false);
            BoundingBox area = DuneRuin.area(piece);
            String name = names[variant];
            int chests = containers(level, area, ModLootTables.SITE_DUNE_RUIN);
            int pots = containers(level, area, ModLootTables.SITE_DUNE_RUIN_POT);
            if (chests != 1 || pots < 2) {
                problems.add(name + ": " + chests + " Truhen, " + pots + " Krüge");
            }
            Map<BlockPos, BlockState> ruin = snapshot(level, area);
            int stone = 0;
            for (BlockState state : ruin.values()) {
                stone += state.is(Blocks.CUT_SANDSTONE) || state.is(Blocks.SMOOTH_SANDSTONE) || state.is(Blocks.CHISELED_SANDSTONE)
                        || state.is(BlockTags.WALLS) ? 1 : 0;
            }
            if (stone < 40) {
                problems.add(name + ": nur " + stone + " behauene Steine");
            }
            if (count(level, area, drift) != 0 || DuneShift.covered(level, piece)) {
                problems.add(name + ": frei gebaut, aber unter Flugsand");
            }
            // zudecken: eine Düne aus Flugsand, nichts schwebt, die Truhe bleibt
            DuneShift.shift(level, piece, true, 0.7);
            int sand = count(level, area, drift);
            if (sand < 400 || !DuneShift.covered(level, piece)) {
                problems.add(name + ": die Düne ist zu klein (" + sand + " Flugsand)");
            }
            int loose = floating(level, area, o.getY() - 1);
            if (loose > 0) {
                problems.add(name + ": " + loose + " Flugsand schwebt");
            }
            // die Düne liegt still (kein Korn rieselt von selbst, auch nicht über der Treppe der Zisterne)
            int trickling = 0;
            for (BlockPos pos : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                if (level.getBlockTicks().hasScheduledTick(pos, drift)) {
                    trickling++;
                }
            }
            if (trickling > 0) {
                problems.add(name + ": " + trickling + " Flugsand rieselt");
            }
            if (containers(level, area, ModLootTables.SITE_DUNE_RUIN) != 1) {
                problems.add(name + ": die Truhe ist unter der Düne verschwunden");
            }
            // die Düne zieht weiter: kein Flugsand mehr, die Ruine wie zuvor
            DuneShift.shift(level, piece, false, 0.0);
            if (count(level, area, drift) != 0 || DuneShift.covered(level, piece)) {
                problems.add(name + ": Flugsand blieb liegen");
            }
            int changed = 0;
            for (Map.Entry<BlockPos, BlockState> e : ruin.entrySet()) {
                if (!level.getBlockState(e.getKey()).equals(e.getValue())) {
                    changed++;
                }
            }
            if (changed > 0) {
                problems.add(name + ": " + changed + " Blöcke der Ruine sind nach der Düne anders");
            }
            KingdomsAtWar.LOGGER.info("[Test] Dünenruine {}: {} Steine, {} Krüge, Düne {} Flugsand", name, stone, pots, sand);
        }
        // zugedeckt entstanden: Die Spitze des Obelisken ragt aus der Düne
        BlockPos o = new BlockPos(72_000 + 4 * 48, 120, 72_000);
        forced.addAll(desert(level, o, DuneRuin.REACH + 2));
        SitePiece buried = build(level, o, DuneRuin.OBELISK, true);
        if (!DuneShift.covered(level, buried)) {
            problems.add("zugedeckt gebaut, aber frei");
        }
        if (!level.getBlockState(o.offset(0, 11, 4)).is(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.YELLOW))
                || !level.getBlockState(o.offset(0, 12, 4)).isAir()) {
            problems.add("die goldene Spitze des Obelisken ragt nicht aus der Düne");
        }
        release(level, forced);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Nach dem Sturm
    // =====================================================================================

    private static void shift(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(72_000, 120, 72_200);
        List<long[]> forced = desert(level, o, DuneRuin.REACH + 2);
        SitePiece piece = build(level, o, DuneRuin.HALL, false);
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ModStructures.site(SiteKind.DUNE_RUIN));
        helper.assertTrue(structure != null, "Die Dünenruine fehlt unter den Bauwerken");
        level.getChunkAt(o).setStartForStructure(structure, new StructureStart(structure, ChunkPos.containing(o), 0, new PiecesContainer(List.of(piece))));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        List<String> problems = new ArrayList<>();
        try {
            player.snapTo(o.getX() + 40.5, o.getY(), o.getZ() + 0.5, 0.0f, 0.0f);
            if (DuneShift.ruinsNear(level).stream().noneMatch(p -> p.origin().equals(o))) {
                problems.add("die Ruine wird um den Spieler nicht gefunden");
            }
            // der Sturm legt sich: Die freie Ruine verschwindet unter einer Düne, beim nächsten Mal liegt sie wieder frei
            DuneShift.afterStorm(level, 1.0f, 1.0f);
            if (!DuneShift.covered(level, piece)) {
                problems.add("nach dem Sturm nicht zugedeckt");
            }
            DuneShift.afterStorm(level, 1.0f, 1.0f);
            if (DuneShift.covered(level, piece)) {
                problems.add("nach dem zweiten Sturm nicht frei");
            }
            // wer in der Ruine steht, über den weht keine Düne
            player.snapTo(o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, 0.0f, 0.0f);
            DuneShift.afterStorm(level, 1.0f, 1.0f);
            if (DuneShift.covered(level, piece)) {
                problems.add("die Düne wehte über einen Spieler");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
            level.getChunkAt(o).setStartForStructure(structure, StructureStart.INVALID_START);
            release(level, forced);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Verirrte Wesen
    // =====================================================================================

    private static <T extends Entity> T spawn(ServerLevel level, EntityType<T> type, BlockPos at) {
        T entity = type.create(level, EntitySpawnReason.COMMAND);
        entity.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(entity);
        // (beim Erscheinen tauscht die Mod manches Wesen gegen ein eigenes – mit derselben UUID)
        @SuppressWarnings("unchecked")
        T placed = (T) level.getEntity(entity.getUUID());
        return placed != null ? placed : entity;
    }

    private static void lost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(72_000, 120, 72_400);
        List<long[]> forced = desert(level, o, 14);
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:desert",
                o.getX() - 14, o.getY() - 6, o.getZ() - 14, o.getX() + 14, o.getY() + 10, o.getZ() + 14));
        Mob zombie = (Mob) spawn(level, EntityTypes.ZOMBIE, o);
        Mob golem = (Mob) spawn(level, EntityTypes.IRON_GOLEM, o.offset(0, 0, 4));
        LivingEntity far = (LivingEntity) spawn(level, EntityTypes.ARMOR_STAND, o.offset(12, 0, 0));
        LivingEntity near = (LivingEntity) spawn(level, EntityTypes.ARMOR_STAND, o.offset(4, 0, 0));
        List<String> problems = new ArrayList<>();
        float rain = level.getRainLevel(1.0f);
        try {
            zombie.setNoAi(true);
            golem.setNoAi(true);
            double range = zombie.getAttributeValue(Attributes.FOLLOW_RANGE);
            if (Sandstorm.at(level, o)) {
                problems.add("Sandsturm ohne Regen");
            }
            level.setRainLevel(1.0f);
            if (!Sandstorm.at(level, o)) {
                problems.add("kein Sandsturm in der Wüste, obwohl es regnet");
            }
            if (Sandstorm.at(level, o.offset(0, -8, 0))) {
                problems.add("Sandsturm tief unter der Erde");
            }
            zombie.setTarget(far);
            Sandstorm.lose(level, zombie, true);
            double blind = zombie.getAttributeValue(Attributes.FOLLOW_RANGE);
            if (Math.abs(blind - range * 0.25) > 0.01) {
                problems.add(String.format(Locale.ROOT, "Spürweite im Sturm %.1f statt %.1f", blind, range * 0.25));
            }
            if (zombie.getTarget() != null) {
                problems.add("das ferne Ziel ist nicht im Sand verschwunden");
            }
            zombie.setTarget(near);
            Sandstorm.lose(level, zombie, true);
            if (zombie.getTarget() != near) {
                problems.add("das nahe Ziel ging verloren");
            }
            double guard = golem.getAttributeValue(Attributes.FOLLOW_RANGE);
            Sandstorm.lose(level, golem, true);
            if (golem.getAttributeValue(Attributes.FOLLOW_RANGE) != guard) {
                problems.add("ein Golem (viel Leben) verirrt sich");
            }
            // der Sturm legt sich
            level.setRainLevel(0.0f);
            Sandstorm.lose(level, zombie, Sandstorm.at(level, zombie.blockPosition()));
            if (Math.abs(zombie.getAttributeValue(Attributes.FOLLOW_RANGE) - range) > 0.01) {
                problems.add("nach dem Sturm spürt der Zombie nicht wieder so weit wie vorher");
            }
        } finally {
            level.setRainLevel(rain);
            for (Entity e : List.of(zombie, golem, far, near)) {
                e.discard();
            }
            release(level, forced);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }
}
