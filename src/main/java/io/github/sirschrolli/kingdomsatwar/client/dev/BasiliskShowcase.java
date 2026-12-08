package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.Basilisk;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneGaze;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.BasiliskWell;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * Der Basilisk im Bild ({@code basilisk}, 3.4.0): sein Brunnen im verdorrten Land, die Zisterne mit den Steinbildern und ihm am Nest,
 * sein Blick (die gelbgrünen Spuren zu einem Wüstenzombie, der zu Stein wird), der erhobene Schild, der den Blick zurückwirft, er selbst
 * zu Stein, ein Steinbild aus der Nähe, die Steinschicht am Rand des eigenen Bildschirms und das Basiliskenauge in der Hand.
 */
final class BasiliskShowcase {
    /** Die Mitte des Brunnens (der erste freie Block über dem Hof). */
    private static final BlockPos WELL = new BlockPos(13500, 140, -14000);
    private static final int REACH = 60;

    private BasiliskShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
    }

    static void basilisk(Deque<Step> steps) {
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
                "gamerule max_block_modifications 2000000", "time set 5000", "weather clear", "difficulty normal", "gamemode spectator",
                "advancement grant @s from kingdomsatwar:adventure/basilisk_well"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (WELL.getX() + 2000) + " " + (WELL.getY() + 6) + " " + WELL.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Basilisk: Bauen fehlgeschlagen", e);
            } finally {
                stage.ready = true;
            }
            List<CompletableFuture<?>> pending = new ArrayList<>();
            var light = level.getChunkSource().getLightEngine();
            for (int cx = (WELL.getX() - REACH) >> 4; cx <= (WELL.getX() + REACH) >> 4; cx++) {
                for (int cz = (WELL.getZ() - REACH) >> 4; cz <= (WELL.getZ() + REACH) >> 4; cz++) {
                    pending.add(light.waitForPendingTasks(cx, cz));
                }
            }
            CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
        }));
        steps.add(Step.until(() -> stage.ready, 9000));
        steps.add(Step.until(() -> stage.lit, 9000));
        steps.add(Step.waitTicks(40));

        Vec3 v = Vec3.atBottomCenterOf(WELL);
        double floor = BasiliskWell.FLOOR + 1;
        // (einmal kurz im Überlebensmodus: das Biom ist entdeckt, die Anzeige der Heldenerfahrung verschwindet bis zu den Bildern)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            look(player, v.x + 6.0, v.y, v.z + 6.0, v.x, v.y, v.z);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(sync(level -> self(level, stage).setGameMode(GameType.SPECTATOR)));
        // ---- der Brunnen im verdorrten Land, am Rand die Steinbilder
        steps.add(Step.server(level -> tp(level, stage, v.add(-8.5, 5.0, -9.5), v.add(1.5, 0.5, 1.0))));
        settle(steps, "basilisk_brunnen", 80);

        // ---- unten: die Zisterne, der Basilisk am Nest (im Dunkeln mit Nachtsicht)
        steps.add(Step.server(level -> {
            self(level, stage).addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            // (er bleibt an seinem Platz: ohne eigene Gedanken – sein Blick geht trotzdem)
            basilisk(level, b -> {
                b.setNoAi(true);
                b.snapTo(v.x, v.y + floor, v.z + BasiliskWell.LAIR.getZ(), 180.0f, 0.0f);
            });
        }));
        steps.add(Step.server(level -> tp(level, stage, v.add(1.5, floor + 2.6, 0.5), v.add(0.0, floor + 0.6, 12.0))));
        settle(steps, "basilisk_zisterne", 30);

        // ---- der Blick: er richtet sich auf, die Kragen gespreizt, die Spur zu einem Wüstenzombie, der zu Stein wird
        steps.add(Step.server(level -> {
            Mob husk = ModEntities.HUSK.get().create(level, EntitySpawnReason.COMMAND);
            if (husk != null) {
                husk.snapTo(v.x + 3.5, v.y + floor, v.z + 11.5, 90.0f, 0.0f);
                husk.setYHeadRot(90.0f);
                husk.setYBodyRot(90.0f);
                husk.setNoAi(true);
                level.addFreshEntity(husk);
                basilisk(level, b -> {
                    b.snapTo(v.x, v.y + floor, v.z + BasiliskWell.LAIR.getZ(), 180.0f, 0.0f);
                    b.setTarget(husk);
                    b.rear();
                });
            }
        }));
        steps.add(Step.server(level -> tp(level, stage, v.add(2.3, floor + 1.9, 6.8), v.add(1.6, floor + 1.0, 11.2))));
        steps.add(Step.waitTicks(Basilisk.REAR_TICKS + 14));
        steps.add(Step.screenshot("basilisk_blick"));
        steps.add(Step.waitTicks(Basilisk.STARE_TICKS));
        steps.add(Step.server(level -> {
            for (Mob husk : level.getEntitiesOfClass(Mob.class, new AABB(WELL).inflate(30.0), m -> m.getType() == ModEntities.HUSK.get())) {
                husk.discard();
            }
            basilisk(level, b -> b.setTarget(null));
        }));

        // ---- der erhobene Schild wirft den Blick zurück (eigene Sicht, im Überlebensmodus)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            player.setHealth(player.getMaxHealth());
            // (östlich der Rinne – westlich stünde ein Steinbild im Bild –, er genau gegenüber; der Blick etwas gesenkt, damit sein
            // Kopf über dem erhobenen Schild bleibt)
            look(player, v.x + 1.2, v.y + floor, v.z + 7.0, v.x + 1.2, v.y + floor + 0.5, v.z + BasiliskWell.LAIR.getZ() - 1.0);
            basilisk(level, b -> {
                b.snapTo(v.x + 1.2, v.y + floor, v.z + BasiliskWell.LAIR.getZ(), 180.0f, 0.0f);
                b.setTarget(player);
                b.rear();
            });
            // der Augenblick: acht Ticks, nachdem der Schild den Blick zurückzuwerfen begann (zu Stein wird er nach MIRROR_TICKS) –
            // die Welt hält an, gleich wie langsam der Rechner zeichnet
            ShowcaseRunner.freezeAt(level.getGameTime() + Basilisk.REAR_TICKS + 8);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(6));
        steps.add(clearHud());
        steps.add(Step.screenshot("basilisk_spiegel"));
        steps.add(Step.thaw());
        steps.add(Step.waitTicks(Basilisk.MIRROR_TICKS + 10));
        steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        // ---- er ist zu Stein (von der Seite)
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SPECTATOR);
            player.setData(ModAttachments.STONE_GAZE, 0);
            basilisk(level, b -> b.snapTo(v.x, v.y + floor, v.z + BasiliskWell.LAIR.getZ(), b.getYRot(), 0.0f));
        }));
        steps.add(Step.server(level -> tp(level, stage, v.add(2.8, floor + 2.0, 7.0), v.add(0.4, floor + 0.9, 10.0))));
        steps.add(Step.waitTicks(12));
        steps.add(Step.screenshot("basilisk_stein"));

        // ---- ein Steinbild aus der Nähe (auf der Flucht erstarrt, der Blick zurück), hinten der Basilisk
        steps.add(Step.server(level -> tp(level, stage, v.add(-2.6, floor + 1.9, 5.6), v.add(-1.3, floor + 1.4, 8.6))));
        steps.add(Step.waitTicks(Basilisk.STONE_TICKS));
        steps.add(Step.screenshot("basilisk_steinbild"));

        // ---- der eigene Bildschirm: der Stein kriecht vom Rand herein
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.setHealth(player.getMaxHealth());
            player.removeEffect(MobEffects.NIGHT_VISION);
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            // wer ihm in die Augen sieht, versteinert doppelt so schnell (wieder östlich der Rinne, er genau gegenüber)
            look(player, v.x + 1.2, v.y + floor, v.z + 7.0, v.x + 1.2, v.y + floor + 1.3, v.z + BasiliskWell.LAIR.getZ() - 1.2);
            basilisk(level, b -> {
                b.snapTo(v.x + 1.2, v.y + floor, v.z + BasiliskWell.LAIR.getZ(), 180.0f, 0.0f);
                b.setTarget(player);
                b.rear();
            });
            // nach fünfzig Ticks in seinen Augen ist man ganz zu Stein – die Welt hält kurz davor an (die Kruste ist fast zu,
            // und noch fliegen keine Steinsplitter vor dem Auge)
            ShowcaseRunner.freezeAt(level.getGameTime() + Basilisk.REAR_TICKS + 47);
        }));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.frozen());
        steps.add(Step.waitTicks(8));
        steps.add(clearHud());
        steps.add(Step.screenshot("basilisk_versteinert"));
        steps.add(Step.thaw());
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.SPECTATOR);
            player.removeEffect(ModEffects.PETRIFIED);
            player.removeEffect(ModEffects.PETRIFYING);
            player.setData(ModAttachments.STONE_GAZE, 0);
            basilisk(level, Entity::discard);
        }));
        steps.add(Step.hud(false));
        steps.add(Step.waitTicks(40));

        // ---- das Basiliskenauge: in der eigenen Hand, von vorn (F5) – oben am Brunnen
        steps.add(sync(level -> {
            ServerPlayer player = self(level, stage);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.removeEffect(MobEffects.NIGHT_VISION);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Legends.BASILISK_EYE.get()));
            look(player, v.x + 4.5, v.y, v.z + 5.5, v.x + 1.5, v.y + 1.6, v.z + 1.5);
        }));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        steps.add(Step.hud(true));
        steps.add(clearHud());
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("basilisk_auge_ich"));
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("basilisk_auge_vorn"));
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK)));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screenshot("basilisk_auge_hinten"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            ShowcaseRunner.hideHand = true;
        }));
        steps.add(Step.quit());
    }

    /** Tut etwas mit dem Basilisken der Zisterne. */
    private static void basilisk(ServerLevel level, java.util.function.Consumer<Basilisk> action) {
        for (Basilisk basilisk : level.getEntitiesOfClass(Basilisk.class, new AABB(WELL).inflate(40.0), Entity::isAlive)) {
            action.accept(basilisk);
            return;
        }
        KingdomsAtWar.LOGGER.warn("[Showcase] Basilisk: kein Basilisk in der Zisterne");
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(BasiliskShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    private static void tidy(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(WELL).inflate(REACH, 40.0, REACH))) {
            item.discard();
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(3400L);
        BlockPos c = WELL;
        // die Ebene: eben um den Brunnen, weiter draußen sanfte Hügel; tief darunter Fels für die Zisterne
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                double t = Math.min(1.0, Math.max(0.0, (r - 24.0) / 26.0));
                double far = t * t * (3.0 - 2.0 * t);
                double wave = 1.2 * Math.sin(0.067 * dx + 0.041 * dz + 0.5) + 1.0 * Math.sin(-0.049 * dx + 0.083 * dz + 1.7)
                        + 0.6 * Math.sin(0.1 * dx - 0.07 * dz + 2.9);
                int hill = (int) Math.round(Math.max(0.0, far * (wave + 1.3)));
                for (int y = -26; y <= hill - 1; y++) {
                    BlockState state = y == hill - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : y < -4 ? Blocks.STONE.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState();
                    level.setBlock(c.offset(dx, y, dz), state, Block.UPDATE_CLIENTS);
                }
                for (int y = hill; y <= 24; y++) {
                    level.setBlock(c.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // der Brunnen (nicht gedreht)
        SitePiece piece = BasiliskWell.piece(c, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(c), c);
        // ein paar Bäume weit draußen, Gras und Blumen auf der Ebene (nicht im verdorrten Land)
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        List<ResourceKey<Feature>> kinds = List.of(TreeFeatures.OAK, TreeFeatures.OAK, TreeFeatures.BIRCH);
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 800 && trees.size() < 14; k++) {
            int dx = random.nextInt(2 * REACH - 8) - REACH + 4;
            int dz = random.nextInt(2 * REACH - 8) - REACH + 4;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 26 || r > 56) {
                continue;
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || trees.stream().anyMatch(o -> o.distSqr(at) < 64.0) || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            if (features.getOrThrow(kinds.get(random.nextInt(kinds.size()))).value().place(level, level.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            }
        }
        for (int k = 0; k < 2600; k++) {
            int dx = random.nextInt(2 * REACH) - REACH;
            int dz = random.nextInt(2 * REACH) - REACH;
            if (dx * dx + dz * dz < 14 * 14) {
                continue;
            }
            BlockPos at = surface(level, c.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
                continue;
            }
            int f = random.nextInt(24);
            Block plant = f < 15 ? Blocks.SHORT_GRASS : f < 17 ? Blocks.DANDELION : f < 19 ? Blocks.POPPY : f < 20 ? Blocks.CORNFLOWER
                    : f < 21 ? Blocks.OXEYE_DAISY : null;
            if (plant != null) {
                level.setBlock(at, plant.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:plains",
                c.getX() - REACH, c.getY() - 26, c.getZ() - REACH, c.getX() + REACH, c.getY() + 24, c.getZ() + REACH));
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
                        KingdomsAtWar.LOGGER.error("[Showcase] Basilisk: Schritt fehlgeschlagen", e);
                    } finally {
                        done.set(true);
                    }
                });
            }
            return done.get() || ticks > 6000;
        };
    }
}
