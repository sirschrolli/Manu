package io.github.sirschrolli.kingdomsatwar.temple;

import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Was die Fallen des Fallentempels (seit 3.3.0) verbindet: die Fallenplatte, die Pfeilwände und Felsenfallen in ihrer Nähe auslöst, die
 * Rätseltür, die sich öffnet, wenn die Symbolsteine stimmen, und das goldene Idol, das den ganzen Tempel weckt – die Rätseltür hinter
 * einem schließt sich, das Fluchttor und die Felsennische öffnen sich, und der Felsen bricht los.
 */
public final class TempleTraps {
    /** So weit reicht eine Fallenplatte (in jede Richtung, waagerecht; senkrecht drei hinab, vier hinauf). */
    public static final int RADIUS = 6;
    /** So weit gehören Symbolsteine zu einer Rätseltür. */
    public static final int PUZZLE_RADIUS = 8;
    /** So weit weckt das Idol den Tempel (waagerecht; senkrecht {@link #IDOL_BELOW} hinab, {@link #IDOL_ABOVE} hinauf). */
    public static final int IDOL_RADIUS = 40;
    public static final int IDOL_BELOW = 8;
    public static final int IDOL_ABOVE = 16;
    /** So viele Ticks braucht ein Tor für eine Reihe. */
    public static final int DOOR_STEP = 6;
    /** So lange nach dem Griff nach dem Idol bricht der Felsen los. */
    public static final int BOULDER_DELAY = 40;

    /** Wohin sich jedes Tor gerade bewegt (sein Mittelstück unten → auf oder zu). */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Boolean>> MOVING = new HashMap<>();

    private TempleTraps() {}

    // =====================================================================================
    // Wer löst aus, wer wird verletzt
    // =====================================================================================

    /** Löst dieses Wesen Platten und Bröckelplatten aus? (Kein Zuschauer, niemand im Kreativmodus.) */
    public static boolean springs(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !(entity instanceof Player player && (player.isCreative()
                || player.isSpectator()));
    }

    /** Kann eine Falle dieses Wesen verletzen? */
    public static boolean hurtable(LivingEntity entity) {
        return springs(entity);
    }

    public static DamageSource trap(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.DUNGEON_TRAP));
    }

    public static DamageSource boulder(ServerLevel level, Entity boulder) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModDamageTypes.ROLLING_BOULDER), boulder);
    }

    // =====================================================================================
    // Fallenplatten
    // =====================================================================================

    /** Eine Fallenplatte bei {@code origin} wurde betreten: Pfeilwände schießen, Felsenfallen lassen ihren Felsen fallen. */
    public static int spring(ServerLevel level, BlockPos origin) {
        int fired = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -3, -RADIUS), origin.offset(RADIUS, 4, RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DartWallBlock) {
                DartWallBlock.volley(level, pos.immutable(), state);
                fired++;
            } else if (state.getBlock() instanceof BoulderTrapBlock && BoulderTrapBlock.release(level, pos.immutable(), state, 10)) {
                fired++;
            }
        }
        return fired;
    }

    // =====================================================================================
    // Rätseltür und Symbolsteine
    // =====================================================================================

    /** Ein Symbolstein bei {@code stone} wurde gedreht: Stimmen bei einer Rätseltür in der Nähe alle Steine, öffnet sie sich. */
    public static void checkPuzzles(ServerLevel level, BlockPos stone) {
        Set<BlockPos> drivers = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(stone.offset(-PUZZLE_RADIUS, -PUZZLE_RADIUS, -PUZZLE_RADIUS),
                stone.offset(PUZZLE_RADIUS, PUZZLE_RADIUS, PUZZLE_RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TempleDoorBlock && state.getValue(TempleDoorBlock.LOCK) == TempleDoorBlock.Lock.PUZZLE
                    && state.getValue(TempleDoorBlock.COLUMN) == 1 && state.getValue(TempleDoorBlock.ROW) == 0) {
                drivers.add(pos.immutable());
            }
        }
        for (BlockPos driver : drivers) {
            if (solved(level, driver)) {
                if (moveDoor(level, driver, true)) {
                    level.playSound(null, driver, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.6f, 0.5f);
                    level.playSound(null, driver, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.7f, 0.8f);
                }
            }
        }
    }

    /** Zeigen alle drehbaren Symbolsteine bei der Tür ihr gesuchtes Zeichen (und gibt es überhaupt welche)? */
    public static boolean solved(Level level, BlockPos driver) {
        int stones = 0;
        for (BlockPos pos : BlockPos.betweenClosed(driver.offset(-PUZZLE_RADIUS, -PUZZLE_RADIUS, -PUZZLE_RADIUS),
                driver.offset(PUZZLE_RADIUS, PUZZLE_RADIUS, PUZZLE_RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SymbolStoneBlock && !state.getValue(SymbolStoneBlock.FIXED)) {
                if (!SymbolStoneBlock.solved(state)) {
                    return false;
                }
                stones++;
            }
        }
        return stones > 0;
    }

    // =====================================================================================
    // Tore
    // =====================================================================================

    /** Die Stücke eines Tors (alle, die mit diesem zusammenhängen und gleich blicken). */
    public static List<BlockPos> doorGroup(Level level, BlockPos start) {
        List<BlockPos> group = new ArrayList<>();
        BlockState first = level.getBlockState(start);
        if (!(first.getBlock() instanceof TempleDoorBlock)) {
            return group;
        }
        Direction facing = first.getValue(TempleDoorBlock.FACING);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());
        seen.add(start.immutable());
        while (!queue.isEmpty() && group.size() < 32) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TempleDoorBlock) || state.getValue(TempleDoorBlock.FACING) != facing) {
                continue;
            }
            group.add(pos);
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (seen.add(next)) {
                    queue.add(next);
                }
            }
        }
        return group;
    }

    /** Das Mittelstück unten (es trägt den Takt des Tors). */
    public static @Nullable BlockPos driver(Level level, List<BlockPos> group) {
        for (BlockPos pos : group) {
            BlockState state = level.getBlockState(pos);
            if (state.getValue(TempleDoorBlock.COLUMN) == 1 && state.getValue(TempleDoorBlock.ROW) == 0) {
                return pos;
            }
        }
        return group.isEmpty() ? null : group.getFirst();
    }

    /** Setzt das Tor in Bewegung (auf oder zu); bewegt es sich schon so oder steht es schon so, geschieht nichts. */
    public static boolean moveDoor(ServerLevel level, BlockPos piece, boolean open) {
        List<BlockPos> group = doorGroup(level, piece);
        BlockPos driver = driver(level, group);
        if (driver == null) {
            return false;
        }
        int stage = level.getBlockState(driver).getValue(TempleDoorBlock.STAGE);
        if (open ? stage >= TempleDoorBlock.ROWS : stage <= 0) {
            return false;
        }
        Map<BlockPos, Boolean> moving = MOVING.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        Boolean before = moving.put(driver, open);
        if (before == null || before != open) {
            level.scheduleTick(driver, level.getBlockState(driver).getBlock(), 2);
        }
        return true;
    }

    /** Ein Schritt des Tors: eine Reihe weiter in den Boden (oder heraus); weiter, bis es ganz offen (oder zu) ist. */
    public static void stepDoor(ServerLevel level, BlockPos driver) {
        BlockState state = level.getBlockState(driver);
        if (!(state.getBlock() instanceof TempleDoorBlock)) {
            return;
        }
        int stage = state.getValue(TempleDoorBlock.STAGE);
        Map<BlockPos, Boolean> moving = MOVING.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        // (nach einem Neustart mitten in der Bewegung: weiter öffnen)
        boolean open = moving.getOrDefault(driver, stage > 0);
        int next = stage + (open ? 1 : -1);
        if (next < 0 || next > TempleDoorBlock.ROWS) {
            moving.remove(driver);
            return;
        }
        List<BlockPos> group = doorGroup(level, driver);
        for (BlockPos pos : group) {
            BlockState piece = level.getBlockState(pos);
            level.setBlock(pos, piece.setValue(TempleDoorBlock.STAGE, next), Block.UPDATE_ALL);
            if (piece.getValue(TempleDoorBlock.ROW) == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), pos.getX() + 0.5,
                        pos.getY() + 0.1, pos.getZ() + 0.5, 10, 0.5, 0.1, 0.5, 0.05);
            }
        }
        level.playSound(null, driver, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.2f, 0.35f);
        level.playSound(null, driver, open ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6f, 0.45f);
        if (next == 0 || next == TempleDoorBlock.ROWS) {
            moving.remove(driver);
            level.playSound(null, driver, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.0f, 0.5f);
        } else {
            level.scheduleTick(driver, state.getBlock(), DOOR_STEP);
        }
    }

    // =====================================================================================
    // Das Idol
    // =====================================================================================

    /** Jemand hat das Idol vom Altar genommen: Der Tempel bebt, die Tore bewegen sich, der Felsen bricht los. */
    public static void idolTaken(ServerLevel level, BlockPos idol, @Nullable Player player) {
        level.playSound(null, idol, ModSounds.SHATTERED_KING_QUAKE.get(), SoundSource.BLOCKS, 2.0f, 0.7f);
        level.playSound(null, idol, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2.0f, 0.4f);
        for (int i = 0; i < 6; i++) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SANDSTONE.defaultBlockState()),
                    idol.getX() + 0.5, idol.getY() + 5.0, idol.getZ() + 0.5, 30, 5.0, 0.3, 5.0, 0.0);
        }
        for (ServerPlayer near : level.players()) {
            double d = Math.sqrt(near.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(idol)));
            if (d < 36.0) {
                ModNetwork.send(near, new ScreenShakePayload(0.7f * (float) (1.0 - d / 36.0), 50));
                near.sendOverlayMessage(Component.translatable("temple.kingdomsatwar.awakens").withStyle(ChatFormatting.GOLD));
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(idol.offset(-IDOL_RADIUS, -IDOL_BELOW, -IDOL_RADIUS),
                idol.offset(IDOL_RADIUS, IDOL_ABOVE, IDOL_RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TempleDoorBlock && state.getValue(TempleDoorBlock.COLUMN) == 1
                    && state.getValue(TempleDoorBlock.ROW) == 0) {
                moveDoor(level, pos.immutable(), state.getValue(TempleDoorBlock.LOCK) == TempleDoorBlock.Lock.EXIT);
            } else if (state.getBlock() instanceof BoulderTrapBlock) {
                BoulderTrapBlock.release(level, pos.immutable(), state, BOULDER_DELAY);
            }
        }
    }

    /** Für die Spieltests: alle Bewegungen vergessen. */
    public static void reset() {
        MOVING.clear();
    }
}
