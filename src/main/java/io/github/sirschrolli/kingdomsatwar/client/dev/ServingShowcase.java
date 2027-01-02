package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingBlockEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;

/**
 * Die Speisen der 2.0 („-Pshowcase=gedeck“): eine gedeckte Tafel in der Halle, Torten und Braten Stück für Stück, wie man alles in der Hand trägt (von außen und
 * aus den eigenen Augen), beim Essen, im Rahmen und am Boden, und alle Bilder fürs Inventar („-Pshowcase=speisen“).
 */
final class ServingShowcase {
    private static final int X = 240;
    private static final int Z = 3300;

    private ServingShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    static ItemStack stack(String name) {
        Identifier id = name.contains(":") ? Identifier.parse(name) : Identifier.fromNamespaceAndPath("kingdomsatwar", name);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** Alle Bilder fürs Inventar, je hundertzwanzig auf einer Tafel. */
    static void icons(Deque<Step> steps) {
        steps.add(Step.waitForChunks(400));
        List<ItemStack> all = new ArrayList<>();
        for (Served served : Served.all()) {
            ItemStack stack = stack(served.id().toString());
            if (!stack.isEmpty()) {
                all.add(stack);
            }
        }
        for (int i = 0; i * 104 < all.size(); i++) {
            List<ItemStack> part = all.subList(i * 104, Math.min(all.size(), (i + 1) * 104));
            int number = i + 1;
            steps.add(Step.screen(minecraft -> new KitchenShowcase.DishSheet(part, Component.literal("Speisen " + number))));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("speisen_" + number));
        }
        steps.add(Step.screen(minecraft -> null));
    }

    static void put(ServerLevel level, int x, int y, int z, float px, float pz, float yaw, String name) {
        put(level, x, y, z, px, pz, yaw, name, 0);
    }

    private static void put(ServerLevel level, int x, int y, int z, float px, float pz, float yaw, String name, int eaten) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.getBlockState(pos).is(Kitchen.SERVED_DISH.get())) {
            level.setBlockAndUpdate(pos, Kitchen.SERVED_DISH.get().defaultBlockState());
        }
        if (level.getBlockEntity(pos) instanceof ServingBlockEntity table) {
            ItemStack stack = stack(name);
            if (!stack.isEmpty() && table.put(stack, px, pz, yaw) && eaten > 0) {
                table.showEaten(table.places().size() - 1, eaten);
            }
        }
    }

    private static void stage(ServerLevel level, int g) {
        Showcase.fill(level, new BlockPos(X - 9, g - 1, Z - 9), new BlockPos(X + 9, g - 1, Z + 9), Blocks.COBBLESTONE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 9, g, Z - 9), new BlockPos(X + 9, g + 7, Z + 9), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 7, g - 1, Z - 5), new BlockPos(X + 7, g - 1, Z + 5), Blocks.SPRUCE_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 7, g, Z - 5), new BlockPos(X + 7, g + 4, Z - 5), Blocks.STONE_BRICKS.defaultBlockState());
        for (int x = X - 6; x <= X + 6; x += 4) {
            Showcase.fill(level, new BlockPos(x, g, Z - 5), new BlockPos(x, g + 4, Z - 5), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
        }
        Showcase.fill(level, new BlockPos(X - 7, g + 5, Z - 5), new BlockPos(X + 7, g + 5, Z + 1), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x : new int[] {X - 4, X, X + 4}) {
            level.setBlockAndUpdate(new BlockPos(x, g + 4, Z - 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // die lange Tafel
        Showcase.fill(level, new BlockPos(X - 4, g, Z - 1), new BlockPos(X + 4, g, Z), ModBlocks.OAK_TABLE.get().defaultBlockState());
        int y = g + 1;
        put(level, X, y, Z - 1, 8, 8, 0, "royal_fish_feast");
        put(level, X - 2, y, Z - 1, 8, 8, 0, "roast_goose");
        put(level, X + 2, y, Z - 1, 8, 8, 0, "suckling_pig");
        put(level, X - 4, y, Z - 1, 8, 8, 0, "strawberry_cake");
        put(level, X + 4, y, Z - 1, 8, 8, 0, "moon_cake");
        put(level, X - 1, y, Z - 1, 8, 8, 0, "bread_platter");
        put(level, X + 1, y, Z - 1, 8, 8, 0, "roast_chicken");
        put(level, X - 3, y, Z - 1, 4, 8, 0, "wine");
        put(level, X - 3, y, Z - 1, 11, 6, 0, "cheese_wheel");
        put(level, X + 3, y, Z - 1, 5, 6, 0, "mead");
        put(level, X + 3, y, Z - 1, 11, 9, 0, "farmhouse_bread");
        String[][] front = {{"goulash", "strong_beer"}, {"schnitzel", "spiced_wine"}, {"river_fish_soup", "ale"}, {"pancakes", "strawberry_milk"}, {"venison_ragout", "elder_wine"},
                {"fish_meuniere", "wheat_beer"}, {"minecraft:beetroot_soup", "apple_must"}, {"farmers_salad", "berry_juice"}, {"cheesecake", ""}};
        for (int i = 0; i < front.length; i++) {
            put(level, X - 4 + i, y, Z, 5.0f, 10.5f, 0, front[i][0]);
            if (!front[i][1].isEmpty()) {
                put(level, X - 4 + i, y, Z, 13.0f, 4.0f, 0, front[i][1]);
            }
        }
        put(level, X - 2, y, Z, 13.0f, 13.0f, 0, "minecraft:apple");
        put(level, X + 1, y, Z, 13.0f, 13.0f, 20, "minecraft:bread");
        put(level, X + 3, y, Z, 13.0f, 13.0f, 0, "minecraft:golden_apple");
        // an der Wand gerahmte Speisen, am Boden Hingeworfenes
        String[] framed = {"goulash", "minecraft:apple", "wine", "cheesecake", "fried_potatoes"};
        for (int i = 0; i < framed.length; i++) {
            ItemFrame frame = new ItemFrame(level, new BlockPos(X - 5 + i * 2 + (i > 2 ? 1 : 0), g + 2, Z - 4), Direction.SOUTH);
            frame.setItem(stack(framed[i]), false);
            level.addFreshEntity(frame);
        }
        // eine zweite Reihe: Stück für Stück
        Showcase.fill(level, new BlockPos(X - 6, g, Z + 7), new BlockPos(X + 6, g, Z + 7), ModBlocks.OAK_TABLE.get().defaultBlockState());
        for (int i = 0; i < 4; i++) {
            put(level, X - 6 + i, y, Z + 7, 8, 8, 0, "cheesecake", i);
            put(level, X - 1 + i, y, Z + 7, 8, 8, 0, "roast_goose", i);
        }
        put(level, X + 4, y, Z + 7, 8, 8, 0, "roast_pork", 0);
        put(level, X + 5, y, Z + 7, 8, 8, 0, "roast_pork", 1);
        put(level, X + 6, y, Z + 7, 8, 8, 0, "game_pie", 1);
    }

    static void table(Deque<Step> steps) {
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(60);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(KitchenShowcase.look(X + 0.5, 0.6, Z + 5.4, X + 0.5, 0.9, Z - 0.5));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("gedeck_1_tafel"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(45)));
        steps.add(KitchenShowcase.look(X - 2.4, 0.9, Z + 2.9, X - 1.6, 0.9, Z - 0.4));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gedeck_2_links"));
        steps.add(KitchenShowcase.look(X + 3.6, 0.9, Z + 2.9, X + 2.8, 0.9, Z - 0.4));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gedeck_3_rechts"));
        steps.add(KitchenShowcase.look(X + 0.5, 1.9, Z + 9.9, X + 0.4, 0.7, Z + 7.2));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(90)));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gedeck_4_stuecke"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(50)));
        steps.add(KitchenShowcase.look(X - 0.5, 0.2, Z + 3.4, X - 0.5, 2.2, Z - 4.5));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("gedeck_5_rahmen"));
    }

    /** Tische, Möbel und Vorräte der Burgküche: im Inventar, in der Hand (F5 und eigene Sicht) und hingeworfen. */
    static void gear(Deque<Step> steps) {
        List<ItemStack> all = new ArrayList<>();
        Kitchen.stations().forEach(block -> all.add(new ItemStack(block)));
        Kitchen.furniture().forEach(block -> all.add(new ItemStack(block.get())));
        for (String more : new String[] {"oak_table", "oak_chair", "oak_bench", "wooden_mug", "pewter_goblet", "wooden_plate", "pewter_plate", "candlestick", "cream", "butter", "curd",
                "lard", "dough", "castle_spice", "gingerbread_spice", "raw_goose", "peas", "lentils", "millet"}) {
            all.add(stack(more));
        }
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(KitchenShowcase.look(X + 0.5, 0.0, Z + 3.0, X + 0.5, 1.5, Z + 12.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        // (noch einmal: Beim ersten Mal war der Boden beim Spieler noch nicht da, er sank hinein)
        steps.add(KitchenShowcase.look(X + 0.5, 0.0, Z + 3.0, X + 0.5, 1.5, Z + 12.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screen(minecraft -> new KitchenShowcase.DishSheet(all, Component.literal("Küche"))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("geraet_0_inventar"));
        steps.add(Step.screen(minecraft -> null));
        for (int i = 0; i < all.size(); i += 2) {
            ItemStack main = all.get(i);
            ItemStack off = i + 1 < all.size() ? all.get(i + 1) : ItemStack.EMPTY;
            String name = String.format(java.util.Locale.ROOT, "geraet_%02d_", i / 2 + 1) + BuiltInRegistries.ITEM.getKey(main.getItem()).getPath();
            steps.add(Step.server(level -> {
                player(level).setItemInHand(InteractionHand.MAIN_HAND, main.copy());
                player(level).setItemInHand(InteractionHand.OFF_HAND, off.copy());
            }));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot(name + "_vorn"));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(KitchenShowcase.handView());
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot(name + "_ich"));
        }
        steps.add(Step.server(level -> {
            player(level).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player(level).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            for (int i = 0; i < all.size(); i++) {
                ItemEntity item = new ItemEntity(level, X - 3.0 + i % 10 * 0.75, Showcase.ground + 0.1, Z + 5.0 + i / 10 * 0.8, all.get(i).copy(), 0, 0, 0);
                item.setNeverPickUp();
                level.addFreshEntity(item);
            }
        }));
        steps.add(KitchenShowcase.look(X + 0.8, 0.9, Z + 1.8, X + 0.8, 0.1, Z + 6.2));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geraet_boden"));
    }

    /** Wie man die Speisen trägt: von vorn, von der Seite und aus den eigenen Augen, dazu beim Essen. */
    static void hands(Deque<Step> steps) {
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("effect give @s hunger 1 200 true"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(KitchenShowcase.look(X + 0.5, 0.0, Z + 3.0, X + 0.5, 1.5, Z + 12.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        String[][] shown = {{"roast_goose", "strong_beer"}, {"goulash", "spiced_wine"}, {"fried_potatoes", "ale"}, {"minecraft:bread", "minecraft:honey_bottle"}, {"inferno_skewer", "minecraft:apple"},
                {"candy_apple", "minecraft:cooked_beef"}};
        for (String[] pair : shown) {
            String name = pair[0].replace("minecraft:", "");
            steps.add(Step.server(level -> {
                player(level).setItemInHand(InteractionHand.MAIN_HAND, stack(pair[0]));
                player(level).setItemInHand(InteractionHand.OFF_HAND, stack(pair[1]));
            }));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("trag_" + name + "_vorn"));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(KitchenShowcase.handView());
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("trag_" + name + "_ich"));
        }
        // beim Essen: von vorn und aus den eigenen Augen
        for (String name : new String[] {"goulash", "strong_beer", "minecraft:apple"}) {
            String file = name.replace("minecraft:", "");
            steps.add(Step.server(level -> {
                player(level).getFoodData().setFoodLevel(6);
                player(level).setItemInHand(InteractionHand.MAIN_HAND, stack(name));
                player(level).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            }));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot("isst_" + file + "_vorn"));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot("isst_" + file + "_ich"));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(Step.waitTicks(12));
        }
        // am Boden
        steps.add(Step.server(level -> {
            player(level).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            String[] thrown = {"goulash", "roast_goose", "ale", "minecraft:apple", "tomato", "farmhouse_bread"};
            for (int i = 0; i < thrown.length; i++) {
                ItemEntity item = new ItemEntity(level, X - 1.5 + i * 0.8, Showcase.ground + 0.1, Z + 5.6, stack(thrown[i]), 0, 0, 0);
                item.setNeverPickUp();
                level.addFreshEntity(item);
            }
        }));
        steps.add(KitchenShowcase.look(X + 0.5, 0.0, Z + 3.0, X + 0.5, 0.1, Z + 5.6));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("boden"));
    }
}
