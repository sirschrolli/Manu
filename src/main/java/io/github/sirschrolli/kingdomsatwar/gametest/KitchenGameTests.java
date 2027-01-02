package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.FishGroup;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die große Küche (1.0 Beta 9, seit Beta 10 mit hundertelf Gerichten): die Gerichte an Herd, Backofen und Schneidebrett, die Fische
 * nach Gruppen, die Güte aus den Minispielen und dem seltensten Fisch, der Kochgang auf dem Server (prüfen, kochen, verbrauchen, Eimer
 * zurück, Fortschritte), dass niemand schneller kochen kann, als die Spiele dauern – und seit Beta 10 die Getränke in Flaschen und die
 * neuen Pflanzen der Welten.
 */
final class KitchenGameTests {
    static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DISHES =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_dishes", () -> KitchenGameTests::dishes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FISH =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_fish_groups", () -> KitchenGameTests::fish);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUALITY =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_quality", () -> KitchenGameTests::quality);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COOK =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_cook", () -> KitchenGameTests::cook);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RUSHED =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_rushed", () -> KitchenGameTests::rushed);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REMAINDER =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_remainder", () -> KitchenGameTests::remainder);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATIONS =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_stations", () -> KitchenGameTests::stations);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRINKS =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_drinks", () -> KitchenGameTests::drinks);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NEW_PLANTS =
            ModGameTests.TEST_FUNCTIONS.register("kitchen_new_plants", () -> KitchenGameTests::newPlants);

    private KitchenGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(DISHES, FISH, QUALITY, COOK, RUSHED, REMAINDER, STATIONS, DRINKS, NEW_PLANTS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 700, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Testspieler im Überlebensmodus mit leerem Gepäck, an dieser Stelle (im Test). */
    static ServerPlayer cook(GameTestHelper helper, String name, double x, double z) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(x, 1.0, z));
        player.teleportTo(player.level(), at.x, at.y, at.z, Set.of(), 0.0f, 0.0f, true);
        player.getInventory().clearContent();
        // seit 1.0 Beta 11 muss man Rezepte lernen – die Testköche können alles (die Rezepte selbst prüft kitchen_recipes)
        io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes.chef(player);
        return player;
    }

    static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    /** Stellt eine Kochstelle (nach Norden gewandt) auf und gibt ihre Stelle in der Welt zurück. */
    static BlockPos station(GameTestHelper helper, Station station, int x, int z) {
        BlockState state = Kitchen.block(station).defaultBlockState().setValue(KitchenStationBlock.FACING, Direction.NORTH);
        helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE.defaultBlockState());
        helper.setBlock(new BlockPos(x, 1, z), state);
        return helper.absolutePos(new BlockPos(x, 1, z));
    }

    static int count(Inventory inventory, Item item) {
        int n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private static ItemStack find(Inventory inventory, Item item) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) {
                return inventory.getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    // =====================================================================================
    // Die Gerichte
    // =====================================================================================

    /**
     * Hundertzweiundfünfzig Gerichte mit eigenen Namen (einundsechzig seit Beta 9, fünfzig seit Beta 10, einundvierzig aus der Burgküche
     * 2.0); jede der fünfzehn Kochstellen hat welche; jedes mit Spielen, die zu seiner Kochstelle passen (am Brett nur Schneiden, Wenden nur
     * am Herd, an den neuen Tischen ihr eigenes), mit Zutaten, mindestens einer Portion und einem vernünftigen Nährwert (ein Getränk oder
     * Keks mindestens 2, ein ganzes Ferkel höchstens 16). Jede Welt hat ihre Gerichte, jede der sieben Welten ein Fischgericht; jede
     * Fischgruppe wird gebraucht, und für jede gibt es Fische.
     */
    private static void dishes(GameTestHelper helper) {
        List<Dish> all = Dishes.all();
        helper.assertTrue(all.size() == 152, "Gerichte: " + all.size());
        for (Station station : Station.values()) {
            // (Mühle und Butterfass machen vor allem Vorräte, siehe HomeCooking)
            int least = station == Station.MILL ? 0 : station == Station.CHURN ? 1 : 3;
            helper.assertTrue(Dishes.of(station).size() >= least, "An " + station + " nur " + Dishes.of(station).size() + " Gerichte");
        }
        Set<String> ids = new HashSet<>();
        Set<FishGroup> used = EnumSet.noneOf(FishGroup.class);
        Set<Dish.World> fishWorlds = EnumSet.noneOf(Dish.World.class);
        List<String> problems = new ArrayList<>();
        for (Dish dish : all) {
            if (!ids.add(dish.id())) {
                problems.add(dish.id() + ": doppelt");
            }
            if (Dishes.byId(dish.id()) != dish || Dishes.of(dish.item()) != dish) {
                problems.add(dish.id() + ": nicht wiederzufinden");
            }
            if (dish.games().isEmpty() || dish.needs().isEmpty() || dish.portions() < 1) {
                problems.add(dish.id() + ": ohne Spiel, Zutat oder Portion");
            }
            for (Dish.Place place : dish.places()) {
                for (CookGame game : place.games()) {
                    boolean fits = switch (place.station()) {
                        case BOARD -> game == CookGame.CHOP;
                        case STOVE -> game == CookGame.STIR || game == CookGame.HEAT || game == CookGame.FLIP;
                        case OVEN -> game == CookGame.HEAT || game == CookGame.STIR;
                        default -> game == place.station().game();
                    };
                    if (!fits) {
                        problems.add(dish.id() + ": " + game + " passt nicht zu " + place.station());
                    }
                }
                if (dish.games(place.station()).isEmpty() || dish.minTicks(place.station()) < 20) {
                    problems.add(dish.id() + ": zu schnell gekocht an " + place.station());
                }
            }
            if (dish.nutrition() < 2 || dish.nutrition() > 16) {
                problems.add(dish.id() + ": Nährwert " + dish.nutrition());
            }
            if (dish.minTicks() < 20) {
                problems.add(dish.id() + ": zu schnell gekocht (" + dish.minTicks() + " Ticks)");
            }
            for (Dish.Need need : dish.fishNeeds()) {
                used.add(need.fish());
                fishWorlds.add(dish.world());
            }
        }
        for (Dish.World world : Dish.World.values()) {
            int n = (int) all.stream().filter(d -> d.world() == world).count();
            if (n < (world == Dish.World.LEGEND ? 1 : 3)) {
                problems.add(world + ": nur " + n + " Gerichte");
            }
        }
        for (Dish.World world : Dish.World.realms()) {
            if (!fishWorlds.contains(world)) {
                problems.add(world + ": kein Fischgericht");
            }
        }
        for (FishGroup group : FishGroup.values()) {
            if (!used.contains(group)) {
                problems.add(group + ": in keinem Gericht");
            }
            if (group.samples().isEmpty()) {
                problems.add(group + ": keine Fische");
            }
        }
        helper.assertTrue(problems.isEmpty(), "Gerichte: " + problems);
        helper.succeed();
    }

    /**
     * Die Fische nach Gruppen: die Bachforelle ist ein Süßwasserfisch, der Kabeljau von Minecraft ein Meeresfisch, der Kugelfisch kommt
     * in keinen Topf; jede Art außer ihm hat ihr Wasser; Krebse und Muscheln sind Meeresfrüchte (und bleiben in ihrem Wasser), die
     * Fische des Urmeers zählen zum Urmeer, die Legenden zu den legendären Fischen und zu ihrem Wasser.
     */
    private static void fish(GameTestHelper helper) {
        helper.assertTrue(FishGroup.habitatOf(FishSpecies.BROOK_TROUT) == FishGroup.FRESHWATER, "Die Bachforelle ist kein Süßwasserfisch");
        helper.assertTrue(FishGroup.species(new ItemStack(Items.COD)) == FishSpecies.COD && FishGroup.SEA.test(new ItemStack(Items.COD)),
                "Der Kabeljau ist kein Meeresfisch");
        helper.assertTrue(FishGroup.habitatOf(FishSpecies.PUFFERFISH) == null && !FishGroup.ANY.test(new ItemStack(Items.PUFFERFISH)),
                "Der Kugelfisch kommt in den Topf");
        helper.assertTrue(FishGroup.species(new ItemStack(Items.BREAD)) == null, "Brot ist ein Fisch");
        int shellfish = 0;
        int primal = 0;
        List<String> problems = new ArrayList<>();
        for (FishSpecies species : FishSpecies.values()) {
            if (species == FishSpecies.PUFFERFISH) {
                continue;
            }
            FishGroup home = FishGroup.habitatOf(species);
            if (home == null || !home.habitat() || !home.test(species) || !FishGroup.ANY.test(species)) {
                problems.add(species.id() + ": ohne Wasser");
                continue;
            }
            if (FishGroup.shellfish(species)) {
                shellfish++;
                if (!FishGroup.SHELLFISH.test(species)) {
                    problems.add(species.id() + ": keine Meeresfrucht");
                }
            }
            if (home == FishGroup.PRIMAL) {
                primal++;
            }
            if (FishGroup.species(new ItemStack(species.item())) != species) {
                problems.add(species.id() + ": der Gegenstand ist ein anderer Fisch");
            }
        }
        for (FishSpecies legend : FishSpecies.legends()) {
            if (!FishGroup.LEGENDARY.test(legend) || FishGroup.habitatOf(legend) == null) {
                problems.add(legend.id() + ": keine Legende mit Wasser");
            }
        }
        helper.assertTrue(problems.isEmpty(), "Fischgruppen: " + problems.subList(0, Math.min(10, problems.size())));
        helper.assertTrue(shellfish >= 10, "Zu wenige Meeresfrüchte: " + shellfish);
        helper.assertTrue(primal >= 40, "Zu wenige Fische des Urmeers: " + primal);
        helper.assertTrue(!FishSpecies.legends().isEmpty() && !FishGroup.LEGENDARY.test(FishSpecies.BROOK_TROUT), "Die Legenden fehlen");
        helper.succeed();
    }

    /**
     * Die Güte: ab 45 gut, ab 70 köstlich, ab 90 meisterhaft; der seltenste Fisch legt etwas drauf. Einfach trägt keine Angabe (stapelt
     * sich also mit allem), meisterhaft sättigt mehr, wirkt doppelt so lang und hebt die erste Wirkung von I auf II – aber nicht über II.
     */
    private static void quality(GameTestHelper helper) {
        helper.assertTrue(DishQuality.of(0) == DishQuality.SIMPLE && DishQuality.of(44) == DishQuality.SIMPLE, "Einfach");
        helper.assertTrue(DishQuality.of(45) == DishQuality.GOOD && DishQuality.of(69) == DishQuality.GOOD, "Gut");
        helper.assertTrue(DishQuality.of(70) == DishQuality.DELICIOUS && DishQuality.of(89) == DishQuality.DELICIOUS, "Köstlich");
        helper.assertTrue(DishQuality.of(90) == DishQuality.MASTERFUL && DishQuality.of(120) == DishQuality.MASTERFUL, "Meisterhaft");
        helper.assertTrue(DishQuality.score(new int[] {80, 90}, null) == 85, "Durchschnitt: " + DishQuality.score(new int[] {80, 90}, null));
        helper.assertTrue(DishQuality.score(new int[] {150, -20}, null) == 50, "Punkte über 100 oder unter 0 zählen");
        helper.assertTrue(DishQuality.score(new int[] {80}, FishSpecies.Rarity.RARE) == 88, "Kein Zuschlag für einen seltenen Fisch");
        helper.assertTrue(DishQuality.score(new int[] {70}, FishSpecies.Rarity.LEGENDARY) == 90, "Kein Zuschlag für einen legendären Fisch");
        // einfach: ohne Angabe, wie aus dem Kreativ-Tab
        ItemStack simple = Dishes.GOULASH.make(DishQuality.SIMPLE, 2);
        helper.assertTrue(!simple.has(Kitchen.DISH_QUALITY.get()) && ItemStack.isSameItemSameComponents(simple, new ItemStack(Dishes.GOULASH.item(), 2)),
                "Ein einfaches Gericht trägt eine Angabe");
        helper.assertTrue(DishQuality.of(simple) == DishQuality.SIMPLE, "Ohne Angabe nicht einfach");
        // meisterhaft: mehr Nährwert, längere Wirkung, die erste eine Stufe stärker – Regeneration II bleibt II
        ItemStack masterful = Dishes.RIVER_FISH_SOUP.make(DishQuality.MASTERFUL, 1);
        helper.assertTrue(DishQuality.of(masterful) == DishQuality.MASTERFUL, "Nicht meisterhaft");
        var food = masterful.get(net.minecraft.core.component.DataComponents.FOOD);
        helper.assertTrue(food != null && food.nutrition() == Dishes.RIVER_FISH_SOUP.nutrition() + 3, "Meisterhaft sättigt nicht mehr");
        List<MobEffectInstance> soup = Dishes.RIVER_FISH_SOUP.effectInstances(DishQuality.MASTERFUL);
        helper.assertTrue(soup.size() == 1 && soup.getFirst().is(MobEffects.REGENERATION) && soup.getFirst().getAmplifier() == 1
                && soup.getFirst().getDuration() == 8 * 20 * 2, "Fischsuppe meisterhaft: " + soup);
        List<MobEffectInstance> feast = Dishes.ROYAL_FISH_FEAST.effectInstances(DishQuality.MASTERFUL);
        helper.assertTrue(feast.getFirst().is(MobEffects.REGENERATION) && feast.getFirst().getAmplifier() == 1,
                "Das Festmahl heilt stärker als II: " + feast.getFirst());
        List<MobEffectInstance> good = Dishes.RIVER_FISH_SOUP.effectInstances(DishQuality.GOOD);
        helper.assertTrue(good.getFirst().getAmplifier() == 0 && good.getFirst().getDuration() == 200, "Gut: " + good);
        helper.succeed();
    }

    // =====================================================================================
    // Der Kochgang
    // =====================================================================================

    /**
     * Am Herd: Flussfischsuppe mit einem Goldfisch (selten, +8) statt der Bachforelle. Solange gekocht wird, ist der Herd belegt und
     * brennt; nach der Mindestzeit mit 85 Punkten wird sie meisterhaft (85 + 8) – zwei Portionen; Goldfisch, Kartoffel, Zwiebel und zwei
     * Schüsseln sind fort, die Bachforelle bleibt. Dazu die Fortschritte „erstes Gericht“ und „meisterhaft“. Ein zweites Ergebnis für
     * denselben Gang zählt nicht; am Brett lässt sich keine Suppe kochen, und von weitem nicht.
     */
    private static void cook(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stove = station(helper, Station.STOVE, 3, 4);
        ServerPlayer player = cook(helper, "test-cook", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        inventory.add(new ItemStack(FishSpecies.BROOK_TROUT.item()));
        inventory.add(new ItemStack(FishSpecies.GOLDFISH.item()));
        inventory.add(new ItemStack(Items.POTATO, 3));
        inventory.add(new ItemStack(ModItems.ONION.get(), 2));
        inventory.add(new ItemStack(Items.BOWL, 4));
        Dish soup = Dishes.RIVER_FISH_SOUP;
        helper.assertTrue(Cooking.plan(player, soup, List.of()) != null, "Die Zutaten reichen nicht");
        // am Brett nicht, von weitem nicht
        BlockPos board = station(helper, Station.BOARD, 6, 4);
        helper.assertTrue(Cooking.request(player, board, soup.id(), List.of()) < 0, "Suppe am Schneidebrett");
        helper.assertTrue(Cooking.request(player, stove, "no_such_dish", List.of()) < 0, "Ein Gericht, das es nicht gibt");
        ServerPlayer far = cook(helper, "test-cook-far", 3.5, 2.5);
        far.teleportTo(level, stove.getX() + 12.0, stove.getY(), stove.getZ(), Set.of(), 0.0f, 0.0f, true);
        far.getInventory().add(new ItemStack(FishSpecies.BROOK_TROUT.item()));
        far.getInventory().add(new ItemStack(Items.POTATO));
        far.getInventory().add(new ItemStack(ModItems.ONION.get()));
        far.getInventory().add(new ItemStack(Items.BOWL, 2));
        helper.assertTrue(Cooking.request(far, stove, soup.id(), List.of()) < 0, "Von weitem gekocht");
        leave(far);

        int id = Cooking.request(player, stove, soup.id(), List.of(id(FishSpecies.GOLDFISH.item())));
        helper.assertTrue(id >= 0, "Der Herd kocht nicht");
        helper.assertTrue(Cooking.busy(level, stove), "Der Herd ist nicht belegt");
        helper.assertTrue(level.getBlockState(stove).getValue(KitchenStationBlock.LIT), "Der Herd brennt nicht");
        long start = level.getGameTime();
        DishQuality quality = Cooking.result(player, id, List.of(85), start + soup.minTicks());
        helper.assertTrue(quality == DishQuality.MASTERFUL, "Nicht meisterhaft: " + quality);
        helper.assertFalse(Cooking.busy(level, stove), "Der Herd bleibt belegt");
        ItemStack made = find(inventory, soup.item());
        helper.assertTrue(made.getCount() == soup.portions() && DishQuality.of(made) == DishQuality.MASTERFUL, "Gekocht: " + made);
        helper.assertTrue(count(inventory, FishSpecies.GOLDFISH.item()) == 0, "Der Goldfisch ist noch da");
        helper.assertTrue(count(inventory, FishSpecies.BROOK_TROUT.item()) == 1, "Die Bachforelle ist fort");
        helper.assertTrue(count(inventory, Items.POTATO) == 2 && count(inventory, ModItems.ONION.get()) == 1 && count(inventory, Items.BOWL) == 2,
                "Falsch verbraucht: Kartoffeln " + count(inventory, Items.POTATO) + ", Zwiebeln " + count(inventory, ModItems.ONION.get())
                        + ", Schüsseln " + count(inventory, Items.BOWL));
        helper.assertTrue(done(player, "kingdoms/first_dish") && done(player, "kingdoms/masterful_dish"), "Kein Fortschritt");
        helper.assertFalse(done(player, "kingdoms/world_kitchen"), "Die Küche der Welten nach einem Gericht");
        // dasselbe Ergebnis noch einmal: nichts
        helper.assertTrue(Cooking.result(player, id, List.of(100), start + 1000) == null, "Zweimal gekocht");
        helper.assertTrue(find(inventory, soup.item()).getCount() == soup.portions(), "Mehr Suppe als gekocht");
        leave(player);
        helper.succeed();
    }

    /**
     * Wer schneller fertig ist, als die Spiele dauern können, kocht nichts – und verliert nichts. Abbrechen (keine Punkte) kostet auch
     * nichts. Ein Ergebnis mit der falschen Zahl an Spielen zählt nicht.
     */
    private static void rushed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos oven = station(helper, Station.OVEN, 3, 4);
        ServerPlayer player = cook(helper, "test-cook-rush", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        inventory.add(new ItemStack(Cuisine.FLOUR.get(), 4));
        inventory.add(new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get(), 2));
        Dish bread = Dishes.FARMHOUSE_BREAD;
        long start = level.getGameTime();
        int id = Cooking.request(player, oven, bread.id(), List.of());
        helper.assertTrue(id >= 0, "Der Ofen backt nicht");
        helper.assertTrue(Cooking.result(player, id, List.of(100, 100), start + 20) == null, "In einer Sekunde gebacken");
        helper.assertTrue(count(inventory, bread.item()) == 0 && count(inventory, Cuisine.FLOUR.get()) == 4, "Zu schnell, aber etwas verbraucht");
        // abbrechen kostet nichts
        id = Cooking.request(player, oven, bread.id(), List.of());
        helper.assertTrue(Cooking.result(player, id, List.of(), start + 2000) == null && count(inventory, Cuisine.FLOUR.get()) == 4,
                "Abbrechen kostet etwas");
        // falsche Zahl an Spielen
        id = Cooking.request(player, oven, bread.id(), List.of());
        helper.assertTrue(Cooking.result(player, id, List.of(100), start + 2000) == null && count(inventory, Cuisine.FLOUR.get()) == 4,
                "Mit einem Spiel statt zweien gebacken");
        // so geht es: zwei Spiele, genug Zeit – köstlich (75 und 70)
        id = Cooking.request(player, oven, bread.id(), List.of());
        DishQuality quality = Cooking.result(player, id, List.of(75, 70), start + bread.minTicks());
        helper.assertTrue(quality == DishQuality.DELICIOUS && count(inventory, bread.item()) == bread.portions(), "Gebacken: " + quality);
        helper.assertTrue(count(inventory, Cuisine.FLOUR.get()) == 2, "Mehl: " + count(inventory, Cuisine.FLOUR.get()));
        leave(player);
        helper.succeed();
    }

    /**
     * Die Getränke (1.0 Beta 10): neun Gerichte in der Flasche, in jeder der sieben Welten mindestens eins; jedes braucht so viele
     * Glasflaschen, wie es Portionen gibt, trinkt sich wie ein Trank, auch satt, und lässt die Flasche übrig – auch meisterhaft.
     * Minztee am Herd: zwei Minze, Zucker und zwei Flaschen werden zu zwei Flaschen Tee; die dritte Flasche bleibt.
     */
    private static void drinks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Dish> drinks = Dishes.all().stream().filter(dish -> dish.vessel() == Dish.Vessel.BOTTLE).toList();
        helper.assertTrue(drinks.size() == 9, "Getränke: " + drinks.size());
        List<String> problems = new ArrayList<>();
        for (Dish.World world : Dish.World.realms()) {
            if (drinks.stream().noneMatch(dish -> dish.world() == world)) {
                problems.add(world + ": kein Getränk");
            }
        }
        var tester = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for (Dish dish : drinks) {
            boolean bottles = dish.needs().stream().anyMatch(need -> need.fish() == null && need.count() == dish.portions()
                    && need.examples().contains(Items.GLASS_BOTTLE));
            if (!bottles) {
                problems.add(dish.id() + ": braucht nicht je Portion eine Flasche");
            }
            for (DishQuality quality : List.of(DishQuality.SIMPLE, DishQuality.MASTERFUL)) {
                ItemStack stack = dish.make(quality, 1);
                var consumable = stack.get(net.minecraft.core.component.DataComponents.CONSUMABLE);
                var food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
                if (consumable == null || consumable.animation() != net.minecraft.world.item.ItemUseAnimation.DRINK) {
                    problems.add(dish.id() + " (" + quality + "): trinkt sich nicht");
                }
                if (food == null || !food.canAlwaysEat()) {
                    problems.add(dish.id() + " (" + quality + "): satt nicht trinkbar");
                }
                tester.getFoodData().setFoodLevel(10);
                ItemStack rest = stack.finishUsingItem(level, tester);
                if (!rest.is(Items.GLASS_BOTTLE)) {
                    problems.add(dish.id() + " (" + quality + "): lässt " + rest + " übrig");
                }
            }
        }
        // die Suppe bleibt ein Essen: nicht satt essbar, kein Trinken
        var soup = Dishes.RIVER_FISH_SOUP.make(DishQuality.SIMPLE, 1);
        if (soup.get(net.minecraft.core.component.DataComponents.FOOD).canAlwaysEat()
                || soup.get(net.minecraft.core.component.DataComponents.CONSUMABLE).animation() != net.minecraft.world.item.ItemUseAnimation.EAT) {
            problems.add("Die Suppe trinkt sich");
        }
        helper.assertTrue(problems.isEmpty(), "Getränke: " + problems);

        BlockPos stove = station(helper, Station.STOVE, 3, 4);
        ServerPlayer player = cook(helper, "test-cook-tea", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        inventory.add(new ItemStack(Cuisine.MINT.get(), 2));
        inventory.add(new ItemStack(Items.SUGAR));
        inventory.add(new ItemStack(Items.GLASS_BOTTLE, 3));
        Dish tea = Dishes.MINT_TEA;
        int id = Cooking.request(player, stove, tea.id(), List.of());
        helper.assertTrue(id >= 0, "Kein Minztee");
        DishQuality quality = Cooking.result(player, id, List.of(60), level.getGameTime() + tea.minTicks());
        helper.assertTrue(quality != null, "Der Tee ist nicht gekocht");
        helper.assertTrue(count(inventory, tea.item()) == 2, "Minztee: " + count(inventory, tea.item()));
        helper.assertTrue(count(inventory, Items.GLASS_BOTTLE) == 1 && count(inventory, Cuisine.MINT.get()) == 0 && count(inventory, Items.SUGAR) == 0,
                "Falsch verbraucht: Flaschen " + count(inventory, Items.GLASS_BOTTLE) + ", Minze " + count(inventory, Cuisine.MINT.get()));
        leave(player);
        helper.succeed();
    }

    /**
     * Die neuen Pflanzen (1.0 Beta 10): jede (außer dem Sternanis) ist ein Essen, jede kommt in mindestens zwei Gerichte, jede wächst
     * wild. Jede der sieben Welten hat nun mindestens zehn Gerichte.
     */
    private static void newPlants(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        var plants = Cuisine.newPlants();
        helper.assertTrue(plants.size() == 14, "Neue Pflanzen: " + plants.size());
        Set<net.minecraft.world.level.block.Block> wild = new HashSet<>();
        for (var patch : io.github.sirschrolli.kingdomsatwar.worldgen.WildCrops.PATCHES) {
            wild.add(patch.plant().get());
        }
        for (var plant : plants) {
            Item item = plant.get();
            long uses = Dishes.all().stream().filter(dish -> dish.needs().stream().anyMatch(need -> need.examples().contains(item))).count();
            if (uses < 2) {
                problems.add(id(item) + ": nur in " + uses + " Gerichten");
            }
            boolean food = new ItemStack(item).get(net.minecraft.core.component.DataComponents.FOOD) != null;
            if (food == (item == Cuisine.STAR_ANISE.get())) {
                problems.add(id(item) + (food ? ": Sternanis ist essbar" : ": nicht essbar"));
            }
            if (!wild.contains(plant.get().getBlock())) {
                problems.add(id(item) + ": wächst nicht wild");
            }
        }
        for (Dish.World world : Dish.World.realms()) {
            long count = Dishes.all().stream().filter(dish -> dish.world() == world).count();
            if (count < 10) {
                problems.add(world + ": nur " + count + " Gerichte");
            }
        }
        helper.assertTrue(problems.isEmpty(), "Neue Pflanzen: " + problems);
        helper.succeed();
    }

    /** Pfannkuchen: Der Milcheimer kommt leer zurück; drei Portionen, gut (50 und 50). */
    private static void remainder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stove = station(helper, Station.STOVE, 3, 4);
        ServerPlayer player = cook(helper, "test-cook-milk", 3.5, 2.5);
        Inventory inventory = player.getInventory();
        inventory.add(new ItemStack(Cuisine.FLOUR.get()));
        inventory.add(new ItemStack(Items.EGG));
        inventory.add(new ItemStack(Items.MILK_BUCKET));
        inventory.add(new ItemStack(Items.SUGAR));
        Dish pancakes = Dishes.PANCAKES;
        int id = Cooking.request(player, stove, pancakes.id(), List.of());
        helper.assertTrue(id >= 0, "Keine Pfannkuchen");
        DishQuality quality = Cooking.result(player, id, List.of(50, 50), level.getGameTime() + pancakes.minTicks());
        helper.assertTrue(quality == DishQuality.GOOD, "Nicht gut: " + quality);
        helper.assertTrue(count(inventory, pancakes.item()) == 3, "Pfannkuchen: " + count(inventory, pancakes.item()));
        helper.assertTrue(count(inventory, Items.MILK_BUCKET) == 0 && count(inventory, Items.BUCKET) == 1, "Kein leerer Eimer");
        helper.assertTrue(count(inventory, Items.EGG) == 0 && count(inventory, Items.SUGAR) == 0, "Ei oder Zucker übrig");
        leave(player);
        helper.succeed();
    }

    /**
     * Die Kochstellen: Das Brett braucht Halt (auf Luft fällt es), Herd und Ofen brennen, wenn man sie anfacht (und leuchten dann), und
     * gehen von selbst wieder aus.
     */
    private static void stations(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockState board = Kitchen.CUTTING_BOARD.get().defaultBlockState();
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.AIR.defaultBlockState());
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.AIR.defaultBlockState());
        helper.assertFalse(board.canSurvive(level, helper.absolutePos(new BlockPos(2, 2, 2))), "Das Brett schwebt");
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.OAK_PLANKS.defaultBlockState());
        helper.assertTrue(board.canSurvive(level, helper.absolutePos(new BlockPos(2, 2, 2))), "Das Brett hält nicht auf Holz");
        BlockPos stove = station(helper, Station.STOVE, 5, 5);
        helper.assertFalse(level.getBlockState(stove).getValue(KitchenStationBlock.LIT), "Der Herd brennt von selbst");
        helper.assertTrue(KitchenStationBlock.light(level.getBlockState(stove)) == 0, "Der kalte Herd leuchtet");
        KitchenStationBlock.kindle(level, stove);
        helper.assertTrue(level.getBlockState(stove).getValue(KitchenStationBlock.LIT), "Der Herd brennt nicht");
        helper.assertTrue(KitchenStationBlock.light(level.getBlockState(stove)) > 10, "Der Herd leuchtet nicht");
        helper.runAfterDelay(KitchenStationBlock.BURN_TICKS + 5, () -> {
            helper.assertFalse(level.getBlockState(stove).getValue(KitchenStationBlock.LIT), "Der Herd geht nicht aus");
            helper.succeed();
        });
    }
}
