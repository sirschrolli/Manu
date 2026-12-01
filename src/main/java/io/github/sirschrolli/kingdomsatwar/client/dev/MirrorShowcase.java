package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorHall;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.Mirrors;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteSamples;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code spiegel}, seit 3.2.2): eine Lichtung im Wald, darauf der zerfallene Pavillon mit dem alten Spiegel, im
 * Abendlicht. Hindurch ins Spiegelreich: die schwebende Insel mit dem Saal von außen, die Vorhalle mit dem Rückspiegel (er zeigt die
 * Heimat), das erste Spiegelbild tritt mit dem Netheritschwert aus dem Glas – dem Spieler gegenüber, die Klinge in der anderen Hand –,
 * ein Schlag mit dem falschen Schwert prallt ab (mit dem Hinweis), das Spiegelbild mit dem Bogen zielt, zwei Spiegelbilder in der
 * Ostkammer, das Spiegeltor zerspringt, die Schatztruhe; zurück vor dem Spiegel hat er einen Sprung. Zuletzt die Spiegel in der Hand
 * (aus eigener Sicht und von vorn).
 */
final class MirrorShowcase {
    private static final int OX = 900;
    private static final int OZ = -900;
    private static final String REALM = "kingdomsatwar:mirror_realm";

    private MirrorShowcase() {}

    private static final class Stage {
        BlockPos site;
        BlockPos mirror;
        BlockPos hall;
        int index = -1;
        UUID stand;
        final List<UUID> images = new ArrayList<>();
        boolean ready;
        boolean inside;
        boolean home;
    }

    static void mirrors(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "difficulty normal", "gamerule advance_time false", "time set 11200",
                "weather clear", "gamemode spectator", "gamerule max_block_modifications 4000000"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + OX + " " + (Showcase.ground + 30) + " " + (OZ + 30) + " 180 30"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> build(level, stage)));
        steps.add(Step.until(() -> stage.ready, 8000));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        for (double[] d : new double[][] {{0, -60}, {60, 0}, {0, 60}, {-60, 0}, {0, -60}}) {
            steps.add(at(stage, 0, 16, 0, d[0], 0, d[1]));
            steps.add(Step.waitTicks(50));
        }

        // der Pavillon im Abendlicht, von schräg vorn
        steps.add(at(stage, 4.6, 2.9, 6.6, 0.0, 1.2, -1.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_pavillon"));
        // der Spiegel von nah: der goldene Rahmen, das Glas, die Kerzen auf den Stümpfen
        steps.add(at(stage, 0.9, 1.75, 2.7, 0.0, 1.05, -1.0));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_nah"));

        // hindurch
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> enter(level, stage)));
        steps.add(Step.until(() -> stage.inside, 600));
        steps.add(Step.waitTicks(40));
        steps.add(Step.command("gamemode spectator"));
        // das Spiegelreich: die Insel mit dem Saal, ringsum Splitter
        steps.add(realmAt(stage, 22.0, 14.0, 31.0, 0.0, -3.0, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_reich"));
        // die Vorhalle: Schachbrett, Spiegel in der Wand, der Rückspiegel zeigt die Heimat
        steps.add(realmAt(stage, -3.2, 2.4, 10.4, 0.5, 1.1, 18.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_vorhalle"));

        // die Spiegelbilder erwachen: im Westen das Netheritschwert, im Norden der Bogen, im Osten Eisen- und Goldschwert
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> awaken(level, stage)));
        steps.add(Step.waitTicks(20));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.server(level -> poseWest(level, stage)));
        steps.add(realmAt(stage, -14.2, 1.85, 2.9, -14.4, 1.15, -1.5));
        steps.add(Step.waitTicks(25));
        steps.add(Step.server(level -> shards(level, stage, -16.5, -1.5)));
        steps.add(Step.waitTicks(3));
        steps.add(Step.screenshot("spiegel_bild"));
        // das Spiegelbild von vorn: die Klinge in der linken Hand
        steps.add(realmAt(stage, -13.9, 1.75, -0.4, -16.5, 1.35, -1.5));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("spiegel_bild_vorn"));

        // ein Schlag mit dem falschen Schwert: aus eigener Sicht, mit dem Hinweis
        steps.add(Step.server(level -> stand(level, stage, false)));
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.once(minecraft -> {
            minecraft.player.getInventory().setSelectedSlot(3);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(realmTp(stage, -13.9, 0.0, -1.5, 90.0f, 8.0f));
        steps.add(Step.waitTicks(110));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.once(minecraft -> minecraft.player.swing(InteractionHand.MAIN_HAND,
                net.minecraft.world.item.component.SwingAnimation.DEFAULT, false)));
        steps.add(Step.server(level -> wrongBlade(level, stage)));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("spiegel_abprall"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.command("gamemode spectator"));

        // das Spiegelbild mit dem Bogen zielt
        steps.add(Step.server(level -> poseNorth(level, stage)));
        steps.add(realmAt(stage, 2.2, 1.65, -13.6, -1.5, 1.4, -16.3));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_bogen"));
        // die Ostkammer: zwei Spiegelbilder zugleich, über die Schulter des Spielers
        steps.add(Step.server(level -> poseEast(level, stage)));
        steps.add(realmAt(stage, 11.6, 2.2, -2.6, 14.4, 1.1, 0.8));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_ost"));

        // das Spiegeltor zerspringt
        steps.add(Step.server(level -> stand(level, stage, false)));
        steps.add(realmAt(stage, 8.6, 1.65, 0.5, 0.5, 1.25, 0.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> shatter(level, stage)));
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("spiegel_tor"));
        steps.add(Step.waitTicks(40));
        steps.add(realmAt(stage, 6.8, 2.1, 0.5, -0.5, 1.6, 0.5));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_schatzkammer"));

        // die Schatztruhe
        steps.add(Step.command("gamemode creative"));
        steps.add(realmTp(stage, 2.5, 0.0, 0.5, 90.0f, 30.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(8)));
        steps.add(Step.waitTicks(5));
        steps.add(Step.server(level -> openTreasure(level, stage)));
        steps.add(Step.until(() -> net.minecraft.client.Minecraft.getInstance().gui.screen()
                instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen, 100));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("spiegel_schatz"));
        steps.add(Step.once(minecraft -> {
            Showcase.parkMouse(minecraft);
            minecraft.player.closeContainer();
        }));
        steps.add(Step.waitTicks(10));

        // heim durch den Rückspiegel: hinter einem zerspringt der alte Spiegel
        steps.add(Step.server(level -> home(level, stage)));
        steps.add(Step.until(() -> stage.home, 400));
        steps.add(Step.waitTicks(20));
        steps.add(Step.command("gamemode spectator"));
        steps.add(at(stage, 0.9, 1.75, 2.7, 0.0, 1.05, -1.0));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("spiegel_sprung"));

        // die Spiegel in der Hand: von vorn und aus eigener Sicht
        steps.add(Step.command("gamemode creative"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Mirrors.ANCIENT_MIRROR.get()));
            player.getInventory().setItem(1, new ItemStack(Mirrors.RETURN_MIRROR.get()));
            player.getInventory().setItem(2, new ItemStack(Mirrors.MIRROR_SHARD.get(), 7));
            player.getInventory().setItem(3, new ItemStack(Mirrors.MIRROR_GLASS.get(), 16));
            player.getInventory().setItem(4, new ItemStack(Mirrors.MIRROR_IMAGE_SPAWN_EGG.get()));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Mirrors.MIRROR_SHARD.get(), 7));
        }));
        steps.add(Step.once(minecraft -> minecraft.player.getInventory().setSelectedSlot(0)));
        steps.add(tp(stage, 0.0, 0.0, 1.6, 0.0f, 6.0f));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            minecraft.options.fov().set(40);
        }));
        steps.add(Step.waitTicks(10));
        steps.add(body(35.0f));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("spiegel_hand_vorn"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            minecraft.options.fov().set(70);
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(tp(stage, 0.0, 0.0, 4.5, 180.0f, 6.0f));
        steps.add(Step.waitTicks(110));
        steps.add(Step.hud(true));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
        }));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("spiegel_hand"));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(10));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Eine Wiese mit Waldrand ringsum (Eichen und Birken ab dreizehn Blöcken), in der Mitte der Pavillon mit dem alten Spiegel. */
    private static void build(ServerLevel level, Stage stage) {
        long started = System.currentTimeMillis();
        int g = Showcase.ground;
        stage.site = new BlockPos(OX, g, OZ);
        int r = 64;
        for (int cx = (OX - r) >> 4; cx <= (OX + r) >> 4; cx++) {
            for (int cz = (OZ - r) >> 4; cz <= (OZ + r) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
            }
        }
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = OX - r; x <= OX + r; x++) {
            for (int z = OZ - r; z <= OZ + r; z++) {
                for (int dy = -4; dy <= 24; dy++) {
                    level.setBlock(pos.set(x, g + dy, z), dy < -1 ? dirt : dy == -1 ? grass : air, Block.UPDATE_CLIENTS | 16);
                }
            }
        }
        var biomes = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, stage.site.offset(-r, -20, -r), stage.site.offset(r, 40, r),
                biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.FOREST));
        // der Wald ringsum: Eichen, Birken, ab und zu eine große Eiche
        var features = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FEATURE);
        var random = net.minecraft.util.RandomSource.create(3122L);
        int trees = 0;
        for (int gx = -r + 4; gx <= r - 4; gx += 5) {
            for (int gz = -r + 4; gz <= r - 4; gz += 5) {
                int x = gx + random.nextInt(3) - 1;
                int z = gz + random.nextInt(3) - 1;
                double d = Math.sqrt(x * x + z * z);
                if (d < 13.0 || d < 17.0 && random.nextInt(3) > 0) {
                    continue;
                }
                int kind = random.nextInt(7);
                var tree = kind < 3 ? net.minecraft.data.worldgen.features.TreeFeatures.BIRCH
                        : kind < 6 ? net.minecraft.data.worldgen.features.TreeFeatures.OAK : net.minecraft.data.worldgen.features.TreeFeatures.FANCY_OAK;
                if (features.getOrThrow(tree).value().place(level, level.getChunkSource().getGenerator(), random, stage.site.offset(x, 0, z))) {
                    trees++;
                }
            }
        }
        SitePiece piece = SiteSamples.mirror(stage.site);
        BoundingBox all = BoundingBox.fromCorners(stage.site.offset(-16, -14, -16), stage.site.offset(16, 12, 16));
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), all,
                ChunkPos.containing(stage.site), stage.site);
        stage.mirror = SiteSamples.mirrorAt(stage.site);
        KingdomsAtWar.LOGGER.info("[Showcase] Spiegel bei {}: {} Bäume, {} ms", stage.mirror, trees, System.currentTimeMillis() - started);
        stage.ready = true;
    }

    /** Durch den Spiegel: der Saal entsteht, seine Chunks bleiben geladen. */
    private static void enter(ServerLevel level, Stage stage) {
        ServerPlayer player = player(level);
        MirrorWorlds.enter(player, level, stage.mirror);
        MirrorWorlds.Hall hall = MirrorWorlds.of(level.getServer()).byMirror(level.dimension(), stage.mirror);
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (hall == null || realm == null) {
            KingdomsAtWar.LOGGER.warn("[Showcase] kein Spiegelsaal");
            return;
        }
        stage.hall = hall.center();
        stage.index = hall.index();
        for (ChunkPos chunk : MirrorWorlds.chunks(hall)) {
            realm.setChunkForced(chunk.x(), chunk.z(), true);
        }
        stage.inside = true;
    }

    /**
     * Die Spiegelbilder aller drei Kammern erwachen (mit dem Inventar des Spielers: Netheritschwert, Bogen, Eisen- und Goldschwert,
     * Brot) und bleiben für die Bilder stehen.
     */
    private static void awaken(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        MirrorWorlds.Hall hall = MirrorWorlds.of(level.getServer()).byIndex(stage.index);
        if (realm == null || hall == null) {
            return;
        }
        ServerPlayer player = player(level);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
        player.getInventory().setItem(1, new ItemStack(Items.BOW));
        player.getInventory().setItem(2, new ItemStack(Items.IRON_SWORD));
        player.getInventory().setItem(3, new ItemStack(Items.GOLDEN_SWORD));
        player.getInventory().setItem(4, new ItemStack(Items.BREAD, 12));
        player.getInventory().setItem(5, new ItemStack(Items.ARROW, 32));
        player.getInventory().setSelectedSlot(0);
        for (MirrorHall.Room room : MirrorHall.CHAMBERS) {
            MirrorWorlds.awaken(realm, hall, room, player);
        }
        stage.images.clear();
        stage.images.addAll(hall.images());
        for (UUID id : stage.images) {
            if (realm.getEntity(id) instanceof MirrorImageEntity image) {
                image.setNoAi(true);
                image.setTarget(null);
                KingdomsAtWar.LOGGER.info("[Showcase] Spiegelbild mit {}", image.getMainHandItem());
            }
        }
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static MirrorImageEntity image(ServerLevel realm, Stage stage, net.minecraft.world.item.Item item) {
        for (UUID id : stage.images) {
            if (realm.getEntity(id) instanceof MirrorImageEntity image && image.getMainHandItem().is(item)) {
                return image;
            }
        }
        return null;
    }

    private static void place(Entity entity, Stage stage, double x, double z, float yaw) {
        entity.snapTo(stage.hall.getX() + x, stage.hall.getY(), stage.hall.getZ() + z, yaw, 0.0f);
        entity.setYHeadRot(yaw);
        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
            living.setYBodyRot(yaw);
            living.yBodyRotO = yaw;
            living.yHeadRotO = yaw;
        }
    }

    /** Der „Spieler“ (eine Puppe mit seiner Gestalt und dem Netheritschwert in der rechten Hand) – oder fort mit ihr. */
    private static void stand(ServerLevel level, Stage stage, boolean show) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (realm == null) {
            return;
        }
        if (stage.stand != null && realm.getEntity(stage.stand) instanceof Entity old) {
            old.discard();
            stage.stand = null;
        }
        if (!show) {
            return;
        }
        Mannequin stand = Mannequin.create(EntityTypes.MANNEQUIN, realm);
        if (stand == null) {
            return;
        }
        stand.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(player(level).getGameProfile()));
        stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        stand.setNoGravity(true);
        realm.addFreshEntity(stand);
        stage.stand = stand.getUUID();
    }

    private static Mannequin standIn(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (stage.stand == null) {
            stand(level, stage, true);
        }
        return realm != null && stage.stand != null && realm.getEntity(stage.stand) instanceof Mannequin m ? m : null;
    }

    /** Westkammer: das Spiegelbild mit dem Netheritschwert vor den Spiegeln der Wand, ihm gegenüber der Spieler. */
    private static void poseWest(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        MirrorImageEntity image = realm == null ? null : image(realm, stage, Items.NETHERITE_SWORD);
        if (image == null) {
            KingdomsAtWar.LOGGER.warn("[Showcase] kein Spiegelbild mit dem Netheritschwert");
            return;
        }
        place(image, stage, -16.5, -1.5, -90.0f);
        Mannequin stand = standIn(level, stage);
        if (stand != null) {
            place(stand, stage, -12.3, -1.5, 90.0f);
        }
    }

    /** Glassplitter und Lichtfunken um das Spiegelbild, das eben aus dem Glas tritt. */
    private static void shards(ServerLevel level, Stage stage, double x, double z) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (realm == null) {
            return;
        }
        double px = stage.hall.getX() + x;
        double pz = stage.hall.getZ() + z;
        realm.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), px - 0.6, stage.hall.getY() + 1.0, pz, 40,
                0.3, 0.8, 0.4, 0.1);
        realm.sendParticles(ParticleTypes.END_ROD, px - 0.4, stage.hall.getY() + 1.1, pz, 14, 0.3, 0.7, 0.3, 0.03);
    }

    /** Ein Schlag mit dem Goldschwert: Es prallt klirrend ab, und der Hinweis sagt, womit es geht. */
    private static void wrongBlade(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        MirrorImageEntity image = realm == null ? null : image(realm, stage, Items.NETHERITE_SWORD);
        if (image == null) {
            return;
        }
        place(image, stage, -16.2, -1.5, -90.0f);
        ServerPlayer player = player(level);
        player.getInventory().setSelectedSlot(3);
        image.hurtServer(realm, realm.damageSources().playerAttack(player), 6.0f);
    }

    /** Nordkammer: das Spiegelbild spannt den Bogen und zielt auf den Betrachter. */
    private static void poseNorth(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        MirrorImageEntity image = realm == null ? null : image(realm, stage, Items.BOW);
        if (image == null) {
            KingdomsAtWar.LOGGER.warn("[Showcase] kein Spiegelbild mit dem Bogen");
            return;
        }
        place(image, stage, -1.5, -16.3, 0.0f);
        image.setXRot(4.0f);
        image.startUsingItem(InteractionHand.MAIN_HAND);
    }

    /** Ostkammer: die beiden Spiegelbilder kommen auf den Spieler zu (er steht in der Tür, man sieht ihm über die Schulter). */
    private static void poseEast(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (realm == null) {
            return;
        }
        MirrorImageEntity iron = image(realm, stage, Items.IRON_SWORD);
        MirrorImageEntity gold = image(realm, stage, Items.GOLDEN_SWORD);
        if (iron != null) {
            place(iron, stage, 13.0, 2.0, -169.0f);
        }
        if (gold != null) {
            place(gold, stage, 16.0, 1.6, 150.0f);
        }
        Mannequin stand = standIn(level, stage);
        if (stand != null) {
            place(stand, stage, 13.8, -2.2, 10.0f);
        }
    }

    /** Alle Spiegelbilder fallen (jedes durch seinen eigenen Gegenstand) – mit dem letzten zerspringt das Spiegeltor. */
    private static void shatter(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (realm == null) {
            return;
        }
        ServerPlayer player = player(level);
        ItemStack before = player.getMainHandItem();
        for (UUID id : stage.images) {
            if (realm.getEntity(id) instanceof MirrorImageEntity image && image.isAlive()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, image.getMainHandItem().copy());
                image.damageCooldownTime = 0;
                image.hurtServer(realm, realm.damageSources().playerAttack(player), 1000.0f);
            }
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, before);
    }

    /** Die Schatztruhe öffnen – wie ein Rechtsklick (das zählt als gehoben). */
    private static void openTreasure(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (realm == null) {
            return;
        }
        ServerPlayer player = player(level);
        player.getInventory().setSelectedSlot(8);
        BlockPos chest = stage.hall.offset(MirrorHall.TREASURE_CHEST);
        player.gameMode.useItemOn(player, realm, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(chest), Direction.EAST, chest, false));
    }

    /** Durch den Rückspiegel der Schatzkammer heim. */
    private static void home(ServerLevel level, Stage stage) {
        ServerLevel realm = level.getServer().getLevel(MirrorRealm.LEVEL);
        if (realm == null) {
            return;
        }
        ServerPlayer player = player(level);
        BlockPos mirror = stage.hall.offset(MirrorHall.TREASURE_MIRROR);
        player.gameMode.useItemOn(player, realm, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(mirror), Direction.EAST, mirror, false));
        for (ChunkPos chunk : MirrorWorlds.chunks(MirrorWorlds.of(level.getServer()).byIndex(stage.index))) {
            realm.setChunkForced(chunk.x(), chunk.z(), false);
        }
        stage.home = true;
    }

    // =====================================================================================
    // Kamera
    // =====================================================================================

    private static Step body(float offset) {
        return Step.once(minecraft -> {
            float yaw = minecraft.player.getYRot() + offset;
            minecraft.player.setYBodyRot(yaw);
            minecraft.player.yBodyRotO = yaw;
        });
    }

    private static Vec3 local(BlockPos o, double x, double y, double z) {
        return new Vec3(o.getX() + x + 0.5, o.getY() + y, o.getZ() + z + 0.5);
    }

    private static String look(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        return String.format(Locale.ROOT, "%.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    /** Kamera (Augenhöhe) am Punkt (dx, dy, dz) vom Pavillon, Blick auf (tx, ty, tz). */
    private static Step at(Stage stage, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            if (stage.site == null) {
                return;
            }
            minecraft.player.connection.sendCommand("execute in minecraft:overworld run tp @s "
                    + look(local(stage.site, dx, dy, dz), local(stage.site, tx, ty, tz)));
        });
    }

    /** Kamera (Augenhöhe) im Spiegelreich am Punkt (dx, dy, dz) von der Mitte des Saals, Blick auf (tx, ty, tz). */
    private static Step realmAt(Stage stage, double dx, double dy, double dz, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            if (stage.hall == null) {
                return;
            }
            Vec3 eye = new Vec3(stage.hall.getX() + dx, stage.hall.getY() + dy, stage.hall.getZ() + dz);
            Vec3 target = new Vec3(stage.hall.getX() + tx, stage.hall.getY() + ty, stage.hall.getZ() + tz);
            minecraft.player.connection.sendCommand("execute in " + REALM + " run tp @s " + look(eye, target));
        });
    }

    /** Der Spieler selbst (Füße) im Spiegelreich am Punkt (x, y, z) von der Mitte des Saals, mit Blick (Grad). */
    private static Step realmTp(Stage stage, double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            if (stage.hall == null) {
                return;
            }
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in %s run tp @s %.2f %.2f %.2f %.1f %.1f", REALM,
                    stage.hall.getX() + x, stage.hall.getY() + y, stage.hall.getZ() + z, yaw, pitch));
        });
    }

    /** Der Spieler selbst (Füße) am Punkt (x, y, z) vom Pavillon, mit Blick (Grad). */
    private static Step tp(Stage stage, double x, double y, double z, float yaw, float pitch) {
        return Step.once(minecraft -> {
            if (stage.site == null) {
                return;
            }
            Vec3 p = local(stage.site, x, y, z);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "execute in minecraft:overworld run tp @s %.2f %.2f %.2f %.1f %.1f",
                    p.x, p.y, p.z, yaw, pitch));
        });
    }
}
