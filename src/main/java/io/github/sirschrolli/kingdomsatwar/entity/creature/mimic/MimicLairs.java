package io.github.sirschrolli.kingdomsatwar.entity.creature.mimic;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.CavePace;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.KoboldBurrows;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wo Mimiken lauern (seit 1.1): Wer unter Tage unterwegs ist, bei dem steht mitunter hinter der nächsten Biegung eine Truhe an der Wand –
 * alle acht Minuten eine; gefunden wird davon nicht jede. Sie steht nie dort, wo man gerade hinsieht, und nur, wo man auch hinkommt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class MimicLairs {
    /** In diesem Umkreis darf noch keine wilde Mimik sein. */
    public static final double CROWD = 48.0;
    /** So weit weg steht sie (Blöcke). */
    private static final int NEAR = 11;
    private static final int FAR = 26;
    /**
     * So hell darf ihr Platz höchstens sein: In einer erleuchteten Halle steht keine. (Ganz finster müsste es nicht sein: Wer alle zehn Blöcke
     * eine Fackel setzt, fände dann in echten Höhlen nur alle halbe Stunde eine statt alle zehn, elf Minuten.)
     */
    private static final int LIGHT = 7;
    private static final int TRIES = 160;
    private static final int PATHS = 8;
    private static final Map<UUID, CavePace> STATE = new HashMap<>();

    private MimicLairs() {}

    /** Erst nach zwei Minuten unterwegs, dann alle halbe Minute eins zu sechs, danach fünf Minuten Ruhe: im Mittel alle acht Minuten. */
    public static CavePace pace() {
        return new CavePace(120, 30, 6, 300);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 7) {
            return;
        }
        CavePace pace = STATE.computeIfAbsent(player.getUUID(), id -> pace());
        if (pace.second(KoboldBurrows.underground(player), player.position(), player.getRandom()) && lurk(player, CROWD, NEAR, FAR) != null) {
            CavePace.met(STATE, player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATE.remove(event.getEntity().getUUID());
    }

    /**
     * Stellt eine Mimik als Truhe auf: {@code near} bis {@code far} Blöcke von {@code player}, auf gewachsenem Boden an einer Wand, nicht im
     * Hellen ({@link #LIGHT}), wo niemand hinsieht, und von wo sie zu ihm hinkommt (nicht in einer abgeschlossenen Blase im Fels). Findet
     * sich kein Platz oder ist im Umkreis {@code crowd} schon eine wilde, geschieht nichts ({@code null}).
     */
    public static @Nullable Mimic lurk(ServerPlayer player, double crowd, int near, int far) {
        ServerLevel level = player.level();
        if (!level.getEntitiesOfClass(Mimic.class, new AABB(player.blockPosition()).inflate(crowd), m -> !m.isTame()).isEmpty()) {
            return null;
        }
        RandomSource random = player.getRandom();
        BlockPos home = player.blockPosition();
        int paths = 0;
        for (int i = 0; i < TRIES && paths < PATHS; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = near + random.nextDouble() * (far - near);
            BlockPos spot = KoboldBurrows.floor(level, home.offset(Mth.floor(Math.cos(angle) * distance), random.nextInt(9) - 4,
                    Mth.floor(Math.sin(angle) * distance)));
            Direction wall = spot == null || level.getBrightness(LightLayer.BLOCK, spot) > LIGHT || noticed(player, spot) ? null
                    : wall(level, spot, random);
            if (wall == null) {
                continue;
            }
            Mimic mimic = Legends.MIMIC.get().create(level, EntitySpawnReason.EVENT);
            if (mimic == null) {
                return null;
            }
            float yaw = wall.getOpposite().toYRot();
            mimic.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0.0f);
            if (!level.noCollision(mimic)) {
                continue;
            }
            paths++;
            mimic.setOnGround(true);        // (in der Luft sucht kein Wesen einen Weg)
            mimic.getNavigation().setMaxVisitedNodesMultiplier(4.0f);
            Path path = mimic.getNavigation().createPath(home, 1, 48);
            mimic.getNavigation().resetMaxVisitedNodesMultiplier();
            if (path == null || !path.canReach()) {
                continue;
            }
            mimic.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.EVENT, null);
            mimic.setYRot(yaw);
            mimic.settle();         // (finalizeSpawn dreht sie irgendwohin: Sie steht mit dem Rücken zur Wand)
            level.addFreshEntity(mimic);
            return mimic;
        }
        return null;
    }

    /** Bekäme es jemand mit, wenn dort eben eine Truhe auftaucht: {@code player} selbst oder ein Freund, der anderswohin schaut oder daneben steht? */
    private static boolean noticed(ServerPlayer player, BlockPos spot) {
        for (ServerPlayer other : player.level().players()) {
            if (!other.isSpectator() && other.blockPosition().closerThan(spot, 48.0)
                    && (other != player && other.blockPosition().closerThan(spot, 6.0) || KoboldBurrows.seen(other, spot))) {
                return true;
            }
        }
        return false;
    }

    /** Eine Wand, vor der eine Truhe stehen könnte – mit freiem Platz davor ({@code null}: keine). */
    private static @Nullable Direction wall(ServerLevel level, BlockPos spot, RandomSource random) {
        for (Direction side : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
            BlockPos behind = spot.relative(side);
            BlockPos front = spot.relative(side.getOpposite());
            if (level.getBlockState(behind).isFaceSturdy(level, behind, side.getOpposite())
                    && level.getBlockState(front).getCollisionShape(level, front).isEmpty()) {
                return side;
            }
        }
        return null;
    }
}
