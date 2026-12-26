package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.CyclopsEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.CyclopsIsle;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Der Zyklop im Bild ({@code cyclops}, 3.5.1): die Zyklopeninsel im lauen Meer am Vormittag, die Höhle von innen (Feuer, Pferch,
 * Strohlager) mit Polyphem, der am Feuer schläft, sein Erwachen (mit der Bossleiste), der Felswurf, der Keulenschlag, das Zupacken
 * (er hält den Ritter vor sein Auge), der Felsregen und wie er geblendet umhertaumelt.
 */
final class CyclopsShowcase {
    /** Die Mitte der Insel (y = der erste Block über dem Wasser). */
    private static final BlockPos ISLE = new BlockPos(16800, 150, -17600);
    private static final int REACH = 136;

    private CyclopsShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        volatile int cyclops = -1;
        volatile int knight = -1;
        /** Die Spielzeit (Server), zu der die letzte Kunst begann. */
        volatile long start;
    }

    /** Wartet, bis die Kunst {@code t} Ticks läuft (nach der Uhr des Servers; das Bild selbst braucht noch drei Ticks). */
    private static Step atT(Stage stage, int t) {
        return Step.until(() -> {
            var server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
            return server != null && server.overworld().getGameTime() - stage.start >= t - 3;
        }, 400);
    }

    static void cyclops(Deque<Step> steps) {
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
                "gamerule max_block_modifications 8000000", "time set 3000", "weather clear", "difficulty normal", "gamemode spectator",
                "advancement grant @s from kingdomsatwar:adventure/cyclops_isle"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (ISLE.getX() + 2000) + " " + (ISLE.getY() + 6) + " " + ISLE.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Zyklop: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (ISLE.getX() - 40) >> 4; cx <= (ISLE.getX() + 40) >> 4; cx++) {
                for (int cz = (ISLE.getZ() - 40) >> 4; cz <= (ISLE.getZ() + 40) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 12000));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            look(player, v(20.0, 6.0, 26.0), v(0.0, 3.0, 0.0));
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));

        // ---- die Insel von Südosten, vom Meer aus
        steps.add(Step.server(level -> tp(level, stage, v(-15.0, 12.0, 30.0), v(0.5, 4.0, -2.0))));
        settle(steps, "cyc_insel", 80);
        steps.add(Step.server(level -> tp(level, stage, v(25.0, 12.5, 29.0), v(0.0, 4.5, -3.0))));
        settle(steps, "cyc_insel_ost", 40);
        // ---- die Höhle von innen: Feuer und Spieß, rechts der Pferch, links das Strohlager, hinten Polyphem
        steps.add(Step.server(level -> tp(level, stage, v(-1.0, 4.2, 0.5), v(0.5, 3.2, -8.5))));
        settle(steps, "cyc_hoehle", 40);
        // ---- er schläft am Feuer
        steps.add(Step.server(level -> tp(level, stage, v(2.6, 3.5, -5.0), v(0.3, 3.4, -8.6))));
        settle(steps, "cyc_schlaf", 30);
        // ---- er erwacht, steht auf und schaut den Betrachter an; dazu seine Bossleiste
        steps.add(Step.server(level -> {
            spawnKnight(level, stage);
            if (cyclops(level, stage) instanceof CyclopsEntity cyclops) {
                cyclops.miniBoss().wake(level, null);
                cyclops.miniBoss().hold(100000);
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, v(1.2, 4.2, -4.6), v(0.5, 4.6, -8.5))));
        steps.add(Step.waitTicks(30));
        steps.add(gaze(stage, v(1.2, 4.2, -4.6)));
        settle(steps, "cyc_erwacht", 12);
        steps.add(Step.server(level -> tp(level, stage, v(1.2, 4.2, -4.6), v(0.5, 4.4, -8.5))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(45));
        steps.add(Step.screenshot("cyc_bossleiste"));
        steps.add(Step.hud(false));
        steps.add(Step.server(level -> {
            if (cyclops(level, stage) instanceof CyclopsEntity cyclops) {
                cyclops.setNoAi(false);
            }
        }));

        // ---- die Künste, draußen im Hof vor der Höhle (jede für sich, danach ruht er wieder)
        // der Felswurf: den Brocken hoch in der Linken – und im Flug
        if (Step.wanted("cyc_felswurf") || Step.wanted("cyc_wurf")) {
            steps.add(arrange(stage, -3.0, 14.0));
            steps.add(Step.server(level -> tp(level, stage, v(-8.5, 4.2, 10.0), v(0.0, 5.0, 6.6))));
            steps.add(Step.waitTicks(30));
            steps.add(attack(stage, "boulder"));
            steps.add(atT(stage, CyclopsEntity.LIFT - 6));
            steps.add(Step.screenshot("cyc_felswurf"));
            steps.add(atT(stage, CyclopsEntity.LIFT + 6));
            steps.add(Step.screenshot("cyc_wurf"));
            steps.add(calm(stage));
            steps.add(Step.waitTicks(30));
        }
        // der Keulenschlag: ausgeholt über den Kopf (der Warnkreis), dann schlägt er ein
        if (Step.wanted("cyc_keule") || Step.wanted("cyc_schlag")) {
            steps.add(arrange(stage, 0.0, 9.6));
            steps.add(Step.server(level -> tp(level, stage, v(-7.0, 3.8, 12.5), v(0.0, 3.6, 7.5))));
            steps.add(Step.waitTicks(30));
            steps.add(attack(stage, "smash"));
            steps.add(atT(stage, CyclopsEntity.SMASH_WINDUP - 7));
            steps.add(Step.screenshot("cyc_keule"));
            steps.add(atT(stage, CyclopsEntity.SMASH_WINDUP + 2));
            steps.add(Step.screenshot("cyc_schlag"));
            steps.add(calm(stage));
            steps.add(Step.waitTicks(30));
        }
        // das Zupacken: er hält den Ritter vor sein Auge
        special(steps, stage, "grab", 0.0, 8.6, new double[] {5.0, 4.6, 10.5, 0.0, 4.4, 7.6}, CyclopsEntity.GRAB_CATCH + 20, "cyc_griff");
        // der Felsregen (nur in Rage): Felsen stürzen um den Ritter herab
        special(steps, stage, "rockfall", -2.0, 13.0, new double[] {-9.0, 5.0, 16.5, -1.0, 2.6, 10.5}, 26, "cyc_felsregen");
        // geblendet: die Hand auf dem Auge, der Kopf zurückgeworfen, Tränen (er hält still, den Blick zur Kamera)
        if (Step.wanted("cyc_geblendet")) {
            steps.add(arrange(stage, 0.0, 12.0));
            steps.add(Step.server(level -> tp(level, stage, v(-2.6, 4.2, 11.6), v(0.3, 4.4, 6.5))));
            steps.add(Step.waitTicks(30));
            steps.add(Step.server(level -> {
                if (cyclops(level, stage) instanceof CyclopsEntity cyclops) {
                    stage.start = level.getGameTime();
                    cyclops.blindForTest(level);
                    cyclops.setNoAi(true);
                    Vec3 d = v(-2.6, 4.2, 11.6).subtract(cyclops.position());
                    turn(cyclops, (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI));
                }
            }));
            steps.add(atT(stage, 12));
            steps.add(Step.screenshot("cyc_geblendet"));
            steps.add(calm(stage));
            steps.add(Step.waitTicks(12));
        }
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Punkt der Insel (eigene Koordinaten: Mitte bei 0, 0, 0; y = 0 der erste Block über dem Wasser) in der Welt. */
    private static Vec3 v(double x, double y, double z) {
        return new Vec3(ISLE.getX() + x + 0.5, ISLE.getY() + y, ISLE.getZ() + z + 0.5);
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(CyclopsShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static void tidy(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(ISLE).inflate(40.0))) {
            item.discard();
        }
    }

    /** Polyphem (die Bühne merkt sich seine Nummer, sobald er sich zeigt). */
    private static @org.jspecify.annotations.Nullable CyclopsEntity cyclops(ServerLevel level, Stage stage) {
        if (level.getEntity(stage.cyclops) instanceof CyclopsEntity cyclops && cyclops.isAlive()) {
            return cyclops;
        }
        List<CyclopsEntity> found = level.getEntitiesOfClass(CyclopsEntity.class, new AABB(ISLE).inflate(40.0), Entity::isAlive);
        if (found.isEmpty()) {
            return null;
        }
        stage.cyclops = found.getFirst().getId();
        return found.getFirst();
    }

    /** Der erste freie Block über dem Boden bei (x, z) (eigene Koordinaten). */
    private static double ground(ServerLevel level, double x, double z) {
        BlockPos column = BlockPos.containing(v(x, 0.0, z));
        for (int y = 20; y >= -3; y--) {
            BlockPos pos = new BlockPos(column.getX(), ISLE.getY() + y, column.getZ());
            BlockState below = level.getBlockState(pos.below());
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty() && below.isSolid()) {
                return y;
            }
        }
        return 1.0;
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
        Vec3 k = v(0.0, ground(level, 0.0, 12.0), 12.0);
        knight.snapTo(k.x, k.y, k.z, 180.0f, 0.0f);
        knight.setNoAi(true);
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4000.0);
        knight.setHealth(4000.0f);
        knight.setPersistenceRequired();
        level.addFreshEntity(knight);
        stage.knight = knight.getId();
    }

    /**
     * Ein Bild einer Kunst: Polyphem im Hof vor der Höhle (Blick nach Süden), der Ritter bei {@code kx, kz}, die Kamera ({@code cam}:
     * Auge x, y, z und Blickpunkt x, y, z), die Kunst, nach {@code wait} Ticks das Bild – dann ruht er wieder.
     */
    private static void special(Deque<Step> steps, Stage stage, String special, double kx, double kz, double[] cam, int wait, String name) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(arrange(stage, kx, kz));
        steps.add(Step.server(level -> tp(level, stage, v(cam[0], cam[1], cam[2]), v(cam[3], cam[4], cam[5]))));
        steps.add(Step.waitTicks(30));
        steps.add(attack(stage, special));
        steps.add(atT(stage, wait));
        steps.add(Step.screenshot(name));
        steps.add(calm(stage));
        steps.add(Step.waitTicks(30));
    }

    /** Stellt Polyphem in den Hof vor seiner Höhle (er bleibt dort) und den Ritter auf seinen Platz; er ist wach, ohne eigene Künste. */
    private static Step arrange(Stage stage, double kx, double kz) {
        return Step.server(level -> {
            spawnKnight(level, stage);
            if (!(cyclops(level, stage) instanceof CyclopsEntity cyclops) || !(level.getEntity(stage.knight) instanceof LivingEntity knight)) {
                KingdomsAtWar.LOGGER.warn("[Showcase] Zyklop: nicht gefunden (Zyklop {}, Ritter {})", stage.cyclops, stage.knight);
                return;
            }
            if (knight.isSleeping()) {
                knight.stopSleeping();
            }
            knight.setPose(net.minecraft.world.entity.Pose.STANDING);
            cyclops.setNoAi(false);
            cyclops.miniBoss().rest(level);
            Vec3 p = v(0.0, 2.0, 6.0);
            cyclops.teleportTo(p.x, p.y, p.z);
            cyclops.setDeltaMovement(Vec3.ZERO);
            cyclops.miniBoss().setHome(BlockPos.containing(p));
            turn(cyclops, 0.0f);
            Vec3 k = v(kx, ground(level, kx, kz), kz);
            knight.teleportTo(k.x, k.y, k.z);
            knight.setDeltaMovement(Vec3.ZERO);
            knight.setHealth(knight.getMaxHealth());
            knight.setYRot(180.0f);
            knight.setYBodyRot(180.0f);
            knight.setYHeadRot(180.0f);
            cyclops.miniBoss().wake(level, null);
            cyclops.miniBoss().hold(100000);
            cyclops.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(ISLE).inflate(40.0), e -> e instanceof ItemEntity
                    || e.getType() == ModEntities.SPELL_FX.get() || e.getType() == ModEntities.TROLL_BOULDER.get())) {
                e.discard();
            }
        });
    }

    private static Step attack(Stage stage, String special) {
        return Step.server(level -> {
            if (cyclops(level, stage) instanceof CyclopsEntity cyclops && level.getEntity(stage.knight) instanceof LivingEntity knight) {
                turn(cyclops, 0.0f);
                stage.start = level.getGameTime();
                boolean started = cyclops.miniBoss().force(level, special, knight);
                KingdomsAtWar.LOGGER.info("[Showcase] Zyklop: {} gestartet={}", special, started);
            }
        });
    }

    /** Nach einer Kunst: Er ruht wieder (und lässt los, was er hält). */
    private static Step calm(Stage stage) {
        return Step.server(level -> {
            if (cyclops(level, stage) instanceof CyclopsEntity cyclops) {
                cyclops.miniBoss().rest(level);
                cyclops.setDeltaMovement(Vec3.ZERO);
            }
        });
    }

    /** Polyphem hält still und schaut zum Punkt (etwa zur Kamera). */
    private static Step gaze(Stage stage, Vec3 target) {
        return Step.server(level -> {
            if (cyclops(level, stage) instanceof CyclopsEntity cyclops) {
                Vec3 d = target.subtract(cyclops.getEyePosition());
                float yaw = (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI);
                float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
                cyclops.setNoAi(true);
                cyclops.setYHeadRot(yaw);
                cyclops.setXRot(pitch);
            }
        });
    }

    private static void turn(CyclopsEntity cyclops, float yaw) {
        cyclops.setYRot(yaw);
        cyclops.setYBodyRot(yaw);
        cyclops.setYHeadRot(yaw);
        cyclops.yRotO = yaw;
        cyclops.yBodyRotO = yaw;
        cyclops.yHeadRotO = yaw;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Ein weites Stück lauen Meeres (sechzehn Blöcke tief über Sand), darin die Insel. */
    private static void build(ServerLevel level, Stage stage) {
        BlockPos c = ISLE;
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                level.setBlock(c.offset(dx, -18, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(c.offset(dx, -17, dz), Blocks.SAND.defaultBlockState(), Block.UPDATE_CLIENTS);
                boolean rim = Math.abs(dx) == REACH || Math.abs(dz) == REACH;
                for (int y = -16; y <= -1; y++) {
                    level.setBlock(c.offset(dx, y, dz), rim ? Blocks.STONE.defaultBlockState() : water, Block.UPDATE_CLIENTS);
                }
                for (int y = 0; y <= 24; y++) {
                    if (!level.getBlockState(c.offset(dx, y, dz)).isAir()) {
                        level.setBlock(c.offset(dx, y, dz), air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:lukewarm_ocean", c.getX() - REACH, c.getY() - 18, c.getZ() - REACH, c.getX() + REACH,
                c.getY() + 24, c.getZ() + REACH));
        // die Insel (nicht gedreht)
        SitePiece piece = CyclopsIsle.piece(c, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(c), c);
        List<CyclopsEntity> found = level.getEntitiesOfClass(CyclopsEntity.class, new AABB(c).inflate(30.0), Entity::isAlive);
        if (!found.isEmpty()) {
            stage.cyclops = found.getFirst().getId();
        }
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Zyklop: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
