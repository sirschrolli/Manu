package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackContainer;
import io.github.sirschrolli.kingdomsatwar.client.accessory.AccessoryScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.Backpacks;
import java.util.Deque;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Das Zubehör ({@code zubehoer}, 2.0): das Zubehörfenster (voll ausgestattet, mit Tooltip, der Held gedreht), der Knopf im
 * Inventar, der Rucksack auf dem Rücken (F5 hinten und vorn, der große, mit Brustpanzer, beim Schleichen) und Ring, Amulett,
 * Armreif und Gürtel in der Hand (eigene Sicht und F5 vorn).
 */
final class AccessoryShowcase {
    private AccessoryShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static BlockPos origin(ServerLevel level) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(0, 0, 0));
    }

    private static ItemStack piece(Accessory accessory) {
        return new ItemStack(AccessoryItems.get(accessory));
    }

    /** Was der Held trägt: Rucksack, Mond- und Herzamulett, Stärke und Vampir, Flink- und Dornenreif, Kraftgürtel. */
    private static Worn outfit(Item bag, int rows) {
        ItemStack pack = new ItemStack(bag);
        BackpackContainer container = new BackpackContainer(pack, rows);
        container.setItem(0, new ItemStack(Items.TORCH, 32));
        container.setItem(1, new ItemStack(Items.BREAD, 9));
        return Worn.EMPTY.with(0, pack)
                .with(1, piece(Accessory.MOON_AMULET)).with(2, piece(Accessory.HEART_AMULET))
                .with(3, piece(Accessory.STRENGTH_RING)).with(4, piece(Accessory.VAMPIRE_RING))
                .with(5, piece(Accessory.QUICK_BRACELET)).with(6, piece(Accessory.THORN_BRACELET))
                .with(7, piece(Accessory.POWER_BELT));
    }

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
            player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE).setBaseValue(2.8);
            BlockPos top = origin(level);
            Showcase.fill(level, top.offset(-12, -1, -12), top.offset(12, -1, 12), Blocks.SPRUCE_PLANKS.defaultBlockState());
            Showcase.fill(level, top.offset(-12, 0, -12), top.offset(12, 9, 12), Blocks.AIR.defaultBlockState());
            // hinter dem Spieler (im Süden) eine Wand mit Laternen, damit F5 von vorn einen ruhigen Hintergrund hat
            Showcase.fill(level, top.offset(-7, 0, 6), top.offset(7, 5, 6), Blocks.STONE_BRICKS.defaultBlockState());
            Showcase.fill(level, top.offset(-7, 0, -6), top.offset(7, 5, -6), Blocks.STONE_BRICKS.defaultBlockState());
            for (int x : new int[] {-3, 3}) {
                level.setBlockAndUpdate(top.offset(x, 2, 5), Blocks.LANTERN.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, false));
                level.setBlockAndUpdate(top.offset(x, 2, -5), Blocks.LANTERN.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, false));
                level.setBlockAndUpdate(top.offset(x, 1, 5), Blocks.SPRUCE_FENCE.defaultBlockState());
                level.setBlockAndUpdate(top.offset(x, 1, -5), Blocks.SPRUCE_FENCE.defaultBlockState());
            }
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 10.0f, true);
            player.getInventory().setSelectedSlot(4);
            WornAccessories.set(player, outfit(Backpacks.BACKPACK.get(), 3));
            // alle übrigen Teile ins Inventar: in der Schnellleiste und darüber
            int slot = 0;
            for (Accessory accessory : Accessory.values()) {
                // (das Zubehör der 1.0 Beta 11 hat seine eigene Vorführung, „zubehoer11“ – ins Inventar passt nicht alles)
                if (accessory.world() != null || Set.of(Accessory.MOON_AMULET, Accessory.HEART_AMULET, Accessory.STRENGTH_RING,
                        Accessory.VAMPIRE_RING, Accessory.QUICK_BRACELET, Accessory.THORN_BRACELET, Accessory.POWER_BELT).contains(accessory)) {
                    continue;
                }
                if (slot == 4) {
                    slot++;   // die Hand bleibt frei
                }
                player.getInventory().setItem(slot++, piece(accessory));
            }
            player.getInventory().setItem(slot++, new ItemStack(Backpacks.LARGE_BACKPACK.get()));
        }));
        // der gewählte Platz gehört dem Spiel des Spielers
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(4)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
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

    /** Der Leib in Blickrichtung (nach dem Teleport bleibt er sonst schräg stehen), um {@code turn} Grad gedreht. */
    private static void straighten(Minecraft minecraft, float turn) {
        minecraft.player.setYBodyRot(minecraft.player.getYRot() + turn);
        minecraft.player.yBodyRotO = minecraft.player.yBodyRot;
        minecraft.player.setYHeadRot(minecraft.player.getYRot());
        minecraft.player.yHeadRotO = minecraft.player.getYRot();
    }

    private static void thirdPerson(Deque<Step> steps, String name, CameraType camera) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            straighten(minecraft, 0.0f);
        }));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(camera)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot(name));
        steps.add(Step.hud(true));
    }

    static void accessories(Deque<Step> steps) {
        setup(steps);

        // --- das Zubehörfenster ---
        steps.add(Step.server(any -> AccessoryMenu.open(player(any))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof AccessoryScreen, 60));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            hover(minecraft, 40, -60);
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("zubehoer_1fenster"));
        // Tooltip über dem Ring des Vampirs (Platz 4: x 9, y 83; Fenster 338 × 204)
        steps.add(Step.once(minecraft -> hover(minecraft, -169 + 9 + 8, -102 + 83 + 8)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("zubehoer_2tooltip"));
        // Tooltip über dem Chaosamulett in der Schnellleiste (Inventar ab y 121, Schnellleiste y 179)
        steps.add(Step.once(minecraft -> {
            int chaos = 0;
            for (int i = 0; i < 36; i++) {
                if (minecraft.player.getInventory().getItem(i).is(AccessoryItems.get(Accessory.CHAOS_AMULET))) {
                    chaos = i;
                }
            }
            int row = chaos < 9 ? -1 : (chaos - 9) / 9;
            int y = row < 0 ? 179 : 121 + row * 18;
            hover(minecraft, -169 + 9 + (chaos % 9) * 18 + 8, -102 + y + 8);
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("zubehoer_3tooltip_chaos"));
        // der Held von hinten (mit dem Rucksack)
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof AccessoryScreen screen) {
                screen.turn(155.0f);
            }
            hover(minecraft, 40, -60);
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("zubehoer_4gedreht"));
        steps.add(Step.server(any -> player(any).closeContainer()));
        steps.add(Step.waitTicks(6));

        // --- der Knopf im Inventar ---
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> hover(minecraft, -88 + 76 + 9, -83 + 41 + 9)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("zubehoer_5inventar"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(6));

        // --- der Rucksack auf dem Rücken ---
        thirdPerson(steps, "zubehoer_6ruecken_hinten", CameraType.THIRD_PERSON_BACK);
        thirdPerson(steps, "zubehoer_7ruecken_vorn", CameraType.THIRD_PERSON_FRONT);
        // halb von der Seite: der Leib dreht sich gegen den Blick
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.once(minecraft -> straighten(minecraft, 48.0f)));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("zubehoer_8ruecken_seite"));
        steps.add(Step.hud(true));
        // der große Rucksack, mit Brustpanzer
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            WornAccessories.set(player, outfit(Backpacks.LARGE_BACKPACK.get(), 6));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        }));
        steps.add(Step.waitTicks(6));
        thirdPerson(steps, "zubehoer_9gross_panzer", CameraType.THIRD_PERSON_BACK);
        // beim Schleichen
        steps.add(Step.once(minecraft -> minecraft.options.keyShift.setDown(true)));
        steps.add(Step.waitTicks(10));
        thirdPerson(steps, "zubehoer_10schleichen", CameraType.THIRD_PERSON_BACK);
        steps.add(Step.once(minecraft -> minecraft.options.keyShift.setDown(false)));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            WornAccessories.set(player, outfit(Backpacks.BACKPACK.get(), 3));
        }));
        steps.add(Step.waitTicks(10));

        // --- in der Hand: Ring, Amulett, Armreif, Gürtel ---
        Accessory[] held = {Accessory.STRENGTH_RING, Accessory.HEART_AMULET, Accessory.BULWARK_BRACELET, Accessory.POWER_BELT};
        for (Accessory accessory : held) {
            steps.add(Step.server(any -> player(any).setItemInHand(InteractionHand.MAIN_HAND, piece(accessory))));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("zubehoer_hand_" + accessory.id() + "_1ich"));
            thirdPerson(steps, "zubehoer_hand_" + accessory.id() + "_2vorn", CameraType.THIRD_PERSON_FRONT);
        }
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
    }

    /**
     * Die Relikte der Hüter der Wunder (2.0): alle sieben in der Schnellleiste, zwei Tooltips im Zubehörfenster, vier davon
     * in der Hand – aus eigener Sicht und von vorn.
     */
    static void relics(Deque<Step> steps) {
        setup(steps);
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            int slot = 0;
            for (Accessory accessory : Accessory.values()) {
                if (accessory.relic()) {
                    if (slot == 4) {
                        slot++;   // die Hand bleibt frei
                    }
                    player.getInventory().setItem(slot++, piece(accessory));
                }
            }
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(any -> AccessoryMenu.open(player(any))));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof AccessoryScreen, 60));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> minecraft.gui.toastManager().clear()));
        // Tooltips über dem Kompass des Kapitäns (Platz 6) und dem Kerkerreif (Platz 0) in der Schnellleiste
        int[][] spots = {{6, 1}, {0, 2}, {2, 3}};
        for (int[] spot : spots) {
            steps.add(Step.once(minecraft -> hover(minecraft, -169 + 9 + spot[0] * 18 + 8, -102 + 179 + 8)));
            steps.add(Step.waitTicks(6));
            steps.add(Step.screenshot("relikte_" + spot[1] + "tooltip"));
        }
        steps.add(Step.server(any -> player(any).closeContainer()));
        steps.add(Step.waitTicks(6));
        Accessory[] held = {Accessory.CHORUS_RING, Accessory.CAPTAIN_AMULET, Accessory.JAILER_BRACELET, Accessory.CHAIN_BELT};
        for (Accessory accessory : held) {
            steps.add(Step.server(any -> player(any).setItemInHand(InteractionHand.MAIN_HAND, piece(accessory))));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("relikte_hand_" + accessory.id() + "_1ich"));
            thirdPerson(steps, "relikte_hand_" + accessory.id() + "_2vorn", CameraType.THIRD_PERSON_FRONT);
        }
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
    }
}
