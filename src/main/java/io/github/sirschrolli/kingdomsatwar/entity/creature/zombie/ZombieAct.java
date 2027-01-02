package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

/**
 * Welche Bewegung ein Zombie gerade macht (seit 2.0): zuschlagen, taumeln, eine seiner Attacken, sterben. Geht an alle, die ihn sehen, und wird nicht
 * gespeichert.
 *
 * @param move  Nummer der Bewegung ({@link ZombieClip#ordinal()}), −1: keine
 * @param start Spielzeit, zu der sie begann
 */
public record ZombieAct(int move, long start) {
    public static final ZombieAct NONE = new ZombieAct(-1, 0L);

    public static final StreamCodec<ByteBuf, ZombieAct> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, a -> a.move() + 1,
            ByteBufCodecs.VAR_LONG, ZombieAct::start,
            (move, start) -> new ZombieAct(move - 1, start));

    public @Nullable ZombieClip clip() {
        return ZombieClip.byId(this.move);
    }
}
