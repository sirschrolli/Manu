package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Was einem Zombie fehlt (seit 2.0): Arme und Beine fallen ab, wenn man ihn trifft. Bleibt mit ihm gespeichert und geht an alle, die ihn sehen.
 *
 * @param lost die fehlenden Glieder als Bits
 */
public record ZombieBody(int lost) {
    public static final int RIGHT_ARM = 1;
    public static final int LEFT_ARM = 1 << 1;
    public static final int LEGS = 1 << 2;
    public static final int HEAD = 1 << 3;
    public static final ZombieBody WHOLE = new ZombieBody(0);

    public static final Codec<ZombieBody> CODEC = Codec.INT.xmap(ZombieBody::new, ZombieBody::lost);
    public static final StreamCodec<ByteBuf, ZombieBody> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(ZombieBody::new, ZombieBody::lost);

    public boolean isWhole() {
        return this.lost == 0;
    }

    /** Fehlt ihm (eines von) {@code parts}? */
    public boolean lacks(int parts) {
        return (this.lost & parts) != 0;
    }

    public ZombieBody without(int part) {
        return new ZombieBody(this.lost | part);
    }
}
