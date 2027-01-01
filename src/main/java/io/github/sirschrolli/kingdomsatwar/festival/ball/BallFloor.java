package io.github.sirschrolli.kingdomsatwar.festival.ball;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Die Tanzfläche auf dem Hofball (seit 2.0): eine Bahn aus zwei Geraden und zwei Halbkreisen, auf der die Paare hintereinander schreiten. Auf der Seite rechts vom Thron geht es zur Tür, auf
 * der anderen zurück.
 *
 * @param center die Mitte (unten in der Mitte eines Blocks)
 * @param ahead vom Thron zur Tür
 * @param straight so lang ist eine Gerade, {@code radius} so weit ein Halbkreis (beides für die Mitte zwischen Herr und Dame)
 * @param pairs wie viele Paare tanzen
 */
public record BallFloor(Vec3 center, Direction ahead, double straight, double radius, int pairs) {
    /** Alles außer der Mitte in einer Zahl (so weiß es jedes Spiel). */
    public int code() {
        return this.ahead.get2DDataValue() | Math.clamp(Math.round(this.straight * 4.0), 0, 255) << 2 | Math.clamp(Math.round(this.radius * 16.0), 0, 255) << 10 | this.pairs << 18;
    }

    public static BallFloor of(Vec3 center, int code) {
        return new BallFloor(center, Direction.from2DDataValue(code & 3), (code >> 2 & 255) / 4.0, (code >> 10 & 255) / 16.0, Math.max(1, code >> 18));
    }

    public Vec3 along() {
        return new Vec3(this.ahead.getStepX(), 0.0, this.ahead.getStepZ());
    }

    /** Vom Thron aus nach rechts. */
    public Vec3 beside() {
        return new Vec3(-this.ahead.getStepZ(), 0.0, this.ahead.getStepX());
    }

    /** Einmal ganz herum. */
    public double length() {
        return 2.0 * this.straight + Mth.TWO_PI * this.radius;
    }

    /** Die Stelle {@code way} Blöcke weit auf der Bahn, und wohin von dort aus außen ist (Länge 1). */
    public Spot spot(double way) {
        double w = Mth.positiveModulo(way, this.length());
        double arc = Math.PI * this.radius;
        Vec3 a = this.along();
        Vec3 b = this.beside();
        double half = this.straight / 2.0;
        boolean back = w >= this.straight + arc;
        if (back) {
            // (die zweite Hälfte ist die erste, einmal umgedreht)
            w -= this.straight + arc;
            a = a.reverse();
            b = b.reverse();
        }
        if (w < this.straight) {
            return new Spot(this.center.add(a.scale(w - half)).add(b.scale(this.radius)), b);
        }
        double turn = (w - this.straight) / this.radius;
        Vec3 out = b.scale(Math.cos(turn)).add(a.scale(Math.sin(turn)));
        return new Spot(this.center.add(a.scale(half)).add(out.scale(this.radius)), out);
    }

    public record Spot(Vec3 at, Vec3 out) {}
}
