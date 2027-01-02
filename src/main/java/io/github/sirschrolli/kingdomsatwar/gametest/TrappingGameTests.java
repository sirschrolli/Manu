package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Hare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildFox;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageTrades;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Trapping;
import io.github.sirschrolli.kingdomsatwar.trapping.AnimalTrapBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.Prey;
import io.github.sirschrolli.kingdomsatwar.trapping.SnareBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.Traps;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Fallenstellers (3.7.6): die Schlinge (nur auf gewachsenem Boden; ein Hase, der hindurchläuft, bleibt hängen, der Mordshase
 * zerreißt sie; der Fang gibt Fleisch und Fell und „Fallensteller“), die Kastenfalle (Köder auslegen, Grünzeug fängt Hasen, Beeren Füchse;
 * den Fang nehmen oder geduckt lebend freilassen; ein Silberfuchs gibt „Silberfell“) samt den Waren des Gerbers, und wann Wild kommt:
 * nicht bei Fackelschein, nicht unter Dach, nicht wenn jemand daneben steht – sonst früher oder später.
 */
final class TrappingGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SNARE =
            ModGameTests.TEST_FUNCTIONS.register("traps_snare", () -> TrappingGameTests::snare);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOX =
            ModGameTests.TEST_FUNCTIONS.register("traps_box", () -> TrappingGameTests::box);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUIET =
            ModGameTests.TEST_FUNCTIONS.register("traps_quiet", () -> TrappingGameTests::quiet);

    private TrappingGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SNARE, BOX, QUIET)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static BlockHitResult hit(GameTestHelper helper, BlockPos relative) {
        BlockPos at = helper.absolutePos(relative);
        return new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
    }

    private static int count(ServerPlayer player, Item item) {
        int sum = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                sum += stack.getCount();
            }
        }
        return sum;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static Hare hare(GameTestHelper helper, BlockPos relative, Hare.Breed breed) {
        ServerLevel level = helper.getLevel();
        Hare hare = ModEntities.HARE.get().create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(hare != null, "Kein Hase");
        hare.setBreed(breed);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        hare.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        hare.setNoAi(true);
        level.addFreshEntity(hare);
        return hare;
    }

    /** Ist jemand (kein Zuschauer) näher als {@link Traps#SHY} an dieser Stelle? Dann bleibt das Wild ohnehin fern. */
    private static boolean crowded(ServerLevel level, BlockPos at) {
        return level.players().stream().anyMatch(p -> !p.isSpectator()
                && p.distanceToSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5) < Traps.SHY * Traps.SHY);
    }

    // =====================================================================================

    /**
     * Die Schlinge: Sie hält sich auf Gras, nicht auf Stein. Ein Feldhase, der hindurchläuft, bleibt hängen; den Fang nimmt man mit einem
     * Rechtsklick (ein rohes Kaninchen, ein Fell, „Fallensteller“), danach ist sie wieder leer gestellt – oder gerissen. Der Mordshase
     * zerreißt sie: übrig bleibt Schnur.
     */
    private static void snare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(2, 0, 2, Blocks.GRASS_BLOCK);
        helper.setBlock(6, 0, 2, Blocks.GRASS_BLOCK);
        BlockState snare = Trapping.SNARE.get().defaultBlockState();
        helper.assertTrue(snare.canSurvive(level, helper.absolutePos(new BlockPos(2, 1, 2))), "Die Schlinge hält sich nicht auf Gras");
        helper.assertFalse(snare.canSurvive(level, helper.absolutePos(new BlockPos(4, 1, 2))), "Die Schlinge hält sich auf Stein");
        helper.setBlock(2, 1, 2, snare);
        helper.setBlock(6, 1, 2, snare);
        BlockPos first = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos second = helper.absolutePos(new BlockPos(6, 1, 2));

        Hare field = hare(helper, new BlockPos(2, 1, 2), Hare.Breed.FELDHASE);
        level.getBlockState(first).entityInside(level, first, field, InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(level.getBlockState(first).getValue(SnareBlock.PREY) == Prey.FIELD_HARE, "Der Feldhase hängt nicht in der Schlinge");
        helper.assertTrue(field.isRemoved(), "Der Feldhase läuft noch herum");

        Hare killer = hare(helper, new BlockPos(6, 1, 2), Hare.Breed.MORDSHASE);
        level.getBlockState(second).entityInside(level, second, killer, InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(level.getBlockState(second).isAir(), "Der Mordshase hat die Schlinge nicht zerrissen");
        helper.assertFalse(killer.isRemoved(), "Der Mordshase ist verschwunden");
        helper.assertTrue(!level.getEntitiesOfClass(ItemEntity.class, new AABB(second).inflate(1.5), e -> e.getItem().is(Items.STRING)).isEmpty(),
                "Von der zerrissenen Schlinge bleibt keine Schnur");

        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(2, 1, 5), 180.0f);
        try {
            InteractionResult result = level.getBlockState(first).useWithoutItem(level, player, hit(helper, new BlockPos(2, 1, 2)));
            helper.assertTrue(result.consumesAction(), "Der Fang lässt sich nicht nehmen: " + result);
            helper.assertTrue(count(player, Items.RABBIT) == 1 && count(player, Items.RABBIT_HIDE) == 1,
                    "Der Fang gibt nicht ein Kaninchen und ein Fell: " + count(player, Items.RABBIT) + "/" + count(player, Items.RABBIT_HIDE));
            BlockState after = level.getBlockState(first);
            helper.assertTrue(after.isAir() || after.getValue(SnareBlock.PREY) == Prey.NONE, "Die Schlinge ist nicht wieder gestellt");
            helper.assertTrue(done(player, "adventure/trapper"), "Kein „Fallensteller“");
            killer.discard();
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    /**
     * Die Kastenfalle: Eine Karotte wird zum Köder (sie ist dann weg), ein zweiter Köder passt nicht dazu. Grünzeug fängt einen Hasen (zwei
     * rohe Kaninchen und ein Fell), Beeren einen Fuchs – geduckt läuft er lebend davon, in seinem Fell. Ein Silberfuchs gibt sein Fell und
     * „Silberfell“. Der Gerber kauft die vier Felle und verkauft Schlingen und Fallen.
     */
    private static void box(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Trading.Offer> offers = VillageTrades.offers(VillageProfession.TANNER, level.registryAccess(), 7L);
        for (var pelt : Trapping.pelts()) {
            helper.assertTrue(offers.stream().anyMatch(o -> o.give().is(pelt.get()) && o.getCoins() > 0), "Der Gerber kauft kein " + pelt.getId());
        }
        helper.assertTrue(offers.stream().anyMatch(o -> o.get().is(Trapping.SNARE.get().asItem()) && o.giveCoins() > 0),
                "Der Gerber verkauft keine Schlingen");
        helper.assertTrue(offers.stream().anyMatch(o -> o.get().is(Trapping.ANIMAL_TRAP.get().asItem()) && o.giveCoins() > 0),
                "Der Gerber verkauft keine Kastenfallen");

        BlockPos relative = new BlockPos(4, 1, 3);
        BlockPos trap = helper.absolutePos(relative);
        helper.setBlock(relative, Trapping.ANIMAL_TRAP.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 6), 180.0f);
        player.getAbilities().instabuild = false;      // (sonst bliebe der Köder in der Hand)
        RandomSource random = RandomSource.create(3L);
        try {
            // Köder: eine Karotte (eine bleibt übrig); Beeren passen nicht mehr dazu
            ItemStack carrots = new ItemStack(Items.CARROT, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, carrots);
            InteractionResult baited = level.getBlockState(trap).useItemOn(carrots, level, player, InteractionHand.MAIN_HAND, hit(helper, relative));
            helper.assertTrue(baited.consumesAction(), "Die Karotte wird nicht zum Köder: " + baited);
            helper.assertTrue(level.getBlockState(trap).getValue(AnimalTrapBlock.BAIT) == AnimalTrapBlock.Bait.GREENS, "Kein Grünzeug als Köder");
            helper.assertTrue(carrots.getCount() == 1, "Die Karotte ist nicht weg: " + carrots.getCount());
            ItemStack berries = new ItemStack(Items.SWEET_BERRIES, 4);
            InteractionResult twice = level.getBlockState(trap).useItemOn(berries, level, player, InteractionHand.MAIN_HAND, hit(helper, relative));
            helper.assertFalse(twice.consumesAction(), "Ein zweiter Köder passt dazu");
            helper.assertTrue(berries.getCount() == 4, "Die Beeren sind weg");

            // ein Hase geht hinein; den Fang nehmen
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Prey hare = AnimalTrapBlock.spring(level, trap, level.getBlockState(trap), random);
            helper.assertTrue(hare.hare(), "Grünzeug fängt keinen Hasen: " + hare);
            helper.assertTrue(level.getBlockState(trap).getValue(AnimalTrapBlock.BAIT) == AnimalTrapBlock.Bait.NONE, "Der Köder liegt noch da");
            level.getBlockState(trap).useWithoutItem(level, player, hit(helper, relative));
            helper.assertTrue(count(player, Items.RABBIT) == 2 && count(player, Items.RABBIT_HIDE) == 1,
                    "Der Hase gibt nicht zwei Kaninchen und ein Fell: " + count(player, Items.RABBIT) + "/" + count(player, Items.RABBIT_HIDE));
            helper.assertTrue(level.getBlockState(trap).getValue(AnimalTrapBlock.PREY) == Prey.NONE, "Die Falle ist nicht wieder offen");

            // Beeren fangen einen Fuchs; geduckt lässt man ihn frei
            level.getBlockState(trap).useItemOn(berries, level, player, InteractionHand.MAIN_HAND, hit(helper, relative));
            helper.assertTrue(level.getBlockState(trap).getValue(AnimalTrapBlock.BAIT) == AnimalTrapBlock.Bait.BERRIES, "Keine Beeren als Köder");
            Prey fox = AnimalTrapBlock.spring(level, trap, level.getBlockState(trap), random);
            helper.assertTrue(fox.fox(), "Beeren fangen keinen Fuchs: " + fox);
            player.setShiftKeyDown(true);
            level.getBlockState(trap).useWithoutItem(level, player, hit(helper, relative));
            player.setShiftKeyDown(false);
            List<WildFox> free = level.getEntitiesOfClass(WildFox.class, new AABB(trap).inflate(2.5));
            helper.assertTrue(free.size() == 1, "Kein Fuchs läuft davon: " + free.size());
            helper.assertTrue(free.get(0).getBreed() == breedOf(fox), "Der Fuchs hat das falsche Fell: " + free.get(0).getBreed() + " statt " + fox);
            helper.assertTrue(level.getBlockState(trap).getValue(AnimalTrapBlock.PREY) == Prey.NONE, "Die Falle ist nach dem Freilassen nicht leer");
            free.forEach(WildFox::discard);

            // der Silberfuchs
            helper.assertFalse(done(player, "adventure/silver_fox"), "„Silberfell“ ohne Silberfuchs");
            level.setBlock(trap, level.getBlockState(trap).setValue(AnimalTrapBlock.PREY, Prey.SILVER_FOX), 3);
            level.getBlockState(trap).useWithoutItem(level, player, hit(helper, relative));
            helper.assertTrue(count(player, Trapping.SILVER_FOX_PELT.get()) == 1, "Kein Silberfuchsfell");
            helper.assertTrue(done(player, "adventure/silver_fox"), "Kein „Silberfell“");
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    private static WildFox.Breed breedOf(Prey prey) {
        return switch (prey) {
            case SILVER_FOX -> WildFox.Breed.SILBER;
            case ARCTIC_FOX -> WildFox.Breed.POLAR;
            case DESERT_FOX -> WildFox.Breed.WUESTE;
            default -> WildFox.Breed.ROT;
        };
    }

    /**
     * Wann Wild kommt: nicht neben einer Fackel, nicht in einer Hütte aus Stein, nicht wenn jemand danebensteht. Draußen, dunkel und ohne
     * Menschen geht früher oder später ein Tier in die Falle (geprüft, wenn kein anderer Test jemanden in die Nähe gestellt hat).
     */
    private static void quiet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // neben der Fackel
        BlockPos lit = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(1, 1, 2, Blocks.TORCH);
        // in einer Hütte aus Stein (ringsum, oben und unten zu – unter der Testfläche ist nur Luft über Barrieren)
        for (int x = 5; x <= 7; x++) {
            for (int y = 0; y <= 3; y++) {
                for (int z = 0; z <= 2; z++) {
                    if (x != 6 || y == 0 || y == 3 || z != 1) {
                        helper.setBlock(x, y, z, Blocks.STONE);
                    }
                }
            }
        }
        BlockPos hut = helper.absolutePos(new BlockPos(6, 1, 1));
        // draußen, mit Köder
        BlockPos relative = new BlockPos(4, 1, 6);
        BlockPos open = helper.absolutePos(relative);
        helper.setBlock(relative, Trapping.ANIMAL_TRAP.get().defaultBlockState().setValue(AnimalTrapBlock.BAIT, AnimalTrapBlock.Bait.GREENS));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 8), 180.0f);
        boolean[] near = {false};
        helper.runAfterDelay(1, () -> {
            near[0] = !Traps.quiet(level, open);
            leave(player);
        });
        // das Licht braucht ein paar Takte, bis es sich verteilt hat
        helper.succeedWhen(() -> {
            helper.assertTrue(near[0], "Das Wild kommt, obwohl jemand danebensteht");
            helper.assertFalse(Traps.quiet(level, lit), "Das Wild kommt an den Fackelschein");
            helper.assertFalse(Traps.quiet(level, hut), "Das Wild kommt in die Steinhütte");
            if (crowded(level, open)) {
                KingdomsAtWar.LOGGER.info("[Test] Fallen: ein anderer Test steht daneben – der Fang wird nicht geprüft");
                return;
            }
            helper.assertTrue(Traps.quiet(level, open), "Draußen im Dunkeln ohne Menschen ist es nicht ruhig");
            RandomSource random = RandomSource.create(11L);
            for (int i = 0; i < 400 && level.getBlockState(open).getValue(AnimalTrapBlock.PREY) == Prey.NONE; i++) {
                level.getBlockState(open).randomTick(level, open, random);
            }
            helper.assertTrue(level.getBlockState(open).getValue(AnimalTrapBlock.PREY).hare(), "In 400 Zufallstakten geht kein Hase in die Falle");
        });
    }
}
