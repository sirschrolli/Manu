package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Wie fest jemand in Spinnenseide steckt (seit 2.0) – für das Bild (wird an ihn und die Spieler in der Nähe geschickt, nicht gespeichert). Gerechnet wird in
 * {@link Webbing}.
 *
 * @param kind     womit
 * @param strength 0: frei, 1: ganz fest
 */
public record Webbed(Kind kind, float strength) {
    public enum Kind {
        /** Ein übergeworfenes Fangnetz: Man kommt nicht vom Fleck. */
        NET,
        /** Ganz eingesponnen: Man kann sich nur noch umsehen und strampeln. */
        COCOON,
        /** Kalte Seide: Man kommt nur mühsam voran. */
        FROST,
        /** Gepackt: keine Seide, aber dieselbe Mühe. */
        GRIP;

        private static final Kind[] ALL = values();

        /** Hält es einen ganz fest (oder bremst es nur)? */
        public boolean roots() {
            return this != FROST;
        }
    }

    public static final Webbed NONE = new Webbed(Kind.NET, 0.0f);

    public static final StreamCodec<ByteBuf, Webbed> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, w -> (byte) w.kind().ordinal(),
            ByteBufCodecs.FLOAT, Webbed::strength,
            (kind, strength) -> new Webbed(Kind.ALL[Math.clamp(kind, 0, Kind.ALL.length - 1)], strength));

    public boolean holds() {
        return this.strength > 0.0f;
    }
}
