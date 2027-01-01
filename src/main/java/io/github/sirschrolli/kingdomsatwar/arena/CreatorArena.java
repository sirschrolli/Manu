package io.github.sirschrolli.kingdomsatwar.arena;

import io.github.sirschrolli.kingdomsatwar.block.creator.CreatorAltarBlock;
import io.github.sirschrolli.kingdomsatwar.block.creator.CreatorAltarBlockEntity;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Die Schöpfung, der Hof Schrollis des Schöpfers – die größte aller Arenen, frei über einem Meer aus goldenen Wolken. Seit 2.0 gut doppelt so weit wie früher: ein Platz
 * von 124 Blöcken Durchmesser mit der Sonne in der Mitte und einem Band aus Nacht mit zwölf Sternbildern, darum ein Graben aus Himmelswasser, ein Kranz aus gewaltigen
 * Säulen, vier Portale, in denen die Kolosse stehen, und im Norden der Thron vor einer Sonne, groß wie ein Haus. Gebaut ist er in tools/schoepfung/hof.py
 * ({@link StagePlan}); was mit ihm im Kampf geschieht, steht in {@link CreatorStages}.
 */
public final class CreatorArena {
    /** Höhe des Bodens (die Mitte der Arena liegt einen Block darüber). */
    public static final int FLOOR_Y = 140;
    /** So weit von der Mitte ist der Boden eben und frei. */
    public static final int RADIUS = 62;
    /** Wer so nah am Altar steht, wird mitgezogen. */
    public static final double CALL_RADIUS = 16.0;
    /** Der Altar auf den Stufen im Norden (relativ zur Mitte): sieben Stufen hoch. */
    public static final int ALTAR_Z = -75;
    public static final int DAIS_HEIGHT = 7;

    private CreatorArena() {}

    /** Wo das Abbild des Altars steht ({@code center}: ein Block über dem Boden). */
    public static BlockPos altar(BlockPos center) {
        return center.offset(0, DAIS_HEIGHT, ALTAR_Z);
    }

    /** Baut den Hof um {@code center} (ein Block über dem Boden) und gibt zurück, wo das Abbild des Altars steht. */
    public static BlockPos build(ServerLevel level, BlockPos center) {
        BlockPos altar = altar(center);
        StagePlan.of(CreatorStages.Stage.COURT.plan()).job(level, center.below(), CreatorStages.REACH, altar).finish();
        level.setBlock(altar, CreatorBlocks.CREATOR_ALTAR.get().defaultBlockState().setValue(CreatorAltarBlock.FACING, Direction.SOUTH)
                .setValue(CreatorAltarBlock.PHASE, CreatorAltarBlock.Phase.ARMED), ArenaIsland.QUIET);
        if (level.getBlockEntity(altar) instanceof CreatorAltarBlockEntity be) {
            be.setup(Vec3.atBottomCenterOf(center));
        }
        return altar;
    }
}
