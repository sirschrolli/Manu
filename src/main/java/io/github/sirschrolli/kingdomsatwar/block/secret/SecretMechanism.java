package io.github.sirschrolli.kingdomsatwar.block.secret;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ein geheimer Mechanismus (seit 3.2.3): das Drehregal, die Geheimsteine im Mauerwerk und die Stufensteine. Ein verborgener Schalter
 * in der Nähe ({@link SecretSwitchBlock}) öffnet und schließt ihn; auf Redstone hört er auch.
 */
public interface SecretMechanism {
    /** Steht er offen (das Regal gedreht, die Steine fort, die Stufen heraus – oder sind sie schon unterwegs)? */
    boolean opened(BlockState state);

    /** Öffnet oder schließt ihn, mit allem, was zu ihm gehört (dem Gefüge der Steine, der ganzen Treppe). */
    void operate(ServerLevel level, BlockPos pos, BlockState state, boolean open);

    /** Zählt dieser Block für sich (bei zweiteiligen Regalen nur die untere Hälfte)? */
    default boolean counts(BlockState state) {
        return true;
    }
}
