package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlock;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlockEntity;
import io.github.sirschrolli.kingdomsatwar.client.army.WarTableScreen;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Deque;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung „Heerlager“ (3.0.6, {@code heerlager}): auf einer Wiese eine Lagergasse aus Erde, zu beiden Seiten Zelte mit Wimpeln,
 * in der Mitte die Feldküche mit dampfendem Eintopf, Soldaten drumherum (einer löffelt aus der Schüssel), Laternen auf Pfählen, am
 * Westende der Feldherrentisch, am Ostende der Feldscher bei einem Verwundeten. Bilder: das Lager in der Abenddämmerung; die Küche
 * aus der Nähe; der Feldscher verbindet (die Herzen steigen auf); aus eigener Sicht eine Schüssel Eintopf und ein Zelt in der Hand;
 * das Fenster des Tisches mit dem Heerlager im Band oben; in der Nacht schlafen die Soldaten in den Zelten (durch den Eingang sieht
 * man die Decke über dem Schläfer). Dazu Prüfbilder: die
 * Gegenstände in jeder Hand, von vorn und hinten, auch bei Soldaten, die sie halten.
 */
final class HeerlagerShowcase {
    private HeerlagerShowcase() {}

    /** 0..2 die Mitte der Lagergasse – die Mitte der Feldküche (x, Bodenhöhe, z) –, 3 fertig. Alle Kamerastellen davon aus. */
    private static final double[] C = new double[4];
    private static @Nullable UUID patient;
    /** Wie oft der Verwundete schon verbunden wurde (auf dem Server gezählt). */
    private static volatile int bandaged;
    private static volatile float lastHealth = -1.0f;
    private static final int[] bandagedBefore = new int[1];
    private static volatile int meals = 50;
    private static boolean hooked;

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void hook() {
        if (hooked) {
            return;
        }
        hooked = true;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, event -> {
            UUID id = patient;
            if (id == null || !(event.getServer().overworld().getEntity(id) instanceof SoldierEntity soldier)) {
                return;
            }
            float health = soldier.getHealth();
            if (lastHealth >= 0.0f && health > lastHealth + 1.5f) {
                bandaged++;
            }
            lastHealth = health;
        });
    }

    static void camp(Deque<Step> steps) {
        hook();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"time set 12350", "gamerule advance_time false", "gamerule advance_weather false", "weather clear",
                "gamerule spawn_mobs false", "difficulty peaceful", "gamemode creative", "gamerule show_advancement_messages false"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(HeerlagerShowcase::build));
        steps.add(Step.until(() -> C[3] != 0, 6000));
        steps.add(Step.command("gamemode spectator"));

        // 1. das Lager in der Abenddämmerung, von Südwesten über die Gasse (die Sonne im Rücken)
        steps.add(eye(-8.0, 3.6, 7.5, 1.5, 0.2, -1.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(60));
        steps.add(eye(-8.0, 3.6, 7.5, 1.5, 0.2, -1.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("heerlager_1_ueberblick"));
        // zur Prüfung: das Licht im Lager (Himmel und Laternen), wie Server und Spiel es sehen
        steps.add(Step.once(minecraft -> {
            var server = minecraft.getSingleplayerServer();
            for (double[] at : new double[][] {{-4.5, 0.0}, {3.5, -3.5}, {4.5, -2.5}}) {
                BlockPos pos = BlockPos.containing(C[0] + at[0], C[1], C[2] + at[1]);
                net.minecraft.world.level.Level serverLevel = server == null ? null : server.getLevel(minecraft.level.dimension());
                KingdomsAtWar.LOGGER.info("[Showcase] Licht bei {}: Spiel Himmel {} Block {}, Server Himmel {} Block {}", pos,
                        minecraft.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos),
                        minecraft.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos),
                        serverLevel == null ? -1 : serverLevel.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos),
                        serverLevel == null ? -1 : serverLevel.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos));
            }
        }));
        // dasselbe von Osten, die Gasse hinab in den Abendhimmel
        steps.add(eye(14.5, 2.6, 2.2, -4.0, 0.8, -0.3));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("x_ueberblick_abend"));
        // die Feldküche aus der Nähe: Dampf, Eintopf, ringsum die Soldaten, einer mit der Schüssel
        steps.add(eye(-0.5, 2.1, 5.3, 0.0, 0.6, 0.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("heerlager_3b_kueche_nah"));

        // 2. der Feldscher verbindet den Verwundeten: sobald er zugreift, steigen die Herzen
        steps.add(eye(8.0, 1.55, 2.9, 8.15, 1.0, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> bandagedBefore[0] = bandaged));
        steps.add(Step.until(() -> bandaged > bandagedBefore[0], 400));
        // (die Herzen kommen einen Augenblick später beim Spiel an und steigen auf)
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("heerlager_4_feldscher"));

        // Prüfbilder: Soldaten halten Zelt (von vorn und von der Seite), Feldküche und Eintopf – von vorn und von hinten
        steps.add(eye(-19.75, 1.5, 3.0, -19.75, 1.0, 0.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("x_soldaten_vorn"));
        steps.add(eye(-19.75, 1.5, -3.0, -19.75, 1.0, 0.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("x_soldaten_hinten"));

        // 3. aus eigener Sicht vor der Feldküche, eine Schüssel Eintopf in der Hand (das Bild mit Hand braucht die Leiste)
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> hold(level, new ItemStack(Camps.FIELD_STEW.get()))));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(stand(0.0, 1.9, 0.0, 0.55, 0.0));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(30));
        steps.add(stand(0.0, 1.9, 0.0, 0.55, 0.0));
        steps.add(Step.waitTicks(20));
        quietShot(steps, "heerlager_3_kueche");

        // 4. ein Zelt in der Hand, den Blick die Gasse entlang nach Westen
        steps.add(Step.server(level -> hold(level, new ItemStack(Camps.TENT.get()))));
        // (der Blick an den Soldaten vorbei – sonst stünde dessen Name über dem Bild; der Name des Gegenstands ist verblasst)
        steps.add(stand(6.5, 2.2, -6.0, 1.0, 2.6));
        steps.add(Step.waitTicks(70));
        quietShot(steps, "heerlager_6_zelt_hand");
        // Prüfbilder: das Zelt in der linken Hand, die Feldküche und der Verband in der Hand, von vorn und hinten (F5)
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Camps.TENT.get()));
        }));
        steps.add(Step.waitTicks(10));
        quietShot(steps, "x_zelt_links");
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            hold(level, new ItemStack(Camps.FIELD_KITCHEN.get()));
        }));
        steps.add(Step.waitTicks(10));
        quietShot(steps, "x_kueche_hand");
        steps.add(Step.server(level -> hold(level, new ItemStack(Camps.BANDAGE.get()))));
        steps.add(Step.waitTicks(10));
        quietShot(steps, "x_verband_hand");
        steps.add(Step.server(level -> hold(level, new ItemStack(Camps.TENT.get()))));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(15));
        quietShot(steps, "x_zelt_f5_vorn");
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(15));
        quietShot(steps, "x_zelt_f5_hinten");
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        // die Leiste: Zelt, Feldküche, Verband, Feldeintopf, Feldscher-Ei
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Camps.TENT.get()));
            player.getInventory().setItem(1, new ItemStack(Camps.FIELD_KITCHEN.get()));
            player.getInventory().setItem(2, new ItemStack(Camps.BANDAGE.get(), 16));
            player.getInventory().setItem(3, new ItemStack(Camps.FIELD_STEW.get()));
            player.getInventory().setItem(4, new ItemStack(ModItems.SOLDIER_SPAWN_EGGS.get(SoldierType.FIELD_SURGEON).get()));
            player.getInventory().setSelectedSlot(0);
        }));
        steps.add(Step.waitTicks(10));
        quietShot(steps, "x_leiste");

        // 5. das Fenster des Feldherrentisches: oben im Band das Heerlager (Hinweis über den Zelten)
        steps.add(stand(-10.9, 0.0, -12.5, 0.9, 0.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.server(level -> player(level).getInventory().clearContent()));
        steps.add(DiplomacyShowcase.quiet());
        steps.add(Step.screen(minecraft -> new WarTableScreen(table(), 32, 9, true, 9, meals)));
        steps.add(Step.waitTicks(15));
        steps.add(Step.once(minecraft -> hover(minecraft, 3, -91)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("heerlager_5_tisch"));
        steps.add(Step.once(minecraft -> hover(minecraft, 27, -91)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("x_tisch_kueche"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));

        // 6. Nacht: die Soldaten schlafen in den Zelten – vor einem Eingang (eine Laterne leuchtet hinein), und die Gasse im
        // Laternenlicht
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.command("time set 18000"));
        steps.add(eye(3.0, 0.7, -0.9, 4.1, 0.3, -3.6));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("heerlager_2_nachtruhe"));
        steps.add(eye(-8.0, 3.2, 5.5, 2.0, 0.3, -1.0));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("heerlager_2b_nacht"));
        // zur Prüfung: im Zelt eines Schläfers, über der Decke hinweg durch den Eingang hinaus ins Laternenlicht
        steps.add(eye(4.0, 0.45, -4.05, 4.0, 0.25, -2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("x_im_zelt_nacht"));
        steps.add(Step.command("time set 12350"));
        steps.add(Step.waitTicks(5));
    }

    /** Ein Bild mit Leiste: Titel, Chat und die Zeile über der Leiste (Reichsgrenzen, Befehle) vorher fort. */
    private static void quietShot(Deque<Step> steps, String name) {
        Step clear = Step.once(minecraft -> {
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        });
        steps.add(clear);
        steps.add(Step.waitTicks(3));
        steps.add(clear);
        steps.add(Step.screenshot(name));
    }

    private static BlockPos table() {
        return BlockPos.containing(C[0] - 12, C[1], C[2]);
    }

    /** Die Kamera (im Zuschauermodus frei) mit dem Auge bei (dx, dy, dz) von der Mitte, Blick auf (tx, ty, tz). */
    private static Step eye(double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> DiplomacyShowcase.look(minecraft, C[0] + dx, C[1] + dy, C[2] + dz, C[0] + tx, C[1] + ty, C[2] + tz));
    }

    /** Der Spieler steht (Füße am Boden) bei (dx, dz) von der Mitte und schaut auf (tx, ty, tz). */
    private static Step stand(double dx, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> DiplomacyShowcase.look(minecraft, C[0] + dx, C[1] + 1.62, C[2] + dz, C[0] + tx, C[1] + ty, C[2] + tz));
    }

    private static void hold(ServerLevel level, ItemStack stack) {
        ServerPlayer player = player(level);
        player.getInventory().setSelectedSlot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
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

    // =====================================================================================
    // Aufbau
    // =====================================================================================

    private static void build(ServerLevel level) {
        BlockPos center = TourneyShowcase.field(level);
        int cx = center.getX();
        int cz = center.getZ();
        for (int x = (cx - 40) >> 4; x <= (cx + 40) >> 4; x++) {
            for (int z = (cz - 32) >> 4; z <= (cz + 32) >> 4; z++) {
                level.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, true);
            }
        }
        java.util.Map<Integer, Integer> heights = new java.util.HashMap<>();
        for (int dx = -24; dx <= 24; dx += 2) {
            for (int dz = -14; dz <= 14; dz += 2) {
                heights.merge(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz), 1, Integer::sum);
            }
        }
        int y = heights.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow().getKey();
        BlockState air = Blocks.AIR.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS;
        // eine ebene Wiese, zum Rand hin weich ins Gelände
        for (int dx = -32; dx <= 32; dx++) {
            for (int dz = -22; dz <= 22; dz++) {
                double edge = Math.max(Math.max(0, Math.abs(dx) - 24) / 8.0, Math.max(0, Math.abs(dz) - 14) / 8.0);
                int natural = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + dx, cz + dz);
                int target = edge <= 0.0 ? y : (int) Math.round(y + (natural - y) * Math.min(1.0, edge));
                for (int yy = target; yy <= Math.max(natural, target) + 16; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), air, flags);
                }
                for (int yy = Math.min(natural, target) - 3; yy < target - 1; yy++) {
                    level.setBlock(new BlockPos(cx + dx, yy, cz + dz), Blocks.DIRT.defaultBlockState(), flags);
                }
                level.setBlock(new BlockPos(cx + dx, target - 1, cz + dz), Blocks.GRASS_BLOCK.defaultBlockState(), flags);
            }
        }
        RandomSource random = RandomSource.create(306L);
        // ein paar Halme auf der Wiese (nicht in der Gasse und nicht bei den Zelten)
        for (int i = 0; i < 160; i++) {
            int dx = random.nextInt(49) - 24;
            int dz = random.nextInt(29) - 14;
            if (Math.abs(dz) <= 6 && Math.abs(dx) <= 16 || Math.abs(dz) <= 2 && dx < -16) {
                continue;
            }
            level.setBlock(new BlockPos(cx + dx, y, cz + dz), Blocks.SHORT_GRASS.defaultBlockState(), flags);
        }
        // die Lagergasse aus festgetretener Erde (volle Blöcke: Trampelpfade wären hier dunkel)
        for (int x = cx - 14; x <= cx + 14; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                boolean rim = Math.abs(z - cz) == 2 || Math.abs(x - cx) >= 13;
                if (!rim || random.nextFloat() < 0.55f) {
                    float r = random.nextFloat();
                    level.setBlock(new BlockPos(x, y - 1, z), (r < 0.6f ? Blocks.COARSE_DIRT : r < 0.85f ? Blocks.DIRT : Blocks.ROOTED_DIRT)
                            .defaultBlockState(), flags);
                }
            }
        }
        // die Zelte: im Norden fünf (Eingang nach Süden), im Süden vier (Eingang nach Norden)
        for (int i = 0; i < 5; i++) {
            tent(level, new BlockPos(cx - 8 + 4 * i, y, cz - 4), Direction.NORTH);
        }
        for (int i = 0; i < 4; i++) {
            tent(level, new BlockPos(cx - 6 + 4 * i, y, cz + 4), Direction.SOUTH);
        }
        // die Feldküche in der Mitte, der Kessel voll
        BlockPos kitchen = new BlockPos(cx, y, cz);
        level.setBlock(kitchen, Camps.FIELD_KITCHEN.get().defaultBlockState().setValue(FieldKitchenBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        if (level.getBlockEntity(kitchen) instanceof FieldKitchenBlockEntity entity) {
            entity.setStock(FieldKitchenBlockEntity.CAPACITY);
            meals = entity.meals();
        }
        // Laternen auf Pfählen zwischen den Eingängen, zwei am Boden vor Zelten, in denen jemand schläft
        for (int[] post : new int[][] {{-6, -2}, {6, -2}, {-9, 2}, {11, 2}, {-13, -2}, {13, -2}}) {
            BlockPos at = new BlockPos(cx + post[0], y, cz + post[1]);
            level.setBlock(at, Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(at.above(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), Block.UPDATE_ALL);
        }
        for (int[] lamp : new int[][] {{5, -2}, {-7, 2}}) {
            level.setBlock(new BlockPos(cx + lamp[0], y, cz + lamp[1]), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
        }
        // Fässer und Heu an den Enden der Gasse, am Ostende ein rotes Banner
        level.setBlock(new BlockPos(cx - 13, y, cz - 4), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 13, y, cz + 4), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx - 12, y, cz + 4), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 12, y, cz - 4), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 12, y + 1, cz - 4), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 13, y, cz - 3), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(cx + 15, y, cz), Blocks.BANNER.pick(DyeColor.RED).defaultBlockState().setValue(BannerBlock.ROTATION, 12),
                Block.UPDATE_ALL);
        // der Feldherrentisch am Westende
        level.setBlock(BlockPos.containing(cx - 12, y, cz), ModBlocks.RECRUITMENT_TABLE.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), Block.UPDATE_ALL);

        ServerPlayer player = player(level);
        // die Reiche ringsum gelten als gesehen (sonst käme ihr großer Titel mitten in ein Bild)
        java.util.List<String> seen = new java.util.ArrayList<>(player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.REALMS_SEEN));
        for (int dx = -32; dx <= 32; dx += 8) {
            for (int dz = -24; dz <= 24; dz += 8) {
                var realm = io.github.sirschrolli.kingdomsatwar.war.RealmMap.owner(level, new BlockPos(cx + dx, y, cz + dz));
                if (realm != null && !seen.contains(realm.id())) {
                    seen.add(realm.id());
                }
            }
        }
        player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.REALMS_SEEN, java.util.List.copyOf(seen));
        double kx = cx + 0.5;
        double kz = cz + 0.5;
        // um die Küche: Bogenschütze mit einer Schüssel Eintopf, Schwertkämpfer, Ritter, Armbrustschütze (stehen still)
        still(level, SoldierType.ARCHER, 1, kx - 1.9, y, kz + 1.1, kx, kz, player).setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(Camps.FIELD_STEW.get()));
        still(level, SoldierType.SWORDSMAN, 0, kx + 1.9, y, kz + 1.2, kx, kz, player);
        still(level, SoldierType.KNIGHT, 1, kx - 2.1, y, kz - 1.2, kx, kz, player);
        still(level, SoldierType.CROSSBOWMAN, 2, kx + 2.0, y, kz - 1.3, kx, kz, player);
        // in vier Zelten schläft schon jemand
        for (int[] bed : new int[][] {{-8, -4}, {4, -4}, {-6, 4}, {2, 4}}) {
            SoldierEntity sleeper = still(level, bed[0] < 0 ? SoldierType.SPEARMAN : SoldierType.SWORDSMAN, 1, cx + bed[0] + 0.5, y,
                    cz + bed[1] + 0.5, cx, cz, player);
            sleeper.startSleeping(new BlockPos(cx + bed[0], y, cz + bed[1]));
        }
        // im Osten: ein verwundeter Speerträger, daneben der Feldscher (beide mit eigenem Willen, auf ihrem Posten)
        SoldierEntity wounded = soldier(level, SoldierType.SPEARMAN, 0, kx + 8.9, y, kz, kx + 7.4, kz, player);
        wounded.setHealth(wounded.getMaxHealth() * 0.3f);
        patient = wounded.getUUID();
        soldier(level, SoldierType.FIELD_SURGEON, 0, kx + 7.4, y, kz, kx + 8.9, kz, player);
        // zur Prüfung im Westen: Soldaten halten Zelt (nach Süden und nach Osten), Feldküche und Eintopf
        ItemStack[] held = {new ItemStack(Camps.TENT.get()), new ItemStack(Camps.TENT.get()), new ItemStack(Camps.FIELD_KITCHEN.get()),
                new ItemStack(Camps.FIELD_STEW.get())};
        for (int i = 0; i < held.length; i++) {
            double x = kx - 22.0 + 1.5 * i;
            double facing = i == 1 ? 1.0 : 0.0;
            still(level, SoldierType.SWORDSMAN, i % 3, x, y, kz, x + facing, kz + 1.0 - facing, player).setItemInHand(InteractionHand.MAIN_HAND,
                    held[i]);
        }
        C[0] = kx;
        C[1] = y;
        C[2] = kz;
        // fertig erst, wenn das Licht nachgezogen ist: Die Wiese wurde abgetragen und aufgefüllt – sonst blieben Teile des Lagers
        // im Dunkeln (Himmelslicht unter dem alten Hügel, Laternen ohne Schein)
        var light = level.getChunkSource().getLightEngine();
        java.util.List<java.util.concurrent.CompletableFuture<?>> pending = new java.util.ArrayList<>();
        for (int x = (cx - 40) >> 4; x <= (cx + 40) >> 4; x++) {
            for (int z = (cz - 32) >> 4; z <= (cz + 32) >> 4; z++) {
                pending.add(light.waitForPendingTasks(x, z));
            }
        }
        java.util.concurrent.CompletableFuture.allOf(pending.toArray(java.util.concurrent.CompletableFuture[]::new)).thenRun(() -> C[3] = 1);
        KingdomsAtWar.LOGGER.info("[Showcase] Heerlager bei {} {} {}", cx, y, cz);
    }

    private static void tent(ServerLevel level, BlockPos head, Direction facing) {
        BlockState state = Camps.TENT.get().defaultBlockState().setValue(AbstractBedBlock.FACING, facing).setValue(AbstractBedBlock.PART, BedPart.HEAD);
        level.setBlock(head, state, Block.UPDATE_ALL);
        level.setBlock(head.relative(facing.getOpposite()), state.setValue(AbstractBedBlock.PART, BedPart.FOOT), Block.UPDATE_ALL);
    }

    /** Ein Soldat des Spielers auf seinem Posten (mit eigenem Willen), Blick nach (tx, tz). */
    private static SoldierEntity soldier(ServerLevel level, SoldierType type, int variant, double x, int y, double z, double tx, double tz,
            Player owner) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        soldier.equip();
        soldier.setVariant(Math.min(variant, type.variants() - 1));
        soldier.giveRandomName();
        float yaw = (float) (-Math.atan2(tx - x, tz - z) * 180.0 / Math.PI);
        soldier.snapTo(x, y, z, yaw, 0.0f);
        soldier.setYBodyRot(yaw);
        soldier.setYHeadRot(yaw);
        soldier.setOwner(owner);
        soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
        soldier.setRations(7);
        level.addFreshEntity(soldier);
        return soldier;
    }

    /** Wie {@link #soldier}, aber ohne eigenen Willen (steht still für das Bild). */
    private static SoldierEntity still(ServerLevel level, SoldierType type, int variant, double x, int y, double z, double tx, double tz,
            Player owner) {
        SoldierEntity soldier = soldier(level, type, variant, x, y, z, tx, tz, owner);
        soldier.setNoAi(true);
        return soldier;
    }
}
