package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.festival.ball.BallDance;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallFloor;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;

/**
 * Was ein Spieler auf dem Dorffest gerade mitmacht (seit 2.0; geht an alle, die ihn sehen, und wird nicht gespeichert).
 *
 * @param kind was es ist
 * @param since seit wann (Spielzeit der Welt) – beim Tanz der erste Ton der Musik, beim Sackhüpfen der Startschuss
 * @param center die Mitte des Kreises, beim Sackhüpfen die eigene Startlinie
 * @param radius der Kreis, beim Sackhüpfen die Länge der Bahn, beim Wettessen die Richtung zum Tisch (Grad)
 * @param slot der wievielte im Kreis, {@code count} von wie vielen; beim Sackhüpfen ist {@code slot} die Richtung der Bahn (Viertelkreise)
 */
public record Revel(Kind kind, long since, Vec3 center, float radius, int slot, int count) {
    /** {@code BALL}: Er tanzt auf dem Hofball; {@code slot} ist sein Platz ({@link RevellerEntity#slot()}), {@code count} die Tanzfläche ({@link BallFloor#code()}). */
    public enum Kind {NONE, DANCE, SACK, PIES, BALL}

    public static final Revel NONE = new Revel(Kind.NONE, 0L, Vec3.ZERO, 0.0f, 0, 0);

    public static final StreamCodec<ByteBuf, Revel> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), Revel::kind,
            ByteBufCodecs.VAR_LONG, Revel::since,
            Vec3.STREAM_CODEC, Revel::center,
            ByteBufCodecs.FLOAT, Revel::radius,
            ByteBufCodecs.VAR_INT, Revel::slot,
            ByteBufCodecs.VAR_INT, Revel::count,
            Revel::new);

    public static Revel of(Player player) {
        return player.hasData(Fairground.REVEL) ? player.getData(Fairground.REVEL) : NONE;
    }

    public boolean is(Kind kind) {
        return this.kind == kind;
    }

    /** Auf dem Hofball: wo er so viele Ticks nach dem ersten Ton ist. */
    public BallDance.Step step(double ticks) {
        return BallDance.step(BallFloor.of(this.center, this.count), this.slot >> 1, (this.slot & 1) != 0, BallDance.beat(ticks));
    }

    /** Die Richtung der Bahn beim Sackhüpfen. */
    public Vec3 ahead() {
        return ahead(this.slot);
    }

    public static Vec3 ahead(int quarter) {
        double a = quarter * Math.PI / 2.0;
        return new Vec3(-Math.sin(a), 0.0, Math.cos(a));
    }
}
