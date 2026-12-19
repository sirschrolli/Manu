package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.trufflepig.TrufflePig;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das Trüffelschwein (3.4.7): Mit braunen Champignons zähmt man es; zahm folgt es seinem Herrn (oder bleibt sitzen) und gräbt an der
 * Wurzel eines Baums Trüffel aus, die es ihm überlässt – wild frisst es sie selbst. Wo es gegraben hat, bleibt Wurzelerde. Aus der
 * Trüffel wird ein Trüffelragout, das sättigt und heilt; auf dem Markt ist sie teuer. Es lebt in den Laub- und Birkenwäldern.
 */
final class TrufflePigGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAME =
            ModGameTests.TEST_FUNCTIONS.register("truffle_pig_tame", () -> TrufflePigGameTests::tame);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIND =
            ModGameTests.TEST_FUNCTIONS.register("truffle_pig_find", () -> TrufflePigGameTests::find);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WILD =
            ModGameTests.TEST_FUNCTIONS.register("truffle_pig_wild", () -> TrufflePigGameTests::wild);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RAGOUT =
            ModGameTests.TEST_FUNCTIONS.register("truffle_pig_ragout", () -> TrufflePigGameTests::ragout);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOREST =
            ModGameTests.TEST_FUNCTIONS.register("truffle_pig_forest", () -> TrufflePigGameTests::forest);

    private TrufflePigGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TAME, FIND, WILD, RAGOUT, FOREST)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
        player.setHealth(player.getMaxHealth());
        player.getInventory().clearContent();
        player.level().getChunkSource().move(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static TrufflePig pig(GameTestHelper helper, Vec3 rel) {
        ServerLevel level = helper.getLevel();
        TrufflePig pig = Legends.TRUFFLE_PIG.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(rel);
        pig.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        pig.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.SPAWN_ITEM_USE, null);
        pig.setPersistenceRequired();
        level.addFreshEntity(pig);
        return pig;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Gras in der ganzen Arena, in der Mitte eine kleine Eiche: der Stamm auf Erde, darüber eine Krone aus Laub. */
    private static void tree(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
            }
        }
        helper.setBlock(4, 0, 4, Blocks.DIRT);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(4, y, 4, Blocks.OAK_LOG);
        }
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                helper.setBlock(x, 4, z, leaves);
            }
        }
        helper.setBlock(4, 5, 4, leaves);
    }

    /** Die vier Stellen rings um den Stamm, an denen Trüffel wachsen können. */
    private static List<BlockPos> roots(GameTestHelper helper) {
        List<BlockPos> roots = new ArrayList<>();
        for (int[] d : new int[][] {{3, 4}, {5, 4}, {4, 3}, {4, 5}}) {
            roots.add(helper.absolutePos(new BlockPos(d[0], 0, d[1])));
        }
        return roots;
    }

    private static long dug(GameTestHelper helper) {
        return roots(helper).stream().filter(pos -> helper.getLevel().getBlockState(pos).is(Blocks.ROOTED_DIRT)).count();
    }

    private static List<ItemEntity> truffles(GameTestHelper helper) {
        AABB area = new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-2, -1, -2))),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(11, 8, 11))));
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, area, item -> item.getItem().is(Legends.TRUFFLE.get()));
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /**
     * Mit braunen Champignons zähmt man es (nicht jeder Pilz gelingt; der Erfolg „Der richtige Riecher“ kommt). Der Herr lässt es mit
     * leerer Hand sitzen – dann sucht es nicht – und wieder aufstehen. Ferkel zahmer Eltern gehören demselben Herrn und tragen die
     * Gestalt eines Elternteils.
     */
    private static void tame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TrufflePig pig = pig(helper, new Vec3(2.5, 1, 4.5));
        TrufflePig mate = pig(helper, new Vec3(6.5, 1, 4.5));
        ServerPlayer player = player(helper, "test-truffle-pig-tame", helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(!pig.isTame(), "Wild schon zahm");
            helper.assertTrue(pig.isFood(new ItemStack(Items.BROWN_MUSHROOM)), "Champignons sind kein Futter");
            helper.assertTrue(!pig.isFood(new ItemStack(Items.CARROT)), "Karotten zähmen es");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BROWN_MUSHROOM, 64));
            int tries = 0;
            while (!pig.isTame() && tries++ < 40) {
                pig.interact(player, InteractionHand.MAIN_HAND, pig.position());
            }
            helper.assertTrue(pig.isTame() && pig.isOwnedBy(player), "Nach " + tries + " Pilzen nicht zahm");
            helper.assertTrue(player.getMainHandItem().getCount() == 64 - tries, "Die Pilze werden nicht verfüttert");
            helper.assertTrue(done(player, "adventure/truffle_pig"), "Kein Erfolg „Der richtige Riecher“");
            // mit leerer Hand: sitzen bleiben – dann sucht es keine Trüffel
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            pig.interact(player, InteractionHand.MAIN_HAND, pig.position());
            helper.assertTrue(pig.isOrderedToSit(), "Es bleibt nicht sitzen");
            pig.sniffOut();
        }).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(pig.isInSittingPose(), "Es setzt sich nicht");
            helper.assertTrue(pig.truffleCooldown() == 0 && !pig.isDigging(), "Es sucht im Sitzen");
            pig.interact(player, InteractionHand.MAIN_HAND, pig.position());
            helper.assertTrue(!pig.isOrderedToSit(), "Es steht nicht wieder auf");
            // ein Ferkel zahmer Eltern
            mate.tame(player);
            TrufflePig baby = (TrufflePig) pig.getBreedOffspring(level, mate);
            helper.assertTrue(baby != null, "Kein Ferkel");
            helper.assertTrue(baby.isTame() && baby.isOwnedBy(player), "Das Ferkel gehört nicht dem Herrn der Eltern");
            helper.assertTrue(baby.getVariant() == pig.getVariant() || baby.getVariant() == mate.getVariant(), "Das Ferkel gleicht keinem Elternteil");
            baby.discard();
            leave(player);
            pig.discard();
            mate.discard();
        }).thenSucceed();
    }

    /**
     * Ein zahmes Schwein unter einem Baum: Es läuft zur Wurzel, wühlt und gräbt eine Trüffel aus, die es seinem Herrn überlässt (der
     * Erfolg „Schwarzes Gold“ kommt). Zurück bleibt Wurzelerde, dort wächst keine zweite; die nächste Suche dauert ein paar Minuten.
     */
    private static void find(GameTestHelper helper) {
        tree(helper);
        TrufflePig pig = pig(helper, new Vec3(1.5, 1, 1.5));
        ServerPlayer player = player(helper, "test-truffle-pig-find", helper.absoluteVec(new Vec3(7.5, 1, 7.5)));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            for (BlockPos root : roots(helper)) {
                helper.assertTrue(TrufflePig.isTruffleGround(helper.getLevel(), root), "An der Wurzel " + root + " wächst nichts");
            }
            helper.assertTrue(!TrufflePig.isTruffleGround(helper.getLevel(), helper.absolutePos(new BlockPos(1, 0, 1))),
                    "Trüffel fern von jedem Baum");
            pig.tame(player);
            pig.sniffOut();
        }).thenWaitUntil(() -> helper.assertTrue(pig.isDigging(), "Es wühlt nicht an der Wurzel"))
                .thenWaitUntil(() -> helper.assertTrue(!truffles(helper).isEmpty(), "Keine Trüffel ausgegraben")).thenExecute(() -> {
            helper.assertTrue(dug(helper) == 1, "Keine Wurzelerde, wo es gegraben hat (" + dug(helper) + ")");
            for (BlockPos root : roots(helper)) {
                if (helper.getLevel().getBlockState(root).is(Blocks.ROOTED_DIRT)) {
                    helper.assertTrue(!TrufflePig.isTruffleGround(helper.getLevel(), root), "Am selben Fleck wächst gleich die nächste");
                }
            }
            helper.assertTrue(done(player, "adventure/truffle_find"), "Kein Erfolg „Schwarzes Gold“");
            helper.assertTrue(pig.truffleCooldown() >= 2000 && pig.truffleCooldown() <= 4800,
                    "Die nächste Suche kommt nicht nach ein paar Minuten: " + pig.truffleCooldown());
        }).thenWaitUntil(() -> helper.assertTrue(!pig.isDigging(), "Es wühlt weiter")).thenExecute(() -> {
            truffles(helper).forEach(ItemEntity::discard);
            leave(player);
            pig.discard();
        }).thenSucceed();
    }

    /**
     * Wild frisst es die Trüffel selbst: Es gräbt, aber nichts bleibt liegen – nur die Wurzelerde; danach sucht es lange nicht. Ein
     * Pfeiler aus Stämmen ohne Laub ist kein Baum, und auf Stein wächst nichts.
     */
    private static void wild(GameTestHelper helper) {
        tree(helper);
        // ein Pfeiler ohne Krone in der Ecke, daneben Stein
        helper.setBlock(1, 0, 7, Blocks.DIRT);
        helper.setBlock(1, 1, 7, Blocks.OAK_LOG);
        helper.setBlock(1, 2, 7, Blocks.OAK_LOG);
        helper.setBlock(2, 0, 7, Blocks.STONE);
        TrufflePig pig = pig(helper, new Vec3(7.5, 1, 1.5));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(!TrufflePig.isTruffleGround(helper.getLevel(), helper.absolutePos(new BlockPos(1, 0, 6))),
                    "Trüffel an einem Pfeiler ohne Laub");
            helper.assertTrue(!TrufflePig.isTruffleGround(helper.getLevel(), helper.absolutePos(new BlockPos(2, 0, 7))), "Trüffel im Stein");
            pig.sniffOut();
        }).thenWaitUntil(() -> helper.assertTrue(dug(helper) == 1, "Es gräbt nicht")).thenExecute(() -> {
            helper.assertTrue(truffles(helper).isEmpty(), "Ein wildes Schwein lässt die Trüffel liegen");
            // mindestens 4000 Ticks – seit dem Graben sind schon ein paar davon verstrichen
            helper.assertTrue(pig.truffleCooldown() >= 3960, "Wild sucht es gleich wieder: " + pig.truffleCooldown());
            pig.discard();
        }).thenSucceed();
    }

    /**
     * Trüffel, Champignon, Ofenkartoffel und eine Schüssel ergeben ein Trüffelragout: Es sättigt kräftig, heilt eine Weile und lässt
     * die Schüssel übrig (der Erfolg „Feinschmecker“ kommt). Auf dem Markt ist die Trüffel teuer.
     */
    private static void ragout(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ItemStack> grid = List.of(new ItemStack(Legends.TRUFFLE.get()), new ItemStack(Items.BROWN_MUSHROOM),
                new ItemStack(Items.BAKED_POTATO), new ItemStack(Items.BOWL));
        CraftingInput input = CraftingInput.of(2, 2, grid);
        ItemStack crafted = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(crafted.is(Legends.TRUFFLE_RAGOUT.get()), "Kein Trüffelragout aus den Zutaten: " + crafted);
        ServerPlayer player = player(helper, "test-truffle-pig-ragout", helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            player.getFoodData().setFoodLevel(0);
            player.removeAllEffects();
            ItemStack rest = new ItemStack(Legends.TRUFFLE_RAGOUT.get()).finishUsingItem(level, player);
            helper.assertTrue(player.getFoodData().getFoodLevel() == 10, "Das Ragout sättigt nicht: " + player.getFoodData().getFoodLevel());
            helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "Das Ragout heilt nicht");
            helper.assertTrue(rest.is(Items.BOWL), "Keine Schüssel übrig: " + rest);
            helper.assertTrue(done(player, "adventure/truffle_ragout"), "Kein Erfolg „Feinschmecker“");
            Item truffle = Legends.TRUFFLE.get();
            helper.assertTrue(new ItemStack(truffle).has(net.minecraft.core.component.DataComponents.FOOD), "Die Trüffel ist nicht essbar");
            MarketPrices.Lot lot = MarketPrices.lot(new ItemStack(truffle));
            MarketPrices.Lot beef = MarketPrices.lot(new ItemStack(Items.COOKED_BEEF));
            helper.assertTrue(lot != null && beef != null && lot.unit() > 1.5 * beef.unit(), "Die Trüffel ist auf dem Markt nicht teuer");
            helper.assertTrue(MarketPrices.lot(new ItemStack(Legends.TRUFFLE_RAGOUT.get())) != null, "Der Markt nimmt kein Ragout");
            leave(player);
        }).thenSucceed();
    }

    /** In den Laub- und Birkenwäldern lebt es (als Kreatur, einzeln oder zu zweit); jedes Mal eine der drei Gestalten. */
    private static void forest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Legends.TRUFFLE_PIG.get().getCategory() == MobCategory.CREATURE, "Falsche Gruppe");
        for (ResourceKey<Biome> key : List.of(Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.DARK_FOREST,
                Biomes.FLOWER_FOREST)) {
            Biome biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
            MobSpawnSettings spawns = biome.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
            helper.assertTrue(spawns.getMobsToSpawn(MobCategory.CREATURE).unwrap().stream()
                    .anyMatch(entry -> entry.value().type() == Legends.TRUFFLE_PIG.get()), key.identifier() + " ohne Trüffelschweine");
        }
        Biome plains = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS).value();
        helper.assertTrue(plains.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY)
                .getMobsToSpawn(MobCategory.CREATURE).unwrap().stream().noneMatch(entry -> entry.value().type() == Legends.TRUFFLE_PIG.get()),
                "Trüffelschweine in der Ebene");
        TrufflePig pig = pig(helper, new Vec3(4.5, 1, 4.5));
        pig.setNoAi(true);
        helper.assertTrue(pig.getVariant() >= 0 && pig.getVariant() < TrufflePig.VARIANTS, "Unbekannte Gestalt");
        helper.assertTrue(pig.canBeLeashed(), "Es lässt sich nicht an die Leine legen");
        helper.assertTrue(Legends.TRUFFLE_PIG_SPAWN_EGG.get() != null, "Kein Spawn-Ei");
        pig.discard();
        helper.succeed();
    }
}
