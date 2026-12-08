package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldFeatures;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;

/**
 * Treibsand in freier Natur im Bild ({@code treibsand}, 3.3.7): ein Treibsandloch in der Wüste zwischen Dünen und Kakteen, verdorrte
 * Büsche und ein Schädel am Rand – Falko steckt bis zur Hüfte darin, Brunhild reicht ihm ein Seil, ein Wüstenzombie ist schon bis zum
 * Hals versunken; der Morast im Sumpf zwischen Sumpfeichen, Tümpeln und Seerosen, ein Zombie bis zur Brust darin; und die beiden Blöcke
 * neben Sand und Schlamm.
 */
final class QuicksandShowcase {
    /** Die Mitte des Treibsandlochs in der Wüste (der erste freie Block über dem Sand). */
    private static final BlockPos DESERT = new BlockPos(9000, 150, -11400);
    /** Die Mitte des Morasts im Sumpf. */
    private static final BlockPos SWAMP = new BlockPos(9300, 150, -11400);
    /** Von wo die Kamera blickt (von der Szene aus gesehen, waagerecht). */
    private static final Vec3 CAMERA = new Vec3(0.6, 0.0, 0.8);

    private QuicksandShowcase() {}

    private static final class Stage {
        volatile boolean ready;
        volatile boolean lit;
        volatile java.util.UUID self;
        /** Wo Falko im Treibsand steckt, wo der Zombie im Morast. */
        volatile Vec3 falkoAt;
        volatile Vec3 zombieAt;
        volatile Vec3 desertCenter;
        volatile Vec3 swampCenter;
        volatile ServerPlayer brunhild;
        volatile ServerPlayer falko;
    }

    static void treibsand(Deque<Step> steps) {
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
                "gamerule max_block_modifications 2000000", "time set 5200", "weather clear", "difficulty normal", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.command("tp @s " + (DESERT.getX() + 2000) + " " + (DESERT.getY() + 6) + " " + DESERT.getZ() + " 0 20"));
        steps.add(Step.waitForChunks(800));
        steps.add(Step.server(level -> {
            try {
                build(level, stage);
            } catch (RuntimeException e) {
                KingdomsAtWar.LOGGER.error("[Showcase] Treibsand: Bauen fehlgeschlagen", e);
                stage.lit = true;
            } finally {
                stage.ready = true;
            }
        }));
        steps.add(Step.until(() -> stage.ready, 6000));
        steps.add(Step.until(() -> stage.lit, 6000));
        steps.add(Step.waitTicks(40));

        // ---- die Wüste
        steps.add(Step.server(level -> {
            Vec3 c = stage.desertCenter != null ? stage.desertCenter : Vec3.atBottomCenterOf(DESERT);
            tp(level, stage, c.add(CAMERA.scale(9.0)).add(0.0, 4.2, 0.0), c.add(0.0, 0.3, 0.0));
        }));
        settle(steps, "treibsand_wueste", 60);
        steps.add(Step.server(level -> {
            Vec3 f = stage.falkoAt != null ? stage.falkoAt : Vec3.atBottomCenterOf(DESERT);
            tp(level, stage, f.add(CAMERA.scale(4.4)).add(0.0, 2.6, 0.0), f.add(0.0, 1.1, 0.0));
        }));
        settle(steps, "treibsand_versinken", 20);
        steps.add(Step.server(level -> {
            Vec3 c = stage.desertCenter != null ? stage.desertCenter : Vec3.atBottomCenterOf(DESERT);
            tp(level, stage, c.add(-5.5, 3.4, 6.0), c.add(0.5, 0.2, -0.5));
        }));
        settle(steps, "treibsand_wueste2", 20);

        // ---- die Blöcke: Sand und Treibsand, Schlamm und Morast
        steps.add(Step.server(level -> tp(level, stage, Vec3.atBottomCenterOf(DESERT.offset(-24, 0, 14)).add(0.0, 4.6, 5.6),
                Vec3.atBottomCenterOf(DESERT.offset(-24, 0, 14)).add(0.0, -0.8, -0.3))));
        settle(steps, "treibsand_bloecke", 30);

        // ---- der Sumpf, im Regen
        steps.add(Step.command("weather rain"));
        steps.add(Step.server(level -> {
            Vec3 c = stage.swampCenter != null ? stage.swampCenter : Vec3.atBottomCenterOf(SWAMP);
            tp(level, stage, c.add(CAMERA.scale(9.0)).add(0.0, 3.8, 0.0), c.add(0.0, 0.3, 0.0));
        }));
        settle(steps, "treibsand_morast", 80);
        steps.add(Step.server(level -> {
            Vec3 z = stage.zombieAt != null ? stage.zombieAt : Vec3.atBottomCenterOf(SWAMP);
            tp(level, stage, z.add(CAMERA.scale(3.8)).add(0.0, 2.0, 0.0), z.add(0.0, 1.2, 0.0));
        }));
        settle(steps, "treibsand_morast_nah", 20);

        steps.add(Step.server(level -> {
            for (ServerPlayer guest : new ServerPlayer[] {stage.brunhild, stage.falko}) {
                if (guest != null) {
                    ShowcaseGuest.leave(level, guest);
                }
            }
        }));
        steps.add(Step.quit());
    }

    private static void settle(Deque<Step> steps, String name, int wait) {
        steps.add(Step.server(QuicksandShowcase::tidy));
        steps.add(Step.waitTicks(wait));
        steps.add(Step.waitForChunks(1500));
        steps.add(Step.waitTicks(15));
        steps.add(Step.screenshot(name));
    }

    /**
     * Räumt vor jedem Bild auf: Verdorrte Büsche, denen der Treibsand den Boden nahm, ließen Stöcke fallen, und die
     * Wesen heben auf, was herumliegt – nichts liegt herum, nichts ragt aus dem Sand.
     */
    private static void tidy(ServerLevel level) {
        for (BlockPos c : new BlockPos[] {DESERT, SWAMP}) {
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(c).inflate(48.0, 24.0, 48.0);
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
                item.discard();
            }
            for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
                if (!mob.getMainHandItem().isEmpty() || !mob.getOffhandItem().isEmpty()) {
                    KingdomsAtWar.LOGGER.info("[Showcase] Treibsand: {} hielt {} / {}", mob.getType(), mob.getMainHandItem(), mob.getOffhandItem());
                }
                mob.setCanPickUpLoot(false);
                mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static void build(ServerLevel level, Stage stage) {
        RandomSource random = RandomSource.create(3307L);
        // ---- die Wüste: Sand über Sandstein, eben um das Loch, weiter draußen Dünen
        for (int dx = -44; dx <= 44; dx++) {
            for (int dz = -40; dz <= 40; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                int dune = d < 16 ? 0 : (int) Math.round(Math.max(0.0, 2.4 * (Math.sin(dx * 0.13 + 0.6) + Math.cos(dz * 0.1 + 1.1)))
                        * Math.min(1.0, (d - 16) / 10.0));
                for (int y = -8; y <= dune - 1; y++) {
                    level.setBlock(DESERT.offset(dx, y, dz), y < -4 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SAND.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
                for (int y = dune; y <= 20; y++) {
                    level.setBlock(DESERT.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        Feature quicksand = feature(level, "standard/desert/quicksand");
        Feature quagmire = feature(level, "standard/swamp/quagmire");
        Feature moor = feature(level, "mist_moor/quagmire");
        placeSome(level, quicksand, DESERT, 3307L);
        placeSome(level, quicksand, DESERT.offset(16, 0, -10), 4401L);
        // Felsen, Nadeln, Kakteen und verdorrte Büsche (nicht am Loch)
        placeSome(level, feature(level, "standard/desert/spires"), DESERT.offset(-20, 0, -18), 91L);
        placeSome(level, feature(level, "standard/desert/boulders"), DESERT.offset(14, 0, 9), 92L);
        placeSome(level, feature(level, "standard/desert/boulders"), DESERT.offset(-15, 0, 6), 93L);
        for (int k = 0; k < 70; k++) {
            int dx = random.nextInt(80) - 40;
            int dz = random.nextInt(76) - 38;
            if (dx * dx + dz * dz < 100) {
                continue;
            }
            BlockPos at = surface(level, DESERT.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at.below()).is(Blocks.SAND)) {
                continue;
            }
            if (k % 3 == 0) {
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
                level.setBlock(at, Blocks.DEAD_BUSH.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // die Blöcke zum Vergleich: Sand, Treibsand – Schlamm, Morast (je zwei mal zwei, auf Stein)
        BlockPos board = DESERT.offset(-24, 0, 14);
        BlockState[] kinds = {Blocks.SAND.defaultBlockState(), TempleGear.QUICKSAND.get().defaultBlockState(), Blocks.MUD.defaultBlockState(),
                TempleGear.QUAGMIRE.get().defaultBlockState()};
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -6; dz <= 7; dz++) {
                boolean slab = Math.abs(dx) <= 6 && dz >= -3 && dz <= 2;
                if (slab) {
                    level.setBlock(board.offset(dx, -1, dz), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                // (ringsum nichts, was den Blick stört: keine Kakteen, keine Büsche)
                for (int y = 0; y <= 4; y++) {
                    level.setBlock(board.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int k = 0; k < 4; k++) {
            int x0 = new int[] {-5, -2, 1, 4}[k];
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    level.setBlock(board.offset(x0 + dx, -1, dz), kinds[k], Block.UPDATE_CLIENTS);
                }
            }
        }

        // ---- der Sumpf: Gras über Erde, Schlammflecken, Tümpel mit Seerosen, Sumpfeichen
        for (int dx = -44; dx <= 44; dx++) {
            for (int dz = -40; dz <= 40; dz++) {
                double n = Math.sin(dx * 0.21 + 0.3) + Math.cos(dz * 0.17 - 0.8) + Math.sin((dx + dz) * 0.11);
                boolean pool = dx * dx + dz * dz > 110 && n > 1.6;
                for (int y = -6; y <= -1; y++) {
                    BlockState state = y < -1 ? Blocks.DIRT.defaultBlockState()
                            : n < -1.4 ? Blocks.MUD.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                    if (pool && y >= -2) {
                        state = Blocks.WATER.defaultBlockState();
                    }
                    level.setBlock(SWAMP.offset(dx, y, dz), state, Block.UPDATE_CLIENTS);
                }
                for (int y = 0; y <= 24; y++) {
                    level.setBlock(SWAMP.offset(dx, y, dz), pool && y == 0 && random.nextInt(4) == 0 ? Blocks.LILY_PAD.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        placeSome(level, quagmire, SWAMP, 5501L);
        placeSome(level, moor, SWAMP.offset(-15, 0, -9), 5502L);
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        List<BlockPos> trees = new ArrayList<>();
        for (int k = 0; k < 300 && trees.size() < 14; k++) {
            int dx = random.nextInt(84) - 42;
            int dz = random.nextInt(76) - 38;
            if (dx * dx + dz * dz < 160) {
                continue;
            }
            BlockPos at = surface(level, SWAMP.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) || trees.stream().anyMatch(t -> t.distSqr(at) < 49.0)) {
                continue;
            }
            if (features.getOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.SWAMP_OAK).value().place(level,
                    level.getChunkSource().getGenerator(), random, at)) {
                trees.add(at);
            }
        }
        placeSome(level, feature(level, "standard/swamp/reeds"), SWAMP.offset(12, 0, 8), 61L);
        for (int k = 0; k < 260; k++) {
            int dx = random.nextInt(84) - 42;
            int dz = random.nextInt(76) - 38;
            BlockPos at = surface(level, SWAMP.offset(dx, 0, dz));
            if (at == null || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) || !level.getBlockState(at).isAir()) {
                continue;
            }
            int r = random.nextInt(8);
            level.setBlock(at, r < 4 ? Blocks.SHORT_GRASS.defaultBlockState() : r < 6 ? Blocks.FERN.defaultBlockState()
                    : r < 7 ? Blocks.BLUE_ORCHID.defaultBlockState() : Blocks.BROWN_MUSHROOM.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        // ---- die Wesen: Falko bis zur Hüfte im Treibsand, Brunhild am Rand mit einem Seil, ein Wüstenzombie bis zum Hals; im Morast ein
        // Zombie bis zur Brust
        stage.desertCenter = center(level, DESERT, TempleGear.QUICKSAND.get());
        stage.swampCenter = center(level, SWAMP, TempleGear.QUAGMIRE.get());
        Vec3 dc = stage.desertCenter;
        // (alle blicken zur Kamera)
        float toCamera = (float) (-Math.atan2(CAMERA.x, CAMERA.z) * 180.0 / Math.PI);
        BlockPos falkoCell = deepCell(level, DESERT, TempleGear.QUICKSAND.get(), CAMERA);
        BlockPos huskCell = deepCell(level, DESERT, TempleGear.QUICKSAND.get(), CAMERA.scale(-1.0));
        if (falkoCell != null) {
            stage.falkoAt = new Vec3(falkoCell.getX() + 0.5, DESERT.getY() - 1.05, falkoCell.getZ() + 0.5);
            stage.falko = ShowcaseGuest.join(level, "Falko", stage.falkoAt, toCamera + 20.0f, ItemStack.EMPTY, GameType.SURVIVAL);
            stage.falko.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, false, false));
            stage.falko.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            // Brunhild am Rand hinter ihm (von der Kamera aus), ein Seil in der Hand
            Vec3 rim = rimSpot(level, DESERT, TempleGear.QUICKSAND.get(), stage.falkoAt.subtract(CAMERA.scale(2.4)));
            if (rim != null) {
                float yaw = (float) (Math.atan2(stage.falkoAt.z - rim.z, stage.falkoAt.x - rim.x) * 180.0 / Math.PI) - 90.0f;
                stage.brunhild = ShowcaseGuest.join(level, "Brunhild", rim, yaw, new ItemStack(Items.LEAD), GameType.SURVIVAL);
                stage.brunhild.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                stage.brunhild.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
            }
            // (nichts verstellt den Blick: keine Büsche zwischen ihm und der Kamera)
            clearView(level, stage.falkoAt, CAMERA, 6.0);
        }
        if (huskCell != null && (falkoCell == null || huskCell.distSqr(falkoCell) >= 8)) {
            sunk(level, net.minecraft.world.entity.EntityTypes.HUSK, new Vec3(huskCell.getX() + 0.5, DESERT.getY() - 1.6, huskCell.getZ() + 0.5),
                    toCamera - 15.0f);
        }
        BlockPos zombieCell = deepCell(level, SWAMP, TempleGear.QUAGMIRE.get(), CAMERA.scale(0.3));
        if (zombieCell != null) {
            stage.zombieAt = new Vec3(zombieCell.getX() + 0.5, SWAMP.getY() - 1.35, zombieCell.getZ() + 0.5);
            // (es regnet dort: Er brennt nicht)
            sunk(level, net.minecraft.world.entity.EntityTypes.ZOMBIE, stage.zombieAt, toCamera - 10.0f);
            clearView(level, stage.zombieAt, CAMERA, 6.0);
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Treibsand: Wüste {}, Falko {}, Sumpf {}, Zombie {}", dc, stage.falkoAt, stage.swampCenter,
                stage.zombieAt);
        // die Biome: Wüste und Sumpf (für die Farben von Gras, Laub und Wasser)
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        for (Object[] area : new Object[][] {{DESERT, "minecraft:desert"}, {SWAMP, "minecraft:swamp"}}) {
            BlockPos c = (BlockPos) area[0];
            level.getServer().getCommands().performPrefixedCommand(source, String.format(Locale.ROOT, "fillbiome %d %d %d %d %d %d %s",
                    c.getX() - 44, c.getY() - 10, c.getZ() - 40, c.getX() + 44, c.getY() + 24, c.getZ() + 40, area[1]));
        }
        List<CompletableFuture<?>> pending = new ArrayList<>();
        lightOf(level, DESERT, 48, pending);
        lightOf(level, SWAMP, 48, pending);
        CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).thenRun(() -> stage.lit = true);
    }

    private static Feature feature(ServerLevel level, String name) {
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        OverworldFeatures.Entry entry = OverworldFeatures.entries().stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow();
        return features.getOrThrow(entry.featureKey()).value();
    }

    /** Setzt das Feature an diesem Ort (bis zu zwölf Samen, bis es klappt). */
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
        KingdomsAtWar.LOGGER.warn("[Showcase] Treibsand: {} entstand nicht bei {}", feature, at);
    }

    /** Der erste freie Platz über dem Boden in dieser Säule (bis 20 Blöcke über {@code column}); {@code null}: keiner. */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        for (int y = 20; y >= -6; y--) {
            BlockPos pos = new BlockPos(column.getX(), column.getY() + y, column.getZ());
            BlockState below = level.getBlockState(pos.below());
            if ((level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced()) && level.getFluidState(pos).isEmpty()
                    && !below.isAir() && below.getFluidState().isEmpty() && !below.canBeReplaced()) {
                return pos;
            }
        }
        return null;
    }

    /** Die Mitte der Fläche aus {@code sink} um {@code at} (oben auf ihr). */
    private static Vec3 center(ServerLevel level, BlockPos at, Block sink) {
        double sx = 0.0;
        double sz = 0.0;
        int n = 0;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (level.getBlockState(at.offset(dx, -1, dz)).is(sink)) {
                    sx += dx;
                    sz += dz;
                    n++;
                }
            }
        }
        return n == 0 ? Vec3.atBottomCenterOf(at) : new Vec3(at.getX() + 0.5 + sx / n, at.getY(), at.getZ() + 0.5 + sz / n);
    }

    /** Eine Zelle der Fläche, mindestens zwei tief, möglichst weit zur Seite {@code side} (vom Mittelpunkt aus); {@code null}: keine. */
    private static BlockPos deepCell(ServerLevel level, BlockPos at, Block sink, Vec3 side) {
        BlockPos best = null;
        double score = -1e9;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                BlockPos top = at.offset(dx, -1, dz);
                if (!level.getBlockState(top).is(sink) || !level.getBlockState(top.below()).is(sink)) {
                    continue;
                }
                // (ringsum auch Treibsand: Er steckt mitten darin)
                boolean inside = true;
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    inside &= level.getBlockState(top.relative(dir)).is(sink);
                }
                if (!inside) {
                    continue;
                }
                double s = dx * side.x + dz * side.z - 0.05 * (dx * dx + dz * dz);
                if (s > score) {
                    score = s;
                    best = top;
                }
            }
        }
        return best;
    }

    /** Räumt Büsche und Gras zwischen der Stelle und der Kamera ab (und dicht um die Stelle). */
    private static void clearView(ServerLevel level, Vec3 at, Vec3 toward, double reach) {
        for (double s = -1.5; s <= reach; s += 0.5) {
            for (double w = -1.5; w <= 1.5; w += 0.5) {
                Vec3 p = at.add(toward.scale(s)).add(new Vec3(toward.z, 0.0, -toward.x).scale(w));
                for (int dy = 0; dy <= 2; dy++) {
                    BlockPos pos = BlockPos.containing(p.x, Math.floor(at.y) + dy, p.z);
                    BlockState state = level.getBlockState(pos);
                    if (!state.isAir() && state.canBeReplaced() && state.getFluidState().isEmpty()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Ein freier Platz am Rand der Fläche, {@code near} am nächsten (auf festem Boden, nicht im Treibsand). */
    private static Vec3 rimSpot(ServerLevel level, BlockPos at, Block sink, Vec3 near) {
        Vec3 best = null;
        double dist = 1e9;
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                BlockPos ground = at.offset(dx, -1, dz);
                BlockState state = level.getBlockState(ground);
                if (state.is(sink) || state.isAir() || !level.getBlockState(ground.above()).isAir() || !level.getBlockState(ground.above(2)).isAir()) {
                    continue;
                }
                boolean edge = false;
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    edge |= level.getBlockState(ground.relative(dir)).is(sink);
                }
                Vec3 spot = new Vec3(ground.getX() + 0.5, at.getY(), ground.getZ() + 0.5);
                double d = spot.distanceToSqr(near);
                if (edge && d < dist) {
                    dist = d;
                    best = spot;
                }
            }
        }
        return best;
    }

    /** Ein Wesen ohne eigenen Willen, das hier im Treibsand steckt, mit Blick nach {@code yaw}. */
    private static Mob sunk(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, float yaw) {
        Mob mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            return null;
        }
        mob.snapTo(at.x, at.y, at.z, yaw, -10.0f);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        // (beim Erscheinen tauscht die Mod manches Wesen gegen ein eigenes aus: das, was wirklich in der Welt steht)
        Mob placed = level.getEntity(mob.getUUID()) instanceof Mob found ? found : mob;
        placed.snapTo(at.x, at.y, at.z, yaw, -10.0f);
        placed.setYHeadRot(yaw);
        placed.setYBodyRot(yaw);
        placed.setNoAi(true);
        placed.setNoGravity(true);
        placed.setPersistenceRequired();
        placed.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 900, 4, false, false));
        // (mit leeren Händen: nichts ragt aus dem Sand)
        placed.setCanPickUpLoot(false);
        placed.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        placed.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        return placed;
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

    private static void lightOf(ServerLevel level, BlockPos center, int radius, List<CompletableFuture<?>> pending) {
        var light = level.getChunkSource().getLightEngine();
        for (int cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++) {
            for (int cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++) {
                pending.add(light.waitForPendingTasks(cx, cz));
            }
        }
    }
}
