package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.ModGameTests.TEST_FUNCTIONS;

import com.mojang.serialization.DynamicOps;
import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.architect.WonderSite;
import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals;
import io.github.sirschrolli.kingdomsatwar.gardens.Bloom;
import io.github.sirschrolli.kingdomsatwar.gardens.ButterfliesEntity;
import io.github.sirschrolli.kingdomsatwar.gardens.Garden;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenBook;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenPlan;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenSites;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenTalk;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenTestAccess;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Hängenden Gärten (seit 2.0): Das Wasser bleibt, wo es hingehört, jedes Beet ist zu erreichen, und was man der Gärtnerin bringt, blüht. */
public final class TerraceGameTests {
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILD = test("terrace_build", TerraceGameTests::build);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOOM = test("terrace_bloom", TerraceGameTests::bloom);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TALK = test("terrace_talk", TerraceGameTests::talk);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GIFTS = test("terrace_gifts", TerraceGameTests::gifts);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOWN = test("terrace_town", TerraceGameTests::town);

    private TerraceGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, BUILD, "terrace_build", 900);
        TownGameTests.own(event, BLOOM, "terrace_bloom", 4000);
        TownGameTests.own(event, TALK, "terrace_talk", 900);
        TownGameTests.own(event, GIFTS, "terrace_gifts", 900);
        TownGameTests.own(event, TOWN, "terrace_town", 900);
    }

    // =====================================================================================
    // Der Platz
    // =====================================================================================

    /** Ein Feld weit draußen, auf dem die Gärten stehen. */
    private record Plot(ServerLevel level, Town.Building building, WonderSite site, UUID id, List<long[]> chunks) {
        Garden garden() {
            return GardenSites.open(this.level, this.id, this.building);
        }

        boolean loaded() {
            for (long[] c : this.chunks) {
                if (!this.level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack((int) c[0], (int) c[1]))) {
                    return false;
                }
            }
            return true;
        }

        AABB area() {
            return new AABB(this.building.origin()).inflate(48.0);
        }

        <T extends Entity> List<T> all(Class<T> type) {
            return this.level.getEntitiesOfClass(type, this.area(), Entity::isAlive);
        }

        void close() {
            GardenSites.shut(this.id);
            this.level.getEntitiesOfClass(Entity.class, this.area(), e -> !(e instanceof Player)).forEach(Entity::discard);
            for (long[] c : this.chunks) {
                this.level.setChunkForced((int) c[0], (int) c[1], false);
            }
        }
    }

    private static Plot field(GameTestHelper helper, int slot, Rotation rotation, int half) {
        ServerLevel level = helper.getLevel();
        BlockPos base = ModGameTests.anchor(helper);
        BlockPos origin = new BlockPos(base.getX() - 9000 - slot * 400, 150, base.getZ() + 12_000);
        List<long[]> chunks = new ArrayList<>();
        for (int cx = (origin.getX() - half) >> 4; cx <= (origin.getX() + half) >> 4; cx++) {
            for (int cz = (origin.getZ() - half) >> 4; cz <= (origin.getZ() + half) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
                chunks.add(new long[] {cx, cz});
            }
        }
        Town.Building building = new Town.Building(BuildingType.HANGING_GARDENS, origin, rotation, 0, Optional.of(WonderPlans.GARDENS), 0);
        return new Plot(level, building, new WonderSite(building), UUID.randomUUID(), chunks);
    }

    private static void floor(Plot plot, int half) {
        for (BlockPos pos : BlockPos.betweenClosed(plot.building.origin().offset(-half, -2, -half), plot.building.origin().offset(half, -1, half))) {
            plot.level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static Plot plot(GameTestHelper helper, int slot, Rotation rotation) {
        Plot plot = field(helper, slot, rotation, 46);
        floor(plot, 44);
        WonderPlans.blueprint(WonderPlans.GARDENS).placeAll(plot.level, plot.building.origin(), rotation);
        return plot;
    }

    private static void loaded(GameTestHelper helper, Plot plot, Runnable then) {
        ModGameTests.await(helper, () -> ModGameTests.awaitLoading(plot.loaded()), 400, () -> "Die Chunks der Gärten laden nicht", then);
    }

    private static ServerPlayer player(GameTestHelper helper, Plot plot, Vec3 local, int number) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-garten" + number, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        Vec3 at = plot.site.at(local);
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.connection.resetPosition();
        helper.onEachTick(() -> {
            if (!player.isRemoved()) {
                player.doTick();
            }
        });
        return player;
    }

    private static void finish(GameTestHelper helper, Plot plot, ServerPlayer... players) {
        plot.close();
        TownGameTests.leave(helper, players);
        helper.succeed();
    }

    // =====================================================================================
    // Prüfungen
    // =====================================================================================

    /** Gedreht hingestellt: nichts fällt ab, das Wasser läuft nicht in die Grotte und nicht auf den Platz, jedes Beet hat Erde, und sie kommt überall hin. */
    private static void build(GameTestHelper helper) {
        Plot plot = plot(helper, 1, Rotation.CLOCKWISE_90);
        loaded(helper, plot, () -> helper.runAfterDelay(160, () -> {
            StagePlan plan = StagePlan.of(WonderPlans.GARDENS);
            List<String> wet = new ArrayList<>();
            int planned = 0;
            for (int x = -25; x <= 25; x++) {
                for (int z = -33; z <= 23; z++) {
                    for (int y = 0; y <= 24; y++) {
                        boolean water = !plot.level.getFluidState(plot.site.block(x, y, z)).isEmpty();
                        if (!plan.at(x, y, z).getFluidState().isEmpty()) {
                            planned++;
                        } else if (water && !(y >= 20 && y <= 22 && Math.abs(x) <= 1 && Math.abs(z - 8) <= 1)) {          // (oben quillt es aus dem Stein)
                            wet.add(x + "/" + y + "/" + z);
                        }
                    }
                }
            }
            helper.assertTrue(planned > 200 && wet.isEmpty(), "Das Wasser läuft weg (" + wet.size() + " von " + planned + "): " + wet.subList(0, Math.min(12, wet.size())));
            helper.assertTrue(plot.all(ItemEntity.class).isEmpty(), "Es fällt etwas ab: " + plot.all(ItemEntity.class).stream().map(i -> i.getItem() + " bei " + plot.site.from(i.position())).limit(6).toList());
            helper.assertTrue(GardenPlan.beds().size() == 20 && Bloom.ALL.size() == 20, "Nicht zwanzig Beete");
            helper.assertTrue(GardenPlan.benches().size() >= 8, "Zu wenige Bänke: " + GardenPlan.benches().size());
            for (int x : new int[] {-12, -11, 11, 12}) {
                for (int z = -20; z <= -12; z++) {
                    helper.assertTrue(plan.at(x, 0, z).isAir() && plan.at(x, 1, z).isAir() && plan.at(x, 2, z).isAir() && plan.at(x, 3, z).isAir() == (z >= -12), "Der Gang in die Grotte ist bei " + x + "/" + z + " zu oder oben offen");
                }
            }
            Garden garden = plot.garden();
            ServerPlayer guest = player(helper, plot, new Vec3(0.0, 0.05, -29.5), 1);
            ModGameTests.await(helper, () -> garden.gardener() != null && garden.gardener().onGround(), 100, () -> "Es kommt keine Gärtnerin", () -> {
                GardenerEntity who = garden.gardener();
                for (Bloom bloom : Bloom.ALL) {
                    GardenPlan.Bed bed = GardenPlan.beds().get(bloom.ordinal());
                    for (BlockPos cell : bed.cells()) {
                        BlockPos pos = plot.site.block(cell.getX(), cell.getY(), cell.getZ());
                        helper.assertTrue(plot.level.getBlockState(pos).isAir() && plot.level.getBlockState(pos.below()).is(Blocks.COARSE_DIRT), bloom + ": Dort ist kein Beet: " + plot.level.getBlockState(pos));
                    }
                    Vec3 at = plot.site.at(bed.stand());
                    Path path = who.getNavigation().createPath(BlockPos.containing(at.x, at.y + 0.1, at.z), 1);
                    helper.assertTrue(path != null && path.canReach(), bloom + ": Zu diesem Beet kommt sie nicht, sie müsste nach " + bed.stand());
                }
                finish(helper, plot, guest);
            });
        }));
    }

    /** Drei Blumen: eine gewöhnliche, eine hohe und eine, die gerade die Augen zuhat. Sie pflanzt sie ein, es duftet, und was jemand ausreißt, wächst nach. */
    private static void bloom(GameTestHelper helper) {
        Plot plot = plot(helper, 2, Rotation.COUNTERCLOCKWISE_90);
        loaded(helper, plot, () -> {
            Garden garden = plot.garden();
            ServerPlayer player = player(helper, plot, new Vec3(-4.0, 5.05, -16.0), 2);
            MinecraftServer server = plot.level.getServer();
            ModGameTests.await(helper, () -> garden.gardener() != null, 100, () -> "Es kommt keine Gärtnerin", () -> {
                helper.assertTrue(player.getEffect(HangingGardens.SCENT) == null, "Es duftet, obwohl nichts blüht");
                int before = Reputation.points(player);
                GardenTestAccess.give(garden, player, Bloom.LAVENDER);
                GardenTestAccess.give(garden, player, Bloom.SUNFLOWER);
                GardenTestAccess.give(garden, player, Bloom.EYEBLOSSOM);
                ModGameTests.await(helper, () -> garden.count() == 3, 3000, () -> "Sie pflanzt nicht, es blühen " + garden.count() + ", sie steht bei "
                        + plot.site.from(garden.gardener().position()) + " und macht " + garden.gardener().posture(), () -> {
                    for (Bloom bloom : List.of(Bloom.LAVENDER, Bloom.SUNFLOWER, Bloom.EYEBLOSSOM)) {
                        for (BlockPos cell : GardenPlan.beds().get(bloom.ordinal()).cells()) {
                            BlockPos pos = plot.site.block(cell.getX(), cell.getY(), cell.getZ());
                            helper.assertTrue(bloom.grows(plot.level.getBlockState(pos)), bloom + " fehlt im Beet: " + plot.level.getBlockState(pos));
                            helper.assertTrue(!bloom.tall() || plot.level.getBlockState(pos.above()).is(bloom.block()), bloom + " hat keine Blüte oben");
                        }
                    }
                    GardenBook book = GardenBook.of(server);
                    helper.assertTrue(book.grown(plot.id).get(Bloom.LAVENDER).id().equals(player.getUUID()), "Im Herbarium steht ein anderer");
                    helper.assertValueEqual(Reputation.points(player) - before, 12, "Ansehen für drei Blumen");
                    DynamicOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                    GardenBook again = GardenBook.CODEC.parse(ops, GardenBook.CODEC.encodeStart(ops, book).getOrThrow()).getOrThrow();
                    helper.assertValueEqual(again.mask(plot.id), book.mask(plot.id), "Nach dem Laden fehlen Blumen");
                    helper.assertTrue(plot.all(ButterfliesEntity.class).size() == 1 && plot.all(ButterfliesEntity.class).getFirst().blooms() == book.mask(plot.id), "Die Falter wissen nichts davon");
                    // jemand reißt eine aus
                    BlockPos torn = plot.site.block(GardenPlan.beds().get(0).x(), GardenPlan.beds().get(0).y(), GardenPlan.beds().get(0).z());
                    plot.level.setBlock(torn, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    ModGameTests.await(helper, () -> player.getEffect(HangingGardens.SCENT) != null && Bloom.LAVENDER.grows(plot.level.getBlockState(torn)), 200,
                            () -> "Es duftet nicht, oder es wächst nichts nach: " + player.getEffect(HangingGardens.SCENT) + ", " + plot.level.getBlockState(torn), () -> {
                                player.setHealth(10.0f);
                                ModGameTests.await(helper, () -> player.getHealth() >= 11.0f, 400, () -> "Der Duft heilt nicht: " + player.getHealth(), () -> finish(helper, plot, player));
                            });
                });
            });
        });
    }

    /** Alle zwanzig halten sich in ihren Beeten; dazu, was man mit ihr redet: Strauß erst ab drei Arten und einmal am Tag, die Krone erst, wenn alle blühen, und nur für den, der etwas gebracht hat. */
    private static void talk(GameTestHelper helper) {
        Plot plot = plot(helper, 3, Rotation.NONE);
        loaded(helper, plot, () -> {
            Garden garden = plot.garden();
            ServerPlayer player = player(helper, plot, new Vec3(0.0, 0.05, -29.0), 3);
            ServerPlayer idle = player(helper, plot, new Vec3(2.0, 0.05, -30.0), 4);
            long day = PlayerRealms.day(plot.level.getServer());
            ModGameTests.await(helper, () -> garden.gardener() != null, 100, () -> "Es kommt keine Gärtnerin", () -> {
                GardenerEntity who = garden.gardener();
                // leer: 0 das Herbarium, 1 der Strauß (geht noch nicht), 2 wo, 3 der Duft
                GardenTalk.open(player, who);
                who.answered(player, 1);
                helper.assertValueEqual(player.getInventory().countItem(HangingGardens.BOUQUET.get()), 0, "Ein Strauß aus lauter leeren Beeten");
                GardenTestAccess.fill(garden, Bloom.ALL.subList(0, 3), "jemand");
                // sie nimmt die Blume aus der Tasche (die erste Antwort), aber keine, die sie schon hat
                player.getInventory().add(new ItemStack(Bloom.LAVENDER.block(), 3));
                player.getInventory().add(new ItemStack(Blocks.CLOSED_EYEBLOSSOM, 3));
                GardenTalk.open(player, who);
                who.answered(player, 0);
                helper.assertTrue(player.getInventory().countItem(Blocks.CLOSED_EYEBLOSSOM.asItem()) == 2 && player.getInventory().countItem(Bloom.LAVENDER.block().asItem()) == 3,
                        "Sie nimmt die falsche Blume: " + player.getInventory().countItem(Blocks.CLOSED_EYEBLOSSOM.asItem()));
                helper.assertTrue(GardenTestAccess.planting(garden), "Sie will sie nicht einpflanzen");
                GardenTestAccess.clear(garden);
                GardenTestAccess.fill(garden, Bloom.ALL, "jemand");
                for (Bloom bloom : Bloom.ALL) {
                    for (BlockPos cell : GardenPlan.beds().get(bloom.ordinal()).cells()) {
                        BlockPos pos = plot.site.block(cell.getX(), cell.getY(), cell.getZ());
                        helper.assertTrue(plot.level.getBlockState(pos).canSurvive(plot.level, pos), bloom + " hält sich hier nicht");
                    }
                }
                player.getInventory().clearContent();
                // jetzt ist der Strauß die zweite Antwort; ein zweites Mal am selben Tag gibt es keinen
                GardenTalk.open(player, who);
                who.answered(player, 1);
                GardenTalk.open(player, who);
                who.answered(player, 1);
                helper.assertValueEqual(player.getInventory().countItem(HangingGardens.BOUQUET.get()), 1, "Sträuße am ersten Tag");
                helper.assertTrue(GardenTestAccess.bouquetToday(plot.level, player.getUUID(), day), "Sie hat es sich nicht gemerkt");
                // alle blühen, aber er hat nichts gebracht: keine Krone
                GardenTalk.open(player, who);
                who.answered(player, 0);
                helper.assertValueEqual(player.getInventory().countItem(HangingGardens.CROWN.get()), 0, "Eine Krone für nichts");
                GardenTestAccess.credit(garden, Bloom.LAVENDER, player);
                GardenTalk.open(player, who);
                who.answered(player, 0);
                GardenTalk.open(player, who);
                who.answered(player, 0);
                helper.assertValueEqual(player.getInventory().countItem(HangingGardens.CROWN.get()), 1, "Blütenkronen");
                helper.assertTrue(GardenTestAccess.crowned(plot.level, player.getUUID()) && !GardenTestAccess.crowned(plot.level, idle.getUUID()), "Die Krone steht beim Falschen");
                helper.assertTrue(GardenTestAccess.book(garden).givers().stream().noneMatch(String::isEmpty), "Im Herbarium ist noch ein Platz leer");
                finish(helper, plot, player, idle);
            });
        });
    }

    /** Wem man den Strauß schenkt und was die Krone bewirkt. */
    private static void gifts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Plot plot = field(helper, 4, Rotation.NONE, 20);
        floor(plot, 16);
        loaded(helper, plot, () -> {
            Vec3 middle = Vec3.atBottomCenterOf(plot.building.origin());
            ServerPlayer giver = player(helper, plot, Vec3.ZERO, 5);
            ServerPlayer friend = player(helper, plot, Vec3.ZERO, 6);
            for (ServerPlayer p : new ServerPlayer[] {giver, friend}) {
                p.snapTo(middle.x + (p == giver ? 0.0 : 2.0), middle.y, middle.z, 0.0f, 0.0f);
                p.connection.resetPosition();
            }
            RealmEnvoyEntity envoy = Envoys.REALM_ENVOY.get().create(level, EntitySpawnReason.EVENT);
            envoy.snapTo(middle.x, middle.y, middle.z + 2.0, 0.0f, 0.0f);
            level.addFreshEntity(envoy);
            VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.EVENT);
            villager.snapTo(middle.x - 2.0, middle.y, middle.z, 0.0f, 0.0f);
            level.addFreshEntity(villager);
            giver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HangingGardens.BOUQUET.get(), 6));
            Goodwill.set(level, envoy.realm(), giver.getUUID(), 0);
            // über den gewöhnlichen Weg: Ein Klick auf den Gesandten öffnet mit einem Strauß nicht das Fenster
            giver.interactOn(envoy, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(left(giver) == 5 && Goodwill.of(level, envoy.realm(), giver.getUUID()) == 5, "Der Gesandte nimmt keine Blumen: " + left(giver) + ", "
                    + Goodwill.of(level, envoy.realm(), giver.getUUID()));
            giver.interactOn(envoy, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(left(giver) == 5 && Goodwill.of(level, envoy.realm(), giver.getUUID()) == 5, "Zweimal am Tag");
            int before = Reputation.points(giver);
            giver.interactOn(villager, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(left(giver) == 4 && Reputation.points(giver) == before + 4, "Der Dorfbewohner freut sich nicht: " + left(giver) + ", " + (Reputation.points(giver) - before));
            giver.interactOn(friend, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(left(giver) == 3 && friend.hasEffect(HangingGardens.SCENT) && giver.hasEffect(HangingGardens.SCENT), "Der Freund riecht nichts");
            giver.removeAllEffects();
            friend.removeAllEffects();
            friend.setItemSlot(EquipmentSlot.HEAD, new ItemStack(HangingGardens.CROWN.get()));
            Bee bee = EntityTypes.BEE.create(level, EntitySpawnReason.EVENT);
            bee.snapTo(middle.x + 1.0, middle.y + 1.0, middle.z + 1.0, 0.0f, 0.0f);
            level.addFreshEntity(bee);
            bee.setTarget(friend);
            helper.assertTrue(bee.getTarget() == null, "Die Biene sticht eine Blume");
            bee.setTarget(giver);
            helper.assertTrue(bee.getTarget() == giver, "Die Biene sticht niemanden mehr");
            bee.discard();
            ModGameTests.await(helper, () -> friend.hasEffect(HangingGardens.SCENT) && !giver.hasEffect(HangingGardens.SCENT) && friend.getMaxHealth() == 24.0f, 100,
                    () -> "Die Krone duftet nicht: " + friend.getMaxHealth(), () -> finish(helper, plot, giver, friend));
        });
    }

    private static int left(ServerPlayer giver) {
        return giver.getInventory().countItem(HangingGardens.BOUQUET.get());
    }

    /** In einer Stadt: Man darf sie bauen, aber nur einmal, und am Abend wissen die Leute, wo die Bänke stehen. */
    private static void town(GameTestHelper helper) {
        Plot plot = field(helper, 5, Rotation.NONE, 76);
        ServerLevel level = plot.level;
        MinecraftServer server = level.getServer();
        BlockPos origin = plot.building.origin();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-64, -3, -44), origin.offset(40, -1, 44))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        ServerPlayer owner = player(helper, plot, new Vec3(-46.0, 0.05, 2.0), 7);
        loaded(helper, plot, () -> {
            Town town = TownGameTests.found(helper, owner, helper.relativePos(origin.offset(-50, 0, 0)));
            helper.assertValueEqual(TownManager.check(level, town, BuildingType.HANGING_GARDENS, 0, origin, Rotation.NONE), TownManager.PlaceResult.TIER, "Ein Lager baut Gärten");
            for (int i = 0; i < TownTier.CITY.residents(); i++) {
                helper.assertTrue(TownManager.spawnCitizen(level, town, Profession.BUILDER) != null, "Bürger Nr. " + (i + 1));
            }
            helper.assertValueEqual(TownManager.check(level, town, BuildingType.HANGING_GARDENS, 0, origin, Rotation.NONE), TownManager.PlaceResult.PLACED, "Die Stadt darf nicht bauen");
            helper.assertTrue(GardenSites.benches(town).isEmpty() && GardenSites.stroll(town, level.getRandom()) == null, "Bänke ohne Gärten");
            TownManager.buildInstantly(level, town, BuildingType.HANGING_GARDENS, origin, Rotation.NONE);
            helper.assertValueEqual(TownManager.check(level, town, BuildingType.HANGING_GARDENS, 0, origin, Rotation.NONE), TownManager.PlaceResult.ONLY_ONE, "Zweimal dasselbe Wunder");
            helper.assertTrue(town.count(BuildingType.HANGING_GARDENS) == 1, "Sie stehen nicht im Buch der Siedlung");
            List<BlockPos> benches = GardenSites.benches(town);
            helper.assertTrue(benches.size() == GardenPlan.benches().size() && benches.stream().allMatch(b -> level.getBlockState(b).getBlock() instanceof SeatBlock), "Die Bänke stehen woanders: " + benches);
            for (int i = 0; i < 40; i++) {
                BlockPos spot = GardenSites.stroll(town, level.getRandom());
                helper.assertTrue(spot != null && VillagerGoals.standable(level, spot), "Dort kann niemand spazieren: " + (spot == null ? null : plot.site.from(Vec3.atBottomCenterOf(spot))));
            }
            ModGameTests.await(helper, () -> GardenSites.of(town.id()) != null && GardenSites.of(town.id()).gardener() != null, 120, () -> "Es kommt keine Gärtnerin in die Stadt", () -> {
                TownManager.disband(server, town);
                GardenSites.shut(town.id());
                finish(helper, plot, owner);
            });
        });
    }
}
