package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.fishing.FishingContest;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.SeasonCalendar;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.season.Thaw;
import io.github.sirschrolli.kingdomsatwar.urmeer.SinkingBoats;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu den Wünschen für Version 1.1, was die Welt angeht: Tauwetter, lange Jahreszeiten, Spawner bei Licht, keine Boote im Urmeer. Sie stellen den Tag der Jahreszeiten und laufen darum in einem
 * eigenen Durchgang.
 */
final class Fix11WeltGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> THAW =
            ModGameTests.TEST_FUNCTIONS.register("fix11_thaw", () -> Fix11WeltGameTests::thaw);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CALENDAR =
            ModGameTests.TEST_FUNCTIONS.register("fix11_season_length", () -> Fix11WeltGameTests::calendar);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPAWNERS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_lit_spawners", () -> Fix11WeltGameTests::spawners);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOATS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_sinking_boats", () -> Fix11WeltGameTests::boats);

    private Fix11WeltGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id("fix11_welt"));
        for (var test : List.of(THAW, CALENDAR, SPAWNERS, BOATS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /**
     * Ein Truhenboot geht unter: Erst läuft es voll und trägt noch, dann wirft es ab, wer darin sitzt, sinkt und zerbricht – und alles, was in
     * der Truhe lag, treibt danach als Gegenstand herum. Zu Wasser lassen darf man Boote überall, nur nicht im Urmeer.
     */
    private static void boats(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // (das Becken bleibt in der Arena, aber was oben treibt, ragt darüber hinaus)
        AABB around = AABB.encapsulatingFullBlocks(helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(8, 9, 8)));
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 4, 8)) {
            boolean wall = pos.getX() == 0 || pos.getX() == 8 || pos.getZ() == 0 || pos.getZ() == 8 || pos.getY() == 0;
            helper.setBlock(pos, wall ? Blocks.STONE : Blocks.WATER);
        }
        ChestBoat boat = helper.spawn(EntityTypes.OAK_CHEST_BOAT, new BlockPos(4, 5, 4));
        boat.setItem(0, new ItemStack(Items.DIAMOND, 64));
        boat.setItem(5, new ItemStack(Items.EMERALD, 17));
        boat.setItem(26, new ItemStack(Items.IRON_SWORD));
        Mob rider = helper.spawn(ModEntities.FARM_PIG.get(), new BlockPos(4, 6, 4));
        helper.assertTrue(rider.startRiding(boat, true, false), "Das Schwein steigt nicht ein");

        ServerLevel sea = level.getServer().getLevel(UrmeerDimension.LEVEL);
        helper.assertTrue(refused(sea) && !refused(level), "Boote lassen sich im Urmeer setzen oder in der Oberwelt nicht");

        double[] height = new double[2];
        int[] ticks = new int[1];
        List<String> problems = new ArrayList<>();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(level.getFluidState(boat.blockPosition()).is(FluidTags.WATER) && boat.hasPassenger(rider), "Das Boot schwimmt nicht: " + boat.position());
            height[0] = boat.getY();
            // (jeden Tick einmal, bis alles stimmt)
            helper.succeedWhen(() -> {
                if (!boat.isRemoved()) {
                    height[1] = boat.getY();
                    SinkingBoats.sink(level, boat);
                    if (++ticks[0] == SinkingBoats.FILLING - 5 && !(boat.hasPassenger(rider) && boat.getY() > height[0] - 0.8)) {
                        problems.add("Das Boot sinkt, bevor es vollgelaufen ist");
                    }
                    if (ticks[0] == SinkingBoats.FILLING + 3 && (boat.hasPassenger(rider) || rider.startRiding(boat, true, false))) {
                        problems.add("Im sinkenden Boot sitzt noch jemand");
                    }
                }
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.assertTrue(boat.isRemoved(), "Das Boot ist nach " + ticks[0] + " Ticks noch da");
                helper.assertTrue(height[1] < height[0] - 1.5, "Das Boot ist nicht gesunken: von " + height[0] + " auf " + height[1]);
                helper.assertTrue(rider.isAlive(), "Das Schwein ist mit untergegangen");
                Map<Item, Integer> found = new HashMap<>();
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, around)) {
                    found.merge(item.getItem().getItem(), item.getItem().getCount(), Integer::sum);
                    helper.assertTrue(item.getY() > height[0] - 1.5, item.getItem() + " treibt nicht oben");
                }
                helper.assertTrue(found.getOrDefault(Items.DIAMOND, 0) == 64 && found.getOrDefault(Items.EMERALD, 0) == 17
                        && found.getOrDefault(Items.IRON_SWORD, 0) == 1 && found.getOrDefault(Items.CHEST, 0) == 1, "Aus der Truhe fehlt etwas: " + found);
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(Entity::discard);
                rider.discard();
                for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 4, 8)) {
                    helper.setBlock(pos, Blocks.AIR);
                }
            });
        });
    }

    /** Darf jemand in dieser Welt kein Boot setzen? */
    private static boolean refused(ServerLevel level) {
        Player player = new Player(level, new GameProfile(UUID.randomUUID(), "test-bootsmann")) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }

            @Override
            public boolean isClientAuthoritative() {
                return false;
            }
        };
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BAMBOO_RAFT));
        return NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND)).isCanceled();
    }

    /**
     * Ein Spawner ruft auch neben einem hellen Licht, Minecrafts Zombies wie unsere Wesen – von selbst erscheint dort niemand. Wer Wasser
     * braucht, kommt weiter nur im Wasser, und wer dort nicht hineingehört, nicht im Wasser.
     */
    private static void spawners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        helper.setBlock(2, 1, 4, Blocks.GLOWSTONE);
        helper.setBlock(6, 1, 6, Blocks.SPAWNER);
        for (BlockPos pos : BlockPos.betweenClosed(5, 1, 1, 7, 1, 3)) {
            helper.setBlock(pos, pos.getX() == 6 && pos.getZ() == 2 ? Blocks.WATER : Blocks.STONE);
        }
        BlockPos lit = helper.absolutePos(new BlockPos(3, 1, 4));
        BlockPos wet = helper.absolutePos(new BlockPos(6, 1, 2));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(level.getBrightness(LightLayer.BLOCK, lit) > 10, "Der Versuch taugt nichts: Licht " + level.getBrightness(LightLayer.BLOCK, lit));
            BaseSpawner spawner = ((SpawnerBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(6, 1, 6)))).getSpawner();
            for (EntityType<? extends Mob> type : List.of(EntityTypes.ZOMBIE, ModEntities.ZOMBIE.get(), ModEntities.SKELETON.get(), ModEntities.CAVE_SPIDER.get())) {
                String name = EntityType.getKey(type).toString();
                helper.assertFalse(SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, lit, level.getRandom()), name + " erscheint im Licht von selbst");
                helper.assertTrue(SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.SPAWNER, lit, level.getRandom()), "Der Spawner ruft im Licht nicht: " + name);
                Mob mob = type.create(level, EntitySpawnReason.SPAWNER);
                mob.snapTo(Vec3.atBottomCenterOf(lit));
                helper.assertTrue(EventHooks.checkSpawnPositionSpawner(mob, level, EntitySpawnReason.SPAWNER, new SpawnData(), spawner), name + " mag das Licht nicht");
                mob.snapTo(Vec3.atBottomCenterOf(wet));
                helper.assertFalse(EventHooks.checkSpawnPositionSpawner(mob, level, EntitySpawnReason.SPAWNER, new SpawnData(), spawner), name + " kommt im Wasser");
            }
            helper.assertFalse(SpawnPlacements.checkSpawnRules(ModEntities.GUARDIAN.get(), level, EntitySpawnReason.SPAWNER, lit, level.getRandom()),
                    "Ein Wächter erscheint an Land");
            for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 2, 8)) {
                helper.setBlock(pos, Blocks.AIR);
            }
            helper.succeed();
        });
    }

    /**
     * Die Jahreszeiten werden länger, aber in einer bestehenden Welt springt nichts: Es bleibt dieselbe Jahreszeit, und der gleiche Teil von
     * ihr ist vorbei (Tag 3 von 8 wird Tag 12 von 32). Eine neue Welt beginnt am ersten Frühlingstag. Der Kalender übersteht Speichern und
     * Senden, und jedes Fest wird gefeiert, gleich wie lang die Jahreszeiten sind.
     */
    private static void calendar(GameTestHelper helper) {
        SeasonCalendar old = SeasonCalendar.OLD;
        for (long today = 1; today < 200; today++) {
            Season season = old.season(today);
            int at = old.dayOf(today) + 1;
            SeasonCalendar now = old.withLength(32, today);
            helper.assertTrue(now.season(today) == season && now.dayOf(today) + 1 == at * 4,
                    "Tag " + today + ": aus " + season + " " + at + "/8 wird " + now.season(today) + " " + (now.dayOf(today) + 1) + "/32");
            long last = today + 32 - at * 4L;
            helper.assertTrue(now.season(last) == season && now.season(last + 1) == season.next() && now.dayOf(last + 1) == 0,
                    "Tag " + today + ": nach " + season + " geht es nicht mit " + season.next() + " weiter");
            for (int length : new int[] {4, 5, 7, 8, 31, 120}) {
                SeasonCalendar other = now.withLength(length, today);
                helper.assertTrue(other.days() == length && other.season(today) == season && other.withLength(length, today + 5) == other,
                        "Tag " + today + ": mit " + length + " Tagen springt " + season + " auf " + other.season(today));
            }
        }
        helper.assertTrue(old.withLength(32, 2).dayOf(2) + 1 == 12, "Aus Tag 3 von 8 wird nicht Tag 12 von 32");
        helper.assertTrue(old.withLength(32, 0).equals(new SeasonCalendar(32, 0)), "Eine neue Welt beginnt nicht am ersten Frühlingstag");

        SeasonCalendar sample = old.withLength(32, 21);
        var saved = SeasonCalendar.CODEC.codec().encodeStart(NbtOps.INSTANCE, sample).getOrThrow();
        helper.assertTrue(SeasonCalendar.CODEC.codec().parse(NbtOps.INSTANCE, saved).getOrThrow().equals(sample), "Gespeichert: " + saved);
        var buf = Unpooled.buffer();
        SeasonCalendar.STREAM_CODEC.encode(buf, sample);
        helper.assertTrue(SeasonCalendar.STREAM_CODEC.decode(buf).equals(sample) && !buf.isReadable(), "Der Kalender kommt anders an");
        // beim Start hat auch die Testwelt ihren Kalender bekommen
        SeasonCalendar here = helper.getLevel().getServer().overworld().getData(ModAttachments.SEASON_CALENDAR);
        helper.assertTrue(here.days() == Seasons.usual().days(), "Der Kalender der Testwelt: " + here);

        try {
            for (int length : new int[] {4, 5, 6, 7, 8, 9, 12, 32, 120}) {
                Seasons.calendar(new SeasonCalendar(length, 3));
                for (Festival festival : Festival.values()) {
                    long day = Festivals.next(0L, festival);
                    helper.assertTrue(day <= 4L * length + Seasons.MOON && Seasons.of(day) == festival.season(), length + " Tage: " + festival + " erst am Tag " + day);
                }
                for (long day = 0; day < 4L * length; day++) {
                    helper.assertTrue(Festivals.daysUntil(day) < Seasons.MOON && FishingContest.daysUntil(day) < Seasons.MOON,
                            length + " Tage: am Tag " + day + " über acht Tage bis zum nächsten Fest oder Wettbewerb");
                }
            }
        } finally {
            Seasons.calendar(Seasons.usual());
        }
        helper.succeed();
    }

    private static Biome biome(ServerLevel level, ResourceKey<Biome> key) {
        return level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
    }

    /** Lässt die Säulen von {@code size} mal {@code size} Blöcken einmal tauen, als läge dort {@code biome}. Gibt zurück, an wie vielen etwas geschmolzen ist. */
    private static int thaw(GameTestHelper helper, int size, boolean all, Biome biome) {
        int melted = 0;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                BlockPos at = helper.absolutePos(new BlockPos(x, 0, z));
                melted += Thaw.column(helper.getLevel(), helper.getLevel().getChunkAt(at), at.getX(), at.getZ(), all, biome) ? 1 : 0;
            }
        }
        return melted;
    }

    private static int count(GameTestHelper helper, int size, Block block) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, size - 1, 8, size - 1)) {
            count += helper.getBlockState(pos).is(block) ? 1 : 0;
        }
        return count;
    }

    /**
     * Ist der Winter vorbei, ist ein frisch geladenes Stück Land auf einen Schlag frei: hoher Schnee, Schnee unter Laub, der Teich – und das
     * Gras darunter ist wieder grün. Schneeblöcke, Packeis, Blaueis, ein gebauter Eisblock und ein Dach aus Eis bleiben, im Winter und im
     * ewigen Schnee bleibt alles. Was beim Tauen schon geladen ist, schmilzt nach und nach, aber binnen zehn Minuten.
     */
    private static void thaw(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Biome plains = biome(level, Biomes.PLAINS);
        int size = 9;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState().setValue(BlockStateProperties.SNOWY, true));
                helper.setBlock(x, 1, z, Blocks.SNOW);
            }
        }
        helper.setBlock(1, 1, 1, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8));
        // ein Teich in einer Mulde, zugefroren und verschneit
        for (BlockPos pos : BlockPos.betweenClosed(4, 1, 5, 8, 1, 7)) {
            helper.setBlock(pos, pos.getZ() == 6 && pos.getX() > 4 && pos.getX() < 8 ? Blocks.ICE : Blocks.STONE);
            helper.setBlock(pos.above(), Blocks.SNOW);
        }
        // Schnee unter einem Baum
        helper.setBlock(3, 5, 3, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        // was bleibt: ein gebauter Eisblock und das Eis, das nie schmilzt
        for (Block block : List.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK)) {
            int x = 1 + List.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK).indexOf(block) * 2;
            helper.setBlock(x, 1, 7, Blocks.STONE);
            helper.setBlock(x, 2, 7, block);
        }
        // und ein Dach aus Eis (darunter ist es trocken)
        for (BlockPos pos : BlockPos.betweenClosed(6, 4, 0, 8, 4, 2)) {
            helper.setBlock(pos, Blocks.ICE);
            helper.setBlock(pos.below(3), Blocks.AIR);
        }
        int snow = count(helper, size, Blocks.SNOW);
        try {
            Seasons.test(Seasons.days() * 3 + 1);
            helper.assertTrue(thaw(helper, size, true, plains) == 0, "Im Winter taut es");
            Seasons.test(Seasons.days() * 4 + 1);
            helper.assertTrue(thaw(helper, size, true, biome(level, Biomes.SNOWY_PLAINS)) == 0, "Der ewige Schnee taut");
            helper.assertTrue(thaw(helper, size, true, biome(level, Biomes.DESERT)) == 0, "Es taut, wo es keine Jahreszeiten gibt");
            thaw(helper, size, true, plains);
            helper.assertTrue(count(helper, size, Blocks.SNOW) == 0, "Es liegt noch Schnee: " + count(helper, size, Blocks.SNOW) + " von " + snow);
            helper.assertTrue(count(helper, size, Blocks.WATER) == 3, "Der Teich ist nicht aufgetaut: " + count(helper, size, Blocks.WATER) + " von 3");
            helper.assertFalse(helper.getBlockState(new BlockPos(3, 0, 3)).getValue(BlockStateProperties.SNOWY), "Unter dem Baum ist das Gras noch verschneit");
            helper.assertFalse(helper.getBlockState(new BlockPos(1, 0, 1)).getValue(BlockStateProperties.SNOWY), "Das Gras ist noch verschneit");
            helper.assertTrue(count(helper, size, Blocks.ICE) == 10 && count(helper, size, Blocks.PACKED_ICE) == 1 && count(helper, size, Blocks.BLUE_ICE) == 1
                    && count(helper, size, Blocks.SNOW_BLOCK) == 1, "Gebautes Eis, Packeis, Blaueis oder ein Schneeblock ist geschmolzen");
            for (BlockPos pos : BlockPos.betweenClosed(6, 4, 0, 8, 4, 2)) {
                helper.setBlock(pos, Blocks.AIR);
            }

            // nach und nach: alle zehn Sekunden kommt jede Säule einmal dran
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < 5; z++) {
                    helper.setBlock(x, 1, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + x % 3));
                }
            }
            for (int i = 0; i < 6; i++) {
                thaw(helper, size, false, plains);
            }
            int left = count(helper, size, Blocks.SNOW);
            helper.assertTrue(left > 5 && left < 45, "Nach einer Minute liegen noch " + left + " von 45");
            for (int i = 6; i < 60; i++) {
                thaw(helper, size, false, plains);
            }
            left = count(helper, size, Blocks.SNOW);
            helper.assertTrue(left <= 4, "Nach zehn Minuten liegen noch " + left + " von 45");
        } finally {
            Seasons.reset();
        }
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, size - 1, 5, size - 1)) {
            helper.setBlock(pos, Blocks.AIR);
        }
        helper.succeed();
    }
}
