package io.github.sirschrolli.kingdomsatwar.block.secret;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Was ein verborgener Schalter bewegt (seit 3.2.3): alle geheimen Mechanismen im Umkreis von {@link #RADIUS} Blöcken. Ist einer von
 * ihnen zu, gehen alle auf; stehen schon alle offen, schließen sie sich.
 */
public final class SecretMechanisms {
    /** So weit reicht ein Schalter (in jede Richtung). */
    public static final int RADIUS = 6;

    private SecretMechanisms() {}

    /** Was ein Schalterzug bewirkt hat. */
    public enum Result {
        /** In der Nähe ist kein Mechanismus. */
        NOTHING,
        /** Es öffnete sich etwas. */
        OPENED,
        /** Alles schloss sich wieder. */
        CLOSED
    }

    /** Der Schalter bei {@code origin} wurde gezogen. */
    public static Result trigger(ServerLevel level, BlockPos origin) {
        List<BlockPos> found = find(level, origin);
        if (found.isEmpty()) {
            return Result.NOTHING;
        }
        boolean open = false;
        for (BlockPos pos : found) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SecretMechanism mechanism && !mechanism.opened(state)) {
                open = true;
                break;
            }
        }
        for (BlockPos pos : found) {
            // (neu lesen: ein Gefüge kann schon mit einem Nachbarn aufgegangen sein)
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SecretMechanism mechanism && mechanism.counts(state) && mechanism.opened(state) != open) {
                mechanism.operate(level, pos, state, open);
            }
        }
        return open ? Result.OPENED : Result.CLOSED;
    }

    /** Die Mechanismen im Umkreis des Schalters. */
    public static List<BlockPos> find(ServerLevel level, BlockPos origin) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-RADIUS, -RADIUS, -RADIUS), origin.offset(RADIUS, RADIUS, RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SecretMechanism mechanism && mechanism.counts(state)) {
                found.add(pos.immutable());
            }
        }
        return found;
    }
}
