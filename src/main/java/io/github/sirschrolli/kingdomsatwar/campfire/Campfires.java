package io.github.sirschrolli.kingdomsatwar.campfire;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Lagerfeuer der Wanderer (seit 3.7.9): In etwa jeder dritten Nacht schlägt in der Nähe eines Spielers, der draußen unterwegs ist (nicht
 * in einem Dorf, nicht unter der Erde), ein {@link WandererEntity Wanderer} sein Lager auf – 16 bis 28 Blöcke entfernt auf ebenem Boden:
 * ein Lagerfeuer, ein Stamm als Bank, seine Decke. Der Spieler sieht es in der Ferne flackern. Am Morgen ist der Wanderer fort.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Campfires {
    /** Von der Dämmerung … */
    static final long FROM = 13000L;
    /** … bis Mitternacht kann ein Wanderer kommen. */
    static final long UNTIL = 18000L;
    /** So weit vom Spieler schlägt er sein Lager auf. */
    static final int NEAR = 16;
    static final int FAR = 28;
    /** Kein zweiter Wanderer so nah an einem anderen. */
    static final double CROWD = 96.0;
    /** In welcher Nacht ein Spieler zuletzt geprüft wurde (Tag der Oberwelt). */
    private static final Map<UUID, Long> CHECKED = new HashMap<>();

    private Campfires() {}

    /** Ist heute für diesen Spieler eine Lagerfeuernacht? Etwa jede dritte (fest nach Spieler und Tag). */
    public static boolean night(UUID player, long day) {
        long h = player.getMostSignificantBits() ^ player.getLeastSignificantBits() ^ (day * 0x9E3779B97F4A7C15L);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return Math.floorMod(h, 3L) == 0;
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 200L != 37L
                // nicht im Spieltest-Server: Dort sind die „Spieler“ Testfiguren, und ein Lager landete mitten in den Aufbauten anderer Tests
                || level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) {
            return;
        }
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        if (time < FROM || time >= UNTIL) {
            return;
        }
        long day = Seasons.day(level);
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            Long checked = CHECKED.get(player.getUUID());
            if (checked != null && checked == day) {
                continue;
            }
            if (!night(player.getUUID(), day)) {
                CHECKED.put(player.getUUID(), day);
                continue;
            }
            if (!outdoors(level, player)) {
                continue;
            }
            CHECKED.put(player.getUUID(), day);
            if (!level.getEntitiesOfClass(WandererEntity.class, player.getBoundingBox().inflate(CROWD)).isEmpty()) {
                continue;
            }
            BlockPos fire = spot(level, player.blockPosition(), player.getRandom());
            if (fire != null) {
                camp(level, fire, player.getRandom(), -1);
                io.github.sirschrolli.kingdomsatwar.world.Tidings.overlay(player, Component.translatable("message.kingdomsatwar.campfire.far").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** Ist der Spieler draußen unterwegs: unter freiem Himmel, nicht im Wasser, nicht in einem Dorf? */
    static boolean outdoors(ServerLevel level, ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        return level.canSeeSky(pos) && !player.isInWater() && pos.getY() >= level.getSeaLevel() - 4
                && level.getEntitiesOfClass(VillagerEntity.class, player.getBoundingBox().inflate(48.0)).isEmpty();
    }

    /**
     * Ein Platz für ein Lager, {@value #NEAR} bis {@value #FAR} Blöcke um {@code around}: fünf mal fünf Blöcke ebener, fester Boden (kein
     * Wasser, kein Laub), darüber zwei Blöcke frei. @return wo das Feuer brennen soll (oder {@code null})
     */
    public static @Nullable BlockPos spot(ServerLevel level, BlockPos around, RandomSource random) {
        for (int attempt = 0; attempt < 20; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int distance = NEAR + random.nextInt(FAR - NEAR + 1);
            int x = around.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = around.getZ() + (int) Math.round(Math.sin(angle) * distance);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (flat(level, new BlockPos(x, y, z))) {
                return new BlockPos(x, y, z);
            }
        }
        return null;
    }

    /** Fünf mal fünf Blöcke ebener, fester Boden auf der Höhe {@code center.y - 1}, darüber zwei Blöcke frei. */
    public static boolean flat(ServerLevel level, BlockPos center) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState ground = level.getBlockState(pos.below());
                if (!ground.isFaceSturdy(level, pos.below(), Direction.UP) || !ground.getFluidState().isEmpty()
                        || ground.is(net.minecraft.tags.BlockTags.LEAVES) || ground.is(net.minecraft.tags.BlockTags.ICE)) {
                    return false;
                }
                for (int dy = 0; dy <= 1; dy++) {
                    BlockState above = level.getBlockState(pos.above(dy));
                    if (!above.canBeReplaced() || !above.getFluidState().isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Das Lager: das Lagerfeuer bei {@code fire}, im Süden ein Stamm als Bank (für Gäste), im Westen die Decke des Wanderers; er selbst
     * sitzt nördlich vom Feuer und schaut hinein. Gesetzt wird nur, wo Luft oder Gras war (das räumt er morgens wieder fort).
     * {@code variant} -1: ein zufälliges Gesicht.
     */
    public static WandererEntity camp(ServerLevel level, BlockPos fire, RandomSource random, int variant) {
        List<BlockPos> placed = new ArrayList<>();
        put(level, fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), placed);
        BlockState log = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        put(level, fire.offset(-1, 0, 2), log, placed);
        put(level, fire.offset(0, 0, 2), log, placed);
        BlockState blanket = Blocks.CARPET.pick(DyeColor.BROWN).defaultBlockState();
        put(level, fire.offset(-2, 0, -1), blanket, placed);
        put(level, fire.offset(-2, 0, 0), blanket, placed);
        WandererEntity wanderer = ModEntities.WANDERER.get().create(level, EntitySpawnReason.EVENT);
        if (wanderer == null) {
            throw new IllegalStateException("Kein Wanderer");
        }
        int face = variant >= 0 ? variant : random.nextInt(WandererEntity.VARIANTS);
        wanderer.setup(face, TownNames.citizen(random, face == WandererEntity.VARIANTS - 1));
        Vec3 seat = Vec3.atBottomCenterOf(fire).add(0.0, 0.0, -1.6);
        wanderer.snapTo(seat.x, seat.y, seat.z, 0.0f, 0.0f);
        wanderer.setYHeadRot(0.0f);
        wanderer.setYBodyRot(0.0f);
        wanderer.camp(fire, placed, seat);
        level.addFreshEntity(wanderer);
        KingdomsAtWar.LOGGER.info("[Lagerfeuer] {} lagert bei {}", wanderer.getName().getString(), fire);
        return wanderer;
    }

    private static void put(ServerLevel level, BlockPos pos, BlockState state, List<BlockPos> placed) {
        if (level.getBlockState(pos).canBeReplaced() && level.getBlockState(pos).getFluidState().isEmpty()) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            placed.add(pos.immutable());
        }
    }

    /** Für Befehl und Vorführung: ein Lager in der Nähe von {@code around} (oder {@code null}, wenn kein Platz ist). */
    public static @Nullable WandererEntity campNear(ServerLevel level, BlockPos around, RandomSource random) {
        BlockPos fire = spot(level, around, random);
        return fire == null ? null : camp(level, fire, random, -1);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        CHECKED.clear();
    }

    /** Die Wanderer, die gerade lagern (um {@code around}, bis {@code radius}). */
    public static List<WandererEntity> around(ServerLevel level, BlockPos around, double radius) {
        return level.getEntitiesOfClass(WandererEntity.class, new AABB(around).inflate(radius));
    }
}
