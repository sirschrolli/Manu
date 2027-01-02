package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.brewing.Brew;
import io.github.sirschrolli.kingdomsatwar.brewing.Drinks;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlockEntity;
import io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.List;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Räucherei und des Vorrats (2.2): Die Räucherkammer räuchert nur über einem brennenden Lagerfeuer (ein großer
 * Stapel braucht länger), Geräuchertes sättigt mehr als Gebratenes; gepanschter Sud wird im Gärfass zu Essig; Eingemachtes
 * wirkt und lässt das Glas übrig; der Rollmops vertreibt den Kater; Knoblauchatem hält Vampire fern – und einem Vampir wird
 * vom Knoblauch übel.
 */
final class PantryGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SMOKEHOUSE =
            ModGameTests.TEST_FUNCTIONS.register("pantry_smokehouse", () -> PantryGameTests::smokehouse);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRESERVES =
            ModGameTests.TEST_FUNCTIONS.register("pantry_preserves", () -> PantryGameTests::preserves);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HANGOVER =
            ModGameTests.TEST_FUNCTIONS.register("pantry_hangover", () -> PantryGameTests::hangover);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GARLIC =
            ModGameTests.TEST_FUNCTIONS.register("pantry_garlic", () -> PantryGameTests::garlic);

    private PantryGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SMOKEHOUSE, PRESERVES, HANGOVER, GARLIC)) {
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

    /** Isst wie ein Spieler: verzehrt und meldet das Ende des Essens (wie beim echten Essen). */
    private static ItemStack eat(ServerPlayer player, ItemStack stack) {
        ItemStack copy = stack.copy();
        ItemStack rest = stack.finishUsingItem(player.level(), player);
        return EventHooks.onItemUseFinish(player, copy, 0, rest);
    }

    private static int nutrition(Item item) {
        FoodProperties food = new ItemStack(item).get(DataComponents.FOOD);
        return food == null ? 0 : food.nutrition();
    }

    // =====================================================================================
    // Die Räucherkammer
    // =====================================================================================

    /** Über einem brennenden Lagerfeuer räuchert sie alles, was sich räuchern lässt – ohne Feuer nichts. */
    private static void smokehouse(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        // erst die Kammer, dann das Feuer darunter: sie rückt hinab auf die Scheite
        helper.setBlock(2, 2, 4, Pantry.SMOKEHOUSE.get());
        helper.setBlock(2, 1, 4, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        helper.assertTrue(helper.getBlockState(new BlockPos(2, 2, 4)).getValue(SmokehouseBlock.LOW), "Die Räucherkammer rückt nicht aufs Feuer");
        SmokehouseBlockEntity hot = (SmokehouseBlockEntity) helper.getBlockEntity(new BlockPos(2, 2, 4), SmokehouseBlockEntity.class);
        hot.setItem(0, new ItemStack(Items.BEEF, 2));
        hot.setItem(1, new ItemStack(Items.PORKCHOP));
        hot.setItem(2, new ItemStack(Items.COD));
        hot.setItem(3, new ItemStack(Items.SALMON));
        hot.setItem(4, new ItemStack(Cuisine.RAW_SAUSAGE.get()));
        hot.setItem(5, new ItemStack(ModItems.VENISON.get()));
        hot.setItem(6, new ItemStack(Items.CHICKEN));
        hot.setItem(7, new ItemStack(Items.DIRT));
        // daneben eine kalte Kammer auf einem erloschenen Feuer
        helper.setBlock(6, 1, 4, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        helper.setBlock(6, 2, 4, Pantry.SMOKEHOUSE.get());
        SmokehouseBlockEntity cold = (SmokehouseBlockEntity) helper.getBlockEntity(new BlockPos(6, 2, 4), SmokehouseBlockEntity.class);
        cold.setItem(0, new ItemStack(Items.BEEF));
        int one = SmokehouseBlockEntity.ticksFor(1);
        for (int i = 0; i < one - 1; i++) {
            hot.serverTick(level);
            cold.serverTick(level);
        }
        helper.assertTrue(hot.getItem(2).is(Items.COD), "Der Fisch ist zu schnell geräuchert");
        helper.assertTrue(helper.getBlockState(new BlockPos(2, 2, 4)).getValue(SmokehouseBlock.SMOKING), "Die Räucherkammer raucht nicht");
        hot.serverTick(level);
        cold.serverTick(level);
        helper.assertTrue(hot.getItem(1).is(Pantry.SMOKED_HAM.get()), "Kein Räucherschinken: " + hot.getItem(1));
        helper.assertTrue(hot.getItem(2).is(Pantry.SMOKED_FISH.get()), "Kein Räucherfisch: " + hot.getItem(2));
        helper.assertTrue(hot.getItem(3).is(Pantry.SMOKED_SALMON.get()), "Kein Räucherlachs: " + hot.getItem(3));
        helper.assertTrue(hot.getItem(4).is(Pantry.SMOKED_SAUSAGE.get()), "Keine Räucherwurst: " + hot.getItem(4));
        helper.assertTrue(hot.getItem(5).is(Pantry.SMOKED_MEAT.get()) && hot.getItem(6).is(Pantry.SMOKED_MEAT.get()),
                "Wild und Huhn werden nicht zu Rauchfleisch");
        // zwei Stück brauchen länger als eins
        helper.assertTrue(hot.getItem(0).is(Items.BEEF), "Ein Stapel räuchert so schnell wie ein Stück");
        hot.smokeAll(level);
        helper.assertTrue(hot.getItem(0).is(Pantry.SMOKED_MEAT.get()) && hot.getItem(0).getCount() == 2, "Der Stapel wird nicht geräuchert: " + hot.getItem(0));
        helper.assertTrue(hot.getItem(7).is(Items.DIRT), "Erde wird geräuchert");
        helper.assertFalse(helper.getBlockState(new BlockPos(2, 2, 4)).getValue(SmokehouseBlock.SMOKING), "Die leer geräucherte Kammer raucht weiter");
        // ohne Feuer: nichts
        for (int i = 0; i < 2 * one; i++) {
            cold.serverTick(level);
        }
        helper.assertTrue(cold.getItem(0).is(Items.BEEF), "Die kalte Kammer räuchert");
        helper.assertFalse(helper.getBlockState(new BlockPos(6, 2, 4)).getValue(SmokehouseBlock.SMOKING), "Die kalte Kammer raucht");
        // Geräuchertes sättigt mehr als Gebratenes
        helper.assertTrue(nutrition(Pantry.SMOKED_MEAT.get()) > nutrition(Items.COOKED_BEEF), "Rauchfleisch sättigt nicht mehr als Braten");
        helper.assertTrue(nutrition(Pantry.SMOKED_HAM.get()) > nutrition(Items.COOKED_PORKCHOP), "Schinken sättigt nicht mehr als Kotelett");
        helper.assertTrue(nutrition(Pantry.SMOKED_FISH.get()) > nutrition(Items.COOKED_COD), "Räucherfisch sättigt nicht mehr als Bratfisch");
        helper.assertTrue(nutrition(Pantry.SMOKED_SALMON.get()) > nutrition(Items.COOKED_SALMON), "Räucherlachs sättigt nicht mehr als Bratlachs");
        // Trichter füllen nur ein, was sich räuchern lässt
        helper.assertTrue(hot.canPlaceItem(8, new ItemStack(Items.MUTTON)), "Hammel passt nicht in die Räucherkammer");
        helper.assertFalse(hot.canPlaceItem(8, new ItemStack(Items.STONE)), "Ein Trichter hängt Steine in die Räucherkammer");
        helper.succeed();
    }

    // =====================================================================================
    // Eingemachtes
    // =====================================================================================

    /** Essig aus gepanschtem Sud; Eingemachtes wirkt und lässt das Glas übrig; die Rezepte gibt es. */
    private static void preserves(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        helper.setBlock(4, 1, 4, Brewery.FERMENTING_BARREL.get());
        FermentingBarrelBlockEntity barrel = (FermentingBarrelBlockEntity) helper.getBlockEntity(new BlockPos(4, 1, 4), FermentingBarrelBlockEntity.class);
        ItemStack spoiled = Brew.spoiledMust();
        spoiled.setCount(3);
        barrel.setItem(0, spoiled);
        barrel.advance(level, Brew.FERMENT_TICKS - 20);
        helper.assertTrue(barrel.getItem(0).is(Brewery.BREW_MUST.get()), "Der Essig ist zu schnell sauer");
        barrel.advance(level, 20);
        helper.assertTrue(barrel.getItem(0).is(Pantry.VINEGAR.get()) && barrel.getItem(0).getCount() == 3, "Kein Essig aus gepanschtem Sud: " + barrel.getItem(0));
        var remainder = Pantry.VINEGAR.get().getCraftingRemainder();
        helper.assertTrue(remainder != null && remainder.item().value() == Items.GLASS_BOTTLE, "Beim Einlegen bleibt keine Flasche vom Essig");
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(2.5, 1, 2.5));
        try {
            for (var jar : Pantry.jars()) {
                ItemStack rest = eat(player, new ItemStack(jar.get()));
                helper.assertTrue(rest.is(Pantry.GLASS_JAR.get()), jar.getId() + " lässt kein Glas übrig: " + rest);
            }
            helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "Sauerkraut wirkt nicht");
            helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "Eingelegte Zwiebeln wirken nicht");
            helper.assertTrue(player.hasEffect(ModEffects.GARLIC_BREATH), "Eingelegter Knoblauch macht keinen Knoblauchatem");
            helper.assertTrue(player.hasEffect(MobEffects.WATER_BREATHING), "Der Rollmops wirkt nicht");
            for (var food : List.of(Pantry.SMOKED_MEAT, Pantry.SMOKED_HAM, Pantry.SMOKED_FISH, Pantry.SMOKED_SALMON, Pantry.SMOKED_SAUSAGE)) {
                helper.assertTrue(nutrition(food.get()) >= 6, food.getId() + " sättigt zu wenig");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        var recipes = level.getServer().getRecipeManager().recipeMap();
        for (String made : List.of("smokehouse", "glass_jar", "sauerkraut", "pickled_beets", "pickled_onions", "pickled_garlic", "apple_sauce",
                "preserved_berries", "rollmops")) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(made));
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking.exists(recipes, key), "Rezept fehlt: " + made);
        }
        helper.succeed();
    }

    /** Der Rollmops nimmt den Kater: der Pegel sinkt, Übelkeit, Langsamkeit, Schwäche und Blindheit vergehen. */
    private static void hangover(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 1, 4.5));
        try {
            float drunk = Drinks.drank(player, 11);
            helper.assertTrue(drunk >= 10.0f && player.hasEffect(MobEffects.NAUSEA) && player.hasEffect(MobEffects.WEAKNESS),
                    "Elf Schlucke machen nicht sturzbetrunken: " + drunk);
            eat(player, new ItemStack(Pantry.ROLLMOPS.get()));
            float after = Drinks.level(player);
            helper.assertTrue(after <= drunk - Drinks.ROLLMOPS_CURE + 0.01f, "Der Rollmops senkt den Pegel nicht: " + drunk + " → " + after);
            helper.assertFalse(player.hasEffect(MobEffects.NAUSEA), "Nach dem Rollmops ist noch übel");
            helper.assertFalse(player.hasEffect(MobEffects.SLOWNESS) || player.hasEffect(MobEffects.WEAKNESS) || player.hasEffect(MobEffects.BLINDNESS),
                    "Nach dem Rollmops schwankt er noch");
            // ein zweiter Rollmops senkt den Pegel nicht unter null
            eat(player, new ItemStack(Pantry.ROLLMOPS.get()));
            helper.assertTrue(Drinks.level(player) >= 0.0f, "Der Pegel sinkt unter null: " + Drinks.level(player));
        } finally {
            player.level().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Knoblauch
    // =====================================================================================

    /** Knoblauchatem: der Vampir jagt ihn nicht – es sei denn, er greift an. Einem Vampir wird vom Knoblauch übel. */
    private static void garlic(GameTestHelper helper) {
        floor(helper);
        VampireEntity vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(2, 1, 2));
        ServerPlayer human = VampireGameTests.survivor(helper, new Vec3(6.5, 1, 6.5));
        ServerPlayer kin = VampireGameTests.survivor(helper, new Vec3(6.5, 1, 2.5));
        try {
            vampire.setTarget(human);
            helper.assertTrue(vampire.getTarget() == human, "Der Vampir jagt keinen Menschen");
            eat(human, new ItemStack(Pantry.PICKLED_GARLIC.get()));
            helper.assertTrue(Vampirism.garlic(human), "Kein Knoblauchatem nach eingelegtem Knoblauch");
            helper.assertTrue(vampire.getTarget() == null, "Der Vampir jagt trotz Knoblauchatem");
            // wer ihn angreift, dem wehrt er sich – Knoblauch hin oder her
            vampire.setLastHurtByMob(human);
            helper.assertTrue(vampire.getTarget() == human, "Der Vampir wehrt sich nicht gegen den Knoblauchesser");
            // ein Vampir verträgt keinen Knoblauch
            Vampirism.turn(kin, false);
            eat(kin, new ItemStack(Pantry.PICKLED_GARLIC.get()));
            helper.assertFalse(kin.hasEffect(ModEffects.GARLIC_BREATH), "Der Vampir hat Knoblauchatem");
            helper.assertTrue(kin.hasEffect(MobEffects.NAUSEA) && kin.hasEffect(MobEffects.WEAKNESS), "Dem Vampir wird vom Knoblauch nicht übel");
            kin.removeAllEffects();
            eat(kin, new ItemStack(ModItems.GARLIC_BREAD.get()));
            helper.assertTrue(kin.hasEffect(MobEffects.NAUSEA), "Knoblauchbrot bekommt dem Vampir");
            helper.assertTrue(Vampirism.isGarlic(new ItemStack(ModItems.GARLIC.get())), "Roher Knoblauch zählt nicht als Knoblauch");
        } finally {
            human.level().getServer().getPlayerList().remove(human);
            kin.level().getServer().getPlayerList().remove(kin);
        }
        helper.succeed();
    }
}
