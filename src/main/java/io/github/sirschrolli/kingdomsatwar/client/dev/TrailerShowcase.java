package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonPoser;
import io.github.sirschrolli.kingdomsatwar.client.renderer.DragonRenderer;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonGrapple;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildDragon;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.DragonWilds;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.siege.Blasts;
import io.github.sirschrolli.kingdomsatwar.siege.SiegeWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.siege.WallCollapse;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Die Kulisse für den Trailer (Wunsch vom 1.1.2027): ein Tal zwischen verschneiten Bergen, im Norden eine dunkle Burg, davor das Schlachtfeld. Darin spielen die
 * Aufnahmen: Heere, Kanonen, Reiter und Drachen. Alle Orte sind von der Mitte des Schlachtfelds aus gerechnet (Osten +x, Süden +z), Höhen vom Boden aus.
 */
final class TrailerShowcase {
    private static final int CX = 4000;
    private static final int CZ = 4000;
    /** Die Burg: ihre Mitte, das Tor zeigt nach Süden. */
    private static final int BURG = -98;
    private static final int WEST = -176;
    private static final int OST = 176;
    private static final int NORD = -262;
    private static final int SUED = 128;
    private static final Realm HERR = Realm.EISENMARK;
    private static final Realm FEIND = Realm.DORNFELS;
    private static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static int ground;

    private TrailerShowcase() {}

    // =====================================================================================
    // Das Tal
    // =====================================================================================

    private static double hash(int x, int z, int seed) {
        long h = x * 374761393L + z * 668265263L + seed * 2147483647L;
        h = (h ^ h >>> 13) * 1274126177L;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }

    private static double noise(double x, double z, int seed) {
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        double u = x - ix;
        double v = z - iz;
        u = u * u * (3.0 - 2.0 * u);
        v = v * v * (3.0 - 2.0 * v);
        return Mth.lerp(v, Mth.lerp(u, hash(ix, iz, seed), hash(ix + 1, iz, seed)), Mth.lerp(u, hash(ix, iz + 1, seed), hash(ix + 1, iz + 1, seed)));
    }

    /** Wie hoch der Boden an dieser Stelle über der Ebene liegt. */
    private static int rise(int x, int z) {
        if (Math.abs(x) < 50 && Math.abs(z - BURG) < 50) {
            return 0;
        }
        double u = Math.max(0.0, Math.abs(x) - 70.0 - 9.0 * Math.sin(z / 23.0 + 1.0) - 5.0 * Math.sin(z / 9.0 + Math.signum(x)));
        double v = Math.max(0.0, -z - 156.0 + 9.0 * Math.sin(x / 21.0));
        double w = Math.max(0.0, z - 66.0 + 8.0 * Math.sin(x / 17.0)) * 0.5;
        double far = Math.sqrt(u * u + v * v + w * w);
        double k = Math.min(1.0, far / 88.0);
        double ridge = 1.0 - Math.abs(2.0 * noise(x / 61.0 + 0.4, z / 61.0, 3) - 1.0);
        double rough = 20.0 * (noise(x / 23.0, z / 23.0, 5) - 0.5) + 9.0 * (noise(x / 9.0, z / 9.0, 6) - 0.5) + 4.0 * (noise(x / 4.0, z / 4.0, 7) - 0.5);
        double peak = Math.max(0.0, k * k * (3.0 - 2.0 * k) * (40.0 + 44.0 * ridge + rough)) + Math.min(far, 14.0) * 0.16;
        peak *= 1.0 - 0.72 * Math.clamp((z - 30.0) / 70.0, 0.0, 1.0);
        if (x < 0) {
            double open = Math.clamp((Math.abs(z + 4.0) - 26.0) / 44.0, 0.0, 1.0);
            peak *= 0.14 + 0.86 * open * open * (3.0 - 2.0 * open);
        }
        double flat = Math.clamp((Math.hypot(x, z) - 30.0) / 30.0, 0.35, 1.0);
        return (int) Math.round((1.5 * noise(x / 13.0, z / 13.0, 1) + 0.7 * noise(x / 5.0, z / 5.0, 2)) * flat + peak);
    }

    private static BlockState top(int x, int z, int h, int steep, double spot) {
        double field = Math.hypot(x * 0.8, z);
        boolean road = Math.abs(x - 3.0 * Math.sin(z / 11.0)) < 2.2 && z > BURG + 44 && z < 40;
        double frost = h + 16.0 * (noise(x / 11.0, z / 11.0, 9) - 0.5) + 6.0 * (spot - 0.5);
        if (frost > 46.0 && (steep < 4 || frost > 62.0 && spot < 0.72 || spot < 0.34)) {
            return Blocks.SNOW_BLOCK.defaultBlockState();
        }
        if (steep > 2) {
            return (spot < 0.35 ? Blocks.ANDESITE : spot < 0.5 ? Blocks.TUFF : spot < 0.58 ? Blocks.COBBLED_DEEPSLATE : Blocks.STONE).defaultBlockState();
        }
        if (road) {
            return (spot < 0.6 ? Blocks.DIRT_PATH : spot < 0.8 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState();
        }
        double torn = noise(x / 6.0, z / 6.0, 8) + (field < 34.0 ? 0.16 : field < 52.0 ? 0.0 : -0.3);
        if (torn > 0.62) {
            return (spot < 0.5 ? Blocks.COARSE_DIRT : spot < 0.8 ? Blocks.PACKED_MUD : Blocks.ROOTED_DIRT).defaultBlockState();
        }
        return (spot > 0.94 ? Blocks.PODZOL : Blocks.GRASS_BLOCK).defaultBlockState();
    }

    private static void spruce(ServerLevel level, BlockPos at, int high) {
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int i = high; i >= 2; i--) {
            int r = i == high ? 0 : Math.min(3, 1 + (high - i) % 2 + (high - i) / 4);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + z * z <= r * r + 1 && level.getBlockState(at.offset(x, i, z)).isAir()) {
                        level.setBlock(at.offset(x, i, z), leaves, STILL);
                    }
                }
            }
        }
        for (int i = 0; i < high; i++) {
            level.setBlock(at.above(i), Blocks.SPRUCE_LOG.defaultBlockState(), STILL);
        }
        level.setBlock(at.above(high + 1), leaves, STILL);
    }

    private static void build(ServerLevel level, boolean castle) {
        long started = System.currentTimeMillis();
        for (int cx = (CX + WEST) >> 4; cx <= (CX + OST) >> 4; cx++) {
            for (int cz = (CZ + NORD) >> 4; cz <= (CZ + SUED) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CX, CZ);
        int wide = OST - WEST + 3;
        int deep = SUED - NORD + 3;
        int[][] h = new int[wide][deep];
        for (int i = 0; i < wide; i++) {
            for (int k = 0; k < deep; k++) {
                h[i][k] = rise(WEST - 1 + i, NORD - 1 + k);
            }
        }
        RandomSource random = RandomSource.create(11L);
        List<BlockPos> trees = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 1; i < wide - 1; i++) {
            for (int k = 1; k < deep - 1; k++) {
                int x = WEST - 1 + i;
                int z = NORD - 1 + k;
                int high = h[i][k];
                int least = Math.min(Math.min(h[i - 1][k], h[i + 1][k]), Math.min(h[i][k - 1], h[i][k + 1]));
                int steep = Math.max(Math.abs(h[i + 1][k] - h[i - 1][k]), Math.abs(h[i][k + 1] - h[i][k - 1]));
                double spot = hash(x, z, 21);
                BlockState top = top(x, z, high, steep, spot);
                for (int dy = Math.min(least, high) - 3; dy <= high; dy++) {
                    BlockState state = dy == high ? top : dy > high - 3 && steep < 3 ? Blocks.DIRT.defaultBlockState() : spot < 0.3 ? Blocks.ANDESITE.defaultBlockState()
                            : Blocks.STONE.defaultBlockState();
                    level.setBlock(p.set(CX + x, ground - 1 + dy, CZ + z), state, STILL);
                }
                BlockPos up = new BlockPos(CX + x, ground + high, CZ + z);
                boolean free = Math.abs(x) < 64 && z > -40 && z < 60 || Math.abs(x) < 56 && Math.abs(z - BURG) < 56;
                if (!free && steep < 4 && high < 44 && random.nextInt(high < 3 ? 60 : 24) == 0) {
                    trees.add(up);
                } else if (top.is(Blocks.GRASS_BLOCK) && !(Math.abs(x) < 48 && Math.abs(z - BURG) < 48)) {
                    int plant = random.nextInt(100);
                    if (plant < 16) {
                        level.setBlock(up, (plant < 12 ? Blocks.SHORT_GRASS : Blocks.FERN).defaultBlockState(), STILL);
                    }
                }
            }
        }
        for (BlockPos at : trees) {
            spruce(level, at, 7 + random.nextInt(7));
        }
        var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
        for (int x = WEST; x < OST; x += 32) {
            for (int z = NORD; z < SUED; z += 32) {
                for (int y = ground - 8; y < ground + 120; y += 32) {
                    level.getServer().getCommands().performPrefixedCommand(source, "fillbiome " + (CX + x) + " " + y + " " + (CZ + z) + " " + (CX + x + 31) + " " + (y + 31)
                            + " " + (CZ + z + 31) + " minecraft:taiga");
                }
            }
        }
        if (castle) {
            BlockPos center = new BlockPos(CX, ground - 1, CZ + BURG);
            RealmCastlePiece piece = new RealmCastlePiece(HERR, center, Rotation.NONE, 77L + HERR.ordinal());
            BoundingBox box = piece.getBoundingBox();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    BoundingBox part = new BoundingBox(cx << 4, level.getMinY(), cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(1), part, new ChunkPos(cx, cz), center);
                }
            }
            WallCollapse.devCastle(HERR, new BoundingBox(CX - 46, ground - 12, CZ + BURG - 46, CX + 46, ground + 60, CZ + BURG + 46));
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Trailer: Tal auf {} in {} ms, {} Bäume", ground, System.currentTimeMillis() - started, trees.size());
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void later(Consumer<ServerLevel> job) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> job.accept(server.overworld()));
    }

    private static Vec3 at(double x, double y, double z) {
        return new Vec3(CX + x, ground + y, CZ + z);
    }

    /** Die Kamera steht für dieses eine Bild genau hier. */
    private static void look(Vec3 eye, Vec3 target) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        player.setDeltaMovement(Vec3.ZERO);
        player.snapTo(eye.x, eye.y - player.getEyeHeight(), eye.z, yaw, pitch);
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static Step stand(double ex, double ey, double ez, double tx, double ty, double tz) {
        return Step.once(minecraft -> {
            look(at(ex, ey, ez), at(tx, ty, tz));
            LocalPlayer player = minecraft.player;
            player.connection.sendCommand(String.format(java.util.Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f %.1f", player.getX(), player.getY(), player.getZ(), player.getYRot(),
                    player.getXRot()));
        });
    }

    /** Eine Fahrt durch mehrere Punkte: je Zeile Tick, dann beliebig viele Werte; weich, ohne Ecken. */
    private static double[] ride(double tick, double[][] keys) {
        int i = 0;
        while (i < keys.length - 2 && tick > keys[i + 1][0]) {
            i++;
        }
        double[] p0 = keys[Math.max(0, i - 1)];
        double[] p1 = keys[i];
        double[] p2 = keys[i + 1];
        double[] p3 = keys[Math.min(keys.length - 1, i + 2)];
        double span = p2[0] - p1[0];
        double t = Math.clamp((tick - p1[0]) / span, 0.0, 1.0);
        double[] out = new double[p1.length - 1];
        for (int k = 0; k < out.length; k++) {
            double m1 = i == 0 ? (p2[k + 1] - p1[k + 1]) / span : (p2[k + 1] - p0[k + 1]) / (p2[0] - p0[0]);
            double m2 = i == keys.length - 2 ? (p2[k + 1] - p1[k + 1]) / span : (p3[k + 1] - p1[k + 1]) / (p3[0] - p1[0]);
            double tt = t * t;
            double ttt = tt * t;
            out[k] = (2 * ttt - 3 * tt + 1) * p1[k + 1] + (ttt - 2 * tt + t) * m1 * span + (-2 * ttt + 3 * tt) * p2[k + 1] + (ttt - tt) * m2 * span;
        }
        return out;
    }

    /** {@code parts}: so viele Bilder je Tick (für Zeitlupen). {@code path}: Auge und Ziel, von der Mitte aus; die Kamera steht schon vorher am Anfang der Fahrt. */
    private static void film(Deque<Step> steps, String name, int fov, int ticks, int parts, IntConsumer before, DoubleFunction<Vec3[]> path) {
        film(steps, name, fov, ticks, parts, 0, ticks, before, path);
    }

    /** Wie oben; gebraucht wird nur das Stück von Tick {@code from} bis {@code to}, davor und danach genügt ein Bild je Tick. */
    private static void film(Deque<Step> steps, String name, int fov, int ticks, int parts, int from, int to, IntConsumer before, DoubleFunction<Vec3[]> path) {
        int pictures = Integer.getInteger("kingdomsatwar.teile", parts);
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(fov)));
        steps.add(Step.record("film_" + name, ticks, before, f -> f >= from && f < to ? pictures : 1, t -> {
            for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) {
                if (e instanceof LivingEntity living && living.deathTime <= 0) {
                    living.hurtTime = 0;                                                     // (kein rotes Aufleuchten bei jedem Treffer)
                }
            }
            if (Boolean.getBoolean("kingdomsatwar.messen") && t < 30.0) {
                Entity one = null;
                for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) {
                    if (e instanceof DragonEntity || e instanceof RealmWarriorEntity) {
                        one = e;
                        break;
                    }
                }
                KingdomsAtWar.LOGGER.info("[Showcase] Teil {}: zwischen {}, Uhr {} / {}, Ort {} → {}, Bilder {}", String.format(java.util.Locale.ROOT, "%.3f", t), ShowcaseRunner.between,
                        Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true),
                        one == null ? "?" : one.xo + "/" + one.zo, one == null ? "?" : one.getX() + "/" + one.getZ(), one == null ? 0 : one.tickCount);
            }
            Vec3[] now = path.apply(Math.max(0.0, t));
            look(now[0], now[1]);
        }));
    }

    /** Die Kamera wartet dort, wo die Fahrt beginnt, bis alles ringsum geladen ist. */
    private static void ready(Deque<Step> steps, int ticks, double ex, double ey, double ez, double tx, double ty, double tz) {
        steps.add(stand(ex, ey, ez, tx, ty, tz));
        steps.add(Step.waitTicks(30));
        steps.add(Step.waitForChunks(4000));
        steps.add(Step.waitTicks(ticks));
    }

    private static float partial() {
        return Float.isNaN(ShowcaseRunner.between) ? 1.0f : ShowcaseRunner.between;
    }

    private static @Nullable DragonEntity shown(@Nullable DragonEntity d) {
        return d != null && Minecraft.getInstance().level.getEntity(d.getId()) instanceof DragonEntity here ? here : null;
    }

    /** Wo dieser Drache in diesem Bild ist, in der Welt. */
    private static Vec3 spot(@Nullable DragonEntity d) {
        DragonEntity here = shown(d);
        return here == null ? d == null ? at(0.0, 2.0, 0.0) : d.position() : here.getPosition(partial());
    }

    /** Ein Punkt an einem seiner Knochen, in der Welt ({@code x} links, {@code y} unten, {@code z} hinten, in Bildpunkten). */
    private static Vec3 bone(DragonEntity d, String name, double x, double y, double z) {
        DragonEntity here = shown(d);
        if (here == null || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(here) instanceof DragonRenderer renderer)) {
            return spot(d).add(0.0, 2.0, 0.0);
        }
        float partial = partial();
        Vector3f p = renderer.pose(here, partial).point(name, (float) x, (float) y, (float) z, new Vector3f());
        p.mul(here.getScale()).rotateY(-Mth.rotLerp(partial, here.yBodyRotO, here.yBodyRot) * Mth.DEG_TO_RAD);
        return here.getPosition(partial).add(p.x, p.y, p.z);
    }

    private static Vec3[] view(double[] v) {
        return new Vec3[] {at(v[0], v[1], v[2]), at(v[3], v[4], v[5])};
    }

    private static RealmWarriorEntity man(ServerLevel level, WarriorRole role, Realm realm, double x, double z, float yaw) {
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.COMMAND);
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(CX + x), (int) Math.floor(CZ + z));
        man.setRealm(realm);
        man.snapTo(CX + x, y, CZ + z, yaw, 0.0f);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.EVENT, null);
        man.setRealm(realm);
        place(level, man, new Vec3(CX + x, y, CZ + z), yaw);
        if (man.getVehicle() instanceof Mob horse) {
            horse.snapTo(CX + x, y, CZ + z, yaw, 0.0f);
            horse.setYBodyRot(yaw);
            horse.setYHeadRot(yaw);
        }
        return man;
    }

    private static void place(ServerLevel level, Mob mob, Vec3 at, float yaw) {
        mob.setPersistenceRequired();
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        level.addFreshEntity(mob);
    }

    private static AABB field() {
        return new AABB(CX + WEST, ground - 10, CZ - 60, CX + OST, ground + 120, CZ + SUED);
    }

    private static void fight(ServerLevel level) {
        List<RealmWarriorEntity> all = level.getEntitiesOfClass(RealmWarriorEntity.class, field());
        for (RealmWarriorEntity man : all) {
            all.stream().filter(other -> other.realm() != man.realm()).min(Comparator.comparingDouble(man::distanceToSqr)).ifPresent(man::setTarget);
        }
    }

    private static void clear(ServerLevel level) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, field(), e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
            e.discard();
        }
    }

    private static void bolt(ServerLevel level, double x, double y, double z) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        bolt.setVisualOnly(true);
        bolt.snapTo(CX + x, ground + y, CZ + z, 0.0f, 0.0f);
        level.addFreshEntity(bolt);
    }

    private static void bolt(ServerLevel level, double x, double z) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        bolt.setVisualOnly(true);
        bolt.snapTo(CX + x, ground + rise((int) x, (int) z), CZ + z, 0.0f, 0.0f);
        level.addFreshEntity(bolt);
    }

    private static DragonEntity dragon(ServerLevel level, DragonBreed breed, DragonStage age, Vec3 at, float yaw, boolean flies) {
        DragonEntity d = ModEntities.dragonType(breed).create(level, EntitySpawnReason.COMMAND);
        d.applyStage(age, false);
        d.setHealth(d.getMaxHealth());
        d.removeAllGoals(goal -> true);
        place(level, d, at, yaw);
        d.setFlying(flies);
        d.setNoAi(true);
        return d;
    }

    /** Setzt den Drachen für diesen Tick auf seinen Weg ({@code way}: Tick, x, y, z). */
    private static void fly(DragonEntity d, double[][] way, double t, float turn) {
        double[] now = ride(t, way);
        double[] next = ride(t + 1.0, way);
        double[] last = ride(t - 1.0, way);
        float yaw = (float) (-Math.atan2(next[0] - last[0], next[2] - last[2]) * Mth.RAD_TO_DEG);
        float turned = Mth.approachDegrees(d.getYRot(), yaw, turn);
        d.setYRot(turned);
        d.setYBodyRot(turned);
        d.setYHeadRot(turned);
        d.setPos(CX + now[0], ground + now[1], CZ + now[2]);
        for (Entity e : d.getPassengers()) {
            e.setYRot(turned);
            e.setYHeadRot(turned);
            e.setYBodyRot(turned);
            d.positionRider(e);
        }
    }

    // =====================================================================================
    // Der Ablauf
    // =====================================================================================

    /** {@code trailer_…}: Jede Szene baut dasselbe Tal und darin ihr eigenes Spiel. */
    static void scene(Deque<Step> steps, String which) {
        boolean storm = which.equals("trailer_burg");
        boolean cave = which.equals("trailer_hort");
        String time = System.getProperty("kingdomsatwar.zeit", storm ? "12900" : cave ? "18000" : which.equals("trailer_ende") ? "13150" : "12880");
        String weather = System.getProperty("kingdomsatwar.wetter", storm ? "thunder" : "clear");
        boolean[] ready = {false};
        int z0 = cave ? CZ + HORT : CZ;
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(cave ? 6 : 16);
            minecraft.options.gamma().set(storm || cave ? 1.0 : 0.85);
            minecraft.options.fov().set(50);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule spawn_wardens false", "difficulty normal", "gamerule advance_time false",
                "gamerule advance_weather false", "gamerule show_death_messages false", "weather " + weather, "time set " + time, "gamemode spectator",
                "tp @s " + CX + " " + (cave ? 30 : 130) + " " + z0}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.waitTicks(40));
        steps.add(Step.server(level -> {
            if (cave) {
                hollow(level);
            } else {
                build(level, true);
            }
            ready[0] = true;
        }));
        steps.add(Step.until(() -> ready[0], 9000));
        steps.add(Step.waitTicks(30));
        switch (which) {
            case "trailer_licht" -> light(steps);
            case "trailer_burg" -> storm(steps);
            case "trailer_hort" -> hoard(steps);
            case "trailer_feuer" -> flames(steps);
            case "trailer_angriff" -> charge(steps);
            case "trailer_kanone" -> cannons(steps);
            case "trailer_luft" -> air(steps);
            case "trailer_zwei" -> pair(steps);
            case "trailer_reiter" -> riders(steps);
            default -> finale(steps);
        }
    }

    private static void lamp(ServerLevel level, double x, double y, double z, int strength) {
        BlockPos pos = BlockPos.containing(CX + x, ground + y, CZ + z);
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, strength), Block.UPDATE_ALL);
        }
    }

    /** Ein Krieger, der viel aushält (damit die Kämpfe im Hintergrund nicht gleich vorbei sind). */
    private static RealmWarriorEntity tough(ServerLevel level, WarriorRole role, Realm realm, double x, double z, float yaw) {
        RealmWarriorEntity man = man(level, role, realm, x, z, yaw);
        man.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600.0);
        man.setHealth(600.0f);
        return man;
    }

    private static final List<WarriorRole> SWORDS = List.of(WarriorRole.KNIGHT, WarriorRole.FOOTMAN, WarriorRole.GREATSWORD, WarriorRole.HALBERDIER, WarriorRole.GUARD,
            WarriorRole.BERSERKER, WarriorRole.FOOTMAN, WarriorRole.KNIGHT);

    /** Paare, die schon miteinander fechten, im Kreis um {@code x}/{@code z}; die Mitte bleibt frei. */
    private static void melee(ServerLevel level, int pairs, double x, double z, double near, double far, long seed) {
        RandomSource random = RandomSource.create(seed);
        for (int i = 0; i < pairs; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = Math.sqrt(near * near + random.nextDouble() * (far * far - near * near));
            double px = x + Math.cos(a) * r;
            double pz = z + Math.sin(a) * r;
            double turn = random.nextDouble() * Mth.TWO_PI;
            double dx = Math.cos(turn) * 1.3;
            double dz = Math.sin(turn) * 1.3;
            float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
            RealmWarriorEntity a1 = tough(level, SWORDS.get(random.nextInt(SWORDS.size())), HERR, px + dx, pz + dz, yaw);
            RealmWarriorEntity b1 = tough(level, SWORDS.get(random.nextInt(SWORDS.size())), FEIND, px - dx, pz - dz, yaw + 180.0f);
            a1.setTarget(b1);
            b1.setTarget(a1);
        }
    }

    /** Feuer am Boden: Die oberste Lage wird an {@code count} Stellen zu brennendem Gestein. */
    private static void fires(ServerLevel level, int count, double x0, double x1, double z0, double z1, int least, long seed) {
        RandomSource random = RandomSource.create(seed);
        int done = 0;
        for (int i = 0; i < count * 30 && done < count; i++) {
            int x = (int) Math.floor(CX + Mth.lerp(random.nextDouble(), x0, x1));
            int z = (int) Math.floor(CZ + Mth.lerp(random.nextDouble(), z0, z1));
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y - ground < least) {
                continue;
            }
            done++;
            level.setBlock(new BlockPos(x, y - 1, z), Blocks.NETHERRACK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(x, y, z), Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Hohe Rauchsäulen (ein Lagerfeuer auf Stroh, im Boden versteckt). */
    private static void smoke(ServerLevel level, double... spots) {
        for (int i = 0; i + 1 < spots.length; i += 2) {
            int x = (int) Math.floor(CX + spots[i]);
            int z = (int) Math.floor(CZ + spots[i + 1]);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            level.setBlock(new BlockPos(x, y - 2, z), Blocks.HAY_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(new BlockPos(x, y - 1, z), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true), Block.UPDATE_ALL);
        }
    }

    /** Die Burg brennt: Feuer auf Mauern und Dächern, Rauch darüber. */
    private static void ablaze(ServerLevel level, int count) {
        fires(level, count, -36.0, 36.0, BURG - 36.0, BURG + 36.0, 9, 5L);
        fires(level, count / 3, -30.0, 30.0, BURG - 30.0, BURG + 34.0, 0, 6L);
        smoke(level, -28.0, BURG + 28.0, 12.0, BURG + 30.0, 27.0, BURG - 4.0, -8.0, BURG - 12.0);
    }

    // =====================================================================================
    // 1. Die Burg im Sturm, davor das Heer
    // =====================================================================================

    private static void storm(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            for (int r = 0; r < 6; r++) {
                for (int c = 0; c < 15; c++) {
                    WarriorRole role = r == 0 ? c == 7 ? WarriorRole.CAPTAIN : c % 5 == 2 ? WarriorRole.BANNERMAN : c % 2 == 0 ? WarriorRole.KNIGHT : WarriorRole.GUARD
                            : r == 1 ? WarriorRole.FOOTMAN : r == 2 ? c % 2 == 0 ? WarriorRole.GREATSWORD : WarriorRole.HALBERDIER
                            : r == 4 && c % 5 == 2 ? WarriorRole.BANNERMAN : WarriorRole.PIKEMAN;
                    man(level, role, FEIND, (c - 7) * 1.55 + (r % 2) * 0.5, 2.0 + r * 1.9, 180.0f).setNoAi(true);
                }
            }
            for (int x = -12; x <= 12; x += 4) {
                lamp(level, x, 4.0, -2.0, 9);
            }
            // (Fackelschein an der Burg, damit man sie im Regen sieht)
            for (int x = -25; x <= 25; x += 5) {
                lamp(level, x, 5.0 + Math.abs(x) % 3, BURG + 41.0, 11);
                lamp(level, x, 19.0, BURG + 38.0, 9);
            }
        }));
        if (Step.wanted("film_burg")) {
            steps.add(Step.once(minecraft -> {
                // (keine Nebelschwaden dicht vor der Kamera)
                minecraft.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL);
                io.github.sirschrolli.kingdomsatwar.config.ModClientConfig.BIOME_AMBIENCE.set(false);
            }));
            ready(steps, 60, -3.4, 2.45, 16.0, 0.0, 27.0, BURG);
            film(steps, "burg", 47, 34, 6, f -> {
                if (f == 1 || f == 3 || f == 27) {
                    // dicht vor der Burg: einer links, einer rechts, der dritte mitten auf den Turm
                    later(level -> bolt(level, f == 1 ? -18.0 : f == 3 ? 27.0 : 12.0, 0.0, f == 1 ? -52.0 : f == 3 ? -56.0 : -48.0));
                }
            }, t -> {
                double u = t / 66.0;
                return new Vec3[] {at(-3.4 + u * 1.2, 2.45 + u * 0.3, 16.0 - u * 4.6), at(0.0, 27.0, BURG)};
            });
        }
        if (Step.wanted("film_reihe")) {
            ready(steps, 40, -6.0, 1.9, -0.9, -3.6, 1.75, 2.2);
            film(steps, "reihe", 40, 20, 9, f -> {
                if (f == 1 || f == 24) {
                    later(level -> bolt(level, 26.0, 52.0));
                }
            }, t -> {
                double x = -6.0 + t * 0.15;
                return new Vec3[] {at(x, 1.95, -0.9), at(x + 2.3, 1.72, 2.2)};
            });
        }
    }

    // =====================================================================================
    // 2. Der Hort: Er schläft, dann geht das Auge auf
    // =====================================================================================

    private static final int HORT = 700;

    private static double mound(double x, double z) {
        double far = Math.hypot(x, z);
        double flat = Math.clamp((far - 6.0) / 11.0, 0.0, 1.0);
        return 2.6 * (1.0 - flat * flat * (3.0 - 2.0 * flat)) + (far < 6.0 ? 0.0 : 1.1 * (noise(x / 3.1, z / 3.1, 31) - 0.35));
    }

    /** Eine Höhle voller Gold, oben ein Spalt, durch den die Nacht scheint. */
    private static void hollow(ServerLevel level) {
        for (int cx = (CX - 48) >> 4; cx <= (CX + 48) >> 4; cx++) {
            for (int cz = (CZ + HORT - 48) >> 4; cz <= (CZ + HORT + 48) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CX, CZ + HORT);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -34; x <= 34; x++) {
            for (int z = -34; z <= 34; z++) {
                double high = mound(x, z);
                for (int y = -3; y <= 25; y++) {
                    double wall = Math.sqrt(x * x / (26.0 * 26.0) + y * y / (17.0 * 17.0) + z * z / (26.0 * 26.0)) + 0.22 * (noise(x / 5.0 + y / 7.0, z / 5.0 - y / 6.0, 33) - 0.5);
                    boolean gap = Math.hypot(x - 7.0, z + 6.0) < 3.4 && y > 8;
                    double spot = hash(x * 31 + y, z, 34);
                    BlockState state;
                    if (y < 0) {
                        state = (spot < 0.5 ? Blocks.DEEPSLATE : spot < 0.8 ? Blocks.TUFF : Blocks.BLACKSTONE).defaultBlockState();
                    } else if (wall > 1.0) {
                        state = wall > 1.32 && y > 14 || gap ? Blocks.AIR.defaultBlockState()
                                : (spot < 0.55 ? Blocks.DEEPSLATE : spot < 0.8 ? Blocks.TUFF : spot < 0.95 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT).defaultBlockState();
                    } else if (y + 1 <= high) {
                        state = spot < 0.25 ? Blocks.GOLD_BLOCK.defaultBlockState() : DragonWilds.COIN_PILE.get().defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8);
                    } else if (y < high) {
                        state = DragonWilds.COIN_PILE.get().defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.clamp((int) Math.round((high - y) * 8.0), 1, 8));
                    } else {
                        state = Blocks.AIR.defaultBlockState();
                    }
                    level.setBlock(p.set(CX + x, ground + y, CZ + HORT + z), state, STILL);
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Trailer: Höhle auf {}", ground);
    }

    private static void hoard(Deque<Step> steps) {
        DragonEntity[] who = {null};
        steps.add(Step.server(level -> {
            DragonEntity d = WildDragon.create(level, DragonBreed.FIRE, DragonStage.ELDER, java.util.UUID.fromString("5b0e4a52-90cf-4a3b-8d6a-0c1f5b7e21aa"), 1.0f);
            place(level, d, at(0.0, 2.6, HORT), 30.0f);
            d.wild().lieDown();
            d.setNoAi(true);
            who[0] = d;
        }));
        steps.add(stand(9.0, 6.0, HORT + 12.0, 0.0, 3.0, HORT));
        steps.add(Step.waitTicks(80));
        steps.add(Step.waitForChunks(2000));
        // die Lichter richten sich nach dem Kopf
        Vec3[] eye = {null};
        int side = Integer.getInteger("kingdomsatwar.seite", -1);
        steps.add(Step.once(minecraft -> {
            eye[0] = bone(who[0], "augen", 0.0, 0.0, 0.0).subtract(CX, ground, CZ);
            Vec3 out = outward(who[0], side);
            Vec3 ahead = ahead(who[0]);
            KingdomsAtWar.LOGGER.info("[Showcase] Trailer: Auge bei {}, nach außen {}, nach vorn {}", eye[0], out, ahead);
            Vec3 key = eye[0].add(out.scale(4.5)).add(ahead.scale(3.0));
            Vec3 rim = eye[0].add(out.scale(-3.0)).add(ahead.scale(-1.0));
            later(level -> {
                lamp(level, key.x, key.y + 2.0, key.z, Integer.getInteger("kingdomsatwar.lampe", 7));
                lamp(level, rim.x, rim.y + 4.0, rim.z, 7);
                lamp(level, 0.0, 5.0, HORT, 7);
                lamp(level, -13.0, 5.0, HORT - 12.0, 11);
                lamp(level, 14.0, 5.0, HORT - 9.0, 9);
                lamp(level, 6.0, 5.0, HORT + 15.0, 8);
            });
        }));
        steps.add(Step.waitTicks(30));
        if (Step.wanted("film_hort")) {
            steps.add(Step.once(minecraft -> DragonPoser.devLids = Float.NaN));
            film(steps, "hort", 42, 76, 5, f -> { }, t -> {
                // heran, dann ganz still; bei 44 geht das Lid auf
                float open = (float) Math.clamp((t - 44.0) / 5.0, 0.0, 1.0);
                float half = (float) (0.16 * Math.exp(-Math.pow((t - 51.5) / 1.6, 2.0)));
                DragonPoser.devLids = t < 44.0 ? Float.NaN : Math.max(0.05f, open * open * (3.0f - 2.0f * open) - half);
                double u = Math.clamp(t / 42.0, 0.0, 1.0);
                double run = u * u * (3.0 - 2.0 * u);
                double far = 10.5 * Math.pow(0.100, run) - Math.max(0.0, t - 42.0) * 0.004;
                Vec3 e = bone(who[0], "augen", side * 7.0, 0.0, 0.0);
                Vec3 out = outward(who[0], side);
                Vec3 front = ahead(who[0]);
                // von oben über den eingerollten Leib herab, am Ende dicht neben dem Auge
                Vec3 high = new Vec3(0.0, 0.92, 0.0).add(front.scale(0.45));
                Vec3 near = out.add(front.scale(0.42)).add(0.0, 0.10, 0.0);
                Vec3 dir = high.lerp(near, Math.clamp(run * 1.15, 0.0, 1.0)).normalize();
                return new Vec3[] {e.add(dir.scale(far)), e.add(front.scale((1.0 - run) * -2.4))};
            });
            steps.add(Step.once(minecraft -> DragonPoser.devLids = Float.NaN));
        }
    }

    /** Aus dem Kopf heraus zur Seite (1: seine linke, −1: seine rechte). */
    private static Vec3 outward(DragonEntity d, int side) {
        return bone(d, "kopf", side * 16.0, 0.0, 0.0).subtract(bone(d, "kopf", 0.0, 0.0, 0.0)).normalize();
    }

    private static Vec3 ahead(DragonEntity d) {
        return bone(d, "kopf", 0.0, 0.0, -16.0).subtract(bone(d, "kopf", 0.0, 0.0, 0.0)).normalize();
    }

    // =====================================================================================
    // 3. Feuer mitten ins Bild, und sein Gebrüll
    // =====================================================================================

    private static void flames(Deque<Step> steps) {
        DragonEntity[] who = {null};
        steps.add(Step.server(level -> {
            ablaze(level, 90);
            fires(level, 16, -34.0, 34.0, -40.0, -6.0, 0, 9L);
            who[0] = dragon(level, DragonBreed.FIRE, DragonStage.ELDER, at(0.0, rise(0, -16), -16.0), 0.0f, false);
        }));
        ready(steps, 120, 1.2, 2.8, 7.0, 0.0, 4.6, -8.0);
        if (Step.wanted("film_feuer")) {
            film(steps, "feuer", 43, 30, 9, 6, 24, f -> {
                if (f == 1) {
                    later(level -> who[0].startBreath(at(1.0, 3.2, 7.0).subtract(who[0].headPosition()).normalize()));
                }
            }, t -> new Vec3[] {at(1.2 - t * 0.01, 2.8, 7.6 - Math.min(t, 10.0) * 0.14), at(0.0, 4.7, -8.0)});
            steps.add(Step.waitTicks(110));
        }
        if (Step.wanted("film_bruellen")) {
            film(steps, "bruellen", 48, 46, 8, 7, 30, f -> {
                if (f == 2) {
                    later(level -> who[0].roar());
                }
            }, t -> {
                Vec3 head = bone(who[0], "kopf", 0.0, 0.0, 0.0);
                double far = 7.2 - 2.4 * Math.min(1.0, t / 40.0);
                return new Vec3[] {at(1.9, 2.2, 0.0).lerp(head.add(2.3 - t * 0.03, -2.4, far), 0.8), head.add(0.0, -0.1, 0.6)};
            });
        }
    }

    // =====================================================================================
    // 4. Sturm, Aufprall, Klingen, der Herrscher, und der Drache landet vor ihm
    // =====================================================================================

    private static void charge(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            ablaze(level, 70);
            fires(level, 14, -46.0, 46.0, -44.0, 30.0, 0, 9L);
        }));
        ready(steps, 100, 1.5, 1.0, -4.0, 0.0, 2.2, -24.0);
        if (Step.wanted("film_sturm")) {
            steps.add(Step.server(level -> {
                clear(level);
                for (int r = 0; r < 4; r++) {
                    for (int c = 0; c < 13; c++) {
                        WarriorRole role = r == 0 ? c % 6 == 3 ? WarriorRole.BANNERMAN : c % 2 == 0 ? WarriorRole.KNIGHT : WarriorRole.BERSERKER : SWORDS.get((c * 3 + r) % SWORDS.size());
                        RealmWarriorEntity man = man(level, role, HERR, (c - 6) * 1.5 + 0.4 * Math.sin(c * 7.0 + r), -31.0 - r * 2.1 - 0.8 * Math.sin(c * 3.0 + r * 5.0), 0.0f);
                        man.removeAllGoals(goal -> true);
                        man.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.44);
                        man.setAggressive(true);
                    }
                }
            }));
            steps.add(Step.waitTicks(6));
            for (int i = 0; i < 5; i++) {
                steps.add(Step.server(TrailerShowcase::onward));
                steps.add(Step.waitTicks(7));
            }
            film(steps, "sturm", 50, 26, 10, 1, 24, f -> {
                if (f % 7 == 0) {
                    later(TrailerShowcase::onward);
                }
            }, t -> new Vec3[] {at(0.75, 1.05 + 0.006 * t, -4.0 + t * 0.10), at(0.3, 2.0, -22.0)});
        }
        if (Step.wanted("film_prall")) {
            steps.add(Step.server(level -> {
                clear(level);
                for (int side = -1; side <= 1; side += 2) {
                    for (int r = 0; r < 3; r++) {
                        for (int c = 0; c < 9; c++) {
                            WarriorRole role = r == 2 && c % 4 == 2 ? WarriorRole.BANNERMAN : SWORDS.get((c + r * 2 + (side > 0 ? 3 : 0)) % SWORDS.size());
                            tough(level, role, side < 0 ? HERR : FEIND, 5.0 - c * 1.6, side * (8.5 + r * 1.9), side < 0 ? 0.0f : 180.0f)
                                    .getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.42);
                        }
                    }
                }
                fight(level);
                douse(level, 10.0, 0.0, 9.0);
            }));
            steps.add(Step.waitTicks(4));
            film(steps, "prall", 46, 36, 8, 9, 31, f -> { }, t -> {
                double u = t / 36.0;
                return new Vec3[] {at(10.6 - u * 1.2, 1.35 + u * 0.3, 1.2 - u * 1.2), at(-2.0, 1.9, 0.0)};
            });
        }
        for (int i = 0; i < 3; i++) {
            if (!Step.wanted("film_klinge" + i)) {
                continue;
            }
            int k = i;
            steps.add(Step.server(level -> {
                clear(level);
                WarriorRole[][] who = {{WarriorRole.KNIGHT, WarriorRole.GREATSWORD}, {WarriorRole.BERSERKER, WarriorRole.GUARD}, {WarriorRole.GUARD, WarriorRole.HALBERDIER}};
                RealmWarriorEntity a = tough(level, who[k][0], HERR, -1.5, 0.0, -90.0f);
                RealmWarriorEntity b = tough(level, who[k][1], FEIND, 1.5, 0.0, 90.0f);
                a.setTarget(b);
                b.setTarget(a);
                melee(level, 16, 0.0, -12.0, 5.0, 15.0, 40L + k);
            }));
            steps.add(Step.waitTicks(20));
            double[] angle = {62.0, 118.0, 84.0};
            film(steps, "klinge" + k, 42, 56, 5, f -> later(level -> level.getEntitiesOfClass(RealmWarriorEntity.class, field()).forEach(man -> man.setHealth(man.getMaxHealth()))), t -> {
                double a = Math.toRadians(angle[k] + (t - 28.0) * 0.5);
                return new Vec3[] {at(Math.cos(a) * 3.9, 1.35, Math.sin(a) * 3.9), at(0.0, 1.5, 0.0)};
            });
        }
        if (Step.wanted("film_herr")) {
            steps.add(Step.server(level -> {
                clear(level);
                RealmLordEntity lord = lord(level, 0.0, 0.0, 0.0f);
                lord.setNoAi(true);
                lord.setAggressive(true);
                lamp(level, 2.0, 3.0, 4.0, 11);
            }));
            steps.add(Step.waitTicks(30));
            film(steps, "herr", 36, 16, 12, f -> { }, t -> new Vec3[] {at(0.75, 1.5, 3.9 - t * 0.028), at(-0.05, 1.86, 0.0)});
        }
        if (Step.wanted("film_landen")) {
            DragonEntity[] who = {null};
            steps.add(Step.server(level -> {
                clear(level);
                RealmLordEntity lord = lord(level, -0.9, 3.6, 180.0f);
                lord.setNoAi(true);
                lord.setAggressive(true);
                who[0] = dragon(level, DragonBreed.FIRE, DragonStage.ELDER, at(-3.0, 26.0, -26.0), 0.0f, true);
            }));
            steps.add(Step.waitTicks(20));
            double[][] way = {{0, -2.0, 24.0, -21.0}, {8, -0.4, 10.0, -11.5}, {13, 0.6, 3.0, -7.0}, {17, 0.7, rise(0, -6), -6.0}, {80, 0.7, rise(0, -6), -6.0}};
            film(steps, "landen", 60, 42, 8, 9, 38, f -> later(level -> {
                DragonEntity d = who[0];
                fly(d, way, f, 20.0f);
                if (f >= 12) {
                    d.setYRot(0.0f);
                    d.setYBodyRot(0.0f);
                    d.setYHeadRot(0.0f);
                }
                if (f == 13) {
                    d.setFlying(false);
                }
                if (f == 16) {
                    Blasts.rubble(level, at(0.7, 0.6, -4.0), new Vec3(4.5, 0.5, 4.5), 1.2f, Blocks.DIRT.defaultBlockState());
                }
                if (f == 20) {
                    d.roar();
                }
            }), t -> new Vec3[] {at(1.5 - t * 0.008, 1.15, 7.6 - t * 0.02), at(0.0, 4.9, -5.0)});
        }
    }

    /** Die Heranstürmenden laufen weiter nach Süden. */
    private static void onward(ServerLevel level) {
        for (RealmWarriorEntity man : level.getEntitiesOfClass(RealmWarriorEntity.class, field())) {
            man.setAggressive(true);
            man.getNavigation().moveTo(man.getX(), man.getY(), CZ + 30.0, 1.0);
        }
    }

    private static RealmLordEntity lord(ServerLevel level, double x, double z, float yaw) {
        RealmLordEntity lord = (RealmLordEntity) ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get().create(level, EntitySpawnReason.COMMAND);
        lord.setRealm(HERR);
        place(level, lord, at(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(CX + x), (int) Math.floor(CZ + z)) - ground, z), yaw);
        return lord;
    }

    // =====================================================================================
    // 5. Kanonen, die Mauer stürzt
    // =====================================================================================

    private static void shoot(ServerLevel level, int id, Vec3 goal, boolean fire) {
        if (level.getEntity(id) instanceof SiegeWeaponEntity cannon) {
            cannon.devPose(1000);
            cannon.turnToward((float) Math.toDegrees(Math.atan2(-(goal.x - cannon.getX()), goal.z - cannon.getZ())), 180.0f);
            cannon.aimAt(goal);
            if (fire) {
                cannon.fire(level, null);
            }
        }
    }

    /** Löscht das Feuer dicht vor der Kamera. */
    private static void douse(ServerLevel level, double x, double z, double r) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at(x - r, -3.0, z - r)), BlockPos.containing(at(x + r, 5.0, z + r)))) {
            if (level.getBlockState(pos).is(Blocks.FIRE)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), STILL);
                level.setBlock(pos.below(), Blocks.COARSE_DIRT.defaultBlockState(), STILL);
            }
        }
    }

    /** Kein hohes Gras vor der Kamera. */
    private static void mow(ServerLevel level, double x0, double x1, double z0, double z1) {
        for (int x = (int) x0; x <= x1; x++) {
            for (int z = (int) z0; z <= z1; z++) {
                BlockPos pos = new BlockPos(CX + x, level.getHeight(Heightmap.Types.WORLD_SURFACE, CX + x, CZ + z) - 1, CZ + z);
                if (level.getBlockState(pos).is(Blocks.SHORT_GRASS) || level.getBlockState(pos).is(Blocks.FERN)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), STILL);
                }
            }
        }
    }

    private static void gunner(ServerLevel level, SiegeWeaponEntity cannon) {
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.ENGINEER).get().create(level, EntitySpawnReason.COMMAND);
        soldier.snapTo(cannon.getX(), cannon.getY(), cannon.getZ(), cannon.getYRot(), 0.0f);
        soldier.setPersistenceRequired();
        level.addFreshEntity(soldier);
        soldier.startRiding(cannon, true, true);
    }

    private static void cannons(Deque<Step> steps) {
        int[] ids = new int[9];
        steps.add(Step.server(level -> {
            ablaze(level, 50);
            fires(level, 10, -40.0, 40.0, -30.0, 20.0, 0, 9L);
            mow(level, -4.0, 34.0, -48.0, -33.0);
            mow(level, 32.0, 62.0, BURG - 16.0, BURG + 22.0);
            for (int i = 0; i < 3; i++) {
                double x = 50.0 + (i == 1 ? 0.0 : 1.5);
                double z = BURG + (i - 1) * 4.6;
                SiegeWeaponEntity cannon = CannonShowcase.cannon(level, at(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) (CX + x), (int) Math.floor(CZ + z)) - ground, z), 90.0f, 12);
                gunner(level, cannon);
                ids[6 + i] = cannon.getId();
            }
            for (int i = 0; i < 6; i++) {
                double x = 5.0 + i * 4.0;
                double z = -38.0 + (i % 2) * 0.8;
                SiegeWeaponEntity cannon = CannonShowcase.cannon(level, at(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) (CX + x), (int) Math.floor(CZ + z)) - ground, z), 180.0f, 12);
                gunner(level, cannon);
                ids[i] = cannon.getId();
            }
        }));
        if (Step.wanted("film_kanone")) {
            ready(steps, 100, 27.8, 1.7, -42.8, 21.5, 2.3, -38.4);
            film(steps, "kanone", 50, 50, 9, 24, 44, f -> later(level -> {
                for (int i = 0; i < 6; i++) {
                    // die hinterste zuerst, dann läuft das Feuer auf die Kamera zu
                    int when = 5 + i * 3;
                    if (f <= when) {
                        shoot(level, ids[i], at(2.0 + i * 1.5, 26.0, BURG), f == when);
                    }
                }
            }), t -> new Vec3[] {at(27.8 - t * 0.02, 1.6, -42.8), at(21.5, 2.4, -38.4)});
            steps.add(Step.waitTicks(80));
        }
        if (Step.wanted("film_mauer")) {
            // die Ostmauer, dahinter die Abendsonne: drei Kugeln auf einmal, dazu fliegt das Pulver in die Luft
            ready(steps, 100, 46.5, 2.6, BURG + 10.0, 31.0, 6.0, BURG - 1.0);
            film(steps, "mauer", 56, 40, 9, 10, 30, f -> later(level -> {
                for (int i = 0; i < 3; i++) {
                    for (int salvo = 0; salvo < 2; salvo++) {
                        int when = salvo == 0 ? 4 : 22 + i * 2;
                        if (f <= when && f > when - 4) {
                            shoot(level, ids[6 + i], at(30.5, salvo == 0 ? 2.4 : 3.6, BURG + (i - 1) * (salvo == 0 ? 2.6 : 2.0)), f == when);
                        }
                    }
                }
                if (f == 11 || f == 14 || f == 29) {
                    Blasts.powder(level, at(34.5, f == 14 ? 7.0 : 3.5, BURG + (f == 14 ? 3.0 : f == 29 ? -4.0 : 0.0)), f == 11 ? 1.9f : 1.3f);
                }
            }), t -> {
                double u = t / 60.0;
                return new Vec3[] {at(46.5 - u * 1.5, 2.6 + u * 0.6, BURG + 10.0 - u * 1.0), at(31.0, 6.0 - u * 0.8, BURG - 1.0)};
            });
            steps.add(Step.server(level -> KingdomsAtWar.LOGGER.info("[Showcase] Trailer: {} Blöcke der Burg anders", WallCollapse.damage(level, HERR))));
        }
    }

    // =====================================================================================
    // 6. Sturzflug, Explosion, Tiefflug über die Schlacht
    // =====================================================================================

    private static void air(Deque<Step> steps) {
        DragonEntity[] who = {null};
        steps.add(Step.server(level -> {
            ablaze(level, 80);
            fires(level, 18, -40.0, 40.0, -44.0, 34.0, 0, 9L);
        }));
        ready(steps, 100, 3.2, 1.4, 20.0, -2.0, 20.0, -20.0);
        if (Step.wanted("film_sturz")) {
            // aus der Abendsonne herab, dicht über die Kämpfenden und die Kamera hinweg
            double[][] way = {{0, -78.0, 46.0, -14.0}, {10, -52.0, 30.0, -9.0}, {19, -28.0, 14.0, -4.0}, {26, -10.0, 6.0, -1.0}, {32, 6.0, 5.6, 1.0}, {42, 34.0, 15.0, 4.0}};
            steps.add(Step.server(level -> {
                clear(level);
                douse(level, 12.0, 3.4, 7.0);
                melee(level, 16, -4.0, 0.0, 4.0, 15.0, 50L);
                who[0] = dragon(level, DragonBreed.FIRE, DragonStage.ELDER, at(-78.0, 46.0, -14.0), -80.0f, true);
            }));
            steps.add(Step.waitTicks(20));
            Vec3[] aim = {null};
            film(steps, "sturz", 42, 36, 9, 13, 36, f -> later(level -> {
                fly(who[0], way, f, 12.0f);
                if (f == 15) {
                    who[0].startBreath(new Vec3(0.86, -0.46, 0.10).normalize());
                }
            }), t -> {
                Vec3 now = spot(who[0]).add(0.0, 1.0, 0.0);
                aim[0] = aim[0] == null ? now : aim[0].lerp(now, t > 27.0 ? 0.0 : 0.16);
                return new Vec3[] {at(12.0, 1.2, 3.4), aim[0]};
            });
        }
        if (Step.wanted("film_knall")) {
            double[][] way = {{0, -2.0, 13.0, -62.0}, {16, -1.0, 5.4, -27.0}, {24, 0.0, 2.9, -10.0}, {32, 0.5, 4.2, 5.0}, {40, 0.9, 9.0, 21.0}, {50, 1.0, 20.0, 42.0}};
            steps.add(Step.server(level -> {
                clear(level);
                melee(level, 12, 0.0, -4.0, 9.0, 19.0, 51L);
                who[0] = dragon(level, DragonBreed.FIRE, DragonStage.ELDER, at(-2.0, 13.0, -62.0), 0.0f, true);
            }));
            steps.add(Step.waitTicks(20));
            film(steps, "knall", 50, 44, 9, 12, 40, f -> later(level -> {
                fly(who[0], way, f, 12.0f);
                int[][] kegs = {{15, 0, -14}, {16, -6, -15}, {17, 6, -14}, {20, -11, -10}, {21, 12, -11}, {24, -7, -5}, {26, 9, -3}};
                for (int i = 0; i < kegs.length; i++) {
                    if (f == kegs[i][0]) {
                        Blasts.powder(level, at(kegs[i][1], 1.2, kegs[i][2]), i == 0 ? 2.4f : 1.5f);
                    }
                }
            }), t -> new Vec3[] {at(2.2, 1.2, 12.5), at(0.0, 4.8, -12.0)});
        }
        if (Step.wanted("film_tiefflug")) {
            double[][] way = {{0, 13.0, 21.0, 74.0}, {14, 8.0, 12.0, 40.0}, {26, 3.0, 8.6, 14.0}, {40, -2.0, 8.2, -16.0}, {54, -8.0, 15.0, -44.0}, {70, -18.0, 34.0, -74.0}};
            steps.add(Step.server(level -> {
                clear(level);
                melee(level, 30, 0.0, -4.0, 2.0, 24.0, 52L);
                who[0] = dragon(level, DragonBreed.FIRE, DragonStage.ELDER, at(13.0, 21.0, 74.0), 180.0f, true);
            }));
            steps.add(Step.waitTicks(20));
            film(steps, "tiefflug", 62, 56, 7, 8, 46, f -> later(level -> {
                fly(who[0], way, f, 10.0f);
                if (f == 13) {
                    who[0].startBreath(new Vec3(-0.12, -0.52, -0.84).normalize());
                }
            }), t -> {
                Vec3 now = spot(who[0]);
                double u = Math.clamp(t / 60.0, 0.0, 1.0);
                return new Vec3[] {now.add(7.5 - u * 3.0, 4.4, 11.5), now.add(-2.0, -1.6, -9.0)};
            });
        }
    }

    // =====================================================================================
    // 7. Feuer gegen Eis
    // =====================================================================================

    private static void pair(Deque<Step> steps) {
        DragonEntity[] two = new DragonEntity[2];
        steps.add(Step.server(level -> {
            ablaze(level, 60);
            fires(level, 16, -40.0, 40.0, -44.0, 34.0, 0, 9L);
            for (int k = 0; k < 2; k++) {
                two[k] = dragon(level, k == 0 ? DragonBreed.FIRE : DragonBreed.ICE, DragonStage.ELDER, at(0.0, 46.0, k == 0 ? -27.0 : 27.0), k == 0 ? 0.0f : 180.0f, true);
            }
            DragonLooksShowcase.dress(two[1], true, false, true, false);
            two[1].fly(HERR.banner(level.registryAccess()));
            Mannequin rider = DragonLooksShowcase.rider(level, two[1]);
            rider.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.STEEL_HELMET.get()));
            rider.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.STEEL_CHESTPLATE.get()));
            rider.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.STEEL_LEGGINGS.get()));
            rider.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.STEEL_BOOTS.get()));
        }));
        ready(steps, 120, 27.0, 40.0, 3.0, 0.0, 46.0, 0.0);
        Vec3[] aim = {null};
        Vec3[] eye = {null};
        film(steps, "zwei", 54, 100, 6, 13, 84, f -> later(level -> {
            if (f == 0) {
                for (DragonEntity d : two) {
                    d.setNoAi(false);
                    d.setFlying(true);
                }
            }
            if (f < 70 && !two[0].isLocked()) {
                for (DragonEntity d : two) {
                    d.setDeltaMovement(Vec3.directionFromRotation(0.0f, d.getYRot()).scale(1.05));
                }
                if (two[0].distanceTo(two[1]) < 7.6f) {
                    boolean done = DragonGrapple.begin(two[0], two[1]);
                    KingdomsAtWar.LOGGER.info("[Showcase] Trailer: Knäuel bei Tick {}: {}", f, done);
                }
            }
        }), t -> {
            Vec3 now = spot(two[0]).add(spot(two[1])).scale(0.5).add(0.0, 2.0, 0.0);
            aim[0] = aim[0] == null ? now : aim[0].lerp(now, 0.20);
            double high = aim[0].y - ground;
            Vec3 want = at(12.0 + Math.min(8.0, high * 0.19), Math.max(1.6, high - 6.5), 3.0 - t * 0.04);
            eye[0] = eye[0] == null ? want : eye[0].lerp(want, 0.16);
            return new Vec3[] {eye[0], aim[0]};
        });
    }

    // =====================================================================================
    // 8. Reiter und Streitwagen
    // =====================================================================================

    private static void riders(Deque<Step> steps) {
        steps.add(Step.server(level -> {
            ablaze(level, 60);
            fires(level, 14, -46.0, 46.0, -44.0, 30.0, 0, 9L);
        }));
        ready(steps, 100, 1.1, 0.95, 3.0, 0.5, 2.0, -20.0);
        for (int i = 0; i < 2; i++) {
            boolean carts = i == 1;
            if (!Step.wanted(carts ? "film_wagen" : "film_reiter")) {
                continue;
            }
            steps.add(Step.server(level -> {
                clear(level);
                // (beim Reitersturm stehen die Gegner hinter der Kamera, vor den Wagen mitten im Weg)
                for (int c = 0; c < 11; c++) {
                    tough(level, c == 5 ? WarriorRole.BANNERMAN : c % 2 == 0 ? WarriorRole.FOOTMAN : WarriorRole.GUARD, FEIND, (c - 5) * 1.5, carts ? -1.0 : 22.0, 180.0f)
                            .getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(carts ? 0.06 : 0.0);
                }
                if (carts) {
                    for (int k = 0; k < 3; k++) {
                        man(level, WarriorRole.CHARIOT, HERR, (k - 1) * 6.5, -26.0 - Math.abs(k - 1) * 3.0, 0.0f).setVariant(k == 1 ? 0 : k + 1);
                    }
                } else {
                    for (int k = 0; k < 9; k++) {
                        tough(level, WarriorRole.LANCER, HERR, (k - 4) * 2.2, -33.0 - Math.abs(k - 4) * 1.3, 0.0f);
                    }
                }
                fight(level);
            }));
            steps.add(Step.waitTicks(carts ? 34 : 14));
            film(steps, carts ? "wagen" : "reiter", 50, 64, 8, carts ? 42 : 27, carts ? 62 : 45, f -> { }, t -> carts ? new Vec3[] {at(3.3, 1.25, 7.0), at(-0.2, 2.0, -10.0)}
                    : new Vec3[] {at(1.1, 0.95, 3.0), at(0.6, 2.1, -16.0)});
        }
    }

    // =====================================================================================
    // 9. Das Ende: über der brennenden Burg
    // =====================================================================================

    private static void finale(Deque<Step> steps) {
        DragonEntity[] who = new DragonEntity[2];
        double[] perch = new double[3];
        steps.add(Step.server(level -> {
            List<double[]> tops = new ArrayList<>();
            for (int x = -36; x <= 36; x++) {
                for (int z = -36; z <= 36; z++) {
                    tops.add(new double[] {x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CX + x, CZ + BURG + z) - ground, BURG + z + 0.5});
                }
            }
            tops.sort(Comparator.comparingDouble(top -> -top[1]));
            List<double[]> towers = new ArrayList<>();
            for (double[] top : tops) {
                if (towers.size() < 8 && towers.stream().noneMatch(other -> Math.hypot(other[0] - top[0], other[2] - top[2]) < 9.0)) {
                    towers.add(top);
                    KingdomsAtWar.LOGGER.info("[Showcase] Trailer: Turm {} bei {}/{} hoch {}", towers.size(), top[0], top[2], top[1]);
                }
            }
            System.arraycopy(towers.get(Integer.getInteger("kingdomsatwar.turm", 4) - 1), 0, perch, 0, 3);
            // die Fahnenstange weg, damit er auf dem Dach sitzt und nicht darüber schwebt
            for (int y = (int) perch[1] - 5; y <= perch[1] + 1; y++) {
                level.setBlock(BlockPos.containing(at(perch[0], y, perch[2])), Blocks.AIR.defaultBlockState(), STILL);
            }
            perch[1] -= Integer.getInteger("kingdomsatwar.tiefer", 7);
            ablaze(level, 190);
            fires(level, 20, -46.0, 46.0, -50.0, 20.0, 0, 9L);
            who[0] = dragon(level, DragonBreed.FIRE, DragonStage.ELDER, at(perch[0], perch[1], perch[2]), -62.0f, false);
            melee(level, 20, 0.0, -34.0, 2.0, 15.0, 53L);
        }));
        ready(steps, 200, 78.5, 45.0, -43.5, 10.0, 28.0, -71.5);
        ready(steps, 100, 44.0, 32.5, -60.5, 30.5, 38.6, -67.5);
        if (Step.wanted("film_ende")) {
            film(steps, "ende", 46, 70, 6, f -> later(level -> {
                double[][] bolts = {{2, -66.0, -100.0}, {18, -24.0, -172.0}, {19, -84.0, -52.0}, {41, -58.0, -128.0}, {58, -74.0, -84.0}};
                for (double[] b : bolts) {
                    if (f == b[0]) {
                        bolt(level, b[1], b[2]);
                    }
                }
                double[][] blasts = {{15, -12.0, 17.0, -80.0, 2.2}, {19, 4.0, 14.0, -104.0, 1.8}, {34, -24.0, 20.0, -72.0, 2.4}, {37, -6.0, 6.0, -52.0, 1.6}, {49, 2.0, 22.0, -96.0, 2.6}, {52, -18.0, 8.0, -44.0, 1.8}};
                for (double[] b : blasts) {
                    if (f == b[0]) {
                        Blasts.powder(level, at(b[1], b[2], b[3]), (float) b[4]);
                    }
                }
                if (f == 3) {
                    who[0].roar();
                }
                if (f == 38) {
                    who[0].startBreath(new Vec3(0.10, 0.60, 0.78).normalize());
                }
            }), t -> {
                // erst dicht vor dem Drachen, dahinter der Abendhimmel; dann weicht die Kamera zurück und zeigt die brennende Burg und das Schlachtfeld
                double[] v = ride(t, new double[][] {{0, 13.5, -1.5, 7.0, 0.0, 4.6, 0.0}, {16, 15.5, -0.8, 8.0, 0.0, 4.4, 0.0}, {38, 28.0, 4.0, 15.0, -6.0, 1.6, -1.5}, {72, 48.0, 11.0, 24.0, -20.0, -5.0, -4.0}});
                return new Vec3[] {at(perch[0] + v[0], perch[1] + v[1], perch[2] + v[2]), at(perch[0] + v[3], perch[1] + v[4], perch[2] + v[5])};
            });
        }
        if (Step.wanted("film_ende2")) {
            steps.add(Step.server(level -> {
                who[0].discard();
                who[1] = dragon(level, DragonBreed.FIRE, DragonStage.ELDER, at(0.0, 38.0, BURG + 26.0), 0.0f, true);
            }));
            steps.add(Step.waitTicks(40));
            double[][] way = {{0, 0.0, 30.0, BURG + 20.0}, {30, 0.0, 37.0, BURG + 26.0}, {72, 0.0, 41.0, BURG + 28.0}, {90, 0.0, 42.0, BURG + 28.0}};
            film(steps, "ende2", 50, 72, 4, f -> later(level -> {
                fly(who[1], way, f, 0.0f);
                if (f == 1 || f == 22 || f == 45) {
                    bolt(level, f == 22 ? 40.0 : -30.0, BURG - 80.0);
                }
                if (f == 24) {
                    who[1].startBreath(new Vec3(0.1, -0.30, 0.95).normalize());
                }
            }), t -> {
                double u = t / 72.0;
                return new Vec3[] {at(-17.0 + u * 7.0, 12.0 + u * 9.0, -22.0 + u * 5.0), at(0.0, 30.0 + u * 5.0, BURG + 24.0)};
            });
        }
    }

    /** Welches Licht passt? Dieselben drei Blicke zu verschiedenen Zeiten und bei jedem Wetter. */
    private static void light(Deque<Step> steps) {
        double[][] views = {{10.0, 3.0, 34.0, 0.0, 20.0, BURG}, {24.0, 3.0, 2.0, -60.0, 14.0, -4.0}, {70.0, 42.0, 40.0, 0.0, 12.0, -70.0}};
        String[] lights = {"12500 clear", "12700 clear", "13000 clear", "12900 thunder"};
        for (String light : lights) {
            String[] part = light.split(" ");
            steps.add(Step.command("time set " + part[0]));
            steps.add(Step.command("weather " + part[1]));
            steps.add(Step.waitTicks(130));
            for (int i = 0; i < views.length; i++) {
                double[] v = views[i];
                steps.add(stand(v[0], v[1], v[2], v[3], v[4], v[5]));
                steps.add(Step.waitTicks(30));
                steps.add(Step.waitForChunks(3000));
                steps.add(Step.screenshot("licht_" + part[0] + "_" + part[1] + "_" + i));
            }
        }
    }
}
