package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.rune.RuneForgeScreen;
import io.github.sirschrolli.kingdomsatwar.registry.Runes;
import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import io.github.sirschrolli.kingdomsatwar.rune.RuneEffects;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeBlock;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code runes}, seit 3.6.0): eine Zwergenschmiede aus Tiefenschiefer mit glühender Esse – darin die Runenschmiede mit
 * ihrem glimmenden Runenkreis (von schräg oben und aus der Nähe), die acht Runensteine in Leuchtrahmen an der Wand, eine Rüstung mit
 * Runen am Ständer, ein Kenaz-Schwert aus eigener Sicht vor einem brennenden Wüstenzombie; dazu das Rezept eines Runensteins, das
 * Fenster der Runenschmiede (mit und ohne Tooltip, und mit einer Rune, die nicht passt) und das Inventar mit den Marken in den Ecken.
 */
final class RuneShowcase {
    /** Der Boden der Schmiede (Innenraum: x −6..6, z −5..5, y 1..5). */
    private static final BlockPos C = new BlockPos(-24800, 150, 16800);
    private static final BlockPos FORGE = C.above();
    private static final BlockPos TABLE = C.offset(-4, 1, -4);

    private RuneShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile int husk = -1;
    }

    static void runes(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty easy", "time set 18000", "weather clear", "gamemode spectator", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (C.getX() + 2000) + " " + (C.getY() + 10) + " " + C.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.command("tp @s " + C.getX() + " " + (C.getY() + 2) + " " + (C.getZ() + 3) + " 180 10"));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Runen: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (C.getX() - 20) >> 4; cx <= (C.getX() + 20) >> 4; cx++) {
                for (int cz = (C.getZ() - 20) >> 4; cz <= (C.getZ() + 20) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.until(() -> stage.lit, 8000));
        steps.add(Step.waitTicks(40));

        // ---- die Schmiede: die Runenschmiede vor der glühenden Esse, von schräg oben
        if (Step.wanted("rune_schmiede")) {
            steps.add(Step.server(level -> tp(level, stage, v(2.5, 2.75, 3.3), v(0.0, 1.1, -0.9))));
            settle(steps, "rune_schmiede", 40);
        }
        // ---- aus der Nähe: der glimmende Runenkreis, Hammer und Meißel
        if (Step.wanted("rune_nah")) {
            steps.add(Step.server(level -> tp(level, stage, v(0.9, 2.85, 1.85), v(0.0, 0.95, -0.15))));
            settle(steps, "rune_nah", 30);
        }
        // ---- die acht Runensteine in Leuchtrahmen an der Westwand
        if (Step.wanted("rune_steine")) {
            steps.add(Step.server(level -> tp(level, stage, v(-3.2, 2.55, -0.5), v(-6.6, 2.45, -0.5))));
            settle(steps, "rune_steine", 30);
        }
        // ---- die Rüstung mit Runen am Ständer (alle Teile glänzen), das Kenaz-Schwert in der Hand
        if (Step.wanted("rune_ruestung")) {
            steps.add(Step.server(level -> tp(level, stage, v(2.6, 2.3, 2.2), v(4.6, 1.6, 0.0))));
            settle(steps, "rune_ruestung", 30);
        }
        // ---- aus eigener Sicht: das Kenaz-Schwert vor einem brennenden Wüstenzombie
        if (Step.wanted("rune_kampf")) {
            steps.add(sync(level -> {
                ServerPlayer player = self(level, stage);
                player.setGameMode(GameType.SURVIVAL);
                player.getAbilities().invulnerable = true;
                player.onUpdateAbilities();
                player.getInventory().clearContent();
                player.getInventory().setItem(0, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_SWORD), Rune.KENAZ));
                player.getInventory().setSelectedSlot(0);
                // der eigene Wiedergänger (ein Zombie von Minecraft würde beim Betreten der Welt durch ihn ersetzt)
                Mob zombie = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
                if (zombie != null) {
                    Vec3 at = v(0.0, 1.0, 4.2);
                    zombie.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
                    zombie.setYHeadRot(180.0f);
                    zombie.setYBodyRot(180.0f);
                    zombie.setNoAi(true);
                    zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(2000.0);
                    zombie.setHealth(2000.0f);
                    zombie.setPersistenceRequired();
                    level.addFreshEntity(zombie);
                    zombie.setRemainingFireTicks(2400);
                    stage.husk = zombie.getId();
                }
                look(player, v(0.6, 1.0, 1.9), v(0.0, 1.6, 4.2));
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                minecraft.player.getInventory().setSelectedSlot(0);
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                ShowcaseRunner.hideHand = false;
            }));
            steps.add(Step.waitTicks(30));
            // ein Hieb mit dem Kenaz-Schwert: wie im Spiel setzt die Rune ihn in Brand
            steps.add(Step.server(level -> {
                if (level.getEntity(stage.husk) instanceof Mob zombie) {
                    zombie.hurtServer(level, level.damageSources().playerAttack(self(level, stage)), 1.0f);
                    zombie.setRemainingFireTicks(Math.max(zombie.getRemainingFireTicks(), 400));
                }
            }));
            steps.add(Step.waitTicks(14));
            steps.add(clearHud());
            steps.add(Step.screenshot("rune_kampf"));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
            steps.add(Step.server(level -> {
                if (level.getEntity(stage.husk) instanceof Entity husk) {
                    husk.discard();
                }
            }));
        }
        // ---- die Fenster: Rezept, Runenschmiede, Tooltip, eine Rune, die nicht passt, das Inventar
        if (Step.wanted("rune_fenster")) {
            windows(steps, stage);
        }
        steps.add(Step.quit());
    }

    /** Rezept, Fenster der Runenschmiede (mit Tooltip und mit einer Rune, die nicht passt), Inventar mit den Marken. */
    private static void windows(Deque<Step> steps, Stage stage) {
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
            player.removeAllEffects();
            player.setExperienceLevels(30);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_SWORD), Rune.KENAZ));
            player.getInventory().setItem(1, RuneEffects.inscribe(new ItemStack(Items.IRON_AXE), Rune.ISA));
            player.getInventory().setItem(2, RuneEffects.inscribe(new ItemStack(Items.TRIDENT), Rune.ANSUZ));
            player.getInventory().setItem(3, new ItemStack(Items.DIAMOND_SWORD));
            player.getInventory().setItem(4, new ItemStack(Runes.BLANK.get(), 6));
            player.getInventory().setItem(5, new ItemStack(Items.DIAMOND, 4));
            player.getInventory().setItem(6, new ItemStack(Items.DIAMOND_CHESTPLATE));
            int slot = 9;
            for (Rune rune : Rune.values()) {
                player.getInventory().setItem(slot++, new ItemStack(Runes.stone(rune).get(), 2 + rune.ordinal() % 3));
            }
            player.setItemSlot(EquipmentSlot.HEAD, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_HELMET), Rune.LAGUZ));
            player.setItemSlot(EquipmentSlot.CHEST, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_CHESTPLATE), Rune.BERKANO));
            player.setItemSlot(EquipmentSlot.LEGS, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_LEGGINGS), Rune.URUZ));
            player.setItemSlot(EquipmentSlot.FEET, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_BOOTS), Rune.EHWAZ));
            player.getInventory().setSelectedSlot(0);
            look(player, v(-2.5, 1.0, -2.5), Vec3.atCenterOf(TABLE));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        // das Rezept: Rohling und Diamant ergeben den Thurisaz-Stein
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CraftingMenu(id, inventory, ContainerLevelAccess.create(level, TABLE)),
                    Component.translatable("container.crafting")));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof CraftingScreen, 100));
        steps.add(sync(level -> {
            if (self(level, stage).containerMenu instanceof CraftingMenu menu) {
                menu.getSlot(5).set(new ItemStack(Runes.BLANK.get()));
                menu.getSlot(6).set(new ItemStack(Items.DIAMOND));
                menu.broadcastChanges();
            }
        }));
        hover(steps, -88 + 124 + 8, -83 + 35 + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("rune_rezept"));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            if (player.containerMenu instanceof CraftingMenu menu) {
                for (int i = 1; i <= 9; i++) {
                    menu.getSlot(i).set(ItemStack.EMPTY);
                }
            }
            player.closeContainer();
        }));
        steps.add(Step.waitTicks(5));
        // die Runenschmiede: ein Diamantschwert und der Thurisaz-Stein
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            look(player, v(0.0, 1.0, 2.2), Vec3.atCenterOf(FORGE));
            player.openMenu(level.getBlockState(FORGE).getMenuProvider(level, FORGE));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof RuneForgeScreen, 100));
        steps.add(sync(level -> {
            if (self(level, stage).containerMenu instanceof RuneForgeMenu menu) {
                menu.getSlot(RuneForgeMenu.ITEM).set(new ItemStack(Items.DIAMOND_SWORD));
                menu.getSlot(RuneForgeMenu.RUNE).set(new ItemStack(Runes.stone(Rune.THURISAZ).get(), 3));
                menu.broadcastChanges();
            }
        }));
        hover(steps, -180, -100);
        steps.add(clearHud());
        steps.add(Step.screenshot("rune_fenster"));
        hover(steps, -88 + RuneForgeMenu.RESULT_X + 8, -83 + RuneForgeMenu.SLOT_Y + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("rune_tooltip"));
        // eine Waffenrune in einem Harnisch: das rote Kreuz
        steps.add(sync(level -> {
            if (self(level, stage).containerMenu instanceof RuneForgeMenu menu) {
                menu.getSlot(RuneForgeMenu.ITEM).set(new ItemStack(Items.DIAMOND_CHESTPLATE));
                menu.getSlot(RuneForgeMenu.RUNE).set(new ItemStack(Runes.stone(Rune.KENAZ).get(), 2));
                menu.broadcastChanges();
            }
        }));
        hover(steps, -180, -100);
        steps.add(clearHud());
        steps.add(Step.screenshot("rune_falsch"));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            if (player.containerMenu instanceof RuneForgeMenu menu) {
                menu.getSlot(RuneForgeMenu.ITEM).set(ItemStack.EMPTY);
                menu.getSlot(RuneForgeMenu.RUNE).set(ItemStack.EMPTY);
            }
            player.closeContainer();
        }));
        steps.add(Step.waitTicks(5));
        // das Inventar: die Marken in den Ecken, der Tooltip des Kenaz-Schwerts (unten in der Schnellleiste) und des Harnischs
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        hover(steps, -88 + 8 + 8, -83 + 142 + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("rune_inventar"));
        hover(steps, -88 + 8 + 8, -83 + 8 + 18 + 8);
        steps.add(clearHud());
        steps.add(Step.screenshot("rune_inventar_harnisch"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.hud(false));
    }

    // =====================================================================================
    // Die Schmiede
    // =====================================================================================

    private static Vec3 v(double x, double y, double z) {
        return new Vec3(C.getX() + x + 0.5, C.getY() + y, C.getZ() + z + 0.5);
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(C.offset(x, y, z), state, Block.UPDATE_CLIENTS);
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        set(level, x, y, z, block.defaultBlockState());
    }

    private static void build(ServerLevel level) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(C).inflate(12.0), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        // Hülle: Boden, Wände, Decke aus Tiefenschiefer; innen Luft
        for (int x = -8; x <= 8; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = -1; y <= 7; y++) {
                    boolean shell = Math.abs(x) >= 7 || Math.abs(z) >= 6 || y <= 0 || y >= 6;
                    BlockState s;
                    if (!shell) {
                        s = Blocks.AIR.defaultBlockState();
                    } else if (y <= 0) {
                        s = (Math.abs(x) <= 2 && Math.abs(z) <= 2) ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                                : ((x + z) & 1) == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
                    } else if (y >= 6) {
                        s = Math.floorMod(x, 4) == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
                    } else if ((Math.abs(x) == 7 && Math.floorMod(z, 4) == 0) || (Math.abs(z) == 6 && Math.floorMod(x, 4) == 0)
                            || (Math.abs(x) >= 7 && Math.abs(z) >= 6)) {
                        s = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    } else if (y == 4) {
                        s = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
                    } else {
                        s = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                    }
                    set(level, x, y, z, s);
                }
            }
        }
        // die Esse im Norden: Lava hinter Gittern, Rauchfang, zwei Hochöfen
        for (int x = -2; x <= 2; x++) {
            for (int y = 1; y <= 5; y++) {
                set(level, x, y, -5, Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        for (int x = -1; x <= 1; x++) {
            set(level, x, 0, -5, Blocks.POLISHED_BLACKSTONE_BRICKS);
            set(level, x, 1, -6, Blocks.POLISHED_BLACKSTONE_BRICKS);
            set(level, x, 1, -5, Blocks.LAVA);
            set(level, x, 1, -4, Blocks.IRON_BARS);
            set(level, x, 2, -4, Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        set(level, -2, 1, -4, Blocks.GILDED_BLACKSTONE);
        set(level, 2, 1, -4, Blocks.GILDED_BLACKSTONE);
        for (int sx : new int[] {-1, 1}) {
            set(level, sx * 4, 1, -5, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.SOUTH)
                    .setValue(AbstractFurnaceBlock.LIT, true));
        }
        set(level, 5, 1, -5, Blocks.BARREL);
        set(level, 5, 2, -5, Blocks.BARREL);
        set(level, -5, 1, -5, Blocks.GRINDSTONE);
        // die Runenschmiede in der Mitte, ein Amboss, die Werkbank, ein Tisch mit Kerzen unter den Rahmen
        set(level, 0, 1, 0, Runes.RUNE_FORGE.get().defaultBlockState().setValue(RuneForgeBlock.FACING, Direction.SOUTH));
        set(level, 3, 1, -2, Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.NORTH));
        set(level, TABLE.getX() - C.getX(), 1, TABLE.getZ() - C.getZ(), Blocks.CRAFTING_TABLE);
        for (int z = -2; z <= 1; z++) {
            set(level, -6, 1, z, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
        set(level, -6, 2, -2, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        set(level, -6, 2, 1, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2).setValue(CandleBlock.LIT, true));
        // Laternen an Ketten, dazu unsichtbares Licht unter der Decke (für die Bilder)
        for (int[] p : new int[][] {{-3, -2}, {3, -2}, {-3, 3}, {3, 3}}) {
            set(level, p[0], 5, p[1], Blocks.IRON_CHAIN);
            set(level, p[0], 4, p[1], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        for (int[] p : new int[][] {{0, 0}, {-4, 0}, {4, 0}, {0, -3}, {0, 3}, {-4, -3}, {4, 3}}) {
            set(level, p[0], 5, p[1], Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 13));
        }
        // die Runensteine in Leuchtrahmen an der Westwand: oben die Waffenrunen, darunter die Rüstungsrunen
        Rune[] runes = Rune.values();
        for (int i = 0; i < runes.length; i++) {
            int row = i / 4;
            int column = i % 4;
            ItemFrame frame = new GlowItemFrame(level, C.offset(-6, 4 - row, -2 + column), Direction.EAST);
            frame.setItem(new ItemStack(Runes.stone(runes[i]).get()), false);
            level.addFreshEntity(frame);
        }
        ItemFrame blank = new GlowItemFrame(level, C.offset(-6, 2, -1), Direction.EAST);
        blank.setItem(new ItemStack(Runes.BLANK.get()), false);
        level.addFreshEntity(blank);
        // die Rüstung mit Runen am Ständer
        Vec3 at = v(4.0, 1.0, 0.0);
        ArmorStand stand = new ArmorStand(level, at.x, at.y, at.z);
        stand.setYRot(105.0f);
        stand.setYBodyRot(105.0f);
        stand.setYHeadRot(105.0f);
        stand.setShowArms(true);
        stand.setNoBasePlate(true);
        stand.setRightArmPose(new Rotations(-35.0f, 0.0f, 10.0f));
        stand.setLeftArmPose(new Rotations(-10.0f, 0.0f, -10.0f));
        stand.setItemSlot(EquipmentSlot.HEAD, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_HELMET), Rune.LAGUZ));
        stand.setItemSlot(EquipmentSlot.CHEST, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_CHESTPLATE), Rune.BERKANO));
        stand.setItemSlot(EquipmentSlot.LEGS, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_LEGGINGS), Rune.URUZ));
        stand.setItemSlot(EquipmentSlot.FEET, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_BOOTS), Rune.EHWAZ));
        stand.setItemSlot(EquipmentSlot.MAINHAND, RuneEffects.inscribe(new ItemStack(Items.DIAMOND_SWORD), Rune.THURISAZ));
        level.addFreshEntity(stand);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot(name));
    }

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Die Kamera (Zuschauer) an {@code eye}, Blick auf {@code target}. */
    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** Der Spieler steht bei {@code feet} und blickt auf {@code target}. */
    private static void look(ServerPlayer player, Vec3 feet, Vec3 target) {
        double dx = target.x - feet.x;
        double dy = target.y - (feet.y + 1.62);
        double dz = target.z - feet.z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), feet.x, feet.y, feet.z, Set.of(), yaw, pitch, true);
    }

    /** Die Maus auf eine Stelle im Fenster (GUI-Punkte von der Mitte), ein paar Mal, damit es sicher ankommt. */
    private static void hover(Deque<Step> steps, int fromCenterX, int fromCenterY) {
        for (int k = 0; k < 3; k++) {
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> {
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
            }));
        }
        steps.add(Step.waitTicks(4));
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static Step sync(java.util.function.Consumer<ServerLevel> action) {
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Runen: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
