package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Volcanic;
import io.github.sirschrolli.kingdomsatwar.volcano.FreshAshBlock;
import io.github.sirschrolli.kingdomsatwar.volcano.LavaBombEntity;
import io.github.sirschrolli.kingdomsatwar.volcano.Volcanoes;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Volcano;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Vulkanausbruchs (3.7.1): wann ein Vulkan ausbricht (nicht vor dem zweiten Tag, etwa jeden fünften Tag, ganz innerhalb eines
 * Tages), der Aufschlag einer Lavabombe (natürlicher Boden glüht, Gebautes und Wasser nicht, Feuer nur auf kahlem Gestein), die frische
 * Asche (sie blüht auf Erde und verbrannter Erde, verweht auf Sand, fällt ohne Halt) und die Vulkanasche als Dünger – und der Vulkan
 * selbst: gebaut, mit Lavasee, der nicht ausläuft, und ein Ausbruch mit Bomben, Asche und dem Erfolg für den Zeugen.
 */
final class VolcanoGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCHEDULE =
            ModGameTests.TEST_FUNCTIONS.register("volcano_schedule", () -> VolcanoGameTests::schedule);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOMB =
            ModGameTests.TEST_FUNCTIONS.register("volcano_bomb", () -> VolcanoGameTests::bomb);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ASH =
            ModGameTests.TEST_FUNCTIONS.register("volcano_ash", () -> VolcanoGameTests::ash);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE =
            ModGameTests.TEST_FUNCTIONS.register("volcano_site", () -> VolcanoGameTests::site);

    private VolcanoGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SCHEDULE, BOMB, ASH)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        event.registerTest(SITE.getId(), new FunctionGameTestInstance(SITE.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, 1200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================

    /** Ein Steinboden (y = 0), darüber eine Schicht {@code ground} (y = 1) und Luft. */
    private static void floor(GameTestHelper helper, net.minecraft.world.level.block.Block ground) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                helper.setBlock(x, 1, z, ground);
                for (int y = 2; y < 6; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    private static int fires(GameTestHelper helper) {
        int fires = 0;
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                for (int y = 1; y < 5; y++) {
                    if (helper.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof BaseFireBlock) {
                        fires++;
                    }
                }
            }
        }
        return fires;
    }

    private static boolean glowing(BlockState state) {
        return state.is(Blocks.MAGMA_BLOCK) || state.is(ModBlocks.GLOWING_VOLCANIC_ROCK.get());
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    // =====================================================================================

    /** Nicht vor dem zweiten Tag, etwa jeden fünften Tag, ganz innerhalb eines Tages; der Lauf nach der Uhr und auf Befehl. */
    private static void schedule(GameTestHelper helper) {
        int days = 0;
        int eruptions = 0;
        for (long seed = 0; seed < 40; seed++) {
            long s = seed * 0x9E3779B97F4A7C15L + 5L;
            BlockPos crater = new BlockPos((int) (seed * 997L), 90, (int) (seed * -1337L));
            for (long day = 0; day < 1000; day++) {
                long start = Volcanoes.start(s, crater, day);
                if (day < Volcanoes.FIRST_DAY) {
                    helper.assertTrue(start < 0, "Ausbruch an Tag " + day);
                    continue;
                }
                days++;
                if (start >= 0) {
                    eruptions++;
                    helper.assertTrue(start >= 1000L && start + Volcanoes.DURATION <= 24000L, "Ausbruch über das Tagesende: " + start);
                }
            }
        }
        float share = eruptions / (float) days;
        helper.assertTrue(share > 0.16f && share < 0.24f, "Anteil der Tage mit Ausbruch: " + share);
        // der Lauf nach der Uhr
        ServerLevel level = helper.getLevel();
        BlockPos crater = new BlockPos(5_000, 100, -5_000);
        long day = Volcanoes.FIRST_DAY;
        while (Volcanoes.start(level.getSeed(), crater, day) < 0) {
            day++;
        }
        long start = Volcanoes.start(level.getSeed(), crater, day);
        try {
            Volcanoes.testClock = day * 24000L + start - 1L;
            helper.assertValueEqual(Volcanoes.phase(level, crater), -1, "Schritt kurz vor dem Ausbruch");
            Volcanoes.testClock = day * 24000L + start;
            helper.assertValueEqual(Volcanoes.phase(level, crater), 0, "Schritt zu Beginn");
            Volcanoes.testClock = day * 24000L + start + 500L;
            helper.assertValueEqual(Volcanoes.phase(level, crater), 500, "Schritt nach 500 Takten");
            Volcanoes.testClock = day * 24000L + start + Volcanoes.DURATION;
            helper.assertValueEqual(Volcanoes.phase(level, crater), -1, "Schritt nach dem Ausbruch");
            // auf Befehl: sofort, mitten in einem ruhigen Tag
            Volcanoes.force(level, crater);
            helper.assertValueEqual(Volcanoes.phase(level, crater), 0, "Schritt eines herbeigerufenen Ausbruchs");
            helper.assertTrue(Volcanoes.known().contains(crater), "der herbeigerufene Krater ist nicht bekannt");
        } finally {
            Volcanoes.reset();
        }
        helper.succeed();
    }

    /** Der Aufschlag: natürlicher Boden glüht, Gebautes und Wasser nicht; kein Feuer im Gras; der Flug endet am Ziel. */
    private static void bomb(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos target = new BlockPos(4, 2, 4);
        // auf Gras: der Boden glüht, aber nichts brennt (sonst stünde die Savanne in Flammen)
        floor(helper, Blocks.GRASS_BLOCK);
        LavaBombEntity.land(level, helper.absolutePos(target), null);
        helper.assertTrue(glowing(helper.getBlockState(target.below())), "Gras glüht nicht: " + helper.getBlockState(target.below()));
        helper.assertValueEqual(fires(helper), 0, "Feuer im Gras");
        // auf Brettern (gebaut): bleibt
        helper.setBlock(target.below(), Blocks.OAK_PLANKS);
        LavaBombEntity.land(level, helper.absolutePos(target), null);
        helper.assertTrue(helper.getBlockState(target.below()).is(Blocks.OAK_PLANKS), "Bretter verändert");
        helper.assertValueEqual(fires(helper), 0, "Feuer an den Brettern");
        // ins Wasser: zischt nur
        helper.setBlock(target.below(), Blocks.WATER);
        LavaBombEntity.land(level, helper.absolutePos(target), null);
        helper.assertTrue(helper.getBlockState(target.below()).getFluidState().is(Fluids.WATER), "Wasser verändert");
        helper.assertValueEqual(fires(helper), 0, "Feuer am Wasser");
        // auf Asche: glüht
        floor(helper, ModBlocks.ASH_BLOCK.get());
        LavaBombEntity.land(level, helper.absolutePos(target), null);
        helper.assertTrue(glowing(helper.getBlockState(target.below())), "Asche glüht nicht");
        // der Flug: im Bogen von oben her, nach der Flugzeit am Ziel – dann ist sie fort
        floor(helper, ModBlocks.ASH_BLOCK.get());
        BlockPos aim = new BlockPos(4, 2, 6);
        LavaBombEntity flying = LavaBombEntity.thrown(level, helper.absoluteVec(new Vec3(4.5, 4.0, 1.5)), helper.absolutePos(aim), 12, 1.0f);
        level.addFreshEntity(flying);
        helper.runAfterDelay(6, () -> helper.assertTrue(flying.isAlive() && flying.getY() > helper.absolutePos(aim).getY(),
                "die Bombe ist nicht mehr in der Luft"));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!flying.isAlive(), "die Bombe fliegt noch");
            helper.assertTrue(glowing(helper.getBlockState(aim.below())), "kein Aufschlag am Ziel: " + helper.getBlockState(aim.below()));
            // das Feuer auf der Asche aus
            for (int x = 0; x < 9; x++) {
                for (int z = 0; z < 9; z++) {
                    for (int y = 1; y < 5; y++) {
                        if (helper.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof BaseFireBlock) {
                            helper.setBlock(x, y, z, Blocks.AIR);
                        }
                    }
                }
            }
            helper.succeed();
        });
    }

    /**
     * Die frische Asche liegt ein paar Zufallstakte, dann blüht das Land: Erde und verbrannte Erde werden Gras, darauf wachsen Halme und
     * Blumen; auf Sand verweht sie nur. Ohne Halt fällt sie. Vulkanasche düngt wie Knochenmehl.
     */
    private static void ash(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper, Blocks.STONE);
        BlockState fresh = Volcanic.FRESH_ASH.get().defaultBlockState();
        for (int x = 0; x < 9; x++) {
            helper.setBlock(x, 1, 0, Blocks.DIRT);
            helper.setBlock(x, 2, 0, fresh);
            helper.setBlock(x, 1, 2, ModBlocks.CINDER_SOIL.get());
            helper.setBlock(x, 2, 2, fresh);
            helper.setBlock(x, 1, 4, Blocks.SAND);
            helper.setBlock(x, 2, 4, fresh);
        }
        RandomSource random = RandomSource.create(42L);
        // Reihe 1: mit Zufallstakten (drei lässt sie liegen, der vierte lässt sie einsinken)
        for (int tick = 0; tick < 3; tick++) {
            for (int x = 0; x < 9; x++) {
                BlockPos pos = helper.absolutePos(new BlockPos(x, 2, 0));
                level.getBlockState(pos).randomTick(level, pos, random);
            }
        }
        for (int x = 0; x < 9; x++) {
            BlockState state = helper.getBlockState(new BlockPos(x, 2, 0));
            helper.assertTrue(state.is(Volcanic.FRESH_ASH.get()) && state.getValue(FreshAshBlock.AGE) == 3,
                    "Asche nach drei Takten: " + state);
            BlockPos pos = helper.absolutePos(new BlockPos(x, 2, 0));
            level.getBlockState(pos).randomTick(level, pos, random);
        }
        // Reihen 2 und 3: gleich einsinken lassen
        for (int x = 0; x < 9; x++) {
            FreshAshBlock.bloom(level, helper.absolutePos(new BlockPos(x, 2, 2)), random);
            FreshAshBlock.bloom(level, helper.absolutePos(new BlockPos(x, 2, 4)), random);
        }
        int plants = 0;
        for (int z : new int[] {0, 2}) {
            for (int x = 0; x < 9; x++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.GRASS_BLOCK),
                        "kein Gras bei " + x + "/" + z + ": " + helper.getBlockState(new BlockPos(x, 1, z)));
                BlockState above = helper.getBlockState(new BlockPos(x, 2, z));
                helper.assertTrue(!above.is(Volcanic.FRESH_ASH.get()), "die Asche liegt noch bei " + x + "/" + z);
                if (above.is(Blocks.SHORT_GRASS) || above.is(Blocks.FERN) || above.is(BlockTags.SMALL_FLOWERS)) {
                    plants++;
                }
            }
        }
        helper.assertTrue(plants >= 8, "zu wenig gewachsen: " + plants + " von 18");
        for (int x = 0; x < 9; x++) {
            helper.assertTrue(helper.getBlockState(new BlockPos(x, 1, 4)).is(Blocks.SAND), "Sand verändert");
            helper.assertTrue(helper.getBlockState(new BlockPos(x, 2, 4)).isAir(), "auf dem Sand wächst etwas");
        }
        // ohne Halt fällt sie
        helper.setBlock(0, 1, 8, Blocks.STONE);
        helper.setBlock(0, 2, 8, fresh);
        helper.setBlock(0, 1, 8, Blocks.AIR);
        helper.assertTrue(helper.getBlockState(new BlockPos(0, 2, 8)).isAir(), "Asche schwebt ohne Halt");
        // Vulkanasche als Dünger
        helper.setBlock(4, 1, 6, Blocks.FARMLAND);
        helper.setBlock(4, 2, 6, Blocks.WHEAT);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Volcanic.VOLCANIC_ASH.get(), 4));
        BlockPos crop = helper.absolutePos(new BlockPos(4, 2, 6));
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(crop), Direction.UP, crop, false)));
        BlockState wheat = helper.getBlockState(new BlockPos(4, 2, 6));
        helper.assertTrue(wheat.is(Blocks.WHEAT) && wheat.getValue(CropBlock.AGE) > 0, "das Korn wächst nicht: " + wheat);
        helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "Vulkanasche nach dem Düngen");
        helper.succeed();
    }

    /**
     * Der Vulkan, fern der anderen Tests auf einer Wiese gebaut: ein Lavasee im Krater, der nicht ausläuft, hoch darüber der Rand, Schlote;
     * dann ein Ausbruch mit einem Zeugen am Fuß – Bomben fliegen, Asche fällt, am Ende der Erfolg.
     */
    private static void site(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(-88_000, 120, 88_000);
        int reach = 48;
        List<long[]> forced = new ArrayList<>();
        for (int cx = (o.getX() - reach - 8) >> 4; cx <= (o.getX() + reach + 8) >> 4; cx++) {
            for (int cz = (o.getZ() - reach - 8) >> 4; cz <= (o.getZ() + reach + 8) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        // eine Wiese: Erde unter Gras, darüber Luft
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -3; dy <= 3; dy++) {
                    pos.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), 2 | 16);
                }
            }
        }
        SitePiece piece = Volcano.piece(o, 5L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(o), o);
        BlockPos crater = Volcano.crater(piece);
        List<String> problems = new ArrayList<>();
        if (!level.getFluidState(crater).isSourceOfType(Fluids.LAVA)) {
            problems.add("kein Lavasee im Krater bei " + crater + " (" + level.getBlockState(crater) + ")");
        }
        // der Rand: ringsum gut über dem See
        for (int k = 0; k < 8; k++) {
            double angle = k * Math.PI / 4.0;
            int x = crater.getX() + (int) Math.round(Math.cos(angle) * Volcano.RIM);
            int z = crater.getZ() + (int) Math.round(Math.sin(angle) * Volcano.RIM);
            int top = crater.getY() + 12;
            while (top > crater.getY() - 4 && level.getBlockState(new BlockPos(x, top, z)).isAir()) {
                top--;
            }
            if (top < crater.getY() + 2) {
                problems.add("der Kraterrand ist bei " + x + "/" + z + " zu niedrig (" + top + ")");
            }
        }
        int vents = 0;
        BoundingBox area = Volcano.area(piece);
        for (BlockPos p : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
            if (level.getBlockState(p).is(ModBlocks.EMBER_VENT.get())) {
                vents++;
            }
        }
        if (vents < 2) {
            problems.add(vents + " Schlote");
        }
        // (eben erst geladenes Land zeigt seine Wesen auf einem langsamen Rechner noch nicht: Dann fände man keine einzige Bombe)
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(ModGameTests.awaitLoading(level.isPositionEntityTicking(crater)), "Das Land um den Krater ist noch nicht so weit"))
                .thenExecute(() -> eruption(helper, level, o, reach, crater, area, forced, problems));
    }

    /** Der zweite Teil von {@link #site}: der Ausbruch, was danach übrig ist, und das Aufräumen. */
    private static void eruption(GameTestHelper helper, ServerLevel level, BlockPos o, int reach, BlockPos crater, BoundingBox area, List<long[]> forced, List<String> problems) {
        // der Zeuge am Fuß (unverwundbar – eine Bombe trifft ihn vielleicht)
        ServerPlayer witness = helper.makeMockServerPlayerInLevel();
        witness.setPermanentlyInvulnerable(true);
        witness.teleportTo(level, o.getX() + 0.5, o.getY() + 1.0, o.getZ() - 45.5, java.util.Set.of(), 0.0f, 0.0f, true);
        List<Entity> before = level.getEntitiesOfClass(Entity.class, new AABB(o).inflate(reach + 8, 80, reach + 8), e -> true);
        try {
            Volcanoes.erupt(level, crater, 0);
            for (int phase = Volcanoes.RUMBLE; phase < Volcanoes.RUMBLE + 200; phase += 2) {
                Volcanoes.erupt(level, crater, phase);
            }
        } catch (RuntimeException e) {
            problems.add("Fehler im Ausbruch: " + e);
        }
        List<LavaBombEntity> bombs = level.getEntitiesOfClass(LavaBombEntity.class, new AABB(o).inflate(reach + 8, 80, reach + 8), Entity::isAlive);
        if (bombs.size() < 10) {
            problems.add(bombs.size() + " Lavabomben in der Luft");
        }
        int ash = 0;
        for (BlockPos p : BlockPos.betweenClosed(o.getX() - reach, o.getY() - 2, o.getZ() - reach, o.getX() + reach, o.getY() + Volcano.FLOOR + 10,
                o.getZ() + reach)) {
            if (level.getBlockState(p).is(Volcanic.FRESH_ASH.get())) {
                ash++;
            }
        }
        if (ash < 10) {
            problems.add(ash + " Flecken frischer Asche");
        }
        Volcanoes.erupt(level, crater, Volcanoes.DURATION - 2);
        if (!done(witness, "adventure/eruption")) {
            problems.add("der Zeuge hat den Erfolg nicht");
        }
        // die Bomben landen (die längsten fliegen gut drei Sekunden)
        helper.runAfterDelay(100, () -> {
            try {
                List<LavaBombEntity> left = level.getEntitiesOfClass(LavaBombEntity.class, new AABB(o).inflate(reach + 8, 80, reach + 8),
                        Entity::isAlive);
                if (!left.isEmpty()) {
                    problems.add(left.size() + " Bomben fliegen noch");
                }
                // der See ist nicht ausgelaufen
                for (BlockPos p : BlockPos.betweenClosed(area.minX(), crater.getY() - 3, area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                    int dx = p.getX() - crater.getX();
                    int dz = p.getZ() - crater.getZ();
                    if (dx * dx + dz * dz > 8 * 8 && level.getFluidState(p).is(net.minecraft.tags.FluidTags.LAVA)) {
                        problems.add("Lava außerhalb des Kraters bei " + p.immutable());
                        break;
                    }
                }
            } finally {
                leave(witness);
                for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(o).inflate(reach + 8, 80, reach + 8), e -> !(e instanceof Player))) {
                    if (!before.contains(e)) {
                        e.discard();
                    }
                }
                for (long[] c : forced) {
                    level.setChunkForced((int) c[0], (int) c[1], false);
                }
                Volcanoes.reset();
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }
}
