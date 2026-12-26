package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.backpack.BackpackContainer;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import io.github.sirschrolli.kingdomsatwar.registry.Minerals;
import java.util.Deque;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Der Rucksack ({@code rucksack}, 2.0): in der Hand (eigene Sicht, F5 vorn und hinten), das Fenster mit dem Tooltip des
 * Rucksacks, der große Rucksack mit sechs Reihen, das Rezept am Werktisch und der Schmiedetisch (Erweiterung + Rucksack +
 * verstärktes Leder = großer Rucksack).
 */
final class BackpackShowcase {
    private BackpackShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static BlockPos origin(ServerLevel level) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(0, 0, 0));
    }

    /** Setzt die Maus (in Oberflächen-Einheiten, vom Bildschirmmittelpunkt aus). */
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

    /**
     * Der getragene Rucksack öffnet sich (2.0, {@code rucksackb}): erst mit der echten Taste B (wie ein Spieler sie drückt),
     * dann über den neuen Knopf im Inventar.
     */
    static void worn(Deque<Step> steps) {
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.server(level -> {
            var player = level.getServer().getPlayerList().getPlayers().getFirst();
            io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories.set(player,
                    io.github.sirschrolli.kingdomsatwar.accessory.Worn.EMPTY.with(
                            io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot.BACK.first(),
                            packed(io.github.sirschrolli.kingdomsatwar.registry.Backpacks.BACKPACK.get(), 3)));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("rucksack_b_0_hinweis"));
        // die Taste B, wie sie ein Spieler drückt
        steps.add(Step.once(minecraft -> net.minecraft.client.KeyMapping.click(
                io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.BACKPACK.getKey())));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("rucksack_b_1_taste"));
        steps.add(Step.once(minecraft -> {
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Showcase] Rucksack mit B: {}",
                    minecraft.gui.screen() == null ? "nichts offen" : minecraft.gui.screen().getClass().getSimpleName());
            if (minecraft.player != null) {
                minecraft.player.closeContainer();
            }
        }));
        steps.add(Step.waitTicks(10));
        // das Inventar mit dem Knopf über dem des Zubehörs
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(
                new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("rucksack_b_2_inventar"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
    }

    /** Ein Rucksack, wie man ihn nach einem Ausflug trägt. */
    private static ItemStack packed(Item bag, int rows) {
        ItemStack stack = new ItemStack(bag);
        BackpackContainer container = new BackpackContainer(stack, rows);
        Object[][] load = {
                {Items.TORCH, 48}, {Items.BREAD, 12}, {Items.COBBLESTONE, 64}, {Items.IRON_INGOT, 9}, {Minerals.RAW_MITHRIL.get(), 5},
                {Items.OAK_LOG, 32}, {Items.ARROW, 40}, {Items.COAL, 23}, {Minerals.SALT.get(), 7}, {Items.LEATHER, 6},
                {Items.DIAMOND, 2}, {Items.REDSTONE, 18}, {Items.STRING, 11}, {Items.COOKED_BEEF, 8}, {Items.MAP, 1},
                {Items.WATER_BUCKET, 1}, {Items.GOLD_INGOT, 4}, {Items.LAPIS_LAZULI, 13},
        };
        int[] spots = rows == 6 ? new int[] {0, 1, 2, 4, 5, 9, 10, 13, 18, 20, 22, 27, 28, 31, 36, 40, 45, 49}
                : new int[] {0, 1, 2, 3, 5, 9, 10, 11, 13, 14, 18, 19, 22, 4, 6, 15, 20, 23};
        for (int i = 0; i < load.length; i++) {
            container.setItem(spots[i], new ItemStack((Item) load[i][0], (Integer) load[i][1]));
        }
        return stack;
    }

    /** Die Werkstatt, der Spieler davor, Rucksäcke und Zutaten in der Schnellleiste. */
    private static void setup(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        for (String command : new String[] {"gamerule advance_time false", "time set 6000", "weather clear", "gamerule spawn_mobs false",
                "kill @e[type=!minecraft:player]", "clear", "effect clear @s", "gamemode survival"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE).setBaseValue(2.6);
            BlockPos top = origin(level);
            Showcase.fill(level, top.offset(-12, -1, -12), top.offset(12, -1, 12), Blocks.SPRUCE_PLANKS.defaultBlockState());
            Showcase.fill(level, top.offset(-12, 0, -12), top.offset(12, 9, 12), Blocks.AIR.defaultBlockState());
            // eine Werkstatt im Norden: Steinwand, Werktisch, Schmiedetisch, Truhen, Laternen
            Showcase.fill(level, top.offset(-7, 0, -5), top.offset(7, 5, -5), Blocks.STONE_BRICKS.defaultBlockState());
            Showcase.fill(level, top.offset(-7, 5, -5), top.offset(7, 5, -5), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            level.setBlockAndUpdate(top.offset(-2, 0, -4), Blocks.CRAFTING_TABLE.defaultBlockState());
            level.setBlockAndUpdate(top.offset(2, 0, -4), Blocks.SMITHING_TABLE.defaultBlockState());
            level.setBlockAndUpdate(top.offset(-4, 0, -4), Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(top.offset(4, 0, -4), Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(top.offset(-3, 3, -4), Blocks.LANTERN.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, false));
            level.setBlockAndUpdate(top.offset(3, 3, -4), Blocks.LANTERN.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, false));
            Showcase.fill(level, top.offset(-3, 2, -4), top.offset(-3, 2, -4), Blocks.SPRUCE_SLAB.defaultBlockState());
            Showcase.fill(level, top.offset(3, 2, -4), top.offset(3, 2, -4), Blocks.SPRUCE_SLAB.defaultBlockState());
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 1.5, Set.of(), 180.0f, 12.0f, true);
            player.getInventory().setSelectedSlot(0);
            player.setItemInHand(InteractionHand.MAIN_HAND, packed(Backpacks.BACKPACK.get(), 3));
            player.getInventory().setItem(1, new ItemStack(Backpacks.LARGE_BACKPACK.get()));
            player.getInventory().setItem(2, new ItemStack(Backpacks.REINFORCED_LEATHER.get(), 6));
            player.getInventory().setItem(3, new ItemStack(Backpacks.BACKPACK_UPGRADE.get()));
            player.getInventory().setItem(4, new ItemStack(Minerals.MITHRIL_INGOT.get(), 2));
            player.getInventory().setItem(5, new ItemStack(Minerals.SEA_SILVER_INGOT.get(), 4));
            player.getInventory().setItem(6, new ItemStack(Minerals.CHAOS_IRON_INGOT.get(), 4));
            player.getInventory().setItem(7, new ItemStack(Items.CHEST));
            player.getInventory().setItem(8, new ItemStack(Items.TORCH, 16));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
    }

    /** Eigene Sicht, F5 von vorn und von hinten – für den Gegenstand in der Hand. */
    private static void handShots(Deque<Step> steps, String name) {
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot(name + "_1ich"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot(name + "_2vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot(name + "_3hinten"));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.waitTicks(4));
    }

    /**
     * Die 3D-Modelle ({@code rucksack3d}): je Rucksack in der Hand (eigene Sicht, F5 vorn und hinten), dann am Boden und im
     * Rahmen. Mit {@code -Dkingdomsatwar.variants=t1,t2} statt des fertigen Modells die Haltungen zur Wahl (Modelle
     * {@code item/<name>_3d_t1 …}, die {@code tools/backpack_models.py --variants} schreibt).
     */
    static void models(Deque<Step> steps) {
        setup(steps);
        String wanted = System.getProperty("kingdomsatwar.variants", "");
        for (String variant : wanted.isBlank() ? new String[] {""} : wanted.split(",")) {
            for (int i = 0; i < 2; i++) {
                Item item = i == 0 ? Backpacks.BACKPACK.get() : Backpacks.LARGE_BACKPACK.get();
                String base = i == 0 ? "backpack" : "large_backpack";
                steps.add(Step.server(any -> {
                    ItemStack stack = new ItemStack(item);
                    if (!variant.isBlank()) {
                        stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL,
                                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id(base + "_" + variant));
                    }
                    player(any).setItemInHand(InteractionHand.MAIN_HAND, stack);
                }));
                handShots(steps, base + "_" + (variant.isBlank() ? "3d" : variant));
            }
        }
        // am Boden (zwei Rucksäcke vor dem Spieler) und im Rahmen an der Wand
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = player.level();
            BlockPos top = origin(level);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            for (int i = 0; i < 2; i++) {
                var drop = new net.minecraft.world.entity.item.ItemEntity(level, top.getX() + 0.0 + i * 1.1, top.getY() + 0.05, top.getZ() - 0.6,
                        new ItemStack(i == 0 ? Backpacks.BACKPACK.get() : Backpacks.LARGE_BACKPACK.get()));
                drop.setDeltaMovement(0, 0, 0);
                drop.setNeverPickUp();
                drop.setUnlimitedLifetime();
                level.addFreshEntity(drop);
            }
            for (int i = 0; i < 2; i++) {
                var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, top.offset(-1 + i * 2, 2, -4), net.minecraft.core.Direction.SOUTH);
                frame.setItem(new ItemStack(i == 0 ? Backpacks.BACKPACK.get() : Backpacks.LARGE_BACKPACK.get()));
                level.addFreshEntity(frame);
            }
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 1.8, Set.of(), 180.0f, 38.0f, true);
        }));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("rucksack3d_boden"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            BlockPos top = origin(player.level());
            player.teleportTo(player.level(), top.getX() + 0.5, top.getY(), top.getZ() - 0.5, Set.of(), 180.0f, 8.0f, true);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("rucksack3d_rahmen"));
        steps.add(Step.hud(true));
    }

    static void backpack(Deque<Step> steps) {
        setup(steps);

        // --- in der Hand: der Rucksack und der große Rucksack, eigene Sicht und F5 ---
        for (int slot = 0; slot < 2; slot++) {
            String name = slot == 0 ? "rucksack" : "grosser_rucksack";
            int selected = slot;
            // der gewählte Platz gehört dem Spiel des Spielers (es meldet ihn dann selbst dem Server)
            steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(selected)));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot(name + "_1ich"));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot(name + "_2vorn"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot(name + "_3hinten"));
            steps.add(Step.hud(true));
        }
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));

        // --- das Fenster des Rucksacks, mit dem Tooltip des Rucksacks (Maus über seinem Platz in der Schnellleiste) ---
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ItemStack bag = player.getMainHandItem();
            bag.use(player.level(), player, InteractionHand.MAIN_HAND);
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen()
                instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, 60));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> hover(minecraft, 400, 0)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("rucksack_4fenster"));
        // Schnellleiste im Truhenfenster (3 Reihen): links -88 + 8, oben -84 + 143; Platz 0, Mitte des Platzes
        steps.add(Step.once(minecraft -> hover(minecraft, -88 + 8 + 8, -84 + 143 + 8)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("rucksack_5tooltip"));
        steps.add(Step.server(any -> player(any).closeContainer()));
        steps.add(Step.waitTicks(6));

        // --- der große Rucksack: sechs Reihen ---
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(1)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setItemInHand(InteractionHand.MAIN_HAND, packed(Backpacks.LARGE_BACKPACK.get(), 6));
            player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen()
                instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, 60));
        steps.add(Step.waitTicks(6));
        steps.add(Step.once(minecraft -> hover(minecraft, 400, 0)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("grosser_rucksack_4fenster"));
        steps.add(Step.server(any -> player(any).closeContainer()));
        steps.add(Step.waitTicks(6));

        // --- das Rezept am Werktisch ---
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = player.level();
            BlockPos table = origin(level).offset(-2, 0, -4);
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
                CraftingMenu menu = new CraftingMenu(id, inventory, ContainerLevelAccess.create(level, table));
                Item r = Backpacks.REINFORCED_LEATHER.get();
                Item m = Minerals.MITHRIL_INGOT.get();
                Item[] grid = {r, m, r, r, Items.CHEST, r, r, m, r};
                for (int i = 0; i < 9; i++) {
                    menu.getSlot(1 + i).set(new ItemStack(grid[i]));
                }
                return menu;
            }, Component.translatable("container.crafting")));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen()
                instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen, 60));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> hover(minecraft, 400, 0)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("rucksack_6rezept"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            for (int i = 1; i <= 9; i++) {
                player.containerMenu.getSlot(i).set(ItemStack.EMPTY);
            }
            player.closeContainer();
        }));
        steps.add(Step.waitTicks(6));

        // --- der Schmiedetisch: Erweiterung + Rucksack + verstärktes Leder = großer Rucksack ---
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = player.level();
            BlockPos table = origin(level).offset(2, 0, -4);
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
                SmithingMenu menu = new SmithingMenu(id, inventory, ContainerLevelAccess.create(level, table));
                menu.getSlot(0).set(new ItemStack(Backpacks.BACKPACK_UPGRADE.get()));
                menu.getSlot(1).set(packed(Backpacks.BACKPACK.get(), 3));
                menu.getSlot(2).set(new ItemStack(Backpacks.REINFORCED_LEATHER.get()));
                return menu;
            }, Component.translatable("container.upgrade")));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen()
                instanceof net.minecraft.client.gui.screens.inventory.SmithingScreen, 60));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> hover(minecraft, 400, 0)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("rucksack_7schmiede"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            for (int i = 0; i < 3; i++) {
                player.containerMenu.getSlot(i).set(ItemStack.EMPTY);
            }
            player.closeContainer();
        }));
        steps.add(Step.waitTicks(6));
    }
}
