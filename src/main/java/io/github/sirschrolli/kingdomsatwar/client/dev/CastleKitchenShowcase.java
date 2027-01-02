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

    // =====================================================================================
    // Eine ganze Burgküche mit gedeckter Tafel
    // =====================================================================================

    private static final int R = 3520;

    static void room(Deque<Step> steps) {
        quiet(steps);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(CastleKitchenShowcase::build));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(72);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(look(X - 5.6, 1.4, R - 3.4, X + 1.5, 0.9, R + 3.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.server(level -> {
            for (int x = X - 7; x <= X + 7; x++) {
                for (int z = R - 5; z <= R + 6; z++) {
                    BlockPos at = new BlockPos(x, Showcase.ground, z);
                    if (level.getBlockEntity(at) instanceof KitchenStationBlockEntity table) {
                        if (table.station().fire()) {
                            KitchenStationBlock.kindle(level, at);
                        }
                        Meal meal = switch (table.station()) {
                            case STOVE -> Dishes.GOULASH;
                            case SPIT -> Dishes.ROAST_GOOSE;
                            case CAULDRON -> Dishes.LENTIL_STEW;
                            case STONE_OVEN -> Dishes.RYE_LOAF;
                            default -> null;
                        };
                        if (meal != null) {
                            table.pretend(meal, things(meal), 300);
                        }
                    }
                }
            }
        }));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("raum_1_ganz"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));
        steps.add(look(X + 0.6, 1.2, R + 0.4, X + 4.6, 0.9, R + 5.6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raum_2_ecke"));
        steps.add(look(X + 2.6, 0.9, R + 2.2, X + 3.4, 1.2, R + 5.6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raum_3_spuele"));
        steps.add(look(X - 5.2, 1.7, R - 3.0, X - 0.5, 0.7, R + 0.4));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raum_4_tafel"));
        steps.add(look(X - 1.2, 1.0, R - 2.4, X - 0.6, 0.9, R + 0.3));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raum_5_gedeck"));
        steps.add(look(X - 1.6, 0.9, R + 1.6, X - 4.4, 0.7, R + 5.4));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raum_6_feuer"));
        // die Insel mit ihren vier Außenecken
        steps.add(look(X + 9.0, 1.8, R - 3.0, X + 12.0, 0.4, R + 0.6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("raum_7_insel"));
        steps.add(Step.command("gamemode creative"));
    }

    /** Die Küche im Bergfried der Stammburgen (die vier großen Reiche), wie sie in der Welt entsteht. */
    static void keep(Deque<Step> steps) {
        int cx = X + 240;
        int cz = R + 240;
        quiet(steps);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> {
            BlockPos center = new BlockPos(cx, Showcase.ground, cz);
            var realm = io.github.sirschrolli.kingdomsatwar.war.Realm.EISENMARK;
            var piece = new io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece(realm, center, net.minecraft.world.level.block.Rotation.NONE, 77L,
                    io.github.sirschrolli.kingdomsatwar.war.CastleStyle.Climate.TEMPERATE);
            var box = piece.getBoundingBox();
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                    level.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
                }
            }
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                    var part = new net.minecraft.world.level.levelgen.structure.BoundingBox(x << 4, level.getMinY(), z << 4, (x << 4) + 15, level.getMaxY(), (z << 4) + 15);
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(1), part,
                            new net.minecraft.world.level.ChunkPos(x, z), center);
                }
            }
        }));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(75);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(look(cx + 1.6, 1.3, cz - 13.2, cx - 6.4, 2.2, cz - 22.6));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(900));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("bergfried_1"));
        steps.add(look(cx - 3.0, 1.3, cz - 18.2, cx - 7.8, 2.2, cz - 22.8));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("bergfried_2"));
        steps.add(look(cx + 4.0, 1.3, cz - 19.0, cx - 7.0, 1.9, cz - 18.4));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("bergfried_3"));
        steps.add(Step.command("gamemode creative"));
    }

    private static void at(ServerLevel level, int x, int y, int z, net.minecraft.world.level.block.state.BlockState state) {
        level.setBlock(new BlockPos(x, Showcase.ground + y, z), state, Block.UPDATE_ALL);
    }

    private static net.minecraft.world.level.block.state.BlockState facing(Block block, Direction direction) {
        return block.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, direction);
    }

    private static void build(ServerLevel level) {
        int g = Showcase.ground;
        Showcase.fill(level, new BlockPos(X - 9, g - 1, R - 8), new BlockPos(X + 18, g - 1, R + 8), Blocks.COBBLESTONE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 9, g, R - 8), new BlockPos(X + 18, g + 8, R + 8), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 7, g - 1, R - 5), new BlockPos(X + 6, g - 1, R + 6), Blocks.SPRUCE_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 7, g, R + 6), new BlockPos(X + 6, g + 4, R + 6), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 6, g, R - 5), new BlockPos(X + 6, g + 4, R + 6), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 7, g + 5, R - 5), new BlockPos(X + 6, g + 5, R + 6), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        for (int x : new int[] {X - 6, X - 2, X + 2, X + 5}) {
            Showcase.fill(level, new BlockPos(x, g + 4, R - 5), new BlockPos(x, g + 4, R + 5), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.Z));
        }
        for (int[] at : new int[][] {{X - 4, R - 2}, {X, R + 2}, {X + 4, R - 2}, {X - 4, R + 3}}) {
            level.setBlockAndUpdate(new BlockPos(at[0], g + 4, at[1]), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // die Zeile an der Wand, um die Ecke und die Seite entlang
        Block counter = Kitchen.KITCHEN_COUNTER.get();
        at(level, X + 5, 0, R + 5, facing(counter, Direction.NORTH));
        at(level, X + 4, 0, R + 5, facing(counter, Direction.NORTH));
        at(level, X + 3, 0, R + 5, facing(Kitchen.KITCHEN_SINK.get(), Direction.NORTH));
        at(level, X + 2, 0, R + 5, facing(counter, Direction.NORTH));
        at(level, X + 1, 0, R + 5, facing(Kitchen.KITCHEN_STOVE.get(), Direction.NORTH));
        at(level, X, 0, R + 5, facing(counter, Direction.NORTH));
        at(level, X - 1, 0, R + 5, facing(Kitchen.ICE_CHEST.get(), Direction.NORTH));
        for (int z = R + 1; z <= R + 4; z++) {
            at(level, X + 5, 0, z, facing(counter, Direction.WEST));
        }
        at(level, X + 5, 0, R, facing(Kitchen.DOUGH_TABLE.get(), Direction.WEST));
        at(level, X + 5, 0, R - 1, facing(Kitchen.HAND_MILL.get(), Direction.WEST));
        at(level, X + 5, 0, R - 2, facing(Kitchen.BUTTER_CHURN.get(), Direction.WEST));
        at(level, X + 5, 1, R + 3, facing(Kitchen.CUTTING_BOARD.get(), Direction.WEST));
        // am Feuer
        at(level, X - 3, 0, R + 5, facing(Kitchen.STONE_OVEN.get(), Direction.NORTH));
        at(level, X - 5, 0, R + 4, facing(Kitchen.ROASTING_SPIT.get(), Direction.NORTH));
        at(level, X - 6, 0, R + 1, facing(Kitchen.GREAT_CAULDRON.get(), Direction.EAST));
        // darüber Schränke und Regale
        at(level, X + 5, 2, R + 5, facing(Kitchen.WALL_CABINET.get(), Direction.NORTH));
        at(level, X + 4, 2, R + 5, facing(Kitchen.WALL_CABINET.get(), Direction.NORTH));
        at(level, X + 3, 2, R + 5, facing(Kitchen.KITCHEN_SHELF.get(), Direction.NORTH));
        at(level, X + 2, 2, R + 5, facing(Kitchen.WALL_CABINET.get(), Direction.NORTH));
        at(level, X, 2, R + 5, facing(Kitchen.KITCHEN_SHELF.get(), Direction.NORTH));
        at(level, X + 5, 2, R + 2, facing(Kitchen.KITCHEN_SHELF.get(), Direction.WEST));
        at(level, X + 5, 2, R + 1, facing(Kitchen.WALL_CABINET.get(), Direction.WEST));
        at(level, X + 2, 3, R + 2, facing(Kitchen.POT_RACK.get(), Direction.NORTH));
        String[][] shelves = {{"honey_waffles", "castle_spice", "rye_loaf", "wooden_mug", "pewter_goblet", "butter"}, {"farmhouse_bread", "gingerbread_spice", "cheese", "wine", "mead", "apple_must"},
                {"flour", "minecraft:honey_bottle", "minecraft:apple", "minecraft:sugar", "minecraft:potion", "curd"}};
        BlockPos[] places = {new BlockPos(X + 3, g + 2, R + 5), new BlockPos(X, g + 2, R + 5), new BlockPos(X + 5, g + 2, R + 2)};
        for (int i = 0; i < places.length; i++) {
            if (level.getBlockEntity(places[i]) instanceof io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlockEntity shelf) {
                for (int slot = 0; slot < 6; slot++) {
                    String name = shelves[i][slot];
                    shelf.setItem(slot, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(name.contains(":") ? name : "kingdomsatwar:" + name))));
                }
            }
        }
        ServingShowcase.put(level, X + 5, g + 1, R + 4, 8, 8, 30, "farmhouse_bread");
        ServingShowcase.put(level, X + 5, g + 1, R + 1, 8, 8, 0, "butter");
        ServingShowcase.put(level, X, g + 1, R + 5, 8, 8, 0, "braided_loaf");
        // die Tafel mit roter Decke, Stühlen und Bänken
        for (int x = X - 3; x <= X + 1; x++) {
            for (int z = R - 1; z <= R; z++) {
                at(level, x, 0, z, io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.OAK_TABLE.get().defaultBlockState()
                        .setValue(io.github.sirschrolli.kingdomsatwar.block.TableBlock.CLOTH, io.github.sirschrolli.kingdomsatwar.block.TableCloth.RED));
            }
        }
        for (int x = X - 3; x <= X + 1; x++) {
            for (int z = R - 1; z <= R; z++) {
                BlockPos pos = new BlockPos(x, g, z);
                level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), Block.UPDATE_ALL);
            }
        }
        for (int x = X - 3; x <= X + 1; x++) {
            boolean bench = x == X - 2 || x == X - 1;
            Block seat = bench ? io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.OAK_BENCH.get() : io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.OAK_CHAIR.get();
            at(level, x, 0, R - 2, facing(seat, Direction.SOUTH));
            at(level, x, 0, R + 1, facing(seat, Direction.NORTH));
            boolean fine = x % 2 == 0;
            ServingShowcase.put(level, x, g + 1, R - 1, 7.0f, 4.4f, 180, fine ? "pewter_plate" : "wooden_plate");
            ServingShowcase.put(level, x, g + 1, R - 1, 13.6f, 9.0f, 0, fine ? "pewter_goblet" : "wooden_mug");
            ServingShowcase.put(level, x, g + 1, R, 9.0f, 11.6f, 0, fine ? "pewter_plate" : "wooden_plate");
        }
        ServingShowcase.put(level, X - 1, g + 1, R, 8.0f, 3.0f, 0, "candlestick");
        ServingShowcase.put(level, X - 3, g + 1, R, 8.0f, 3.0f, 20, "rye_loaf");
        ServingShowcase.put(level, X + 1, g + 1, R, 8.0f, 3.0f, 0, "strong_beer");
        ServingShowcase.put(level, X - 2, g + 1, R, 8.0f, 3.0f, 0, "spiced_wine");
        ServingShowcase.put(level, X, g + 1, R, 8.0f, 3.0f, 0, "minecraft:apple");
        // eine Kücheninsel daneben: vier Außenecken
        for (int x = X + 11; x <= X + 13; x++) {
            at(level, x, 0, R, facing(counter, Direction.NORTH));
            at(level, x, 0, R + 1, facing(counter, Direction.SOUTH));
        }
        at(level, X + 14, 0, R, facing(counter, Direction.EAST));
        at(level, X + 14, 0, R + 1, facing(counter, Direction.EAST));
        at(level, X + 10, 0, R, facing(counter, Direction.WEST));
        at(level, X + 10, 0, R + 1, facing(counter, Direction.WEST));
        for (int x = X + 10; x <= X + 14; x++) {
            for (int z = R; z <= R + 1; z++) {
                BlockPos pos = new BlockPos(x, g, z);
                level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), Block.UPDATE_ALL);
            }
        }
        // (auch die Zeile im Raum: jeder Schrank richtet sich nach seinen Nachbarn)
        for (int x = X - 1; x <= X + 5; x++) {
            for (int z = R + 1; z <= R + 5; z++) {
                BlockPos pos = new BlockPos(x, g, z);
                if (level.getBlockState(pos).is(counter)) {
                    level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), Block.UPDATE_ALL);
                }
            }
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

    /** Jedes Spiel der neuen Tische von Hand ({@link HandPlayer}): Hört es auf Maus und Taste? Die Punkte stehen im Protokoll. */
    static void byHand(Deque<Step> steps) {
        quiet(steps);
        steps.add(Step.server(CastleKitchenShowcase::stage));
        steps.add(Step.command("gamemode survival"));
        steps.add(look(X + 0.5, 0.0, Z - 0.4, X + 0.5, 0.9, Z + 2.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        for (Play play : plays()) {
            if (play.station().ordinal() < Station.GRILL.ordinal()) {
                continue;
            }
            String name = "hand_" + play.station().key();
            Spot spot = spots().stream().filter(each -> each.station() == play.station()).findFirst().orElseThrow();
            double middle = X + spot.bay() * 12 + spot.x() + 0.5;
            steps.add(Step.server(level -> {
                var inventory = player(level).getInventory();
                inventory.clearContent();
                things(play.meal()).forEach(inventory::add);
                inventory.add(new ItemStack(net.minecraft.world.item.Items.BOWL, 4));
            }));
            steps.add(look(middle, 0.0, Z - 0.2, middle, 0.9, Z + 2.5));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> {
                HandPlayer.reset();
                KitchenScreen screen = new KitchenScreen(spot.pos(), play.station());
                minecraft.gui.setScreen(screen);
                screen.select(play.meal());
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> screen().cook()));
            steps.add(Step.until(() -> {
                HandPlayer.tick(net.minecraft.client.Minecraft.getInstance());
                return screen() != null && screen().playing(0, 0.6f) || screen() == null || screen().shown();
            }, 1800));
            steps.add(Step.screenshot(name));
            steps.add(Step.until(() -> {
                HandPlayer.tick(net.minecraft.client.Minecraft.getInstance());
                return screen() == null || screen().shown();
            }, 1800));
            steps.add(Step.once(minecraft -> HandPlayer.report(minecraft, name)));
            steps.add(Step.screen(minecraft -> null));
            steps.add(Step.waitTicks(6));
        }
        steps.add(Step.command("gamemode creative"));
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
            // (die Höhe des Bodens steht erst fest, wenn die Welt da ist: die Stelle immer frisch ausrechnen)
            Spot spot = spots().stream().filter(each -> each.station() == play.station()).findFirst().orElseThrow();
            double middle = X + spot.bay() * 12 + spot.x() + 0.5;
            steps.add(Step.server(level -> {
                var inventory = player(level).getInventory();
                inventory.clearContent();
                things(play.meal()).forEach(inventory::add);
                inventory.add(new ItemStack(net.minecraft.world.item.Items.BOWL, 4));
            }));
            steps.add(look(middle, 0.0, Z - 0.2, middle, 0.9, Z + 2.5));
            steps.add(Step.waitTicks(10));
            steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new KitchenScreen(spot.pos(), play.station()).auto(play.meal(), play.skill()))));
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
