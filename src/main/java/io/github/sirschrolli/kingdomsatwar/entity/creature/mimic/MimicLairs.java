package io.github.sirschrolli.kingdomsatwar.entity.creature.mimic;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wo Mimiken lauern: nur in Bauwerken, und nur dort, wo ohnehin eine Truhe steht (gewünscht am 28.12.2026, damit sie nicht so auffallen; von 1.1
 * bis 1.1.3 stand mitunter mitten in einer Höhle eine Truhe). Kommt jemand in die Nähe eines Bauwerks, wird jede achte noch volle Beutetruhe darin zur Mimik; welche, sagt ihr Ort, und nie, während jemand hinsieht oder danebensteht. Sie
 * gleicht der Truhe, die dort stand, und trägt deren Beute im Bauch: Die fällt, wenn sie stirbt, und liegt in ihr, wenn man sie zähmt.
 *
 * <p>In Dörfern und Burgen, wo Leute wohnen, und in den Horten der Bosse sind Truhen nur Truhen. In den Dungeons entscheidet
 * {@code DungeonBaneEvents}.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class MimicLairs {
    /** Jede so vielte volle Truhe eines Bauwerks ist keine. */
    public static final int ODDS = 8;
    /** In diesem Umkreis darf keine zweite wilde Mimik sein. */
    public static final double CROWD = 24.0;
    /** So weit rund um einen Spieler wird nachgesehen (Chunks), und so nahe (Blöcke) darf dabei niemand an der Truhe sein. */
    private static final int CHUNKS = 3;
    private static final double NEAR = 8.0;
    /** Hier wohnen Leute, oder hier wartet ein Boss (dazu alle Dörfer und Drachenhorte, siehe {@link #honest}). */
    private static final Set<String> HONEST = Set.of("umbrer_village", "sea_village", "fae_market", "realm_castle", "realm_tower", "sea_dragon", "seal_circle",
            "trial_arena", "world_eater_hoard", "void_throne", "kraken_maw", "error_zone", "mirror");

    private MimicLairs() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 7 || !player.isAlive() || player.isCreative()
                || player.isSpectator() || !(player.level() instanceof ServerLevel level) || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        var rules = level.getGameRules();
        if (rules.get(GameRules.SPAWN_MOBS) && rules.get(GameRules.SPAWN_MONSTERS)) {
            search(level, player);
        }
    }

    /** Sieht die Truhen rund um {@code player} durch: Aus denen, die es treffen soll, werden Mimiken. */
    public static void search(ServerLevel level, ServerPlayer player) {
        int cx = player.chunkPosition().x();
        int cz = player.chunkPosition().z();
        List<ChestBlockEntity> found = new ArrayList<>();
        for (int dx = -CHUNKS; dx <= CHUNKS; dx++) {
            for (int dz = -CHUNKS; dz <= CHUNKS; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof ChestBlockEntity chest && chest.getLootTable() != null && chosen(level, chest.getBlockPos())) {
                        found.add(chest);
                    }
                }
            }
        }
        for (ChestBlockEntity chest : found) {
            if (ready(level, chest, CROWD) && within(level, chest.getBlockPos())) {
                Mimic.lie(level, chest.getBlockPos().immutable(), chest);
            }
        }
    }

    /** Ist die Truhe an dieser Stelle eine Mimik? Das steht für jede Welt fest. */
    public static boolean chosen(ServerLevel level, BlockPos pos) {
        return RandomSource.create(Mth.getSeed(pos) ^ level.getSeed()).nextInt(ODDS) == 0;
    }

    /** Gehört die Stelle zu einem Bauwerk, in dem eine Mimik lauern darf? */
    public static boolean within(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, structure -> !honest(structure)).isValid();
    }

    /** Leute oder ein Boss: Hier ist jede Truhe eine Truhe. */
    private static boolean honest(Holder<Structure> structure) {
        String name = structure.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        return name.startsWith("village_") || name.endsWith("_dragon_lair") || HONEST.contains(name);
    }

    /**
     * Die Truhe {@code chest} wird zur lauernden Mimik, wenn sie es kann ({@link #ready}); sonst bleibt sie, was sie ist ({@code null}). Ob sie in
     * einem Bauwerk steht, fragt hier niemand (für Tests).
     */
    public static @Nullable Mimic lurk(ServerLevel level, ChestBlockEntity chest, double crowd) {
        return ready(level, chest, crowd) ? Mimic.lie(level, chest.getBlockPos().immutable(), chest) : null;
    }

    /**
     * Könnte aus der Truhe jetzt eine Mimik werden: Sie ist noch voll, steht allein und trocken auf festem Boden, ginge auf, gerade sieht niemand hin
     * oder steht daneben, und im Umkreis {@code crowd} lauert keine zweite wilde.
     */
    private static boolean ready(ServerLevel level, ChestBlockEntity chest, double crowd) {
        BlockPos pos = chest.getBlockPos();
        BlockState state = level.getBlockState(pos);
        return !chest.isRemoved() && chest.getLootTable() != null && state.is(Blocks.CHEST) && state.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                && !state.getValue(ChestBlock.WATERLOGGED) && !ChestBlock.isChestBlockedAt(level, pos)
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && !noticed(level, pos)
                && level.getEntitiesOfClass(Mimic.class, new AABB(pos).inflate(crowd), m -> !m.isTame()).isEmpty();
    }

    /** Bekäme es jemand mit, wenn aus der Truhe dort eben eine andere wird? */
    private static boolean noticed(ServerLevel level, BlockPos pos) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.blockPosition().closerThan(pos, 64.0)
                    && (player.blockPosition().closerThan(pos, NEAR) || seen(player, pos))) {
                return true;
            }
        }
        return false;
    }

    /** Hat {@code player} die Truhe vor Augen, und nichts steht dazwischen? */
    private static boolean seen(ServerPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 target = Vec3.atCenterOf(pos);
        if (player.getViewVector(1.0f).dot(target.subtract(eye).normalize()) < 0.35) {
            return false;
        }
        BlockHitResult hit = player.level().clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }
}
