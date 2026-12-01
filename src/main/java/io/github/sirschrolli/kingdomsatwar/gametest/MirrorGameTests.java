package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arena.MageArena;
import io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorHall;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImages;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.Mirrors;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Spiegelwelt (seit 3.2.2): der Pavillon mit dem alten Spiegel; die Regel der Spiegelbilder (nur derselbe Gegenstand verwundet
 * sie); welche Gegenstände sie aus dem Inventar nehmen; die Spiegelinsel; und der ganze Weg – hindurch, aus dem Nichts aufgefangen,
 * drei Kammern, das Spiegeltor, der Schatz, durch den Rückspiegel heim, und der alte Spiegel zerspringt. Der Testserver lädt nur die
 * Grunddimensionen: die Säle entstehen dann hoch über der Oberwelt ({@link MirrorWorlds#standIn}).
 */
final class MirrorGameTests {
    /** Ein Platz von 48 × 30 × 48 Blöcken. */
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE =
            ModGameTests.TEST_FUNCTIONS.register("site_mirror", () -> MirrorGameTests::site);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RULE =
            ModGameTests.TEST_FUNCTIONS.register("mirror_image_rule", () -> MirrorGameTests::rule);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICK =
            ModGameTests.TEST_FUNCTIONS.register("mirror_image_pick", () -> MirrorGameTests::pick);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HALL =
            ModGameTests.TEST_FUNCTIONS.register("mirror_hall", () -> MirrorGameTests::hall);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JOURNEY =
            ModGameTests.TEST_FUNCTIONS.register("mirror_journey", () -> MirrorGameTests::journey);

    private MirrorGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SITE, RULE, PICK, HALL)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        event.registerTest(JOURNEY.getId(), new FunctionGameTestInstance(JOURNEY.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 900, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Rechtsklick (mit dem, was er gerade hält) auf einen Block – wie im Spiel. */
    private static void use(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** Versetzt den Spieler und meldet ihn an der neuen Stelle an (wie es sonst seine Verbindung jeden Tick tut). */
    private static void teleport(ServerPlayer player, BlockPos pos) {
        player.teleportTo(player.level(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), player.getYRot(), 0.0f, true);
        player.level().getChunkSource().move(player);
    }

    private static boolean near(Entity entity, BlockPos pos) {
        return entity.position().distanceToSqr(Vec3.atBottomCenterOf(pos)) < 1.0;
    }

    /** Ein Schlag mit diesem Gegenstand in der Hand (danach hält er wieder, was er vorher hielt). */
    private static boolean strike(ServerLevel level, ServerPlayer player, MirrorImageEntity image, ItemStack weapon, float amount) {
        ItemStack before = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        image.damageCooldownTime = 0;
        boolean hit = image.hurtServer(level, level.damageSources().playerAttack(player), amount);
        player.setItemInHand(InteractionHand.MAIN_HAND, before);
        return hit;
    }

    private static MirrorImageEntity image(ServerLevel level, BlockPos at, ServerPlayer player, ItemStack item) {
        MirrorImageEntity image = ModEntities.MIRROR_IMAGE.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (image == null) {
            throw new IllegalStateException("kein Spiegelbild");
        }
        image.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        image.mirror(player, item, -1);
        image.setNoAi(true);
        level.addFreshEntity(image);
        return image;
    }

    private static List<? extends MirrorImageEntity> images(ServerLevel level, MirrorWorlds.Hall hall) {
        return level.getEntities(ModEntities.MIRROR_IMAGE.get(), new AABB(hall.center()).inflate(MirrorHall.REACH), Entity::isAlive);
    }

    private static boolean gateOpen(ServerLevel level, BlockPos center) {
        for (BlockPos g : MirrorHall.gate()) {
            if (!level.getBlockState(center.offset(g)).isAir()) {
                return false;
            }
        }
        return true;
    }

    private static boolean done(ServerPlayer player, String path) {
        var holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void placeMirror(ServerLevel level, BlockPos lower, Direction facing) {
        BlockState state = Mirrors.ANCIENT_MIRROR.get().defaultBlockState().setValue(MirrorBlock.FACING, facing)
                .setValue(MirrorBlock.HALF, DoubleBlockHalf.LOWER);
        level.setBlock(lower, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(lower.above(), state.setValue(MirrorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    // =====================================================================================
    // Der Pavillon
    // =====================================================================================

    /**
     * Der Pavillon: der Spiegel steht heil, blickt nach Süden, davor ist Platz zum Stehen (dorthin kehrt man zurück); sechs Säulen,
     * Kerzen brennen, Blumen blühen. Heil lässt er sich nicht abbauen; hat er einen Sprung (durch beide Hälften), dann schon – und
     * er führt nirgendwohin mehr.
     */
    private static void site(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int base = helper.absolutePos(BlockPos.ZERO).getY();
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(47, 29, 47)))) {
            int y = pos.getY() - base;
            level.setBlock(pos, y < 3 ? Blocks.DIRT.defaultBlockState() : y == 3 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                    2 | 16);
        }
        BlockPos o = helper.absolutePos(new BlockPos(24, 4, 24));
        SitePiece piece = SiteSamples.mirror(o);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5),
                BoundingBox.fromCorners(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(47, 29, 47))),
                ChunkPos.containing(o), o);
        List<String> problems = new ArrayList<>();
        BlockPos at = SiteSamples.mirrorAt(o);
        BlockState lower = level.getBlockState(at);
        BlockState upper = level.getBlockState(at.above());
        if (!lower.is(Mirrors.ANCIENT_MIRROR.get()) || lower.getValue(MirrorBlock.HALF) != DoubleBlockHalf.LOWER || lower.getValue(MirrorBlock.CRACKED)
                || lower.getValue(MirrorBlock.FACING) != Direction.SOUTH) {
            problems.add("kein heiler Spiegel mit Blick nach Süden, sondern " + lower);
        }
        if (!upper.is(Mirrors.ANCIENT_MIRROR.get()) || upper.getValue(MirrorBlock.HALF) != DoubleBlockHalf.UPPER) {
            problems.add("dem Spiegel fehlt die obere Hälfte: " + upper);
        }
        BlockPos front = at.relative(Direction.SOUTH, 2);
        if (!level.getBlockState(front).getCollisionShape(level, front).isEmpty()
                || !level.getBlockState(front.above()).getCollisionShape(level, front.above()).isEmpty()
                || level.getBlockState(front.below()).getCollisionShape(level, front.below()).isEmpty()) {
            problems.add("vor dem Spiegel ist kein Platz zum Stehen");
        }
        int pillars = 0;
        int candles = 0;
        int flowers = 0;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-8, 0, -8), o.offset(8, 5, 8))) {
            BlockState s = level.getBlockState(p);
            if (p.getY() == o.getY() && (s.is(Blocks.STONE_BRICKS) || s.is(Blocks.MOSSY_STONE_BRICKS) || s.is(Blocks.CRACKED_STONE_BRICKS)
                    || s.is(Blocks.CHISELED_STONE_BRICKS))) {
                pillars++;
            }
            if (s.getBlock() instanceof CandleBlock && s.getValue(CandleBlock.LIT)) {
                candles++;
            }
            if (s.is(BlockTags.SMALL_FLOWERS)) {
                flowers++;
            }
        }
        if (pillars != 6) {
            problems.add("Säulen: " + pillars + " statt 6");
        }
        if (candles < 2) {
            problems.add("brennende Kerzen: " + candles);
        }
        if (flowers < 3) {
            problems.add("Blumen: " + flowers);
        }
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-mirror-site", new EmbeddedChannel[1], 0);
        try {
            if (lower.getDestroyProgress(player, level, at) > 0.0f) {
                problems.add("der heile Spiegel lässt sich abbauen");
            }
            MirrorBlock.crack(level, at);
            BlockState cracked = level.getBlockState(at);
            if (!cracked.getValue(MirrorBlock.CRACKED) || !level.getBlockState(at.above()).getValue(MirrorBlock.CRACKED)) {
                problems.add("der Sprung geht nicht durch beide Hälften");
            }
            if (cracked.getDestroyProgress(player, level, at) <= 0.0f) {
                problems.add("der Spiegel mit Sprung lässt sich nicht abbauen");
            }
            teleport(player, front);
            use(player, level, at);
            if (player.level() != level || !near(player, front)) {
                problems.add("der Spiegel mit Sprung führte doch irgendwohin");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Die Spiegelbilder
    // =====================================================================================

    /**
     * Die Regel: Ein Spiegelbild trägt den Namen in Spiegelschrift, hält die Waffe in der anderen Hand – und nur derselbe Gegenstand
     * verwundet es (mit leeren Händen nur leere Hände, ein Bogenschütze nur Pfeile aus einem Bogen). Feuer, Stürze, fremde Klingen
     * prallen ab; nur der Sturz ins Nichts nimmt es mit.
     */
    private static void rule(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Narziss", new EmbeddedChannel[1], 0);
        List<MirrorImageEntity> spawned = new ArrayList<>();
        try {
            teleport(player, helper.absolutePos(new BlockPos(10, 1, 16)));
            List<String> problems = new ArrayList<>();
            MirrorImageEntity sword = image(level, helper.absolutePos(new BlockPos(10, 1, 10)), player, new ItemStack(Items.IRON_SWORD));
            spawned.add(sword);
            if (!sword.getMainHandItem().is(Items.IRON_SWORD)) {
                problems.add("das Spiegelbild führt kein Eisenschwert, sondern " + sword.getMainHandItem());
            }
            if (sword.getCustomName() == null || !"ssizraN".equals(sword.getCustomName().getString())) {
                problems.add("der Name steht nicht in Spiegelschrift: " + sword.getCustomName());
            }
            if (!sword.isLeftHanded()) {
                problems.add("das Spiegelbild hält die Waffe nicht in der anderen Hand");
            }
            if (!player.getUUID().equals(sword.original())) {
                problems.add("das Spiegelbild weiß nicht, wessen Bild es ist");
            }
            float full = sword.getHealth();
            for (Item wrong : List.of(Items.STICK, Items.DIAMOND_SWORD, Items.AIR, Items.IRON_AXE)) {
                if (strike(level, player, sword, new ItemStack(wrong), 4.0f) || sword.getHealth() < full) {
                    problems.add("das Schwertbild ließ sich verwunden mit " + wrong);
                }
            }
            sword.damageCooldownTime = 0;
            if (sword.hurtServer(level, level.damageSources().generic(), 4.0f) || sword.hurtServer(level, level.damageSources().onFire(), 4.0f)
                    || sword.hurtServer(level, level.damageSources().fall(), 4.0f) || sword.getHealth() < full) {
                problems.add("Zauber, Feuer oder ein Sturz verwunden das Spiegelbild");
            }
            if (!strike(level, player, sword, new ItemStack(Items.IRON_SWORD), 4.0f) || sword.getHealth() >= full) {
                problems.add("das eigene Schwert verwundet das Spiegelbild nicht");
            }
            sword.damageCooldownTime = 0;
            float left = sword.getHealth();
            if (!sword.hurtServer(level, level.damageSources().fellOutOfWorld(), 2.0f) || sword.getHealth() >= left) {
                problems.add("der Sturz ins Nichts nimmt das Spiegelbild nicht mit");
            }
            // mit leeren Händen: nur leere Hände
            MirrorImageEntity bare = image(level, helper.absolutePos(new BlockPos(14, 1, 10)), player, ItemStack.EMPTY);
            spawned.add(bare);
            if (strike(level, player, bare, new ItemStack(Items.STICK), 4.0f)) {
                problems.add("das Bild mit leeren Händen ließ sich mit einem Stock verwunden");
            }
            if (!strike(level, player, bare, ItemStack.EMPTY, 4.0f)) {
                problems.add("das Bild mit leeren Händen ließ sich mit leeren Händen nicht verwunden");
            }
            // der Bogenschütze: Pfeile aus einem Bogen ja, aus einer Armbrust nein
            MirrorImageEntity archer = image(level, helper.absolutePos(new BlockPos(18, 1, 10)), player, new ItemStack(Items.BOW));
            spawned.add(archer);
            Arrow fromCrossbow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.CROSSBOW));
            if (archer.hurtServer(level, level.damageSources().arrow(fromCrossbow, player), 4.0f)) {
                problems.add("ein Armbrustbolzen verwundet den Bogenschützen");
            }
            archer.damageCooldownTime = 0;
            Arrow fromBow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            if (!archer.hurtServer(level, level.damageSources().arrow(fromBow, player), 4.0f)) {
                problems.add("ein Pfeil aus dem Bogen verwundet den Bogenschützen nicht");
            }
            fromCrossbow.discard();
            fromBow.discard();
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        } finally {
            spawned.forEach(Entity::discard);
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /**
     * Welche Gegenstände die Spiegelbilder nehmen: die gefährlichsten zuerst (Bogen, Schwert, Schaufel, Brot), jeden nur einmal,
     * nicht, was die anderen Bilder schon führen, für die Nordkammer zuerst eine Fernwaffe; fehlen Gegenstände, bleiben leere Hände.
     */
    private static void pick(GameTestHelper helper) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-mirror-pick", new EmbeddedChannel[1], 0);
        try {
            List<String> problems = new ArrayList<>();
            expect(problems, "ohne alles", MirrorImages.pick(player, 2, Set.of(), false), Items.AIR, Items.AIR);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.getInventory().add(new ItemStack(Items.BREAD, 5));
            player.getInventory().add(new ItemStack(Items.WOODEN_SHOVEL));
            player.getInventory().add(new ItemStack(Items.BOW));
            player.getInventory().add(new ItemStack(Items.IRON_SWORD));
            expect(problems, "die gefährlichsten zuerst", MirrorImages.pick(player, 3, Set.of(), false), Items.BOW, Items.IRON_SWORD,
                    Items.WOODEN_SHOVEL);
            expect(problems, "ohne, was die anderen führen", MirrorImages.pick(player, 2, Set.of(Items.BOW), false), Items.IRON_SWORD,
                    Items.WOODEN_SHOVEL);
            expect(problems, "die Fernwaffe zuerst", MirrorImages.pick(player, 2, Set.of(Items.IRON_SWORD), true), Items.BOW, Items.WOODEN_SHOVEL);
            expect(problems, "ohne Bogen keine Fernwaffe", MirrorImages.pick(player, 1, Set.of(Items.BOW), true), Items.IRON_SWORD);
            expect(problems, "fehlende sind leere Hände", MirrorImages.pick(player, 6, Set.of(), false), Items.BOW, Items.IRON_SWORD,
                    Items.WOODEN_SHOVEL, Items.BREAD, Items.AIR, Items.AIR);
            for (ItemStack stack : MirrorImages.pick(player, 4, Set.of(), false)) {
                if (stack.getCount() > 1) {
                    problems.add("ein Spiegelbild führt " + stack.getCount() + " Stück");
                }
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void expect(List<String> problems, String what, List<ItemStack> got, Item... want) {
        List<Item> items = got.stream().map(ItemStack::getItem).toList();
        if (!items.equals(List.of(want))) {
            problems.add(what + ": " + items + " statt " + List.of(want));
        }
    }

    // =====================================================================================
    // Die Spiegelinsel
    // =====================================================================================

    /**
     * Die Insel: jeder Spiegel hat seine eigene (und immer wieder dieselbe); die Hauptinsel ist gut 110 bis 160 Blöcke breit, mit den
     * Splitterinseln höchstens gut 200, und sie schwebt (unter ihr ist nichts). Zwei Rückspiegel, die Schatztruhe, drei kleine Truhen
     * (Grotte, Aussichtspunkt, Splitterinsel), Bäume, das Spiegeltor geschlossen, über dem Schatzhaus ein Dach. Zu Fuß kommt man vom
     * Ankunftsplatz in jede Kammer, in die Grotte, zum Aussichtspunkt und über die Brücke zur Splitterinsel – ins Schatzhaus aber erst
     * durch das offene Tor. Im Spiegelreich lässt sich nichts bauen.
     */
    private static void hall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MirrorWorlds.standIn(Level.OVERWORLD);
        BlockPos mirror = helper.absolutePos(new BlockPos(3, 1, 3));
        MirrorWorlds.Hall hall = MirrorWorlds.prepare(level, mirror);
        MirrorWorlds.Hall other = MirrorWorlds.prepare(level, mirror.east(4));
        ServerLevel realm = MirrorWorlds.realm(level.getServer());
        helper.assertTrue(realm != null && hall.built(), "keine Spiegelinsel");
        List<String> problems = new ArrayList<>();
        if (other.index() == hall.index() || other.center().equals(hall.center())) {
            problems.add("zwei Spiegel teilen sich eine Insel");
        }
        if (MirrorWorlds.prepare(level, mirror).index() != hall.index()) {
            problems.add("derselbe Spiegel führt auf eine andere Insel");
        }
        BlockPos c = hall.center();
        if (c.getY() != MirrorRealm.FLOOR_Y || MirrorRealm.index(c.getX() + MirrorHall.REACH) != hall.index()
                || MirrorRealm.index(c.getX() - MirrorHall.REACH) != hall.index()) {
            problems.add("die Insel liegt nicht an ihrem Platz: " + c.toShortString());
        }
        // die Größe: entlang beider Achsen die Hauptinsel, dazu alles, was schwebt
        int[] main = {span(realm, c, true), span(realm, c, false)};
        if (main[0] < 110 || main[0] > 160 || main[1] < 110 || main[1] > 160) {
            problems.add("die Hauptinsel ist " + main[0] + " × " + main[1] + " Blöcke groß");
        }
        int[] all = extent(realm, c);
        if (all[0] > 214 || all[1] > 214 || all[0] < 150 && all[1] < 150) {
            problems.add("die Insel samt Splitterinseln misst " + all[0] + " × " + all[1] + " Blöcke");
        }
        // sie schwebt: unter ihr (bis hinab zu der Höhe, ab der das Glas auffängt) ist nichts
        for (int y = c.getY() - 44; y >= c.getY() - 58; y -= 2) {
            if (!realm.getBlockState(new BlockPos(c.getX(), y, c.getZ())).isAir()) {
                problems.add("unter der Insel steht etwas bei y = " + y);
                break;
            }
        }
        returnMirror(problems, realm, c.offset(MirrorHall.HALL_MIRROR), Direction.NORTH, "auf dem Ankunftsplatz");
        returnMirror(problems, realm, c.offset(MirrorHall.TREASURE_MIRROR), Direction.SOUTH, "im Schatzhaus");
        chest(problems, realm, c.offset(MirrorHall.TREASURE_CHEST), ModLootTables.MIRROR_TREASURE, "Schatztruhe");
        chest(problems, realm, c.offset(MirrorHall.GROTTO_CHEST), ModLootTables.MIRROR_CACHE, "Truhe in der Grotte");
        int caches = 0;
        List<BlockPos> cachePositions = new ArrayList<>();
        for (int cx = (c.getX() - MirrorHall.REACH) >> 4; cx <= (c.getX() + MirrorHall.REACH) >> 4; cx++) {
            for (int cz = (c.getZ() - MirrorHall.REACH) >> 4; cz <= (c.getZ() + MirrorHall.REACH) >> 4; cz++) {
                for (BlockEntity be : realm.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof RandomizableContainer container && ModLootTables.MIRROR_CACHE.equals(container.getLootTable())) {
                        caches++;
                        cachePositions.add(be.getBlockPos());
                    }
                }
            }
        }
        if (caches != 3) {
            problems.add("kleine Truhen: " + caches + " statt 3");
        }
        int trees = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-80, 4, -80), c.offset(80, 4, 80))) {
            if (realm.getBlockState(p).is(Blocks.PALE_OAK_LOG)) {
                trees++;
            }
        }
        if (trees < 24) {
            problems.add("zu wenige Blasseichen: " + trees + " Stämme auf Kopfhöhe");
        }
        for (BlockPos g : MirrorHall.gate()) {
            if (!realm.getBlockState(c.offset(g)).is(Mirrors.MIRROR_GLASS.get())) {
                problems.add("Lücke im Spiegeltor bei " + g.toShortString());
            }
        }
        int roof = 0;
        for (int x = -MirrorHall.HALF; x <= MirrorHall.HALF; x++) {
            for (int z = -MirrorHall.HALF; z <= MirrorHall.HALF; z++) {
                if (!realm.getBlockState(c.offset(x, 6, z)).isAir()) {
                    roof++;
                }
            }
        }
        if (roof < 81) {
            problems.add("das Dach des Schatzhauses hat Lücken: " + roof + " von 81");
        }
        // vor den Spiegeln der Kammern (dort treten die Bilder heraus) ist Platz
        for (MirrorHall.Room room : MirrorHall.CHAMBERS) {
            for (BlockPos s : MirrorHall.spawns(room)) {
                if (!walkable(realm, c.offset(s), Set.of())) {
                    problems.add("kein Platz für das Spiegelbild bei " + s.toShortString());
                }
                if (MirrorHall.roomAt(s.getX() + 0.5, s.getZ() + 0.5) != room) {
                    problems.add("das Spiegelbild der Kammer " + room + " tritt nicht in ihr heraus");
                }
            }
        }
        // zu Fuß: vom Ankunftsplatz in jede Kammer, in die Grotte, zu jeder kleinen Truhe – ins Schatzhaus erst durch das offene Tor
        Set<BlockPos> gate = new HashSet<>();
        MirrorHall.gate().forEach(g -> gate.add(c.offset(g)));
        Set<BlockPos> closed = walk(realm, c, Set.of());
        if (!closed.contains(c.offset(MirrorHall.ARRIVAL))) {
            problems.add("auf dem Ankunftsplatz kann man nicht stehen");
        }
        for (MirrorHall.Room room : MirrorHall.CHAMBERS) {
            if (!closed.contains(c.offset(room.cx(), 0, room.cz() + 2))) {
                problems.add("die Kammer " + room + " ist zu Fuß nicht zu erreichen");
            }
        }
        if (!closed.contains(c.offset(MirrorHall.GROTTO_CHEST).east())) {
            problems.add("in die Kristallgrotte kommt man nicht");
        }
        for (BlockPos cache : cachePositions) {
            boolean near = false;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                near |= closed.contains(cache.relative(d)) || closed.contains(cache.relative(d).below());
            }
            if (!near) {
                problems.add("an die kleine Truhe bei " + cache.subtract(c).toShortString() + " kommt man nicht heran");
            }
        }
        if (closed.contains(c.offset(2, 0, 0))) {
            problems.add("ins Schatzhaus geht es auch ohne das Tor");
        }
        Set<BlockPos> open = walk(realm, c, gate);
        if (!open.contains(c.offset(2, 0, 0)) || !open.contains(c.offset(0, 0, MirrorHall.TREASURE_MIRROR.getZ() + 1))) {
            problems.add("durch das offene Tor geht es nicht ins Schatzhaus");
        }
        // unter der Mitte trägt die Insel tief hinab
        if (realm.getBlockState(c.offset(0, -20, 0)).isAir()) {
            problems.add("unter dem Schatzhaus ist die Insel zu dünn");
        }
        // im Spiegelreich selbst gilt das Bauverbot
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-mirror-hall", new EmbeddedChannel[1], 0);
        try {
            if (!MageArena.forbidden(player, MirrorRealm.LEVEL)) {
                problems.add("im Spiegelreich ließe sich bauen");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    private static void returnMirror(List<String> problems, ServerLevel realm, BlockPos at, Direction facing, String where) {
        BlockState lower = realm.getBlockState(at);
        BlockState upper = realm.getBlockState(at.above());
        if (!lower.is(Mirrors.RETURN_MIRROR.get()) || lower.getValue(MirrorBlock.FACING) != facing || !upper.is(Mirrors.RETURN_MIRROR.get())
                || upper.getValue(MirrorBlock.HALF) != DoubleBlockHalf.UPPER) {
            problems.add("kein Rückspiegel in der " + where + " (" + lower + ")");
        }
        // (davor auf dem Boden – der Rückspiegel der Schatzkammer steht auf einem Sockel)
        BlockPos front = at.relative(facing).atY(MirrorRealm.FLOOR_Y);
        if (!walkable(realm, front, Set.of())) {
            problems.add("vor dem Rückspiegel der " + where + " ist kein Platz");
        }
    }

    private static void chest(List<String> problems, ServerLevel realm, BlockPos at, ResourceKey<LootTable> table, String what) {
        BlockEntity be = realm.getBlockEntity(at);
        if (!(be instanceof ChestBlockEntity) || !(be instanceof RandomizableContainer container) || !table.equals(container.getLootTable())) {
            problems.add("keine " + what + " bei " + at.toShortString());
        }
    }

    /** Kann man hier stehen (Boden darunter, zwei Blöcke frei – {@code passable} zählt als frei)? */
    private static boolean walkable(ServerLevel level, BlockPos pos, Set<BlockPos> passable) {
        if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
            return false;
        }
        for (BlockPos p : new BlockPos[] {pos, pos.above()}) {
            if (!passable.contains(p) && !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean free(ServerLevel level, BlockPos pos, Set<BlockPos> passable) {
        return passable.contains(pos) || level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /**
     * Alles, was man vom Ankunftsplatz aus zu Fuß erreicht: Schritte zur Seite, einen Block hinauf (mit Platz für den Sprung) oder
     * bis zu drei hinab – Wasser trägt nicht.
     */
    private static Set<BlockPos> walk(ServerLevel level, BlockPos center, Set<BlockPos> passable) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = center.offset(MirrorHall.ARRIVAL);
        if (!walkable(level, start, passable)) {
            return seen;
        }
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos side = p.relative(d);
                if (Math.abs(side.getX() - center.getX()) > MirrorHall.REACH || Math.abs(side.getZ() - center.getZ()) > MirrorHall.REACH) {
                    continue;
                }
                for (int dy = 1; dy >= -3; dy--) {
                    BlockPos n = side.above(dy);
                    if (n.getY() < center.getY() - 8 || n.getY() > center.getY() + 10 || !walkable(level, n, passable)
                            || !level.getFluidState(n.below()).isEmpty()) {
                        continue;
                    }
                    if (dy == 1 && !free(level, p.above(2), passable) || dy < 0 && !(free(level, side, passable)
                            && free(level, side.above(), passable))) {
                        break;
                    }
                    if (seen.add(n)) {
                        queue.add(n);
                    }
                    break;
                }
            }
        }
        return seen;
    }

    /** Wie breit die Hauptinsel entlang einer Achse durch die Mitte ist: von der Mitte aus, bis der Boden (−4 … 3) aufhört. */
    private static int span(ServerLevel level, BlockPos center, boolean alongX) {
        int width = 1;
        for (int sign : new int[] {-1, 1}) {
            for (int t = 1; t <= MirrorHall.REACH; t++) {
                boolean ground = false;
                for (int y = -4; y <= 3 && !ground; y++) {
                    BlockPos p = alongX ? center.offset(sign * t, y, 0) : center.offset(0, y, sign * t);
                    ground = !level.getBlockState(p).isAir();
                }
                if (!ground) {
                    break;
                }
                width++;
            }
        }
        return width;
    }

    /** Wie weit alles reicht, was zur Insel gehört (in Höhe −20 … 25): Breite in x und in z. */
    private static int[] extent(ServerLevel level, BlockPos center) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int r = MirrorHall.REACH;
        for (int x = -r; x <= r; x += 2) {
            for (int z = -r; z <= r; z += 2) {
                for (int y = -20; y <= 25; y += 3) {
                    if (!level.getBlockState(center.offset(x, y, z)).isAir()) {
                        minX = Math.min(minX, x);
                        maxX = Math.max(maxX, x);
                        minZ = Math.min(minZ, z);
                        maxZ = Math.max(maxZ, z);
                        break;
                    }
                }
            }
        }
        return new int[] {maxX - minX + 1, maxZ - minZ + 1};
    }

    // =====================================================================================
    // Der ganze Weg
    // =====================================================================================

    /**
     * Der ganze Weg: Ein Spieler (Eisenschwert, Holzschaufel, Brot) tritt durch einen alten Spiegel und steht auf dem Ankunftsplatz
     * der Insel. Fällt er ins Nichts, fängt ihn das Glas auf. In der Westkammer tritt sein Spiegelbild mit dem Schwert heraus – die
     * Schaufel prallt ab, das Schwert nicht; danach ist das Tor noch zu. In der Nordkammer das nächste, in der Ostkammer zwei zugleich,
     * mit verschiedenen Gegenständen; mit dem letzten zerspringt das Spiegeltor. Er öffnet die Schatztruhe (sie ist voll, der
     * Fortschritt kommt), kehrt durch den Rückspiegel des Schatzhauses heim – vor den alten Spiegel –, und hinter ihm hat der Spiegel
     * einen Sprung; hindurch geht es nicht mehr.
     */
    private static void journey(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MirrorWorlds.standIn(Level.OVERWORLD);
        BlockPos mirror = helper.absolutePos(new BlockPos(20, 1, 20));
        placeMirror(level, mirror, Direction.SOUTH);
        BlockPos front = mirror.relative(Direction.SOUTH, 2);
        // (ein Name, wie ihn Spieler haben – die Spiegelbilder speichern ihn mit)
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "Spiegelwanderer", new EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = true;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.getInventory().add(new ItemStack(Items.WOODEN_SHOVEL));
        player.getInventory().add(new ItemStack(Items.BREAD, 3));
        teleport(player, front);
        use(player, level, mirror);
        MirrorWorlds.Hall hall = MirrorWorlds.of(level.getServer()).byMirror(level.dimension(), mirror);
        if (hall == null || !hall.built()) {
            level.getServer().getPlayerList().remove(player);
            helper.fail("hinter dem Spiegel entstand kein Saal");
            return;
        }
        BlockPos c = hall.center();
        List<ChunkPos> chunks = MirrorWorlds.chunks(hall);
        chunks.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), true));
        Runnable cleanup = () -> {
            chunks.forEach(chunk -> level.setChunkForced(chunk.x(), chunk.z(), false));
            images(level, hall).forEach(Entity::discard);
            level.getServer().getPlayerList().remove(player);
        };
        if (!near(player, c.offset(MirrorHall.ARRIVAL))) {
            cleanup.run();
            helper.fail("nicht auf dem Ankunftsplatz angekommen, sondern bei " + player.blockPosition().toShortString());
            return;
        }
        teleport(player, c.offset(0, -60, 0));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(near(player, c.offset(MirrorHall.ARRIVAL)), "das Glas fängt den Sturz ins Nichts nicht auf"))
                .thenExecute(() -> teleport(player, c.offset(MirrorHall.Room.WEST.cx(), 0, MirrorHall.Room.WEST.cz() + 2)))
                .thenWaitUntil(() -> helper.assertTrue(images(level, hall).size() == 1, "in der Westkammer tritt kein Spiegelbild heraus"))
                .thenExecute(() -> {
                    MirrorImageEntity image = images(level, hall).getFirst();
                    check(helper, cleanup, image.getMainHandItem().is(Items.IRON_SWORD), "das erste Spiegelbild führt nicht das Schwert, sondern "
                            + image.getMainHandItem());
                    check(helper, cleanup, !strike(level, player, image, new ItemStack(Items.WOODEN_SHOVEL), 1000.0f) && image.isAlive(),
                            "die Schaufel verwundet das Schwertbild");
                    check(helper, cleanup, strike(level, player, image, new ItemStack(Items.IRON_SWORD), 1000.0f) && !image.isAlive(),
                            "das Schwert zerschlägt das Schwertbild nicht");
                    check(helper, cleanup, !gateOpen(level, c), "das Tor ist schon nach der ersten Kammer offen");
                    teleport(player, c.offset(MirrorHall.Room.NORTH.cx(), 0, MirrorHall.Room.NORTH.cz() + 2));
                })
                .thenWaitUntil(() -> helper.assertTrue(images(level, hall).size() == 1, "in der Nordkammer tritt kein Spiegelbild heraus"))
                .thenExecute(() -> {
                    MirrorImageEntity image = images(level, hall).getFirst();
                    check(helper, cleanup, strike(level, player, image, image.getMainHandItem().copy(), 1000.0f) && !image.isAlive(),
                            "das Nordbild fällt nicht mit seinem eigenen Gegenstand (" + image.getMainHandItem() + ")");
                    check(helper, cleanup, !gateOpen(level, c), "das Tor ist schon nach der zweiten Kammer offen");
                    teleport(player, c.offset(MirrorHall.Room.EAST.cx(), 0, MirrorHall.Room.EAST.cz() - 2));
                })
                .thenWaitUntil(() -> helper.assertTrue(images(level, hall).size() == 2, "in der Ostkammer treten keine zwei Spiegelbilder heraus"))
                .thenExecute(() -> {
                    List<? extends MirrorImageEntity> two = images(level, hall);
                    Set<Item> held = new HashSet<>();
                    two.forEach(image -> held.add(image.getMainHandItem().getItem()));
                    check(helper, cleanup, held.equals(Set.of(Items.IRON_SWORD, Items.WOODEN_SHOVEL)),
                            "die beiden Ostbilder führen nicht Schwert und Schaufel, sondern " + held);
                    MirrorImageEntity first = two.get(0);
                    MirrorImageEntity second = two.get(1);
                    check(helper, cleanup, strike(level, player, first, first.getMainHandItem().copy(), 1000.0f) && !first.isAlive(),
                            "das erste Ostbild fällt nicht");
                    check(helper, cleanup, !gateOpen(level, c), "das Tor öffnet sich, obwohl noch ein Spiegelbild steht");
                    check(helper, cleanup, strike(level, player, second, second.getMainHandItem().copy(), 1000.0f) && !second.isAlive(),
                            "das zweite Ostbild fällt nicht");
                    check(helper, cleanup, gateOpen(level, c), "das Spiegeltor zerspringt nicht");
                    // der Schatz
                    teleport(player, c.offset(2, 0, 0));
                    ItemStack sword = player.getMainHandItem();
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    use(player, level, c.offset(MirrorHall.TREASURE_CHEST));
                    player.closeContainer();
                    player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                    check(helper, cleanup, hall.looted(), "die Schatztruhe gilt nicht als geöffnet");
                    check(helper, cleanup, level.getBlockEntity(c.offset(MirrorHall.TREASURE_CHEST)) instanceof ChestBlockEntity chest && !chest.isEmpty(),
                            "die Schatztruhe ist leer");
                    // guter Lohn: der Schatz wird nicht ausgedünnt wie andere Truhen – das verzauberte Buch liegt immer darin
                    check(helper, cleanup, level.getBlockEntity(c.offset(MirrorHall.TREASURE_CHEST)) instanceof ChestBlockEntity full
                            && full.hasAnyMatching(stack -> stack.is(Items.ENCHANTED_BOOK)), "in der Schatztruhe fehlt das verzauberte Buch");
                    check(helper, cleanup, done(player, "adventure/mirror_treasure"), "kein Fortschritt für den Schatz");
                    // heim durch den Rückspiegel der Schatzkammer
                    use(player, level, c.offset(MirrorHall.TREASURE_MIRROR));
                    check(helper, cleanup, near(player, front), "nicht vor den alten Spiegel heimgekehrt, sondern nach "
                            + player.blockPosition().toShortString());
                    check(helper, cleanup, level.getBlockState(mirror).getValue(MirrorBlock.CRACKED)
                            && level.getBlockState(mirror.above()).getValue(MirrorBlock.CRACKED), "der alte Spiegel hat keinen Sprung");
                    use(player, level, mirror);
                    check(helper, cleanup, near(player, front), "durch den Spiegel mit Sprung geht es doch hindurch");
                    cleanup.run();
                })
                .thenSucceed();
    }

    private static void check(GameTestHelper helper, Runnable cleanup, boolean ok, String problem) {
        if (!ok) {
            cleanup.run();
            helper.fail(problem);
        }
    }
}
