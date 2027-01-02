package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.campfire.Campfires;
import io.github.sirschrolli.kingdomsatwar.campfire.Sagas;
import io.github.sirschrolli.kingdomsatwar.campfire.WandererEntity;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Lagerfeuer-Geschichten ({@code lagerfeuer}, seit 3.7.9): eine Lichtung im Fichtenwald. In der Dämmerung flackert in der
 * Ferne ein Lagerfeuer; dort sitzt ein Wanderer und winkt den Spieler heran; das Lager mit Bank und Decke; der Wanderer selbst; am Feuer
 * erzählt er die Sage vom Hexenbaum („Am Lagerfeuer“); die Sagenkarte in der Hand und im Fenster; am nächsten Morgen steht der Spieler vor
 * dem Hexenbaum – die Sage ist wahr („Ein Körnchen Wahrheit“); in einer anderen Nacht sitzt eine Wanderin am Feuer. (Die flache
 * Vorführwelt hat keine Bauwerke: Der Hexenbaum wird gut 800 Blöcke im Nordosten in einen Sumpf gesetzt.)
 */
final class CampfireShowcase {
    /** Ein Sommertag (kein Blutmond – der kommt nur an jedem achten Tag –, kein Angelwettbewerb am Morgen danach). */
    private static final long DAY = 12L * 24000L;

    private CampfireShowcase() {}

    private static final class Stage {
        volatile Vec3 base;
        volatile BlockPos fire;
        /** Die Mitte des Hexenbaums (der Ort der Sage). */
        volatile BlockPos target;
        /** Wo der Spieler vor dem Hexenbaum steht, und ein Stück davor (dort ist die Sage noch nicht wahr). */
        volatile Vec3 landing;
        volatile Vec3 before;
    }

    static void campfire(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.gamma().set(1.0);
            minecraft.options.chunkSectionFadeInTime().set(0.0);
            ShowcaseRunner.hideHand = true;
            minecraft.gui.hud.getChat().clearMessages(false);
        }));
        for (String command : new String[] {"time set " + (DAY + 6000), "gamerule advance_time false", "gamerule advance_weather false",
                "weather clear", "gamerule spawn_mobs false", "gamerule spawn_monsters false", "gamerule random_tick_speed 0",
                "gamerule max_block_modifications 4000000", "difficulty peaceful", "gamemode creative", "effect clear @s", "clear",
                "recipe give @s *"}) {
            steps.add(Step.command(command));
        }
        steps.add(sync(level -> build(level, stage)));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        // (ein erfahrener Held: kein Aufstieg mitten in den Bildern; dessen Szene ist vorbei, ehe das erste Bild kommt)
        steps.add(Step.waitTicks(160));

        // ---- 1: die Dämmerung – in der Ferne, zwischen den Fichten, flackert ein Lagerfeuer
        steps.add(sync(level -> {
            night(level, DAY + 13400);
            camp(level, stage, 0, "Ansgar");
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAbilities().invulnerable = true;
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.getInventory().clearContent();
            player.getInventory().setSelectedSlot(0);
            stand(level, at(stage, 11.5, 0.0, 15.5), at(stage, 1.6, 1.3, -0.4));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(600));
        steps.add(clearHud());
        steps.add(sync(level -> player(level).sendOverlayMessage(Component.translatable("message.kingdomsatwar.campfire.far")
                .withStyle(ChatFormatting.GOLD))));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("lagerfeuer_ferne"));

        // ---- 2: näher heran – am Feuer sitzt ein Wanderer und winkt den Spieler heran
        steps.add(clearHud());
        steps.add(sync(level -> {
            stand(level, at(stage, 5.5, 0.0, 6.5), at(stage, 0.2, 0.7, -0.5));
            WandererEntity wanderer = wanderer(level, stage);
            if (wanderer != null) {
                face(wanderer, at(stage, 5.5, 1.62, 6.5));
            }
        }));
        steps.add(Step.waitTicks(30));
        // (sein Gruß noch einmal: Liegt das Lager an der Grenze zweier Reiche, hätte deren Meldung ihn sonst verdrängt)
        steps.add(sync(level -> {
            WandererEntity wanderer = wanderer(level, stage);
            if (wanderer != null) {
                player(level).sendOverlayMessage(Component.translatable("message.kingdomsatwar.campfire.greet", wanderer.getName())
                        .withStyle(ChatFormatting.GOLD));
            }
        }));
        steps.add(Step.waitTicks(8));
        steps.add(Step.screenshot("lagerfeuer_gruss"));

        // ---- 3: das Lager in der Nacht – das Feuer, die Bank, die Decke; der Wanderer schaut in die Glut
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            night(level, DAY + 15200);
            ServerPlayer player = player(level);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(level, at(stage, -5.0, 4.1, 7.0), at(stage, 0.2, 0.45, -0.3));
            WandererEntity wanderer = wanderer(level, stage);
            if (wanderer != null) {
                face(wanderer, at(stage, 0.5, 0.2, 0.6));
            }
        }));
        settle(steps, "lagerfeuer_lager", 30);

        // ---- 4: der Wanderer – Gugel, Reisemantel, die Tasche mit der Kartenrolle; das Feuer im Gesicht
        steps.add(sync(level -> {
            look(level, at(stage, 2.7, 1.62, 1.8), at(stage, 0.5, 0.95, -1.0));
            WandererEntity wanderer = wanderer(level, stage);
            if (wanderer != null) {
                face(wanderer, at(stage, 2.7, 1.62, 1.8));
            }
        }));
        settle(steps, "lagerfeuer_wanderer", 20);

        // ---- 5: am Feuer – er erzählt die Sage vom Hexenbaum (im Chat), und „Am Lagerfeuer“
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            stand(level, at(stage, 2.8, 0.0, 3.0), at(stage, -0.4, 0.45, -1.1));
            WandererEntity wanderer = wanderer(level, stage);
            if (wanderer != null) {
                face(wanderer, at(stage, 2.8, 1.62, 3.0));
            }
        }));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(10));
        steps.add(clearHud());
        steps.add(sync(level -> {
            // (die Karte kommt ins erste Fach – nicht das gewählte, sonst stünde ihr Name groß über der Leiste)
            player(level).getInventory().setSelectedSlot(4);
            WandererEntity wanderer = wanderer(level, stage);
            if (wanderer == null || stage.target == null) {
                KingdomsAtWar.LOGGER.error("[Showcase] Lagerfeuer: kein Wanderer am Feuer oder kein Hexenbaum");
                return;
            }
            // (wie wenn man ihn anspricht – nur ohne Suche: die flache Welt kennt ihren Hexenbaum nicht; der Sumpf um ihn muss geladen
            // sein, sonst zeichnet die Karte ihn nicht – in der flachen Welt gibt es ihn nur dort, wo er gesetzt ist)
            ChunkPos home = ChunkPos.containing(stage.target);
            for (int cx = -8; cx <= 8; cx++) {
                for (int cz = -8; cz <= 8; cz++) {
                    level.getChunk(home.x() + cx, home.z() + cz);
                }
            }
            Sagas.tell(player(level), wanderer.getName(), "hexenbaum", stage.target, stage.fire);
        }));
        steps.add(Step.waitTicks(30));
        steps.add(tidyTitles());
        steps.add(clearOverlay());
        steps.add(Step.screenshot("lagerfeuer_sage", true));

        // ---- 6: die Sagenkarte in der Hand – das Kreuz zeigt, wo der Hexenbaum steht
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.toastManager().clear();
            ShowcaseRunner.hideHand = false;
        }));
        steps.add(sync(level -> {
            player(level).getInventory().setSelectedSlot(0);
            stand(level, at(stage, 2.8, 0.0, 3.0), 150.0f, 40.0f);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(clearHud());
        steps.add(Step.screenshot("lagerfeuer_karte"));

        // ---- 7: die Sagenkarte im Fenster (benannt nach dem Ort, darunter der Titel der Sage)
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> stand(level, at(stage, 2.8, 0.0, 3.0), 160.0f, 8.0f)));
        steps.add(Step.waitTicks(10));
        steps.add(clearHud());
        steps.add(Step.screen(minecraft -> new InventoryScreen(minecraft.player)));
        steps.add(Step.waitTicks(5));
        for (int k = 0; k < 3; k++) {
            steps.add(Step.once(minecraft -> CaravanShowcase.hover(minecraft, -88 + 8 + 8, -83 + 142 + 8)));
            steps.add(Step.waitTicks(4));
        }
        steps.add(Step.screenshot("lagerfeuer_fenster"));
        steps.add(Step.screen(minecraft -> null));

        // ---- 8: am nächsten Morgen vor dem Hexenbaum – die Sage ist wahr („Ein Körnchen Wahrheit“)
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            if (stage.before == null) {
                return;
            }
            level.getServer().getCommands().performPrefixedCommand(quiet(level), "time set " + (DAY + 24000L + 1800L));
            ServerPlayer player = player(level);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(level, stage.before, Vec3.atCenterOf(stage.target).add(0.0, 8.0, 0.0));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(minecraft -> {
            minecraft.gui.hud.getChat().clearMessages(false);
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
        }));
        steps.add(sync(level -> {
            if (stage.landing == null) {
                return;
            }
            ServerPlayer player = player(level);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            stand(level, stage.landing, Vec3.atCenterOf(stage.target).add(0.0, 7.0, 0.0));
        }));
        steps.add(Step.hud(true));
        steps.add(Step.until(() -> found(), 200));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(300));
        steps.add(tidyTitles());
        steps.add(clearOverlay());
        steps.add(Step.screenshot("lagerfeuer_wahr", true));

        // ---- 9: eine andere Nacht – diesmal sitzt eine Wanderin am Feuer
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            ServerPlayer player = player(level);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(level, at(stage, -1.9, 1.62, 1.4), at(stage, 0.6, 0.95, -1.0));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(900));
        steps.add(sync(level -> {
            night(level, DAY + 3L * 24000L + 15800L);
            for (WandererEntity old : Campfires.around(level, stage.fire, 16.0)) {
                old.packUp();
            }
            camp(level, stage, WandererEntity.VARIANTS - 1, "Hedda");
            WandererEntity wanderer = wanderer(level, stage);
            if (wanderer != null) {
                face(wanderer, at(stage, -1.9, 1.62, 1.4));
            }
        }));
        settle(steps, "lagerfeuer_wanderin", 40);
        steps.add(sync(level -> {
            for (WandererEntity old : Campfires.around(level, stage.fire, 16.0)) {
                old.packUp();
            }
            ServerPlayer player = player(level);
            player.getInventory().clearContent();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Das Lager
    // =====================================================================================

    /** Stellt die Uhr auf die Nacht {@code time} (absolut) – im selben Augenblick, in dem das Lager entsteht. */
    private static void night(ServerLevel level, long time) {
        level.getServer().getCommands().performPrefixedCommand(quiet(level), "time set " + time);
    }

    /** Ein Wanderer schlägt sein Lager an der Feuerstelle der Lichtung auf (kein Laufen, kein Umsehen: die Bilder bestimmen den Blick). */
    private static void camp(ServerLevel level, Stage stage, int variant, String name) {
        WandererEntity wanderer = Campfires.camp(level, stage.fire, RandomSource.create(379L + variant), variant);
        wanderer.setup(variant, name);
        wanderer.setNoAi(true);
    }

    private static @org.jspecify.annotations.Nullable WandererEntity wanderer(ServerLevel level, Stage stage) {
        List<WandererEntity> all = Campfires.around(level, stage.fire, 16.0);
        return all.isEmpty() ? null : all.getFirst();
    }

    /** Der Wanderer schaut zu {@code target} (der Kopf; der Leib bleibt dem Feuer zugewandt). */
    private static void face(WandererEntity wanderer, Vec3 target) {
        double dx = target.x - wanderer.getX();
        double dy = target.y - (wanderer.getY() + 1.0);
        double dz = target.z - wanderer.getZ();
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        wanderer.setYHeadRot(Math.max(-60.0f, Math.min(60.0f, yaw)));
        wanderer.setXRot(Math.max(-30.0f, Math.min(30.0f, pitch)));
    }

    /** Ist die Sage schon wahr geworden (hat der Spieler ihren Ort gefunden)? */
    private static boolean found() {
        var server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
        if (server == null || server.getPlayerList().getPlayers().isEmpty()) {
            return false;
        }
        for (Sagas.Legend legend : Sagas.legends(server.getPlayerList().getPlayers().getFirst())) {
            if (legend.found()) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Die Lichtung
    // =====================================================================================

    private static Vec3 at(Stage stage, double dx, double dy, double dz) {
        return stage.base.add(dx, dy, dz);
    }

    /** Wo die Bilder hinschauen (Auge, waagrecht): auf diesen Blicken zum Feuer wächst nichts Hohes, steht kein Baum. */
    private static final double[][] EYES = {{11.5, 15.5}, {5.5, 6.5}, {-5.0, 7.0}, {2.7, 1.8}, {2.8, 3.0}, {-1.9, 1.4}};

    /**
     * Die Lichtung im Fichtenwald: Rasen mit Flecken von Podsol und grober Erde, Farne, Gras und Beerensträucher, ringsum Fichten (frei
     * bleiben nur die Blicke der Bilder); in der Mitte die Feuerstelle. Dazu, gut 800 Blöcke im Nordosten, der Hexenbaum in seinem Sumpf.
     */
    private static void build(ServerLevel level, Stage stage) {
        ServerPlayer player = player(level);
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
        for (Entity old : level.getEntitiesOfClass(Entity.class, new AABB(at).inflate(140.0), e -> !(e instanceof Player))) {
            old.discard();
        }
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-80, -4, -80), at.offset(80, -1, 80))) {
            level.setBlock(pos, pos.getY() == at.getY() - 1 ? grass : dirt, Block.UPDATE_CLIENTS);
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-70, 0, -70), at.offset(70, 34, 70))) {
            level.setBlock(pos, air, Block.UPDATE_CLIENTS);
        }
        level.getServer().getCommands().performPrefixedCommand(quiet(level), String.format(Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:taiga", at.getX() - 80, at.getY() - 8, at.getZ() - 80, at.getX() + 80, at.getY() + 36,
                at.getZ() + 80));
        stage.base = Vec3.atBottomCenterOf(at).add(-0.5, 0.0, -0.5);
        stage.fire = at.immutable();
        RandomSource random = RandomSource.create(379L);

        // Flecken von Podsol und grober Erde – erst am Rand der Lichtung
        for (int i = 0; i < 80; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 9.0 + random.nextDouble() * 52.0;
            int px = (int) Math.round(Math.cos(angle) * radius);
            int pz = (int) Math.round(Math.sin(angle) * radius);
            double size = 1.3 + random.nextDouble() * 2.2;
            BlockState patch = random.nextInt(10) < 7 ? Blocks.PODZOL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (dx * dx + dz * dz <= size * size * (0.6 + 0.7 * random.nextDouble())) {
                        level.setBlock(at.offset(px + dx, -1, pz + dz), patch, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        // Gras, Farne und Beerensträucher (die Mitte der Lichtung und die Blicke der Bilder bleiben frei)
        for (int x = -60; x <= 60; x++) {
            for (int z = -60; z <= 60; z++) {
                double d = Math.sqrt(x * x + z * z);
                int plant = random.nextInt(100);
                if (d < 3.5 || sight(x + 0.5, z + 0.5) < 1.6) {
                    continue;
                }
                BlockPos above = at.offset(x, 0, z);
                if (d < 7.0) {
                    if (plant < 8) {
                        level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                } else if (plant < 16) {
                    level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (plant < 26) {
                    level.setBlock(above, Blocks.FERN.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (plant < 29 && d > 9.0) {
                    level.setBlock(above, Blocks.LARGE_FERN.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER),
                            Block.UPDATE_CLIENTS);
                    level.setBlock(above.above(), Blocks.LARGE_FERN.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER),
                            Block.UPDATE_CLIENTS);
                } else if (plant < 30 && d > 9.0) {
                    level.setBlock(above, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3), Block.UPDATE_CLIENTS);
                }
            }
        }
        // ein umgestürzter Stamm und zwei bemooste Felsen am Rand der Lichtung
        BlockState fallen = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        for (int dz = 0; dz < 5; dz++) {
            level.setBlock(at.offset(-9, 0, -4 + dz), fallen, Block.UPDATE_CLIENTS);
            level.setBlock(at.offset(-9, 1, -4 + dz), air, Block.UPDATE_CLIENTS);
        }
        level.setBlock(at.offset(-9, 1, -2), Blocks.BROWN_MUSHROOM.defaultBlockState(), Block.UPDATE_CLIENTS);
        rock(level, at.offset(8, 0, -7));
        rock(level, at.offset(-3, 0, 13));

        // die Fichten: ein Ring um die Lichtung; frei bleiben die Blicke der Bilder (zum Feuer)
        int planted = 0;
        for (int attempt = 0; attempt < 400 && planted < 70; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 10.5 + random.nextDouble() * 36.0;
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            if (sight(x + 0.5, z + 0.5) < (radius > 24 ? 3.5 : 4.5)) {
                continue;
            }
            int roll = random.nextInt(100);
            String kind = radius > 20 && roll < 14 ? "mega_spruce" : roll < 70 ? "spruce" : "pine";
            if (tree(level, kind, at.offset(x, 0, z), 379L * x + z)) {
                planted++;
            }
        }

        witchTree(level, stage, at);

        // ein erfahrener Held (kein Aufstieg mitten in den Bildern), und die Reiche ringsum kennt er schon (keine Ansage dazwischen)
        io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.setExperience(player, io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.total(12));
        List<String> seen = new ArrayList<>(player.getData(ModAttachments.REALMS_SEEN));
        seen(level, at, seen);
        if (stage.target != null) {
            seen(level, stage.target, seen);
        }
        player.setData(ModAttachments.REALMS_SEEN, List.copyOf(seen));
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        KingdomsAtWar.LOGGER.info("[Showcase] Lagerfeuer: Lichtung bei {}, {} Fichten", at, planted);
    }

    /**
     * Der Ort der Sage: ein Hexenbaum (das echte Bauwerk, mit {@code /place structure} gesetzt) gut 1000 Blöcke im Nordosten – mitten
     * auf dem Feld, das eine Sagenkarte zeigt –, in einem Sumpf (auf der Karte rund wie ein See): Gras statt des Sands der flachen Welt,
     * Tümpel mit Seerosen, Sumpfeichen, Farne und Orchideen.
     */
    private static void witchTree(ServerLevel level, Stage stage, BlockPos camp) {
        // die Karten (Maßstab 1:4) liegen auf einem festen Raster von 512 Blöcken: der Baum in die Mitte eines Felds
        int mapX = Math.floorDiv(camp.getX() + 700 + 64, 512) * 512 + 192;
        int mapZ = Math.floorDiv(camp.getZ() - 830 + 64, 512) * 512 + 192;
        ChunkPos home = ChunkPos.containing(new BlockPos(mapX, 0, mapZ));
        for (int cx = -8; cx <= 8; cx++) {
            for (int cz = -8; cz <= 8; cz++) {
                level.getChunk(home.x() + cx, home.z() + cz);
            }
        }
        int x = home.getMiddleBlockX();
        int z = home.getMiddleBlockZ();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        RandomSource random = RandomSource.create(3790L);
        // der Boden des Sumpfs: Gras (der Rand nicht ganz rund)
        for (int dx = -104; dx <= 104; dx++) {
            for (int dz = -104; dz <= 104; dz++) {
                double angle = Math.atan2(dz, dx);
                double edge = 92.0 + 7.0 * Math.sin(angle * 3.0) + 4.0 * Math.cos(angle * 5.0);
                if (dx * dx + dz * dz <= edge * edge) {
                    level.setBlock(new BlockPos(x + dx, y - 1, z + dz), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        var source = quiet(level);
        // (von ganz unten: die Karte fragt die Gegend auf Höhe des Meeresspiegels ab, und der liegt in der flachen Welt tief unten)
        for (int[] box : new int[][] {{44, 110}, {78, 92}, {92, 78}, {110, 44}}) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:swamp", x - box[0], level.getMinY(), z - box[1], x + box[0], y + 30, z + box[1]));
        }
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                "place structure kingdomsatwar:witch_tree %d %d %d", x, y, z));
        BlockPos target = new BlockPos(x, y, z);
        stage.target = target;
        Vec3 landing = Vec3.atBottomCenterOf(target).add(-6.0, 0.0, 16.0);
        stage.landing = new Vec3(landing.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(landing.x),
                (int) Math.floor(landing.z)), landing.z);
        stage.before = Vec3.atBottomCenterOf(target).add(-22.0, 10.0, 62.0);

        // Tümpel mit Seerosen (nicht am Baum, nicht im Blick vom Standplatz)
        for (int pool = 0, attempt = 0; pool < 12 && attempt < 60; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 17.0 + random.nextDouble() * 40.0;
            int px = (int) Math.round(Math.cos(angle) * radius);
            int pz = (int) Math.round(Math.sin(angle) * radius);
            if (segment(px + 0.5, pz + 0.5, -6.0, 16.0, 0.5, 0.5) < 6.0 || segment(px + 0.5, pz + 0.5, -22.0, 62.0, 0.5, 0.5) < 5.0) {
                continue;
            }
            double size = 1.6 + random.nextDouble() * 1.8;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos water = new BlockPos(x + px + dx, y - 1, z + pz + dz);
                    if (dx * dx + dz * dz <= size * size * (0.75 + 0.5 * random.nextDouble())
                            && level.getBlockState(water).is(Blocks.GRASS_BLOCK) && level.getBlockState(water.above()).isAir()) {
                        level.setBlock(water, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                        if (random.nextInt(5) == 0) {
                            level.setBlock(water.above(), Blocks.LILY_PAD.defaultBlockState(), Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
            pool++;
        }

        // Sumpfeichen, Gras, Farne und Orchideen (frei bleibt der Blick vom Standplatz zum Baum)
        int trees = 0;
        for (int attempt = 0; attempt < 120 && trees < 16; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 17.0 + random.nextDouble() * 30.0;
            int tx = (int) Math.round(Math.cos(angle) * radius);
            int tz = (int) Math.round(Math.sin(angle) * radius);
            if (segment(tx + 0.5, tz + 0.5, -6.0, 16.0, 0.5, 0.5) < 6.0 || segment(tx + 0.5, tz + 0.5, -22.0, 62.0, 0.5, 0.5) < 5.0) {
                continue;
            }
            BlockPos ground = new BlockPos(x + tx, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + tx, z + tz), z + tz);
            if (tree(level, "swamp_oak", ground, 3790L * tx + tz)) {
                trees++;
            }
        }
        for (int dx = -45; dx <= 45; dx++) {
            for (int dz = -45; dz <= 45; dz++) {
                if (dx * dx + dz * dz < 14 * 14) {
                    continue;
                }
                BlockPos above = new BlockPos(x + dx, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz), z + dz);
                if (!level.getBlockState(above.below()).is(Blocks.GRASS_BLOCK) || segment(dx + 0.5, dz + 0.5, -6.0, 16.0, 0.5, 0.5) < 1.5) {
                    continue;
                }
                int plant = random.nextInt(100);
                if (plant < 14) {
                    level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (plant < 18) {
                    level.setBlock(above, Blocks.FERN.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (plant < 19) {
                    level.setBlock(above, Blocks.BLUE_ORCHID.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Lagerfeuer: Hexenbaum bei {} ({} Sumpfeichen), Standplatz {}", target, trees, stage.landing);
    }

    private static void seen(ServerLevel level, BlockPos around, List<String> seen) {
        for (int dx = -160; dx <= 160; dx += 16) {
            for (int dz = -160; dz <= 160; dz += 16) {
                var realm = io.github.sirschrolli.kingdomsatwar.war.RealmMap.owner(level, around.offset(dx, 0, dz));
                if (realm != null && !seen.contains(realm.id())) {
                    seen.add(realm.id());
                }
            }
        }
    }

    /** Wie nah (waagrecht) ist (px, pz) dem nächsten Blick eines Bilds zum Feuer? */
    private static double sight(double px, double pz) {
        double best = Double.MAX_VALUE;
        for (double[] eye : EYES) {
            best = Math.min(best, segment(px, pz, eye[0], eye[1], 0.5, 0.5));
        }
        return best;
    }

    /** Abstand des Punkts (px, pz) von der Strecke (ax, az)–(bx, bz). */
    private static double segment(double px, double pz, double ax, double az, double bx, double bz) {
        double vx = bx - ax;
        double vz = bz - az;
        double t = ((px - ax) * vx + (pz - az) * vz) / (vx * vx + vz * vz);
        t = Math.max(0.0, Math.min(1.0, t));
        double cx = ax + vx * t - px;
        double cz = az + vz * t - pz;
        return Math.sqrt(cx * cx + cz * cz);
    }

    private static void rock(ServerLevel level, BlockPos at) {
        BlockState moss = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        BlockState stone = Blocks.COBBLESTONE.defaultBlockState();
        level.setBlock(at, moss, Block.UPDATE_CLIENTS);
        level.setBlock(at.east(), stone, Block.UPDATE_CLIENTS);
        level.setBlock(at.south(), moss, Block.UPDATE_CLIENTS);
        level.setBlock(at.above(), moss, Block.UPDATE_CLIENTS);
    }

    private static boolean tree(ServerLevel level, String name, BlockPos at, long seed) {
        Feature feature = level.registryAccess().lookupOrThrow(Registries.FEATURE)
                .getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace(name))).value();
        for (int attempt = 0; attempt < 6; attempt++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed + attempt * 97L), at)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static net.minecraft.commands.CommandSourceStack quiet(ServerLevel level) {
        return level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
    }

    /** Die Kamera: das Auge bei {@code eye}, der Blick auf {@code target} (schwebend). */
    private static void look(ServerLevel level, Vec3 eye, Vec3 target) {
        ServerPlayer player = player(level);
        CaravanShowcase.look(player, eye.x, eye.y - 1.62, eye.z, target.x, target.y, target.z);
    }

    /** Der Spieler steht bei {@code feet} und blickt auf {@code target}. */
    private static void stand(ServerLevel level, Vec3 feet, Vec3 target) {
        double dx = target.x - feet.x;
        double dy = target.y - (feet.y + 1.62);
        double dz = target.z - feet.z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        stand(level, feet, yaw, pitch);
    }

    /** Der Spieler steht bei {@code feet} und blickt in Richtung {@code yaw}. */
    private static void stand(ServerLevel level, Vec3 feet, float yaw, float pitch) {
        ServerPlayer player = player(level);
        player.teleportTo(level, feet.x, feet.y, feet.z, Set.of(), yaw, pitch, true);
        player.setYHeadRot(yaw);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Nur die Titel weg (der Name der Gegend); Chat und Meldungen bleiben. */
    private static Step tidyTitles() {
        return Step.once(minecraft -> minecraft.gui.hud.clearTitles());
    }

    /** Nur die Zeile über der Leiste weg (etwa „Grenze – …“, wenn das Lager an der Grenze zweier Reiche liegt). */
    private static Step clearOverlay() {
        return Step.once(minecraft -> minecraft.gui.hud.setOverlayMessage(Component.empty(), false));
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot(name));
    }

    private static Step sync(Consumer<ServerLevel> action) {
        AtomicBoolean queued = new AtomicBoolean();
        AtomicBoolean done = new AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Lagerfeuer: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
