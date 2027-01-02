package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Ghosts;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.world.ghost.GhostStories;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.GhostVillage;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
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
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das Geisterdorf (3.3.11): Das Dorf entsteht mit seinen fünf Geistern (jeder einmal, jeder mit seinem Platz), der Glocke, den Truhen
 * und dem Schild. Ein Geist ist bei Tag unsichtbar und nicht zu greifen; nachts zeigt er sich, erzählt dem, der herankommt, seine
 * Geschichte, und wer sie zu Ende gehört hat, hat ihn gehört. Läutet die Glocke, ehe jemand alle fünf gehört hat, bleiben sie; danach
 * nehmen sie Abschied und vergehen, und der Spieler bekommt den Erfolg „Ruhe in Frieden“.
 */
final class GhostGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VILLAGE =
            ModGameTests.TEST_FUNCTIONS.register("ghost_village", () -> GhostGameTests::village);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STORY =
            ModGameTests.TEST_FUNCTIONS.register("ghost_story", () -> GhostGameTests::story);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BELL =
            ModGameTests.TEST_FUNCTIONS.register("ghost_bell", () -> GhostGameTests::bell);

    private GhostGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(VILLAGE, STORY, BELL)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Eine Wiese fern der anderen Tests: Gras obenauf (y = origin.y - 1), darunter Erde, darüber Luft; die Chunks bleiben geladen. */
    private static List<long[]> meadow(ServerLevel level, BlockPos origin, int reach) {
        List<long[]> forced = new ArrayList<>();
        for (int cx = (origin.getX() - reach) >> 4; cx <= (origin.getX() + reach) >> 4; cx++) {
            for (int cz = (origin.getZ() - reach) >> 4; cz <= (origin.getZ() + reach) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -10; dy <= 16; dy++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), 2 | 16);
                }
            }
        }
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(origin).inflate(reach + 2, 20, reach + 2),
                e -> !(e instanceof ServerPlayer))) {
            entity.discard();
        }
        return forced;
    }

    private static void release(ServerLevel level, List<long[]> forced) {
        for (long[] c : forced) {
            level.setChunkForced((int) c[0], (int) c[1], false);
        }
    }

    private static <T extends BlockEntity> List<T> all(ServerLevel level, BoundingBox box, Class<T> type) {
        List<T> out = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (type.isInstance(be)) {
                out.add(type.cast(be));
            }
        }
        return out;
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = true;
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.setData(ModAttachments.GHOST_STORIES, 0);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static VillageGhost ghost(ServerLevel level, BlockPos home, int role, boolean night) {
        VillageGhost ghost = Ghosts.VILLAGE_GHOST.get().create(level, EntitySpawnReason.COMMAND);
        ghost.snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.0f, 0.0f);
        ghost.setup(role, home);
        ghost.forceNight(night);
        level.addFreshEntity(ghost);
        return ghost;
    }

    // =====================================================================================
    // Das Dorf
    // =====================================================================================

    private static void village(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(78_000, 120, 78_000);
        List<long[]> forced = meadow(level, o, 32);
        SitePiece piece = GhostVillage.piece(o, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(o), o);
        BoundingBox area = GhostVillage.area(piece);
        // (die Wesen eben geladener Chunks zeigen sich erst nach einer Weile)
        helper.runAfterDelay(40, () -> {
            List<String> problems = new ArrayList<>();
            List<VillageGhost> ghosts = level.getEntitiesOfClass(VillageGhost.class, AABB.of(area).inflate(4.0), Entity::isAlive);
            int roles = 0;
            for (VillageGhost ghost : ghosts) {
                roles |= 1 << ghost.role();
                if (ghost.home() == null) {
                    problems.add(VillageGhost.key(ghost.role()) + " ohne Platz");
                }
            }
            if (ghosts.size() != VillageGhost.ROLES || roles != GhostStories.ALL) {
                problems.add(ghosts.size() + " Geister, Rollen " + Integer.toBinaryString(roles));
            }
            if (!(level.getBlockState(o.offset(GhostVillage.BELL)).getBlock() instanceof BellBlock)) {
                problems.add("keine Glocke im Glockenstuhl");
            }
            int house = 0;
            int chapel = 0;
            for (RandomizableContainerBlockEntity container : all(level, area, RandomizableContainerBlockEntity.class)) {
                house += ModLootTables.SITE_GHOST_VILLAGE.equals(container.getLootTable()) ? 1 : 0;
                chapel += ModLootTables.SITE_GHOST_CHAPEL.equals(container.getLootTable()) ? 1 : 0;
            }
            if (house < 3 || chapel != 1) {
                problems.add("Beute: " + house + " in den Häusern, " + chapel + " in der Kapelle");
            }
            List<SignBlockEntity> signs = all(level, area, SignBlockEntity.class);
            if (signs.size() != 1 || !(signs.getFirst().getText(SignTextSlot.FRONT).getMessages(false).get(1).getContents()
                    instanceof TranslatableContents t && t.getKey().equals("sign.kingdomsatwar.ghost_village.1"))) {
                problems.add("kein Schild „Nebelgrund“");
            }
            for (VillageGhost ghost : ghosts) {
                ghost.discard();
            }
            release(level, forced);
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }

    // =====================================================================================
    // Bei Tag fort, nachts erzählt er
    // =====================================================================================

    private static void story(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        VillageGhost ghost = ghost(level, helper.absolutePos(new BlockPos(2, 1, 2)), VillageGhost.CHILD, false);
        ServerPlayer player = player(helper, helper.absoluteVec(new Vec3(2.5, 1, 4.5)));
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            helper.assertTrue(!ghost.shown() && ghost.isInvisible() && !ghost.isPickable() && !ghost.telling(),
                    "bei Tag ist der Geist zu sehen, zu greifen oder erzählt");
            ghost.forceNight(true);
        }).thenIdle(15).thenExecute(() -> {
            helper.assertTrue(ghost.shown() && !ghost.isInvisible(), "nachts zeigt sich der Geist nicht");
            helper.assertTrue(ghost.telling(), "der Geist erzählt nicht, obwohl einer herankam");
        }).thenIdle(VillageGhost.LINES * VillageGhost.LINE_TICKS + 10).thenExecute(() -> {
            int heard = GhostStories.heard(player);
            ghost.discard();
            leave(player);
            helper.assertTrue(!ghost.telling(), "der Geist erzählt noch");
            helper.assertTrue(heard == 1 << VillageGhost.CHILD, "die Geschichte des Kinds gilt nicht als gehört: " + Integer.toBinaryString(heard));
        }).thenSucceed();
    }

    // =====================================================================================
    // Die Glocke
    // =====================================================================================

    private static void bell(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // weit fort von den anderen Tests: Die Glocke ruft alle Geister in der Nähe (auch die eines anderen Tests)
        BlockPos o = new BlockPos(79_000, 120, 79_000);
        List<long[]> forced = meadow(level, o, 10);
        BlockPos bell = o.offset(0, 3, 0);
        level.setBlock(bell.above(), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
        level.setBlock(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                .setValue(BellBlock.FACING, Direction.NORTH), 3);
        List<VillageGhost> ghosts = new ArrayList<>();
        for (int role = 0; role < VillageGhost.ROLES; role++) {
            ghosts.add(ghost(level, o.offset(role - 2, 0, 4), role, true));
        }
        ServerPlayer player = player(helper, Vec3.atBottomCenterOf(o.offset(0, 0, -2)));
        BellBlock block = (BellBlock) Blocks.BELL;
        // (die Wesen eben geladener Chunks zeigen sich erst nach einer Weile – auf einem vollen Rechner auch einmal später)
        AABB around = new AABB(bell).inflate(12.0);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getEntitiesOfClass(VillageGhost.class, around).size() == VillageGhost.ROLES
                && !level.getEntitiesOfClass(ServerPlayer.class, around).isEmpty(), "die Geister sind noch nicht da")).thenIdle(20).thenExecute(() -> {
            // zu früh: Niemand hat alle gehört – die Geister bleiben
            helper.assertTrue(block.attemptToRing(player, level, bell, Direction.NORTH), "die Glocke läutet nicht");
            helper.assertTrue(ghosts.stream().allMatch(g -> g.isAlive() && g.farewellTicks() < 0), "die Geister gehen, obwohl niemand sie alle gehört hat");
            player.setData(ModAttachments.GHOST_STORIES, GhostStories.ALL);
        }).thenIdle(20).thenExecute(() -> {
            block.attemptToRing(player, level, bell, Direction.NORTH);
            helper.assertTrue(ghosts.stream().allMatch(g -> g.farewellTicks() >= 0), "die Geister nehmen keinen Abschied");
        }).thenIdle(VillageGhost.FAREWELL_TICKS + 10).thenExecute(() -> {
            boolean gone = ghosts.stream().noneMatch(Entity::isAlive);
            AdvancementHolder rest = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/ghost_rest"));
            boolean granted = rest != null && player.getAdvancements().getOrStartProgress(rest).isDone();
            ghosts.forEach(Entity::discard);
            leave(player);
            release(level, forced);
            helper.assertTrue(gone, "die Geister sind nicht vergangen");
            helper.assertTrue(granted, "kein Erfolg „Ruhe in Frieden“");
        }).thenSucceed();
    }
}
