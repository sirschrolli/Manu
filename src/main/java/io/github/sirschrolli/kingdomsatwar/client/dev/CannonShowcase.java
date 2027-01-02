package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.siege.PowderKegEntity;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.siege.WallCollapse;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.Deque;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Vorführung der Drachenkanone (seit 2.0, Teil 10): {@code kanone_bild} zeigt sie, Kugeln und Pulverfass aus der Nähe, {@code kanone_burg} schießt eine Bresche in die Mauer einer
 * echten Burg, {@code kanone_tor} sprengt mit rollenden Fässern ihr Tor.
 */
final class CannonShowcase {
    private CannonShowcase() {}

    static SiegeWeaponEntity cannon(ServerLevel level, Vec3 at, float yaw, int ammo) {
        SiegeWeaponEntity cannon = ModEntities.CANNON.get().create(level, EntitySpawnReason.COMMAND);
        cannon.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        cannon.setHealthFraction(1.0f);
        cannon.setAmmo(ammo);
        level.addFreshEntity(cannon);
        return cannon;
    }

    /** Ein Kanonier (Belagerungsknecht) an der Kanone. */
    private static SoldierEntity gunner(ServerLevel level, SiegeWeaponEntity cannon) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.ENGINEER).get().create(level, EntitySpawnReason.COMMAND);
        soldier.snapTo(cannon.getX(), cannon.getY(), cannon.getZ(), cannon.getYRot(), 0.0f);
        soldier.setPersistenceRequired();
        level.addFreshEntity(soldier);
        soldier.startRiding(cannon, true, true);
        return soldier;
    }

    static void portrait(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            SiegeWeaponEntity cannon = cannon(level, new Vec3(OX, stage.y, OZ), 40.0f, 12);
            gunner(level, cannon);
            for (int i = 0; i < 3; i++) {
                PowderKegEntity.place(level, new Vec3(OX + 2.4 + i * 0.9, stage.y, OZ - 0.8 + (i % 2) * 0.7), i * 40.0f, null);
            }
            var drum = io.github.sirschrolli.kingdomsatwar.registry.Camps.WAR_DRUM.get().defaultBlockState();
            level.setBlockAndUpdate(BlockPos.containing(OX - 3.0, stage.y, OZ + 0.5), drum);
        }));
        steps.add(RulerShowcase.at(stage, 2.6, 2.2, 5.6, 0.4, 0.9, 0.0));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.screenshot("kanone_1"));
        steps.add(RulerShowcase.at(stage, -3.4, 1.7, 3.2, -0.4, 0.9, 0.2));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("kanone_2"));
        steps.add(RulerShowcase.at(stage, 1.6, 2.6, -4.4, 0.0, 0.8, 0.0));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("kanone_3_hinten"));
        steps.add(RulerShowcase.at(stage, 3.6, 1.6, 2.4, 3.2, 0.5, -0.6));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("kanone_4_faesser"));
        steps.add(RulerShowcase.at(stage, -2.0, 1.9, 2.6, -2.6, 0.6, 0.5));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot("kanone_5_trommel"));
        for (int i = 0; i < 2; i++) {
            String item = i == 0 ? "cannonball" : "powder_keg";
            steps.add(Step.command("gamemode creative"));
            steps.add(Step.command("item replace entity @s weapon.mainhand with kingdomsatwar:" + item));
            steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
            steps.add(Step.hud(true));                                                      // ohne Anzeige zeichnet Minecraft auch die Hand nicht
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("kanone_hand_" + item));
            steps.add(Step.hud(false));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("kanone_f5_" + item));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)));
        }
    }

    // =====================================================================================
    // An einer echten Burg
    // =====================================================================================

    private static void world(Deque<Step> steps, double[] c) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(9);
            minecraft.options.fov().set(55);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"difficulty normal", "gamemode spectator", "gamerule spawn_monsters false", "gamerule advance_time false", "time set 2600", "weather clear"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(level -> {
            CastleShowcase.place(level, Realm.EISENMARK, 6000, 6000, c);
            int x = (int) Math.floor(c[0]);
            int y = (int) c[2];
            int z = (int) Math.floor(c[1]);
            WallCollapse.devCastle(Realm.EISENMARK, new net.minecraft.world.level.levelgen.structure.BoundingBox(x - 44, y - 12, z - 44, x + 44, y + 60, z + 44));
            // Wiese statt Wüste rundherum, mit etwas Gras darauf
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int dx = -96; dx <= 96; dx++) {
                for (int dz = -96; dz <= 96; dz++) {
                    int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x + dx, z + dz) - 1;
                    var state = level.getBlockState(pos.set(x + dx, top, z + dz));
                    if (state.is(net.minecraft.tags.BlockTags.SAND) || state.is(net.minecraft.world.level.block.Blocks.SANDSTONE)) {
                        level.setBlock(pos, net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                        if ((dx * 7919 ^ dz * 104729) % 9 == 0) {
                            level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }));
        steps.add(Step.until(() -> c[3] != 0, 6000));
    }

    /** Aus der Lage in der Burg (Osten +x, Tor im Süden +z) in die Welt. */
    private static Vec3 spot(double[] c, double x, double y, double z) {
        Rotation r = Rotation.values()[(int) c[4]];
        double[] p = switch (r) {
            case NONE -> new double[] {x, z};
            case CLOCKWISE_90 -> new double[] {-z, x};
            case CLOCKWISE_180 -> new double[] {-x, -z};
            case COUNTERCLOCKWISE_90 -> new double[] {z, -x};
        };
        return new Vec3(c[0] + p[0], c[2] + y, c[1] + p[1]);
    }

    private static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        level.getChunkAt(pos);
        return new Vec3(at.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()), at.z);
    }

    private static float yaw(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    /** Die Kamera steht für dieses eine Bild genau hier (auch zwischen zwei Ticks). */
    private static void eye(Minecraft minecraft, Vec3 eye, Vec3 target) {
        LocalPlayer player = minecraft.player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static Step stand(double[] c, double[] view) {
        return Step.once(minecraft -> {
            Vec3 e = spot(c, view[0], view[1], view[2]);
            Vec3 t = spot(c, view[3], view[4], view[5]);
            Vec3 d = t.subtract(e);
            minecraft.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", e.x, e.y - 1.62, e.z, Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0,
                    -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)))));
        });
    }

    private static void film(Deque<Step> steps, double[] c, String name, int ticks, IntConsumer before, DoubleFunction<double[]> path) {
        steps.add(Step.record(name, ticks, before, f -> 2, t -> {
            double[] v = path.apply(t);
            eye(Minecraft.getInstance(), spot(c, v[0], v[1], v[2]), spot(c, v[3], v[4], v[5]));
        }));
    }

    private static void later(Consumer<ServerLevel> job) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> job.accept(Minecraft.getInstance().getSingleplayerServer().overworld()));
    }

    /** Eine Kamerafahrt: je Zeile Tick, Auge (3), Ziel (3); dazwischen weich. */
    private static double[] ride(double[][] keys, double t) {
        int i = 0;
        while (i < keys.length - 2 && t > keys[i + 1][0]) {
            i++;
        }
        double[] a = keys[i];
        double[] b = keys[i + 1];
        double[] v = mix(a, b, (t - a[0]) / Math.max(1.0e-6, b[0] - a[0]));
        return new double[] {v[1], v[2], v[3], v[4], v[5], v[6]};
    }

    private static double[] mix(double[] a, double[] b, double t) {
        double s = Math.clamp(t, 0.0, 1.0);
        s = s * s * (3.0 - 2.0 * s);
        double[] out = new double[a.length];
        for (int i = 0; i < a.length; i++) {
            out[i] = a[i] + (b[i] - a[i]) * s;
        }
        return out;
    }

    /** Drei Kanonen schießen eine Bresche in die Ostmauer. */
    static void castle(Deque<Step> steps) {
        double[] c = new double[5];
        int[] ids = new int[3];
        world(steps, c);
        double[] first = {52.0, 7.0, 15.0, 32.0, 4.0, 0.0};
        steps.add(stand(c, first));
        steps.add(Step.waitTicks(100));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.server(level -> {
            for (int i = 0; i < 3; i++) {
                Vec3 at = ground(level, spot(c, 50.0 + (i == 1 ? 0.0 : 1.5), 0.0, (i - 1) * 4.6));
                // (Bäume und Gebüsch weg, damit man etwas sieht)
                SiegeWeaponEntity cannon = cannon(level, at, yaw(at, spot(c, 30.0, 0.0, (i - 1) * 2.4)), 12);
                gunner(level, cannon);
                ids[i] = cannon.getId();
                KingdomsAtWar.LOGGER.info("[Showcase] Kanone {} bei {} (Hof auf {})", i, at, c[2]);
            }
        }));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("burg_vorher"));
        film(steps, c, "film_bresche", 210, f -> later(level -> {
            // zwei Salven: erst drei Schüsse nebeneinander, dann noch einmal
            int[] when = {8, 14, 20, 74, 80, 86};
            for (int k = 0; k < when.length; k++) {
                if (f <= when[k] && f > when[k] - 8 && level.getEntity(ids[k % 3]) instanceof SiegeWeaponEntity cannon) {
                    int lane = k % 3 - 1;
                    cannon.devPose(1000);
                    Vec3 goal = spot(c, 30.5, k < 3 ? 2.4 : 3.6, lane * (k < 3 ? 2.6 : 2.0));
                    cannon.turnToward(yaw(cannon.position(), goal), 180.0f);
                    cannon.aimAt(goal);
                    if (f == when[k]) {
                        cannon.fire(level, null);
                    }
                }
            }
        }), t -> ride(new double[][] {{0, 57.5, 3.6, 10.0, 47.0, 2.0, 0.0}, {30, 56.5, 3.9, 10.0, 42.0, 2.6, 0.0}, {66, 53.0, 5.2, 12.0, 33.0, 4.4, 0.0},
                {96, 51.0, 5.4, 12.5, 31.5, 4.4, 0.0}, {150, 44.0, 5.4, 10.5, 30.0, 3.6, 0.0}, {210, 40.0, 5.0, 7.5, 29.0, 3.4, 0.0}}, t));
        steps.add(Step.waitTicks(60));
        steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Burg: {} Blöcke anders, läuft noch: {}", WallCollapse.damage(level, Realm.EISENMARK), WallCollapse.running())));
        double[][] views = {{47.0, 7.0, 9.0, 30.0, 3.0, 0.0}, {38.0, 5.0, 2.0, 28.0, 3.0, 0.0}, {18.0, 6.0, 6.0, 30.0, 3.0, 0.0}, {34.0, 16.0, 14.0, 30.0, 2.0, 0.0}};
        for (int i = 0; i < views.length; i++) {
            steps.add(stand(c, views[i]));
            steps.add(Step.waitTicks(30));
            steps.add(Step.screenshot("burg_bresche_" + i));
        }
    }

    /** Zwei Fässer rollen ans Tor, die Lunten brennen. */
    static void gate(Deque<Step> steps) {
        double[] c = new double[5];
        int[] ids = new int[2];
        world(steps, c);
        double[] first = {9.0, 5.0, 56.0, 0.0, 3.0, 36.0};
        steps.add(stand(c, first));
        steps.add(Step.waitTicks(100));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.screenshot("tor_vorher"));
        film(steps, c, "film_tor", 150, f -> later(level -> {
            for (int i = 0; i < 2; i++) {
                if (f == 2 + i * 10) {
                    Vec3 at = ground(level, spot(c, i * 1.6 - 0.8, 0.0, 47.0));
                    PowderKegEntity keg = PowderKegEntity.place(level, at, 0.0f, null);
                    if (keg != null) {
                        keg.light(level, 84 - i * 10);
                        keg.kick(level, spot(c, 0.0, 0.0, 34.0).subtract(at));
                        ids[i] = keg.getId();
                    }
                } else if (f > 12 && f % 8 == 0 && f < 70 && level.getEntity(ids[i]) instanceof PowderKegEntity keg && keg.lies()) {
                    Vec3 goal = spot(c, i * 1.0 - 0.5, 0.0, 33.0);
                    if (keg.position().subtract(goal).horizontalDistance() > 2.0) {
                        keg.kick(level, goal.subtract(keg.position()));
                    }
                }
            }
        }), t -> ride(new double[][] {{0, 2.3, 1.9, 50.2, -0.3, 0.7, 45.5}, {18, 2.8, 2.0, 46.6, -0.2, 0.9, 40.0}, {44, 3.6, 2.3, 42.6, 0.0, 1.2, 36.6},
                {68, 3.8, 2.4, 42.4, 0.0, 1.3, 36.4}, {90, 7.2, 3.2, 47.6, 0.0, 3.2, 36.0}, {150, 7.4, 4.6, 47.6, 0.0, 4.4, 34.5}}, t));
        steps.add(Step.waitTicks(40));
        steps.add(stand(c, new double[] {6.0, 5.0, 46.0, 0.0, 3.0, 32.0}));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("tor_nachher"));
    }
}
