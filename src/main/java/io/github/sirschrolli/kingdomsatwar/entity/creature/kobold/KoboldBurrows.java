package io.github.sirschrolli.kingdomsatwar.entity.creature.kobold;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Kobold taucht auf (1.0 Beta 9): Wer unter Tage unterwegs ist – in Höhlen wie in den Gängen, die er selbst gräbt, auch hell
 * erleuchtet –, bei dem wühlt sich mitunter ein Kobold aus dem Gestein, ein paar Schritte hinter ihm, wo er gerade nicht hinsieht.
 * Selten: Erst nach einer Minute unter Tage, dann alle halbe Minute mit einer Aussicht von eins zu acht, danach drei Minuten Ruhe –
 * gut alle fünf bis zehn Minuten einer. Nie, wenn schon ein Kobold in der Nähe ist.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class KoboldBurrows {
    /** So lange muss man unter Tage sein, ehe der erste auftauchen kann (Ticks). */
    public static final int SETTLE = 60 * 20;
    /** So oft wird gewürfelt (Ticks) – und mit dieser Aussicht (eins zu …). */
    public static final int CHECK = 30 * 20;
    public static final int ODDS = 8;
    /** So lange ist danach Ruhe (Ticks). */
    public static final int COOLDOWN = 3 * 60 * 20;
    /** In diesem Umkreis darf noch kein Kobold sein. */
    public static final double CROWD = 40.0;

    /** Je Spieler: wie lange er schon unter Tage ist und wie lange noch Ruhe ist. */
    private static final Map<UUID, int[]> STATE = new HashMap<>();

    private KoboldBurrows() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        int[] state = STATE.computeIfAbsent(player.getUUID(), id -> new int[2]);
        if (state[1] > 0) {
            state[1] -= 20;
        }
        if (!underground(player)) {
            state[0] = 0;
            return;
        }
        state[0] += 20;
        if (state[0] < SETTLE || state[1] > 0 || state[0] % CHECK != 0 || player.getRandom().nextInt(ODDS) != 0) {
            return;
        }
        if (emerge(player) != null) {
            state[1] = COOLDOWN;
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATE.remove(event.getEntity().getUUID());
    }

    /**
     * Ist {@code player} unter Tage, wo Kobolde hausen? In der Oberwelt, tief genug und ohne einen Schimmer Himmelslicht – im Überlebens-
     * oder Abenteuermodus, nicht auf friedlich, und nur, wenn Monster erscheinen dürfen (beide Spielregeln: Wesen und Monster).
     */
    public static boolean underground(ServerPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || !(player.level() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        var rules = level.getGameRules();
        if (!rules.get(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS)
                || !rules.get(net.minecraft.world.level.gamerules.GameRules.SPAWN_MONSTERS)) {
            return false;
        }
        BlockPos pos = BlockPos.containing(player.getEyePosition());
        return pos.getY() <= 56 && level.getBrightness(LightLayer.SKY, pos) == 0;
    }

    /**
     * Lässt bei {@code player} einen Kobold aus dem Boden kommen – wenn keiner in der Nähe ist und sich ein Fleck findet: sechs bis
     * dreizehn Schritte entfernt, auf gewachsenem Boden, wo er nicht hinsieht (am liebsten hinter ihm), und von wo der Kobold zu ihm
     * hinkommt. In einem schmalen Gang findet sich so der Fleck hinter einem.
     */
    public static @Nullable Kobold emerge(ServerPlayer player) {
        return emerge(player, CROWD);
    }

    /** Wie {@link #emerge(ServerPlayer)}; in {@code crowd} Blöcken Umkreis darf noch kein Kobold sein (für Tests kleiner). */
    public static @Nullable Kobold emerge(ServerPlayer player, double crowd) {
        ServerLevel level = player.level();
        if (!level.getEntitiesOfClass(Kobold.class, new AABB(player.blockPosition()).inflate(crowd)).isEmpty()) {
            return null;
        }
        RandomSource random = player.getRandom();
        List<BlockPos> behind = new ArrayList<>();
        List<BlockPos> aside = new ArrayList<>();
        BlockPos home = player.blockPosition();
        Vec3 view = player.getViewVector(1.0f);
        for (int dx = -13; dx <= 13; dx++) {
            for (int dz = -13; dz <= 13; dz++) {
                int square = dx * dx + dz * dz;
                if (square < 36 || square > 169) {
                    continue;
                }
                BlockPos spot = floor(level, home.offset(dx, 0, dz));
                if (spot == null || seen(player, spot)) {
                    continue;
                }
                (view.x * dx + view.z * dz < 0 ? behind : aside).add(spot);
            }
        }
        java.util.Collections.shuffle(behind, new java.util.Random(random.nextLong()));
        java.util.Collections.shuffle(aside, new java.util.Random(random.nextLong()));
        List<BlockPos> order = new ArrayList<>(behind);
        order.addAll(aside);
        int paths = 0;
        for (BlockPos spot : order) {
            if (paths >= 6) {
                break;
            }
            Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.EVENT);
            if (kobold == null) {
                return null;
            }
            kobold.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextFloat() * 360.0f, 0.0f);
            if (!level.noCollision(kobold)) {
                continue;
            }
            // nur, wo er auch hinkommt (nicht in einer abgeschlossenen Blase im Fels)
            paths++;
            Path path = kobold.getNavigation().createPath(player, 1);
            if (path == null || !path.canReach()) {
                continue;
            }
            spawn(level, kobold, spot);
            return kobold;
        }
        return null;
    }

    /** Ein Kobold wühlt sich bei {@code spot} aus dem Boden. */
    public static Kobold spawnAt(ServerLevel level, BlockPos spot, float yaw) {
        Kobold kobold = Legends.KOBOLD.get().create(level, EntitySpawnReason.EVENT);
        kobold.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0.0f);
        spawn(level, kobold, spot);
        return kobold;
    }

    private static void spawn(ServerLevel level, Kobold kobold, BlockPos spot) {
        kobold.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(kobold);
        kobold.emerge();
    }

    /** Ein Fleck auf gewachsenem Boden über oder unter {@code column} (bis drei Blöcke), frei, zwei Blöcke hoch und ohne Himmelslicht. */
    public static @Nullable BlockPos floor(ServerLevel level, BlockPos column) {
        for (int step = 0; step <= 6; step++) {
            BlockPos pos = column.above(step % 2 == 0 ? step / 2 : -(step + 1) / 2);
            BlockState below = level.getBlockState(pos.below());
            if (!natural(below) || !below.isFaceSturdy(level, pos.below(), Direction.UP)) {
                continue;
            }
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || !level.getFluidState(pos).isEmpty()
                    || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() || !level.getFluidState(pos.above()).isEmpty()) {
                continue;
            }
            if (level.getBrightness(LightLayer.SKY, pos) > 0) {
                continue;
            }
            return pos;
        }
        return null;
    }

    /** Gewachsener Boden, aus dem sich ein Kobold wühlen kann: Stein, Tiefenschiefer, Erde, Kies, Sand, Erz. */
    static boolean natural(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(Tags.Blocks.GRAVELS) || state.is(Tags.Blocks.SANDS)
                || state.is(Tags.Blocks.ORES) || state.is(Tags.Blocks.COBBLESTONES);
    }

    /** Sieht {@code player} den Fleck (vor Augen und nichts dazwischen)? Dort taucht keiner auf. */
    public static boolean seen(ServerPlayer player, BlockPos spot) {
        Vec3 eye = player.getEyePosition();
        Vec3 target = Vec3.atBottomCenterOf(spot).add(0.0, 0.5, 0.0);
        Vec3 to = target.subtract(eye);
        double length = to.length();
        if (length < 1.0E-3) {
            return true;
        }
        if (player.getViewVector(1.0f).dot(to.scale(1.0 / length)) < 0.35) {
            return false;
        }
        return player.level().clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType()
                == HitResult.Type.MISS;
    }
}
