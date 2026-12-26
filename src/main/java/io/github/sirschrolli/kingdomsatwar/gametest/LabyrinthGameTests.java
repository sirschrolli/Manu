package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import io.github.sirschrolli.kingdomsatwar.entity.boss.sky.FlightBan;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.LabyrinthWard;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das große Heckenlabyrinth (seit 3.2.1) und sein Bann: der Bau (Asterion auf seinem Lager, der Hort, die Truhen der Verirrten, vier
 * Plätze mit Statuen, die Löwen am Tor, Heckenbögen, ein langer Weg zur Arena) und was der Bann verwehrt (abbauen, bauen – außer
 * Fackeln –, Explosionen, Sprünge hinein, Schwingen darüber, das Gehen auf den Mauern).
 */
final class LabyrinthGameTests {
    /** Ein leerer Platz von 112 × 26 × 112 Blöcken (das große Labyrinth samt Rasen). */
    private static final Identifier MAZE = KingdomsAtWar.id("test_maze");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");
    private static final int SIZE = 112;
    private static final int HEIGHT = 26;

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GRAND =
            ModGameTests.TEST_FUNCTIONS.register("site_labyrinth", () -> LabyrinthGameTests::grand);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WARD =
            ModGameTests.TEST_FUNCTIONS.register("labyrinth_ward", () -> LabyrinthGameTests::ward);

    private LabyrinthGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(GRAND.getId(), new FunctionGameTestInstance(GRAND.key(),
                new TestData<>(environment, Level.OVERWORLD, MAZE, 900, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        event.registerTest(WARD.getId(), new FunctionGameTestInstance(WARD.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Der ganze Platz: unten Stein bis {@code top}, darüber Luft; alles Lebendige weg. */
    private static void rock(GameTestHelper helper, int size, int height, int top) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(size - 1, height - 1,
                size - 1)))) {
            level.setBlock(pos, pos.getY() - helper.absolutePos(BlockPos.ZERO).getY() <= top ? Blocks.STONE.defaultBlockState()
                    : Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        for (Entity e : level.getEntities((Entity) null, AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(-2, -2, -2)),
                helper.absolutePos(new BlockPos(size + 2, height + 2, size + 2))), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
    }

    private static BoundingBox area(GameTestHelper helper, int size, int height) {
        return BoundingBox.fromCorners(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(size - 1, height - 1, size - 1)));
    }

    private static void build(GameTestHelper helper, SitePiece piece, int size, int height) {
        ServerLevel level = helper.getLevel();
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), area(helper, size, height),
                ChunkPos.containing(piece.origin()), piece.origin());
    }

    private static int count(GameTestHelper helper, Predicate<BlockState> test) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(SIZE - 1, HEIGHT - 1,
                SIZE - 1)))) {
            if (test.test(helper.getLevel().getBlockState(pos))) {
                n++;
            }
        }
        return n;
    }

    private static int chests(GameTestHelper helper, ResourceKey<LootTable> table) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(SIZE - 1, HEIGHT - 1,
                SIZE - 1)))) {
            BlockEntity be = helper.getLevel().getBlockEntity(pos);
            if (be instanceof RandomizableContainer container && table.equals(container.getLootTable())) {
                n++;
            }
        }
        return n;
    }

    /** Kann man hier stehen (zwei Blöcke hoch nichts im Weg – Schädel und Spinnweben zählen nicht)? */
    private static boolean walkable(ServerLevel level, BlockPos pos) {
        for (BlockPos p : new BlockPos[] {pos, pos.above()}) {
            BlockState st = level.getBlockState(p);
            if (!st.getCollisionShape(level, p).isEmpty() && !st.is(Blocks.SKELETON_SKULL) && !st.is(Blocks.COBWEB)) {
                return false;
            }
        }
        return true;
    }

    // =====================================================================================
    // Der Bau
    // =====================================================================================

    /**
     * Das große Labyrinth: Asterion schläft auf seinem Lager, sein Hort dahinter, eine bis fünf Truhen der Verirrten, viel Hecke,
     * das Tor mit dem gehörnten Schädel und zwei Löwen davor, vier Plätze mit je einer Statue (alle blicken zur Arena), ein paar
     * Heckenbögen – und vom Tor führt ein Weg (zu Fuß, zwei Blöcke hoch frei) bis in die Arena, aber ein langer.
     */
    private static void grand(GameTestHelper helper) {
        rock(helper, SIZE, HEIGHT, 2);
        BlockPos o = helper.absolutePos(new BlockPos(SIZE / 2, 3, SIZE / 2));
        build(helper, SiteSamples.labyrinth(o), SIZE, HEIGHT);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        int h = SiteSamples.LABYRINTH_HALF;
        int top = SiteSamples.LABYRINTH_TOP;
        // Asterion: genau einer, schlafend, auf seinem Lager
        List<? extends Mob> bulls = level.getEntities(ModEntities.MINOTAUR.get(), AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(SIZE - 1, HEIGHT - 1, SIZE - 1))), Entity::isAlive);
        BlockPos bed = SiteSamples.labyrinthBed(o);
        if (bulls.size() != 1) {
            problems.add("Minotauren: " + bulls.size());
        } else if (!(bulls.getFirst() instanceof MiniBoss mini) || mini.isAwake()
                || bulls.getFirst().position().distanceToSqr(Vec3.atBottomCenterOf(bed)) > 4.0) {
            problems.add("Asterion schläft nicht auf seinem Lager (" + bulls.getFirst().blockPosition().toShortString() + ")");
        }
        if (chests(helper, ModLootTables.SITE_LABYRINTH) != 1) {
            problems.add("Truhen im Hort: " + chests(helper, ModLootTables.SITE_LABYRINTH));
        }
        int lost = chests(helper, ModLootTables.SITE_LABYRINTH_LOST);
        if (lost < 1 || lost > 5) {
            problems.add("Truhen der Verirrten: " + lost);
        }
        int hedge = count(helper, st -> st.getBlock() instanceof LeavesBlock && st.getValue(LeavesBlock.PERSISTENT));
        if (hedge < 1500) {
            problems.add("Hecke: " + hedge);
        }
        if (!level.getBlockState(o.offset(0, top + 1, h)).is(Blocks.SKELETON_SKULL) || !level.getBlockState(o.offset(-1, top + 1, h)).is(Blocks.END_ROD)
                || !level.getBlockState(o.offset(1, top + 1, h)).is(Blocks.END_ROD)) {
            problems.add("kein gehörnter Schädel über dem Tor");
        }
        // die Statuen: zwei Löwen vor dem Tor, je eine auf den vier Plätzen – jede auf ihrem Sockel, die Plätze blicken zur Arena
        int statues = count(helper, st -> st.getBlock() instanceof TallDecorBlock && st.getValue(TallDecorBlock.HALF) == DoubleBlockHalf.LOWER);
        if (statues != 6) {
            problems.add("Statuen: " + statues + " statt 6");
        }
        for (int x : new int[] {-4, 4}) {
            if (!(level.getBlockState(o.offset(x, 1, h + 2)).getBlock() instanceof TallDecorBlock)) {
                problems.add("kein Löwe vor dem Tor bei x=" + x);
            }
        }
        for (BlockPos plaza : SiteSamples.labyrinthPlazas(0x1AB7L)) {
            BlockPos at = o.offset(plaza);
            BlockState statue = level.getBlockState(at.above());
            if (!(statue.getBlock() instanceof TallDecorBlock)) {
                problems.add("keine Statue auf dem Platz bei " + plaza.toShortString());
                continue;
            }
            net.minecraft.core.Direction look = statue.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
            if (look.getStepX() * -plaza.getX() + look.getStepZ() * -plaza.getZ() <= 0) {
                problems.add("die Statue bei " + plaza.toShortString() + " blickt nicht zur Arena");
            }
        }
        // Heckenbögen: Hecke über einem Gang, der darunter drei Blöcke hoch frei ist
        int arches = 0;
        for (int x = -h + 1; x < h; x++) {
            for (int z = -h + 1; z < h; z++) {
                BlockPos p = o.offset(x, 0, z);
                if (level.getBlockState(p.above(top - 2)).getBlock() instanceof LeavesBlock && level.getBlockState(p).isAir()
                        && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir()) {
                    arches++;
                }
            }
        }
        if (arches < 6) {
            problems.add("Heckenbögen: " + arches + " Blöcke");
        }
        // zu Fuß vom Tor in die Arena: Breitensuche über die Gänge
        int a = SiteSamples.LABYRINTH_ARENA;
        boolean[][] seen = new boolean[2 * h + 3][2 * h + 3];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] {0, h + 1, 0});
        seen[h + 1][2 * h + 2] = true;
        int path = -1;
        while (!queue.isEmpty() && path < 0) {
            int[] c = queue.poll();
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0];
                int z = c[1] + d[1];
                if (Math.abs(x) > h + 1 || Math.abs(z) > h + 1 || seen[x + h + 1][z + h + 1] || !walkable(level, o.offset(x, 0, z))) {
                    continue;
                }
                seen[x + h + 1][z + h + 1] = true;
                if (Math.abs(x) <= a && Math.abs(z) <= a) {
                    path = c[2] + 1;
                    break;
                }
                queue.add(new int[] {x, z, c[2] + 1});
            }
        }
        // geradeaus wären es 25 Schritte – im großen Irrgarten muss der kürzeste Weg weit länger sein
        if (path < 0) {
            problems.add("vom Tor führt kein Weg in die Arena");
        } else if (path < 90) {
            problems.add("der Weg in die Arena ist nur " + path + " Schritte lang – ist es überhaupt ein Irrgarten?");
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        // Asterion kommt in seiner Arena zu einem Ritter und trifft ihn
        Mob bull = bulls.getFirst();
        RealmLordGameTests.duel(helper, bull, bed.offset(0, 0, -6), 2, helper::succeed);
    }

    // =====================================================================================
    // Der Bann
    // =====================================================================================

    /**
     * Der Bann (an einem alten Labyrinth, es passt auf den kleinen Platz – der Bann gilt für alle): Die Mauer lässt sich nicht
     * abbauen, eine Fackel schon (und wieder aufheben); bauen geht nur draußen; eine Explosion an der Mauer lässt sie stehen; Sprünge
     * tragen nicht hinein; wer darüber gleitet, verliert die Schwingen und sinkt sanft; wer auf der Mauer steht, landet im Gang.
     */
    private static void ward(GameTestHelper helper) {
        rock(helper, 48, 30, 2);
        BlockPos o = helper.absolutePos(new BlockPos(24, 3, 24));
        SitePiece piece = SiteSamples.classicLabyrinth(o);
        build(helper, piece, 48, 30);
        ServerLevel level = helper.getLevel();
        for (Mob bull : level.getEntities(ModEntities.MINOTAUR.get(), AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(47, 29, 47))), Entity::isAlive)) {
            bull.discard();
        }
        LabyrinthWard.Maze maze = LabyrinthWard.manual(piece);
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-labyrinth", new EmbeddedChannel[1], 0);
        try {
            int h = SiteSamples.CLASSIC_LABYRINTH_HALF;
            int top = SiteSamples.CLASSIC_LABYRINTH_TOP;
            List<String> problems = new ArrayList<>();
            // die Außenmauer im Osten, nahe der Südostecke (zwischen zwei Pfosten)
            BlockPos wall = o.offset(h, 1, h - 2);
            BlockState stone = level.getBlockState(wall);
            helper.assertTrue(!stone.isAir(), "keine Mauer bei " + wall.toShortString());
            player.teleportTo(level, wall.getX() - 1.5, o.getY(), wall.getZ() + 0.5, Set.of(), 90.0f, 0.0f, true);
            if (player.gameMode.destroyBlock(wall) || level.getBlockState(wall).isAir()) {
                problems.add("die Mauer ließ sich abbauen");
            }
            // eine Fackel: setzen ja, wieder aufheben ja; anderes setzen nein – draußen schon
            BlockPos cell = o.offset(h - 2, 0, h - 2);
            if (!LabyrinthWard.mayPlace(player, cell, Blocks.TORCH.defaultBlockState())) {
                problems.add("keine Fackel im Labyrinth");
            }
            if (LabyrinthWard.mayPlace(player, cell, Blocks.COBBLESTONE.defaultBlockState())) {
                problems.add("im Labyrinth lässt sich bauen");
            }
            if (!LabyrinthWard.mayPlace(player, o.offset(h + LabyrinthWard.MARGIN + 2, 0, 0), Blocks.COBBLESTONE.defaultBlockState())) {
                problems.add("draußen lässt sich nicht bauen");
            }
            level.setBlock(cell, Blocks.TORCH.defaultBlockState(), 3);
            if (!player.gameMode.destroyBlock(cell) || !level.getBlockState(cell).isAir()) {
                problems.add("die Fackel ließ sich nicht wieder aufheben");
            }
            // eine Explosion an der Mauer: sie steht noch
            Predicate<BlockState> wallish = st -> st.is(Blocks.STONE_BRICKS) || st.is(Blocks.MOSSY_STONE_BRICKS) || st.is(Blocks.CRACKED_STONE_BRICKS)
                    || st.getBlock() instanceof LeavesBlock;
            int before = 0;
            for (BlockPos p : BlockPos.betweenClosed(wall.offset(-4, -2, -4), wall.offset(0, 4, 2))) {
                if (wallish.test(level.getBlockState(p))) {
                    before++;
                }
            }
            level.explode(null, wall.getX() - 1.5, wall.getY() + 0.5, wall.getZ() + 0.5, 3.0f, Level.ExplosionInteraction.TNT);
            int after = 0;
            for (BlockPos p : BlockPos.betweenClosed(wall.offset(-4, -2, -4), wall.offset(0, 4, 2))) {
                if (wallish.test(level.getBlockState(p))) {
                    after++;
                }
            }
            if (after < before) {
                problems.add("die Explosion riss " + (before - after) + " Blöcke aus der Mauer");
            }
            // Enderperlen und Chorusfrüchte: nicht hinein
            if (LabyrinthWard.mayLeap(level, Vec3.atBottomCenterOf(o))) {
                problems.add("eine Enderperle trägt in die Arena");
            }
            if (!LabyrinthWard.mayLeap(level, Vec3.atBottomCenterOf(o.offset(0, 0, h + LabyrinthWard.MARGIN + 3)))) {
                problems.add("vor dem Labyrinth trägt keine Enderperle");
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));

            // Schwingen: wer über dem Labyrinth gleitet, verliert sie und sinkt sanft
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            player.teleportTo(level, o.getX() + 0.5, o.getY() + 30, o.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
            player.startFallFlying();
            helper.assertTrue(player.isFallFlying(), "Der Test-Spieler gleitet nicht");
            LabyrinthWard.tick(player, maze);
            helper.assertFalse(player.isFallFlying(), "Über dem Labyrinth gleitet der Spieler weiter");
            helper.assertTrue(player.hasEffect(ModEffects.FLIGHT_BAN), "Über dem Labyrinth kein Flugbann");
            helper.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "Wer die Schwingen verliert, sinkt nicht sanft");
            FlightBan.lift(player);
            player.removeEffect(MobEffects.SLOW_FALLING);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);

            // auf der Mauer: die Hecke setzt ihn in den Gang darunter
            player.teleportTo(level, wall.getX() + 0.5, o.getY() + top, wall.getZ() + 0.5, Set.of(), 0.0f, 0.0f, true);
            player.setOnGround(true);
            LabyrinthWard.tick(player, maze);
            helper.assertTrue(Math.abs(player.getY() - o.getY()) < 0.01, "Wer auf der Mauer steht, bleibt oben (y " + player.getY() + ")");
            helper.assertTrue(level.noCollision(player), "Die Hecke setzte ihn in einen Block bei " + player.blockPosition().toShortString());
            helper.assertTrue(maze.footprint(player.getX(), player.getZ()), "Die Hecke setzte ihn aus dem Labyrinth");
        } finally {
            LabyrinthWard.forgetManual();
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
