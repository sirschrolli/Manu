package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.world.WorldModeButton;
import io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.vampire.CoffinBlock;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung des Vampir-Modus (2.0, {@code vampir}): die Weltmodi im Fenster „Welt erstellen“, Vampire auf einem nächtlichen
 * Friedhof (ruhig, jagend, beim Auftauchen aus dem Schatten, beim Biss), die Anzeige eines Spielers, der selbst Vampir ist
 * (nachts gestärkt, am Tag in der Sonne brennend), und der Sarg in der Gruft – offen, geschlossen und von innen.
 */
final class VampireShowcase {
    private static final String STAGE_TAG = "kaw_vampire_stage";
    private static final int X = 0;
    private static final int Z = 2600;

    private VampireShowcase() {}

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    static void vampire(Deque<Step> steps) {
        Mob[] m = new Mob[6];
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamerule spawn_monsters false"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));

        // ------------------------------------------------------------------ Weltmodi
        steps.add(Step.once(minecraft -> CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(null))));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("vampir_0_weltmodi"));
        steps.add(Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof CreateWorldScreen screen) {
                WorldModeButton.select(screen, WorldModeButton.Mode.VAMPIRE);
            }
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("vampir_1_weltmodi_vampir"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(4));

        // ------------------------------------------------------------------ Vampire auf dem Friedhof, Nacht
        steps.add(Step.command("time set 13300"));
        arrive(steps, X + 0.5, 0.3, Z - 4.6, X + 0.5, 1.6, Z + 2.0);
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            m[0] = creature(level, ModEntities.VAMPIRE.get(), X - 2.4, g, Z + 1.2, 205.0f, v -> { });
            m[1] = creature(level, ModEntities.VAMPIRE.get(), X + 0.5, g, Z + 3.0, 180.0f, v -> v.setAggressive(true));
            m[2] = creature(level, ModEntities.VAMPIRE.get(), X + 3.2, g, Z + 0.8, 150.0f, v -> { });
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> level.broadcastEntityEvent(m[2], VampireEntity.EVENT_APPEAR)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("vampir_2_friedhof"));
        // aus der Nähe: Gesicht, Kragen, Brosche
        steps.add(Step.server(level -> {
            m[0].discard();
            m[2].discard();
            m[1].setAggressive(false);
        }));
        steps.add(look(X + 0.9, 1.0, Z + 1.3, X + 0.5, 2.55, Z + 3.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("vampir_3_nah"));
        // der Biss: ein Dorfbewohner, von der Seite
        steps.add(Step.server(level -> {
            int g = Showcase.ground;
            m[1].discard();
            m[3] = creature(level, ModEntities.VILLAGER.get(), X + 1.6, g, Z + 2.0, 90.0f, v -> { });
            m[4] = creature(level, ModEntities.VAMPIRE.get(), X + 0.4, g, Z + 2.0, 270.0f, v -> v.setAggressive(true));
        }));
        steps.add(look(X + 1.0, 0.4, Z - 2.6, X + 1.0, 1.5, Z + 2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> level.broadcastEntityEvent(m[4], VampireEntity.EVENT_BITE)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("vampir_4_biss"));
        steps.add(Step.server(VampireShowcase::clearStage));

        // ------------------------------------------------------------------ der Spieler als Vampir
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:steel_sword"));
        steps.add(Step.command("item replace entity @s hotbar.1 with kingdomsatwar:blood_vial 3"));
        steps.add(Step.command("item replace entity @s hotbar.2 with kingdomsatwar:coffin"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, new Vampirism.State(true, java.util.List.of(), false));
            Vampirism.feed(player, 7);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(look(X + 0.5, 0.0, Z - 6.0, X + 0.5, 1.5, Z + 4.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.screenshot("vampir_5_nacht_hud"));
        // am Tag in der Sonne
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("effect give @s minecraft:resistance 30 4 true"));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("vampir_6_sonne"));
        steps.add(Step.command("effect clear @s"));

        // ------------------------------------------------------------------ der Sarg in der Gruft
        steps.add(Step.command("time set 18000"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(look(X + 21.7, 0.5, Z - 0.6, X + 20.5, 0.1, Z + 1.6));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("vampir_7_sarg_offen"));
        steps.add(Step.server(level -> coffinLid(level, true)));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("vampir_8_sarg_zu"));
        steps.add(Step.server(level -> coffinLid(level, false)));
        // ganz nah: das Polster, die Beschläge, der Deckel daneben
        steps.add(look(X + 22.4, 0.1, Z + 3.7, X + 20.5, 0.35, Z + 1.7));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("vampir_7b_sarg_nah"));
        // von innen: am Tag legt er sich hinein
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            BlockPos head = coffinHead();
            player.teleportTo(level, head.getX() + 2.5, head.getY(), head.getZ() + 0.5, Set.of(), 90.0f, 0.0f, true);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            BlockPos head = coffinHead();
            BlockState state = level.getBlockState(head);
            state.useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(head), Direction.UP, head, false));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("vampir_9_sarg_innen"));
        steps.add(Step.server(level -> player(level).stopSleepInBed(true, true)));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            player(level).setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, Vampirism.State.NONE);
            Vampirism.update(player(level));
        }));
    }

    /**
     * Die Fledermausgestalt (2.1.1, {@code fledermaus}): Ein Vampir verwandelt sich nachts auf dem Friedhof – vorher mit dem
     * Schwert in der Hand, im Rauch der Verwandlung, aus der eigenen Sicht (ohne Hand), von hinten, von vorn, im Inventar –
     * und wie ihn am Tag die Sonne herunterholt.
     */
    static void batForm(Deque<Step> steps) {
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamerule spawn_monsters false"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        steps.add(Step.command("time set 18000"));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:steel_sword"));
        steps.add(Step.command("item replace entity @s hotbar.1 with kingdomsatwar:blood_vial 3"));
        steps.add(Step.command("item replace entity @s armor.chest with minecraft:iron_chestplate"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, new Vampirism.State(true, java.util.List.of(), false));
            Vampirism.feed(player, 9);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        arrive(steps, X + 0.5, 0.0, Z - 6.0, X + 0.5, 1.2, Z + 4.0);
        steps.add(Step.screenshot("fledermaus_0_vorher"));
        // die Verwandlung: Rauch, rote Funken – und keine Hand mehr
        steps.add(Step.server(level -> io.github.sirschrolli.kingdomsatwar.vampire.BatForm.transform(player(level))));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("fledermaus_1_verwandlung"));
        steps.add(Step.waitTicks(30));
        // in der Luft über dem Friedhof
        steps.add(look(X + 0.5, 2.6, Z - 5.0, X + 0.5, 1.0, Z + 6.0));
        steps.add(Step.waitTicks(25));
        steps.add(Step.screenshot("fledermaus_2_sicht"));
        for (net.minecraft.client.CameraType camera : new net.minecraft.client.CameraType[] {net.minecraft.client.CameraType.THIRD_PERSON_BACK,
                net.minecraft.client.CameraType.THIRD_PERSON_FRONT}) {
            steps.add(Step.once(minecraft -> {
                minecraft.player.setYBodyRot(minecraft.player.getYRot());
                minecraft.player.yBodyRotO = minecraft.player.yBodyRot;
                minecraft.options.setCameraType(camera);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot(camera == net.minecraft.client.CameraType.THIRD_PERSON_BACK ? "fledermaus_3_hinten" : "fledermaus_4_vorn"));
        }
        // im Flug: von hinten, nach vorn geneigt
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)));
        for (int i = 0; i < 6; i++) {
            steps.add(Step.once(minecraft -> {
                Vec3 ahead = Vec3.directionFromRotation(0.0f, minecraft.player.getYRot());
                minecraft.player.setDeltaMovement(ahead.x * 0.55, 0.0, ahead.z * 0.55);
            }));
            steps.add(Step.waitTicks(1));
        }
        steps.add(Step.screenshot("fledermaus_7_flug"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
        // im Inventar: auch dort eine Fledermaus
        steps.add(Step.screen(minecraft -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("fledermaus_5_inventar"));
        steps.add(Step.screen(minecraft -> null));
        // am Tag holt die Sonne sie herunter
        steps.add(Step.command("effect give @s minecraft:resistance 30 4 true"));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("fledermaus_6_sonne"));
        steps.add(Step.waitTicks(30));
        steps.add(Step.command("effect clear @s"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            io.github.sirschrolli.kingdomsatwar.vampire.BatForm.revert(player, io.github.sirschrolli.kingdomsatwar.vampire.BatForm.Reason.GONE);
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, Vampirism.State.NONE);
            Vampirism.update(player);
        }));
    }

    /**
     * Fehlersuche (2.1, {@code sarg}): Liegt ein Vampir im Sarg ruhig? Je Tick die Lage im Spiel und auf dem Server, die
     * Kamera und die Haltung ins Protokoll ({@code [Sarg]}); dazu Bilder aus der eigenen Sicht und von hinten.
     */
    static void coffinTest(Deque<Step> steps) {
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamerule spawn_monsters false"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        // der Schlaf soll nicht enden (sonst steht er nach fünf Sekunden wieder auf)
        steps.add(Step.command("gamerule players_sleeping_percentage 101"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.command("gamemode survival"));
        // zum Vergleich: ein Bett aus Minecraft, nachts (gleiche Bühne, gleiche Schritte)
        steps.add(Step.command("time set 18000"));
        steps.add(Step.server(level -> {
            BlockPos bed = coffinHead().east(3);
            BlockState red = Blocks.BED.red().defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.NORTH);
            level.setBlock(bed.south(), red.setValue(net.minecraft.world.level.block.BedBlock.PART, BedPart.FOOT), 3);
            level.setBlock(bed, red.setValue(net.minecraft.world.level.block.BedBlock.PART, BedPart.HEAD), 3);
            player(level).teleportTo(level, bed.getX() + 1.5, bed.getY(), bed.getZ() + 0.5, Set.of(), 90.0f, 0.0f, true);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            BlockPos bed = coffinHead().east(3);
            BlockState state = level.getBlockState(bed);
            state.useWithoutItem(level, player(level), new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(bed), Direction.UP, bed, false));
        }));
        for (int i = 0; i < 8; i++) {
            int t = i;
            steps.add(Step.once(minecraft -> io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info(String.format(Locale.ROOT,
                    "[Sarg] Bett t=%d Spiel %.4f %.4f %.4f schläft %s Kamera %.4f", t, minecraft.player.getX(), minecraft.player.getY(),
                    minecraft.player.getZ(), minecraft.player.isSleeping(), minecraft.gameRenderer.mainCamera().position().y))));
            steps.add(Step.server(level -> { }));
            if (t == 3) {
                steps.add(Step.screenshot("sarg_test_bett_3"));
            }
            steps.add(Step.waitTicks(1));
        }
        steps.add(Step.server(level -> player(level).stopSleepInBed(true, true)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.server(level -> {
            // der Sarg steht auf einem Teppich über einer Grube (nicht auf vollem Stein)
            BlockPos top = coffinHead();
            for (BlockPos p : new BlockPos[] {top.below(), top.south().below()}) {
                level.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(p, Blocks.CARPET.red().defaultBlockState(), 3);
            }
            ServerPlayer player = player(level);
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, new Vampirism.State(true, java.util.List.of(), false));
            Vampirism.update(player);
            BlockPos head = coffinHead();
            player.teleportTo(level, head.getX() + 2.5, head.getY(), head.getZ() + 0.5, Set.of(), 90.0f, 0.0f, true);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            BlockPos head = coffinHead();
            BlockState state = level.getBlockState(head);
            state.useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(head), Direction.UP, head, false));
        }));
        for (int i = 0; i < 70; i++) {
            int t = i;
            steps.add(Step.once(minecraft -> {
                var p = minecraft.player;
                if (p == null) {
                    return;
                }
                var camera = minecraft.gameRenderer.mainCamera();
                Vec3 cam = camera.position();
                BlockState inCamera = minecraft.level.getBlockState(camera.blockPosition());
                BlockState coffin = minecraft.level.getBlockState(coffinHead());
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info(String.format(Locale.ROOT,
                        "[Sarg] t=%d Spiel %.4f %.4f %.4f Bewegung %.4f %.4f %.4f Boden %s schläft %s Haltung %s Kamera %.4f %.4f %.4f Blick %.1f %.1f "
                                + "in %s Sarg %s Bett-Richtung %s Fenster %s",
                        t, p.getX(), p.getY(), p.getZ(), p.getDeltaMovement().x, p.getDeltaMovement().y, p.getDeltaMovement().z, p.onGround(),
                        p.isSleeping(), p.getPose(), cam.x, cam.y, cam.z, camera.yRot(), camera.xRot(), inCamera, coffin, p.getBedOrientation(),
                        minecraft.gui.screen() == null ? "-" : minecraft.gui.screen().getClass().getSimpleName()));
            }));
            steps.add(Step.server(level -> {
                ServerPlayer p = player(level);
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info(String.format(Locale.ROOT,
                        "[Sarg] t=%d Server %.4f %.4f %.4f schläft %s Haltung %s", t, p.getX(), p.getY(), p.getZ(), p.isSleeping(), p.getPose()));
            }));
            if (t == 3 || t == 25 || t == 60) {
                steps.add(Step.screenshot("sarg_test_" + t));
            }
            if (t == 30) {
                // ohne das Fenster „Aufstehen“ (es schließen hieße aufstehen – nur verstecken)
                steps.add(Step.hud(false));
                steps.add(Step.screenshot("sarg_test_ohne_hud"));
                steps.add(Step.hud(true));
            }
            if (t == 40) {
                // von hinten (im Liegen)
                steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)));
                steps.add(Step.waitTicks(5));
                steps.add(Step.screenshot("sarg_test_liegend_hinten"));
                steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
            }
            steps.add(Step.waitTicks(1));
        }
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("sarg_test_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
        steps.add(Step.server(level -> player(level).stopSleepInBed(true, true)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("sarg_test_aufgestanden"));
    }

    // =====================================================================================
    // Bühne: ein Friedhof mit Gruft
    // =====================================================================================

    private static BlockPos coffinHead() {
        return new BlockPos(X + 20, Showcase.ground, Z + 1);
    }

    private static void coffinLid(ServerLevel level, boolean closed) {
        BlockPos head = coffinHead();
        BlockPos foot = head.south();
        for (BlockPos pos : new BlockPos[] {head, foot}) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof CoffinBlock) {
                level.setBlock(pos, state.setValue(CoffinBlock.OCCUPIED, closed), 2);
            }
        }
    }

    private static void stage(ServerLevel level, int g) {
        // dunkler Boden, Wege aus Kies
        Showcase.fill(level, new BlockPos(X - 30, g - 1, Z - 20), new BlockPos(X + 40, g - 1, Z + 30), Blocks.PODZOL.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 30, g, Z - 20), new BlockPos(X + 40, g + 12, Z + 30), Blocks.AIR.defaultBlockState());
        Showcase.fill(level, new BlockPos(X - 1, g - 1, Z - 12), new BlockPos(X + 1, g - 1, Z + 12), Blocks.GRAVEL.defaultBlockState());
        for (int i = -18; i <= 30; i += 3) {
            level.setBlockAndUpdate(new BlockPos(X - 30 + (i * 7) % 61 + 30, g - 1, Z + (i * 13) % 37), Blocks.COARSE_DIRT.defaultBlockState());
        }
        // Grabsteine in Reihen
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 4; col++) {
                int x = X - 9 + col * 3 + (row % 2);
                int z = Z + 4 + row * 3;
                level.setBlockAndUpdate(new BlockPos(x, g, z), (col + row) % 3 == 0 ? Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState()
                        : Blocks.STONE_BRICK_WALL.defaultBlockState());
                if ((col + row) % 2 == 0) {
                    level.setBlockAndUpdate(new BlockPos(x, g + 1, z), Blocks.STONE_BRICK_SLAB.defaultBlockState());
                }
                int x2 = X + 6 + col * 3 + (row % 2);
                level.setBlockAndUpdate(new BlockPos(x2, g, z), Blocks.COBBLESTONE_WALL.defaultBlockState());
            }
        }
        // tote Bäume
        for (int[] t : new int[][] {{X - 12, Z - 2}, {X + 10, Z + 8}, {X - 6, Z + 14}}) {
            for (int y = 0; y < 5; y++) {
                level.setBlockAndUpdate(new BlockPos(t[0], g + y, t[1]), Blocks.DARK_OAK_LOG.defaultBlockState());
            }
            level.setBlockAndUpdate(new BlockPos(t[0] + 1, g + 3, t[1]), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(t[0] - 1, g + 4, t[1]), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(t[0], g + 5, t[1] + 1), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
        // Laternen am Weg
        for (int z : new int[] {Z - 8, Z + 6}) {
            level.setBlockAndUpdate(new BlockPos(X - 2, g, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(X - 2, g + 1, z), Blocks.LANTERN.defaultBlockState());
        }
        // die Gruft: ein Steinboden mit dem Sarg, Kerzen ringsum, eine Mauer dahinter
        Showcase.fill(level, new BlockPos(X + 16, g - 1, Z - 3), new BlockPos(X + 25, g - 1, Z + 6), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 16, g, Z + 6), new BlockPos(X + 25, g + 4, Z + 6), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        Showcase.fill(level, new BlockPos(X + 16, g, Z - 3), new BlockPos(X + 16, g + 4, Z + 6), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
        BlockPos head = coffinHead();
        BlockState coffin = ModBlocks.COFFIN.get().defaultBlockState().setValue(CoffinBlock.FACING, Direction.NORTH);
        level.setBlock(head.south(), coffin.setValue(CoffinBlock.PART, BedPart.FOOT), 2);
        level.setBlock(head, coffin.setValue(CoffinBlock.PART, BedPart.HEAD), 2);
        for (BlockPos candle : new BlockPos[] {head.west(2), head.east(2), head.south(2).west(2), head.south(2).east(2), head.north()}) {
            level.setBlockAndUpdate(candle, Blocks.DYED_CANDLE.red().defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        }
    }

    private static void clearStage(ServerLevel level) {
        int g = Showcase.ground;
        AABB all = new AABB(X - 40, g - 6, Z - 30, X + 50, g + 30, Z + 40);
        for (Entity e : level.getEntitiesOfClass(Entity.class, all, e -> e.entityTags().contains(STAGE_TAG))) {
            e.discard();
        }
    }

    private static <T extends Mob> T creature(ServerLevel level, EntityType<T> type, double x, double y, double z, float yaw, Consumer<T> setup) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            throw new IllegalStateException("Wesen lässt sich nicht erzeugen: " + type);
        }
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.addTag(STAGE_TAG);
        mob.snapTo(x, y, z, yaw, 0);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        level.addFreshEntity(mob);
        setup.accept(mob);
        return mob;
    }

    /**
     * Ein Vampir auf Stufe 500 ({@code vampir500}): die Anzeige bei Nacht mit Blut und am Tag in der Sonne, das
     * Charakterfenster und der Heldenweg – Heldenkraft und Blut zusammen.
     */
    static void level500(Deque<Step> steps) {
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamerule spawn_monsters false"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));
        steps.add(Step.command("time set 18000"));
        arrive(steps, X + 0.5, 0.0, Z - 6.0, X + 0.5, 1.5, Z + 4.0);
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:steel_sword"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.set(player, io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Hero.withTalents(
                    io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.total(500), java.util.List.of(40, 40, 40, 40, 40, 40, 31, 31, 31, 31), 61));
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, new Vampirism.State(true, java.util.List.of(), false));
            Vampirism.feed(player, 9);
            Vampirism.update(player);
            player.setHealth(player.getMaxHealth());
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(60));
        steps.add(Step.screenshot("v500_0_nacht"));
        steps.add(Step.screen(minecraft -> new io.github.sirschrolli.kingdomsatwar.client.hero.CharacterScreen()));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> hover(minecraft, -120, 46)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("v500_1_charakter"));
        steps.add(Step.screen(minecraft -> new io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen()));
        steps.add(Step.waitTicks(100));
        steps.add(Step.screenshot("v500_2_talentbaum"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("time set 6000"));
        steps.add(Step.command("effect give @s minecraft:resistance 30 4 true"));
        steps.add(Step.waitTicks(50));
        steps.add(Step.screenshot("v500_3_tag"));
        steps.add(Step.screen(minecraft -> new io.github.sirschrolli.kingdomsatwar.client.hero.CharacterScreen()));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> hover(minecraft, -120, 46)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("v500_4_charakter_tag"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.command("effect clear @s"));
    }

    /**
     * Der Blutpfad (2.3.1, {@code blutpfad}): die Anzeige mit Blutstufe und freien Punkten, das Fenster des Blutpfads mitten auf
     * dem Weg (mit dem Nachtjäger unter der Maus) und ganz oben, und der Aufstieg auf eine neue Blutstufe.
     */
    static void bloodPath(Deque<Step> steps) {
        steps.add(Step.command("difficulty hard"));
        steps.add(Step.command("gamerule spawn_monsters false"));
        steps.add(Step.command("gamerule advance_time false"));
        steps.add(Step.command("weather clear"));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> stage(level, Showcase.ground)));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(60)));
        steps.add(Step.command("time set 18000"));
        arrive(steps, X + 0.5, 0.0, Z - 6.0, X + 0.5, 1.5, Z + 4.0);
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.command("clear @s"));
        steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:steel_sword"));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, new Vampirism.State(true, java.util.List.of(), false));
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.set(player, new io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path(
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(7) + 18, java.util.List.of(2, 1, 1, 0, 0)));
            Vampirism.feed(player, 9);
            Vampirism.update(player);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("blutpfad_1_anzeige"));
        steps.add(Step.screen(minecraft -> new io.github.sirschrolli.kingdomsatwar.client.vampire.BloodPathScreen()));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> hover(minecraft, -32, 12)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("blutpfad_2_fenster"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        // der Aufstieg: drei Tropfen fehlen bis Stufe 8
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.set(player, new io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path(
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(8) - 2, java.util.List.of(2, 1, 1, 0, 0)));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> Vampirism.feed(player(level), 2)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("blutpfad_3_aufstieg"));
        // ganz oben: alle Ränge
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.set(player, new io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path(
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(15), java.util.List.of(3, 3, 3, 3, 3)));
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new io.github.sirschrolli.kingdomsatwar.client.vampire.BloodPathScreen()));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> hover(minecraft, 20, 60)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("blutpfad_4_vollendet"));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.server(level -> {
            ServerPlayer player = player(level);
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.VAMPIRE, Vampirism.State.NONE);
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.set(player, io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path.NONE);
            Vampirism.update(player);
        }));
        steps.add(Step.command("gamemode creative"));
    }

    /** Setzt die Maus (in Oberflächen-Einheiten, vom Bildschirmmittelpunkt aus). */
    private static void hover(net.minecraft.client.Minecraft minecraft, double fromCenterX, double fromCenterY) {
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

    private static void arrive(Deque<Step> steps, double x, double dy, double z, double tx, double tdy, double tz) {
        steps.add(look(x, dy, z, tx, tdy, tz));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(30));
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

    @SuppressWarnings("unused")
    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0f;
    }
}
