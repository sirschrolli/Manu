package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.kitchen.KitchenScreen;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.Minerals;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Vorführung der großen Küche (1.0 Beta 9, {@code kueche}): die Küche mit Herd, Backofen und Schneidebrett; das Kochbuch am Herd;
 * die vier Minispiele mitten im Spiel – Rühren, Hitze halten, Wenden, Schneiden und Würzen – und ein Ergebnis; ein meisterhaftes
 * Gericht im Inventar; ein Gericht in der Hand (eigene Sicht und von außen); und alle einundsechzig Gerichte auf einer Tafel.
 */
final class KitchenShowcase {
    private static final int X = 180;
    private static final int Z = 3300;

    private KitchenShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static BlockPos stove() {
        return new BlockPos(X - 2, Showcase.ground, Z + 2);
    }

    private static BlockPos oven() {
        return new BlockPos(X, Showcase.ground, Z + 2);
    }

    private static BlockPos board() {
        return new BlockPos(X + 2, Showcase.ground + 1, Z + 2);
    }

    /** Das aufgeschlagene Kochbuch (2.0, „-Pshowcase=kochbuch“): alle Rezepte, was gerade geht, eine Suche, eine fremde Welt, ein gesperrtes Rezept, das Ergebnis. */
    static void cookbook(Deque<Step> steps) {
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes.learnAll(level.getServer())));
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> pantry(player(level))));
        steps.add(look(X + 0.5, 0.0, Z - 0.6, X + 0.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(stove(), Station.STOVE))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> screen().select(Dishes.GOULASH)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kochbuch_1_alle"));
        steps.add(Step.once(minecraft -> screen().show("READY", "")));
        steps.add(Step.once(minecraft -> hover(minecraft, 142, 93)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kochbuch_2_kochbar"));
        steps.add(Step.once(minecraft -> screen().show("ALL", "fisch")));
        steps.add(Step.once(minecraft -> hover(minecraft, -120, -40)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kochbuch_3_suche"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(oven(), Station.OVEN).knowing(java.util.Set.of("cheesecake", "moon_cake", "fire_fig_tart")))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> screen().show("ALL", "")));
        steps.add(Step.once(minecraft -> screen().select(Dishes.MOON_CAKE)));
        steps.add(Step.once(minecraft -> hover(minecraft, 400, 300)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kochbuch_4_ofen"));
        steps.add(Step.once(minecraft -> screen().show("NETHER", "")));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kochbuch_5_nether"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(look(X - 1.5, 0.0, Z - 0.2, X - 1.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(stove(), Station.STOVE).auto(Dishes.SCHNITZEL, 96))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> screen().cook()));
        steps.add(Step.until(() -> screen() != null && screen().shown(), 1200));
        steps.add(Step.screenshot("kochbuch_6_ergebnis"));
        steps.add(Step.screen(minecraft -> null));
    }

    /**
     * Zur Fehlersuche (1.0 Beta 11, beim Testen gemeldet: „man kann die Rezepte nicht anklicken und nicht kochen“): die Küche am Herd
     * offen, eine Minute lang – Zeit für echte Klicks von außen (XTest); alle fünf Sekunden ein Bild.
     */
    static void clickTest(Deque<Step> steps) {
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes.learnAll(level.getServer())));
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.server(level -> {
            for (BlockPos pos : List.of(stove(), oven())) {
                KitchenStationBlock.kindle(level, pos);
            }
        }));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> pantry(player(level))));
        steps.add(look(X - 1.5, 0.0, Z - 0.2, X - 1.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        // wie beim Spielen: der Spieler klickt den Herd an (der Server schickt das Fenster)
        steps.add(Step.once(minecraft -> {
            BlockPos stove = stove();
            minecraft.gameMode.useItemOn(minecraft.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(stove), net.minecraft.core.Direction.NORTH, stove, false));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Kueche] Fenster offen: {} (GUI-Maßstab {}, {}×{})",
                minecraft.gui.screen(), minecraft.getWindow().getGuiScale(), minecraft.getWindow().getGuiScaledWidth(),
                minecraft.getWindow().getGuiScaledHeight())));
        for (int i = 0; i < 12; i++) {
            steps.add(Step.screenshot("klick_" + String.format("%02d", i)));
            steps.add(Step.waitTicks(100));
        }
        steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Kueche] Ende: {}", minecraft.gui.screen())));
    }

    static void kitchen(Deque<Step> steps) {
        // seit 1.0 Beta 11 muss man Rezepte lernen: für die Vorführung kann man alles
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes.learnAll(level.getServer())));
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
        // als Zuschauer fällt die Kamera nicht zu Boden
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        // die Küche: Herd und Ofen brennen
        steps.add(Step.server(level -> {
            for (BlockPos pos : List.of(stove(), oven())) {
                KitchenStationBlock.kindle(level, pos);
            }
        }));
        steps.add(look(X + 0.5, 0.0, Z - 2.6, X + 0.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("kueche_1_kueche"));
        // der Herd aus der Nähe
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(50)));
        steps.add(look(X - 2.9, 0.4, Z - 0.1, X - 1.6, 1.0, Z + 2.4));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kueche_2_herd"));
        steps.add(look(X + 0.9, 0.3, Z - 0.3, X + 0.3, 0.6, Z + 2.4));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kueche_3_ofen"));
        steps.add(look(X + 2.5, 0.6, Z + 0.9, X + 2.5, 1.1, Z + 2.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("kueche_4_brett"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));

        // das Kochbuch am Herd: Zutaten im Inventar (drei Süßwasserfische zur Wahl), die Flussfischsuppe gewählt
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> pantry(player(level))));
        steps.add(look(X - 1.5, 0.0, Z - 0.2, X - 1.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(stove(), Station.STOVE).auto(Dishes.RIVER_FISH_SOUP, 96))));
        // die Maus über dem Knopf (so verdeckt kein Hinweis die Zutaten) – erst, wenn das Fenster sie freigegeben hat
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> hover(minecraft, 142, 93)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kueche_5_kochbuch"));
        // Rühren
        steps.add(Step.once(minecraft -> screen().cook()));
        steps.add(Step.until(() -> screen() != null && screen().introducing(0), 200));
        steps.add(Step.screenshot("kueche_6_karte"));
        steps.add(Step.until(() -> screen() != null && screen().playing(0, 0.55f), 600));
        steps.add(Step.screenshot("kueche_7_ruehren"));
        steps.add(Step.until(() -> screen() != null && screen().shown(), 900));
        steps.add(Step.screenshot("kueche_8_ergebnis"));
        steps.add(Step.screen(minecraft -> null));
        // Wenden: ein Schnitzel
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(stove(), Station.STOVE).auto(Dishes.SCHNITZEL, 75))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> screen().cook()));
        steps.add(Step.until(() -> screen() != null && screen().playing(0, 0.55f), 900));
        steps.add(Step.screenshot("kueche_9_wenden"));
        steps.add(Step.until(() -> screen() != null && screen().shown(), 900));
        steps.add(Step.screen(minecraft -> null));
        // Hitze halten: ein Bauernbrot im Backofen (erst Teig rühren, dann backen)
        steps.add(look(X + 0.5, 0.0, Z - 0.2, X + 0.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(oven(), Station.OVEN).auto(Dishes.FARMHOUSE_BREAD, 85, 82))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> screen().cook()));
        steps.add(Step.until(() -> screen() != null && screen().playing(1, 0.5f), 1500));
        steps.add(Step.screenshot("kueche_10_hitze"));
        steps.add(Step.until(() -> screen() != null && screen().shown(), 900));
        steps.add(Step.screen(minecraft -> null));
        // Schneiden und Würzen: eine Sushiplatte am Brett
        steps.add(look(X + 2.5, 0.0, Z - 0.2, X + 2.5, 1.0, Z + 2.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(board(), Station.BOARD).auto(Dishes.SUSHI_PLATTER, 96))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> screen().cook()));
        steps.add(Step.until(() -> screen() != null && screen().playing(0, 0.45f), 900));
        steps.add(Step.screenshot("kueche_11_schneiden"));
        steps.add(Step.until(() -> screen() != null && screen().playing(0, 0.85f), 900));
        steps.add(Step.screenshot("kueche_12_wuerzen"));
        steps.add(Step.until(() -> screen() != null && screen().shown(), 900));
        steps.add(Step.screenshot("kueche_13_sushi"));
        steps.add(Step.screen(minecraft -> null));
        // seit 1.1 die einfache Küche: zwölf Steaks auf einmal, ein kurzes Minispiel; dazu das Festmahl mit seinen acht Zutaten am Brett
        steps.add(Step.server(level -> player(level).getInventory().add(new ItemStack(net.minecraft.world.item.Items.BEEF, 40))));
        steps.add(look(X - 1.5, 0.0, Z - 0.2, X - 1.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(stove(), Station.STOVE)
                .auto(io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking.byId("minecraft:cooked_beef"), 96).amount(12))));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> hover(minecraft, 142, 93)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kueche_14_einfach"));
        steps.add(Step.once(minecraft -> screen().cook()));
        steps.add(Step.until(() -> screen() != null && screen().playing(0, 0.4f), 900));
        steps.add(Step.screenshot("kueche_15_einfach_wenden"));
        steps.add(Step.until(() -> screen() != null && screen().shown(), 900));
        steps.add(Step.screenshot("kueche_16_einfach_ergebnis"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(board(), Station.BOARD)
                .auto(io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking.byId("kingdomsatwar:feast"), 96))));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> hover(minecraft, 142, 93)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kueche_17_einfach_festmahl"));
        steps.add(Step.screen(minecraft -> null));

        // ein meisterhaftes Gericht im Inventar, mit allem, was es bewirkt
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().setItem(0, Dishes.ROYAL_FISH_FEAST.make(DishQuality.MASTERFUL, 4));
            player.getInventory().setItem(1, Dishes.TRUFFLE_RISOTTO.make(DishQuality.DELICIOUS, 1));
            player.getInventory().setItem(2, Dishes.CHEESECAKE.make(DishQuality.GOOD, 2));
            player.getInventory().setItem(3, Dishes.GOULASH.make(DishQuality.SIMPLE, 2));
            player.getInventory().setItem(4, new ItemStack(FishSpecies.GOLDFISH.item(), 2));
            player.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> hover(minecraft, -72, 67)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("kueche_14_meisterhaft"));
        steps.add(Step.once(minecraft -> hover(minecraft, -72 + 4 * 18, 67)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("kueche_15_fisch"));
        steps.add(Step.screen(minecraft -> null));
        // in der Hand, eigene Sicht (die Hand zeigt sich nur mit der Anzeige – der Chat bleibt aus)
        steps.add(handView());
        // der Blick geht über die Reichweite hinaus – so umrandet kein Block das Bild
        steps.add(look(X + 0.5, 0.0, Z - 1.7, X + 0.5, 1.95, Z + 3.0));
        steps.add(Step.waitTicks(20));
        steps.add(handView());
        steps.add(Step.screenshot("kueche_16_hand"));
        steps.add(Step.server(level -> player(level).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Kitchen.KITCHEN_STOVE.get()))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("kueche_17_hand_herd"));
        steps.add(Step.server(level -> player(level).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Kitchen.CUTTING_BOARD.get()))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("kueche_18_hand_brett"));
        // von außen: vor dem Herd, zum Raum gewandt, die Kamera vor ihm – hinter ihm die Küche
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> player(level).setItemInHand(InteractionHand.MAIN_HAND, Dishes.SUSHI_PLATTER.make(DishQuality.GOOD, 1))));
        steps.add(look(X - 0.6, 0.0, Z + 0.7, X - 0.6, 1.3, Z - 3.0));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("kueche_19_aussen"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        // alle Gerichte auf einer Tafel
        steps.add(Step.screen(minecraft -> new DishSheet()));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("kueche_20_gerichte"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
    }

    /** Anzeige an (sonst fehlt die Hand), aber Chat, Titel und Meldungen aus. */
    static Step handView() {
        return Step.once(minecraft -> {
            ShowcaseRunner.hideHand = false;
            if (minecraft.gui.hud.isHidden()) {
                minecraft.gui.hud.toggle();
            }
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.toastManager().clear();
        });
    }

    static KitchenScreen screen() {
        return Minecraft.getInstance().gui.screen() instanceof KitchenScreen screen ? screen : null;
    }

    /** Was in der Speisekammer liegt: genug für die Gerichte der Vorführung und manches mehr. */
    private static void pantry(ServerPlayer player) {
        var inventory = player.getInventory();
        inventory.clearContent();
        ItemStack[] items = {
                new ItemStack(FishSpecies.BROOK_TROUT.item(), 2), new ItemStack(FishSpecies.PIKE.item()), new ItemStack(FishSpecies.GOLDFISH.item()),
                new ItemStack(Items.POTATO, 8), new ItemStack(ModItems.ONION.get(), 6), new ItemStack(Items.BOWL, 6),
                new ItemStack(Items.PORKCHOP, 3), new ItemStack(Items.EGG, 6), new ItemStack(Items.BREAD, 4),
                new ItemStack(Cuisine.FLOUR.get(), 6), new ItemStack(Minerals.SALT.get(), 4), new ItemStack(Items.COD, 2),
                new ItemStack(Cuisine.RICE.get(), 6), new ItemStack(Items.DRIED_KELP, 6), new ItemStack(Items.BEEF, 4),
                new ItemStack(ModItems.TOMATO.get(), 4), new ItemStack(Items.CARROT, 4), new ItemStack(Cuisine.CHEESE.get(), 4),
                new ItemStack(ModItems.CABBAGE.get(), 2), new ItemStack(Items.SUGAR, 4), new ItemStack(Items.MILK_BUCKET),
        };
        for (int i = 0; i < items.length; i++) {
            inventory.setItem(i, items[i]);
        }
    }

    private static void stage(ServerLevel level, int g) {
        Showcase.fill(level, new BlockPos(X - 8, g - 1, Z - 8), new BlockPos(X + 8, g - 1, Z + 6), Blocks.COBBLESTONE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 8, g, Z - 8), new BlockPos(X + 8, g + 7, Z + 6), Blocks.AIR.defaultBlockState());
        // Boden aus Fichtendielen, hinten eine Ziegelwand, an den Seiten Stein, oben eine Balkendecke
        Showcase.fill(level, new BlockPos(X - 5, g - 1, Z - 3), new BlockPos(X + 5, g - 1, Z + 3), Blocks.SPRUCE_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 5, g, Z + 3), new BlockPos(X + 5, g + 4, Z + 3), Blocks.BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 5, g, Z - 3), new BlockPos(X - 5, g + 4, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 5, g, Z - 3), new BlockPos(X + 5, g + 4, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 5, g + 5, Z - 3), new BlockPos(X + 5, g + 5, Z + 3), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x : new int[] {X - 3, X + 3}) {
            level.setBlockAndUpdate(new BlockPos(x, g + 4, Z), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // die drei Kochstellen an der Wand, nach vorn gewandt; das Brett liegt auf einer Arbeitsplatte
        BlockState north = Kitchen.KITCHEN_STOVE.get().defaultBlockState().setValue(KitchenStationBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(stove(), north);
        level.setBlockAndUpdate(oven(), Kitchen.BAKE_OVEN.get().defaultBlockState().setValue(KitchenStationBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(board().below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(board(), Kitchen.CUTTING_BOARD.get().defaultBlockState().setValue(KitchenStationBlock.FACING, Direction.NORTH));
        // daneben Fässer, eine Truhe und ein Regal mit Töpfen
        level.setBlockAndUpdate(new BlockPos(X + 3, g, Z + 2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g, Z + 2), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 4, g, Z + 2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 3, g, Z + 2), Blocks.SMOKER.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 4, g + 1, Z + 2), Blocks.DECORATED_POT.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g + 1, Z + 2), Blocks.POTTED_RED_TULIP.defaultBlockState());
        // Gerichte in Rahmen an der Wand
        Dish[] shown = {Dishes.ROYAL_FISH_FEAST, Dishes.CHEESECAKE, Dishes.SUSHI_PLATTER, Dishes.GOULASH, Dishes.MOON_CAKE};
        for (int i = 0; i < shown.length; i++) {
            ItemFrame frame = new ItemFrame(level, new BlockPos(X - 2 + i, g + 3, Z + 2), Direction.NORTH);
            frame.setItem(shown[i].make(DishQuality.MASTERFUL, 1), false);
            level.addFreshEntity(frame);
        }
    }

    /** Kamera mit den Füßen bei (x, ground + dy, z), Blick auf (tx, ground + tdy, tz). */
    static Step look(double x, double dy, double z, double tx, double tdy, double tz) {
        return Step.once(minecraft -> {
            int g = Showcase.ground;
            double lx = tx - x;
            double ly = tdy - (dy + 1.62);
            double lz = tz - z;
            float yaw = (float) (-Math.atan2(lx, lz) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", x, g + dy, z, yaw, pitch));
        });
    }

    static void hover(Minecraft minecraft, double fromCenterX, double fromCenterY) {
        double scale = minecraft.getWindow().getGuiScale();
        double x = (minecraft.getWindow().getGuiScaledWidth() / 2.0 + fromCenterX) * scale;
        double y = (minecraft.getWindow().getGuiScaledHeight() / 2.0 + fromCenterY) * scale;
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, name.equals("xpos") ? x : y);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Gegenstände auf einer Tafel (doppelt groß, in Reihen) – ohne Angabe alle Gerichte der Küche. */
    static final class DishSheet extends Screen {
        private final List<ItemStack> items;
        private final Component heading;

        DishSheet() {
            this(Dishes.all().stream().map(dish -> dish.item().getDefaultInstance()).toList(),
                    Component.translatable("itemGroup.kingdomsatwar.kitchen"));
        }

        DishSheet(List<ItemStack> items, Component heading) {
            super(heading);
            this.items = items;
            this.heading = heading;
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            g.fillGradient(0, 0, this.width, this.height, 0xF0201410, 0xF0100a08);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            int count = this.items.size();
            // so viele Spalten, dass alles aufs Bild passt (bei hundert und mehr Gerichten kleinere Felder)
            int cell = count > 80 ? 28 : 34;
            int columns = Math.max(8, Math.min((this.width - 20) / cell, (int) Math.ceil(Math.sqrt(count * 1.9))));
            int rows = (count + columns - 1) / columns;
            int left = (this.width - columns * cell) / 2;
            int top = (this.height - rows * cell) / 2 + 6;
            float scale = (cell - 2) / 16.0f;
            g.centeredText(this.font, this.heading, this.width / 2, top - 16, 0xFFF0DCB4);
            for (int i = 0; i < count; i++) {
                int x = left + (i % columns) * cell;
                int y = top + (i / columns) * cell;
                g.fill(x + 1, y + 1, x + cell - 1, y + cell - 1, 0x40FFE8C0);
                g.pose().pushMatrix();
                g.pose().translate(x + 1, y + 1);
                g.pose().scale(scale, scale);
                g.item(this.items.get(i), 0, 0);
                g.pose().popMatrix();
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
