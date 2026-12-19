package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.brewing.Brew;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKind;
import io.github.sirschrolli.kingdomsatwar.brewing.Drinks;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.StillBlockEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Brauerei (2.2): Der Braukessel kocht nur über Feuer, die Güte folgt Rezept und Kochzeit (zu viel, zu wenig, roh,
 * verkocht, angebrannt, gepanscht), Abfüllen gibt drei Flaschen Sud; im Gärfass wird der Sud zum Getränk, und Wein reift
 * zweimal um einen Stern; die Brennblase brennt aus zwei Getränken einen Brand und mischt nicht; fünf Sterne wirken länger und
 * stärker; der Rausch steigt mit jedem Schluck. Die alten Werkbank-Rezepte für Bier, Wein, Met und Rum gibt es nicht mehr.
 */
final class BreweryGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUALITY =
            ModGameTests.TEST_FUNCTIONS.register("brewery_quality", () -> BreweryGameTests::quality);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KETTLE =
            ModGameTests.TEST_FUNCTIONS.register("brewery_kettle", () -> BreweryGameTests::kettle);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BARREL =
            ModGameTests.TEST_FUNCTIONS.register("brewery_barrel", () -> BreweryGameTests::barrel);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STILL =
            ModGameTests.TEST_FUNCTIONS.register("brewery_still", () -> BreweryGameTests::still);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRINKS =
            ModGameTests.TEST_FUNCTIONS.register("brewery_drinks", () -> BreweryGameTests::drinks);

    private BreweryGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(QUALITY, KETTLE, BARREL, STILL, DRINKS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    /** Ein Braukessel über einem brennenden Lagerfeuer bei {@code (x, 1, z)} (der Kessel auf Höhe 2). */
    private static BrewKettleBlockEntity kettleOverFire(GameTestHelper helper, int x, int z, int water) {
        helper.setBlock(x, 1, z, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        helper.setBlock(x, 2, z, Brewery.BREW_KETTLE.get().defaultBlockState().setValue(BrewKettleBlock.LEVEL, water));
        return (BrewKettleBlockEntity) helper.getBlockEntity(new BlockPos(x, 2, z), BrewKettleBlockEntity.class);
    }

    private static Map<Item, Integer> ale(int barley, int hops) {
        Map<Item, Integer> map = new LinkedHashMap<>();
        if (barley > 0) {
            map.put(ModItems.BARLEY.get(), barley);
        }
        if (hops > 0) {
            map.put(ModItems.HOPS.get(), hops);
        }
        return map;
    }

    // =====================================================================================
    // Güte
    // =====================================================================================

    /** Fünf Sterne nur mit genauem Rezept und genauer Kochzeit; jede Abweichung kostet. */
    private static void quality(GameTestHelper helper) {
        floor(helper);
        BrewKettleBlockEntity kettle = kettleOverFire(helper, 4, 4, 3);
        int ideal = BrewKind.ALE.cookTicks();
        Object[][] cases = {
                // Gerste, Hopfen, Kochzeit (Anteil), erwartete Güte (0: gepanscht)
                {4, 1, 1.0f, 5}, {5, 1, 1.0f, 4}, {3, 1, 1.0f, 4}, {4, 2, 1.0f, 4}, {2, 1, 1.0f, 3},
                {4, 1, 0.9f, 5}, {4, 1, 0.7f, 4}, {4, 1, 0.3f, 2}, {4, 1, 1.5f, 4}, {4, 1, 2.0f, 3}, {4, 1, 3.0f, 0},
                {4, 0, 1.0f, 0},
        };
        for (Object[] c : cases) {
            kettle.setForTest(ale((Integer) c[0], (Integer) c[1]), Math.round(ideal * (Float) c[2]));
            Brew brew = kettle.evaluate();
            helper.assertTrue(brew.quality() == (Integer) c[3], "Gerste " + c[0] + ", Hopfen " + c[1] + ", Kochzeit " + c[2] + ": "
                    + brew.quality() + " Sterne statt " + c[3]);
            if ((Integer) c[3] > 0) {
                helper.assertTrue(brew.kind().orElse(null) == BrewKind.ALE, "Kein Bier aus Gerste und Hopfen: " + brew.kind());
            }
        }
        // Dunkelbier braucht geröstete Gerste; Trauben und Äpfel zusammen ergeben nichts
        Map<Item, Integer> dark = new LinkedHashMap<>(Map.of(ModItems.BARLEY.get(), 2, Brewery.ROASTED_BARLEY.get(), 2, ModItems.HOPS.get(), 1));
        kettle.setForTest(dark, BrewKind.DARK_BEER.cookTicks());
        helper.assertTrue(kettle.evaluate().kind().orElse(null) == BrewKind.DARK_BEER && kettle.evaluate().quality() == 5,
                "Kein Dunkelbier mit fünf Sternen: " + kettle.evaluate());
        kettle.setForTest(new LinkedHashMap<>(Map.of(ModItems.GRAPES.get(), 6, Items.APPLE, 4)), 500);
        helper.assertTrue(kettle.evaluate().spoiled(), "Trauben und Äpfel ergeben einen Sud: " + kettle.evaluate());
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 4)).getValue(BrewKettleBlock.LIQUID) == BrewKettleBlock.Liquid.SPOILED,
                "Der gepanschte Sud färbt den Kessel nicht trüb");
        helper.succeed();
    }

    // =====================================================================================
    // Der Kessel
    // =====================================================================================

    /** Wasser, Zutaten, Feuer: Der Sud kocht nur über Feuer; drei Flaschen, dann ist der Kessel leer. */
    private static void kettle(GameTestHelper helper) {
        floor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BrewKettleBlockEntity hot = kettleOverFire(helper, 2, 4, 0);
        helper.setBlock(6, 2, 4, Brewery.BREW_KETTLE.get());
        BrewKettleBlockEntity cold = (BrewKettleBlockEntity) helper.getBlockEntity(new BlockPos(6, 2, 4), BrewKettleBlockEntity.class);
        for (BrewKettleBlockEntity kettle : List.of(hot, cold)) {
            // ohne Wasser keine Zutaten
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BARLEY.get(), 4));
            kettle.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(kettle.ingredients().isEmpty(), "Zutaten in einen leeren Kessel");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            kettle.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(kettle.water() == BrewKettleBlockEntity.PORTIONS, "Der Eimer füllt den Kessel nicht: " + kettle.water());
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "Der Eimer bleibt nicht leer zurück");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BARLEY.get(), 4));
            for (int i = 0; i < 4; i++) {
                kettle.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HOPS.get(), 1));
            kettle.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(kettle.ingredients().equals(ale(4, 1)), "Falsche Zutaten im Kessel: " + kettle.ingredients());
            helper.assertTrue(kettle.getBlockState().getValue(BrewKettleBlock.LIQUID) == BrewKettleBlock.Liquid.ALE, "Der Sud färbt den Kessel nicht");
        }
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(hot.cookTicks() >= 30, "Über dem Feuer kocht der Sud nicht: " + hot.cookTicks());
            helper.assertTrue(cold.cookTicks() == 0, "Ohne Feuer kocht der Sud: " + cold.cookTicks());
            // gar kochen (die Zutaten bleiben) und abfüllen
            hot.setForTest(ale(4, 1), BrewKind.ALE.cookTicks());
            for (int i = 0; i < 3; i++) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
                hot.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
                ItemStack must = player.getMainHandItem();
                helper.assertTrue(Brew.mustKind(must) == BrewKind.ALE, "Keine Bierwürze abgefüllt: " + must);
                helper.assertTrue(Brew.quality(must) == 5, "Die Würze hat nicht fünf Sterne: " + Brew.quality(must));
            }
            helper.assertTrue(hot.water() == 0 && hot.ingredients().isEmpty(), "Nach drei Flaschen ist der Kessel nicht leer");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Das Gärfass
    // =====================================================================================

    /** Der Sud gärt in einem Tag zum Getränk; Wein reift zweimal um einen Stern; Gepanschtes wird zu Essig. */
    private static void barrel(GameTestHelper helper) {
        floor(helper);
        helper.setBlock(4, 1, 4, Brewery.FERMENTING_BARREL.get());
        FermentingBarrelBlockEntity barrel = (FermentingBarrelBlockEntity) helper.getBlockEntity(new BlockPos(4, 1, 4), FermentingBarrelBlockEntity.class);
        ServerLevel level = helper.getLevel();
        ItemStack ale = Brew.must(BrewKind.ALE, 4);
        ale.setCount(3);
        barrel.setItem(0, ale);
        barrel.setItem(1, Brew.drink(ModItems.WINE.get(), 3, 0));
        barrel.setItem(2, Brew.spoiledMust());
        barrel.advance(level, Brew.FERMENT_TICKS - 20);
        helper.assertTrue(barrel.getItem(0).is(Brewery.BREW_MUST.get()), "Die Würze gärt zu schnell");
        barrel.advance(level, 20);
        ItemStack beer = barrel.getItem(0);
        helper.assertTrue(beer.is(ModItems.ALE.get()) && beer.getCount() == 3, "Aus der Würze wird kein Bier: " + beer);
        helper.assertTrue(Brew.quality(beer) == 4, "Das Bier verliert seine Sterne: " + Brew.quality(beer));
        helper.assertTrue(effect(beer).getDuration() == 1350, "Vier Sterne wirken nicht anderthalbmal so lang: " + effect(beer).getDuration());
        // der Wein reift: nach zwei Tagen ein Stern mehr, nach vier noch einer, dann nicht mehr
        helper.assertTrue(Brew.quality(barrel.getItem(1)) == 3, "Der Wein reift schon nach einem Tag: " + Brew.quality(barrel.getItem(1)));
        barrel.advance(level, Brew.AGE_TICKS - Brew.FERMENT_TICKS);
        helper.assertTrue(Brew.quality(barrel.getItem(1)) == 4, "Der Wein reift nicht (nach zwei Tagen): " + Brew.quality(barrel.getItem(1)));
        barrel.advance(level, Brew.AGE_TICKS);
        helper.assertTrue(Brew.quality(barrel.getItem(1)) == 5, "Der Wein reift nicht ein zweites Mal: " + Brew.quality(barrel.getItem(1)));
        barrel.advance(level, Brew.AGE_TICKS);
        helper.assertTrue(Brew.quality(barrel.getItem(1)) == 5, "Der Wein reift über fünf Sterne hinaus");
        // Bier reift nicht
        helper.assertTrue(Brew.quality(barrel.getItem(0)) == 4, "Das Bier reift im Fass: " + Brew.quality(barrel.getItem(0)));
        helper.assertTrue(barrel.getItem(2).is(io.github.sirschrolli.kingdomsatwar.registry.Pantry.VINEGAR.get()),
                "Gepanschter Sud wird nicht zu Essig: " + barrel.getItem(2));
        helper.succeed();
    }

    private static MobEffectInstance effect(ItemStack stack) {
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable != null) {
            for (var effect : consumable.onConsumeEffects()) {
                if (effect instanceof ApplyStatusEffectsConsumeEffect apply && !apply.effects().isEmpty()) {
                    return apply.effects().getFirst();
                }
            }
        }
        throw new IllegalStateException("keine Wirkung: " + stack);
    }

    // =====================================================================================
    // Die Brennblase
    // =====================================================================================

    /** Zwei Bier werden über dem Feuer zu einem Kornbrand (so gut wie die beiden im Mittel); Wein dazu mischt sie nicht. */
    private static void still(GameTestHelper helper) {
        floor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(4, 1, 4, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        helper.setBlock(4, 2, 4, Brewery.STILL.get());
        StillBlockEntity still = (StillBlockEntity) helper.getBlockEntity(new BlockPos(4, 2, 4), StillBlockEntity.class);
        player.setItemInHand(InteractionHand.MAIN_HAND, Brew.drink(ModItems.ALE.get(), 3, 0));
        still.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "Die leere Flasche bleibt nicht in der Hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, Brew.drink(Brewery.WHEAT_BEER.get(), 5, 0));
        still.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, Brew.drink(ModItems.WINE.get(), 3, 0));
        still.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(still.inputs() == 2, "Die Brennblase mischt Wein unter das Bier: " + still.inputs());
        helper.assertTrue(player.getMainHandItem().is(ModItems.WINE.get()), "Der Wein ist fort");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 4)).getValue(io.github.sirschrolli.kingdomsatwar.brewing.StillBlock.RUNNING),
                    "Über dem Feuer brennt die Brennblase nicht");
            still.distil();
            helper.assertTrue(still.inputs() == 0 && still.outputs() == 1, "Aus zwei Bier wird kein Brand: " + still.inputs() + "/" + still.outputs());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            still.use(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
            ItemStack spirit = player.getMainHandItem();
            helper.assertTrue(spirit.is(Brewery.GRAIN_SPIRIT.get()), "Kein Kornbrand abgefüllt: " + spirit);
            helper.assertTrue(Brew.quality(spirit) == 4, "Der Brand ist nicht so gut wie die Biere im Mittel: " + Brew.quality(spirit));
            helper.succeed();
        });
    }

    // =====================================================================================
    // Trinken
    // =====================================================================================

    /** Fünf Sterne wirken doppelt so lange und eine Stufe stärker; der Rausch steigt; die alten Rezepte sind fort. */
    private static void drinks(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 1, 4.5));
        try {
            ItemStack best = Brew.drink(ModItems.ALE.get(), 5, 0);
            best.finishUsingItem(level, player);
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(strength != null && strength.getAmplifier() == 1 && strength.getDuration() > 1700,
                    "Fünf Sterne wirken nicht länger und stärker: " + strength);
            helper.assertTrue(Drinks.level(player) == 0.0f, "Der Rausch kommt ohne das Trinken-Ereignis: " + Drinks.level(player));
            float tipsy = 0.0f;
            for (int i = 0; i < 3; i++) {
                tipsy = Drinks.drank(player, Drinks.of(Brewery.GRAIN_SPIRIT.get()).strength());
            }
            helper.assertTrue(tipsy >= 12.0f, "Drei Brände heben den Pegel nicht genug: " + tipsy);
            helper.assertTrue(player.hasEffect(MobEffects.NAUSEA) && player.hasEffect(MobEffects.WEAKNESS), "Sturzbetrunken ohne Folgen");
            // alle neuen Getränke wirken und lassen die Flasche übrig
            for (var drink : Brewery.drinks()) {
                ItemStack rest = new ItemStack(drink.get()).finishUsingItem(level, player);
                helper.assertTrue(rest.is(Items.GLASS_BOTTLE), drink.getId() + " lässt keine leere Flasche übrig");
                helper.assertTrue(Drinks.of(drink.get()) != null, drink.getId() + " ist kein Getränk der Brauerei");
            }
            helper.assertTrue(Drinks.of(Cuisine.RUM.get()) != null && BrewKind.Family.CANE.spirit() == Cuisine.RUM.get(),
                    "Rum ist nicht der Brand des Zuckerrohrweins");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        var recipes = level.getServer().getRecipeManager().recipeMap();
        for (String gone : List.of("ale", "wine", "mead", "rum")) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(gone));
            helper.assertTrue(recipes.byKey(key) == null, "Das alte Werkbank-Rezept gibt es noch: " + gone);
        }
        for (String made : List.of("brew_kettle", "fermenting_barrel", "still", "roasted_barley", "roasted_barley_from_smoking")) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(made));
            helper.assertTrue(recipes.byKey(key) != null, "Rezept fehlt: " + made);
        }
        helper.assertTrue(Brew.quality(new ItemStack(ModItems.WINE.get())) == 3, "Gefundener Wein hat nicht drei Sterne");
        helper.assertTrue(ModDataComponents.BREW.get() != null, "Die Datenkomponente fehlt");
        helper.succeed();
    }
}
