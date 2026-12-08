package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.world.sandstorm.DuneShift;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldFeatures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.DuneRuin;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.phys.Vec3;

/**
 * Sandstürme und wandernde Dünen im Bild ({@code sandsturm}, 3.3.8): In der Wüste liegt eine Säulenhalle frei, daneben eine Düne, aus
 * der nur die goldene Spitze eines Obelisken ragt. Dann zieht der Sandsturm auf – Falko zwischen den Säulen ist kaum noch zu sehen.
 * Als er sich legt, ist die Säulenhalle unter einer Düne verschwunden, und der Obelisk steht frei, mit Pylontor und Sphingen. Dazu ein
 * Gehöft mit Palme.
 */
final class SandstormShowcase {
    /** Die Mitte der Szene (der erste freie Block über dem Sand). */
    private static final BlockPos CENTER = new BlockPos(9700, 150, -11800);
    private static final BlockPos HALL = CENTER.offset(-18, 0, 0);
    private static final BlockPos OBELISK = CENTER.offset(18, 0, 0);
    private static final BlockPos FARMSTEAD = CENTER.offset(-4, 0, 44);

    private SandstormShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        volatile SitePiece hall;
        volatile SitePiece obelisk;
        volatile SitePiece farmstead;
        volatile ServerPlayer falko;
        volatile Mob husk;
    }

    static void sandsturm(Deque<Step> steps) {
        Stage stage = new Stage();
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.fov().set(70);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ShowcaseRunner.hideHand = true;
            stage.self = minecraft.player.getUUID();
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "gamerule max_block_modifications 2000000", "time set 5600", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (CENTER.getX() + 2000) + " " + (CENTER.getY() + 6) + " " + CENTER.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Sandsturm: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 6000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));

        // ---- vorher: die Säulenhalle frei, daneben die Düne mit der Spitze des Obelisken
        Vec3 overview = Vec3.atBottomCenterOf(CENTER).add(-3.0, 9.5, -27.0);
        Vec3 overviewAt = Vec3.atBottomCenterOf(CENTER).add(0.0, 1.0, 1.0);
        steps.add(Step.server(level -> tp(level, stage, overview, overviewAt)));
        settle(steps, "sandsturm_vorher", 60);
        steps.add(Step.server(level -> tp(level, stage, Vec3.atBottomCenterOf(HALL).add(-8.5, 4.6, -13.5), Vec3.atBottomCenterOf(HALL).add(0.0, 2.2, 0.5))));
        settle(steps, "sandsturm_halle", 20);
        steps.add(Step.server(level -> tp(level, stage, Vec3.atBottomCenterOf(FARMSTEAD).add(1.5, 7.5, -16.5),
                Vec3.atBottomCenterOf(FARMSTEAD).add(0.0, 1.0, -1.0))));
        settle(steps, "sandsturm_gehoeft", 20);

        // ---- der Sturm: Falko zwischen den Säulen, kaum zu sehen
        steps.add(Step.server(level -> guests(level, stage)));
        steps.add(Step.server(level -> tp(level, stage, Vec3.atBottomCenterOf(HALL).add(-5.5, 3.0, -9.5), Vec3.atBottomCenterOf(HALL).add(-1.0, 2.0, -3.0))));
        steps.add(Step.command("weather rain"));
        settle(steps, "sandsturm_sturm", 260);
        steps.add(Step.server(level -> tp(level, stage, Vec3.atBottomCenterOf(HALL).add(-3.0, 2.5, -7.2), Vec3.atBottomCenterOf(HALL).add(-1.0, 1.9, -3.5))));
        settle(steps, "sandsturm_nah", 30);

        // ---- der Sturm legt sich: Die Dünen sind gewandert
        steps.add(Step.server(level -> {
            if (stage.falko != null) {
                ShowcaseGuest.leave(level, stage.falko);
                stage.falko = null;
            }
            if (stage.husk != null) {
                stage.husk.discard();
                stage.husk = null;
            }
            tp(level, stage, overview, overviewAt);
        }));
        steps.add(Step.command("weather clear"));
        steps.add(Step.waitTicks(10));
        // (die Wahl des Sturms fällt zufällig: Hier soll die Halle verschwinden und der Obelisk frei liegen)
        steps.add(Step.server(level -> {
            if (stage.hall != null && !DuneShift.covered(level, stage.hall)) {
                DuneShift.shift(level, stage.hall, true, 0.0);
            }
            if (stage.obelisk != null && DuneShift.covered(level, stage.obelisk)) {
                DuneShift.shift(level, stage.obelisk, false, 0.0);
            }
            if (stage.farmstead != null && DuneShift.covered(level, stage.farmstead)) {
                DuneShift.shift(level, stage.farmstead, false, 0.0);
            }
        }));
        settle(steps, "sandsturm_nachher", 240);
        steps.add(Step.server(level -> tp(level, stage, Vec3.atBottomCenterOf(OBELISK).add(0.5, 3.6, -18.5), Vec3.atBottomCenterOf(OBELISK).add(0.5, 4.6, 2.0))));
        settle(steps, "sandsturm_obelisk", 20);
        steps.add(Step.quit());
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

    private static void build(ServerLevel level, Stage stage) {
        RandomSource random = RandomSource.create(3308L);
        // ---- die Wüste: eben um die Ruinen, weiter draußen Dünen
        for (int dx = -72; dx <= 72; dx++) {
            for (int dz = -50; dz <= 76; dz++) {
                double near = Math.min(Math.min(dist(dx + 18, dz), dist(dx - 18, dz)), dist(dx + 4, dz - 44));
                int dune = near < 20 ? 0 : (int) Math.round(Math.max(0.0, 2.6 * (Math.sin(dx * 0.11 + 0.4) + Math.cos(dz * 0.09 + 1.3)))
                        * Math.min(1.0, (near - 20) / 12.0));
                for (int y = -14; y <= dune - 1; y++) {
                    level.setBlock(CENTER.offset(dx, y, dz), y < -4 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SAND.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
                for (int y = dune; y <= 24; y++) {
                    level.setBlock(CENTER.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        // Felsen und Nadeln in der Ferne, Kakteen und verdorrte Büsche verstreut
        placeSome(level, feature(level, "standard/desert/spires"), CENTER.offset(-46, 0, 30), 81L);
        placeSome(level, feature(level, "standard/desert/boulders"), CENTER.offset(44, 0, 30), 82L);
        placeSome(level, feature(level, "standard/desert/boulders"), CENTER.offset(-50, 0, -30), 83L);
        for (int k = 0; k < 120; k++) {
            int dx = random.nextInt(140) - 70;
            int dz = random.nextInt(120) - 46;
            double near = Math.min(Math.min(dist(dx + 18, dz), dist(dx - 18, dz)), dist(dx + 4, dz - 44));
            if (near < 17 || Math.abs(dx) < 6 && dz < -10) {
                continue;
            }
            BlockPos at = surface(level, CENTER.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at.below()).is(Blocks.SAND)) {
                continue;
            }
            if (k % 4 == 0) {
                int tall = 1 + random.nextInt(3);
                boolean free = true;
                for (int y = 0; y < tall; y++) {
                    for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                        free &= level.getBlockState(at.above(y).relative(dir)).isAir();
                    }
                }
                if (free) {
                    for (int y = 0; y < tall; y++) {
                        level.setBlock(at.above(y), Blocks.CACTUS.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            } else {
                level.setBlock(at, k % 3 == 0 ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // ---- die Ruinen (wie bei der Weltgenerierung) – und die Welt weiß von ihnen, damit der Sturm die Dünen über sie wandern lässt
        stage.hall = ruin(level, HALL, 0x51A7L << 1, DuneRuin.HALL, false);
        stage.obelisk = ruin(level, OBELISK, 0x3308L, DuneRuin.OBELISK, true);
        stage.farmstead = ruin(level, FARMSTEAD, 0x77L << 2, DuneRuin.FARMSTEAD, false);
        // ---- das Biom: Wüste (für die Farben – und für den Sturm)
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d minecraft:desert",
                CENTER.getX() - 80, CENTER.getY() - 16, CENTER.getZ() - 60, CENTER.getX() + 80, CENTER.getY() + 30, CENTER.getZ() + 84));
        KingdomsAtWar.LOGGER.info("[Showcase] Sandsturm: Halle {}, Obelisk {} (zugedeckt {}), Gehöft {}", HALL, OBELISK,
                DuneShift.covered(level, stage.obelisk), FARMSTEAD);
        List<CompletableFuture<?>> pending = new ArrayList<>();
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (CENTER.getX() - 80) >> 4; cx <= (CENTER.getX() + 80) >> 4; cx++) {
            for (int cz = (CENTER.getZ() - 60) >> 4; cz <= (CENTER.getZ() + 84) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    private static double dist(int dx, int dz) {
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Baut eine Dünenruine und trägt sie in ihren Chunk ein (wie es die Weltgenerierung tut). */
    private static SitePiece ruin(ServerLevel level, BlockPos origin, long seed, int variant, boolean covered) {
        SitePiece piece = DuneRuin.piece(origin, Rotation.NONE, seed, variant, covered);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(5), all,
                ChunkPos.containing(origin), origin);
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ModStructures.site(SiteKind.DUNE_RUIN));
        if (structure != null) {
            level.getChunkAt(origin).setStartForStructure(structure, new StructureStart(structure, ChunkPos.containing(origin), 0,
                    new PiecesContainer(List.of(piece))));
        }
        return piece;
    }

    /** Falko zwischen den Säulen der Halle (mit Blick zur Kamera), dahinter eine Mumie, die sich im Sand verirrt hat. */
    private static void guests(ServerLevel level, Stage stage) {
        Vec3 at = Vec3.atBottomCenterOf(HALL).add(-1.0, 1.0, -3.5);
        stage.falko = ShowcaseGuest.join(level, "Falko", at, 215.0f, ItemStack.EMPTY, GameType.SURVIVAL);
        stage.falko.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, false, false));
        stage.falko.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        Mob husk = net.minecraft.world.entity.EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        if (husk != null) {
            husk.snapTo(HALL.getX() + 2.5, HALL.getY() + 1, HALL.getZ() + 2.5, 200.0f, 0.0f);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            level.addFreshEntity(husk);
            if (level.getEntity(husk.getUUID()) instanceof Mob placed) {
                stage.husk = placed;
                placed.setNoAi(true);
                placed.setPersistenceRequired();
                placed.setYHeadRot(200.0f);
                placed.setYBodyRot(200.0f);
                placed.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                placed.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, false, false));
            }
        }
    }

    private static Feature feature(ServerLevel level, String name) {
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        OverworldFeatures.Entry entry = OverworldFeatures.entries().stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow();
        return features.getOrThrow(entry.featureKey()).value();
    }

    private static void placeSome(ServerLevel level, Feature feature, BlockPos at, long seed) {
        BlockPos spot = surface(level, at);
        if (spot == null) {
            return;
        }
        for (int k = 0; k < 12; k++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed + k * 7919L), spot)) {
                return;
            }
        }
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 20; y >= -6; y--) {
            BlockPos pos = new BlockPos(column.getX(), column.getY() + y, column.getZ());
            if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir() && level.getFluidState(pos.below()).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    private static void tp(ServerLevel level, Stage stage, Vec3 eye, Vec3 target) {
        ServerPlayer player = stage.self == null ? null : level.getServer().getPlayerList().getPlayer(stage.self);
        if (player == null) {
            player = level.getServer().getPlayerList().getPlayers().getFirst();
        }
        Vec3 d = target.subtract(eye);
        float yaw = (float) (-Math.atan2(d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        String command = String.format(Locale.ROOT, "execute in minecraft:overworld run tp %s %.2f %.2f %.2f %.1f %.1f", player.getScoreboardName(),
                eye.x, eye.y - 1.62, eye.z, yaw, pitch);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
    }
}
