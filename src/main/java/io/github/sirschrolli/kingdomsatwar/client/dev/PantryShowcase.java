package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.brewing.Brew;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.FermentingBarrelBlockEntity;
import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.SmokehouseBlockEntity;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Vorführung der Räucherei und des Vorrats (2.2, {@code raeucherei}): zwei Räucherkammern über Lagerfeuern (durch die
 * Lattentür sieht man Schinken, Würste und Fische hängen), daneben Regale voller Einmachgläser und das Gärfass mit Essig; die
 * Räucherkammer aus der Nähe und offen, die Gläser im Inventar mit ihren Wirkungen.
 */
final class PantryShowcase {
    private static final int X = 100;
    private static final int Z = 2700;

    private PantryShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void pantry(Deque<Step> steps) {
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 12800"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        // die ganze Räucherei
        steps.add(look(X + 0.2, 0.4, Z - 3.6, X + 0.6, 1.3, Z + 1.5));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(80));
        shot(steps, "raeucherei_1_ueberblick");
        // eine Räucherkammer aus der Nähe, dann ganz nah: durch die Lamellen sieht man, was hängt
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(58)));
        steps.add(look(X - 0.5, 0.45, Z - 1.9, X - 0.5, 1.45, Z + 1.5));
        steps.add(Step.waitTicks(30));
        shot(steps, "raeucherei_2_kammer");
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        steps.add(look(X - 1.5, 0.0, Z + 0.2, X - 1.5, 1.55, Z + 1.5));
        steps.add(Step.waitTicks(20));
        shot(steps, "raeucherei_2b_nah");
        // die Regale mit den Gläsern
        steps.add(look(X + 2.2, 0.3, Z - 0.6, X + 3.0, 1.9, Z + 2.5));
        steps.add(Step.waitTicks(30));
        shot(steps, "raeucherei_3_regale");
        // offen: die Räucherkammer mit Rohem und Geräuchertem, im Inventar die Gläser
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            Item[] hotbar = {Pantry.SAUERKRAUT.get(), Pantry.PICKLED_BEETS.get(), Pantry.PICKLED_ONIONS.get(), Pantry.PICKLED_GARLIC.get(),
                    Pantry.APPLE_SAUCE.get(), Pantry.PRESERVED_BERRIES.get(), Pantry.ROLLMOPS.get(), Pantry.VINEGAR.get(), Pantry.GLASS_JAR.get()};
            for (int i = 0; i < hotbar.length; i++) {
                player.getInventory().setItem(i, new ItemStack(hotbar[i], i == 8 ? 12 : 1 + i % 3));
            }
            Item[] smoked = {Pantry.SMOKED_HAM.get(), Pantry.SMOKED_MEAT.get(), Pantry.SMOKED_SAUSAGE.get(), Pantry.SMOKED_FISH.get(),
                    Pantry.SMOKED_SALMON.get(), Items.PORKCHOP, Items.BEEF, Items.COD, Cuisine.RAW_SAUSAGE.get()};
            for (int i = 0; i < smoked.length; i++) {
                player.getInventory().setItem(9 + i, new ItemStack(smoked[i], 2 + i % 4));
            }
            player.getInventory().setItem(18, new ItemStack(Pantry.SMOKEHOUSE.get()));
            player.getInventory().setItem(19, new ItemStack(ModItems.CABBAGE.get(), 9));
            player.getInventory().setItem(20, new ItemStack(ModItems.ONION.get(), 7));
            player.getInventory().setItem(21, new ItemStack(ModItems.GARLIC.get(), 6));
            if (level.getBlockEntity(smokehousePos(0)) instanceof SmokehouseBlockEntity smokehouse) {
                player.openMenu(smokehouse);
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(20));
        // der Räucherschinken, der eingelegte Knoblauch, der Rollmops
        steps.add(Step.once(minecraft -> hover(minecraft, -72, -40)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("raeucherei_4_offen"));
        steps.add(Step.once(minecraft -> hover(minecraft, -72 + 18 * 3, 49)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("raeucherei_5_knoblauch"));
        steps.add(Step.once(minecraft -> hover(minecraft, -72 + 18 * 6, 49)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("raeucherei_6_rollmops"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(false));
    }

    /** Ein Bild der Welt: vorher den dicken Rauch der Lagerfeuer fort (ein wenig frischer Rauch steigt in den letzten Ticks). */
    private static void shot(Deque<Step> steps, String name) {
        steps.add(Step.once(minecraft -> minecraft.particleEngine.clearParticles()));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot(name));
    }

    private static BlockPos smokehousePos(int i) {
        return new BlockPos(X - 2 + i * 2, Showcase.ground + 1, Z + 1);
    }

    private static void stage(ServerLevel level, int g) {
        // Boden, Rückwand, Seitenwand, ein Dach aus Balken
        Showcase.fill(level, new BlockPos(X - 9, g - 1, Z - 9), new BlockPos(X + 9, g - 1, Z + 8), Blocks.COBBLESTONE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 9, g, Z - 9), new BlockPos(X + 9, g + 8, Z + 8), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g - 1, Z - 2), new BlockPos(X + 5, g - 1, Z + 3), Blocks.SPRUCE_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g, Z + 3), new BlockPos(X + 5, g + 4, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g, Z - 2), new BlockPos(X - 4, g + 4, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g + 5, Z - 2), new BlockPos(X + 5, g + 5, Z + 3), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 5, g, Z - 2), new BlockPos(X + 5, g + 4, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        for (int y = 0; y <= 4; y++) {
            level.setBlockAndUpdate(new BlockPos(X + 4, g + y, Z - 2), Blocks.SPRUCE_LOG.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(X - 3, g + y, Z - 2), Blocks.SPRUCE_LOG.defaultBlockState());
        }
        for (int x : new int[] {X - 3, X + 1, X + 4}) {
            level.setBlockAndUpdate(new BlockPos(x, g + 4, Z), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // zwei Räucherkammern über Lagerfeuern: Schinken und Würste, Fische
        BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
        Item[][] hanging = {
                {Pantry.SMOKED_HAM.get(), Pantry.SMOKED_SAUSAGE.get(), Pantry.SMOKED_HAM.get(), Pantry.SMOKED_SAUSAGE.get(), Pantry.SMOKED_MEAT.get(),
                        Pantry.SMOKED_SAUSAGE.get(), Pantry.SMOKED_HAM.get(), Cuisine.RAW_SAUSAGE.get(), Pantry.SMOKED_HAM.get()},
                {Pantry.SMOKED_FISH.get(), Pantry.SMOKED_FISH.get(), Pantry.SMOKED_FISH.get(), Pantry.SMOKED_SALMON.get(), Pantry.SMOKED_FISH.get(),
                        Pantry.SMOKED_SALMON.get(), Items.COD, Items.SALMON, Items.COD},
        };
        for (int i = 0; i < 2; i++) {
            BlockPos pos = smokehousePos(i);
            level.setBlockAndUpdate(pos.below(), fire);
            level.setBlockAndUpdate(pos, Pantry.SMOKEHOUSE.get().defaultBlockState().setValue(SmokehouseBlock.FACING, Direction.NORTH)
                    .setValue(SmokehouseBlock.LOW, true));
            if (level.getBlockEntity(pos) instanceof SmokehouseBlockEntity smokehouse) {
                for (int slot = 0; slot < hanging[i].length; slot++) {
                    smokehouse.setItem(slot, new ItemStack(hanging[i][slot], 1 + slot % 3));
                }
                smokehouse.serverTick(level);
            }
        }
        // Regale mit Einmachgläsern an der Rückwand, darunter das Gärfass mit Essig und ein Fass
        Item[][] shelves = {
                {Pantry.SAUERKRAUT.get(), Pantry.PICKLED_BEETS.get(), Pantry.PICKLED_ONIONS.get()},
                {Pantry.PICKLED_GARLIC.get(), Pantry.ROLLMOPS.get(), Pantry.APPLE_SAUCE.get()},
                {Pantry.PRESERVED_BERRIES.get(), Pantry.SAUERKRAUT.get(), Pantry.PICKLED_BEETS.get()},
                {Pantry.VINEGAR.get(), Pantry.GLASS_JAR.get(), Pantry.VINEGAR.get()},
        };
        for (int i = 0; i < shelves.length; i++) {
            BlockPos pos = new BlockPos(X + 2 + i % 2, g + 1 + i / 2, Z + 2);
            level.setBlockAndUpdate(pos, Blocks.SPRUCE_SHELF.defaultBlockState().setValue(ShelfBlock.FACING, Direction.NORTH));
            if (level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf) {
                for (int slot = 0; slot < 3; slot++) {
                    shelf.setItem(slot, new ItemStack(shelves[i][slot]));
                }
            }
        }
        BlockPos barrel = new BlockPos(X + 2, g, Z + 2);
        level.setBlockAndUpdate(barrel, Brewery.FERMENTING_BARREL.get().defaultBlockState().setValue(FermentingBarrelBlock.FACING, Direction.NORTH));
        if (level.getBlockEntity(barrel) instanceof FermentingBarrelBlockEntity cask) {
            ItemStack spoiled = Brew.spoiledMust();
            spoiled.setCount(3);
            cask.setItem(0, spoiled);
            cask.advance(level, Brew.FERMENT_TICKS);
        }
        level.setBlockAndUpdate(new BlockPos(X + 3, g, Z + 2), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 4, g, Z + 2), Blocks.HAY_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 3, g, Z + 2), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 3, g, Z + 1), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
    }

    /** Kamera mit den Füßen bei (x, ground + dy, z), Blick auf (tx, ground + tdy, tz). */
    private static Step look(double x, double dy, double z, double tx, double tdy, double tz) {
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

    private static void hover(Minecraft minecraft, double fromCenterX, double fromCenterY) {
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
}
