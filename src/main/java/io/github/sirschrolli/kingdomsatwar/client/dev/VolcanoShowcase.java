package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.Volcanic;
import io.github.sirschrolli.kingdomsatwar.volcano.LavaBombEntity;
import io.github.sirschrolli.kingdomsatwar.volcano.Volcanoes;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Volcano;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung ({@code vulkan}, seit 3.7.1): eine Savanne in einer weiten Mulde, Schirmakazien, ein Weizenfeld – und in der Mitte der
 * Vulkan. Der Berg bei Tag und sein Krater mit dem Lavasee; das Grollen; der Titel, wenn er ausbricht; der Ausbruch in der Dämmerung mit
 * Lavabomben im Bogen; eine Bombe schlägt ein; Asche fällt und bedeckt das Land; danach blüht es; und die Vulkanasche in der Hand als
 * Dünger auf dem Feld.
 */
final class VolcanoShowcase {
    /**
     * Wo der Berg steht. Die Vorführwelt ist leer (nur Luft) – alles Land baut die Vorführung selbst: eine Savanne in einer weiten Mulde,
     * deren Hügelkranz unregelmäßig ansteigt und die Leere dahinter verdeckt.
     */
    private static final int X = -34_300;
    private static final int Z = 26_300;
    private static final int REACH = 116;
    private static final long SEED = 11L;
    private static final int DAY_TIME = 4600;
    private static final int DUSK = 12700;
    /** Der erste freie Block über dem Boden in der Mitte. */
    private static final int BASE_Y = 100;

    private VolcanoShowcase() {}

    /** Die Mitte des Bergs (der erste freie Block über dem Boden). */
    private static BlockPos c() {
        return new BlockPos(X, BASE_Y, Z);
    }

    /** Die Mitte des Weizenfelds (im Süden, wo noch Asche fällt). */
    private static BlockPos field() {
        return c().offset(-5, 0, 45);
    }

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile BlockPos crater = c().above(Volcano.FLOOR);
    }

    static void volcano(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "difficulty peaceful",
                "time set " + DAY_TIME, "weather clear", "gamemode spectator", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (X + 2000) + " " + (BASE_Y + 20) + " " + Z + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.command("tp @s " + X + " " + (BASE_Y + 30) + " " + (Z + 70) + " 180 10"));
        steps.add(Step.waitForChunks(1600));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Vulkan: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (X - REACH) >> 4; cx <= (X + REACH) >> 4; cx++) {
                for (int cz = (Z - REACH) >> 4; cz <= (Z + REACH) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 12000));
        steps.add(Step.waitTicks(40));

        // ---- der Berg bei Tag, von Süden über die Savanne
        if (Step.wanted("vulkan_ansicht")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(15.0, 12.0, 66.0), at(0.0, 14.0, 0.0))));
            settle(steps, "vulkan_ansicht", 40);
        }
        // ---- der Krater: der Lavasee, die Schlote
        if (Step.wanted("vulkan_krater")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(4.0, Volcano.FLOOR + 17.0, 15.0), at(0.0, Volcano.FLOOR, 0.0))));
            settle(steps, "vulkan_krater", 40);
        }
        // ---- das Grollen: am Fuß, der Blick hinauf (die Meldung im Gespräch)
        if (Step.wanted("vulkan_grollen")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(12.0, 3.2, 40.0), at(0.0, 24.0, 0.0))));
            steps.add(Step.waitTicks(20));
            steps.add(Step.once(minecraft -> {
                minecraft.gui.hud.getChat().clearMessages(false);
                minecraft.options.chatVisibility().set(ChatVisiblity.FULL);
            }));
            steps.add(Step.hud(true));
            steps.add(sync(level -> Volcanoes.force(level, stage.crater, 0)));
            steps.add(Step.waitTicks(70));
            steps.add(Step.waitForChunks(400));
            steps.add(clearToasts());
            steps.add(Step.screenshot("vulkan_grollen"));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN)));
        }
        // ---- der Ausbruch beginnt: der Titel
        if (Step.wanted("vulkan_titel")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(-22.0, 9.0, 54.0), at(0.0, 36.0, 0.0))));
            steps.add(Step.waitTicks(10));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> minecraft.gui.hud.clearTitles()));
            steps.add(sync(level -> Volcanoes.force(level, stage.crater, Volcanoes.RUMBLE - 4)));
            steps.add(Step.waitTicks(34));
            steps.add(clearToasts());
            // (das Grollen vom Anfang muss nicht noch einmal ins Bild)
            steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
            steps.add(Step.screenshot("vulkan_titel"));
            steps.add(Step.hud(false));
        }
        // ---- der Ausbruch in der Dämmerung: die Fontäne, die Rauchsäule, Bomben im Bogen
        steps.add(Step.command("time set " + DUSK));
        steps.add(sync(level -> Volcanoes.force(level, stage.crater, Volcanoes.RUMBLE + 560)));
        if (Step.wanted("vulkan_ausbruch")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(-24.0, 13.0, 62.0), at(0.0, 19.0, 0.0))));
            steps.add(Step.waitTicks(80));
            steps.add(Step.waitForChunks(400));
            steps.add(clearHud());
            steps.add(Step.screenshot("vulkan_ausbruch"));
        }
        // ---- eine Bombe schlägt am Fuß ein (drei, im Abstand: eine birst gerade, eine ist noch in der Luft)
        if (Step.wanted("vulkan_bomben")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(9.0, 3.0, 42.0), at(1.0, 2.0, 29.0))));
            steps.add(Step.waitTicks(10));
            steps.add(sync(level -> {
                throwBomb(level, stage, 0.0, 30.0, 44);
                throwBomb(level, stage, -4.0, 27.0, 56);
                throwBomb(level, stage, 5.0, 31.0, 64);
            }));
            steps.add(Step.waitTicks(46));
            steps.add(clearHud());
            steps.add(Step.screenshot("vulkan_bomben"));
        }
        // ---- bei Tag: die Asche fällt und liegt auf dem Land (für das Bild die Asche des ganzen Ausbruchs auf einmal)
        steps.add(Step.command("time set " + (DAY_TIME + 400)));
        steps.add(sync(level -> {
            RandomSource random = RandomSource.create(3L);
            for (int k = 0; k < 2000; k++) {
                Volcanoes.ash(level, stage.crater, random);
            }
        }));
        if (Step.wanted("vulkan_asche")) {
            steps.add(Step.server(level -> lookAt(level, stage, at(-16.0, 3.0, 50.0), at(-4.0, 10.0, 0.0))));
            steps.add(Step.waitTicks(50));
            steps.add(Step.waitForChunks(400));
            steps.add(clearHud());
            steps.add(Step.screenshot("vulkan_asche"));
        }
        // ---- danach: der Berg verstummt, und unter der Asche blüht das Land (schnelle Zufallstakte, damit es in Sekunden geschieht)
        steps.add(sync(level -> Volcanoes.force(level, stage.crater, Volcanoes.DURATION - 6)));
        steps.add(Step.waitTicks(20));
        if (Step.wanted("vulkan_bluete")) {
            steps.add(Step.command("gamerule random_tick_speed 400"));
            steps.add(Step.waitTicks(160));
            steps.add(Step.command("gamerule random_tick_speed 3"));
            steps.add(Step.server(level -> lookAt(level, stage, at(-14.0, 2.6, 49.0), at(-2.0, 9.0, 0.0))));
            settle(steps, "vulkan_bluete", 40);
        }
        // ---- Vulkanasche als Dünger: auf dem Feld, aus eigener Sicht (und zur Probe von vorn)
        if (Step.wanted("vulkan_hand") || Step.wanted("vulkan_dritte")) {
            steps.add(sync(level -> {
                field(level, true);
                // keine Blume direkt vor der Kamera (von vorn verdeckte sie die Hand)
                BlockPos stand = field().offset(0, 0, 4);
                for (BlockPos p : BlockPos.betweenClosed(stand.offset(-3, 0, -1), stand.offset(3, 1, 4))) {
                    if (level.getBlockState(p).is(BlockTags.FLOWERS) || level.getBlockState(p).is(Blocks.SHORT_GRASS)
                            || level.getBlockState(p).is(Blocks.TALL_GRASS) || level.getBlockState(p).is(Blocks.FERN)) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                ServerPlayer player = equip(level, stage);
                Vec3 feet = Vec3.atBottomCenterOf(field()).add(0.6, 0.0, 4.2);
                player.teleportTo(level, feet.x, feet.y, feet.z, java.util.Set.of(), 172.0f, 6.0f, true);
            }));
            steps.add(Step.hud(true));
            steps.add(Step.once(minecraft -> {
                // das gewählte Fach bestimmt der Client
                minecraft.player.getInventory().setSelectedSlot(1);
                ShowcaseRunner.hideHand = false;
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
            }));
            steps.add(Step.waitTicks(30));
            steps.add(sync(level -> {
                ServerPlayer player = self(level, stage);
                BlockPos field = field();
                for (BlockPos crop : new BlockPos[] {field.offset(0, 0, 1), field.offset(1, 0, 1), field.offset(-1, 0, 2)}) {
                    BoneMealItem.applyBonemeal(new ItemStack(Volcanic.VOLCANIC_ASH.get()), level, crop, player);
                    BoneMealItem.applyBonemeal(new ItemStack(Volcanic.VOLCANIC_ASH.get()), level, crop, player);
                    level.levelEvent(1505, crop, 15);
                }
            }));
            steps.add(Step.waitTicks(6));
            steps.add(clearHud());
            steps.add(Step.screenshot("vulkan_hand"));
            if (Step.wanted("vulkan_dritte")) {
                steps.add(Step.hud(false));
                steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
                steps.add(Step.waitTicks(20));
                // den Kopf 40° nach rechts gedreht, der Leib bleibt: so sieht man die Asche in seiner Hand halb von vorn
                steps.add(Step.once(minecraft -> {
                    var player = minecraft.player;
                    player.setYRot(212.0f);
                    player.yRotO = 212.0f;
                    player.setYHeadRot(212.0f);
                    player.yHeadRotO = 212.0f;
                    player.yBodyRot = 172.0f;
                    player.yBodyRotO = 172.0f;
                    player.setXRot(10.0f);
                    player.xRotO = 10.0f;
                }));
                steps.add(Step.waitTicks(10));
                steps.add(clearHud());
                steps.add(Step.screenshot("vulkan_dritte"));
                steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            }
            steps.add(Step.once(minecraft -> {
                ShowcaseRunner.hideHand = true;
                minecraft.options.guiScale().set(0);
                minecraft.resizeGui();
            }));
        }
        steps.add(Step.quit());
    }

    /**
     * Erkundung ({@code vulkan_suche}): sucht in der (echten, nicht flachen) Vorführwelt den nächsten Vulkan, schreibt seine Lage ins
     * Protokoll und zeigt ihn von allen vier Seiten und von oben – so sieht man, wie er im Gelände steht.
     */
    static void search(Deque<Step> steps) {
        Stage stage = new Stage();
        BlockPos[] found = new BlockPos[1];
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.fov().set(70);
            minecraft.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false",
                "time set 5000", "weather clear", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        // der nächste Vulkan vom Ursprung aus: erst hoch darüber, bis das Land ringsum geladen und gebaut ist
        steps.add(sync(level -> {
            BlockPos crater = locate(level);
            found[0] = crater;
            KingdomsAtWar.LOGGER.info("[Showcase] Vulkan-Suche: Krater bei {} (Biom {})", crater, crater == null ? "?"
                    : level.getBiome(crater).unwrapKey().map(k -> k.identifier().toString()).orElse("?"));
            if (crater != null) {
                lookAt(level, stage, Vec3.atCenterOf(crater).add(0.0, 60.0, 1.0), Vec3.atCenterOf(crater));
            }
        }));
        steps.add(waitForArea(7, 4800));
        String[] sides = {"sued", "west", "nord", "ost"};
        double[][] offsets = {{0.0, 85.0}, {-85.0, 0.0}, {0.0, -85.0}, {85.0, 0.0}};
        for (int k = 0; k < sides.length; k++) {
            double[] off = offsets[k];
            steps.add(Step.server(level -> {
                if (found[0] != null) {
                    Vec3 eye = Vec3.atCenterOf(found[0]).add(off[0], 0.0, off[1]);
                    int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(eye.x), (int) Math.floor(eye.z));
                    eye = new Vec3(eye.x, Math.max(ground + 8.0, found[0].getY() - 4.0), eye.z);
                    lookAt(level, stage, eye, Vec3.atCenterOf(found[0]).add(0.0, -10.0, 0.0));
                }
            }));
            steps.add(waitForArea(6, 2400));
            steps.add(Step.waitTicks(40));
            steps.add(Step.screenshot("vulkan_suche_" + sides[k]));
        }
        steps.add(Step.server(level -> {
            if (found[0] != null) {
                lookAt(level, stage, Vec3.atCenterOf(found[0]).add(0.0, 70.0, 45.0), Vec3.atCenterOf(found[0]).add(0.0, -12.0, 0.0));
            }
        }));
        steps.add(waitForArea(6, 2400));
        steps.add(Step.waitTicks(40));
        steps.add(Step.screenshot("vulkan_suche_oben"));
        steps.add(Step.quit());
    }

    /** Der Krater des nächsten echten Vulkans vom Ursprung aus (null: keiner in Reichweite). */
    static @org.jspecify.annotations.Nullable BlockPos locate(ServerLevel level) {
        var lookup = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var structure = lookup.get(io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.site(
                io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.VOLCANO));
        if (structure.isEmpty()) {
            return null;
        }
        var hit = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(structure.get()),
                BlockPos.ZERO, 60, false);
        if (hit == null) {
            return null;
        }
        var chunk = level.getChunk(hit.getFirst().getX() >> 4, hit.getFirst().getZ() >> 4);
        var start = chunk.getStartForStructure(structure.get().value());
        if (start != null && start.isValid()) {
            for (var piece : start.getPieces()) {
                if (piece instanceof SitePiece site) {
                    return Volcano.crater(site);
                }
            }
        }
        return null;
    }

    /** Wartet, bis die Chunks im Umkreis (in Chunks) um die Kamera beim Zuschauer angekommen und gebaut sind. */
    private static Step waitForArea(int radius, int maxTicks) {
        return (minecraft, ticks) -> {
            if (ticks > maxTicks) {
                return true;
            }
            if (ticks < 20 || minecraft.level == null || minecraft.player == null) {
                return false;
            }
            int cx = minecraft.player.chunkPosition().x();
            int cz = minecraft.player.chunkPosition().z();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (!minecraft.level.hasChunk(cx + dx, cz + dz)) {
                        return false;
                    }
                }
            }
            return minecraft.levelRenderer.hasRenderedAllSections();
        };
    }

    /** Ein Punkt relativ zur Mitte des Bergs (über dem Boden der Ebene). */
    private static Vec3 at(double x, double y, double z) {
        return Vec3.atBottomCenterOf(c()).add(x, y, z);
    }

    /** Eine Lavabombe aus dem Krater auf den Boden bei (x, z) – in {@code ticks} Takten, hoch im Bogen. */
    private static void throwBomb(ServerLevel level, Stage stage, double x, double z, int ticks) {
        BlockPos column = BlockPos.containing(at(x, 0.0, z));
        BlockPos target = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        Vec3 from = Vec3.atCenterOf(stage.crater).add(0.0, 1.5, 0.0);
        level.addFreshEntity(LavaBombEntity.thrown(level, from, target, ticks, 22.0f));
    }

    // =====================================================================================
    // Die Savanne
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        BlockPos center = c();
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(center).inflate(REACH + 64, 80, REACH + 64),
                e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                int top = surface(dx, dz);
                for (int dy = -4; dy <= 50; dy++) {
                    pos.set(X + dx, BASE_Y + dy, Z + dz);
                    BlockState want = dy >= top ? air : dy == top - 1 ? grass : dirt;
                    BlockState old = level.getBlockState(pos);
                    if (old == want || dy >= top && old.isAir()) {
                        continue;
                    }
                    level.setBlock(pos, want, Block.UPDATE_CLIENTS);
                }
            }
        }
        // der Berg
        SitePiece piece = Volcano.piece(center, SEED);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(center), center);
        stage.crater = Volcano.crater(piece);
        // Gras, ein paar Blumen, grobe Erde (nur auf der Savanne, nicht am Fuß des Bergs)
        RandomSource random = RandomSource.create(5L);
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                if (dx * dx + dz * dz < 36 * 36) {
                    continue;
                }
                int top = surface(dx, dz);
                BlockPos ground = center.offset(dx, top - 1, dz);
                if (!level.getBlockState(ground).is(Blocks.GRASS_BLOCK)) {
                    continue;
                }
                float roll = random.nextFloat();
                if (roll < 0.30f) {
                    level.setBlock(ground.above(), Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (roll < 0.33f) {
                    tall(level, ground.above(), Blocks.TALL_GRASS);
                } else if (roll < 0.34f) {
                    level.setBlock(ground.above(), (random.nextBoolean() ? Blocks.DANDELION : Blocks.POPPY).defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (roll < 0.39f) {
                    level.setBlock(ground, Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Schirmakazien – nah und weiter draußen bis zum Horizont
        int[][] trees = {{-45, 20}, {-60, -15}, {-38, -52}, {10, -64}, {48, -42}, {66, 6}, {54, 40}, {-32, 64}, {44, 68}, {-70, 46},
                {76, -30}, {-22, -78}, {-58, 70}, {70, 64}, {-96, 8}, {-84, 104}, {92, 96}, {104, -60}, {60, -108}, {-60, -104},
                {-104, -48}, {100, 20}, {-20, 104}, {24, 100}, {-100, 70}};
        for (int i = 0; i < trees.length; i++) {
            int[] t = trees[i];
            acacia(level, center.offset(t[0], surface(t[0], t[1]), t[1]), 4 + i % 2, Direction.from2DDataValue(i % 4), 1 + i % 2);
        }
        field(level, false);
    }

    /**
     * Die Höhe des Bodens (über dem ersten freien Block der Mitte) bei (dx, dz): nahe dem Berg sacht gewellt, ab 60 Blöcken ein Kranz von
     * Hügeln, der ungleichmäßig ansteigt (mal flach, mal steil, mit Kuppen und Sätteln) und am Rand der Mulde die Leere verdeckt; das Feld
     * liegt eben.
     */
    private static int surface(int dx, int dz) {
        BlockPos field = field();
        if (Math.abs(dx - (field.getX() - X)) <= 6 && Math.abs(dz - (field.getZ() - Z)) <= 5) {
            return 0;
        }
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r < 40.0) {
            return 0;
        }
        double fade = Math.min(1.0, (r - 40.0) / 10.0);
        double wave = (Math.sin(dx * 0.071 + 0.4) * Math.cos(dz * 0.063 - 0.9) * 1.6 + (noise(dx, dz, 9, 3) - 0.5) * 2.0) * fade;
        double hills = 0.0;
        if (r > 60.0) {
            double t = (r - 60.0) / 50.0;
            hills = Math.pow(t, 1.5) * 24.0 * (0.45 + 1.1 * noise(dx, dz, 26, 1)) + noise(dx, dz, 7, 2) * 3.0 * Math.min(1.0, t * 3.0);
        }
        return (int) Math.round(Math.min(30.0, hills) + wave);
    }

    /** Weiches Rauschen (0 bis 1) mit Gitterweite {@code cell}. */
    private static double noise(int x, int z, int cell, int salt) {
        int x0 = Math.floorDiv(x, cell);
        int z0 = Math.floorDiv(z, cell);
        double fx = (x - x0 * cell) / (double) cell;
        double fz = (z - z0 * cell) / (double) cell;
        fx = fx * fx * (3.0 - 2.0 * fx);
        fz = fz * fz * (3.0 - 2.0 * fz);
        double a = hash(x0, z0, salt);
        double b = hash(x0 + 1, z0, salt);
        double c = hash(x0, z0 + 1, salt);
        double d = hash(x0 + 1, z0 + 1, salt);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
    }

    private static double hash(int x, int z, int salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 11) / (double) (1L << 53);
    }

    private static void tall(ServerLevel level, BlockPos pos, Block block) {
        BlockState lower = block.defaultBlockState();
        level.setBlock(pos, lower, Block.UPDATE_CLIENTS);
        level.setBlock(pos.above(), lower.setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }

    /** Eine Schirmakazie: ein schräger Stamm, oben eine flache, breite Krone und darüber eine kleine. */
    private static void acacia(ServerLevel level, BlockPos base, int height, Direction lean, int shift) {
        BlockState log = Blocks.ACACIA_LOG.defaultBlockState();
        BlockState leaves = Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockPos p = base;
        for (int y = 0; y < height; y++) {
            level.setBlock(p, log, Block.UPDATE_CLIENTS);
            if (y >= 1 && y < 1 + shift) {
                p = p.relative(lean);
                level.setBlock(p, log, Block.UPDATE_CLIENTS);
            }
            p = p.above();
        }
        BlockPos top = p.below();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= 3.1 && !(Math.abs(x) == 3 && Math.abs(z) == 3)) {
                    BlockPos leaf = top.offset(x, 1, z);
                    if (level.getBlockState(leaf).isAir()) {
                        level.setBlock(leaf, leaves, Block.UPDATE_CLIENTS);
                    }
                }
                if (d <= 1.5) {
                    BlockPos leaf = top.offset(x, 2, z);
                    if (level.getBlockState(leaf).isAir()) {
                        level.setBlock(leaf, leaves, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        level.setBlock(top.above(), log, Block.UPDATE_CLIENTS);
    }

    /** Das Weizenfeld: sieben mal fünf Beete um einen Wassergraben, junger Weizen (zur Probe der Asche wieder jung). */
    private static void field(ServerLevel level, boolean young) {
        RandomSource random = RandomSource.create(9L);
        BlockPos field = field();
        for (int x = -3; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos ground = field.offset(x, -1, z);
                level.setBlock(field.offset(x, 0, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (z == 0) {
                    level.setBlock(ground, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                    continue;
                }
                level.setBlock(ground, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7), Block.UPDATE_CLIENTS);
                int age = young ? 1 + random.nextInt(2) : 1 + random.nextInt(3);
                level.setBlock(field.offset(x, 0, z), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age), Block.UPDATE_CLIENTS);
            }
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Was er bei sich hat (im Überlebensmodus, unverwundbar): Schaufel, Vulkanasche, Weizensaat, Brot. */
    private static ServerPlayer equip(ServerLevel level, Stage stage) {
        ServerPlayer player = self(level, stage);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().flying = false;
        player.getAbilities().invulnerable = true;
        player.onUpdateAbilities();
        var inv = player.getInventory();
        inv.clearContent();
        inv.setItem(0, new ItemStack(Items.IRON_SHOVEL));
        inv.setItem(1, new ItemStack(Volcanic.VOLCANIC_ASH.get(), 23));
        inv.setItem(2, new ItemStack(Items.WHEAT_SEEDS, 12));
        inv.setItem(3, new ItemStack(Items.BREAD, 6));
        inv.setSelectedSlot(1);
        return player;
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Nur die Meldungen am Rand fort (Titel, Gespräch und der Text über der Schnellleiste bleiben). */
    private static Step clearToasts() {
        return Step.once(minecraft -> minecraft.gui.toastManager().clear());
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Vulkan: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.waitTicks(10));
        steps.add(clearHud());
        steps.add(Step.screenshot(name));
    }

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Die Kamera (Zuschauer) mit dem Auge an {@code eye}, den Blick auf {@code target}. */
    private static void lookAt(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        ServerPlayer player = self(level, stage);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }
}
