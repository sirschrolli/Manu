package io.github.sirschrolli.kingdomsatwar.world;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBossCore;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.UrkriecherEntity;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wo Urkriecher schlafen (2.0): Wer durch den Wald streift, stößt ganz selten auf einen Hügel, der gestern noch nicht da war. Er entsteht außer Sicht auf einer
 * Lichtung, nie bei Siedlungen, Dörfern oder etwas Gebautem, und nie zwei in derselben Gegend. Das gilt auch in alten Welten.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HillLairs {
    /** So oft (Ticks) wird gewürfelt, und so selten klappt es: im Schnitt nach 25 Minuten im Wald. */
    private static final int CHECK = 200;
    private static final int RARE = 150;
    /** So nah und so fern vom Spieler, und so weit weg vom nächsten. */
    private static final int NEAR = 38;
    private static final int FAR = 76;
    private static final double APART = 220.0;
    /** So weit (Blöcke) um ihn herum ist Lichtung, so weit ist nichts Gebautes. */
    private static final int CLEAR = 3;
    private static final int WILD = 12;

    private HillLairs() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % CHECK != 0L
                || level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().get(GameRules.SPAWN_MONSTERS)) {
            return;
        }
        RandomSource random = level.getRandom();
        for (ServerPlayer player : level.players()) {
            if (MiniBossCore.fighter(player) && level.getBiome(player.blockPosition()).is(BiomeTags.IS_FOREST) && player.getY() > level.getSeaLevel() - 8
                    && random.nextInt(RARE) == 0) {
                lay(level, player, random);
            }
        }
    }

    /** Legt in der Nähe dieses Spielers einen schlafen, wenn sich ein Platz findet. */
    public static @Nullable UrkriecherEntity lay(ServerLevel level, ServerPlayer player, RandomSource random) {
        if (near(level, player.position())) {
            return null;
        }
        for (int i = 0; i < 40; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = NEAR + random.nextDouble() * (FAR - NEAR);
            int x = Mth.floor(player.getX() + Math.cos(a) * r);
            int z = Mth.floor(player.getZ() + Math.sin(a) * r);
            if (!level.hasChunksAt(x - WILD, z - WILD, x + WILD, z + WILD)) {
                continue;
            }
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (!level.getBiome(top).is(BiomeTags.IS_FOREST) || !fits(level, top) || seen(level, Vec3.atBottomCenterOf(top))) {
                continue;
            }
            return put(level, top, random);
        }
        return null;
    }

    public static @Nullable UrkriecherEntity put(ServerLevel level, BlockPos top, RandomSource random) {
        UrkriecherEntity giant = CreeperEntities.URKRIECHER.get().create(level, EntitySpawnReason.EVENT);
        if (giant == null) {
            return null;
        }
        float yaw = random.nextFloat() * 360.0f;
        giant.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, yaw, 0.0f);
        giant.setYBodyRot(yaw);
        giant.setYHeadRot(yaw);
        giant.miniBoss().setHome(top);
        level.addFreshEntity(giant);
        return giant;
    }

    /** Schläft in dieser Gegend schon einer? */
    public static boolean near(ServerLevel level, Vec3 at) {
        return !level.getEntitiesOfClass(UrkriecherEntity.class, new AABB(at, at).inflate(APART, 200.0, APART), UrkriecherEntity::isAlive).isEmpty();
    }

    /** Sieht gerade jemand her? */
    private static boolean seen(ServerLevel level, Vec3 at) {
        for (ServerPlayer player : level.players()) {
            Vec3 to = at.subtract(player.position());
            if (to.length() < NEAR - 6 || to.length() < 90.0 && player.getViewVector(1.0f).dot(to.normalize()) > 0.45) {
                return true;
            }
        }
        return false;
    }

    /** Eine Lichtung auf ziemlich ebenem Waldboden, fern von allem Gebauten? */
    public static boolean fits(ServerLevel level, BlockPos top) {
        if (TownManager.tooClose(level, top, null) != null || level.isCloseToVillage(top, 3)) {
            return false;
        }
        for (int dx = -CLEAR; dx <= CLEAR; dx++) {
            for (int dz = -CLEAR; dz <= CLEAR; dz++) {
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, top.getX() + dx, top.getZ() + dz);
                BlockPos ground = new BlockPos(top.getX() + dx, h - 1, top.getZ() + dz);
                if (Math.abs(h - top.getY()) > 1 || !soil(level.getBlockState(ground)) || !level.getFluidState(ground.above()).isEmpty()) {
                    return false;
                }
            }
        }
        for (int dx = -WILD; dx <= WILD; dx += 2) {
            for (int dz = -WILD; dz <= WILD; dz += 2) {
                int x = top.getX() + dx;
                int z = top.getZ() + dz;
                BlockPos roof = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
                if (!grown(level.getBlockState(roof))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean soil(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(BlockTags.MOSS_BLOCKS);
    }

    /** Wächst das von selbst (Boden, Pflanzen, Bäume, Stein, Wasser, Schnee)? */
    private static boolean grown(BlockState state) {
        return soil(state) || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(BlockTags.SNOW)
                || state.is(BlockTags.FLOWERS) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.WATER) || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.MUSHROOM_STEM) || state.is(BlockTags.ICE) || state.canBeReplaced();
    }
}
