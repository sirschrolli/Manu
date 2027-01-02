package io.github.sirschrolli.kingdomsatwar.entity.soldier;

import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import org.jspecify.annotations.Nullable;

/**
 * Wer Hiebe führt, die man kommen sieht (seit 2.0: die eigenen Soldaten, Räuber und Piraten): Der Server sagt die Bewegung an, das Spiel zeigt sie, und getroffen wird, wenn die Klinge ankommt
 * ({@link StrikeGoal}). Die Bewegungen heißen wie bei den Truppen der Reiche ({@link TroopTimes}).
 */
public interface Fencer {
    /** Seine Kampfart (Name der Bewegungen). */
    String fencing();

    /** Sein nächster Hieb auf diese Entfernung ({@code null}: Diese Kampfart kennt keinen). */
    @Nullable String nextStrike(double distance);

    /** Die zuletzt angesagte Bewegung, wie sie übertragen wird: unten ihre Nummer + 1, darüber ein Zähler. */
    int actState();

    void actState(int state);

    /** Seit wann sie läuft (Ticks). */
    float actTime(float partialTick);

    default RulerTimes.Table fencingTimes() {
        return TroopTimes.of(this.fencing());
    }

    /** Zeigt allen diese Bewegung. */
    default void act(String name) {
        int number = this.fencingTimes().number(name);
        if (number >= 0) {
            this.actState(((this.actState() >> 8) + 1 & 0xFFFF) << 8 | number + 1);
        }
    }

    /** Nummer der zuletzt begonnenen Bewegung (−1: keine) und ihr Zähler. */
    default int actNumber() {
        return (this.actState() & 0xFF) - 1;
    }

    default int actSequence() {
        return this.actState() >> 8;
    }
}
