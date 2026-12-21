package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorCrossbowItem;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorGear;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes;
import io.github.sirschrolli.kingdomsatwar.kitchen.RecipeCardItem;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Die Vorführung der 1.0 Beta 11 ({@code beta11}): alle neuen Zubehörteile auf einem Bogen, Tooltips (Fund, Bossbeute, Händler,
 * Meteorring, Rezeptkarte), das Zubehörfenster mit neuen Teilen, die Meteorarmbrust gespannt aus eigener Sicht und von vorn, ihr
 * Einschlag, das Sternenschild des Meteoramuletts, die Küche mit gesperrten Rezepten und die Spielerliste mit „[0] Dev ☠ 0“.
 */
final class Beta11Showcase {
    private Beta11Showcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static BlockPos origin(ServerLevel level) {
        level.getChunk(64 >> 4, 64 >> 4);      // geladen (sonst kennt die Höhenkarte nur den Boden der Welt)
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(64, 0, 64));
    }

    private static ItemStack piece(Accessory accessory) {
        return new ItemStack(AccessoryItems.get(accessory));
    }

    private static List<Accessory> jewelry() {
        return java.util.Arrays.stream(Accessory.values()).filter(a -> a.world() != null).toList();
    }

    /** Die Maus auf eine Stelle (in Oberflächen-Einheiten, vom Bildschirmmittelpunkt aus). */
    private static void hover(Minecraft minecraft, double fromCenterX, double fromCenterY) {
        KitchenShowcase.hover(minecraft, fromCenterX, fromCenterY);
    }

    /** {@code count} Plätze an Land (kein Wasser über dem Boden, über dem Meeresspiegel), weit genug auseinander für je eine Burg. */
    private static List<BlockPos> landSpots(ServerLevel level, int count) {
        List<BlockPos> spots = new ArrayList<>();
        for (int k = 0; k < 64 && spots.size() < count; k++) {
            BlockPos probe = new BlockPos(640 + (k % 8) * 128, 0, 640 + (k / 8) * 128);
            level.getChunk(probe.getX() >> 4, probe.getZ() >> 4);
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, probe);
            BlockPos floor = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, probe);
            if (surface.getY() == floor.getY() && surface.getY() > level.getSeaLevel() + 1) {
                spots.add(surface);
            }
        }
        while (spots.size() < count) {
            BlockPos probe = new BlockPos(640 + spots.size() * 128, 0, 512);
            level.getChunk(probe.getX() >> 4, probe.getZ() >> 4);
            spots.add(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, probe));
        }
        return spots;
    }

    /** Baut die Burg von Silberau mit der Mitte bei {@code c} (Chunk für Chunk wie beim Erzeugen der Welt), ohne ihre Besatzung. */
    private static void buildCastle(ServerLevel level, BlockPos c) {
        var piece = new io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece(io.github.sirschrolli.kingdomsatwar.war.Realm.SILBERAU,
                c, net.minecraft.world.level.block.Rotation.NONE, 4242L);
        var box = piece.getBoundingBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                level.getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
            }
        }
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                var chunkBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15,
                        level.getMaxY(), (cz << 4) + 15);
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(1),
                        chunkBox, new net.minecraft.world.level.ChunkPos(cx, cz), c);
            }
        }
        for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, net.minecraft.world.phys.AABB.of(box).inflate(4.0))) {
            mob.discard();
        }
    }

    /** Steht der Spieler (beim Zuschauer) schon bei (px, py, pz) relativ zu {@code c}? */
    private static boolean near(@org.jspecify.annotations.Nullable BlockPos c, double px, double py, double pz) {
        var player = Minecraft.getInstance().player;
        return c != null && player != null && player.distanceToSqr(c.getX() + px, c.getY() + py, c.getZ() + pz) < 2.0;
    }

    /** Stellt den Spieler bei (px, py, pz) auf (relativ zu {@code c}) und lässt ihn auf (tx, ty, tz) schauen. */
    private static void view(ServerPlayer player, ServerLevel level, BlockPos c, double px, double py, double pz, double tx, double ty, double tz) {
        double dx = tx - px;
        double dy = ty - (py + 1.62);
        double dz = tz - pz;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        player.teleportTo(level, c.getX() + px, c.getY() + py, c.getZ() + pz, Set.of(), yaw, pitch, true);
    }

    private static void straighten(Minecraft minecraft) {
        minecraft.player.setYBodyRot(minecraft.player.getYRot());
        minecraft.player.yBodyRotO = minecraft.player.yBodyRot;
        minecraft.player.setYHeadRot(minecraft.player.getYRot());
        minecraft.player.yHeadRotO = minecraft.player.getYRot();
    }

    private static void camera(Deque<Step> steps, String name, CameraType type) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            straighten(minecraft);
            minecraft.options.setCameraType(type);
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot(name));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.hud(true));
    }

    static void show(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        for (String command : new String[] {"gamerule advance_time false", "time set 6000", "weather clear", "gamerule spawn_mobs false",
                "kill @e[type=!minecraft:player]", "clear", "effect clear @s", "gamemode survival", "difficulty normal"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            player.getAbilities().invulnerable = false;
            player.onUpdateAbilities();
            player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE).setBaseValue(2.8);
            BlockPos top = origin(level);
            Showcase.fill(level, top.offset(-14, -1, -14), top.offset(14, -1, 14), Blocks.SPRUCE_PLANKS.defaultBlockState());
            Showcase.fill(level, top.offset(-14, 0, -14), top.offset(14, 9, 14), Blocks.AIR.defaultBlockState());
            Showcase.fill(level, top.offset(-7, 0, 6), top.offset(7, 5, 6), Blocks.STONE_BRICKS.defaultBlockState());
            for (int x : new int[] {-3, 3}) {
                level.setBlockAndUpdate(top.offset(x, 1, 5), Blocks.SPRUCE_FENCE.defaultBlockState());
                level.setBlockAndUpdate(top.offset(x, 2, 5), Blocks.LANTERN.defaultBlockState());
            }
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 8.0f, true);
            // die Heldenstufe 0 – wie ein neuer Held
            HeroLevel.set(player, new HeroLevel.Hero(0, List.of(), 0));
            player.getInventory().setSelectedSlot(4);
            player.getInventory().setItem(0, piece(Accessory.CROWN_JEWEL_RING));
            player.getInventory().setItem(1, piece(Accessory.RAVEN_SIGNET));
            player.getInventory().setItem(2, piece(Accessory.JADE_RING));
            player.getInventory().setItem(3, piece(Accessory.METEOR_RING));
            player.getInventory().setItem(5, RecipeCardItem.of(Dishes.SCHNITZEL));
            player.getInventory().setItem(6, piece(Accessory.CHAOS_RING));
            player.getInventory().setItem(7, piece(Accessory.METEOR_AMULET));
            player.getInventory().setItem(8, new ItemStack(Items.ARROW, 16));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(4)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));

        // --- alle neuen Teile auf einem Bogen ---
        List<ItemStack> all = new ArrayList<>();
        for (Accessory a : jewelry()) {
            all.add(piece(a));
        }
        all.add(new ItemStack(Sky.METEOR_CROSSBOW.get()));
        all.add(RecipeCardItem.of(Dishes.SCHNITZEL));
        steps.add(Step.screen(minecraft -> new KitchenShowcase.DishSheet(all, Component.literal("1.0 Beta 11"))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("b11_01_bogen"));
        steps.add(Step.screen(minecraft -> null));

        // --- Tooltips im Inventar: Fund, Bossbeute, Händler, Meteorring, Rezeptkarte, Chaosring ---
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(10));
        int[] slots = {0, 1, 2, 3, 5, 6};
        String[] names = {"fund", "boss", "haendler", "meteorring", "rezeptkarte", "chaosring"};
        for (int i = 0; i < slots.length; i++) {
            int slot = slots[i];
            steps.add(Step.once(minecraft -> hover(minecraft, -88 + 8 + slot * 18 + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(6));
            steps.add(Step.screenshot("b11_02_tooltip_" + names[i]));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.waitTicks(4));

        // --- das Zubehörfenster mit neuen Teilen ---
        steps.add(Step.server(any -> WornAccessories.set(player(any), Worn.EMPTY
                .with(1, piece(Accessory.METEOR_AMULET)).with(2, piece(Accessory.STARLIGHT_AMULET))
                .with(3, piece(Accessory.METEOR_RING)).with(4, piece(Accessory.SHEPHERD_RING))
                .with(5, piece(Accessory.SEA_WITCH_BRACELET)).with(6, piece(Accessory.COMET_BRACELET))
                .with(7, piece(Accessory.HOUR_WARDEN_BELT)))));
        steps.add(Step.server(any -> AccessoryMenu.open(player(any))));
        steps.add(Step.waitTicks(12));
        steps.add(Step.once(minecraft -> hover(minecraft, 40, -60)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("b11_03_zubehoerfenster"));
        steps.add(Step.server(any -> player(any).closeContainer()));
        steps.add(Step.waitTicks(6));

        // --- die Meteorarmbrust: gespannt in der Hand ---
        steps.add(Step.server(any -> {
            ItemStack crossbow = new ItemStack(Sky.METEOR_CROSSBOW.get());
            crossbow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
            player(any).setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        }));
        steps.add(KitchenShowcase.handView());          // mit Anzeige – ohne sie fehlt in der eigenen Sicht die Hand
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("b11_04_armbrust_ich"));
        steps.add(Step.hud(true));
        camera(steps, "b11_05_armbrust_vorn", CameraType.THIRD_PERSON_FRONT);
        camera(steps, "b11_06_armbrust_hinten", CameraType.THIRD_PERSON_BACK);
        // in der Hand beim Spannen (eigene Sicht)
        steps.add(Step.server(any -> player(any).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Sky.METEOR_CROSSBOW.get()))));
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.waitTicks(16));
        steps.add(KitchenShowcase.handView());
        steps.add(Step.screenshot("b11_07_armbrust_spannen"));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
        steps.add(Step.waitTicks(10));
        // zum Vergleich die gewöhnliche Armbrust in denselben Haltungen (gespannt und beim Spannen, eigene Sicht)
        steps.add(Step.server(any -> {
            ItemStack plain = new ItemStack(Items.CROSSBOW);
            plain.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
            player(any).setItemInHand(InteractionHand.MAIN_HAND, plain);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(KitchenShowcase.handView());
        steps.add(Step.screenshot("b11_x_vergleich_gespannt"));
        steps.add(Step.server(any -> player(any).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CROSSBOW))));
        steps.add(Step.waitTicks(4));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.waitTicks(16));
        steps.add(KitchenShowcase.handView());
        steps.add(Step.screenshot("b11_x_vergleich_spannen"));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(10));

        // --- der Einschlag: ein Zombie vor der Wand, ein Bolzen ---
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = (ServerLevel) player.level();
            BlockPos top = origin(level);
            for (int i = 0; i < 3; i++) {
                var zombie = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.COMMAND);
                if (zombie != null) {
                    zombie.setNoAi(true);
                    zombie.snapTo(top.getX() - 1.0 + i, top.getY(), top.getZ() - 8.5, 0.0f, 0.0f);
                    level.addFreshEntity(zombie);
                }
            }
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 6.0f, true);
            ItemStack crossbow = new ItemStack(Sky.METEOR_CROSSBOW.get());
            crossbow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
            player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ItemStack crossbow = player.getMainHandItem();
            ((MeteorCrossbowItem) crossbow.getItem()).performShooting(player.level(), player, InteractionHand.MAIN_HAND, crossbow, 3.15f, 0.0f, null);
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("b11_08_einschlag"));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(30));
        steps.add(Step.command("kill @e[type=kingdomsatwar:zombie]"));
        steps.add(Step.command("kill @e[type=minecraft:arrow]"));

        // --- das Entermesser an der Werkbank und in der Hand ---
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = (ServerLevel) player.level();
            BlockPos table = origin(level).offset(-2, 0, -3);
            level.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> {
                net.minecraft.world.inventory.CraftingMenu menu = new net.minecraft.world.inventory.CraftingMenu(id, inventory,
                        net.minecraft.world.inventory.ContainerLevelAccess.create(level, table));
                net.minecraft.world.item.Item[] grid = {null, null, Items.IRON_INGOT, Items.GOLD_INGOT, Items.IRON_INGOT, null, Items.STICK, null, null};
                for (int i = 0; i < 9; i++) {
                    if (grid[i] != null) {
                        menu.getSlot(1 + i).set(new ItemStack(grid[i]));
                    }
                }
                return menu;
            }, Component.translatable("container.crafting")));
        }));
        steps.add(Step.until(() -> Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen, 60));
        steps.add(Step.waitTicks(8));
        steps.add(Step.once(minecraft -> hover(minecraft, 400, 0)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("b11_09_entermesser_1rezept"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            for (int i = 1; i <= 9; i++) {
                player.containerMenu.getSlot(i).set(ItemStack.EMPTY);
            }
            player.closeContainer();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Adventures.CUTLASS.get()));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(KitchenShowcase.handView());
        steps.add(Step.screenshot("b11_09_entermesser_2ich"));
        steps.add(Step.hud(true));
        camera(steps, "b11_09_entermesser_3vorn", CameraType.THIRD_PERSON_FRONT);

        // --- das Sternenschild des Meteoramuletts ---
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setHealth(6.0f);
            MeteorGear.readyAmulet(player);
            MeteorGear.starShield((ServerLevel) player.level(), player);
        }));
        steps.add(Step.waitTicks(3));
        camera(steps, "b11_10_sternenschild", CameraType.THIRD_PERSON_FRONT);
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("b11_11_sternenschild_herzen"));
        steps.add(Step.server(any -> player(any).setHealth(20.0f)));

        // --- die Küche: nur die Grundgerichte, der Rest gesperrt ---
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = (ServerLevel) player.level();
            BlockPos top = origin(level);
            KitchenRecipes.forgetAll(level.getServer());
            level.setBlockAndUpdate(top.offset(0, 0, -2), Kitchen.block(Station.STOVE).defaultBlockState());
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 30.0f, true);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            BlockPos stove = origin(minecraft.getSingleplayerServer().overworld()).offset(0, 0, -2);
            minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(stove), Direction.SOUTH, stove, false));
        }));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof io.github.sirschrolli.kingdomsatwar.client.kitchen.KitchenScreen screen) {
                screen.select(Dishes.SCHNITZEL);
            }
            hover(minecraft, 150, 100);
        }));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("b11_12_kueche_gesperrt"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.server(any -> KitchenRecipes.learnAll(any.getServer())));

        // --- die Kaserne in der Burg von Silberau (beim Testen gemeldet, mit Bildern): vorher ein Schlitz unter dem Dach, jetzt dicht.
        // Zwei Burgen an Land nebeneinander – die eine gebaut wie bis 1.0 Beta 10 (ohne Abdichten), die andere wie jetzt. Die Kaserne
        // liegt bei x 17–25, z −6–12, ihre Mauern reichen bis 8, die Traufe liegt auf 9; im Obergeschoss (ab 5) schaut man zum Giebel.
        var before = new java.util.concurrent.atomic.AtomicReference<BlockPos>();
        var after = new java.util.concurrent.atomic.AtomicReference<BlockPos>();
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            List<BlockPos> spots = landSpots(level, 2);
            io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder.sealRoofs = false;
            try {
                buildCastle(level, spots.get(0));
            } finally {
                io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder.sealRoofs = true;
            }
            buildCastle(level, spots.get(1));
            view(player(any), level, spots.get(0), 21.5, 5.0, 6.5, 21.0, 9.2, -6.0);
            after.set(spots.get(1));
            before.set(spots.get(0));
        }));
        // das Bauen dauert ein paar Sekunden: warten, bis die Burgen stehen und der Zuschauer dort angekommen ist
        steps.add(Step.until(() -> near(before.get(), 21.5, 5.0, 6.5), 2400));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(Step.screenshot("b11_14_kaserne_vorher"));
        steps.add(Step.server(any -> view(player(any), any.getServer().overworld(), after.get(), 21.5, 5.0, 6.5, 21.0, 9.2, -6.0)));
        steps.add(Step.until(() -> near(after.get(), 21.5, 5.0, 6.5), 600));
        steps.add(Step.waitTicks(20));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("b11_15_kaserne_jetzt"));
        // von außen: aus dem Hof nördlich der Kaserne auf ihren Giebel
        steps.add(Step.server(any -> view(player(any), any.getServer().overworld(), after.get(), 20.5, 6.0, -15.5, 21.0, 9.0, -6.0)));
        steps.add(Step.until(() -> near(after.get(), 20.5, 6.0, -15.5), 400));
        steps.add(Step.waitTicks(10));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("b11_16_kaserne_aussen"));
        steps.add(Step.hud(true));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            BlockPos top = origin(level);
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 10.0f, true);
        }));
        steps.add(Step.waitTicks(20));

        // --- die Spielerliste: „[0] Dev ☠ 0“ – mit einem Gast, der schon dreimal gestorben ist (allein zeigt Minecraft die Liste nicht) ---
        ServerPlayer[] guest = new ServerPlayer[1];
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            BlockPos top = origin(level);
            guest[0] = ShowcaseGuest.join(level, "Gast", Vec3.atBottomCenterOf(top.offset(2, 0, -3)), 0.0f, ItemStack.EMPTY,
                    net.minecraft.world.level.GameType.SURVIVAL);
            guest[0].awardStat(net.minecraft.stats.Stats.DEATHS, 3);
            guest[0].refreshTabListName();
            player(any).refreshTabListName();
        }));
        steps.add(Step.waitTicks(20));
        steps.add(KitchenShowcase.handView());
        steps.add(Step.once(minecraft -> minecraft.options.keyPlayerList.setDown(true)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("b11_13_spielerliste"));
        steps.add(Step.once(minecraft -> minecraft.options.keyPlayerList.setDown(false)));
        steps.add(Step.server(any -> ShowcaseGuest.leave(any.getServer().overworld(), guest[0])));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] beta11 fertig")));
    }
}
