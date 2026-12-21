package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.block.crop.BerryBushBlock;
import io.github.sirschrolli.kingdomsatwar.block.crop.SeaGrapeBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.kitchen.KitchenScreen;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Vorführung „Noch mehr Essen“ (1.0 Beta 10, {@code essen10}): die vierzehn neuen Pflanzen im Garten – reif bei Tag, aus der Nähe,
 * in ihren vier Stufen und bei Nacht (was reif ist, leuchtet) –, alle neuen Früchte und Gerichte auf einer Tafel, das Kochbuch mit
 * einem Getränk (die Flaschen als Zutat), Hitze halten und das Ergebnis, Getränke im Inventar, und Getränk, Spieß, Frucht und Torte
 * in der Hand: aus eigener Sicht, beim Trinken, von hinten und von vorn.
 */
final class MoreFoodShowcase {
    private static final int X = 420;
    private static final int Z = 3300;

    private MoreFoodShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static BlockPos stove() {
        return new BlockPos(X - 1, Showcase.ground, Z + 14);
    }

    private static BlockPos board() {
        return new BlockPos(X + 1, Showcase.ground + 1, Z + 14);
    }

    static void food(Deque<Step> steps) {
        // seit 1.0 Beta 11 muss man Rezepte lernen: für die Vorführung kann man alles
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes.learnAll(level.getServer())));
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> garden(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        // der ganze Garten bei Tag
        steps.add(KitchenShowcase.look(X + 0.5, 4.2, Z + 10.5, X + 0.5, 0.2, Z + 1.5));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("essen10_1_garten"));
        // aus der Nähe: links Oberwelt, Nether und End, rechts Schattenwelt, Feenreich, Urmeer und Abgrund
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));
        steps.add(KitchenShowcase.look(X - 3.0, 2.2, Z + 6.0, X - 3.0, 0.3, Z + 1.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("essen10_2_nah_links"));
        steps.add(KitchenShowcase.look(X + 4.0, 2.2, Z + 6.0, X + 4.0, 0.3, Z + 1.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("essen10_3_nah_rechts"));
        // vier Pflanzen in ihren vier Stufen (von Norden)
        steps.add(KitchenShowcase.look(X - 0.5, 2.4, Z - 10.5, X - 0.5, 0.3, Z - 5.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("essen10_4_stufen"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        // bei Nacht leuchtet, was reif ist
        steps.add(Step.command("time set 18000"));
        steps.add(KitchenShowcase.look(X + 0.5, 3.2, Z + 8.5, X + 0.5, 0.2, Z + 1.5));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("essen10_5_nacht"));
        steps.add(Step.command("time set 6000"));
        // alle neuen Früchte und Gerichte auf einer Tafel
        steps.add(Step.screen(minecraft -> new KitchenShowcase.DishSheet(sheet(), Component.literal("Noch mehr Essen – 1.0 Beta 10"))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("essen10_6_tafel"));
        steps.add(Step.screen(minecraft -> null));

        // das Kochbuch am Herd mit einem Getränk: Minztee, die Flaschen gehören zu den Zutaten
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> pantry(player(level))));
        steps.add(KitchenShowcase.look(X - 0.5, 0.0, Z + 11.6, X - 0.5, 0.9, Z + 14.5));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(stove(), Station.STOVE).auto(Dishes.MINT_TEA, 92))));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> KitchenShowcase.hover(minecraft, 108, 79)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("essen10_7_kochbuch"));
        steps.add(Step.once(minecraft -> KitchenShowcase.screen().cook()));
        steps.add(Step.until(() -> KitchenShowcase.screen() != null && KitchenShowcase.screen().playing(0, 0.55f), 900));
        steps.add(Step.screenshot("essen10_8_hitze"));
        steps.add(Step.until(() -> KitchenShowcase.screen() != null && KitchenShowcase.screen().shown(), 900));
        steps.add(Step.screenshot("essen10_9_ergebnis"));
        steps.add(Step.screen(minecraft -> null));
        // am Brett: ein Saft
        steps.add(KitchenShowcase.look(X + 1.5, 0.0, Z + 11.6, X + 1.5, 1.0, Z + 14.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(board(), Station.BOARD).auto(Dishes.GLOW_PEAR_JUICE, 90))));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> KitchenShowcase.hover(minecraft, 108, 79)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("essen10_10_brett"));
        steps.add(Step.screen(minecraft -> null));

        // Getränke und Neues im Inventar, die Wirkung im Tooltip
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            var inventory = player.getInventory();
            inventory.clearContent();
            inventory.setItem(0, Dishes.STAR_PUNCH.make(DishQuality.MASTERFUL, 2));
            inventory.setItem(1, Dishes.MINT_TEA.make(DishQuality.DELICIOUS, 2));
            inventory.setItem(2, Dishes.SHADOW_TEA.make(DishQuality.GOOD, 1));
            inventory.setItem(3, Dishes.INFERNO_SKEWER.make(DishQuality.SIMPLE, 2));
            inventory.setItem(4, new ItemStack(Cuisine.GLOW_PEARS.get(), 5));
            inventory.setItem(5, Dishes.STRAWBERRY_CAKE.make(DishQuality.GOOD, 4));
            inventory.setItem(6, new ItemStack(Cuisine.STAR_ANISE.get(), 3));
            inventory.setItem(7, Dishes.MARZIPAN.make(DishQuality.SIMPLE, 4));
            inventory.setItem(8, new ItemStack(Items.GLASS_BOTTLE, 3));
            for (int i = 0; i < 14; i++) {
                inventory.setItem(9 + i, new ItemStack(Cuisine.newPlants().get(i).get(), 8));
            }
            inventory.setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> KitchenShowcase.hover(minecraft, -72, 67)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("essen10_11_inventar"));
        steps.add(Step.screen(minecraft -> null));

        // in der Hand, eigene Sicht – der Blick geht über die Reichweite hinaus, so umrandet kein Block das Bild
        steps.add(KitchenShowcase.look(X + 0.5, 0.0, Z + 7.5, X + 0.5, 2.1, Z - 2.0));
        steps.add(Step.waitTicks(20));
        steps.add(hold(Dishes.STAR_PUNCH.make(DishQuality.MASTERFUL, 2)));
        steps.add(KitchenShowcase.handView());
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("essen10_12_hand_punsch"));
        // beim Trinken
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.waitTicks(14));
        steps.add(Step.screenshot("essen10_13_trinken"));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
        steps.add(Step.waitTicks(10));
        for (var shown : List.of(Dishes.INFERNO_SKEWER.make(DishQuality.GOOD, 1), new ItemStack(Cuisine.GLOW_PEARS.get(), 4),
                Dishes.STRAWBERRY_CAKE.make(DishQuality.GOOD, 1), Dishes.ALMOND_MILK.make(DishQuality.SIMPLE, 1))) {
            String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(shown.getItem()).getPath();
            steps.add(hold(shown));
            steps.add(KitchenShowcase.handView());
            steps.add(Step.waitTicks(15));
            steps.add(Step.screenshot("essen10_hand_" + name));
        }
        // von hinten und von vorn (der Garten im Hintergrund)
        steps.add(Step.hud(false));
        steps.add(hold(Dishes.STAR_PUNCH.make(DishQuality.MASTERFUL, 2)));
        steps.add(Step.server(level -> player(level).setItemInHand(InteractionHand.OFF_HAND, Dishes.STRAWBERRY_CAKE.make(DishQuality.GOOD, 1))));
        steps.add(KitchenShowcase.look(X + 0.5, 0.0, Z + 6.5, X + 0.5, 1.4, Z + 1.0));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("essen10_14_hinten"));
        steps.add(KitchenShowcase.look(X + 0.5, 0.0, Z + 6.5, X + 0.5, 1.4, Z + 12.0));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("essen10_15_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.command("gamemode creative"));
    }

    private static Step hold(ItemStack stack) {
        return Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().setItem(0, stack.copy());
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        });
    }

    /** Die vierzehn neuen Früchte und die fünfzig neuen Gerichte. */
    private static List<ItemStack> sheet() {
        List<ItemStack> list = new ArrayList<>();
        for (var plant : Cuisine.newPlants()) {
            list.add(new ItemStack(plant.get()));
        }
        boolean fresh = false;
        for (Dish dish : Dishes.all()) {
            fresh |= dish == Dishes.ROAST_LAMB_MINT;
            if (fresh && dish != Dishes.ROYAL_FISH_FEAST) {
                list.add(dish.item().getDefaultInstance());
            }
        }
        return list;
    }

    /** Was in der Speisekammer liegt: genug für Minztee und Glimmbirnensaft. */
    private static void pantry(ServerPlayer player) {
        var inventory = player.getInventory();
        inventory.clearContent();
        ItemStack[] items = {
                new ItemStack(Cuisine.MINT.get(), 6), new ItemStack(Items.SUGAR, 4), new ItemStack(Items.GLASS_BOTTLE, 6),
                new ItemStack(Cuisine.GLOW_PEARS.get(), 6), new ItemStack(Cuisine.STRAWBERRIES.get(), 6), new ItemStack(Cuisine.FIRE_FIGS.get(), 4),
                new ItemStack(Cuisine.FAE_ALMONDS.get(), 4), new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.EGG, 4),
        };
        for (int i = 0; i < items.length; i++) {
            inventory.setItem(i, items[i]);
        }
    }

    /** Der Garten: zwei Beete mit den vierzehn reifen Pflanzen auf ihrem Grund, nördlich davon vier Pflanzen in ihren Stufen, südlich die Küche. */
    private static void garden(ServerLevel level, int g) {
        Showcase.fill(level, new BlockPos(X - 14, g - 3, Z - 14), new BlockPos(X + 14, g - 2, Z + 18), Blocks.DIRT.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 14, g - 1, Z - 14), new BlockPos(X + 14, g - 1, Z + 18), Blocks.GRASS_BLOCK.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 14, g, Z - 14), new BlockPos(X + 14, g + 10, Z + 18), Blocks.AIR.defaultBlockState());
        // die beiden Beete (je sieben Pflanzen, je auf ihrem Grund), dazwischen ein Kiesweg
        List<Plant> front = List.of(new Plant(Cuisine.STRAWBERRY_BUSH.get(), Blocks.GRASS_BLOCK), new Plant(Cuisine.MINT_BUSH.get(), Blocks.DIRT),
                new Plant(Cuisine.FIRE_FIG_BUSH.get(), Blocks.NETHERRACK), new Plant(Cuisine.ASH_LEEK_BUSH.get(), Blocks.SOUL_SOIL),
                new Plant(Cuisine.STAR_ANISE_BUSH.get(), VoidBlocks.STARDUST.get()), new Plant(Cuisine.PEARL_ONION_BUSH.get(), Blocks.END_STONE),
                new Plant(Cuisine.MOON_SQUASH_VINE.get(), ShadowBlocks.SHADOW_GRASS.get()));
        List<Plant> back = List.of(new Plant(Cuisine.SHADOW_PLUM_BUSH.get(), ShadowBlocks.SHADOW_SOIL.get()),
                new Plant(Cuisine.FAE_ALMOND_BUSH.get(), FaeBlocks.FAE_SOIL.get()), new Plant(Cuisine.SUGAR_CAP_PATCH.get(), FaeBlocks.FAE_GRASS.get()),
                new Plant(null, Blocks.SAND), new Plant(Cuisine.SEA_ASPARAGUS_BUSH.get(), Blocks.SAND),
                new Plant(Cuisine.TANGLEROOT_BUSH.get(), AbyssBlocks.CHAOS_STONE.base().get()),
                new Plant(Cuisine.GLOW_PEAR_BUSH.get(), AbyssBlocks.WORLD_SEAM.get()));
        for (int i = 0; i < 7; i++) {
            int x = X - 6 + i * 2;
            bed(level, new BlockPos(x, g, Z + 3), front.get(i), 3);
            bed(level, new BlockPos(x, g, Z), back.get(i), 3);
        }
        // der Meersalat in einem kleinen Teich: Sand am Grund, die Pflanze im Wasser, ringsum fester Boden
        int pond = X - 6 + 3 * 2;
        level.setBlock(new BlockPos(pond, g - 2, Z), Blocks.SAND.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(pond, g - 1, Z), Cuisine.SEA_LETTUCE_PLANT.get().defaultBlockState().setValue(SeaGrapeBlock.AGE, 3),
                Block.UPDATE_CLIENTS);
        for (int x = X - 7; x <= X + 7; x++) {
            level.setBlock(new BlockPos(x, g - 1, Z + 1), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, g - 1, Z + 2), Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // vier Pflanzen in ihren vier Stufen, nördlich der Beete
        List<Plant> stages = List.of(new Plant(Cuisine.STRAWBERRY_BUSH.get(), Blocks.GRASS_BLOCK),
                new Plant(Cuisine.MOON_SQUASH_VINE.get(), ShadowBlocks.SHADOW_GRASS.get()),
                new Plant(Cuisine.SUGAR_CAP_PATCH.get(), FaeBlocks.FAE_GRASS.get()), new Plant(Cuisine.GLOW_PEAR_BUSH.get(), AbyssBlocks.WORLD_SEAM.get()));
        for (int k = 0; k < stages.size(); k++) {
            for (int stage = 0; stage < 4; stage++) {
                bed(level, new BlockPos(X - 9 + k * 5 + stage, g, Z - 5), stages.get(k), stage);
            }
        }
        // die Küche im Süden: Herd und Brett, nach Norden gewandt, hinter ihnen eine Ziegelwand
        Showcase.fill(level, new BlockPos(X - 3, g - 1, Z + 11), new BlockPos(X + 3, g - 1, Z + 15), Blocks.SPRUCE_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 3, g, Z + 15), new BlockPos(X + 3, g + 3, Z + 15), Blocks.BRICKS.defaultBlockState());
        level.setBlockAndUpdate(stove(), Kitchen.KITCHEN_STOVE.get().defaultBlockState().setValue(KitchenStationBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(board().below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(board(), Kitchen.CUTTING_BOARD.get().defaultBlockState().setValue(KitchenStationBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(new BlockPos(X - 2, g, Z + 14), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 2, g, Z + 14), Blocks.BARREL.defaultBlockState());
        KitchenStationBlock.kindle(level, stove());
    }

    private record Plant(BerryBushBlock bush, Block soil) {}

    private static void bed(ServerLevel level, BlockPos at, Plant plant, int stage) {
        level.setBlock(at.below(), plant.soil().defaultBlockState(), Block.UPDATE_CLIENTS);
        if (plant.bush() != null) {
            BlockState state = plant.bush().defaultBlockState().setValue(BerryBushBlock.AGE, stage);
            level.setBlock(at, state, Block.UPDATE_CLIENTS);
        }
    }
}
