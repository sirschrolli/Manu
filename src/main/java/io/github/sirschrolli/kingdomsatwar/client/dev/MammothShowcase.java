package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mammoth.Mammoth;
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
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Das Mammut im Bild ({@code mammoth}, 3.4.4): eine verschneite Ebene vor einem Fichtenwald, dahinter Hügel. Die Herde auf der Ebene,
 * das Gesicht mit Rüssel und Stoßzähnen, wie es trompetet, eine Mutter mit ihrem Kalb beim Fressen, ein gesatteltes Mammut mit
 * Packtaschen und zwei Reitern, seine Packtaschen geöffnet, der Ansturm mitten in einen Plündertrupp, eine wilde Herde im Angriff, und aus
 * eigener Sicht auf dem Rücken (mit dem Schwert in der Hand, von hinten und von vorn) – mitten im Ansturm.
 */
final class MammothShowcase {
    /** Der Boden der Ebene (der erste freie Block darüber). */
    private static final BlockPos PLAIN = new BlockPos(21600, 100, -9600);
    private static final int WIDE = 60;
    private static final int NORTH = 58;
    private static final int SOUTH = 42;

    private MammothShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile UUID self;
        volatile UUID bull;
        volatile UUID cow;
        volatile UUID calf;
        volatile UUID packer;
        volatile UUID charger;
        final List<UUID> riders = new ArrayList<>();
        final List<UUID> foes = new ArrayList<>();
        volatile Vec3 at = Vec3.atBottomCenterOf(PLAIN);
    }

    static void mammoth(Deque<Step> steps) {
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
                "gamerule max_block_modifications 2000000", "time set 3600", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + PLAIN.getX() + " " + (PLAIN.getY() + 6) + " " + (PLAIN.getZ() + 12) + " 180 10"));
        steps.add(Step.waitTicks(60));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Mammut: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (PLAIN.getX() - WIDE) >> 4; cx <= (PLAIN.getX() + WIDE) >> 4; cx++) {
                for (int cz = (PLAIN.getZ() - NORTH) >> 4; cz <= (PLAIN.getZ() + SOUTH) >> 4; cz++) {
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
            Vec3 g = Vec3.atBottomCenterOf(PLAIN);
            look(player, g.x, g.y + 1.0, g.z + 10.0, g.x, g.y + 2.0, g.z);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        steps.add(Step.waitTicks(120));

        // ---- die Herde auf der verschneiten Ebene
        steps.add(sync(level -> {
            BlockPos stand = surface(level, PLAIN);
            stage.at = Vec3.atBottomCenterOf(stand == null ? PLAIN : stand);
            stage.bull = spawn(level, stage.at, 22.0f).getUUID();
            Mammoth cow = spawn(level, stage.at.add(-7.0, 0.0, -3.0), 45.0f);
            stage.cow = cow.getUUID();
            Mammoth calf = spawn(level, stage.at.add(-4.6, 0.0, -0.6), 55.0f);
            calf.setAge(-24000);
            stage.calf = calf.getUUID();
            spawn(level, stage.at.add(6.0, 0.0, -7.0), -12.0f);
            spawn(level, stage.at.add(-13.0, 0.0, -10.0), 75.0f);
        }));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(2.0, 2.4, 9.0), stage.at.add(-2.5, 1.6, -3.0))));
        settle(steps, "mammut_herde", 40);
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(-8.5, 2.0, 7.0), stage.at.add(-1.0, 1.8, -3.5))));
        settle(steps, "mammut_herde2", 20);

        // ---- sein Gesicht: Rüssel und Stoßzähne
        steps.add(sync(level -> with(level, stage.bull, bull -> turn(bull, 0.0f))));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(1.0, 2.3, 4.6), stage.at.add(0.0, 2.2, 1.0))));
        settle(steps, "mammut_gesicht", 20);

        // ---- es reckt den Rüssel und trompetet
        steps.add(sync(level -> with(level, stage.bull, bull -> turn(bull, -24.0f))));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(-3.4, 1.4, 4.4), stage.at.add(0.3, 3.0, 0.8))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.server(level -> with(level, stage.bull, bull -> {
            bull.trumpet();
            ShowcaseRunner.freezeAt(level.getGameTime() + 18);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mammut_trompete"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(40));

        // ---- abseits der Herde: eine Mutter frisst, ihr Kalb (noch ohne Stoßzähne) steht bei ihr
        steps.add(sync(level -> {
            Vec3 n = nurserySpot(stage);
            Mammoth mother = spawn(level, n, 90.0f);
            stage.cow = mother.getUUID();
            Mammoth baby = spawn(level, n.add(-3.4, 0.0, 1.9), 62.0f);
            baby.setAge(-24000);
            stage.calf = baby.getUUID();
        }));
        steps.add(Step.server(level -> tp(level, stage, nurserySpot(stage).add(-1.8, 1.3, 5.4), nurserySpot(stage).add(-1.7, 1.2, 0.6))));
        steps.add(Step.waitTicks(30));
        steps.add(sync(level -> with(level, stage.cow, cow -> cow.setEating(true))));
        steps.add(Step.waitTicks(14));
        steps.add(Step.waitForChunks(600));
        steps.add(Step.screenshot("mammut_kalb"));
        steps.add(Step.waitTicks(40));

        // ---- gesattelt, mit Packtaschen, zwei Reiter hintereinander (von der Seite)
        steps.add(sync(level -> {
            Vec3 p = packSpot(stage);
            Mammoth packer = spawn(level, p, 90.0f);
            packer.setTamed(true);
            packer.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            // die Truhe wie ein Spieler anlegen (so entstehen auch die 15 Plätze)
            var chest = packer.getSlot(499);
            if (chest != null) {
                chest.set(new ItemStack(Items.CHEST));
            }
            stage.packer = packer.getUUID();
            String[] names = {"Halvard", "Runa"};
            TravelerEntity.Kind[] kinds = {TravelerEntity.Kind.MERCHANT, TravelerEntity.Kind.MERCENARY};
            for (int i = 0; i < 2; i++) {
                TravelerEntity rider = Inns.TRAVELER.get().create(level, EntitySpawnReason.COMMAND);
                rider.setup(kinds[i], i == 0 ? 0 : 2, names[i], null, null, Long.MAX_VALUE);
                rider.snapTo(p.x, p.y + 3.0, p.z, 90.0f, 0.0f);
                rider.setNoAi(true);
                rider.setPersistenceRequired();
                rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i == 0 ? Items.LEAD : Items.IRON_SWORD));
                level.addFreshEntity(rider);
                rider.startRiding(packer, true, false);
                stage.riders.add(rider.getUUID());
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, packSpot(stage).add(-0.8, 2.6, 6.4), packSpot(stage).add(-0.3, 2.2, 0.0))));
        settle(steps, "mammut_sattel", 30);

        // ---- die Packtaschen offen: 15 Plätze (der Spieler sitzt allein im Sattel)
        steps.add(sync(level -> {
            for (UUID id : stage.riders) {
                if (level.getEntity(id) instanceof TravelerEntity rider) {
                    rider.discard();
                }
            }
            stage.riders.clear();
            with(level, stage.packer, packer -> {
                ItemStack[] load = {new ItemStack(Items.SPRUCE_LOG, 64), new ItemStack(Items.SPRUCE_LOG, 64), new ItemStack(Items.IRON_INGOT, 32),
                        new ItemStack(Items.WHEAT, 48), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COAL, 40),
                        new ItemStack(Items.HAY_BLOCK, 16), new ItemStack(Items.LEATHER, 21), new ItemStack(Items.BREAD, 24),
                        new ItemStack(Items.TORCH, 64), new ItemStack(Items.SPRUCE_PLANKS, 64), new ItemStack(Items.GOLD_INGOT, 12),
                        new ItemStack(Items.SNOWBALL, 16), new ItemStack(Items.FLINT, 30), new ItemStack(Items.EMERALD, 9)};
                for (int i = 0; i < load.length; i++) {
                    var slot = packer.getSlot(500 + i);
                    if (slot != null) {
                        slot.set(load[i]);
                    }
                }
                ServerPlayer player = self(level, stage);
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
                player.getInventory().setItem(1, new ItemStack(Items.HAY_BLOCK, 12));
                player.getInventory().setItem(2, new ItemStack(Items.TORCH, 18));
                player.getInventory().setItem(3, new ItemStack(Items.BREAD, 7));
                player.getInventory().setSelectedSlot(0);
                Vec3 p = packSpot(stage);
                look(player, p.x + 1.5, p.y, p.z + 2.5, p.x - 6.0, p.y + 1.0, p.z);
                player.startRiding(packer, true, true);
            });
        }));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            minecraft.player.setYRot(90.0f);
            minecraft.player.yRotO = 90.0f;
            minecraft.player.setXRot(5.0f);
            minecraft.player.xRotO = 5.0f;
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(Step.waitTicks(120));
        steps.add(clearHud());
        steps.add(sync(level -> with(level, stage.packer, packer -> packer.openCustomInventoryScreen(self(level, stage)))));
        steps.add(Step.waitTicks(10));
        steps.add(clearHud());
        steps.add(Step.screenshot("mammut_packtaschen"));
        steps.add(sync(level -> self(level, stage).closeContainer()));
        steps.add(Step.once(minecraft -> minecraft.gui.setScreen(null)));
        steps.add(Step.waitTicks(10));

        // ---- aus eigener Sicht im Sattel, das Schwert in der Hand: vor ihm ein Plündertrupp – und es stürmt los
        steps.add(sync(level -> {
            Vec3 p = packSpot(stage);
            foes(level, stage, p.add(-6.0, 0.0, 0.0), 90.0f);
        }));
        steps.add(Step.waitTicks(20));
        steps.add(clearHud());
        steps.add(Step.screenshot("mammut_reiten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(10));
        steps.add(clearHud());
        steps.add(Step.screenshot("mammut_reiten_hinten"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.once(minecraft -> {
            if (minecraft.player.getVehicle() instanceof PlayerRideableJumping mount) {
                mount.onPlayerJump(100);
                minecraft.player.connection.send(new ServerboundPlayerCommandPacket(minecraft.player,
                        ServerboundPlayerCommandPacket.Action.START_RIDING_JUMP, 100));
            }
        }));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 2)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot("mammut_ansturm_sicht"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(40));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.stopRiding();
            player.setGameMode(GameType.SPECTATOR);
            tidy(level, stage);
        }));
        steps.add(Step.waitTicks(20));

        // ---- der Ansturm von der Seite: ein Reiter treibt es mitten in den Plündertrupp
        steps.add(sync(level -> {
            Vec3 c = chargeSpot(stage);
            Mammoth charger = spawn(level, c, -90.0f);
            charger.setNoAi(false);
            charger.setTamed(true);
            charger.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            stage.charger = charger.getUUID();
            TravelerEntity rider = Inns.TRAVELER.get().create(level, EntitySpawnReason.COMMAND);
            rider.setup(TravelerEntity.Kind.MERCENARY, 1, "Torvald", null, null, Long.MAX_VALUE);
            rider.snapTo(c.x, c.y + 3.0, c.z, -90.0f, 0.0f);
            rider.setNoAi(true);
            rider.setPersistenceRequired();
            rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            level.addFreshEntity(rider);
            rider.startRiding(charger, true, false);
            stage.riders.add(rider.getUUID());
            foes(level, stage, c.add(5.6, 0.0, 0.0), -90.0f);
        }));
        steps.add(Step.server(level -> tp(level, stage, chargeSpot(stage).add(3.2, 1.8, 7.4), chargeSpot(stage).add(3.2, 1.7, 0.0))));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(600));
        // kurz vor dem Aufprall …
        steps.add(sync(level -> with(level, stage.charger, charger -> {
            turn(charger, -90.0f);
            charger.stampede(1.0f);
            ShowcaseRunner.freezeAt(level.getGameTime() + 2);
        })));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mammut_ansturm"));
        steps.add(Step.thaw());
        // … und mittendrin
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 9)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mammut_ansturm2"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(30));

        // ---- eine wilde Herde im Angriff: gesenkte Stoßzähne, Schnee stiebt
        steps.add(sync(level -> {
            tidy(level, stage);
            with(level, stage.bull, bull -> {
                turn(bull, 8.0f);
                bull.setCharging(true);
            });
        }));
        steps.add(Step.server(level -> tp(level, stage, stage.at.add(3.4, 1.0, 4.4), stage.at.add(0.0, 2.0, 0.3))));
        steps.add(Step.waitTicks(24));
        steps.add(Step.server(level -> ShowcaseRunner.freezeAt(level.getGameTime() + 2)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(Step.screenshot("mammut_wut"));
        steps.add(Step.thaw());
        steps.add(Step.quit());
    }

    // =====================================================================================
    // Die Mammuts
    // =====================================================================================

    private static Vec3 packSpot(Stage stage) {
        return stage.at.add(17.0, 0.0, 10.0);
    }

    private static Vec3 chargeSpot(Stage stage) {
        return stage.at.add(-20.0, 0.0, 12.0);
    }

    private static Vec3 nurserySpot(Stage stage) {
        return stage.at.add(-8.0, 0.0, 17.0);
    }

    private static Mammoth spawn(ServerLevel level, Vec3 at, float yaw) {
        BlockPos stand = surface(level, BlockPos.containing(at));
        Vec3 spot = stand == null ? at : new Vec3(at.x, stand.getY(), at.z);
        Mammoth mammoth = Legends.MAMMOTH.get().create(level, EntitySpawnReason.COMMAND);
        mammoth.snapTo(spot.x, spot.y, spot.z, yaw, 0.0f);
        turn(mammoth, yaw);
        mammoth.setNoAi(true);
        mammoth.setPersistenceRequired();
        level.addFreshEntity(mammoth);
        return mammoth;
    }

    /** Ein Plündertrupp (Wegelagerer und Schlächter), der dem Mammut entgegensieht. */
    private static void foes(ServerLevel level, Stage stage, Vec3 center, float mammothYaw) {
        double rad = Math.toRadians(mammothYaw);
        Vec3 ahead = new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
        Vec3 side = new Vec3(ahead.z, 0.0, -ahead.x);
        float faceYaw = mammothYaw + 180.0f;
        double[][] spots = {{0.0, 0.0}, {0.9, 1.3}, {0.6, -1.3}, {2.2, 0.5}};
        for (int i = 0; i < spots.length; i++) {
            Vec3 at = center.add(ahead.scale(spots[i][0])).add(side.scale(spots[i][1]));
            BlockPos stand = surface(level, BlockPos.containing(at));
            Mob foe = (i % 2 == 0 ? ModEntities.PILLAGER.get() : ModEntities.VINDICATOR.get()).create(level, EntitySpawnReason.COMMAND);
            foe.snapTo(at.x, stand == null ? at.y : stand.getY(), at.z, faceYaw, 0.0f);
            foe.setYHeadRot(faceYaw);
            foe.setYBodyRot(faceYaw);
            foe.setPersistenceRequired();
            foe.setNoAi(true);
            foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i % 2 == 0 ? Items.CROSSBOW : Items.IRON_AXE));
            level.addFreshEntity(foe);
            stage.foes.add(foe.getUUID());
        }
    }

    private static void turn(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.yHeadRotO = yaw;
        mob.yBodyRotO = yaw;
    }

    private static void with(ServerLevel level, UUID id, Consumer<Mammoth> action) {
        if (id != null && level.getEntity(id) instanceof Mammoth mammoth && mammoth.isAlive()) {
            action.accept(mammoth);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Mammut: kein Mammut");
    }

    /** Der Plündertrupp, liegengebliebene Dinge und die Reiter fort. */
    private static void tidy(ServerLevel level, Stage stage) {
        for (UUID id : stage.foes) {
            var foe = level.getEntity(id);
            if (foe != null) {
                foe.discard();
            }
        }
        stage.foes.clear();
        AABB area = new AABB(PLAIN).inflate(WIDE, 30.0, NORTH);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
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
    // Bauen
    // =====================================================================================

    /** Wie hoch der Boden an dieser Stelle liegt: die Ebene leicht gewellt, im Norden hinter dem Wald Hügel, zu den Seiten sanft steigend. */
    private static int height(int dx, int dz) {
        double wave = 0.9 * Math.sin(dx * 0.13 + 0.4) * Math.cos(dz * 0.11 + 0.9) + 0.6 * Math.sin((dx - dz) * 0.07);
        double north = dz < -30 ? Math.min(24.0, Math.pow(-30.0 - dz, 1.25) * 0.9) : 0.0;
        double side = Math.max(0.0, Math.abs(dx) - 42.0) * 0.5;
        double south = Math.max(0.0, dz - 30.0) * 0.4;
        return (int) Math.round(Math.max(0.0, north + side + south + wave + 1.0));
    }

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3440L);
        int w = WIDE * 2 + 1;
        int d = NORTH + SOUTH + 1;
        int[][] heights = new int[w][d];
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -NORTH; dz <= SOUTH; dz++) {
                heights[dx + WIDE][dz + NORTH] = height(dx, dz);
            }
        }
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState().setValue(GrassBlock.SNOWY, true);
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState();
        for (int dx = -WIDE; dx <= WIDE; dx++) {
            for (int dz = -NORTH; dz <= SOUTH; dz++) {
                int h = heights[dx + WIDE][dz + NORTH];
                int steep = 0;
                for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = dx + n[0] + WIDE;
                    int z = dz + n[1] + NORTH;
                    if (x >= 0 && x < w && z >= 0 && z < d) {
                        steep = Math.max(steep, h - heights[x][z]);
                    }
                }
                for (int y = -8; y < h; y++) {
                    BlockState state;
                    if (y >= h - 1 - steep && steep >= 1) {
                        state = snow;
                    } else if (y == h - 1) {
                        state = grass;
                    } else if (y >= h - 3) {
                        state = dirt;
                    } else {
                        state = random.nextInt(4) == 0 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    }
                    level.setBlock(PLAIN.offset(dx, y, dz), state, Block.UPDATE_CLIENTS);
                }
                // Schnee auf allem (eine oder zwei Lagen, hier und da eine Wehe)
                int layers = 1 + (random.nextInt(5) == 0 ? 1 : 0) + (Math.floorMod(dx * 3 + dz * 5, 17) == 0 ? 1 : 0);
                level.setBlock(PLAIN.offset(dx, h, dz), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers),
                        Block.UPDATE_CLIENTS);
            }
        }
        // der Fichtenwald im Norden und an den Seiten, einzelne Fichten auf der Ebene
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 3000 && trees.size() < 120; k++) {
            int dx = random.nextInt(2 * WIDE - 6) - WIDE + 3;
            int dz = random.nextInt(NORTH + SOUTH - 6) - NORTH + 3;
            boolean forest = dz < -22 || Math.abs(dx) > 36;
            boolean lone = !forest && random.nextInt(40) == 0 && Math.abs(dx) > 12;
            if (!forest && !lone || dz > -22 && dz < 26 && Math.abs(dx) < 26 && !lone) {
                continue;
            }
            BlockPos at = surface(level, PLAIN.offset(dx, 0, dz));
            if (at == null || trees.stream().anyMatch(o -> o.distSqr(at) < (forest ? 12.0 : 64.0))) {
                continue;
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            var kind = random.nextInt(8) == 0 ? TreeFeatures.MEGA_SPRUCE : TreeFeatures.SPRUCE;
            if (features.getOrThrow(kind).value().place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            } else {
                level.setBlock(at, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // Schnee auf den Zweigen
        for (BlockPos tree : trees) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    for (int y = 30; y >= 1; y--) {
                        BlockPos pos = tree.offset(dx, y, dz);
                        if (level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).is(Blocks.SPRUCE_LEAVES)
                                && random.nextInt(3) != 0) {
                            level.setBlock(pos, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
                            break;
                        }
                    }
                }
            }
        }
        // ein paar Felsbrocken mit Schnee obenauf
        int[][] rocks = {{-12, 6}, {11, -6}, {-26, -8}, {24, 18}, {3, 21}};
        for (int[] rock : rocks) {
            BlockPos at = surface(level, PLAIN.offset(rock[0], 0, rock[1]));
            if (at == null) {
                continue;
            }
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int top = 2 - (Math.abs(dx) + Math.abs(dz) + random.nextInt(2)) / 2;
                    for (int y = -1; y < top; y++) {
                        BlockState stone = random.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                                : random.nextInt(2) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
                        level.setBlock(at.offset(dx, y, dz), stone, Block.UPDATE_CLIENTS);
                    }
                    if (top >= 0) {
                        level.setBlock(at.offset(dx, top, dz), Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        // das Biom: verschneite Ebene; in Streifen, damit keiner zu groß für den Befehl wird (alle Chunks erst laden – der Befehl will sie
        // geladen sehen, auch die am Rand, an die sonst nichts rührt)
        for (int cx = (PLAIN.getX() - WIDE - 8) >> 4; cx <= (PLAIN.getX() + WIDE + 8) >> 4; cx++) {
            for (int cz = (PLAIN.getZ() - NORTH - 8) >> 4; cz <= (PLAIN.getZ() + SOUTH + 8) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        var source = level.getServer().createCommandSourceStack().withLevel(level);
        for (int x = PLAIN.getX() - WIDE - 8; x <= PLAIN.getX() + WIDE + 8; x += 32) {
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT,
                    "fillbiome %d %d %d %d %d %d minecraft:snowy_plains", x, PLAIN.getY() - 16, PLAIN.getZ() - NORTH - 8,
                    Math.min(x + 31, PLAIN.getX() + WIDE + 8), PLAIN.getY() + 48, PLAIN.getZ() + SOUTH + 8));
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Mammut: Biom {}, {} Fichten", level.getBiome(PLAIN.above(2)).getRegisteredName(), trees.size());
    }

    /** Der erste freie Block über dem Boden (Schneelagen zählen als frei). */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 40; y >= -8; y--) {
            BlockPos pos = new BlockPos(column.getX(), PLAIN.getY() + y, column.getZ());
            BlockState state = level.getBlockState(pos);
            BlockState below = level.getBlockState(pos.below());
            if ((state.isAir() || state.is(Blocks.SNOW)) && !below.isAir() && !below.is(Blocks.SNOW)) {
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
        java.util.concurrent.atomic.AtomicBoolean queued = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        return (minecraft, ticks) -> {
            if (queued.compareAndSet(false, true)) {
                var server = minecraft.getSingleplayerServer();
                server.execute(() -> {
                    try {
                        action.accept(server.overworld());
                    } catch (RuntimeException e) {
                        KingdomsAtWar.LOGGER.error("[Showcase] Mammut: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get();
        };
    }
}
