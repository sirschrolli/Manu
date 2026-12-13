package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.pigeon.PigeonScreen;
import io.github.sirschrolli.kingdomsatwar.client.renderer.biome.CompanionBirdRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.CompanionBird;
import io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.CarrierPigeon;
import io.github.sirschrolli.kingdomsatwar.network.OpenPigeonPayload;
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
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;

/**
 * Die Brieftaube im Bild ({@code pigeon}, 3.4.9): eine Blumenwiese in der Ebene mit einem Taubenschlag auf einem Pfahl (Flugbrett,
 * Fluglöcher, Satteldach) und einem Zaun. Ein Trupp Tauben pickt vor dem Schlag, eine gurrt, eine fliegt heran; ein Gesicht von nah,
 * die drei Färbungen auf dem Zaun, aus eigener Sicht das Zähmen mit Körnern, das Fenster der Taubenpost, der Abflug mit dem
 * Briefröhrchen, die Ankunft beim Empfänger (mit der Meldung im Chat), eine Taube mit dem Beutelchen und der Schlag im Abendlicht.
 */
final class PigeonShowcase {
    /** Die Mitte der Wiese (dort ist der Boden flach). */
    private static final BlockPos MEADOW = new BlockPos(-33600, 90, -21000);
    private static final int WIDE = 52;
    private static final int DEEP = 44;
    /** Der Taubenschlag (relativ zur Mitte): der Pfahl. */
    private static final int DOVE_X = 0;
    private static final int DOVE_Z = -4;
    /** Der Zaun: eine Reihe Pfähle von Nord nach Süd bei x = FENCE_X (östlich des Schlags). */
    private static final int FENCE_X = 8;
    private static final int BLAU = 0;
    private static final int WEISS = 1;
    private static final int BRAUN = 2;

    private PigeonShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        final List<UUID> cast = new ArrayList<>();
        volatile UUID star;
        volatile int starId;
    }

    static void pigeon(Deque<Step> steps) {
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
                "gamerule advance_weather false", "gamerule max_block_modifications 2000000", "gamerule random_tick_speed 0", "time set 4500",
                "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + MEADOW.getX() + " " + (MEADOW.getY() + 10) + " " + (MEADOW.getZ() + 20) + " 180 15"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Brieftaube: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (MEADOW.getX() - WIDE) >> 4; cx <= (MEADOW.getX() + WIDE) >> 4; cx++) {
                for (int cz = (MEADOW.getZ() - DEEP) >> 4; cz <= (MEADOW.getZ() + DEEP) >> 4; cz++) {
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

        // ---- die Wiese: ein Trupp Tauben pickt vor dem Schlag, zwei sitzen auf dem Flugbrett, eine auf dem First, eine fliegt heran
        steps.add(fov(60));
        CarrierPigeon[] flyer = new CarrierPigeon[1];
        steps.add(sync(level -> {
            clearPlants(level, 0, 1, 5);
            float[][] ground = {{-1.6f, 0.6f, 150.0f, BLAU}, {0.4f, 1.4f, 200.0f, BRAUN}, {1.9f, -0.2f, 120.0f, BLAU}, {-2.7f, 2.4f, 30.0f, WEISS},
                    {2.6f, 2.3f, 240.0f, BLAU}, {-0.4f, 3.3f, 175.0f, BRAUN}};
            for (float[] g : ground) {
                CarrierPigeon p = pigeon(level, at(g[0], g[1]), g[2], (int) g[3], false, false);
                stage.cast.add(p.getUUID());
            }
            Vec3 board = board();
            stage.cast.add(pigeon(level, board.add(-0.7, 0.0, 0.3), 170.0f, BLAU, false, false).getUUID());
            stage.cast.add(pigeon(level, board.add(0.6, 0.0, 0.25), 205.0f, WEISS, false, false).getUUID());
            stage.cast.add(pigeon(level, ridge().add(0.4, 0.0, 0.0), 120.0f, BRAUN, false, false).getUUID());
            flyer[0] = pigeon(level, at(-3.4, 0.2).add(0.0, 3.6, 0.0), 75.0f, BLAU, false, true);
            stage.cast.add(flyer[0].getUUID());
        }));
        steps.add(Step.once(minecraft -> CompanionBirdRenderer.DEV_POSE.put(flyer[0].getUUID(), new float[] {2.4f, 1.0f})));
        steps.add(Step.server(level -> tp(level, stage, at(-1.0, 7.4).add(0.0, 2.4, 0.0), at(0.3, -1.0).add(0.0, 1.9, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(sync(level -> {
            for (int i = 0; i < 6; i += 2) {
                event(level, stage.cast.get(i), CompanionBird.EVENT_PECK);
            }
            event(level, stage.cast.get(3), CompanionBird.EVENT_CALL);
        }));
        steps.add(Step.waitTicks(9));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.screenshot("pigeon_wiese"));
        steps.add(sync(level -> clear(level, stage)));

        // ---- ein Gesicht von nah: das orange Auge, die weiße Wachshaut, der schillernde Hals
        steps.add(fov(50));
        steps.add(sync(level -> {
            CarrierPigeon p = pigeon(level, fencePost(1), 180.0f, BLAU, true, false);
            p.setYHeadRot(160.0f);
            stage.cast.add(p.getUUID());
        }));
        steps.add(Step.server(level -> {
            Vec3 head = fencePost(1).add(0.0, 0.4, -0.2);
            tp(level, stage, head.add(-0.9, 0.08, -0.3), head.add(0.0, -0.06, 0.05));
        }));
        settle(steps, "pigeon_gesicht", 25);
        steps.add(sync(level -> clear(level, stage)));

        // ---- die drei Färbungen auf dem Zaun: blaugrau, weiß, rotgehämmert
        steps.add(fov(55));
        steps.add(sync(level -> {
            int[] looks = {BLAU, WEISS, BRAUN};
            float[] yaws = {165.0f, 185.0f, 160.0f};
            for (int i = 0; i < 3; i++) {
                CarrierPigeon p = pigeon(level, fencePost(-1 + i), yaws[i], looks[i], false, false);
                p.setYHeadRot(yaws[i] - (i == 1 ? 60.0f : 40.0f));
                stage.cast.add(p.getUUID());
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, fencePost(0).add(-2.7, 0.65, 0.0), fencePost(0).add(0.0, 0.3, 0.0))));
        settle(steps, "pigeon_farben", 25);
        steps.add(sync(level -> clear(level, stage)));
        steps.add(fov(70));

        // ---- aus eigener Sicht: mit Körnern zähmen – Herzen über der Taube
        steps.add(sync(level -> {
            CarrierPigeon p = pigeon(level, fencePost(-3), 115.0f, BLAU, false, false);
            p.setXRot(-15.0f);
            p.xRotO = -15.0f;
            p.setYHeadRot(95.0f);
            stage.cast.add(p.getUUID());
            stage.star = p.getUUID();
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.WHEAT_SEEDS, 23));
            player.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
            player.getInventory().setItem(2, new ItemStack(Items.BREAD, 9));
            player.getInventory().setItem(3, new ItemStack(Items.WRITABLE_BOOK));
            player.getInventory().setSelectedSlot(0);
            Vec3 me = fencePost(-3).add(-1.75, -1.0, 0.35);
            Vec3 head = fencePost(-3).add(0.0, 0.3, 0.1);
            look(player, me.x, me.y, me.z, head.x, head.y, head.z);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(120));
        steps.add(clearHud());
        steps.add(sync(level -> event(level, stage.star, (byte) 7)));
        steps.add(Step.waitTicks(4));
        steps.add(sync(level -> event(level, stage.star, (byte) 7)));
        steps.add(Step.waitTicks(3));
        steps.add(clearHud());
        steps.add(Step.screenshot("pigeon_zaehmen"));
        steps.add(sync(level -> clear(level, stage)));

        // ---- das Fenster der Taubenpost: wem soll sie die Einladung bringen?
        steps.add(sync(level -> {
            CarrierPigeon p = pigeon(level, fencePost(0), 95.0f, BLAU, true, false);
            stage.cast.add(p.getUUID());
            stage.star = p.getUUID();
            stage.starId = p.getId();
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, invitation());
            player.getInventory().setItem(1, new ItemStack(Items.WHEAT_SEEDS, 22));
            player.getInventory().setItem(2, new ItemStack(Items.BUNDLE));
            player.getInventory().setSelectedSlot(0);
            Vec3 me = fencePost(0).add(-2.4, -1.0, 0.2);
            Vec3 bird = fencePost(0).add(0.0, 0.3, -1.3);
            look(player, me.x, me.y, me.z, bird.x, bird.y, bird.z);
        }));
        steps.add(Step.waitTicks(60));
        steps.add(clearHud());
        steps.add(Step.screen(minecraft -> new PigeonScreen(new OpenPigeonPayload(stage.starId, true, invitation(), List.of(
                friend(1, "Ben", 3870), friend(2, "Lena", 412), friend(3, "Manu", 1240), friend(4, "Mira", -1), friend(5, "Sophie", 96),
                friend(6, "Tobi", 2150))))));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("pigeon_fenster"));
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            clear(level, stage);
        }));
        steps.add(Step.waitTicks(20));

        // ---- der Abflug: vom Flugbrett hinauf, das Briefröhrchen am Bein
        steps.add(fov(55));
        CarrierPigeon[] leaving = new CarrierPigeon[1];
        steps.add(sync(level -> {
            leaving[0] = pigeon(level, board().add(-1.75, 0.75, 2.7), 100.0f, BLAU, true, true);
            leaving[0].setCargoKind(CarrierPigeon.CARGO_LETTER);
            stage.cast.add(leaving[0].getUUID());
            stage.cast.add(pigeon(level, board().add(-0.6, 0.0, 0.3), 200.0f, WEISS, false, false).getUUID());
            stage.cast.add(pigeon(level, board().add(0.7, 0.0, 0.25), 150.0f, BRAUN, false, false).getUUID());
        }));
        steps.add(Step.once(minecraft -> CompanionBirdRenderer.DEV_POSE.put(leaving[0].getUUID(), new float[] {2.4f, 1.0f})));
        steps.add(Step.server(level -> tp(level, stage, board().add(-0.7, 0.35, 5.6), board().add(-1.0, 0.85, 1.2))));
        settle(steps, "pigeon_abflug", 30);
        steps.add(sync(level -> clear(level, stage)));

        // ---- die Ankunft: aus eigener Sicht flattert sie heran, die Meldung steht im Chat
        steps.add(fov(70));
        CarrierPigeon[] arriving = new CarrierPigeon[1];
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(Items.WOODEN_HOE));
            player.getInventory().setItem(1, new ItemStack(Items.BREAD, 7));
            player.getInventory().setItem(2, new ItemStack(Items.WHEAT_SEEDS, 12));
            player.getInventory().setSelectedSlot(4);
            Vec3 me = at(5.0, 1.0);
            Vec3 aim = at(5.0, -2.0).add(0.0, 1.2, 0.0);
            look(player, me.x, me.y, me.z, aim.x, aim.y, aim.z);
            arriving[0] = pigeon(level, at(5.25, -0.35).add(0.0, 1.1, 0.0), 35.0f, BRAUN, true, true);
            arriving[0].setCargoKind(CarrierPigeon.CARGO_LETTER);
            stage.cast.add(arriving[0].getUUID());
        }));
        steps.add(Step.once(minecraft -> CompanionBirdRenderer.DEV_POSE.put(arriving[0].getUUID(), new float[] {3.0f, 1.0f})));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(100));
        steps.add(clearHud());
        steps.add(sync(level -> self(level, stage).sendSystemMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.delivered",
                "Schrolli", invitation().getDisplayName()).withStyle(ChatFormatting.GOLD))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("pigeon_ankunft"));
        steps.add(Step.hud(false));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            clear(level, stage);
        }));
        steps.add(Step.waitTicks(20));

        // ---- ein Päckchen: das Bündel im Lederbeutel am Bein
        steps.add(fov(50));
        steps.add(sync(level -> {
            CarrierPigeon p = pigeon(level, fencePost(2), 60.0f, WEISS, true, false);
            p.setCargoKind(CarrierPigeon.CARGO_PACKAGE);
            p.setYHeadRot(75.0f);
            stage.cast.add(p.getUUID());
        }));
        steps.add(Step.server(level -> {
            Vec3 bird = fencePost(2).add(0.0, 0.2, 0.0);
            tp(level, stage, bird.add(-1.1, 0.25, 1.15), bird.add(0.0, 0.0, 0.0));
        }));
        settle(steps, "pigeon_paeckchen", 25);
        steps.add(sync(level -> clear(level, stage)));

        // ---- am Abend: die Tauben auf dem Schlag, eine gurrt mit geblähtem Kropf
        steps.add(fov(55));
        steps.add(Step.command("time set 12350"));
        steps.add(sync(level -> {
            Vec3 ridge = ridge();
            stage.cast.add(pigeon(level, ridge.add(-0.9, 0.0, 0.0), 95.0f, BLAU, true, false).getUUID());
            stage.cast.add(pigeon(level, ridge.add(0.5, 0.0, 0.0), 250.0f, WEISS, true, false).getUUID());
            Vec3 board = board();
            CarrierPigeon cooing = pigeon(level, board.add(-0.4, 0.0, 0.35), 150.0f, BLAU, true, false);
            stage.cast.add(cooing.getUUID());
            stage.star = cooing.getUUID();
            stage.cast.add(pigeon(level, board.add(0.75, 0.0, 0.3), 210.0f, BRAUN, true, false).getUUID());
        }));
        steps.add(Step.server(level -> tp(level, stage, board().add(2.6, -0.2, 6.0), board().add(0.0, 1.5, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(1500));
        steps.add(sync(level -> event(level, stage.star, CompanionBird.EVENT_CALL)));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("pigeon_abend"));
        steps.add(Step.once(minecraft -> CompanionBirdRenderer.DEV_POSE.clear()));
        steps.add(Step.quit());
    }

    private static Step fov(int degrees) {
        return Step.once(minecraft -> minecraft.options.fov().set(degrees));
    }

    /** Ein Brief für das Fenster: ein Buch und Feder mit eigenem Namen. */
    private static ItemStack invitation() {
        ItemStack stack = new ItemStack(Items.WRITABLE_BOOK);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Einladung zum Erntefest"));
        return stack;
    }

    private static OpenPigeonPayload.Recipient friend(int n, String name, int distance) {
        return new OpenPigeonPayload.Recipient(new UUID(0x5EED0000L + n * 7919L, n * 104729L), name, distance);
    }

    // =====================================================================================
    // Die Tauben
    // =====================================================================================

    private static CarrierPigeon pigeon(ServerLevel level, Vec3 at, float yaw, int look, boolean tame, boolean flying) {
        CarrierPigeon pigeon = Legends.CARRIER_PIGEON.get().create(level, EntitySpawnReason.COMMAND);
        pigeon.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        pigeon.setYRot(yaw);
        pigeon.yRotO = yaw;
        pigeon.setYHeadRot(yaw);
        pigeon.setYBodyRot(yaw);
        pigeon.yHeadRotO = yaw;
        pigeon.yBodyRotO = yaw;
        pigeon.setVariant(look);
        if (tame) {
            pigeon.setTame(true, true);
        }
        if (flying) {
            pigeon.setFlying(true);
        }
        pigeon.setNoAi(true);
        pigeon.setNoGravity(true);
        pigeon.setPersistenceRequired();
        level.addFreshEntity(pigeon);
        return pigeon;
    }

    private static void event(ServerLevel level, UUID id, byte event) {
        if (id != null && level.getEntity(id) instanceof CarrierPigeon pigeon) {
            level.broadcastEntityEvent(pigeon, event);
        }
    }

    /** Kein hohes Gras und keine Blumen um diese Stelle (die Tauben stünden sonst bis zum Hals darin). */
    private static void clearPlants(ServerLevel level, int cx, int cz, int radius) {
        for (int dx = cx - radius; dx <= cx + radius; dx++) {
            for (int dz = cz - radius; dz <= cz + radius; dz++) {
                if ((dx - cx) * (dx - cx) + (dz - cz) * (dz - cz) > radius * radius) {
                    continue;
                }
                BlockPos above = top(dx, dz).above();
                for (int y = 0; y < 2; y++) {
                    BlockState state = level.getBlockState(above.above(y));
                    if (!state.isAir() && (state.is(net.minecraft.tags.BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS)
                            || state.is(Blocks.TALL_GRASS))) {
                        level.setBlock(above.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Alle Darsteller des letzten Bildes verschwinden (und was sie fallen ließen). */
    private static void clear(ServerLevel level, Stage stage) {
        for (UUID id : stage.cast) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                entity.discard();
            }
        }
        stage.cast.clear();
        Vec3 c = at(0, 0);
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(40))) {
            item.discard();
        }
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    // =====================================================================================
    // Bauen: eine Blumenwiese, der Taubenschlag und ein Zaun
    // =====================================================================================

    /** Die Höhe des Bodens (oberster fester Block): sanfte Wellen, in der Mitte flach. */
    private static int ground(int dx, int dz) {
        double h = 1.3 * Math.sin(dx * 0.06 + 0.5) * Math.cos(dz * 0.05 - 0.3) + 0.6 * Math.sin((dx + dz) * 0.09);
        double flat = Math.exp(-(dx * dx + dz * dz) / (2.0 * 22.0 * 22.0));
        double rim = Math.max(0.0, Math.abs(dx) - 40.0) * 0.25 + Math.max(0.0, Math.abs(dz) - 34.0) * 0.25;
        return MEADOW.getY() + (int) Math.round(h * (1.0 - 0.97 * flat) + rim);
    }

    /** Der Stand auf dem Boden an dieser Stelle (relativ zur Mitte). */
    private static Vec3 at(double dx, double dz) {
        return new Vec3(MEADOW.getX() + dx, ground((int) Math.floor(dx), (int) Math.floor(dz)) + 1.0, MEADOW.getZ() + dz);
    }

    private static BlockPos top(int dx, int dz) {
        return new BlockPos(MEADOW.getX() + dx, ground(dx, dz), MEADOW.getZ() + dz);
    }

    /** Wo eine Taube auf dem Flugbrett des Schlags steht (die Mitte des Bretts). */
    private static Vec3 board() {
        BlockPos base = top(DOVE_X, DOVE_Z);
        return new Vec3(base.getX() + 0.5, base.getY() + 5.0, base.getZ() + 2.5);
    }

    /** Wo eine Taube auf dem First des Schlags sitzt (die Mitte). */
    private static Vec3 ridge() {
        BlockPos base = top(DOVE_X, DOVE_Z);
        return new Vec3(base.getX() + 0.5, base.getY() + 8.5, base.getZ() + 0.5);
    }

    /** Wo eine Taube auf einem Zaunpfahl steht ({@code i}: der wievielte Pfahl südlich der Mitte). */
    private static Vec3 fencePost(int i) {
        BlockPos base = top(FENCE_X, i);
        return new Vec3(base.getX() + 0.5, base.getY() + 2.0, base.getZ() + 0.5);
    }

    /** Wohin eine Taube mit diesem Blickwinkel schaut. */
    private static Vec3 ahead(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3490L);
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState[] flowers = {Blocks.DANDELION.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(),
                Blocks.CORNFLOWER.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -DEEP; dz <= DEEP; dz++) {
                int top = ground(dx, dz);
                BlockPos column = new BlockPos(MEADOW.getX() + dx, 0, MEADOW.getZ() + dz);
                for (int y = MEADOW.getY() - 8; y <= top; y++) {
                    BlockState state = y == top ? grass : y >= top - 3 ? dirt : Blocks.STONE.defaultBlockState();
                    level.setBlock(column.atY(y), state, Block.UPDATE_CLIENTS);
                }
                for (int y = top + 1; y <= MEADOW.getY() + 44; y++) {
                    if (!level.getBlockState(column.atY(y)).isAir()) {
                        level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                BlockPos above = column.atY(top + 1);
                int roll = random.nextInt(100);
                boolean near = dx * dx + dz * dz < 7 * 7;
                if (roll < (near ? 4 : 9)) {
                    level.setBlock(above, flowers[random.nextInt(flowers.length)], Block.UPDATE_CLIENTS);
                } else if (roll < (near ? 14 : 32)) {
                    level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (!near && roll < 36) {
                    DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), above, Block.UPDATE_CLIENTS);
                }
            }
        }
        dovecote(level);
        // der Zaun östlich des Schlags, von Nord nach Süd (mit einer Lücke)
        for (int dz = -8; dz <= 8; dz++) {
            BlockPos base = top(FENCE_X, dz);
            level.setBlock(base.above(), dz == -5 ? Blocks.AIR.defaultBlockState() : Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int dz = -8; dz <= 8; dz++) {
            BlockPos post = top(FENCE_X, dz).above();
            BlockState state = level.getBlockState(post);
            if (state.is(Blocks.OAK_FENCE)) {
                level.setBlock(post, Block.updateFromNeighbourShapes(state, level, post), Block.UPDATE_CLIENTS);
            }
        }
        // Eichen und Birken am Rand der Wiese
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        ResourceKey<Feature> oak = TreeFeatures.OAK;
        ResourceKey<Feature> birch = TreeFeatures.BIRCH;
        int[][] trees = {{-14, -12}, {-9, -18}, {6, -17}, {13, -11}, {19, -3}, {-19, 2}, {-24, -14}, {22, -20}, {-6, -26}, {12, -27},
                {28, 6}, {-29, 8}, {-16, 17}, {18, 16}, {32, -16}, {-34, -6}};
        int placed = 0;
        for (int i = 0; i < trees.length; i++) {
            BlockPos base = top(trees[i][0], trees[i][1]);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos p = base.offset(x, 1, z);
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(p.below(), grass, Block.UPDATE_CLIENTS);
                }
            }
            if (features.getOrThrow(i % 3 == 1 ? birch : oak).value().place(level, level.getChunkSource().getGenerator(), random, base.above())) {
                placed++;
            }
        }
        // das Biom: Ebene; erst alle Chunks laden, dann in Streifen füllen
        for (int cx = (MEADOW.getX() - WIDE - 8) >> 4; cx <= (MEADOW.getX() + WIDE + 8) >> 4; cx++) {
            for (int cz = (MEADOW.getZ() - DEEP - 8) >> 4; cz <= (MEADOW.getZ() + DEEP + 8) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level);
        for (int x = MEADOW.getX() - WIDE - 8; x <= MEADOW.getX() + WIDE + 8; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:plains", x, MEADOW.getY() - 12, MEADOW.getZ() - DEEP - 8,
                    Math.min(x + 31, MEADOW.getX() + WIDE + 8), MEADOW.getY() + 48, MEADOW.getZ() + DEEP + 8));
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Brieftaube: Biom {}, {} von {} Bäumen", level.getBiome(MEADOW).getRegisteredName(), placed,
                trees.length);
    }

    /**
     * Der Taubenschlag: ein schlanker Pfahl (Fichtenzaun), darauf ein Kasten aus hellen Birkenbrettern (3×3×2) mit zwei Fluglöchern
     * nach Süden und einem Flugbrett davor, darüber ein dunkles Satteldach aus Schwarzeichentreppen mit einem Stufen-First.
     */
    private static void dovecote(ServerLevel level) {
        BlockPos base = top(DOVE_X, DOVE_Z);
        BlockState walls = Blocks.BIRCH_PLANKS.defaultBlockState();
        BlockState roof = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (int y = 4; y <= 5; y++) {
                    level.setBlock(base.offset(x, y, z), walls, Block.UPDATE_CLIENTS);
                }
            }
        }
        // die Fluglöcher (dahinter dunkles Holz, wie ein Schatten) und das Flugbrett
        for (int x : new int[] {-1, 1}) {
            level.setBlock(base.offset(x, 5, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(x, 5, 0), Blocks.DARK_OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = -1; x <= 1; x++) {
            level.setBlock(base.offset(x, 4, 2), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), Block.UPDATE_CLIENTS);
        }
        // das Dach: Treppen nach Norden und Süden mit Überstand vorn und hinten, oben ein Stufen-First
        BlockState south = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        BlockState north = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        for (int x = -1; x <= 1; x++) {
            level.setBlock(base.offset(x, 6, 2), south, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(x, 6, -2), north, Block.UPDATE_CLIENTS);
            for (int z = -1; z <= 1; z++) {
                level.setBlock(base.offset(x, 6, z), roof, Block.UPDATE_CLIENTS);
            }
            level.setBlock(base.offset(x, 7, 1), south, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(x, 7, -1), north, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(x, 7, 0), roof, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(x, 8, 0), Blocks.DARK_OAK_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // zuletzt der Pfahl (ohne Nachbarn, an die er Latten ziehen könnte)
        for (int y = 1; y <= 3; y++) {
            level.setBlock(base.above(y), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Brieftaube: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
