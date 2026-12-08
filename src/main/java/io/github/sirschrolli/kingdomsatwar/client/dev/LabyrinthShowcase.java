package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MinotaurEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.LabyrinthWard;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code labyrinth_boss}, seit 3.1.1, seit 3.2.1 das große Heckenlabyrinth): das Labyrinth und Asterion, der Minotaurus
 * – in der flachen Testwelt auf einer Wiese mit Eichen und Birken, an einem klaren Morgen. Das Labyrinth aus der Luft und von oben,
 * das Tor mit dem gehörnten Schädel und den zwei Löwen, ein langer Gang, ein Heckenbogen, ein Platz mit seiner Statue, eine Sackgasse;
 * die Arena mit dem schlafenden Asterion, sein Erwachen und die Bossleiste; seine Künste gegen einen (zähen) Ritter: der Stiersturm
 * durch den langen Gang (die rote Spur, der Lauf, der Aufprall an der Mauer), der Labryswirbel, der Hufschlag und – in Rage – das
 * Gebrüll; die Labrys in der Hand (dritte Person vorn und hinten, erste Person); zuletzt der Bann: die Spitzhacke an der Mauer und
 * die Elytren über dem Labyrinth.
 */
final class LabyrinthShowcase {
    private static final String STAGE_TAG = "kaw_labyrinth_stage";
    private static final int OX = 0;
    private static final int OZ = 1300;
    /** Das Beispiel-Labyrinth: der erste Samen ab 0x1AB7 mit einem langen Gang (Nord–Süd, im Süden eine Mauer) für den Stiersturm. */
    private static final long SEED;
    /** Der lange Gang: Mitte x, Nordende und Südende (Mitten der Zellen; hinter dem Südende eine Mauer). */
    private static final int HALL_X;
    private static final int HALL_NORTH;
    private static final int HALL_SOUTH;
    /** Wo Asterion zum Stiersturm ansetzt (bis zur Mauer im Süden höchstens zwanzig Blöcke). */
    private static final double BULL_Z;

    static {
        long seed = 0x1AB7L;
        int[] hall = SiteSamples.labyrinthHall(seed);
        for (int k = 0; k < 400 && hall[3] < 8; k++) {
            seed++;
            hall = SiteSamples.labyrinthHall(seed);
        }
        SEED = seed;
        HALL_X = hall[0];
        HALL_NORTH = hall[1];
        HALL_SOUTH = hall[2];
        BULL_Z = Math.max(HALL_NORTH, HALL_SOUTH - 20);
    }

    private LabyrinthShowcase() {}

    private static final class Stage {
        BlockPos origin;
        int bull = -1;
        int knight = -1;
        /** Wo Asterion für die nächste Kunst steht und wohin er blickt (gesetzt von {@link #arrange}). */
        Vec3 spot;
        float yaw;
        /** Eine Truhe in einer Sackgasse (eigene Koordinaten) und wohin sie schaut (zum Ausgang der Sackgasse). */
        BlockPos chest;
        Direction chestFacing = Direction.NORTH;
        /** Ein Heckenbogen über einem Gang (eigene Koordinaten, Mitte des Bogens) und ob der Gang von Nord nach Süd führt. */
        BlockPos arch;
        boolean archNorthSouth;
        /** Ein Stück Mauer am langen Gang (eigene Koordinaten, Steinlage) – dort setzt die Spitzhacke an. */
        BlockPos wall;
        boolean ready;
    }

    static void boss(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_wardens false", "difficulty normal",
                "gamerule advance_time false", "time set 1800", "weather clear", "gamemode spectator", "gamerule max_block_modifications 4000000"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> build(level, stage)));
        steps.add(Step.until(() -> stage.ready, 6000));

        int half = SiteSamples.LABYRINTH_HALF;
        // aus der Luft (von Südosten) und von oben
        steps.add(at(stage, 30.0, 46.0, half + 22.0, 0.0, 0.0, 2.0));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("labyrinth_luft"));
        steps.add(at(stage, 0.0, 66.0, 0.05, 0.0, 0.0, 0.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("labyrinth_oben"));
        // das Tor im Süden: zwei hohe Pfosten mit Laternen, darüber der gehörnte Schädel, davor zwei steinerne Löwen
        steps.add(at(stage, 4.2, 2.4, half + 10.5, 0.0, 3.2, half));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("labyrinth_tor"));
        // der lange Gang, in Augenhöhe
        steps.add(at(stage, HALL_X, 1.62, HALL_NORTH - 0.2, HALL_X, 1.0, HALL_SOUTH));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("labyrinth_gang"));
        // ein Heckenbogen über einem Gang
        steps.add(Step.once(minecraft -> {
            if (stage.arch == null) {
                return;
            }
            Vec3 a = new Vec3(stage.arch.getX(), 0.0, stage.arch.getZ());
            Vec3 eye = stage.archNorthSouth ? a.add(0.6, 1.62, 3.4) : a.add(3.4, 1.62, 0.6);
            look(minecraft, stage, eye, a.add(0.0, 2.2, 0.0));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("labyrinth_bogen"));
        // ein Platz mit seiner Statue (der dem Tor am nächsten)
        BlockPos plaza = SiteSamples.labyrinthPlazas(SEED).stream().max(java.util.Comparator.comparingInt(BlockPos::getZ)).orElse(BlockPos.ZERO);
        steps.add(at(stage, plaza.getX() + 2.9, 1.9, plaza.getZ() + 2.6, plaza.getX(), 1.6, plaza.getZ()));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("labyrinth_platz"));
        // eine Sackgasse: was die Verirrten zurückließen
        steps.add(Step.once(minecraft -> {
            if (stage.chest == null) {
                return;
            }
            Direction out = stage.chestFacing;
            Direction side = out.getClockWise();
            Vec3 c = new Vec3(stage.chest.getX(), stage.chest.getY(), stage.chest.getZ());
            Vec3 eye = c.add(out.getStepX() * 4.2 + side.getStepX() * 0.9, 2.1, out.getStepZ() * 4.2 + side.getStepZ() * 0.9);
            look(minecraft, stage, eye, c.add(0.0, 0.5, 0.0));
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("labyrinth_sackgasse"));
        // die Arena: Asterion schläft auf seinem Lager, dahinter der Hort
        steps.add(at(stage, 5.5, 9.5, -15.0, 0.0, 0.5, 4.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("labyrinth_arena"));
        steps.add(at(stage, 0.9, 2.1, 0.3, 0.2, 1.3, 5.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("minotaurus_schlaf"));
        // er erwacht (der Ritter wartet schon), die Bossleiste
        steps.add(Step.server(level -> {
            SoldierEntity knight = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
            if (knight == null) {
                return;
            }
            knight.equip();
            Vec3 k = local(stage, HALL_X, 0.0, BULL_Z + 8.0);
            knight.snapTo(k.x, k.y, k.z, 180.0f, 0.0f);
            knight.setNoAi(true);
            knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4000.0);
            knight.setHealth(4000.0f);
            knight.setPersistenceRequired();
            knight.addTag(STAGE_TAG);
            level.addFreshEntity(knight);
            stage.knight = knight.getId();
            if (level.getEntity(stage.bull) instanceof MinotaurEntity bull) {
                bull.miniBoss().wake(level, null);
                bull.miniBoss().hold(100000);
            }
        }));
        // er schaut zum Betrachter (sonst sieht er sich gerade irgendwo anders um)
        steps.add(at(stage, 1.5, 2.4, 0.3, 0.0, 2.0, 5.0));
        steps.add(Step.waitTicks(20));
        steps.add(gaze(stage, new Vec3(1.5, 2.4, 0.3)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("minotaurus_erwacht"));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("minotaurus_bossleiste"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));

        // Jedes Bild einer Kunst bekommt seinen eigenen Angriff (ein Bild zu speichern dauert, und die Welt läuft weiter):
        // der Stiersturm durch den langen Gang – die rote Spur, der Lauf auf den Ritter zu, der Aufprall an der Südmauer (dafür
        // wartet der Ritter jenseits der Mauer: er rennt geradewegs hinein)
        // (für die Kamera: die Heckenbögen über dem langen Gang fort, sonst sähe man von oben nur Laub)
        steps.add(Step.server(level -> {
            int top = SiteSamples.LABYRINTH_TOP;
            for (int z = HALL_NORTH - 2; z <= HALL_SOUTH + 2; z++) {
                for (int x = HALL_X - 1; x <= HALL_X + 1; x++) {
                    for (int y = top - 2; y < top; y++) {
                        BlockPos p = BlockPos.containing(local(stage, x, y, z));
                        if (level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                                && level.getBlockState(BlockPos.containing(local(stage, x, 2, z))).isAir()) {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }));
        special(steps, stage, "charge", HALL_X, BULL_Z, 0.0f, HALL_X - 0.2, BULL_Z + 8.5, false,
                new double[] {HALL_X + 0.3, 8.5, BULL_Z - 4.5, HALL_X, 0.3, BULL_Z + 7.5}, 14, "minotaurus_sturm_spur");
        special(steps, stage, "charge", HALL_X, BULL_Z, 0.0f, HALL_X - 0.3, BULL_Z + 10.5, false,
                new double[] {HALL_X + 0.2, 3.4, BULL_Z + 15.5, HALL_X - 0.2, 1.6, BULL_Z + 3.0}, 26, "minotaurus_sturm");
        special(steps, stage, "charge", HALL_X, BULL_Z, 0.0f, HALL_X, HALL_SOUTH + 3.5, false,
                new double[] {HALL_X - 0.9, 2.4, HALL_SOUTH - 4.5, HALL_X + 0.3, 1.8, HALL_SOUTH + 0.7}, 60, "minotaurus_betaeubt");
        // in der Arena: Labryswirbel (ausholen, wirbeln), Hufschlag (Warnkreis, Bebenring), Gebrüll in Rage
        special(steps, stage, "whirl", 0.0, -0.5, 180.0f, 0.0, -3.5, false,
                new double[] {-3.0, 3.4, -5.0, 0.0, 1.8, -0.5}, 2, "minotaurus_wirbel_ausholen");
        special(steps, stage, "whirl", 0.0, -0.5, 180.0f, 0.0, -3.5, false,
                new double[] {-3.0, 3.4, -5.0, 0.0, 1.5, -0.5}, 20, "minotaurus_wirbel");
        special(steps, stage, "stomp", 0.0, -0.5, 180.0f, 1.5, -3.8, false,
                new double[] {5.5, 8.5, 6.5, 0.0, 0.0, -1.0}, 12, "minotaurus_hufschlag_kreis");
        special(steps, stage, "stomp", 0.0, -0.5, 180.0f, 1.5, -3.8, false,
                new double[] {5.5, 8.5, 6.5, 0.0, 0.0, -1.0}, 13, "minotaurus_hufschlag");
        special(steps, stage, "roar", 0.0, 0.0, 180.0f, 0.0, -4.5, true,
                new double[] {3.4, 2.3, -1.2, 0.0, 2.4, 0.3}, 4, "minotaurus_gebruell");

        // zur Kontrolle: das Modell im Stehen von der Seite und von hinten (ohne Ritter, er wacht und ruht)
        steps.add(Step.server(level -> {
            if (level.getEntity(stage.knight) instanceof Entity knight) {
                knight.discard();
            }
            if (level.getEntity(stage.bull) instanceof MinotaurEntity bull) {
                bull.miniBoss().rest(level);
                Vec3 p = local(stage, 0.0, 0.0, 0.0);
                bull.teleportTo(p.x, p.y, p.z);
                turn(bull, 270.0f);
                bull.miniBoss().wake(level, null);
                bull.miniBoss().hold(100000);
                bull.setNoAi(true);
            }
        }));
        steps.add(at(stage, 0.0, 2.0, -5.2, 0.0, 1.6, 0.0));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("minotaurus_seite"));
        steps.add(at(stage, -4.6, 2.6, -0.6, 0.0, 1.6, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("minotaurus_hinten"));
        steps.add(at(stage, 4.6, 2.4, -0.4, 0.0, 1.7, 0.0));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("minotaurus_vorn"));

        // die Labrys in der Hand: dritte Person (vorn, hinten), erste Person – vor dem Tor
        steps.add(Step.server(level -> {
            if (level.getEntity(stage.bull) instanceof Entity bull) {
                bull.discard();
            }
            for (Entity e : level.getEntitiesOfClass(ItemEntity.class, area(stage))) {
                e.discard();
            }
        }));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Adventures.LABRYS.get()));
            player.getInventory().setItem(1, new ItemStack(Adventures.MINOTAUR_SPAWN_EGG.get()));
            player.getInventory().setItem(2, new ItemStack(Items.BONE, 5));
            player.getInventory().setItem(3, new ItemStack(Items.STRING, 3));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(tp(stage, 0.0, 0.0, half + 6.0, 160.0f, 6.0f));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.options.fov().set(60);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(body(35.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("labrys_spieler_vorn"));
        steps.add(tp(stage, 0.0, 0.0, half + 6.0, 200.0f, 6.0f));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(10));
        steps.add(body(35.0f));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("labrys_spieler_hinten"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getAbilities().invulnerable = true;
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }));
        steps.add(tp(stage, 0.0, 0.0, half + 8.5, 180.0f, 4.0f));
        steps.add(Step.waitTicks(30));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("labrys_hand"));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(10));

        // der Bann (seit 3.2.1): die Spitzhacke an der Mauer des langen Gangs – die Mauer weicht nicht
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getInventory().setItem(0, new ItemStack(Items.IRON_PICKAXE));
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(Step.once(minecraft -> {
            if (stage.wall != null) {
                Vec3 w = new Vec3(stage.wall.getX(), 0.0, stage.wall.getZ());
                look(minecraft, stage, new Vec3(stage.wall.getX() + 2.6, 1.62, stage.wall.getZ() + 0.3), w.add(0.0, 1.2, 0.0));
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            if (stage.wall != null) {
                BlockPos wall = BlockPos.containing(local(stage, stage.wall.getX(), 1.0, stage.wall.getZ()));
                player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                player.gameMode.destroyBlock(wall);
            }
        }));
        steps.add(Step.waitTicks(4));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("labyrinth_bann_hacke"));
        steps.add(Step.hud(false));
        // die Elytren über dem Labyrinth: von Süden heran – über dem Rasen falten sich die Schwingen, er sinkt sanft
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getInventory().setItem(0, ItemStack.EMPTY);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            Vec3 p = local(stage, 0.0, 30.0, half + 34.0);
            player.teleportTo(level, p.x, p.y, p.z, java.util.Set.of(), 180.0f, 28.0f, true);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.startFallFlying();
            player.setDeltaMovement(new Vec3(0.0, -0.1, -1.3));
            player.needsSync = true;
        }));
        steps.add(Step.once(minecraft -> minecraft.player.setDeltaMovement(new Vec3(0.0, -0.1, -1.3))));
        steps.add(Step.waitTicks(24));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("labyrinth_bann_fluegel"));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> LabyrinthWard.forgetManual()));
        steps.add(Step.waitTicks(10));
        steps.add(Step.quit());
    }

    /**
     * Baut eine Lichtung im Wald (Gras statt des Bodens der flachen Testwelt, Biom Wald für saftiges Grün), darauf das Labyrinth;
     * ringsum vereinzelt, weiter draußen dicht Eichen und Birken (nicht auf dem Weg zum Tor im Süden), Gras und Blumen; sucht Asterion
     * und eine Truhe in einer Sackgasse.
     */
    private static void build(ServerLevel level, Stage stage) {
        long started = System.currentTimeMillis();
        stage.origin = new BlockPos(OX, Showcase.ground, OZ);
        BlockPos o = stage.origin;
        int r = 124;
        for (int cx = (o.getX() - r) >> 4; cx <= (o.getX() + r) >> 4; cx++) {
            for (int cz = (o.getZ() - r) >> 4; cz <= (o.getZ() + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                level.setBlock(p.set(o.getX() + x, o.getY() - 1, o.getZ() + z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                level.setBlock(p.set(o.getX() + x, o.getY() - 2, o.getZ() + z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
                level.setBlock(p.set(o.getX() + x, o.getY() - 3, o.getZ() + z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | 16);
            }
        }
        var biome = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getOrThrow(net.minecraft.world.level.biome.Biomes.FOREST);
        var filled = net.minecraft.server.commands.FillBiomeCommand.fill(level, o.offset(-r, -8, -r), o.offset(r, 40, r), biome);
        SitePiece piece = SiteSamples.labyrinth(o, SEED);
        int half = SiteSamples.LABYRINTH_HALF;
        BoundingBox all = new BoundingBox(o.getX() - half - 21, o.getY() - 26, o.getZ() - half - 21, o.getX() + half + 21, o.getY() + 15,
                o.getZ() + half + 21);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), all, ChunkPos.containing(o), o);
        // der Bann gilt auch hier (die Testwelt kennt das Labyrinth nicht als Bauwerk)
        LabyrinthWard.forgetManual();
        LabyrinthWard.manual(piece);
        // Eichen und Birken: auf der Lichtung vereinzelt, ab 50 Blöcken dichter Wald (nicht auf dem Weg zum Tor)
        var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FEATURE);
        var random = net.minecraft.util.RandomSource.create(3111L);
        int trees = 0;
        for (int gx = -r + 4; gx <= r - 4; gx += 6) {
            for (int gz = -r + 4; gz <= r - 4; gz += 6) {
                int x = gx + random.nextInt(5) - 2;
                int z = gz + random.nextInt(5) - 2;
                double d = Math.sqrt(x * x + z * z);
                boolean path = Math.abs(x) < 9 && z > half;
                if (d < half + 24.0 || d > r - 4 || path || d < half + 38.0 && random.nextInt(5) != 0) {
                    continue;
                }
                int roll = random.nextInt(20);
                var tree = roll < 3 ? net.minecraft.data.worldgen.features.TreeFeatures.FANCY_OAK
                        : roll < 8 ? net.minecraft.data.worldgen.features.TreeFeatures.BIRCH : net.minecraft.data.worldgen.features.TreeFeatures.OAK;
                if (features.getOrThrow(tree).value().place(level, level.getChunkSource().getGenerator(), random, o.offset(x, 0, z))) {
                    trees++;
                }
            }
        }
        // Gras und Blumen auf der Lichtung
        BlockState[] flowers = {Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(),
                Blocks.CORNFLOWER.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};
        for (int k = 0; k < 5000; k++) {
            int x = random.nextInt(2 * r - 4) - r + 2;
            int z = random.nextInt(2 * r - 4) - r + 2;
            if (Math.abs(x) <= half + 1 && Math.abs(z) <= half + 1 || Math.abs(x) <= 5 && z > half && z < half + 6 || x * x + z * z > 96 * 96) {
                continue;
            }
            BlockPos at = o.offset(x, 0, z);
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            int roll = random.nextInt(10);
            BlockState plant = roll < 6 ? Blocks.SHORT_GRASS.defaultBlockState() : roll < 7 ? Blocks.FERN.defaultBlockState()
                    : flowers[random.nextInt(flowers.length)];
            level.setBlock(at, plant, Block.UPDATE_CLIENTS);
        }
        // Asterion und eine Truhe in einer Sackgasse (die nächste am Tor)
        for (MinotaurEntity bull : level.getEntitiesOfClass(MinotaurEntity.class, area(stage))) {
            stage.bull = bull.getId();
        }
        double best = Double.MAX_VALUE;
        for (int x = -half + 1; x < half; x++) {
            for (int z = -half + 1; z < half; z++) {
                int arena = SiteSamples.LABYRINTH_ARENA;
                if (Math.abs(x) <= arena && Math.abs(z) <= arena) {
                    continue;
                }
                BlockState state = level.getBlockState(o.offset(x, 0, z));
                double d = x * x + (z - half) * (z - half);
                if (state.getBlock() instanceof ChestBlock && d < best) {
                    best = d;
                    stage.chest = new BlockPos(x, 0, z);
                    stage.chestFacing = state.getValue(ChestBlock.FACING);
                }
            }
        }
        // der lange Gang: frei vom einen Ende zum anderen? Und ein Stück Mauer an seiner Westseite (möglichst in der Mitte)
        int blocked = 0;
        double bestWall = Double.MAX_VALUE;
        for (int z = HALL_NORTH; z <= HALL_SOUTH; z++) {
            if (!level.getBlockState(o.offset(HALL_X, 1, z)).isAir()) {
                blocked++;
            }
            BlockState side = level.getBlockState(o.offset(HALL_X - 2, 1, z));
            double d = Math.abs(z - (HALL_NORTH + HALL_SOUTH) / 2.0);
            if (Math.floorMod(z + half, 4) == 2 && (side.is(Blocks.STONE_BRICKS) || side.is(Blocks.MOSSY_STONE_BRICKS)
                    || side.is(Blocks.CRACKED_STONE_BRICKS)) && d < bestWall) {
                bestWall = d;
                stage.wall = new BlockPos(HALL_X - 2, 0, z);
            }
        }
        // ein Heckenbogen: Hecke über einem Gang, darunter drei Blöcke frei – der dem Tor nächste
        int top = SiteSamples.LABYRINTH_TOP;
        double bestArch = Double.MAX_VALUE;
        for (int x = -half + 1; x < half; x++) {
            for (int z = -half + 1; z < half; z++) {
                boolean onX = Math.floorMod(x + half, 4) == 0;
                boolean onZ = Math.floorMod(z + half, 4) == 0;
                if (onX == onZ || onX && Math.floorMod(z + half, 4) != 2 || onZ && Math.floorMod(x + half, 4) != 2) {
                    continue;
                }
                BlockPos at = o.offset(x, 0, z);
                if (level.getBlockState(at.above(top - 2)).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                        && level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir() && level.getBlockState(at.above(2)).isAir()) {
                    double d = x * x + (z - half) * (z - half);
                    if (d < bestArch) {
                        bestArch = d;
                        stage.arch = new BlockPos(x, 0, z);
                        stage.archNorthSouth = onZ;
                    }
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Labyrinth (Samen {}) bei {}: Minotaurus {}, Truhe {} ({}), Gang x={} z={}…{} versperrt an {} Stellen,"
                + " Mauer {}, Bogen {} ({}), {} Bäume, Biom {}, {} ms", Long.toHexString(SEED), o, stage.bull, stage.chest, stage.chestFacing, HALL_X,
                HALL_NORTH, HALL_SOUTH, blocked, stage.wall, stage.arch, stage.archNorthSouth ? "Nord–Süd" : "Ost–West", trees,
                filled.left().map(String::valueOf).orElse("Fehler"), System.currentTimeMillis() - started);
        stage.ready = true;
    }

    private static AABB area(Stage stage) {
        return new AABB(stage.origin).inflate(60, 20, 60);
    }

    /**
     * Ein Bild einer Kunst: Asterion (bei {@code bx, bz}, Blick {@code yaw}) und der Ritter ({@code kx, kz}) an ihre Plätze, die
     * Kamera ({@code cam}: Auge x, y, z und Blickpunkt x, y, z), die Kunst, nach {@code wait} Ticks das Bild – dann schläft er
     * wieder ein.
     */
    private static void special(Deque<Step> steps, Stage stage, String special, double bx, double bz, float yaw, double kx, double kz,
            boolean enraged, double[] cam, int wait, String name) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(arrange(stage, bx, bz, yaw, kx, kz, enraged));
        steps.add(at(stage, cam[0], cam[1], cam[2], cam[3], cam[4], cam[5]));
        steps.add(Step.waitTicks(12));
        steps.add(attack(stage, special));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.screenshot(name));
        steps.add(calm(stage));
        steps.add(Step.waitTicks(12));
    }

    /** Asterion hält still und schaut zum Punkt (eigene Koordinaten des Labyrinths), etwa zur Kamera. */
    private static Step gaze(Stage stage, Vec3 to) {
        return Step.server(level -> {
            if (level.getEntity(stage.bull) instanceof MinotaurEntity bull) {
                Vec3 target = local(stage, to.x, to.y, to.z);
                Vec3 d = target.subtract(bull.getEyePosition());
                float yaw = (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
                bull.setNoAi(true);
                bull.setYHeadRot(yaw);
                bull.setXRot(pitch);
            }
        });
    }

    /**
     * Stellt Asterion und den Ritter für eine Kunst auf (er bei {@code bx, bz} mit Blick {@code yaw}, der Ritter bei {@code kx, kz}
     * und ihm zugewandt): Er ruht dazu kurz (geheilt, nicht in Rage – der Angriff weckt ihn gleich wieder); {@code enraged}: in Rage.
     */
    private static Step arrange(Stage stage, double bx, double bz, float yaw, double kx, double kz, boolean enraged) {
        return Step.server(level -> {
            if (!(level.getEntity(stage.bull) instanceof MinotaurEntity bull) || !(level.getEntity(stage.knight) instanceof LivingEntity knight)) {
                return;
            }
            bull.setNoAi(false);
            bull.miniBoss().rest(level);
            Vec3 p = local(stage, bx, 0.0, bz);
            stage.spot = p;
            stage.yaw = yaw;
            bull.teleportTo(p.x, p.y, p.z);
            bull.setDeltaMovement(Vec3.ZERO);
            turn(bull, yaw);
            Vec3 k = local(stage, kx, 0.0, kz);
            knight.teleportTo(k.x, k.y, k.z);
            knight.setDeltaMovement(Vec3.ZERO);
            knight.setHealth(knight.getMaxHealth());
            float toward = (float) (Math.atan2(-(p.x - k.x), p.z - k.z) * 180.0 / Math.PI);
            knight.setYRot(toward);
            knight.setYBodyRot(toward);
            knight.setYHeadRot(toward);
            if (enraged) {
                bull.setEnraged(true);
                bull.setHealth(bull.getMaxHealth() * 0.35f);
            }
            // schon jetzt wach (der Rauch beim Erwachen steigt auf, bevor die Kunst beginnt), aber noch ohne eigene Künste
            bull.miniBoss().wake(level, null);
            bull.miniBoss().hold(100000);
            for (Entity e : level.getEntitiesOfClass(Entity.class, area(stage), e -> e instanceof ItemEntity
                    || e.getType() == ModEntities.SPELL_FX.get())) {
                e.discard();
            }
        });
    }

    /** Beginnt die Kunst gegen den Ritter – Asterion steht dazu noch einmal genau an seinem Platz. */
    private static Step attack(Stage stage, String special) {
        return Step.server(level -> {
            if (level.getEntity(stage.bull) instanceof MinotaurEntity bull && level.getEntity(stage.knight) instanceof LivingEntity knight) {
                Vec3 was = bull.position();
                if (stage.spot != null) {
                    bull.teleportTo(stage.spot.x, stage.spot.y, stage.spot.z);
                    bull.setDeltaMovement(Vec3.ZERO);
                    turn(bull, stage.yaw);
                }
                boolean started = bull.miniBoss().force(level, special, knight);
                KingdomsAtWar.LOGGER.info("[Showcase] Minotaurus: {} gestartet={} Rage={} (stand bei {}, jetzt {}, Ritter {})", special, started,
                        bull.isEnraged(), was, bull.position(), knight.position());
            }
        });
    }

    /** Nach einer Kunst: Er schläft wieder ein (sonst sucht er sich gleich selbst die nächste). */
    private static Step calm(Stage stage) {
        return Step.server(level -> {
            if (level.getEntity(stage.bull) instanceof MinotaurEntity bull) {
                bull.miniBoss().rest(level);
                bull.setDeltaMovement(Vec3.ZERO);
            }
        });
    }

    private static void turn(MinotaurEntity bull, float yaw) {
        bull.setYRot(yaw);
        bull.setYBodyRot(yaw);
        bull.setYHeadRot(yaw);
        bull.yRotO = yaw;
        bull.yBodyRotO = yaw;
        bull.yHeadRotO = yaw;
    }

    /** Ein Punkt des Labyrinths (Mitte der Arena bei 0, 0, 0; man steht auf y = 0; das Tor liegt bei +z) in Weltkoordinaten. */
    private static Vec3 local(Stage stage, double x, double y, double z) {
        return new Vec3(stage.origin.getX() + x + 0.5, stage.origin.getY() + y, stage.origin.getZ() + z + 0.5);
    }

    /** Dreht den Körper des Spielers gegen den Kopf (wie wenn er nur den Kopf wendet): Die Waffe in der Hand zeigt ihre Länge. */
    private static Step body(float offset) {
        return Step.once(minecraft -> {
            float yaw = minecraft.player.getYRot() + offset;
            minecraft.player.setYBodyRot(yaw);
            minecraft.player.yBodyRotO = yaw;
        });
    }

    /** Der Spieler selbst an den Punkt (x, y, z), mit Blick (Grad). */
    private static Step tp(Stage stage, double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            if (stage.origin == null) {
                return;
            }
            Vec3 p = local(stage, x, y, z);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", p.x, p.y, p.z, yaw, pitch));
        });
    }

    /** Kamera am Punkt (dx, dy, dz) des Labyrinths (Augenhöhe), Blick auf (tx, ty, tz). */
    private static Step at(Stage stage, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            if (stage.origin != null) {
                look(minecraft, stage, new Vec3(dx, dy, dz), new Vec3(tx, ty, tz));
            }
        });
    }

    private static void look(net.minecraft.client.Minecraft minecraft, Stage stage, Vec3 from, Vec3 to) {
        Vec3 eye = local(stage, from.x, from.y, from.z);
        Vec3 target = local(stage, to.x, to.y, to.z);
        Vec3 look = target.subtract(eye);
        float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
        minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch));
    }
}
