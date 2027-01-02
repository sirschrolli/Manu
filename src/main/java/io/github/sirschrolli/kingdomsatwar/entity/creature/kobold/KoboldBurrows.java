package io.github.sirschrolli.kingdomsatwar.entity.creature.kobold;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.CavePace;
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
 * Seit 1.1 deutlich öfter, im Mittel gut alle vier Minuten (vorher alle sieben), aber nur, solange man wirklich unterwegs ist
 * ({@link CavePace}). Nie, wenn schon ein Kobold in der Nähe ist.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class KoboldBurrows {
    /** So tief (Höhe) muss man sein, damit einem Kobolde und Mimiken begegnen. */
    public static final int DEPTH = 60;
    /** In diesem Umkreis darf noch kein Kobold sein. */
    public static final double CROWD = 40.0;
    /** So weit rund ums eigene Bett taucht nichts auf: Wer unter der Erde wohnt, soll nicht alle paar Minuten bestohlen werden. */
    private static final double HOME = 24.0;

    private static final Map<UUID, CavePace> STATE = new HashMap<>();

    private KoboldBurrows() {}

    /** Erst nach vierzig Sekunden unterwegs, dann alle zwanzig eins zu fünf, danach zweieinhalb Minuten Ruhe: im Mittel gut vier Minuten. */
    public static CavePace pace() {
        return new CavePace(40, 20, 5, 150);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        CavePace pace = STATE.computeIfAbsent(player.getUUID(), id -> pace());
        if (pace.second(underground(player), player.position(), player.getRandom()) && emerge(player) != null) {
            CavePace.met(STATE, player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATE.remove(event.getEntity().getUUID());
    }

    /**
     * Ist {@code player} unter Tage, wo Kobolde hausen und Mimiken lauern? In der Oberwelt, tief genug und ohne einen Schimmer Himmelslicht – im Überlebens-
     * oder Abenteuermodus, nicht auf friedlich, nicht beim eigenen Bett ({@link #HOME}), und nur, wenn Monster erscheinen dürfen (beide
     * Spielregeln: Wesen und Monster).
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
        var bed = player.getRespawnConfig();
        if (bed != null && bed.respawnData().dimension() == level.dimension() && bed.respawnData().pos().closerThan(player.blockPosition(), HOME)) {
            return false;
        }
        BlockPos pos = BlockPos.containing(player.getEyePosition());
        return pos.getY() <= DEPTH && level.getBrightness(LightLayer.SKY, pos) == 0;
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
            // nur, wo er auch hinkommt (nicht in einer abgeschlossenen Blase im Fels) – und einen Weg sucht nur, wer auf dem Boden steht: Bis 1.0
            // fehlte das, jede Suche blieb leer, und es tauchte nie einer auf
            paths++;
            kobold.setOnGround(true);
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
