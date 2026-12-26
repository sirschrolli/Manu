package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.secret.LooseBookBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SconceBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.SecretSwitchBlock;
import io.github.sirschrolli.kingdomsatwar.block.secret.StepStoneBlock;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Secrets;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.WonderGround;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code geheim}, seit 3.2.3): ein Burgsaal mit drei Geheimnissen – im Westen eine Bücherwand mit dem Drehregal zwischen
 * zwei Kerzenleuchtern (dahinter eine Studierstube), im Norden glattes Mauerwerk zwischen zwei Fackelhaltern (dahinter ein Gang zur
 * Schatzkammer), im Osten eine kahle Wand mit einem Regal, in dem ein Buch locker sitzt (daraus fährt eine Treppe zu einer Tür unter
 * der Decke, dahinter ein Archiv). Jedes Mal erst zu, dann der Zug am Schalter aus der Nähe, dann offen. Dazu das geheime Labor im
 * Alchemistenturm und das Versteck in der Raubritterburg, und die neuen Dinge in der Hand (aus eigener Sicht und von vorn).
 */
final class SecretShowcase {
    /** Der Saal (Boden des Saals: y − 1), hoch in der Luft – man sieht ihn nur von innen. */
    private static final BlockPos HALL = new BlockPos(1800, 180, -5200);
    private static final BlockPos TOWER = new BlockPos(1960, 190, -5200);
    private static final BlockPos CASTLE = new BlockPos(2120, 180, -5200);

    private SecretShowcase() {}

    private static final class Stage {
        volatile boolean ready;
    }

    static void secrets(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "time set 6000", "weather clear",
                "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + HALL.getX() + " " + (HALL.getY() + 3) + " " + HALL.getZ() + " 180 10"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            long started = System.currentTimeMillis();
            try {
                hall(level);
                tower(level);
                castle(level);
                KingdomsAtWar.LOGGER.info("[Showcase] Geheimgänge gebaut: {} ms", System.currentTimeMillis() - started);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Geheimgänge: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));

        // der Saal, alles zu
        steps.add(at(HALL, 6.3, 4.6, 6.3, -3.5, 1.4, -3.5));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("geheim_saal"));

        // die Bücherwand: zu, der Kerzenleuchter aus der Nähe, sein Zug, offen, der Blick in die Stube
        steps.add(at(HALL, -1.5, 1.75, 2.0, -8.0, 1.4, 2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_regal_zu"));
        steps.add(at(HALL, -5.1, 2.35, 5.5, -7.0, 2.3, 4.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_leuchter_zu"));
        steps.add(pull(HALL.offset(-7, 2, 4)));
        steps.add(Step.waitTicks(4));
        // (ein Flämmchen lebt bis zu zwei Sekunden: das von eben schwebte noch dort, wo die Kerze stand)
        steps.add(flame(HALL.offset(-7, 2, 4)));
        steps.add(Step.waitTicks(1));
        steps.add(Step.screenshot("geheim_leuchter"));
        steps.add(at(HALL, -1.5, 1.75, 2.0, -8.0, 1.4, 2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_regal_auf"));
        steps.add(at(HALL, -6.2, 1.62, 2.0, -12.0, 1.0, 2.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_stube"));

        // das Mauerwerk im Norden: zu, der Fackelhalter, sein Zug, offen, der Gang zur Schatzkammer
        steps.add(at(HALL, 0.0, 1.9, -1.0, 0.0, 1.6, -8.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_tuer_zu"));
        steps.add(at(HALL, -1.6, 2.4, -5.1, -3.0, 2.35, -7.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_fackel_zu"));
        steps.add(pull(HALL.offset(-3, 2, -7)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("geheim_fackel"));
        steps.add(at(HALL, 0.0, 1.9, -1.0, 0.0, 1.4, -8.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_tuer_auf"));
        steps.add(at(HALL, 0.0, 1.62, -10.4, 0.0, 0.7, -16.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_schatz"));

        // die Ostwand: zu, das lockere Buch aus der Nähe (gerade und gekippt), der Zug, die Treppe fährt heraus, oben die Tür ins Archiv
        steps.add(at(HALL, 2.4, 2.6, 3.7, 8.0, 2.6, 3.3));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_treppe_zu"));
        steps.add(at(HALL, 4.6, 2.1, 4.4, 8.0, 1.4, 6.6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_buch_zu"));
        // (nur das Bild des gezogenen Buchs: Der Zug selbst kommt gleich, mit dem Blick auf die Treppe)
        steps.add(Step.server(level -> {
            BlockPos book = HALL.offset(8, 1, 7);
            level.setBlock(book, level.getBlockState(book).setValue(SecretSwitchBlock.PULLED, true), Block.UPDATE_CLIENTS);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("geheim_buch"));
        steps.add(Step.server(level -> {
            BlockPos book = HALL.offset(8, 1, 7);
            level.setBlock(book, level.getBlockState(book).setValue(SecretSwitchBlock.PULLED, false), Block.UPDATE_CLIENTS);
        }));
        steps.add(at(HALL, 2.4, 2.6, 3.7, 8.0, 2.6, 3.3));
        steps.add(Step.waitTicks(20));
        steps.add(pull(HALL.offset(8, 1, 7)));
        // (die Stufen kommen alle vier Ticks eine: so sind gerade zwei draußen)
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("geheim_treppe_halb"));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("geheim_treppe_auf"));
        steps.add(at(HALL, 7.0, 6.55, 1.0, 12.0, 5.6, 1.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_archiv"));

        // der Saal, alles offen (aus beiden Ecken)
        steps.add(at(HALL, 5.0, 3.0, 5.0, -3.0, 1.2, -4.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_saal_auf"));
        steps.add(at(HALL, -5.0, 3.0, 5.0, 4.0, 1.5, -1.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_saal_auf2"));

        hands(steps);

        // das geheime Labor im Alchemistenturm: das Regal mit dem lockeren Buch, die Bodenplatten offen, die Treppe hinab, das Gewölbe
        steps.add(Step.command("gamemode spectator"));
        steps.add(at(TOWER, 0.4, 1.7, 2.6, 0.2, 0.2, -3.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> clearMobs(level, TOWER)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_labor_zu"));
        // von schräg oben auf den Boden vor dem Regal: erst zu, dann gleiten die zwei Platten fort und die Stufen fahren hinab
        steps.add(at(TOWER, 2.2, 2.3, 0.2, 0.9, -1.4, -3.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_labor_boden"));
        steps.add(pull(TOWER.offset(-1, 1, -3)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("geheim_labor_auf"));
        steps.add(at(TOWER, 1.0, 2.4, -0.3, 1.0, -3.5, -4.6));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_labor_schacht"));
        steps.add(at(TOWER, 1.0, -3.5, -6.6, 1.3, -4.6, -10.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_labor_keller"));

        // das Versteck in der Raubritterburg: der Fackelhalter links vom Kamin, die Tür daneben
        steps.add(at(CASTLE, 8.0, 2.45, -2.3, 5.6, 1.9, -5.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> clearMobs(level, CASTLE)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_burg_zu"));
        steps.add(pull(CASTLE.offset(6, 3, -4)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_burg_auf"));
        steps.add(at(CASTLE, 5.0, 2.5, -3.2, 5.5, 1.2, -8.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("geheim_burg_versteck"));
        steps.add(Step.quit());
    }

    /** Die neuen Dinge in der Hand: von vorn (Fackelhalter und Kerzenleuchter) und aus eigener Sicht (zweimal). */
    private static void hands(Deque<Step> steps) {
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Secrets.TORCH_SCONCE.get()));
            player.getInventory().setItem(1, new ItemStack(Secrets.CANDLE_SCONCE.get()));
            player.getInventory().setItem(2, new ItemStack(Secrets.SECRET_SHELF.get()));
            player.getInventory().setItem(3, new ItemStack(Secrets.LOOSE_BOOK.get()));
            player.getInventory().setItem(4, new ItemStack(Secrets.STEP_STONE.get()));
            player.getInventory().setItem(5, new ItemStack(Secrets.SECRET_STONE_BRICKS.get()));
            player.getInventory().setItem(6, new ItemStack(Secrets.SECRET_MOSSY_STONE_BRICKS.get()));
            player.getInventory().setItem(7, new ItemStack(Secrets.SECRET_DEEPSLATE_BRICKS.get()));
            player.getInventory().setItem(8, new ItemStack(Secrets.SECRET_BRICKS.get()));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Secrets.STEP_STONE.get()));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(3)));
        // von vorn: der Spieler blickt nach Süden, hinter ihm die offene Tür im Mauerwerk; in den Händen das Regal mit dem lockeren
        // Buch und ein Stufenstein
        steps.add(tp(HALL, 0.0, 0.0, 1.0, 0.0f, 0.0f));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.options.fov().set(38);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(body(35.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("geheim_hand_vorn"));
        // von der Seite: Fackelhalter und Kerzenleuchter (flach wie eine Fackel – von vorn sähe man nur ihre Kante)
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Secrets.CANDLE_SCONCE.get()));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(Step.waitTicks(10));
        // (mehr als 50 Grad zwischen Kopf und Körper lässt das Spiel nicht zu)
        steps.add(body(50.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("geheim_hand_seite"));
        // aus eigener Sicht: Fackelhalter und Kerzenleuchter, dann Drehregal und das lockere Buch
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(tp(HALL, 0.0, 0.0, 1.5, 180.0f, 8.0f));
        // (die Heldenleiste fürs Bauen blendet sich erst aus)
        steps.add(Step.waitTicks(110));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("geheim_hand"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Secrets.LOOSE_BOOK.get()));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(2)));
        steps.add(tp(HALL, -2.0, 0.0, 2.0, 90.0f, 6.0f));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("geheim_hand2"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        });
    }

    /** Nur fürs Bild: die alten Teilchen fort, ein Flämmchen an die Spitze des Leuchters bei {@code pos}. */
    private static Step flame(BlockPos pos) {
        return Step.once(minecraft -> {
            BlockState state = minecraft.level.getBlockState(pos);
            if (state.getBlock() instanceof SconceBlock sconce) {
                minecraft.particleEngine.clearParticles();
                double[] at = sconce.flame(state, pos);
                minecraft.level.addParticle(sconce.isTorch() ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME, at[0], at[1], at[2], 0.0, 0.0,
                        0.0);
            }
        });
    }

    /** Zieht den Schalter bei {@code pos}. */
    private static Step pull(BlockPos pos) {
        return Step.server(level -> {
            BlockState state = level.getBlockState(pos);
            SecretSwitchBlock.pull(level, pos, state, null);
            KingdomsAtWar.LOGGER.info("[Showcase] Zug bei {}: {}", pos, state);
        });
    }

    // =====================================================================================
    // Der Saal
    // =====================================================================================

    /**
     * Der Saal: innen x −7–7, z −7–7, y 0–6, Holzboden mit Läufer, Decke mit zwei Balken und vier Laternen. Im Westen die Bücherwand
     * (x = −8, z −1–5) mit dem Drehregal bei z = 2, dahinter die Stube; im Norden die Geheimtür x −1–1, y 0–2, dahinter Gang und
     * Schatzkammer; im Osten die Stufensteine schräg von (8, 0, 5) bis (8, 4, 1), darüber die Tür ins Archiv, und bei z = 6–7 ein Regal
     * mit dem lockeren Buch.
     */
    private static void hall(ServerLevel level) {
        BlockPos h = HALL;
        force(level, h, 24);
        BlockState air = Blocks.AIR.defaultBlockState();
        fill(level, h, -16, -3, -20, 16, 9, 12, air);
        BlockState planks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                boolean edge = Math.abs(x) == 8 || Math.abs(z) == 8;
                set(level, h, x, -2, z, Blocks.STONE_BRICKS.defaultBlockState());
                set(level, h, x, -1, z, edge ? wall(x, -1, z) : planks);
                set(level, h, x, 7, z, edge ? wall(x, 7, z) : planks);
                set(level, h, x, 8, z, Blocks.STONE_BRICKS.defaultBlockState());
                if (edge) {
                    for (int y = 0; y <= 6; y++) {
                        set(level, h, x, y, z, wall(x, y, z));
                    }
                }
            }
        }
        // die Balken unter der Decke, daran die Laternen
        BlockState beam = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = -7; x <= 7; x++) {
            set(level, h, x, 6, -4, beam);
            set(level, h, x, 6, 4, beam);
        }
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int[] l : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            set(level, h, l[0], 5, l[1], lantern);
        }
        // der Läufer zur Nordwand
        BlockState carpet = Blocks.CARPET.pick(DyeColor.RED).defaultBlockState();
        for (int x = -1; x <= 1; x++) {
            for (int z = -7; z <= 7; z++) {
                set(level, h, x, 0, z, carpet);
            }
        }
        study(level, h);
        vault(level, h);
        archive(level, h);
        westWall(level, h);
        northWall(level, h);
        eastWall(level, h);
        // zwei Rüstungen unter zwei Bannern an der Nordwand
        for (int x : new int[] {-5, 5}) {
            set(level, h, x, 4, -7, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH));
            ArmorStand stand = new ArmorStand(level, h.getX() + x + 0.5, h.getY(), h.getZ() - 6.5);
            stand.setYRot(0.0f);
            stand.setYBodyRot(0.0f);
            stand.setYHeadRot(0.0f);
            stand.setNoBasePlate(true);
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            level.addFreshEntity(stand);
        }
    }

    /** Die Bücherwand im Westen: Regale zwischen zwei Pfosten unter einem Sturz, in der Mitte das Drehregal, links und rechts Kerzenleuchter. */
    private static void westWall(ServerLevel level, BlockPos h) {
        BlockState post = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
        for (int y = 0; y <= 4; y++) {
            set(level, h, -8, y, -2, post);
            set(level, h, -8, y, 6, post);
        }
        for (int z = -1; z <= 5; z++) {
            set(level, h, -8, 4, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            for (int y = 0; y <= 3; y++) {
                set(level, h, -8, y, z, shelf(-8, y, z, Direction.EAST));
            }
        }
        BlockState shelf = Secrets.SECRET_SHELF.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false);
        set(level, h, -8, 0, 2, shelf.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(level, h, -8, 1, 2, shelf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState candle = Secrets.CANDLE_SCONCE.get().defaultBlockState().setValue(SconceBlock.FACING, Direction.EAST);
        set(level, h, -7, 2, 0, candle);
        set(level, h, -7, 2, 4, candle);
    }

    /** Das Mauerwerk im Norden: die Geheimtür (drei mal drei Steine, bemoost wie die Mauer ringsum), links und rechts Fackelhalter. */
    private static void northWall(ServerLevel level, BlockPos h) {
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 2; y++) {
                set(level, h, x, y, -8, secret(x, y, -8));
            }
        }
        BlockState torch = Secrets.TORCH_SCONCE.get().defaultBlockState().setValue(SconceBlock.FACING, Direction.SOUTH);
        set(level, h, -3, 2, -7, torch);
        set(level, h, 3, 2, -7, torch);
    }

    /** Die Ostwand: fünf Stufensteine schräg hinauf, über dem obersten die Tür ins Archiv; ein schmales Regal mit dem lockeren Buch. */
    private static void eastWall(ServerLevel level, BlockPos h) {
        BlockState step = Secrets.STEP_STONE.get().defaultBlockState().setValue(StepStoneBlock.FACING, Direction.WEST);
        for (int i = 0; i < 5; i++) {
            set(level, h, 8, i, 5 - i, step);
        }
        set(level, h, 8, 5, 1, secret(8, 5, 1));
        set(level, h, 8, 6, 1, secret(8, 6, 1));
        for (int y = 0; y <= 2; y++) {
            set(level, h, 8, y, 6, shelf(8, y, 6, Direction.WEST));
            set(level, h, 8, y, 7, shelf(8, y, 7, Direction.WEST));
        }
        set(level, h, 8, 1, 7, Secrets.LOOSE_BOOK.get().defaultBlockState().setValue(LooseBookBlock.FACING, Direction.WEST));
        set(level, h, 8, 3, 6, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        set(level, h, 8, 3, 7, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
    }

    /** Die Stube hinter dem Drehregal: Regale an den Seiten, gegenüber ein Lesepult unter einem Banner, eine Truhe, ein Fass mit Kerzen. */
    private static void study(ServerLevel level, BlockPos h) {
        fillWall(level, h, -14, -2, -3, -9, 4, 7);
        fill(level, h, -12, 0, -1, -9, 3, 5, Blocks.AIR.defaultBlockState());
        fill(level, h, -12, -1, -1, -9, -1, 5, Blocks.SPRUCE_PLANKS.defaultBlockState());
        fill(level, h, -12, 4, -1, -9, 4, 5, Blocks.SPRUCE_PLANKS.defaultBlockState());
        for (int x = -12; x <= -9; x++) {
            for (int y = 0; y <= 3; y++) {
                set(level, h, x, y, -2, shelf(x, y, -2, Direction.SOUTH));
                set(level, h, x, y, 6, shelf(x, y, 6, Direction.NORTH));
            }
        }
        set(level, h, -12, 0, 2, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.EAST).setValue(LecternBlock.HAS_BOOK,
                true));
        set(level, h, -12, 2, 2, Blocks.WALL_BANNER.pick(DyeColor.BLUE).defaultBlockState().setValue(WallBannerBlock.FACING, Direction.EAST));
        set(level, h, -12, 0, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
        set(level, h, -12, 0, 4, Blocks.BARREL.defaultBlockState());
        set(level, h, -12, 1, 4, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        set(level, h, -10, 3, 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** Hinter der Geheimtür: ein Gang (drei breit) und die Schatzkammer mit Truhe, Gold und Kerzen. */
    private static void vault(ServerLevel level, BlockPos h) {
        fillWall(level, h, -4, -2, -17, 4, 4, -9);
        fill(level, h, -1, 0, -12, 1, 2, -9, Blocks.AIR.defaultBlockState());
        fill(level, h, -3, 0, -16, 3, 3, -13, Blocks.AIR.defaultBlockState());
        set(level, h, 0, 0, -16, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        for (int x : new int[] {-1, 1}) {
            set(level, h, x, 0, -16, Blocks.GOLD_BLOCK.defaultBlockState());
            set(level, h, x, 1, -16, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        }
        set(level, h, -3, 0, -16, Blocks.BARREL.defaultBlockState());
        set(level, h, 3, 0, -16, Blocks.BARREL.defaultBlockState());
        set(level, h, -3, 0, -15, Blocks.RAW_GOLD_BLOCK.defaultBlockState());
        set(level, h, 0, 3, -14, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(level, h, 0, 2, -11, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** Oben hinter der Tür in der Ostwand: ein Archiv – Regale, eine Truhe, eine Laterne. */
    private static void archive(ServerLevel level, BlockPos h) {
        fillWall(level, h, 9, 3, -3, 14, 8, 5);
        fill(level, h, 9, 5, -1, 12, 6, 3, Blocks.AIR.defaultBlockState());
        for (int z = -1; z <= 3; z++) {
            for (int y = 5; y <= 6; y++) {
                if (!(z == 1 && y == 5)) {
                    set(level, h, 12, y, z, shelf(12, y, z, Direction.WEST));
                }
            }
        }
        set(level, h, 12, 5, 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        set(level, h, 10, 6, 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** Mauerwerk: Steinziegel, manche bemoost, manche rissig (immer gleich für dieselbe Stelle). */
    private static BlockState wall(int x, int y, int z) {
        int r = roll(x, y, z, 100);
        return r < 16 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : r < 26 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                : Blocks.STONE_BRICKS.defaultBlockState();
    }

    /** Ein Geheimstein, wie die Mauer an dieser Stelle aussähe. */
    private static BlockState secret(int x, int y, int z) {
        return wall(x, y, z).is(Blocks.MOSSY_STONE_BRICKS) ? Secrets.SECRET_MOSSY_STONE_BRICKS.get().defaultBlockState()
                : Secrets.SECRET_STONE_BRICKS.get().defaultBlockState();
    }

    /** Ein Regal: meist ein gewöhnliches, manchmal ein gemeißeltes mit ein paar Büchern. */
    private static BlockState shelf(int x, int y, int z, Direction front) {
        if (roll(x, y, z, 5) != 0) {
            return Blocks.BOOKSHELF.defaultBlockState();
        }
        BlockState state = Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(ChiseledBookShelfBlock.FACING, front);
        for (int i = 0; i < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); i++) {
            state = state.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(i), roll(x + 31 * i, y, z, 3) != 0);
        }
        return state;
    }

    private static int roll(int x, int y, int z, int bound) {
        int hash = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        hash = (hash ^ hash >>> 13) * 0x5bd1e995;
        return Math.floorMod(hash ^ hash >>> 15, bound);
    }

    // =====================================================================================
    // Alchemistenturm und Raubritterburg
    // =====================================================================================

    private static void tower(ServerLevel level) {
        force(level, TOWER, 32);
        Wonders.Wonder wonder = Wonders.all().stream().filter(w -> w.kind() == SiteKind.ALCHEMIST_TOWER).findFirst().orElseThrow();
        WonderGround.build(level, wonder, TOWER);
        clearMobs(level, TOWER);
    }

    private static void castle(ServerLevel level) {
        force(level, CASTLE, 36);
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        fill(level, CASTLE, -32, -6, -32, 32, -3, 32, dirt);
        fill(level, CASTLE, -32, -2, -32, 32, -2, 32, grass);
        fill(level, CASTLE, -32, -1, -32, 32, 32, 32, Blocks.AIR.defaultBlockState());
        SitePiece piece = SiteSamples.robberCastle(CASTLE);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(5),
                piece.getBoundingBox(), ChunkPos.containing(piece.origin()), piece.origin());
        clearMobs(level, CASTLE);
    }

    /** Ohne Bewohner (die Hexe im Turm, die Besatzung der Burg): Sie liefen nur durchs Bild. */
    private static void clearMobs(ServerLevel level, BlockPos at) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(48))) {
            mob.discard();
        }
    }

    /** Hält die Chunks ringsum geladen und tickend (die Stufen folgen geplanten Ticks). */
    private static void force(ServerLevel level, BlockPos at, int r) {
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) {
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
    }

    // =====================================================================================
    // Bauen und Kamera
    // =====================================================================================

    private static void set(ServerLevel level, BlockPos h, int x, int y, int z, BlockState state) {
        level.setBlock(h.offset(x, y, z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void fill(ServerLevel level, BlockPos h, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(level, h, x, y, z, state);
                }
            }
        }
    }

    /** Ein Block Mauerwerk (für die Räume hinter den Wänden, die danach ausgehöhlt werden). */
    private static void fillWall(ServerLevel level, BlockPos h, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(level, h, x, y, z, wall(x, y, z));
                }
            }
        }
    }

    private static Vec3 local(BlockPos base, double x, double y, double z) {
        return new Vec3(base.getX() + x + 0.5, base.getY() + y, base.getZ() + z + 0.5);
    }

    /** Kamera (Augenhöhe) am Punkt (dx, dy, dz) von {@code base}, Blick auf (tx, ty, tz). */
    private static Step at(BlockPos base, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            Vec3 eye = local(base, dx, dy, dz);
            Vec3 look = local(base, tx, ty, tz).subtract(eye);
            float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
            float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw,
                    pitch));
        });
    }

    /** Der Spieler (Füße) am Punkt von {@code base} mit Blickrichtung. */
    private static Step tp(BlockPos base, double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            Vec3 p = local(base, x, y, z);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.x, p.y, p.z, yaw, pitch));
        });
    }

    /** Dreht den Körper gegen den Blick (für die Ansicht von vorn). */
    private static Step body(float offset) {
        return Step.once(minecraft -> {
            float yaw = minecraft.player.getYRot() + offset;
            minecraft.player.setYBodyRot(yaw);
            minecraft.player.yBodyRotO = yaw;
        });
    }
}
