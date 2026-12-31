package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Flugkunststücke (seit 2.0): Fassrolle nach links und rechts, Looping und Kehre. Jedes ist eine Bahn (wohin er sich bewegt) und eine Drehung (wie er dabei liegt), beides nur
 * vom Augenblick {@code t} (0 bis 1) abhängig – so sehen alle dasselbe, ohne dass mehr als der Beginn übers Netz geht.
 */
public enum DragonStunt {
    ROLL_LEFT(18, 20.0f),
    ROLL_RIGHT(18, 20.0f),
    LOOP(38, 35.0f),
    TURN(30, 25.0f);

    /** Bis hierhin steigt er bei der Kehre rücklings hinauf, danach dreht er sich wieder auf den Bauch. */
    private static final float OVER = 0.62f;

    private final int ticks;
    private final float cost;

    DragonStunt(int ticks, float cost) {
        this.ticks = ticks;
        this.cost = cost;
    }

    /** So viele Ticks dauert es. */
    public int ticks() {
        return this.ticks;
    }

    /** So viel Puste kostet es (von {@value DragonFlight#FULL}). */
    public float cost() {
        return this.cost;
    }

    public boolean roll() {
        return this == ROLL_LEFT || this == ROLL_RIGHT;
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    /** Fast gleichmäßig, nur am Anfang und Ende etwas weicher. */
    private static float even(float t) {
        t = Mth.clamp(t, 0.0f, 1.0f);
        return Mth.lerp(0.35f, t, ease(t));
    }

    /** Wie weit er sich um seine Längsachse gedreht hat (Bogenmaß; größer null: nach rechts). */
    public float spin(float t) {
        return switch (this) {
            case ROLL_LEFT -> -Mth.TWO_PI * ease(t);
            case ROLL_RIGHT -> Mth.TWO_PI * ease(t);
            case LOOP -> 0.0f;
            case TURN -> Mth.PI * ease((t - OVER) / (1.0f - OVER));
        };
    }

    /** Wie weit er sich nach hinten überschlagen hat (Bogenmaß). */
    public float over(float t) {
        return switch (this) {
            case ROLL_LEFT, ROLL_RIGHT -> 0.0f;
            case LOOP -> Mth.TWO_PI * even(t);
            case TURN -> Mth.PI * ease(t / OVER);
        };
    }

    /**
     * Wohin er sich gerade bewegt: zur Seite (größer null: nach links), hinauf und voraus, in Vielfachen von {@code speed}; die Rolle trägt ihn zur Seite, Looping und Kehre
     * folgen einem Kreis.
     */
    public Vec3 path(float t, double speed) {
        if (this.roll()) {
            double aside = 0.72 * Mth.sin(Mth.PI * Mth.clamp(t, 0.0f, 1.0f));
            return new Vec3(this == ROLL_LEFT ? aside : -aside, 0.0, speed);
        }
        float over = this.over(t);
        return new Vec3(0.0, Mth.sin(over) * speed, Mth.cos(over) * speed);
    }
}
