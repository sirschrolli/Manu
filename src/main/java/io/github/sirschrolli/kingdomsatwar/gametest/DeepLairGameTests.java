package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Hallen der Tiefe (seit 1.15): Jedes der vier Bauwerke steht vollständig da – mit seinem schlafenden Mini-Boss an
 * seinem Platz, seinen Spawnern, Truhen und seinen Kennzeichen (Thron und Wendeltreppe der Gruft, Eiersäcke und Netze der
 * Brutgrotte, Esse, Schatzkammertür und Stollen der Zwergenhalle, Feuerstelle, Lager und Hort der Trollhöhle).
 */
final class DeepLairGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRYPT =
            ModGameTests.TEST_FUNCTIONS.register("site_crypt", () -> DeepLairGameTests::crypt);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BROOD_GROTTO =
            ModGameTests.TEST_FUNCTIONS.register("site_brood_grotto", () -> DeepLairGameTests::broodGrotto);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DWARF_HALL =
            ModGameTests.TEST_FUNCTIONS.register("site_dwarf_hall", () -> DeepLairGameTests::dwarfHall);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TROLL_DEN =
            ModGameTests.TEST_FUNCTIONS.register("site_troll_den", () -> DeepLairGameTests::trollDen);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LABYRINTH =
            ModGameTests.TEST_FUNCTIONS.register("site_labyrinth_classic", () -> DeepLairGameTests::labyrinth);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MINOTAUR_STUN =
            ModGameTests.TEST_FUNCTIONS.register("minotaur_wall_stun", () -> DeepLairGameTests::minotaurStun);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEEP_DUNGEON =
            ModGameTests.TEST_FUNCTIONS.register("site_deep_dungeon", () -> DeepLairGameTests::deepDungeon);

    private DeepLairGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(CRYPT, BROOD_GROTTO, DWARF_HALL, TROLL_DEN, LABYRINTH, MINOTAUR_STUN, DEEP_DUNGEON)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 800, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Der ganze Testbereich voller Stein (in den Fels werden die Bauwerke gehauen); alles Lebendige weg. */
    private static void rock(GameTestHelper helper, int top) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(47, 29, 47)))) {
            level.setBlock(pos, pos.getY() - helper.absolutePos(BlockPos.ZERO).getY() <= top ? Blocks.STONE.defaultBlockState()
                    : Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        for (Entity e : level.getEntities((Entity) null, AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(-2, -2, -2)),
                helper.absolutePos(new BlockPos(50, 32, 50))), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
    }

    private static BoundingBox area(GameTestHelper helper) {
        return BoundingBox.fromCorners(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(47, 29, 47)));
    }

    private static void build(GameTestHelper helper, SitePiece piece) {
        ServerLevel level = helper.getLevel();
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), area(helper),
                ChunkPos.containing(piece.origin()), piece.origin());
    }

    private static int count(GameTestHelper helper, Predicate<BlockState> test) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(47, 29, 47)))) {
            if (test.test(helper.getLevel().getBlockState(pos))) {
                n++;
            }
        }
        return n;
    }

    /** Truhen (und Fässer) mit genau dieser Beute-Tabelle. */
    private static int chests(GameTestHelper helper, ResourceKey<LootTable> table) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(47, 29, 47)))) {
            BlockEntity be = helper.getLevel().getBlockEntity(pos);
            if (be instanceof RandomizableContainer container && table.equals(container.getLootTable())) {
                n++;
            }
        }
        return n;
    }

    private static int spawners(GameTestHelper helper, EntityType<?> type) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(47, 29, 47)))) {
            if (helper.getLevel().getBlockEntity(pos) instanceof SpawnerBlockEntity spawner
                    && spawner.getSpawner().getOrCreateDisplayEntity(helper.getLevel(), pos) != null
                    && spawner.getSpawner().getOrCreateDisplayEntity(helper.getLevel(), pos).getType() == type) {
                n++;
            }
        }
        return n;
    }

    /** Der Mini-Boss: genau einer, schlafend, nahe an seinem Platz (und dieser ist sein Heimplatz). */
    private static void boss(GameTestHelper helper, List<String> problems, EntityType<? extends Mob> type, BlockPos place) {
        List<? extends Mob> found = helper.getLevel().getEntities(type, AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(47, 29, 47))), Entity::isAlive);
        if (found.size() != 1) {
            problems.add(type.getDescription().getString() + ": " + found.size() + " statt einem");
            return;
        }
        Mob boss = found.getFirst();
        if (!(boss instanceof MiniBoss mini) || mini.isAwake()) {
            problems.add(type.getDescription().getString() + " schläft nicht");
        } else if (mini.miniBoss().home() == null || mini.miniBoss().home().distSqr(place) > 2) {
            problems.add(type.getDescription().getString() + ": Heimplatz " + mini.miniBoss().home() + " statt " + place);
        }
        if (boss.position().distanceToSqr(place.getX() + 0.5, place.getY(), place.getZ() + 0.5) > 4.0) {
            problems.add(type.getDescription().getString() + " steht bei " + boss.blockPosition() + " statt " + place);
        }
    }

    /**
     * Der Kampf daheim (seit 2.0): Der Mini-Boss steht frei (in keinem Block), ein Ritter stört ihn – nahe {@code want} oder,
     * ohne Angabe, fünf bis sieben Blöcke von ihm entfernt –, und er kommt durch sein Lager zu ihm und trifft ihn.
     */
    private static void fightAtHome(GameTestHelper helper, EntityType<? extends Mob> type, @org.jspecify.annotations.Nullable BlockPos want) {
        ServerLevel level = helper.getLevel();
        List<? extends Mob> found = level.getEntities(type, AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO),
                helper.absolutePos(new BlockPos(47, 29, 47))), Entity::isAlive);
        Mob boss = found.getFirst();
        helper.assertTrue(level.noCollision(boss, boss.getBoundingBox().deflate(0.02)), boss.getName().getString() + " steckt in einem Block bei "
                + boss.blockPosition().toShortString());
        BlockPos place = want;
        if (place == null) {
            // fünf bis sieben Blöcke weit, wo er stehen kann – nach allen Seiten probiert
            BlockPos home = boss.blockPosition();
            outer:
            for (int d = 6; d >= 4; d--) {
                for (int[] dir : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                    for (int dy : new int[] {0, -1, 1, -2, 2, -3, 3}) {
                        BlockPos pos = home.offset(dir[0] * d, dy, dir[1] * d);
                        if (!level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                                && level.noCollision(ModEntities.SOLDIERS.get(io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.KNIGHT).get()
                                        .getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) {
                            place = pos;
                            break outer;
                        }
                    }
                }
            }
            helper.assertTrue(place != null, boss.getName().getString() + ": kein Platz für einen Gegner in seinem Lager");
        }
        RealmLordGameTests.duel(helper, boss, place, 2, helper::succeed);
    }

    // =====================================================================================

    /**
     * Die Gruft: der Gruftkönig auf seinem Thron, zwei Spawner der Gerippe in den Beinhäusern, zwei Truhen dort und zwei im Hort,
     * die Wendeltreppe hinauf zum Mausoleum (die letzte Stufe bündig mit seinem Boden), Seelenlaternen und Sarkophage.
     */
    private static void crypt(GameTestHelper helper) {
        rock(helper, 18);
        BlockPos o = helper.absolutePos(new BlockPos(24, 3, 20));
        int surface = 14;
        build(helper, SiteSamples.crypt(o, surface));
        List<String> problems = new ArrayList<>();
        boss(helper, problems, ModEntities.CRYPT_KING.get(), SiteSamples.cryptThrone(o).above());
        if (spawners(helper, ModEntities.SKELETON.get()) != 2) {
            problems.add("Spawner der Gerippe: " + spawners(helper, ModEntities.SKELETON.get()));
        }
        if (chests(helper, ModLootTables.SITE_CRYPT) != 2 || chests(helper, ModLootTables.SITE_CRYPT_HOARD) != 2) {
            problems.add("Truhen: Beinhäuser " + chests(helper, ModLootTables.SITE_CRYPT) + ", Hort " + chests(helper, ModLootTables.SITE_CRYPT_HOARD));
        }
        BlockPos seat = SiteSamples.cryptThrone(o);
        if (!helper.getLevel().getBlockState(seat).is(Blocks.POLISHED_BLACKSTONE_SLAB)) {
            problems.add("kein Thron: " + helper.getLevel().getBlockState(seat));
        }
        int steps = count(helper, st -> st.is(Blocks.STONE_BRICK_STAIRS));
        if (steps < surface) {
            problems.add("Wendeltreppe: " + steps + " Stufen");
        }
        BlockPos shaft = SiteSamples.cryptShaft(o);
        if (!helper.getLevel().getBlockState(shaft.above(surface + 1)).is(Blocks.SOUL_LANTERN)) {
            problems.add("keine Laterne auf dem Mittelpfeiler oben");
        }
        if (count(helper, st -> st.is(Blocks.SOUL_LANTERN)) < 9) {
            problems.add("Seelenlaternen: " + count(helper, st -> st.is(Blocks.SOUL_LANTERN)));
        }
        if (count(helper, st -> st.is(Blocks.SKELETON_SKULL) || st.is(Blocks.SKELETON_WALL_SKULL)) < 10) {
            problems.add("Schädel: " + count(helper, st -> st.is(Blocks.SKELETON_SKULL) || st.is(Blocks.SKELETON_WALL_SKULL)));
        }
        // die Halle: frei zwischen Eingang und Thron
        for (int z = -8; z <= 7; z++) {
            if (!helper.getLevel().getBlockState(o.offset(0, 2, z)).isAir()) {
                problems.add("der Weg zum Thron ist versperrt bei z=" + z);
                break;
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        fightAtHome(helper, ModEntities.CRYPT_KING.get(), o.offset(0, 2, -2));
    }

    /** Die Brutgrotte: die Brutmutter auf ihrem Hügel, zwei Nester mit Spawnern, zwei Truhen der Opfer, Eiersäcke, Netze, Fäden. */
    private static void broodGrotto(GameTestHelper helper) {
        rock(helper, 22);
        BlockPos o = helper.absolutePos(new BlockPos(24, 3, 24));
        build(helper, SiteSamples.broodGrotto(o));
        List<String> problems = new ArrayList<>();
        boss(helper, problems, ModEntities.BROOD_MOTHER.get(), o.offset(0, 3, 0));
        if (spawners(helper, ModEntities.CAVE_SPIDER.get()) != 2) {
            problems.add("Spawner der Höhlenspinnen: " + spawners(helper, ModEntities.CAVE_SPIDER.get()));
        }
        if (chests(helper, ModLootTables.SITE_BROOD_GROTTO) != 2) {
            problems.add("Truhen: " + chests(helper, ModLootTables.SITE_BROOD_GROTTO));
        }
        int webs = count(helper, st -> st.is(Blocks.COBWEB));
        int sacs = count(helper, st -> st.is(Blocks.MUSHROOM_STEM));
        int threads = count(helper, st -> st.is(Blocks.PALE_HANGING_MOSS));
        if (webs < 80 || sacs < 25 || threads < 15) {
            problems.add("Netze " + webs + ", Eiersäcke " + sacs + ", Fäden " + threads);
        }
        // die Höhle ist hohl: genug Luft
        int air = count(helper, BlockState::isAir);
        if (air < 4000) {
            problems.add("zu wenig Höhle: " + air);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        fightAtHome(helper, ModEntities.BROOD_MOTHER.get(), null);
    }

    /**
     * Die Zwergenhalle: der Runenwächter vor der Schatzkammer, deren Eisentür sich mit dem Knopf öffnet; drei Truhen in der
     * Schatzkammer, Fässer und Truhen der Zwerge, die Esse mit eingesperrter Lava, Kupferleuchten, Schienen in den Stollen.
     */
    private static void dwarfHall(GameTestHelper helper) {
        rock(helper, 20);
        BlockPos o = helper.absolutePos(new BlockPos(24, 3, 26));
        build(helper, SiteSamples.dwarfHall(o));
        List<String> problems = new ArrayList<>();
        boss(helper, problems, ModEntities.RUNE_WARDEN.get(), SiteSamples.dwarfWarden(o));
        if (chests(helper, ModLootTables.SITE_DWARF_HOARD) != 3) {
            problems.add("Truhen der Schatzkammer: " + chests(helper, ModLootTables.SITE_DWARF_HOARD));
        }
        if (chests(helper, ModLootTables.SITE_DWARF_HALL) < 5) {
            problems.add("Fässer und Truhen der Zwerge: " + chests(helper, ModLootTables.SITE_DWARF_HALL));
        }
        BlockPos door = SiteSamples.dwarfVaultDoor(o);
        BlockState lower = helper.getLevel().getBlockState(door);
        if (!lower.is(Blocks.IRON_DOOR) || !helper.getLevel().getBlockState(door.above()).is(Blocks.IRON_DOOR)) {
            problems.add("keine Eisentür zur Schatzkammer: " + lower);
        }
        int lava = count(helper, st -> st.is(Blocks.LAVA));
        if (lava != 1) {
            problems.add("Lava: " + lava + " (genau der Kern der Esse)");
        }
        int bulbs = count(helper, st -> st.getBlock() instanceof net.minecraft.world.level.block.CopperBulbBlock
                && st.getValue(net.minecraft.world.level.block.CopperBulbBlock.LIT));
        if (bulbs < 12) {
            problems.add("Kupferleuchten: " + bulbs);
        }
        if (count(helper, st -> st.is(Blocks.RAIL)) < 12) {
            problems.add("Schienen: " + count(helper, st -> st.is(Blocks.RAIL)));
        }
        if (count(helper, st -> st.is(Blocks.BLAST_FURNACE)) != 2) {
            problems.add("Hochöfen: " + count(helper, st -> st.is(Blocks.BLAST_FURNACE)));
        }
        // der Knopf öffnet die Tür
        BlockPos button = door.offset(1, 1, 1);
        BlockState b = helper.getLevel().getBlockState(button);
        if (!b.is(Blocks.STONE_BUTTON)) {
            problems.add("kein Knopf neben der Tür: " + b);
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            return;
        }
        ((net.minecraft.world.level.block.ButtonBlock) b.getBlock()).press(b, helper.getLevel(), button, null);
        helper.runAfterDelay(4, () -> {
            if (!helper.getLevel().getBlockState(door).getValue(DoorBlock.OPEN)) {
                problems.add("der Knopf öffnet die Tür nicht");
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            fightAtHome(helper, ModEntities.RUNE_WARDEN.get(), null);
        });
    }

    /** Die Trollhöhle: der Trollvater auf seinem Lager, die Feuerstelle brennt, zwei Truhen im Hort, Gold und rohes Erz, Tropfsteine. */
    private static void trollDen(GameTestHelper helper) {
        rock(helper, 22);
        BlockPos o = helper.absolutePos(new BlockPos(24, 3, 22));
        build(helper, SiteSamples.trollDen(o));
        List<String> problems = new ArrayList<>();
        boss(helper, problems, ModEntities.TROLL_FATHER.get(), SiteSamples.trollBed(o).above(3));
        if (chests(helper, ModLootTables.SITE_TROLL_DEN) != 2) {
            problems.add("Truhen im Hort: " + chests(helper, ModLootTables.SITE_TROLL_DEN));
        }
        if (!helper.getLevel().getBlockState(SiteSamples.trollFire(o).above()).is(Blocks.CAMPFIRE)) {
            problems.add("keine Feuerstelle");
        }
        if (count(helper, st -> st.is(Blocks.RAW_GOLD_BLOCK) || st.is(Blocks.GOLD_BLOCK)) < 3) {
            problems.add("kein Gold im Hort");
        }
        if (count(helper, st -> st.is(Blocks.BONE_BLOCK)) < 12) {
            problems.add("Knochen: " + count(helper, st -> st.is(Blocks.BONE_BLOCK)));
        }
        if (count(helper, st -> st.is(Blocks.POINTED_DRIPSTONE) || st.is(Blocks.HANGING_ROOTS)) < 10) {
            problems.add("Wurzeln und Tropfsteine: " + count(helper, st -> st.is(Blocks.POINTED_DRIPSTONE) || st.is(Blocks.HANGING_ROOTS)));
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        fightAtHome(helper, ModEntities.TROLL_FATHER.get(), null);
    }

    /**
     * Das Labyrinth (3.1.1): der Minotaurus schläft auf seinem Lager in der Arena, sein Hort dahinter, ein bis drei Truhen der
     * Verirrten in Sackgassen, Mauern mit Hecke, das Tor mit dem gehörnten Schädel – und vom Tor führt ein Weg (zu Fuß, zwei Blöcke
     * hoch frei) bis in die Arena, aber nicht geradeaus.
     */
    private static void labyrinth(GameTestHelper helper) {
        rock(helper, 2);
        BlockPos o = helper.absolutePos(new BlockPos(24, 3, 24));
        build(helper, SiteSamples.classicLabyrinth(o));
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        boss(helper, problems, ModEntities.MINOTAUR.get(), SiteSamples.classicLabyrinthBed(o));
        if (chests(helper, ModLootTables.SITE_LABYRINTH) != 1) {
            problems.add("Truhen im Hort: " + chests(helper, ModLootTables.SITE_LABYRINTH));
        }
        int lost = chests(helper, ModLootTables.SITE_LABYRINTH_LOST);
        if (lost < 1 || lost > 3) {
            problems.add("Truhen der Verirrten: " + lost);
        }
        int hedge = count(helper, st -> st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                && st.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT));
        if (hedge < 400) {
            problems.add("Hecke: " + hedge);
        }
        int h = SiteSamples.CLASSIC_LABYRINTH_HALF;
        if (!level.getBlockState(o.offset(0, 5, h)).is(Blocks.SKELETON_SKULL) || !level.getBlockState(o.offset(-1, 5, h)).is(Blocks.END_ROD)
                || !level.getBlockState(o.offset(1, 5, h)).is(Blocks.END_ROD)) {
            problems.add("kein gehörnter Schädel über dem Tor");
        }
        // zu Fuß vom Tor in die Arena: Breitensuche über die Gänge (zwei Blöcke hoch frei; Schädel und Spinnweben hindern nicht)
        int a = SiteSamples.CLASSIC_LABYRINTH_ARENA;
        boolean[][] seen = new boolean[2 * h + 3][2 * h + 3];
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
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
        // geradeaus wären es 18 Schritte – im Irrgarten muss der kürzeste Weg weit länger sein
        if (path < 0) {
            problems.add("vom Tor führt kein Weg in die Arena");
        } else if (path < 50) {
            problems.add("der Weg in die Arena ist nur " + path + " Schritte lang – ist es überhaupt ein Irrgarten?");
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        fightAtHome(helper, ModEntities.MINOTAUR.get(), null);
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

    /**
     * Der Stiersturm des Minotaurus (3.1.1): Er stürmt auf einen Ritter los, erwischt ihn und rennt hinter ihm gegen eine Mauer –
     * dann steht er betäubt da.
     */
    private static void minotaurStun(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 2; x <= 45; x++) {
            for (int z = 2; z <= 45; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 8; y++) {
                    helper.setBlock(x, y, z, z == 38 && y <= 4 ? Blocks.STONE_BRICKS : Blocks.AIR);
                }
            }
        }
        for (Entity e : level.getEntities((Entity) null, AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(0, 0, 0)),
                helper.absolutePos(new BlockPos(47, 12, 47))), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        Mob bull = helper.spawn(ModEntities.MINOTAUR.get(), new BlockPos(24, 1, 22));
        net.minecraft.world.phys.Vec3 at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(24.5, 1.0, 22.5));
        bull.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        net.minecraft.world.entity.LivingEntity knight = helper.spawnWithNoFreeWill(
                ModEntities.SOLDIERS.get(io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.KNIGHT).get(), new BlockPos(24, 1, 31));
        knight.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(800.0);
        knight.setHealth(800.0f);
        helper.runAfterDelay(5, () -> {
            var minotaur = (io.github.sirschrolli.kingdomsatwar.entity.miniboss.MinotaurEntity) bull;
            helper.assertTrue(minotaur.miniBoss().force(level, "charge", knight), "kein Stiersturm");
            ModGameTests.await(helper, minotaur::isStunned, 140,
                    () -> "nicht betäubt (Ritter verletzt: " + (knight.getMaxHealth() - knight.getHealth()) + ", steht bei " + bull.blockPosition() + ")",
                    () -> {
                        helper.assertTrue(knight.getHealth() < knight.getMaxHealth(), "der Ritter wurde nicht erwischt");
                        helper.succeed();
                    });
        });
    }

    /**
     * Der Tiefe Kerker (3.1.2): Er reicht über fünfzig Blöcke tief – daher hoch über dem Testfeld gebaut (und danach wieder
     * abgeräumt). Vier Ebenen mit ihren Truhen und Spawnern, die Fallen (Haken, Draht, Werfer voller Pfeile), zwei Höhlentrolle vor
     * der Schatzkammer – und zu Fuß führt ein Weg von der Tür des Turms über alle Wendeltreppen bis in die Schatzkammer.
     */
    private static void deepDungeon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(24, 72, 24));
        int e = SiteSamples.DEEP_DUNGEON_EDGE + 4;
        int bottom = SiteSamples.deepDungeonFloor(SiteSamples.DEEP_DUNGEON_LEVELS - 1) - 5;
        BoundingBox all = BoundingBox.fromCorners(o.offset(-e, bottom, -e), o.offset(e, 16, e));
        clearBox(level, all);
        SitePiece piece = SiteSamples.deepDungeon(o);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(o), o);
        List<String> problems = new ArrayList<>();
        // Truhen: je Ebene eine, unten die Schatzkammer und eine zweite dritter Güte
        int[] chests = {countIn(level, all, be -> be instanceof RandomizableContainer c && ModLootTables.SITE_DEEP_DUNGEON_1.equals(c.getLootTable())),
                countIn(level, all, be -> be instanceof RandomizableContainer c && ModLootTables.SITE_DEEP_DUNGEON_2.equals(c.getLootTable())),
                countIn(level, all, be -> be instanceof RandomizableContainer c && ModLootTables.SITE_DEEP_DUNGEON_3.equals(c.getLootTable())),
                countIn(level, all, be -> be instanceof RandomizableContainer c && ModLootTables.SITE_DEEP_DUNGEON_VAULT.equals(c.getLootTable()))};
        if (chests[0] != 1 || chests[1] != 1 || chests[2] != 2 || chests[3] != 1) {
            problems.add("Truhen: " + java.util.Arrays.toString(chests));
        }
        // Spawner: oben Wiedergänger, dann Gerippe, in der Folterkammer Höhlenspinnen
        int zombies = spawnersIn(level, all, ModEntities.ZOMBIE.get());
        int skeletons = spawnersIn(level, all, ModEntities.SKELETON.get());
        int spiders = spawnersIn(level, all, ModEntities.CAVE_SPIDER.get());
        if (zombies != 2 || skeletons != 3 || spiders != 1) {
            problems.add("Spawner: Wiedergänger " + zombies + ", Gerippe " + skeletons + ", Höhlenspinnen " + spiders);
        }
        // die Fallen: je zwei Werfer mit Pfeilen und zwei Haken, dazwischen gespannter Draht
        int dispensers = countIn(level, all, be -> be instanceof net.minecraft.world.level.block.entity.DispenserBlockEntity d
                && net.minecraft.world.level.storage.loot.BuiltInLootTables.JUNGLE_TEMPLE_DISPENSER.equals(d.getLootTable()));
        int hooks = 0;
        int wires = 0;
        for (BlockPos pos : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
            BlockState st = level.getBlockState(pos);
            if (st.is(Blocks.TRIPWIRE_HOOK) && st.getValue(net.minecraft.world.level.block.TripWireHookBlock.ATTACHED)) {
                hooks++;
            } else if (st.is(Blocks.TRIPWIRE) && st.getValue(net.minecraft.world.level.block.TripWireBlock.ATTACHED)) {
                wires++;
            }
        }
        if (dispensers != 8 || hooks != 8 || wires < 4) {
            problems.add("Fallen: Werfer " + dispensers + ", Haken " + hooks + ", Draht " + wires);
        }
        // zwei Höhlentrolle in der Halle der Ketten
        int trolls = level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.entity.creature.CaveTrollEntity.class, AABB.of(all)).size();
        if (trolls != 2) {
            problems.add("Höhlentrolle: " + trolls);
        }
        // die Ebenen werden erkannt
        for (int n = 0; n < SiteSamples.DEEP_DUNGEON_LEVELS; n++) {
            if (SiteSamples.deepDungeonLevel(SiteSamples.deepDungeonFloor(n) + 1) != n) {
                problems.add("Ebene " + n + " wird nicht erkannt");
            }
        }
        if (SiteSamples.deepDungeonLevel(0) != -1) {
            problems.add("der Turm gilt als Ebene");
        }
        // zu Fuß von der Tür des Turms bis in die Schatzkammer
        int steps = walk(level, o.offset(0, 0, 3), SiteSamples.deepDungeonVault(o), all);
        if (steps < 0) {
            problems.add("kein Weg von der Tür des Turms bis in die Schatzkammer");
        } else if (steps < 120) {
            problems.add("der Weg hinab ist nur " + steps + " Schritte lang");
        }
        KingdomsAtWar.LOGGER.info("[Test] Tiefer Kerker: Truhen {}, Spawner {}/{}/{}, Fallen {}/{}/{}, Trolle {}, Weg {} Schritte",
                java.util.Arrays.toString(chests), zombies, skeletons, spiders, dispensers, hooks, wires, trolls, steps);
        // die Falle schießt: ein Schwein läuft im Verlies in den Stolperdraht
        BlockPos wire = SiteSamples.deepDungeonTrap(o);
        var pig = net.minecraft.world.entity.EntityTypes.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (pig != null) {
            pig.snapTo(wire.getX() + 0.5, wire.getY(), wire.getZ() + 0.5, 0.0f, 0.0f);
            level.addFreshEntity(pig);
        }
        helper.runAfterDelay(20, () -> {
            int arrows = level.getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class, AABB.of(all)).size();
            if (arrows < 1) {
                problems.add("die Falle im Verlies schießt nicht (Draht bei " + wire + ": " + level.getBlockState(wire) + ")");
            }
            clearBox(level, all);
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }

    /** Alles in dem Kasten wird Luft, alle Wesen darin verschwinden (Spieler bleiben). */
    static void clearBox(ServerLevel level, BoundingBox box) {
        for (Entity e : level.getEntities((Entity) null, AABB.of(box).inflate(2.0), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).isAir()) {
                level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        }
    }

    static int countIn(ServerLevel level, BoundingBox box, Predicate<BlockEntity> test) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null && test.test(be)) {
                n++;
            }
        }
        return n;
    }

    private static int spawnersIn(ServerLevel level, BoundingBox box, EntityType<?> type) {
        return countIn(level, box, be -> be instanceof SpawnerBlockEntity spawner
                && spawner.getSpawner().getOrCreateDisplayEntity(level, be.getBlockPos()) != null
                && spawner.getSpawner().getOrCreateDisplayEntity(level, be.getBlockPos()).getType() == type);
    }

    /**
     * Breitensuche zu Fuß (Füße bei einem Block, darüber frei, darunter Halt): je Schritt waagrecht zum Nachbarn, dabei einen Block
     * hinauf (mit Sprung) oder bis drei hinab. Türen, Schädel, Spinnweben, Teppiche, Kerzen, Ketten und Drähte stehen nicht im Weg.
     * Gibt die Zahl der Schritte bis zum Ziel zurück (−1: kein Weg).
     */
    static int walk(ServerLevel level, BlockPos from, BlockPos to, BoundingBox box) {
        java.util.Map<BlockPos, Integer> seen = new java.util.HashMap<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        seen.put(from, 0);
        queue.add(from);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            int d = seen.get(p);
            if (p.getX() == to.getX() && p.getZ() == to.getZ() && Math.abs(p.getY() - to.getY()) <= 1) {
                return d;
            }
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (int dy = 1; dy >= -3; dy--) {
                    BlockPos q = p.offset(dir.getStepX(), dy, dir.getStepZ());
                    if (!box.isInside(q) || seen.containsKey(q)) {
                        continue;
                    }
                    if (!free(level, q) || !free(level, q.above()) || free(level, q.below())) {
                        continue;
                    }
                    if (dy == 1 && !free(level, p.above(2))) {
                        continue;
                    }
                    boolean clear = true;
                    for (int k = 1; k <= -dy + 1 && clear; k++) {
                        clear = free(level, q.above(k));
                    }
                    if (!clear) {
                        continue;
                    }
                    seen.put(q, d + 1);
                    queue.add(q);
                }
            }
        }
        return -1;
    }

    /** Hält dieser Block einen Menschen nicht auf? */
    static boolean free(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return st.getCollisionShape(level, pos).isEmpty() || st.getBlock() instanceof DoorBlock || st.is(Blocks.SKELETON_SKULL)
                || st.is(Blocks.COBWEB) || st.is(net.minecraft.tags.BlockTags.WOOL_CARPETS) || st.is(Blocks.MOSS_CARPET)
                || st.is(net.minecraft.tags.BlockTags.CANDLES) || st.is(Blocks.IRON_CHAIN) || st.is(Blocks.TRIPWIRE_HOOK);
    }
}
