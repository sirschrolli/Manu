package io.github.sirschrolli.kingdomsatwar.entity.crawl;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Woran sich ein krabbelndes Wesen hält – für das Bild (wird an die Spieler in der Nähe geschickt, nicht gespeichert).
 *
 * @param face   wo die Fläche ist, an der es sich hält (unten: gewöhnlich am Boden)
 * @param yaw    wohin es auf dieser Fläche schaut ({@link Surface#forward})
 * @param thread wie lang sein Faden nach oben ist (Blöcke; 0: keiner)
 * @param act    was es gerade tut
 * @param since  Spielzeit, zu der das begann
 */
public record Cling(Direction face, float yaw, float thread, SpiderAct act, long since) {
    public static final Cling NONE = new Cling(Direction.DOWN, 0.0f, 0.0f, SpiderAct.NONE, 0L);

    public static final StreamCodec<ByteBuf, Cling> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, c -> (byte) c.face().get3DDataValue(),
            ByteBufCodecs.FLOAT, Cling::yaw,
            ByteBufCodecs.FLOAT, Cling::thread,
            ByteBufCodecs.BYTE, c -> (byte) c.act().ordinal(),
            ByteBufCodecs.VAR_LONG, Cling::since,
            (face, yaw, thread, act, since) -> new Cling(Direction.from3DDataValue(face), yaw, thread, SpiderAct.byId(act), since));
}
