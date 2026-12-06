package io.github.sirschrolli.kingdomsatwar.inn;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Die Reisenden der Herbergen (seit 3.2.6): Wer abends einkehrt, nimmt sich ein freies Gästebett.
 */
public final class Travelers {
    private Travelers() {}

    /** Hat ein Reisender dieses Gästebett für sich? */
    static boolean claimed(ServerLevel level, BlockPos bed) {
        return false;
    }
}
