package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.GhostHoundEntity;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.SpectralRider;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.WildHuntsmanEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.sky.WildHunt;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Wilde Jagd im Bild ({@code wild_hunt}, 3.5.2): eine Gewitternacht über hügeligem Grasland mit einem Steinkreis auf der Kuppe.
 * Der Zug am Himmel (von unten), der Zug aus der Nähe (Jäger, Reiter, Meute), der Wilde Jäger selbst, seine Bossleiste, der Sturmritt,
 * der Blitzspieß, das Jagdhorn, das Mitreißen und die Meute, die einen Ritter hetzt.
 */
final class WildHuntShowcase {
    /** Die Mitte der Bühne (y = Grundhöhe des Graslands). */
    private static final BlockPos C = new BlockPos(-18400, 100, 22400);
    private static final int REACH = 100;

    private WildHuntShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile int hunt = -1;
        volatile int knight = -1;
        volatile long start;
    }

    private static Step atT(Stage stage, int t) {
        return Step.until(() -> {
            var server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
            return server != null && server.overworld().getGameTime() - stage.start >= t - 3;
        }, 600);
    }

    static void hunt(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(7);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule max_block_modifications 8000000", "time set 13500", "weather thunder", "difficulty normal", "gamemode spectator",
                "advancement grant @s only kingdomsatwar:adventure/wild_hunt", "effect clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (C.getX() + 2000) + " " + (C.getY() + 10) + " " + C.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Wilde Jagd: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (C.getX() - 60) >> 4; cx <= (C.getX() + 60) >> 4; cx++) {
                for (int cz = (C.getZ() - 60) >> 4; cz <= (C.getZ() + 60) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 12000));
        steps.add(Step.until(() -> stage.lit, 12000));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SURVIVAL)));
        steps.add(Step.server(level -> tp(level, stage, v(4.0, 3.0, 22.0), v(0.0, 4.0, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));

        // ---- der Zug am Himmel, von unten gesehen: von Westen nach Osten über die Kuppe
        if (Step.wanted("hunt_himmel")) {
            steps.add(Step.server(level -> tp(level, stage, v(0.0, ground(0, 8) + 1.6, 8.0), v(-2.5, 12.0, -6.0))));
            steps.add(Step.waitTicks(30));
            steps.add(Step.server(level -> {
                clear(level, stage);
                double y = C.getY() + 16.0;
                WildHuntsmanEntity hunt = WildHunt.spawn(level, new Vec3(C.getX() - 44.0, y, C.getZ() - 10.0),
                        new Vec3(C.getX() + 60.0, y, C.getZ() - 2.0), false, 2, 3);
                if (hunt != null) {
                    stage.hunt = hunt.getId();
                }
                stage.start = level.getGameTime();
            }));
            // drei Aufnahmen, während der Zug über die Kuppe jagt – die beste kommt auf die Tafel
            steps.add(atT(stage, 44));
            steps.add(Step.screenshot("hunt_himmel_a"));
            steps.add(atT(stage, 60));
            steps.add(Step.screenshot("hunt_himmel"));
            steps.add(atT(stage, 76));
            steps.add(Step.screenshot("hunt_himmel_c"));
            steps.add(Step.server(level -> clear(level, stage)));
            steps.add(Step.waitTicks(10));
        }

        // ---- der Zug aus der Nähe: Jäger, zwei Reiter, voraus die Meute (angehalten, in der Luft)
        if (Step.wanted("hunt_zug")) {
            steps.add(Step.server(level -> {
                clear(level, stage);
                WildHuntsmanEntity hunt = WildHunt.spawn(level, v(-30.0, 16.0, -2.0), v(30.0, 16.0, -2.0), false, 2, 3);
                if (hunt == null) {
                    return;
                }
                stage.hunt = hunt.getId();
                Vec3 at = v(0.0, 16.0, -2.0);
                hunt.teleportTo(at.x, at.y, at.z);
                face(hunt, -90.0f);
                freeze(level, hunt);
            }));
            steps.add(Step.waitTicks(4));
            steps.add(Step.server(level -> {
                if (level.getEntity(stage.hunt) instanceof WildHuntsmanEntity hunt) {
                    int rider = 0;
                    int hound = 0;
                    for (UUID id : hunt.followers()) {
                        if (level.getEntity(id) instanceof Mob f) {
                            boolean dog = f instanceof GhostHoundEntity;
                            Vec3 p = hunt.formation(dog ? hound++ : rider++, dog);
                            f.teleportTo(p.x, p.y, p.z);
                            face(f, -90.0f);
                        }
                    }
                }
            }));
            steps.add(Step.server(level -> tp(level, stage, v(1.0, 16.8, 6.5), v(0.5, 16.3, -2.0))));
            settle(steps, "hunt_zug", 40);
            steps.add(Step.server(level -> clear(level, stage)));
        }

        // ---- der Wilde Jäger: Geweih, Kapuze, Bart, der Spieß – und seine Bossleiste
        if (Step.wanted("hunt_jaeger") || Step.wanted("hunt_bossleiste")) {
            steps.add(Step.server(level -> {
                clear(level, stage);
                spawnKnight(level, stage);
                WildHuntsmanEntity hunt = WildHunt.spawn(level, v(-30.0, 6.0, 0.0), v(30.0, 6.0, 0.0), false, 0, 0);
                if (hunt == null) {
                    return;
                }
                stage.hunt = hunt.getId();
                Vec3 at = v(0.0, ground(0, -4) + 3.5, -4.0);
                hunt.teleportTo(at.x, at.y, at.z);
                face(hunt, -15.0f);
                freeze(level, hunt);
            }));
            steps.add(Step.server(level -> tp(level, stage, v(2.8, ground(0, -4) + 5.4, -0.4), v(0.1, ground(0, -4) + 5.2, -4.0))));
            settle(steps, "hunt_jaeger", 40);
            steps.add(Step.server(level -> {
                if (level.getEntity(stage.hunt) instanceof WildHuntsmanEntity hunt && level.getEntity(stage.knight) instanceof LivingEntity knight) {
                    hunt.setNoAi(false);
                    hunt.notice(level, knight);
                    hunt.miniBoss().hold(100000);
                    hunt.setNoAi(true);
                }
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.hud(true));
            steps.add(Step.waitTicks(45));
            steps.add(Step.screenshot("hunt_bossleiste"));
            steps.add(Step.hud(false));
            steps.add(Step.server(level -> clear(level, stage)));
        }

        // ---- die Künste gegen einen Ritter auf der Wiese (jede mit einer frischen Jagd)
        // der Sturmritt: die Bahn als Lichtstrahl, dann der Sturz
        if (Step.wanted("hunt_sturmritt_ziel") || Step.wanted("hunt_sturmritt")) {
            steps.add(arrange(stage, v(-12.0, ground(-12, -3) + 7.0, -3.0), 0, 0, false));
            steps.add(Step.server(level -> tp(level, stage, v(3.0, ground(3, 5) + 2.0, 5.0), v(-4.0, ground(-4, -1) + 3.2, -1.5))));
            steps.add(Step.waitTicks(25));
            steps.add(attack(stage, "charge"));
            steps.add(atT(stage, WildHuntsmanEntity.CHARGE_WINDUP - 3));
            steps.add(Step.screenshot("hunt_sturmritt_ziel"));
            steps.add(atT(stage, WildHuntsmanEntity.CHARGE_WINDUP + 7));
            steps.add(Step.screenshot("hunt_sturmritt"));
            steps.add(Step.server(level -> clear(level, stage)));
            steps.add(Step.waitTicks(10));
        }
        // der Blitzspieß: der Spieß gen Himmel, Warnkreise – dann die Blitze
        if (Step.wanted("hunt_blitz_warnung") || Step.wanted("hunt_blitz")) {
            steps.add(arrange(stage, v(-5.0, ground(-5, -6) + 7.0, -6.0), 0, 0, true));
            steps.add(Step.server(level -> tp(level, stage, v(6.5, ground(6, 8) + 3.6, 8.0), v(-1.5, ground(0, 0) + 2.6, -2.0))));
            steps.add(Step.waitTicks(25));
            steps.add(attack(stage, "bolt"));
            steps.add(atT(stage, WildHuntsmanEntity.BOLT_WINDUP - 6));
            steps.add(Step.screenshot("hunt_blitz_warnung"));
            steps.add(atT(stage, WildHuntsmanEntity.BOLT_WINDUP + 1));
            steps.add(Step.screenshot("hunt_blitz"));
            steps.add(Step.server(level -> clear(level, stage)));
            steps.add(Step.waitTicks(10));
        }
        // das Jagdhorn: das Horn am Mund, die Hunde kommen
        if (Step.wanted("hunt_horn")) {
            steps.add(arrange(stage, v(-3.0, ground(-3, -6) + 5.0, -6.0), 0, 0, false));
            steps.add(Step.server(level -> tp(level, stage, v(0.6, ground(-3, -6) + 8.2, -4.2), v(-2.7, ground(-3, -6) + 7.6, -5.8))));
            steps.add(Step.waitTicks(25));
            steps.add(attack(stage, "horn"));
            steps.add(atT(stage, 14));
            steps.add(Step.screenshot("hunt_horn"));
            steps.add(Step.server(level -> clear(level, stage)));
            steps.add(Step.waitTicks(10));
        }
        // das Mitreißen: er hat den Ritter gepackt und reißt ihn in die Höhe
        if (Step.wanted("hunt_mitreissen")) {
            steps.add(arrange(stage, v(-7.0, ground(-7, 0) + 5.0, 0.0), 0, 0, true));
            steps.add(Step.server(level -> tp(level, stage, v(3.5, ground(3, 6) + 4.0, 6.0), v(-1.0, ground(0, 0) + 5.0, 0.0))));
            steps.add(Step.waitTicks(25));
            steps.add(attack(stage, "snatch"));
            steps.add(atT(stage, WildHuntsmanEntity.SNATCH_CATCH + 12));
            steps.add(Step.screenshot("hunt_mitreissen"));
            steps.add(Step.server(level -> clear(level, stage)));
            steps.add(Step.waitTicks(10));
        }
        // die Meute hetzt den Ritter, die Reiter kreisen
        if (Step.wanted("hunt_meute")) {
            steps.add(arrange(stage, v(-10.0, ground(-10, -8) + 9.0, -8.0), 1, 3, false));
            steps.add(Step.server(level -> {
                // die Hunde stehen schon im Halbkreis hinter dem Ritter, der Reiter darüber
                if (level.getEntity(stage.hunt) instanceof WildHuntsmanEntity hunt) {
                    double[][] spots = {{-4.5, 0.5}, {-2.5, -4.0}, {1.5, -4.5}};
                    int hound = 0;
                    for (UUID id : hunt.followers()) {
                        if (level.getEntity(id) instanceof Mob f) {
                            Vec3 p = f instanceof GhostHoundEntity && hound < spots.length
                                    ? v(spots[hound][0], ground((int) spots[hound][0], (int) spots[hound][1]) + 0.6, spots[hound++][1])
                                    : v(-3.0, ground(-3, -6) + 6.0, -6.0);
                            f.teleportTo(p.x, p.y, p.z);
                            Vec3 d = v(0.0, 0.0, 0.0).subtract(p);
                            face(f, (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI));
                        }
                    }
                }
            }));
            steps.add(Step.server(level -> tp(level, stage, v(4.2, ground(4, 4) + 2.4, 4.2), v(-0.8, ground(0, 0) + 0.8, -0.8))));
            steps.add(Step.waitTicks(4));
            steps.add(Step.server(level -> {
                stage.start = level.getGameTime();
                if (level.getEntity(stage.hunt) instanceof WildHuntsmanEntity hunt) {
                    hunt.setNoAi(false);
                }
            }));
            // drei Aufnahmen, während die Meute den Ritter hetzt
            steps.add(atT(stage, 16));
            steps.add(Step.screenshot("hunt_meute_a"));
            steps.add(atT(stage, 30));
            steps.add(Step.screenshot("hunt_meute"));
            steps.add(atT(stage, 48));
            steps.add(Step.screenshot("hunt_meute_c"));
            steps.add(Step.server(level -> clear(level, stage)));
        }
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static Vec3 v(double x, double y, double z) {
        return new Vec3(C.getX() + x + 0.5, C.getY() + y, C.getZ() + z + 0.5);
    }

    /** Die Höhe des Graslands (über der Grundhöhe) an dieser Stelle (eigene Koordinaten). */
    private static int height(int dx, int dz) {
        double h = 2.2 * Math.sin(dx / 15.0) * Math.cos(dz / 19.0) + 1.6 * Math.sin((dx + dz) / 27.0) + 1.0 * Math.cos((dx - 2 * dz) / 21.0);
        double hill = 10.0 * Math.max(0.0, 1.0 - Math.hypot(dx + 22.0, dz + 34.0) / 26.0);
        double flat = Math.max(0.0, 1.0 - Math.hypot(dx, dz) / 14.0);
        return (int) Math.round(h * (1.0 - flat * 0.8) + hill);
    }

    /** Der erste freie Block über dem Gras (eigene Koordinaten). */
    private static double ground(int x, int z) {
        return height(x, z) + 1.0;
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot(name));
    }

    /** Hält ein Wesen an (in der Luft, die Tiere bewegen sich weiter im Galopp). */
    private static void freeze(ServerLevel level, WildHuntsmanEntity hunt) {
        hunt.setDeltaMovement(Vec3.ZERO);
        hunt.setNoAi(true);
        for (UUID id : hunt.followers()) {
            if (level.getEntity(id) instanceof Mob f) {
                f.setDeltaMovement(Vec3.ZERO);
                f.setNoAi(true);
            }
        }
    }

    private static void face(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.yRotO = yaw;
        mob.yBodyRotO = yaw;
        mob.yHeadRotO = yaw;
    }

    /** Räumt die Jagd und alles, was sie hinterließ, fort. */
    private static void clear(ServerLevel level, Stage stage) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(C).inflate(90.0, 60.0, 90.0), e -> e instanceof SpectralRider
                || e instanceof GhostHoundEntity || e.getType() == ModEntities.SPELL_FX.get())) {
            e.discard();
        }
        stage.hunt = -1;
        if (level.getEntity(stage.knight) instanceof LivingEntity knight) {
            Vec3 k = v(0.0, ground(0, 0), 0.0);
            knight.teleportTo(k.x, k.y, k.z);
            knight.setDeltaMovement(Vec3.ZERO);
            knight.setHealth(knight.getMaxHealth());
            knight.fallDistance = 0.0f;
        }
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
        Vec3 k = v(0.0, ground(0, 0), 0.0);
        knight.snapTo(k.x, k.y, k.z, 160.0f, 0.0f);
        knight.setNoAi(true);
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4000.0);
        knight.setHealth(4000.0f);
        knight.setPersistenceRequired();
        level.addFreshEntity(knight);
        stage.knight = knight.getId();
    }

    /** Eine frische Jagd (mit {@code riders} Reitern und {@code hounds} Hunden), die den Ritter hetzt; der Jäger steht bei {@code at}. */
    private static Step arrange(Stage stage, Vec3 at, int riders, int hounds, boolean enraged) {
        return Step.server(level -> {
            clear(level, stage);
            spawnKnight(level, stage);
            if (!(level.getEntity(stage.knight) instanceof LivingEntity knight)) {
                return;
            }
            WildHuntsmanEntity hunt = WildHunt.spawn(level, at.add(-20.0, 0.0, 0.0), at.add(20.0, 0.0, 0.0), false, riders, hounds);
            if (hunt == null) {
                return;
            }
            stage.hunt = hunt.getId();
            hunt.teleportTo(at.x, at.y, at.z);
            hunt.notice(level, knight);
            hunt.miniBoss().hold(100000);
            hunt.setEnraged(enraged);
            hunt.setNoAi(true);
            Vec3 d = knight.position().subtract(at);
            face(hunt, (float) (Math.atan2(-d.x, d.z) * 180.0 / Math.PI));
        });
    }

    private static Step attack(Stage stage, String special) {
        return Step.server(level -> {
            if (level.getEntity(stage.hunt) instanceof WildHuntsmanEntity hunt && level.getEntity(stage.knight) instanceof LivingEntity knight) {
                hunt.setNoAi(false);
                stage.start = level.getGameTime();
                boolean started = hunt.miniBoss().force(level, special, knight);
                KingdomsAtWar.LOGGER.info("[Showcase] Wilde Jagd: {} gestartet={}", special, started);
            }
        });
    }

    // =====================================================================================
    // Bauen: hügeliges Grasland mit einzelnen Bäumen, Felsen und einem Steinkreis auf der Kuppe
    // =====================================================================================

    private static void build(ServerLevel level) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        java.util.Random random = new java.util.Random(52);
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                int h = height(dx, dz);
                for (int y = -8; y <= 150; y++) {
                    BlockPos p = C.offset(dx, y, dz);
                    BlockState want = y < h - 3 ? stone : y < h ? dirt : y == h ? grass : air;
                    if (y == h + 1 && random.nextInt(4) == 0) {
                        want = random.nextInt(6) == 0 ? Blocks.FERN.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState();
                    }
                    if (level.getBlockState(p) != want) {
                        level.setBlock(p, want, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        // einzelne Bäume
        int[][] trees = {{-24, 14}, {18, -20}, {30, 12}, {-40, -8}, {12, 30}, {-14, 34}, {40, -36}, {-52, 24}};
        for (int[] t : trees) {
            oak(level, t[0], t[1], 5 + random.nextInt(2));
        }
        // der Steinkreis auf der Kuppe und ein toter Baum daneben
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2.0 / 7.0;
            int x = (int) Math.round(-22 + Math.cos(a) * 5.0);
            int z = (int) Math.round(-34 + Math.sin(a) * 5.0);
            int h = height(x, z);
            for (int y = 1; y <= 3 + (i % 2); y++) {
                level.setBlock(C.offset(x, h + y, z), (y == 1 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        int th = height(-29, -30);
        for (int y = 1; y <= 6; y++) {
            level.setBlock(C.offset(-29, th + y, -30), Blocks.SPRUCE_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(C.offset(-28, th + 5, -30), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(C.offset(-30, th + 4, -30), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
        // Felsbrocken
        int[][] rocks = {{9, -6}, {-7, 9}, {22, 4}, {-16, -12}};
        for (int[] r : rocks) {
            int h = height(r[0], r[1]);
            level.setBlock(C.offset(r[0], h + 1, r[1]), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(C.offset(r[0] + 1, h + 1, r[1]), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(C.offset(r[0], h + 2, r[1]), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                "fillbiome %d %d %d %d %d %d minecraft:savanna", C.getX() - REACH, C.getY() - 8, C.getZ() - REACH, C.getX() + REACH,
                C.getY() + 60, C.getZ() + REACH));
    }

    private static void oak(ServerLevel level, int x, int z, int trunk) {
        int h = height(x, z);
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = 1; y <= trunk; y++) {
            level.setBlock(C.offset(x, h + y, z), log, Block.UPDATE_CLIENTS);
        }
        for (int dy = trunk - 2; dy <= trunk + 2; dy++) {
            int r = dy >= trunk + 1 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r && Math.abs(dz) == r && (dy + dx + dz) % 2 == 0) {
                        continue;
                    }
                    BlockPos p = C.offset(x + dx, h + dy, z + dz);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, leaves, Block.UPDATE_CLIENTS);
                    }
                }
            }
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Wilde Jagd: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }

    @SuppressWarnings("unused")
    private static @Nullable WildHuntsmanEntity huntsman(ServerLevel level, Stage stage) {
        return level.getEntity(stage.hunt) instanceof WildHuntsmanEntity h ? h : null;
    }
}
