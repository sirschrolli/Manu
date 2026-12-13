package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.trufflepig.TrufflePig;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;

/**
 * Das Trüffelschwein im Bild ({@code truffle_pig}, 3.4.7): eine Lichtung im Laubwald mit Eichen und Birken, Farn, Blumen, Pilzen
 * auf Podsol und einem umgestürzten Stamm. Drei wilde Schweine unter den Bäumen (eines wühlt an einer Wurzel, eines schnüffelt), ein
 * Gesicht von nah, die drei Gestalten mit einem Ferkel, aus eigener Sicht das Zähmen mit Champignons (Herzen), ein zahmes Schwein mit
 * Geschirr, das an der Wurzel wühlt, der Fund (die Trüffel springt aus der Erde, das Schwein hüpft vor Freude), aus eigener Sicht das
 * Trüffelragout, eine Sau mit Ferkeln und im Abendrot ein zahmes Schwein, das unter seinem Baum sitzt.
 */
final class TrufflePigShowcase {
    /** Die Mitte der Lichtung (dort ist der Boden flach). */
    private static final BlockPos GLADE = new BlockPos(-24600, 96, 15800);
    private static final int WIDE = 56;
    private static final int DEEP = 48;
    /** Die Eiche, an deren Wurzeln gegraben wird (Stamm). */
    private static final int DIG_X = 5;
    private static final int DIG_Z = -5;
    /** Die Eiche im Abendrot (Stamm). */
    private static final int SIT_X = -9;
    private static final int SIT_Z = 8;
    private static final int ROTBRAUN = 0;
    private static final int SCHWARZ = 1;
    private static final int GEFLECKT = 2;

    private TrufflePigShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        final List<UUID> cast = new ArrayList<>();
        volatile UUID star;
    }

    static void trufflePig(Deque<Step> steps) {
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
                "gamerule advance_weather false", "gamerule max_block_modifications 2000000", "gamerule random_tick_speed 0", "time set 5000",
                "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + GLADE.getX() + " " + (GLADE.getY() + 10) + " " + (GLADE.getZ() + 20) + " 180 15"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Trüffelschwein: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (GLADE.getX() - WIDE) >> 4; cx <= (GLADE.getX() + WIDE) >> 4; cx++) {
                for (int cz = (GLADE.getZ() - DEEP) >> 4; cz <= (GLADE.getZ() + DEEP) >> 4; cz++) {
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

        // ---- im Wald: drei wilde Schweine unter den Bäumen – eines wühlt an der Wurzel der Eiche, eines schnüffelt
        steps.add(fov(60));
        steps.add(sync(level -> {
            clearPlants(level, 3, -2, 5);
            TrufflePig digger = pig(level, at(DIG_X - 1.05, DIG_Z + 0.5), -90.0f, ROTBRAUN, false);
            digger.setDigging(true);
            TrufflePig sniffer = pig(level, at(1.3, -1.7), -24.0f, SCHWARZ, false);
            sniffer.setYHeadRot(-8.0f);
            TrufflePig third = pig(level, at(6.4, -0.6), 125.0f, GEFLECKT, false);
            third.setYHeadRot(150.0f);
            stage.cast.add(digger.getUUID());
            stage.cast.add(sniffer.getUUID());
            stage.cast.add(third.getUUID());
            stage.star = sniffer.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, at(2.7, 2.3).add(0.0, 1.2, 0.0), at(3.8, -3.4).add(0.0, 0.4, 0.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> sniff(level, stage.star)));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("truffle_wald"));
        steps.add(Step.waitTicks(10));
        steps.add(sync(level -> clear(level, stage)));

        // ---- ein Gesicht von nah: der lange Rüssel mit der großen Scheibe, die Ohren kippen nach vorn, das Glöckchen am Halsband
        steps.add(sync(level -> {
            clearPlants(level, -3, 3, 4);
            stage.cast.add(pig(level, at(-3.0, 3.0), 30.0f, ROTBRAUN, true).getUUID());
        }));
        steps.add(Step.server(level -> {
            Vec3 face = at(-3.0, 3.0).add(ahead(30.0f).scale(0.95)).add(0.0, 0.68, 0.0);
            Vec3 side = new Vec3(ahead(30.0f).z, 0.0, -ahead(30.0f).x);
            tp(level, stage, face.add(ahead(30.0f).scale(1.12)).add(side.scale(0.5)).add(0.0, 0.12, 0.0), face.add(0.0, -0.06, 0.0));
        }));
        settle(steps, "truffle_gesicht", 25);
        steps.add(sync(level -> clear(level, stage)));

        // ---- die drei Gestalten (rotbraun, schwarz, gefleckt) und ein Ferkel
        steps.add(fov(55));
        steps.add(sync(level -> {
            clearPlants(level, 0, 6, 5);
            float[] yaws = {14.0f, -6.0f, -18.0f};
            double[][] spots = {{-2.4, 4.0}, {0.0, 4.6}, {2.4, 4.0}};
            for (int i = 0; i < 3; i++) {
                TrufflePig pig = pig(level, at(spots[i][0], spots[i][1]), yaws[i], i, false);
                pig.setYHeadRot(yaws[i] + (i == 1 ? 12.0f : -10.0f));
                stage.cast.add(pig.getUUID());
            }
            TrufflePig piglet = pig(level, at(1.1, 6.4), -30.0f, ROTBRAUN, false);
            piglet.setBaby(true);
            stage.cast.add(piglet.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, at(0.0, 8.9).add(0.0, 1.05, 0.0), at(0.0, 4.9).add(0.0, 0.45, 0.0))));
        settle(steps, "truffle_gestalten", 30);
        steps.add(sync(level -> clear(level, stage)));
        steps.add(fov(70));

        // ---- aus eigener Sicht: mit Champignons zähmen – Herzen über dem Schwein
        steps.add(sync(level -> {
            clearPlants(level, 0, 7, 3);
            TrufflePig pig = pig(level, at(0.4, 6.4), 0.0f, SCHWARZ, false);
            pig.setXRot(-22.0f);
            pig.xRotO = -22.0f;
            stage.cast.add(pig.getUUID());
            stage.star = pig.getUUID();
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.BROWN_MUSHROOM, 12));
            player.getInventory().setItem(1, new ItemStack(Items.IRON_AXE));
            player.getInventory().setItem(2, new ItemStack(Items.BREAD, 9));
            player.getInventory().setItem(3, new ItemStack(Items.LEAD, 2));
            player.getInventory().setSelectedSlot(0);
            Vec3 me = at(0.5, 8.3);
            Vec3 head = at(0.4, 6.4).add(0.0, 0.95, 0.95);
            look(player, me.x, me.y, me.z, head.x, head.y, head.z);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(120));
        steps.add(clearHud());
        steps.add(sync(level -> hearts(level, stage.star)));
        steps.add(Step.waitTicks(4));
        steps.add(sync(level -> hearts(level, stage.star)));
        steps.add(Step.waitTicks(3));
        steps.add(clearHud());
        steps.add(Step.screenshot("truffle_zaehmen"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            clear(level, stage);
        }));
        steps.add(Step.waitTicks(20));

        // ---- zahm, mit Geschirr: es wühlt an der Wurzel der Eiche, die Erde fliegt
        steps.add(fov(60));
        steps.add(sync(level -> {
            clearPlants(level, DIG_X + 2, DIG_Z + 2, 3);
            TrufflePig pig = pig(level, at(DIG_X + 2.05, DIG_Z + 0.5), 90.0f, GEFLECKT, true);
            pig.setDigging(true);
            stage.cast.add(pig.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, at(DIG_X + 2.6, DIG_Z + 3.7).add(0.0, 0.9, 0.0),
                at(DIG_X + 1.5, DIG_Z + 0.5).add(0.0, 0.3, 0.0))));
        settle(steps, "truffle_wuehlen", 40);
        steps.add(sync(level -> clear(level, stage)));

        // ---- Schwarzes Gold: die Trüffel springt aus der Wurzelerde, das Schwein hüpft vor Freude
        steps.add(sync(level -> {
            clearPlants(level, DIG_X - 2, DIG_Z + 2, 3);
            TrufflePig pig = pig(level, at(DIG_X - 2.1, DIG_Z + 0.5), -90.0f, ROTBRAUN, true);
            pig.setYHeadRot(-75.0f);
            stage.cast.add(pig.getUUID());
            stage.star = pig.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, at(DIG_X - 0.9, DIG_Z + 3.3).add(0.0, 0.95, 0.0),
                at(DIG_X - 1.0, DIG_Z + 0.5).add(0.0, 0.55, 0.0))));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> {
            BlockPos spot = BlockPos.containing(at(DIG_X - 0.5, DIG_Z + 0.5)).below();
            BlockState was = level.getBlockState(spot);
            level.levelEvent(2001, spot, Block.getId(was));
            level.setBlock(spot, Blocks.ROOTED_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (!level.getBlockState(spot.above()).isAir()) {
                level.setBlock(spot.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // zwei Trüffel springen aus der Erde (zwei, damit sich wenigstens eine beim Drehen zur Kamera wendet)
            double[][] flying = {{0.6, 1.85, 1.0}, {0.2, 1.5, 0.75}};
            for (double[] f : flying) {
                ItemEntity truffle = new ItemEntity(level, spot.getX() + f[0], spot.getY() + f[1], spot.getZ() + f[2],
                        new ItemStack(Legends.TRUFFLE.get()));
                truffle.setNoGravity(true);
                truffle.setDeltaMovement(Vec3.ZERO);
                truffle.setNeverPickUp();
                level.addFreshEntity(truffle);
                stage.cast.add(truffle.getUUID());
            }
            if (stage.star != null && level.getEntity(stage.star) instanceof TrufflePig pig) {
                level.broadcastEntityEvent(pig, TrufflePig.EVENT_FOUND);
            }
            ShowcaseRunner.freezeAt(level.getGameTime() + 4);
        }));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("truffle_fund"));
        steps.add(Step.thaw());
        steps.add(sync(level -> clear(level, stage)));
        steps.add(fov(70));

        // ---- aus eigener Sicht: das Trüffelragout in der Hand, das zahme Schwein sitzt davor und schaut hoch
        steps.add(sync(level -> {
            clearPlants(level, -2, 6, 3);
            TrufflePig pig = pig(level, at(-2.3, 4.7), 8.0f, GEFLECKT, true);
            pig.setOrderedToSit(true);
            pig.setInSittingPose(true);
            pig.setXRot(-25.0f);
            pig.xRotO = -25.0f;
            stage.cast.add(pig.getUUID());
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Legends.TRUFFLE_RAGOUT.get()));
            player.getInventory().setItem(1, new ItemStack(Legends.TRUFFLE.get(), 5));
            player.getInventory().setItem(2, new ItemStack(Items.BROWN_MUSHROOM, 7));
            player.getInventory().setItem(3, new ItemStack(Items.BAKED_POTATO, 6));
            player.getInventory().setItem(4, new ItemStack(Items.BOWL, 3));
            player.getInventory().setSelectedSlot(0);
            Vec3 me = at(-2.0, 7.0);
            Vec3 head = at(-2.3, 4.7).add(0.0, 0.5, 0.7);
            look(player, me.x, me.y, me.z, head.x, head.y, head.z);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(100));
        steps.add(clearHud());
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("truffle_ragout"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            clear(level, stage);
        }));
        steps.add(Step.waitTicks(20));

        // ---- eine Sau mit ihren Ferkeln auf der Lichtung
        steps.add(fov(60));
        steps.add(sync(level -> {
            clearPlants(level, -5, -1, 4);
            stage.cast.add(pig(level, at(-6.2, -2.4), -62.0f, GEFLECKT, false).getUUID());
            TrufflePig a = pig(level, at(-4.6, -1.2), -78.0f, GEFLECKT, false);
            TrufflePig b = pig(level, at(-5.3, -0.3), -40.0f, ROTBRAUN, false);
            TrufflePig c = pig(level, at(-7.2, -1.0), -96.0f, GEFLECKT, false);
            for (TrufflePig piglet : List.of(a, b, c)) {
                piglet.setBaby(true);
                stage.cast.add(piglet.getUUID());
            }
            b.setYHeadRot(-10.0f);
        }));
        steps.add(Step.server(level -> tp(level, stage, at(-3.4, 1.0).add(0.0, 0.75, 0.0), at(-5.8, -1.3).add(0.0, 0.3, 0.0))));
        settle(steps, "truffle_ferkel", 30);
        steps.add(sync(level -> clear(level, stage)));

        // ---- im Abendrot: das zahme Schwein sitzt unter seinem Baum
        steps.add(fov(50));
        steps.add(Step.command("time set 12300"));
        steps.add(sync(level -> {
            clearPlants(level, SIT_X + 4, SIT_Z + 3, 4);
            TrufflePig pig = pig(level, at(SIT_X + 3.0, SIT_Z + 3.0), 20.0f, ROTBRAUN, true);
            pig.setOrderedToSit(true);
            pig.setInSittingPose(true);
            pig.setYHeadRot(40.0f);
            stage.cast.add(pig.getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, at(SIT_X + 6.4, SIT_Z + 3.4).add(0.0, 0.8, 0.0),
                at(SIT_X + 2.4, SIT_Z + 2.8).add(0.0, 0.95, 0.0))));
        settle(steps, "truffle_abend", 40);
        steps.add(Step.quit());
    }

    private static Step fov(int degrees) {
        return Step.once(minecraft -> minecraft.options.fov().set(degrees));
    }

    // =====================================================================================
    // Die Schweine
    // =====================================================================================

    /** Wohin es schaut (nach seinem Blickwinkel). */
    private static Vec3 ahead(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private static TrufflePig pig(ServerLevel level, Vec3 at, float yaw, int look, boolean tame) {
        TrufflePig pig = Legends.TRUFFLE_PIG.get().create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        turn(pig, yaw, 0.0f);
        pig.setVariant(look);
        if (tame) {
            pig.setTame(true, true);
        }
        pig.setNoAi(true);
        pig.setPersistenceRequired();
        level.addFreshEntity(pig);
        return pig;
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

    private static void sniff(ServerLevel level, UUID id) {
        if (id != null && level.getEntity(id) instanceof TrufflePig pig) {
            level.broadcastEntityEvent(pig, TrufflePig.EVENT_SNIFF);
        }
    }

    /** Herzen über dem Schwein (wie beim Zähmen). */
    private static void hearts(ServerLevel level, UUID id) {
        if (id != null && level.getEntity(id) instanceof TrufflePig pig) {
            level.broadcastEntityEvent(pig, (byte) 7);
        }
    }

    /** Kein hohes Gras, kein Farn und keine Blumen um diese Stelle (die Schweine stehen sonst bis zum Bauch darin). */
    private static void clearPlants(ServerLevel level, int cx, int cz, int radius) {
        for (int dx = cx - radius; dx <= cx + radius; dx++) {
            for (int dz = cz - radius; dz <= cz + radius; dz++) {
                if ((dx - cx) * (dx - cx) + (dz - cz) * (dz - cz) > radius * radius) {
                    continue;
                }
                BlockPos above = top(dx, dz).above();
                for (int y = 0; y < 2; y++) {
                    BlockState state = level.getBlockState(above.above(y));
                    if (!state.isAir() && !state.is(net.minecraft.tags.BlockTags.LOGS) && !state.is(net.minecraft.tags.BlockTags.LEAVES)
                            && !state.is(Blocks.LEAF_LITTER) && !state.is(Blocks.MOSS_CARPET)) {
                        level.setBlock(above.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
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
    // Bauen: eine Lichtung im Laubwald
    // =====================================================================================

    /** Die Höhe des Bodens (oberster fester Block): sanfte Wellen, auf der Lichtung flach. */
    private static int ground(int dx, int dz) {
        double h = 1.3 * Math.sin(dx * 0.07 + 0.4) * Math.cos(dz * 0.06 - 0.2) + 0.7 * Math.sin((dx + dz) * 0.11);
        double flat = Math.exp(-(dx * dx + dz * dz) / (2.0 * 14.0 * 14.0));
        double rim = Math.max(0.0, Math.abs(dx) - 42.0) * 0.3 + Math.max(0.0, Math.abs(dz) - 36.0) * 0.3;
        return GLADE.getY() + (int) Math.round(h * (1.0 - 0.95 * flat) + rim);
    }

    /** Die Lichtung und der Blick nach Westen zum Abendrot: dort kein hohes Gras und kein Farn. */
    private static boolean open(int dx, int dz) {
        if (dx * dx + dz * dz < 12 * 12) {
            return true;
        }
        return dx < SIT_X + 9 && dx > -WIDE && dz > SIT_Z - 4 && dz < SIT_Z + 6;
    }

    /** Der Stand auf dem Boden an dieser Stelle (relativ zur Mitte). */
    private static Vec3 at(double dx, double dz) {
        return new Vec3(GLADE.getX() + dx, ground((int) Math.floor(dx), (int) Math.floor(dz)) + 1.0, GLADE.getZ() + dz);
    }

    private static BlockPos top(int dx, int dz) {
        return new BlockPos(GLADE.getX() + dx, ground(dx, dz), GLADE.getZ() + dz);
    }

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3470L);
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState[] flowers = {Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(),
                Blocks.CORNFLOWER.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -DEEP; dz <= DEEP; dz++) {
                int top = ground(dx, dz);
                BlockPos column = new BlockPos(GLADE.getX() + dx, 0, GLADE.getZ() + dz);
                double patch = Math.sin(dx * 0.23 + 1.1) * Math.cos(dz * 0.21 - 0.4) + 0.5 * Math.sin((dx - 2 * dz) * 0.13);
                boolean glade = dx * dx + dz * dz < 11 * 11;
                boolean podzol = !glade && patch > 0.95;
                for (int y = GLADE.getY() - 8; y <= top; y++) {
                    BlockState state = y == top ? (podzol ? Blocks.PODZOL.defaultBlockState() : grass) : y >= top - 3 ? dirt
                            : random.nextInt(6) == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    level.setBlock(column.atY(y), state, Block.UPDATE_CLIENTS);
                }
                for (int y = top + 1; y <= GLADE.getY() + 40; y++) {
                    if (!level.getBlockState(column.atY(y)).isAir()) {
                        level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                BlockPos above = column.atY(top + 1);
                int roll = random.nextInt(100);
                if (podzol) {
                    if (roll < 7) {
                        level.setBlock(above, Blocks.BROWN_MUSHROOM.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (roll < 10) {
                        level.setBlock(above, Blocks.RED_MUSHROOM.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (roll < 22) {
                        level.setBlock(above, Blocks.FERN.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                } else if (open(dx, dz)) {
                    if (glade && roll < 4) {
                        level.setBlock(above, flowers[random.nextInt(flowers.length)], Block.UPDATE_CLIENTS);
                    } else if (roll < 12) {
                        level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                } else if (roll < 4) {
                    DoublePlantBlock.placeAt(level, Blocks.LARGE_FERN.defaultBlockState(), above, Block.UPDATE_CLIENTS);
                } else if (roll < 12) {
                    level.setBlock(above, Blocks.FERN.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (roll < 32) {
                    level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (roll < 34) {
                    level.setBlock(above, flowers[random.nextInt(2)], Block.UPDATE_CLIENTS);
                }
            }
        }
        // ein umgestürzter Stamm mit Moos am Rand der Lichtung
        BlockState fallen = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int i = 0; i < 5; i++) {
            BlockPos log = top(-13 + i, -6).above();
            level.setBlock(log, fallen, Block.UPDATE_CLIENTS);
            if (i % 2 == 0 || i == 3) {
                level.setBlock(log.above(), Blocks.MOSS_CARPET.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // die Bäume: Eichen und Birken rings um die Lichtung, dazu die Eiche zum Graben und die im Abendrot
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        ResourceKey<Feature> oak = TreeFeatures.OAK_LEAF_LITTER;
        ResourceKey<Feature> fancy = TreeFeatures.FANCY_OAK_LEAF_LITTER;
        ResourceKey<Feature> birch = TreeFeatures.BIRCH_LEAF_LITTER;
        List<Object[]> trees = new ArrayList<>();
        trees.add(new Object[] {DIG_X, DIG_Z, oak});
        trees.add(new Object[] {SIT_X, SIT_Z, oak});
        int[][] ring = {{-14, -12}, {-6, -17}, {3, -18}, {12, -15}, {19, -8}, {20, 2}, {17, 11}, {9, 17}, {1, 19}, {-6, 20}, {-16, -2},
                {-20, -14}, {-12, -26}, {6, -28}, {22, -22}, {28, -6}, {30, 10}, {24, 22}, {12, 28}, {-2, 30}, {-14, 26}, {-27, -4},
                {-30, -20}, {-24, -30}, {16, -34}, {-6, -36}, {34, -28}, {36, 24}, {-34, -34}, {-38, -2}, {40, -2}, {-22, 24}, {-30, 30},
                {8, 38}, {-10, 40}, {26, 34}, {44, 14}, {-44, -16}, {-46, 26}};
        for (int i = 0; i < ring.length; i++) {
            trees.add(new Object[] {ring[i][0], ring[i][1], i % 3 == 0 ? birch : i % 3 == 1 ? oak : fancy});
        }
        int placed = 0;
        for (Object[] t : trees) {
            int dx = (int) t[0];
            int dz = (int) t[1];
            @SuppressWarnings("unchecked")
            ResourceKey<Feature> key = (ResourceKey<Feature>) t[2];
            BlockPos base = top(dx, dz);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos p = base.offset(x, 1, z);
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    if (!level.getBlockState(p.below()).is(Blocks.PODZOL)) {
                        level.setBlock(p.below(), grass, Block.UPDATE_CLIENTS);
                    }
                }
            }
            if (features.getOrThrow(key).value().place(level, level.getChunkSource().getGenerator(), random, base.above())) {
                placed++;
            }
        }
        // die Wurzeln der Eiche zum Graben: Gras, nichts darauf (für die Bilder)
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos root = top(DIG_X, DIG_Z).relative(dir);
            level.setBlock(root, grass, Block.UPDATE_CLIENTS);
            level.setBlock(root.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(root.above().relative(dir), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // das Biom: Wald (für das satte Grün); erst alle Chunks laden, dann in Streifen füllen
        for (int cx = (GLADE.getX() - WIDE - 8) >> 4; cx <= (GLADE.getX() + WIDE + 8) >> 4; cx++) {
            for (int cz = (GLADE.getZ() - DEEP - 8) >> 4; cz <= (GLADE.getZ() + DEEP + 8) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level);
        for (int x = GLADE.getX() - WIDE - 8; x <= GLADE.getX() + WIDE + 8; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:forest", x, GLADE.getY() - 12, GLADE.getZ() - DEEP - 8,
                    Math.min(x + 31, GLADE.getX() + WIDE + 8), GLADE.getY() + 44, GLADE.getZ() + DEEP + 8));
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Trüffelschwein: Biom {}, {} von {} Bäumen, Wurzel: {}", level.getBiome(GLADE).getRegisteredName(),
                placed, trees.size(), TrufflePig.isTruffleGround(level, top(DIG_X, DIG_Z).south()));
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Trüffelschwein: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
