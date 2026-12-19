package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.smithing.ForgeScreen;
import io.github.sirschrolli.kingdomsatwar.registry.Smithing;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
import io.github.sirschrolli.kingdomsatwar.smithing.SmithingAnvilBlock;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;

/**
 * Vorführung des Schmiedens (2.2, {@code schmiede}): die Werkstatt mit dem Schmiedeamboss neben Esse, Schleifstein und
 * Schmiedetisch; das Fenster im Takt mitten im Schmiedegang und mit seinem Ergebnis; geschmiedete Stücke im Inventar mit ihrer
 * Güte.
 */
final class SmithingShowcase {
    private static final int X = 140;
    private static final int Z = 2700;

    private SmithingShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void smithy(Deque<Step> steps) {
        steps.add(Step.command("difficulty peaceful"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("time set 12900"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        // die Werkstatt
        steps.add(look(X + 0.5, 0.0, Z - 1.9, X + 0.4, 0.75, Z + 1.6));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("schmiede_1_werkstatt"));
        // der Amboss aus der Nähe
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(55)));
        steps.add(look(X - 0.9, 0.1, Z - 1.3, X + 0.5, 0.75, Z + 0.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("schmiede_2_amboss"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        // das Fenster: ein Diamantschwert im Takt (9 Punkte: meisterhaft)
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> player(level).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD))));
        steps.add(look(X + 0.5, 0.0, Z - 1.4, X + 0.5, 0.9, Z + 0.5));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new ForgeScreen(0, InteractionHand.MAIN_HAND, 7L)
                .auto(2, 2, 1, 2, 2))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof ForgeScreen screen && screen.midway(), 1200));
        steps.add(Step.screenshot("schmiede_3_takt"));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof ForgeScreen screen && screen.shown(), 2400));
        steps.add(Step.screenshot("schmiede_4_meisterhaft"));
        steps.add(Step.screen(minecraft -> null));
        // geschmiedete Stücke im Inventar
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            Object[][] pieces = {
                    {Items.NETHERITE_SWORD, ForgeQuality.LEGENDARY}, {Items.DIAMOND_PICKAXE, ForgeQuality.MASTER},
                    {Items.IRON_CHESTPLATE, ForgeQuality.FINE}, {Items.IRON_AXE, ForgeQuality.SOLID}, {Items.IRON_SWORD, ForgeQuality.NONE},
                    {Items.DIAMOND_HELMET, ForgeQuality.MASTER}, {Items.IRON_BOOTS, ForgeQuality.FINE},
            };
            for (int i = 0; i < pieces.length; i++) {
                ItemStack stack = new ItemStack((Item) pieces[i][0]);
                ForgeQuality.apply(stack, (ForgeQuality) pieces[i][1]);
                player.getInventory().setItem(i, stack);
            }
            player.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 23));
            player.getInventory().setItem(10, new ItemStack(Items.DIAMOND, 7));
            player.getInventory().setItem(11, new ItemStack(Items.NETHERITE_INGOT, 2));
            player.getInventory().setItem(12, new ItemStack(Smithing.SMITHING_ANVIL.get()));
            player.getInventory().setSelectedSlot(4);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(new InventoryScreen(minecraft.player))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> hover(minecraft, -72, 67)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("schmiede_5_legendaer"));
        steps.add(Step.once(minecraft -> hover(minecraft, -72 + 18, 67)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("schmiede_6_spitzhacke"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(false));
    }

    private static void stage(ServerLevel level, int g) {
        Showcase.fill(level, new BlockPos(X - 9, g - 1, Z - 9), new BlockPos(X + 9, g - 1, Z + 8), Blocks.COBBLESTONE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 9, g, Z - 9), new BlockPos(X + 9, g + 8, Z + 8), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g - 1, Z - 3), new BlockPos(X + 5, g - 1, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g, Z + 3), new BlockPos(X + 5, g + 4, Z + 3), Blocks.BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g, Z - 3), new BlockPos(X - 4, g + 4, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 5, g, Z - 3), new BlockPos(X + 5, g + 4, Z + 3), Blocks.STONE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 4, g + 5, Z - 3), new BlockPos(X + 5, g + 5, Z + 3), Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int x : new int[] {X - 2, X + 3}) {
            level.setBlockAndUpdate(new BlockPos(x, g + 4, Z), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // der Schmiedeamboss in der Mitte
        level.setBlockAndUpdate(new BlockPos(X, g, Z + 1), Smithing.SMITHING_ANVIL.get().defaultBlockState()
                .setValue(SmithingAnvilBlock.FACING, Direction.NORTH));
        // links die Esse: Hochofen, Glut und ein Kessel voll Wasser zum Abschrecken
        level.setBlockAndUpdate(new BlockPos(X + 3, g, Z + 2), Blocks.BLAST_FURNACE.defaultBlockState()
                .setValue(FurnaceBlock.FACING, Direction.NORTH).setValue(FurnaceBlock.LIT, true));
        level.setBlockAndUpdate(new BlockPos(X + 4, g, Z + 2), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true)
                .setValue(CampfireBlock.SIGNAL_FIRE, false));
        level.setBlockAndUpdate(new BlockPos(X + 3, g + 1, Z + 2), Blocks.BRICKS.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X + 2, g, Z + 1), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        // rechts Schleifstein, Schmiedetisch und eine Truhe
        level.setBlockAndUpdate(new BlockPos(X - 2, g, Z + 2), Blocks.SMITHING_TABLE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 3, g, Z + 2), Blocks.GRINDSTONE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 3, g, Z + 1), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(X - 2, g, Z + 0), Blocks.BARREL.defaultBlockState());
        // ein Rüstungsständer mit geschmiedeter Rüstung
        net.minecraft.world.entity.decoration.ArmorStand stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(level,
                net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (stand != null) {
            stand.snapTo(X - 1.5 + 0.5, g, Z + 2.3, 180.0f, 0.0f);
            Item[] armor = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
            net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD,
                    net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
                    net.minecraft.world.entity.EquipmentSlot.FEET};
            for (int i = 0; i < armor.length; i++) {
                ItemStack piece = new ItemStack(armor[i]);
                ForgeQuality.apply(piece, ForgeQuality.MASTER);
                stand.setItemSlot(slots[i], piece);
            }
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            level.addFreshEntity(stand);
        }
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
