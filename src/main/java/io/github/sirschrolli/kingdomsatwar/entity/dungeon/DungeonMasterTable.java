package io.github.sirschrolli.kingdomsatwar.entity.dungeon;

import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenDungeonMasterPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Manuels Spieltisch (seit 3.2.8): Wer ihn vor einem Schlund anspricht, sieht die Stufen (das Fenster im Spiel); was er wählt, gilt für
 * den Dungeon, der dahinter entsteht ({@link DungeonWorlds#choose}). Hier steht auch, wo Manuel vor einem Schlund steht und wann einer
 * hingestellt wird.
 */
public final class DungeonMasterTable {
    /** So nah muss man bei ihm stehen, um zu wählen. */
    public static final double TALK_RANGE = 8.0;

    private DungeonMasterTable() {}

    /** Das Fenster bei Manuel öffnen. */
    public static void open(ServerPlayer player, DungeonMasterEntity manuel) {
        BlockPos gate = manuel.gate();
        if (gate == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        int stage = worlds.choice(level.dimension(), gate);
        BlockState state = level.getBlockState(gate);
        DungeonTheme theme = state.getBlock() instanceof DungeonGateBlock ? state.getValue(DungeonGateBlock.THEME) : DungeonTheme.CRYPT;
        level.playSound(null, manuel.getX(), manuel.getY(), manuel.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1.0f, 0.9f);
        DungeonMasterEntity.clatter(level, manuel.position(), 0.5f);
        ModNetwork.send(player, new OpenDungeonMasterPayload(manuel.getId(), stage, theme.id()));
    }

    /** Die Wahl (aus dem Fenster): geprüft, gemerkt, beantwortet – auf der höchsten Stufe verschwindet Manuel. */
    public static void choose(ServerPlayer player, int entity, int stage) {
        if (!(player.level() instanceof ServerLevel level) || !(level.getEntity(entity) instanceof DungeonMasterEntity manuel) || !manuel.isAlive()
                || manuel.mode() != DungeonMasterEntity.Mode.GATE || manuel.gate() == null
                || player.distanceToSqr(manuel) > (TALK_RANGE + 2.0) * (TALK_RANGE + 2.0) || stage < 0 || stage > DungeonMastery.MAX) {
            return;
        }
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        BlockPos gate = manuel.gate();
        if (worlds.byGate(level.dimension(), gate) != null) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon_master.too_late").withColor(DungeonMastery.COLOR));
            manuel.vanish(level, false);
            return;
        }
        worlds.choose(level.dimension(), gate, stage);
        worlds.save(level.getServer());
        manuel.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.chosen." + stage));
        DungeonMasterEntity.clatter(level, manuel.position(), 1.0f);
        if (stage >= DungeonMastery.MAX) {
            manuel.vanish(level, true);
        }
    }

    /** Wo Manuel vor diesem Schlund steht: drei Schritte davor, auf der offenen Seite, ein Stück zur Seite. */
    public static Vec3 spotBefore(ServerLevel level, BlockPos gate) {
        BlockState state = level.getBlockState(gate);
        Direction.Axis axis = state.getBlock() instanceof DungeonGateBlock ? state.getValue(DungeonGateBlock.AXIS) : Direction.Axis.X;
        Direction front = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        // die offene Seite (vor dem Tor ist frei, dahinter der Hügel)
        if (!open(level, gate.relative(front, 3)) && open(level, gate.relative(front.getOpposite(), 3))) {
            front = front.getOpposite();
        }
        Direction side = front.getClockWise();
        BlockPos spot = gate.relative(front, 3).relative(side, 2);
        for (int dy = 1; dy >= -3; dy--) {
            if (open(level, spot.above(dy))) {
                spot = spot.above(dy);
                break;
            }
        }
        return Vec3.atBottomCenterOf(spot);
    }

    private static boolean open(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && !level.getBlockState(pos.below()).isAir();
    }

    /**
     * Steht vor diesem Schlund noch keiner, und ist dahinter noch kein Dungeon (und Manuel nicht schon für die höchste Stufe fort)? Dann
     * stellt sich Manuel jetzt davor (für Welten aus der Zeit vor 3.2.8 und selbst gesetzte Schlünde: beim Zufallstick des Tors).
     */
    public static void ensure(ServerLevel level, BlockPos touched) {
        // (der unterste Block des Schlunds: dort steht man davor)
        BlockPos gate = touched;
        for (int k = 0; k < 8 && level.getBlockState(gate.below()).is(io.github.sirschrolli.kingdomsatwar.registry.Dungeons.DUNGEON_GATE.get()); k++) {
            gate = gate.below();
        }
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        if (worlds.byGate(level.dimension(), gate) != null || worlds.choice(level.dimension(), gate) >= DungeonMastery.MAX) {
            return;
        }
        // (erst wenn die Wesen ringsum geladen sind: Gleich nach dem Laden eines Chunks wäre der Manuel, der schon davorsteht, noch
        // nicht wieder da – und es stünde ein zweiter vor dem Schlund)
        for (int cx = (gate.getX() - 16) >> 4; cx <= (gate.getX() + 16) >> 4; cx++) {
            for (int cz = (gate.getZ() - 16) >> 4; cz <= (gate.getZ() + 16) >> 4; cz++) {
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(cx, cz))) {
                    return;
                }
            }
        }
        if (!level.getEntitiesOfClass(DungeonMasterEntity.class, new AABB(gate).inflate(16.0)).isEmpty()) {
            return;
        }
        DungeonMasterEntity manuel = ModEntities.DUNGEON_MASTER.get().create(level, EntitySpawnReason.TRIGGERED);
        if (manuel == null) {
            return;
        }
        Vec3 at = spotBefore(level, gate);
        place(manuel, at, gate);
        manuel.guard(level.dimension(), gate);
        level.addFreshEntity(manuel);
    }

    /** Stellt Manuel an {@code at}, den Blick vom Schlund weg (dorthin, woher die Abenteurer kommen). */
    public static void place(DungeonMasterEntity manuel, Vec3 at, BlockPos gate) {
        float yaw = (float) (Math.atan2(gate.getX() + 0.5 - at.x, at.z - gate.getZ() - 0.5) * 180.0 / Math.PI);
        manuel.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        manuel.setYHeadRot(yaw);
        manuel.setYBodyRot(yaw);
    }
}
