package io.github.sirschrolli.kingdomsatwar.inn;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Die Reisenden der Herbergen (seit 3.2.6, siehe {@link TravelerEntity}): Wer abends einkehrt, nimmt sich ein freies Gästebett.
 */
public final class Travelers {
    /** So weit um ein Gästebett wird nach dem Reisenden gesucht, der es sich genommen hat. */
    static final double CLAIM_RANGE = 48.0;

    private Travelers() {}

    /** Hat ein Reisender dieses Gästebett für sich? */
    static boolean claimed(ServerLevel level, BlockPos bed) {
        return !level.getEntitiesOfClass(TravelerEntity.class, new AABB(bed).inflate(CLAIM_RANGE),
                traveler -> traveler.isAlive() && bed.equals(traveler.bed())).isEmpty();
    }

    /** Ein freier Platz zum Stehen nahe beim Gästebuch (in der Schankstube) – oder {@code null}. */
    static @Nullable BlockPos standNear(Level level, BlockPos register) {
        for (int r = 1; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = 0; dy >= -1; dy--) {
                        BlockPos pos = register.offset(dx, dy, dz);
                        if (TravelerEntity.standable(level, pos)) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }
}
