package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.NecromancerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Graveyard;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Der Nekromant im Bild ({@code necromancer}, 3.5.0): der Totenacker im dunklen Wald bei Sonnenuntergang, Malachor schlafend im
 * Ritualkreis vor der Gruft, erwacht (mit seiner Bossleiste), der Totenruf (die Toten wühlen sich aus den Gräbern), der Seelenblitz,
 * der Griff der Toten, die Seelenernte (er schwebt und reißt seinen Toten die Seelen aus) und die Gruft von innen.
 */
final class NecromancerShowcase {
    /** Die Mitte des Totenackers (der erste freie Block über dem Boden). */
    private static final BlockPos YARD = new BlockPos(14800, 120, -15600);
    private static final int REACH = 56;

    private NecromancerShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        volatile int necro = -1;
        volatile int knight = -1;
        volatile List<BlockPos> graves = List.of();
    }

    static void necromancer(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule max_block_modifications 2000000", "time set 12600", "weather clear", "difficulty normal", "gamemode spectator",
                "advancement grant @s from kingdomsatwar:adventure/graveyard"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (YARD.getX() + 2000) + " " + (YARD.getY() + 6) + " " + YARD.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Nekromant: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (YARD.getX() - REACH) >> 4; cx <= (YARD.getX() + REACH) >> 4; cx++) {
                for (int cz = (YARD.getZ() - REACH) >> 4; cz <= (YARD.getZ() + REACH) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));
        // (einmal kurz im Überlebensmodus: das Biom ist entdeckt, die Anzeige der Heldenerfahrung verschwindet bis zu den Bildern)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            look(player, v(12.0, 0.0, 22.0), v(0.0, 1.0, 0.0));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));

        // ---- der Totenacker von Südwesten: Tor, Gräberreihen, die Gruft
        steps.add(Step.server(level -> tp(level, stage, v(-10.5, 6.5, 17.5), v(0.5, 0.5, -2.5))));
        settle(steps, "necro_totenacker", 80);
        // ---- Malachor schläft im Ritualkreis vor der Gruft
        steps.add(Step.server(level -> tp(level, stage, v(2.6, 2.3, -0.6), v(0.0, 1.4, -5.0))));
        settle(steps, "necro_schlaf", 40);
        // ---- die Gruft von innen: der Sarkophag, die Urnen, die Truhe
        steps.add(Step.server(level -> tp(level, stage, v(3.4, 2.2, -10.2), v(-1.6, 0.6, -13.6))));
        settle(steps, "necro_gruft", 30);
        // ---- er erwacht und schaut zum Betrachter; dazu seine Bossleiste
        steps.add(Step.server(level -> {
            spawnKnight(level, stage);
            if (necro(level, stage) instanceof NecromancerEntity necro) {
                necro.miniBoss().wake(level, null);
                necro.miniBoss().hold(100000);
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, v(1.1, 2.3, -1.4), v(0.0, 2.2, -5.0))));
        steps.add(Step.waitTicks(30));
        steps.add(gaze(stage, v(1.1, 2.3, -1.4)));
        settle(steps, "necro_erwacht", 12);
        steps.add(Step.server(level -> tp(level, stage, v(0.0, 2.4, 2.4), v(0.0, 2.0, -5.0))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("necro_bossleiste"));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> {
            if (necro(level, stage) instanceof NecromancerEntity necro) {
                necro.setNoAi(false);
            }
        }));

        // ---- die Künste (jede für sich, danach schläft er wieder ein)
        // der Totenruf: die Gräber auf der Westseite brechen auf, die Toten wühlen sich heraus
        // (dafür nur drei Gräber, eines davon gleich vor der Kamera; der Blick tief über die Gräber zu ihm hin)
        if (Step.wanted("necro_totenruf")) {
            steps.add(arrange(stage, 1.0, -1.5, true));
            steps.add(onlyGraves(stage, new int[][] {{-5, -1}, {-8, -1}, {-5, 3}}));
            steps.add(Step.server(level -> tp(level, stage, v(-4.0, 1.7, 2.2), v(-3.6, 0.7, -1.6))));
            steps.add(Step.waitTicks(12));
            steps.add(attack(stage, "raise"));
            steps.add(Step.waitTicks(29));
            steps.add(Step.screenshot("necro_totenruf"));
            steps.add(calm(stage));
            steps.add(Step.waitTicks(12));
        }
        // der Seelenblitz: drei Kugeln aus grünem Totenfeuer auf den Ritter
        special(steps, stage, "bolt", 0.0, 4.0, false, new double[] {2.8, 2.1, -0.2, -0.6, 1.9, -3.8}, 15, "necro_blitz");
        // der Griff der Toten: Knochenhände brechen unter dem Ritter hervor
        special(steps, stage, "grasp", 0.0, 0.0, false, new double[] {4.0, 2.3, 3.0, -0.2, 0.8, -1.0}, 21, "necro_griff");
        // die Seelenernte: erst ruft er die Toten, dann reißt er ihnen die Seelen aus
        if (Step.wanted("necro_ernte")) {
            steps.add(arrange(stage, -1.5, 1.0, true));
            steps.add(Step.server(level -> tp(level, stage, v(4.2, 2.2, 3.0), v(-3.0, 1.2, -1.6))));
            steps.add(Step.waitTicks(12));
            steps.add(attack(stage, "raise"));
            steps.add(Step.waitTicks(52));
            steps.add(attack(stage, "harvest"));
            steps.add(Step.waitTicks(22));
            steps.add(Step.screenshot("necro_ernte"));
            steps.add(calm(stage));
            steps.add(Step.waitTicks(12));
        }
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Punkt des Totenackers (eigene Koordinaten: Mitte bei 0, 0, 0; man steht auf y = 0; das Tor im Süden) in der Welt. */
    private static Vec3 v(double x, double y, double z) {
        return new Vec3(YARD.getX() + x + 0.5, YARD.getY() + y, YARD.getZ() + z + 0.5);
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(NecromancerShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static void tidy(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(YARD).inflate(REACH, 40.0, REACH))) {
            item.discard();
        }
    }

    /**
     * Malachor (seine Nummer merkt sich die Bühne, sobald er sich zeigt – die Wesen eines eben gebauten Chunks erscheinen erst, wenn
     * der Chunk für Wesen geladen ist).
     */
    private static @org.jspecify.annotations.Nullable NecromancerEntity necro(ServerLevel level, Stage stage) {
        if (level.getEntity(stage.necro) instanceof NecromancerEntity necro && necro.isAlive()) {
            return necro;
        }
        List<NecromancerEntity> found = level.getEntitiesOfClass(NecromancerEntity.class, new AABB(YARD).inflate(40.0), Entity::isAlive);
        if (found.isEmpty()) {
            return null;
        }
        stage.necro = found.getFirst().getId();
        return found.getFirst();
    }

    private static void spawnKnight(ServerLevel level, Stage stage) {
        if (level.getEntity(stage.knight) != null) {
            return;
        }
        SoldierEntity knight = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
        if (knight == null) {
            return;
        }
        knight.equip();
        Vec3 k = v(0.0, 0.0, 6.0);
        knight.snapTo(k.x, k.y, k.z, 180.0f, 0.0f);
        knight.setNoAi(true);
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4000.0);
        knight.setHealth(4000.0f);
        knight.setPersistenceRequired();
        level.addFreshEntity(knight);
        stage.knight = knight.getId();
    }

    /**
     * Ein Bild einer Kunst: Malachor im Ritualkreis (Blick nach Süden), der Ritter bei {@code kx, kz}, die Kamera ({@code cam}: Auge
     * x, y, z und Blickpunkt x, y, z), die Kunst, nach {@code wait} Ticks das Bild – dann schläft er wieder ein. {@code west}: nur die
     * Gräber auf der Westseite (dort, wohin die Kamera schaut).
     */
    private static void special(Deque<Step> steps, Stage stage, String special, double kx, double kz, boolean west, double[] cam, int wait,
            String name) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(arrange(stage, kx, kz, west));
        steps.add(Step.server(level -> tp(level, stage, v(cam[0], cam[1], cam[2]), v(cam[3], cam[4], cam[5]))));
        steps.add(Step.waitTicks(12));
        steps.add(attack(stage, special));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.screenshot(name));
        steps.add(calm(stage));
        steps.add(Step.waitTicks(12));
    }

    /** Stellt Malachor in den Ritualkreis und den Ritter auf seinen Platz (ihm zugewandt); er ist wach, aber ohne eigene Künste. */
    private static Step arrange(Stage stage, double kx, double kz, boolean west) {
        return Step.server(level -> {
            spawnKnight(level, stage);
            if (!(necro(level, stage) instanceof NecromancerEntity necro) || !(level.getEntity(stage.knight) instanceof LivingEntity knight)) {
                KingdomsAtWar.LOGGER.warn("[Showcase] Nekromant: nicht gefunden (Nekromant {}, Ritter {})", stage.necro, stage.knight);
                return;
            }
            if (knight.isSleeping()) {
                knight.stopSleeping();
            }
            knight.setPose(net.minecraft.world.entity.Pose.STANDING);
            necro.setNoAi(false);
            necro.miniBoss().rest(level);
            Vec3 p = v(Graveyard.CIRCLE.getX(), 0.0, Graveyard.CIRCLE.getZ());
            necro.teleportTo(p.x, p.y, p.z);
            necro.setDeltaMovement(Vec3.ZERO);
            turn(necro, 0.0f);
            List<BlockPos> graves = new ArrayList<>();
            for (BlockPos g : stage.graves) {
                if (!west || g.getX() < YARD.getX() - 2 && g.getZ() > YARD.getZ() - 4) {
                    graves.add(g);
                }
            }
            necro.setGraves(graves);
            Vec3 k = v(kx, 0.0, kz);
            knight.teleportTo(k.x, k.y, k.z);
            knight.setDeltaMovement(Vec3.ZERO);
            knight.setHealth(knight.getMaxHealth());
            knight.setYRot(180.0f);
            knight.setYBodyRot(180.0f);
            knight.setYHeadRot(180.0f);
            necro.miniBoss().wake(level, null);
            necro.miniBoss().hold(100000);
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(YARD).inflate(40.0), e -> e instanceof ItemEntity
                    || e.getType() == ModEntities.SPELL_FX.get() || e.getType() == ModEntities.MONSTER_SHOT.get())) {
                e.discard();
            }
        });
    }

    /** Nur diese Gräber (eigene Koordinaten der Stellen, aus denen ein Toter steigt). */
    private static Step onlyGraves(Stage stage, int[][] spots) {
        return Step.server(level -> {
            if (necro(level, stage) instanceof NecromancerEntity necro) {
                List<BlockPos> graves = new ArrayList<>();
                for (int[] s : spots) {
                    graves.add(YARD.offset(s[0], 0, s[1]));
                }
                necro.setGraves(graves);
            }
        });
    }

    private static Step attack(Stage stage, String special) {
        return Step.server(level -> {
            if (necro(level, stage) instanceof NecromancerEntity necro && level.getEntity(stage.knight) instanceof LivingEntity knight) {
                boolean started = necro.miniBoss().force(level, special, knight);
                KingdomsAtWar.LOGGER.info("[Showcase] Nekromant: {} gestartet={}", special, started);
            }
        });
    }

    /** Nach einer Kunst: Er schläft wieder ein, seine Toten vergehen. */
    private static Step calm(Stage stage) {
        return Step.server(level -> {
            if (necro(level, stage) instanceof NecromancerEntity necro) {
                necro.miniBoss().rest(level);
                necro.setDeltaMovement(Vec3.ZERO);
            }
        });
    }

    /** Malachor hält still und schaut zum Punkt (etwa zur Kamera). */
    private static Step gaze(Stage stage, Vec3 target) {
        return Step.server(level -> {
            if (necro(level, stage) instanceof NecromancerEntity necro) {
                Vec3 d = target.subtract(necro.getEyePosition());
                float yaw = (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
                necro.setNoAi(true);
                necro.setYHeadRot(yaw);
                necro.setXRot(pitch);
            }
        });
    }

    private static void turn(NecromancerEntity necro, float yaw) {
        necro.setYRot(yaw);
        necro.setYBodyRot(yaw);
        necro.setYHeadRot(yaw);
        necro.yRotO = yaw;
        necro.yBodyRotO = yaw;
        necro.yHeadRotO = yaw;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        RandomSource random = RandomSource.create(3500L);
        BlockPos c = YARD;
        // eben um den Friedhof, weiter draußen sanfte Hügel
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                double t = Math.min(1.0, Math.max(0.0, (r - 26.0) / 24.0));
                double far = t * t * (3.0 - 2.0 * t);
                double wave = 1.2 * Math.sin(0.067 * dx + 0.041 * dz + 0.5) + 1.0 * Math.sin(-0.049 * dx + 0.083 * dz + 1.7)
                        + 0.6 * Math.sin(0.1 * dx - 0.07 * dz + 2.9);
                int hill = (int) Math.round(Math.max(0.0, far * (wave + 1.3)));
                for (int y = -8; y <= hill - 1; y++) {
                    BlockState state = y == hill - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : y < -4 ? Blocks.STONE.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState();
                    level.setBlock(c.offset(dx, y, dz), state, Block.UPDATE_CLIENTS);
                }
                for (int y = hill; y <= 26; y++) {
                    level.setBlock(c.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:dark_forest",
                c.getX() - REACH, c.getY() - 8, c.getZ() - REACH, c.getX() + REACH, c.getY() + 26, c.getZ() + REACH));
        // der Totenacker (nicht gedreht)
        SitePiece piece = Graveyard.piece(c, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(c), c);
        stage.graves = List.copyOf(Graveyard.graves(piece));
        List<NecromancerEntity> found = level.getEntitiesOfClass(NecromancerEntity.class, new AABB(c).inflate(30.0), Entity::isAlive);
        if (!found.isEmpty()) {
            stage.necro = found.getFirst().getId();
        }
        // der dunkle Wald ringsum (Schwarzeichen, ein paar Fichten), Farn und Gras
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        List<ResourceKey<Feature>> kinds = List.of(TreeFeatures.DARK_OAK, TreeFeatures.DARK_OAK, TreeFeatures.SPRUCE);
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 1600 && trees.size() < 40; k++) {
            int dx = random.nextInt(2 * REACH - 8) - REACH + 4;
            int dz = random.nextInt(2 * REACH - 8) - REACH + 4;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 24 || r > 54 || dz > 14 && Math.abs(dx) < 12 || dz > 10 && dx < -6) {
                continue;                                                       // vor dem Tor bleibt der Blick frei
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || trees.stream().anyMatch(o -> o.distSqr(at) < 49.0) || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            if (features.getOrThrow(kinds.get(random.nextInt(kinds.size()))).value().place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            }
        }
        for (int k = 0; k < 2200; k++) {
            int dx = random.nextInt(2 * REACH) - REACH;
            int dz = random.nextInt(2 * REACH) - REACH;
            if (dx * dx + dz * dz < 22 * 22) {
                continue;
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            int f = random.nextInt(20);
            Block plant = f < 10 ? Blocks.SHORT_GRASS : f < 14 ? Blocks.FERN : f < 15 ? Blocks.BROWN_MUSHROOM : null;
            if (plant != null) {
                level.setBlock(at, plant.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 24; y >= -6; y--) {
            BlockPos pos = new BlockPos(column.getX(), column.getY() + y, column.getZ());
            BlockState below = level.getBlockState(pos.below());
            if ((level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced()) && level.getFluidState(pos).isEmpty()
                    && !below.isAir() && below.getFluidState().isEmpty() && !below.canBeReplaced()) {
                return pos;
            }
        }
        return null;
    }

    // =====================================================================================
    // Kamera
    // =====================================================================================

    private static ServerPlayer self(ServerLevel level, Stage stage) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        return player != null ? player : level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = self(level, stage);
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void look(ServerPlayer player, Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), eye.x, eye.y - 1.62, eye.z, java.util.Set.of(), yaw, pitch, true);
    }

    @SuppressWarnings("unused")
    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Nekromant: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
