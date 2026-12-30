package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.KitchenShowcase.hover;
import static io.github.sirschrolli.kingdomsatwar.client.dev.KitchenShowcase.look;
import static io.github.sirschrolli.kingdomsatwar.client.dev.KitchenShowcase.screen;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.kitchen.KitchenScreen;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlockEntity;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;

/**
 * Vorführung der Burgküche (2.0): {@code burgkueche} zeigt die fünfzehn Kochtische in vier Nischen – kalt, während gekocht wird und mit dem fertigen Gericht –,
 * {@code minispiele} jedes Spiel der Tische mitten im Spiel, dazu Titelkarte, Kochbuch und Ergebnis.
 */
final class CastleKitchenShowcase {
    private static final int X = 180;
    private static final int Z = 3420;

    /** Ein Tisch in seiner Nische und was darauf kocht. */
    private record Spot(Station station, int bay, int x, Meal meal) {
        BlockPos pos() {
            return new BlockPos(X + this.bay * 12 + this.x, Showcase.ground + (this.station == Station.BOARD ? 1 : 0), Z + 2);
        }
    }

    private CastleKitchenShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static List<Spot> spots() {
        return List.of(
                new Spot(Station.GRILL, 0, -3, Dishes.SPARE_RIBS), new Spot(Station.SPIT, 0, -1, Dishes.SUCKLING_PIG),
                new Spot(Station.CAULDRON, 0, 1, Dishes.PEA_SOUP), new Spot(Station.STONE_OVEN, 0, 3, Dishes.RYE_LOAF),
                new Spot(Station.DOUGH_TABLE, 1, -3, Dishes.KRAPFEN), new Spot(Station.MILL, 1, -1, HomeCooking.byId("kingdomsatwar:kitchen/castle_spice")),
                new Spot(Station.CHURN, 1, 1, HomeCooking.byId("kingdomsatwar:kitchen/butter")), new Spot(Station.FISH_TABLE, 1, 3, Dishes.SMOKED_FISH_BOARD),
                new Spot(Station.CONFECTIONERY, 2, -3, Dishes.ALMOND_TART), new Spot(Station.COOLING_BARREL, 2, -1, Dishes.ASPIC),
                new Spot(Station.JUICE_PRESS, 2, 1, Dishes.APPLE_MUST), new Spot(Station.HERB_TABLE, 2, 3, Dishes.SPICED_WINE),
                new Spot(Station.STOVE, 3, -2, Dishes.GOULASH), new Spot(Station.OVEN, 3, 0, Dishes.CHEESECAKE), new Spot(Station.BOARD, 3, 2, Dishes.FARMERS_SALAD));
    }

    /** Je Zutat ein Beispiel. */
    private static List<ItemStack> things(Meal meal) {
        List<ItemStack> list = new ArrayList<>();
        for (Dish.Need need : meal.needs()) {
            list.add(new ItemStack(need.examples().getFirst(), need.count()));
        }
        return list;
    }

    // =====================================================================================
    // Die Tische in der Welt
    // =====================================================================================

    static void tables(Deque<Step> steps) {
        quiet(steps);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(CastleKitchenShowcase::stage));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(55);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(view(0, false));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(40));
        for (int bay = 0; bay < 4; bay++) {
            steps.add(view(bay, false));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("burgkueche_" + bay + "_kalt"));
        }
        steps.add(Step.server(level -> each(level, (table, spot) -> {
            if (spot.station().fire()) {
                KitchenStationBlock.kindle(level, spot.pos());
            }
            table.pretend(spot.meal(), things(spot.meal()), 260);
        })));
        for (int bay = 0; bay < 4; bay++) {
            int b = bay;
            steps.add(Step.server(level -> each(level, (table, spot) -> {
                if (spot.bay() == b) {
                    table.pretend(spot.meal(), things(spot.meal()), 260);
                }
            })));
            steps.add(view(bay, false));
            steps.add(Step.waitTicks(50));
            steps.add(Step.screenshot("burgkueche_" + bay + "_kocht"));
            steps.add(view(bay, true));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("burgkueche_" + bay + "_kocht_links"));
            steps.add(Step.waitTicks(100));
            steps.add(view(bay, false));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot("burgkueche_" + bay + "_gar"));
        }
        for (int bay = 0; bay < 4; bay++) {
            int b = bay;
            steps.add(view(bay, false));
            steps.add(Step.server(level -> each(level, (table, spot) -> {
                if (spot.bay() == b) {
                    table.present(spot.meal());
                }
            })));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("burgkueche_" + bay + "_fertig"));
        }
        steps.add(Step.command("gamemode creative"));
    }

    private interface Doing {
        void accept(KitchenStationBlockEntity table, Spot spot);
    }

    private static void each(ServerLevel level, Doing doing) {
        for (Spot spot : spots()) {
            if (level.getBlockEntity(spot.pos()) instanceof KitchenStationBlockEntity table) {
                doing.accept(table, spot);
            }
        }
    }

    /** Vor einer Nische: gerade davor oder näher von links oben. */
    private static Step view(int bay, boolean side) {
        double x = X + bay * 12 + 0.5;
        return side ? look(x + 3.4, 1.0, Z - 0.9, x + 0.4, 0.6, Z + 2.6) : look(x, 0.7, Z - 2.4, x, 0.65, Z + 2.5);
    }

    private static void stage(ServerLevel level) {
        int g = Showcase.ground;
        Showcase.fill(level, new BlockPos(X - 8, g - 1, Z - 8), new BlockPos(X + 44, g - 1, Z + 6), Blocks.COBBLESTONE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 8, g, Z - 8), new BlockPos(X + 44, g + 7, Z + 6), Blocks.AIR.defaultBlockState());
        for (int bay = 0; bay < 4; bay++) {
            int x = X + bay * 12;
            Showcase.fill(level, new BlockPos(x - 5, g - 1, Z - 4), new BlockPos(x + 5, g - 1, Z + 3), Blocks.SPRUCE_PLANKS.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 5, g, Z + 4), new BlockPos(x + 5, g + 4, Z + 4), Blocks.STONE_BRICKS.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 6, g, Z - 4), new BlockPos(x - 6, g + 4, Z + 4), Blocks.STONE_BRICKS.defaultBlockState());
            Showcase.fill(level, new BlockPos(x + 6, g, Z - 4), new BlockPos(x + 6, g + 4, Z + 4), Blocks.STONE_BRICKS.defaultBlockState());
            Showcase.fill(level, new BlockPos(x - 6, g + 5, Z - 4), new BlockPos(x + 6, g + 5, Z + 4), Blocks.DARK_OAK_PLANKS.defaultBlockState());
            for (int side : new int[] {-3, 0, 3}) {
                level.setBlockAndUpdate(new BlockPos(x + side, g + 4, Z), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
        for (Spot spot : spots()) {
            if (spot.station() == Station.BOARD) {
                level.setBlockAndUpdate(spot.pos().below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
            level.setBlock(spot.pos(), Kitchen.block(spot.station()).defaultBlockState().setValue(KitchenStationBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        }
    }

    private static void quiet(Deque<Step> steps) {
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes.learnAll(level.getServer())));
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 6000"));
    }

    // =====================================================================================
    // Die Minispiele
    // =====================================================================================

    /** Ein Spiel zum Vorführen: an welchem Tisch, für welches Gericht, wie gut gespielt, und wann das Bild entsteht. */
    private record Play(Station station, Meal meal, int skill, float early, float late) {}

    private static List<Play> plays() {
        return List.of(
                new Play(Station.GRILL, Dishes.SPARE_RIBS, 92, 0.35f, 0.7f), new Play(Station.CAULDRON, Dishes.PEA_SOUP, 84, 0.3f, 0.75f),
                new Play(Station.STONE_OVEN, Dishes.RYE_LOAF, 94, 0.3f, 0.8f), new Play(Station.SPIT, Dishes.SUCKLING_PIG, 90, 0.35f, 0.85f),
                new Play(Station.DOUGH_TABLE, Dishes.MAULTASCHEN, 92, 0.35f, 0.8f), new Play(Station.MILL, HomeCooking.byId("kingdomsatwar:kitchen/flour"), 90, 0.5f, 0.85f),
                new Play(Station.CHURN, Dishes.BUTTERMILK, 90, 0.35f, 0.8f), new Play(Station.FISH_TABLE, Dishes.SMOKED_FISH_BOARD, 92, 0.3f, 0.75f),
                new Play(Station.CONFECTIONERY, Dishes.ALMOND_TART, 100, 0.25f, 0.85f), new Play(Station.COOLING_BARREL, Dishes.ASPIC, 90, 0.4f, 0.85f),
                new Play(Station.JUICE_PRESS, Dishes.APPLE_MUST, 88, 0.4f, 0.9f), new Play(Station.HERB_TABLE, Dishes.HERB_TEA, 95, 0.3f, 0.7f),
                new Play(Station.STOVE, Dishes.GOULASH, 92, 0.5f, 0.8f), new Play(Station.STOVE, Dishes.SCHNITZEL, 92, 0.3f, 0.6f),
                new Play(Station.OVEN, Dishes.CHEESECAKE, 90, 0.4f, 0.7f), new Play(Station.BOARD, Dishes.FARMERS_SALAD, 92, 0.4f, 0.85f));
    }

    static void games(Deque<Step> steps) {
        quiet(steps);
        steps.add(Step.server(CastleKitchenShowcase::stage));
        steps.add(Step.command("gamemode survival"));
        steps.add(look(X + 0.5, 0.0, Z - 0.4, X + 0.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        int number = 0;
        for (Play play : plays()) {
            number++;
            String name = String.format(Locale.ROOT, "spiel_%02d_%s", number, play.station().key());
            BlockPos pos = spots().stream().filter(spot -> spot.station() == play.station()).findFirst().orElseThrow().pos();
            steps.add(Step.server(level -> {
                var inventory = player(level).getInventory();
                inventory.clearContent();
                things(play.meal()).forEach(inventory::add);
                inventory.add(new ItemStack(net.minecraft.world.item.Items.BOWL, 4));
            }));
            steps.add(look(pos.getX() + 0.5, 0.0, Z - 0.2, pos.getX() + 0.5, 0.9, Z + 2.5));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(pos, play.station()).auto(play.meal(), play.skill()))));
            steps.add(Step.waitTicks(8));
            steps.add(Step.once(minecraft -> hover(minecraft, 142, 93)));
            if (number == 1 || number == 6) {
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot(name + "_0_buch"));
            }
            steps.add(Step.once(minecraft -> screen().cook()));
            if (number == 1) {
                steps.add(Step.until(() -> screen() != null && screen().introducing(0), 200));
                steps.add(Step.screenshot(name + "_1_karte"));
            }
            steps.add(Step.until(() -> screen() != null && (screen().playing(0, play.early()) || screen().shown()), 1200));
            steps.add(Step.screenshot(name + "_2_frueh"));
            steps.add(Step.until(() -> screen() != null && (screen().playing(0, play.late()) || screen().shown()), 1200));
            steps.add(Step.screenshot(name + "_3_spaet"));
            if (number == 1 || number == 4 || number == 9) {
                steps.add(Step.until(() -> screen() != null && screen().shown(), 1500));
                steps.add(Step.screenshot(name + "_4_ergebnis"));
            }
            steps.add(Step.screen(minecraft -> null));
            steps.add(Step.waitTicks(6));
        }
        steps.add(Step.command("gamemode creative"));
    }
}
