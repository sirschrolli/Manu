package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.centaur.Centaur;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Inns;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Die Zentauren im Bild ({@code centaur}, 3.4.6): eine Savanne mit sanften Hügeln, Akazien, Grasbüscheln und groben Erdflecken. Ein
 * Trupp auf dem Hügel, die fünf Gestalten nebeneinander, ein Gesicht von nah, ein Zentaur im Anschlag (in der Hüfte gedreht), das
 * Aufbäumen gegen einen Wegelagerer, aus eigener Sicht mit der goldenen Karotte (Herzen über dem Trupp), der Trupp im Galopp, der
 * Anführer auf dem Hügel im Abendrot und in der Dämmerung die Rückendeckung: Pfeile fliegen über einen Reisenden hinweg auf Zombies.
 */
final class CentaurShowcase {
    /** Die Mitte der Steppe (die Bühne ist dort flach). */
    private static final BlockPos STEPPE = new BlockPos(27800, 100, -7400);
    private static final int WIDE = 64;
    private static final int DEEP = 52;
    /** Der Hügel im Norden. */
    private static final int HILL_X = 8;
    private static final int HILL_Z = -28;

    private CentaurShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        final List<UUID> cast = new ArrayList<>();
        volatile UUID leader;
    }

    static void centaur(Deque<Step> steps) {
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
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_mobs false", "gamerule advance_time false",
                "gamerule advance_weather false", "gamerule max_block_modifications 2000000", "time set 6000", "weather clear",
                "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + STEPPE.getX() + " " + (STEPPE.getY() + 10) + " " + (STEPPE.getZ() + 20) + " 180 15"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Zentauren: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (STEPPE.getX() - WIDE) >> 4; cx <= (STEPPE.getX() + WIDE) >> 4; cx++) {
                for (int cz = (STEPPE.getZ() - DEEP) >> 4; cz <= (STEPPE.getZ() + DEEP) >> 4; cz++) {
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
            Vec3 c = at(0, 10);
            look(player, c.x, c.y, c.z, c.x, c.y, c.z - 20.0);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(100));

        // ---- der Trupp auf dem Hügel
        steps.add(fov(55));
        steps.add(sync(level -> {
            double[][] band = {{8.0, -24.8, 0.0}, {5.0, -26.4, -18.0}, {11.2, -26.8, 20.0}, {6.6, -29.2, -6.0}, {10.0, -29.6, 12.0}};
            int[] looks = {3, 0, 1, 2, 4};
            for (int i = 0; i < band.length; i++) {
                Centaur c = centaur(level, at(band[i][0], band[i][1]), (float) band[i][2], looks[i]);
                c.setYHeadRot((float) band[i][2] + (i % 2 == 0 ? 14.0f : -16.0f));
                stage.cast.add(c.getUUID());
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, at(6.4, -17.8).add(0.0, 1.5, 0.0), at(8.0, -27.0).add(0.0, 1.3, 0.0))));
        settle(steps, "centaur_trupp", 40);
        steps.add(sync(level -> clear(level, stage)));

        // ---- die fünf Gestalten nebeneinander
        steps.add(sync(level -> {
            float[] heads = {18.0f, -10.0f, 6.0f, -14.0f, 12.0f};
            for (int i = 0; i < 5; i++) {
                Centaur c = centaur(level, at(-5.2 + i * 2.6, 8.0), 0.0f, i);
                c.setYHeadRot(heads[i]);
                stage.cast.add(c.getUUID());
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, at(0.0, 17.0).add(0.0, 0.9, 0.0), at(0.0, 8.0).add(0.0, 1.3, 0.0))));
        settle(steps, "centaur_gestalten", 30);
        steps.add(sync(level -> clear(level, stage)));

        // ---- ein Gesicht von nah
        steps.add(fov(60));
        steps.add(sync(level -> stage.cast.add(centaur(level, at(-6.0, 0.0), 30.0f, 3).getUUID())));
        steps.add(Step.server(level -> {
            Vec3 face = at(-6.0, 0.0).add(ahead(30.0f).scale(0.74)).add(0.0, 2.25, 0.0);
            Vec3 side = new Vec3(ahead(30.0f).z, 0.0, -ahead(30.0f).x);
            tp(level, stage, face.add(ahead(30.0f).scale(1.55)).add(side.scale(0.5)).add(0.0, 0.05, 0.0), face.add(0.0, -0.35, 0.0));
        }));
        settle(steps, "centaur_gesicht", 20);
        steps.add(sync(level -> clear(level, stage)));

        // ---- im Anschlag: das Pferd quer, der Mensch dreht sich in der Hüfte nach dem Ziel und spannt den Bogen
        steps.add(sync(level -> {
            Centaur c = centaur(level, at(6.0, -2.0), 100.0f, 0);
            c.setYHeadRot(40.0f);
            c.setXRot(-4.0f);
            c.setAggressive(true);
            c.startUsingItem(InteractionHand.MAIN_HAND);
            stage.cast.add(c.getUUID());
        }));
        steps.add(Step.server(level -> {
            Vec3 torso = at(6.0, -2.0).add(ahead(100.0f).scale(0.5)).add(0.0, 1.7, 0.0);
            Vec3 aim = ahead(40.0f);
            Vec3 right = new Vec3(-aim.z, 0.0, aim.x);
            Vec3 cam = aim.scale(0.55).add(right.scale(0.84)).normalize();
            tp(level, stage, torso.add(cam.scale(3.0)).add(0.0, 0.2, 0.0), torso.add(aim.scale(0.4)).add(0.0, -0.2, 0.0));
        }));
        settle(steps, "centaur_anschlag", 40);
        steps.add(sync(level -> clear(level, stage)));

        // ---- das Aufbäumen gegen einen Wegelagerer
        steps.add(sync(level -> {
            Centaur c = centaur(level, at(-4.0, -8.0), -90.0f, 2);
            stage.cast.add(c.getUUID());
            stage.leader = c.getUUID();
            Mob foe = ModEntities.PILLAGER.get().create(level, EntitySpawnReason.COMMAND);
            Vec3 f = at(-1.3, -8.0);
            foe.snapTo(f.x, f.y, f.z, 90.0f, 0.0f);
            turn(foe, 90.0f, 0.0f);
            foe.setNoAi(true);
            foe.setPersistenceRequired();
            foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            level.addFreshEntity(foe);
            stage.cast.add(foe.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, at(-3.2, -3.2).add(0.0, 1.6, 0.0), at(-3.0, -8.0).add(0.0, 1.5, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> withCentaur(level, stage.leader, c -> level.broadcastEntityEvent(c, Centaur.EVENT_KICK))));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("centaur_tritt"));
        steps.add(Step.waitTicks(20));
        steps.add(sync(level -> clear(level, stage)));
        steps.add(fov(70));

        // ---- aus eigener Sicht: die goldene Karotte – Herzen über dem Trupp
        steps.add(sync(level -> {
            double[][] band = {{-0.8, -3.4, 0.0, 0}, {2.6, -5.4, -20.0, 4}, {-4.0, -5.8, 24.0, 1}};
            for (double[] b : band) {
                Centaur c = centaur(level, at(b[0], b[1]), (float) b[2], (int) b[3]);
                stage.cast.add(c.getUUID());
            }
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.GOLDEN_CARROT, 5));
            player.getInventory().setItem(1, new ItemStack(Items.BOW));
            player.getInventory().setItem(2, new ItemStack(Items.ARROW, 32));
            player.getInventory().setItem(3, new ItemStack(Items.BREAD, 12));
            player.getInventory().setSelectedSlot(0);
            Vec3 me = at(0.4, 2.6);
            Vec3 face = at(-0.8, -3.4).add(0.0, 2.3, 0.6);
            look(player, me.x, me.y, me.z, face.x, face.y, face.z);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(120));
        steps.add(clearHud());
        steps.add(sync(level -> hearts(level, stage)));
        steps.add(Step.waitTicks(5));
        steps.add(sync(level -> hearts(level, stage)));
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot("centaur_freund"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            clear(level, stage);
        }));
        steps.add(Step.waitTicks(20));

        // ---- der Trupp im Galopp (sie reiten wirklich; die Welt hält an, wenn der Anführer vor der Kamera ist)
        steps.add(fov(60));
        steps.add(sync(level -> {
            double[][] band = {{-14.0, 3.0, 3}, {-17.0, 6.2, 1}, {-18.5, 0.6, 4}, {-21.0, 4.2, 0}};
            for (int i = 0; i < band.length; i++) {
                Centaur c = centaur(level, at(band[i][0], band[i][1]), -90.0f, (int) band[i][2]);
                c.setNoAi(false);
                c.rideOut(at(band[i][0] + 26.0, band[i][1] + 0.5), 1.65);
                stage.cast.add(c.getUUID());
                if (i == 0) {
                    stage.leader = c.getUUID();
                }
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, at(1.0, 11.0).add(0.0, 0.6, 0.0), at(-2.5, 3.2).add(0.0, 1.2, 0.0))));
        steps.add(serverUntil(level -> {
            if (level.getEntity(stage.leader) instanceof Centaur c && c.getX() >= STEPPE.getX() + 0.5) {
                ShowcaseRunner.freezeAt(level.getGameTime() + 1);
                return true;
            }
            return false;
        }, 400));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("centaur_galopp"));
        steps.add(Step.thaw());
        steps.add(sync(level -> clear(level, stage)));

        // ---- Rückendeckung: Pfeile fliegen über einen Reisenden hinweg auf die Wegelagerer, die es auf ihn abgesehen haben
        steps.add(Step.command("time set 10200"));
        steps.add(sync(level -> {
            Centaur a = centaur(level, at(-2.4, 8.0), 172.0f, 3);
            Centaur b = centaur(level, at(2.6, 9.4), 190.0f, 0);
            for (Centaur c : List.of(a, b)) {
                c.setAggressive(true);
                c.startUsingItem(InteractionHand.MAIN_HAND);
                c.setXRot(-3.0f);
                stage.cast.add(c.getUUID());
            }
            TravelerEntity friend = Inns.TRAVELER.get().create(level, EntitySpawnReason.COMMAND);
            friend.setup(TravelerEntity.Kind.MERCENARY, 1, "Aldo", null, null, Long.MAX_VALUE);
            Vec3 f = at(0.2, 3.6);
            friend.snapTo(f.x, f.y, f.z, 180.0f, 0.0f);
            turn(friend, 180.0f, 0.0f);
            friend.setNoAi(true);
            friend.setPersistenceRequired();
            friend.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            level.addFreshEntity(friend);
            stage.cast.add(friend.getUUID());
            double[][] foes = {{-2.8, -1.6, -6.0}, {1.0, -3.6, 8.0}, {4.0, -1.0, 18.0}};
            for (double[] z : foes) {
                Mob foe = ModEntities.PILLAGER.get().create(level, EntitySpawnReason.COMMAND);
                Vec3 p = at(z[0], z[1]);
                foe.snapTo(p.x, p.y, p.z, (float) z[2], 0.0f);
                turn(foe, (float) z[2], 0.0f);
                foe.setNoAi(true);
                foe.setPersistenceRequired();
                foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                level.addFreshEntity(foe);
                stage.cast.add(foe.getUUID());
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, at(0.6, 13.6).add(0.0, 1.9, 0.0), at(0.4, -1.5).add(0.0, 1.0, 0.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> {
            // drei Pfeile in der Luft, schon auf halbem Weg
            double[][] shots = {{-2.4, 8.0, -2.8, -1.6, 0.12}, {2.6, 9.4, 1.0, -3.6, 0.22}, {-2.4, 8.0, 4.0, -1.0, 0.02}};
            for (double[] s : shots) {
                Vec3 from = at(s[0], s[1]).add(0.0, 2.1, 0.0);
                Vec3 to = at(s[2], s[3]).add(0.0, 1.4, 0.0);
                Vec3 pos = from.lerp(to, s[4]).add(0.0, 0.5, 0.0);
                Arrow arrow = new Arrow(level, pos.x, pos.y, pos.z, new ItemStack(Items.ARROW), null);
                Vec3 d = to.subtract(from);
                arrow.shoot(d.x, d.y + d.horizontalDistance() * 0.05, d.z, 1.9f, 0.0f);
                level.addFreshEntity(arrow);
                stage.cast.add(arrow.getUUID());
            }
            ShowcaseRunner.freezeAt(level.getGameTime() + 3);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("centaur_rueckendeckung"));
        steps.add(Step.thaw());
        steps.add(sync(level -> clear(level, stage)));

        // ---- der Anführer auf dem Hügel im Abendrot, neben der einsamen Akazie
        steps.add(fov(50));
        steps.add(Step.command("time set 12600"));
        steps.add(sync(level -> {
            Centaur c = centaur(level, at(HILL_X - 0.5, HILL_Z + 0.5), 0.0f, 2);
            c.setYHeadRot(55.0f);
            stage.cast.add(c.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, at(15.5, -26.8).add(0.0, 1.3, 0.0), at(HILL_X - 1.5, HILL_Z).add(0.0, 1.9, 0.0))));
        settle(steps, "centaur_abend", 40);
        steps.add(Step.quit());
    }

    private static Step fov(int degrees) {
        return Step.once(minecraft -> minecraft.options.fov().set(degrees));
    }

    // =====================================================================================
    // Die Zentauren
    // =====================================================================================

    /** Wohin er schaut (nach seinem Blickwinkel). */
    private static Vec3 ahead(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private static Centaur centaur(ServerLevel level, Vec3 at, float yaw, int look) {
        Centaur centaur = Legends.CENTAUR.get().create(level, EntitySpawnReason.COMMAND);
        centaur.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        turn(centaur, yaw, 0.0f);
        centaur.setVariant(look);
        centaur.setNoAi(true);
        centaur.setPersistenceRequired();
        level.addFreshEntity(centaur);
        return centaur;
    }

    private static void turn(Mob mob, float yaw, float pitch) {
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setXRot(pitch);
        mob.xRotO = pitch;
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.yHeadRotO = yaw;
        mob.yBodyRotO = yaw;
    }

    private static void withCentaur(ServerLevel level, UUID id, Consumer<Centaur> action) {
        if (id != null && level.getEntity(id) instanceof Centaur centaur && centaur.isAlive()) {
            action.accept(centaur);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Zentauren: kein Zentaur");
    }

    /** Herzen über allen Zentauren im Bild. */
    private static void hearts(ServerLevel level, Stage stage) {
        for (UUID id : stage.cast) {
            if (level.getEntity(id) instanceof Centaur centaur) {
                level.broadcastEntityEvent(centaur, Centaur.EVENT_FRIEND);
            }
        }
    }

    /** Alle Darsteller des letzten Bildes verschwinden. */
    private static void clear(ServerLevel level, Stage stage) {
        for (UUID id : stage.cast) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                entity.discard();
            }
        }
        stage.cast.clear();
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    // =====================================================================================
    // Bauen: eine Savanne mit Hügeln und Akazien
    // =====================================================================================

    /** Die Höhe des Bodens (oberster fester Block) an dieser Stelle: sanfte Wellen, in der Mitte flach, im Norden ein Hügel. */
    private static int ground(int dx, int dz) {
        double h = 1.4 * Math.sin(dx * 0.045 + 0.3) * Math.cos(dz * 0.05 - 0.6) + 0.8 * Math.sin((dx - dz) * 0.09)
                + 0.4 * Math.cos(dx * 0.13 + dz * 0.07);
        double flat = Math.exp(-(dx * dx + dz * dz) / (2.0 * 13.0 * 13.0));
        double hill = 5.0 * Math.exp(-((dx - HILL_X) * (dx - HILL_X) + (dz - HILL_Z) * (dz - HILL_Z)) / (2.0 * 11.0 * 11.0));
        double rim = Math.max(0.0, Math.abs(dx) - 44.0) * 0.35 + Math.max(0.0, Math.abs(dz) - 36.0) * 0.35;
        return STEPPE.getY() + (int) Math.round(h * (1.0 - 0.85 * flat) + hill + rim);
    }

    /** Wo die Bilder spielen und die Kamera hinsieht (dort kein hohes Gras): die Mitte, der Hügel, der Weg des Galopps, der Blick zum Hügel. */
    private static boolean open(int dx, int dz) {
        if (Math.abs(dx) < 12 && dz > -14 && dz < 22) {
            return true;
        }
        if (dx > -24 && dx < 16 && dz > -2 && dz < 10) {
            return true;
        }
        double hx = dx - HILL_X;
        double hz = dz - HILL_Z;
        if (hx * hx + hz * hz < 12.0 * 12.0) {
            return true;
        }
        // der Blick vom Osten auf den Hügel (Abendrot)
        return dx > HILL_X && dx < 32 && Math.abs(dz - (HILL_Z + (dx - HILL_X) * 0.2)) < 5.0;
    }

    /** Der Stand auf dem Boden an dieser Stelle (relativ zur Mitte). */
    private static Vec3 at(double dx, double dz) {
        return new Vec3(STEPPE.getX() + dx, ground((int) Math.floor(dx), (int) Math.floor(dz)) + 1.0, STEPPE.getZ() + dz);
    }

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3460L);
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState coarse = Blocks.COARSE_DIRT.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -DEEP; dz <= DEEP; dz++) {
                int top = ground(dx, dz);
                BlockPos column = new BlockPos(STEPPE.getX() + dx, 0, STEPPE.getZ() + dz);
                double patch = Math.sin(dx * 0.21 + 0.7) * Math.cos(dz * 0.19 - 0.3) + 0.6 * Math.sin((dx + 2 * dz) * 0.11);
                boolean bare = patch > 1.05 && random.nextInt(5) != 0;
                for (int y = STEPPE.getY() - 8; y <= top; y++) {
                    BlockState state = y == top ? (bare ? coarse : grass) : y >= top - 3 ? dirt
                            : random.nextInt(6) == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    level.setBlock(column.atY(y), state, Block.UPDATE_CLIENTS);
                }
                for (int y = top + 1; y <= STEPPE.getY() + 36; y++) {
                    if (!level.getBlockState(column.atY(y)).isAir()) {
                        level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                // Gras: wo die Bilder spielen und wohin die Kamera sieht, nur niedriges, spärliches Gras (am Hügel im Abendrot gar keins)
                boolean open = open(dx, dz);
                int roll = random.nextInt(100);
                BlockPos above = column.atY(top + 1);
                double ex = dx - 11.5;
                double ez = dz + 27.0;
                if (ex * ex + ez * ez < 6.5 * 6.5) {
                    continue;
                }
                if (bare) {
                    if (roll < 4 && !open) {
                        level.setBlock(above, Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                } else if (!open && roll < 5) {
                    DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), above, Block.UPDATE_CLIENTS);
                } else if (roll < (open ? 10 : 30)) {
                    level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // ein paar Felsbrocken
        for (int[] rock : new int[][] {{-14, -19}, {23, -9}, {-29, 11}, {31, 21}}) {
            int top = ground(rock[0], rock[1]);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    for (int y = 1; y <= 2; y++) {
                        if (Math.abs(x) + Math.abs(z) + y <= 3 && random.nextInt(5) != 0) {
                            level.setBlock(new BlockPos(STEPPE.getX() + rock[0] + x, top + y, STEPPE.getZ() + rock[1] + z),
                                    random.nextBoolean() ? Blocks.ANDESITE.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState(),
                                    Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
        // die Akazien (eine einsame neben dem Hügel)
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        int trees = 0;
        int[][] acacias = {{1, -33}, {-34, -18}, {-20, -36}, {26, -40}, {37, -16}, {-44, 4}, {-30, 26}, {20, 33}, {42, 24}, {-6, -46},
                {52, -32}, {-54, -28}, {6, 42}, {54, 6}, {-50, 40}, {34, 44}, {-12, 30}, {-40, -40}};
        for (int[] t : acacias) {
            BlockPos at = new BlockPos(STEPPE.getX() + t[0], ground(t[0], t[1]) + 1, STEPPE.getZ() + t[1]);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(at.below(), grass, Block.UPDATE_CLIENTS);
            if (features.getOrThrow(TreeFeatures.ACACIA).value().place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees++;
            }
        }
        // das Biom: Savanne (für das gelbliche Gras); erst alle Chunks laden, dann in Streifen füllen
        for (int cx = (STEPPE.getX() - WIDE - 8) >> 4; cx <= (STEPPE.getX() + WIDE + 8) >> 4; cx++) {
            for (int cz = (STEPPE.getZ() - DEEP - 8) >> 4; cz <= (STEPPE.getZ() + DEEP + 8) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level);
        for (int x = STEPPE.getX() - WIDE - 8; x <= STEPPE.getX() + WIDE + 8; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:savanna", x, STEPPE.getY() - 12, STEPPE.getZ() - DEEP - 8,
                    Math.min(x + 31, STEPPE.getX() + WIDE + 8), STEPPE.getY() + 40, STEPPE.getZ() + DEEP + 8));
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Zentauren: Biom {}, {} Akazien", level.getBiome(STEPPE).getRegisteredName(), trees);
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
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f",
                player.getScoreboardName(), eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void look(ServerPlayer player, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) (-Math.atan2(dx, dz) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
    }

    private static Step clearHud() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    /** Wie {@code Step.server}, aber der Ablauf wartet, bis der Server es getan hat. */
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Zentauren: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }

    /** Fragt den Server jeden Tick, bis die Bedingung gilt (höchstens {@code maxTicks}). */
    private static Step serverUntil(Predicate<ServerLevel> condition, int maxTicks) {
        AtomicBoolean asking = new AtomicBoolean();
        AtomicBoolean done = new AtomicBoolean();
        return (minecraft, ticks) -> {
            if (!done.get() && asking.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        if (condition.test(server.overworld())) {
                            done.set(true);
                        }
                    } finally {
                        asking.set(false);
                    }
                });
            }
            if (ticks > maxTicks && !done.get()) {
                KingdomsAtWar.LOGGER.warn("[Showcase] Zentauren: Bedingung nicht erreicht");
                return true;
            }
            return done.get();
        };
    }
}
